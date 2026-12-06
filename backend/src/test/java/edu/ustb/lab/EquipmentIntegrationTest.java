package edu.ustb.lab;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.test.context.*;

/** Real JDBC/HTTP test with an isolated database and controllable test-only time. */
@EnabledIfEnvironmentVariable(named="LAB_TEST_DB_URL",matches=".+")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties="app.seed=true")
@Import(EquipmentIntegrationTest.TimeConfig.class)
class EquipmentIntegrationTest {
    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired MutableClock clock;
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url",()->System.getenv("LAB_TEST_DB_URL"));
    }
    @TestConfiguration static class TimeConfig {
        @Bean @Primary MutableClock testClock(){return new MutableClock();}
    }
    static class MutableClock extends Clock {
        final AtomicReference<Instant> value=new AtomicReference<>(Instant.parse("2030-01-10T01:00:00Z"));
        public ZoneId getZone(){return ZoneId.of("Asia/Shanghai");}
        public Clock withZone(ZoneId z){return Clock.fixed(instant(),z);}
        public Instant instant(){return value.get();}
    }
    class Client {
        final HttpClient http=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        HttpResponse<String> request(String path,Object body) throws Exception {
            var builder=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api"+path));
            if(body==null) return http.send(builder.GET().build(),HttpResponse.BodyHandlers.ofString());
            var token=json.readTree(request("/auth/csrf",null).body()).get("token").asText();
            return http.send(builder.header("Content-Type","application/json").header("X-XSRF-TOKEN",token).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
        }
        void login(String name,String password) throws Exception {assertEquals(200,request("/auth/login",Map.of("username",name,"password",password)).statusCode());}
        long reserve(long resource,String start,String end) throws Exception {
            var response=request("/reservations",Map.of("resourceId",resource,"startAt","2030-01-10T"+start+":00","endAt","2030-01-10T"+end+":00","purpose","Equipment integration test","participants",1,"idempotencyKey",UUID.randomUUID().toString()));
            assertEquals(201,response.statusCode(),response.body());return json.readTree(response.body()).get("id").asLong();
        }
        HttpResponse<String> action(long id,String value) throws Exception {return request("/reservations/"+id+"/action",Map.of("action",value,"note","Integration test"));}
    }
    @Test void equipmentMustBeReturnedBeforeNextBorrowerCanCollectIt() throws Exception {
        var admin=new Client();admin.login("admin",System.getenv("APP_ADMIN_PASSWORD"));
        var student=new Client();student.login("student",System.getenv("APP_DEMO_PASSWORD"));
        var teacher=new Client();teacher.login("teacher",System.getenv("APP_DEMO_PASSWORD"));
        var response=admin.request("/resources",Map.of("code","EQ-TEST-"+UUID.randomUUID().toString().substring(0,8),"name","Integration equipment","kind","EQUIPMENT","category","Test","location","Isolated test DB","capacity",1,"status","ACTIVE","description","Integration-only resource","features","Test"));
        assertEquals(200,response.statusCode(),response.body());long resource=json.readTree(response.body()).get("id").asLong();
        long first=student.reserve(resource,"09:30","10:00");long second=teacher.reserve(resource,"10:00","10:30");
        assertEquals(200,admin.action(first,"APPROVE").statusCode());assertEquals(200,admin.action(second,"APPROVE").statusCode());
        assertEquals(200,student.action(first,"BORROW").statusCode());
        assertEquals(409,teacher.action(second,"BORROW").statusCode(),"Too early to collect the next reservation");
        clock.value.set(Instant.parse("2030-01-10T01:45:00Z"));
        assertEquals(409,teacher.action(second,"BORROW").statusCode(),"The equipment is still with the first borrower");
        assertEquals(200,student.action(first,"RETURN").statusCode());
        var collected=teacher.action(second,"BORROW");assertEquals(200,collected.statusCode());assertEquals("BORROWED",json.readTree(collected.body()).get("status").asText());
        var returned=teacher.action(second,"RETURN");assertEquals(200,returned.statusCode());assertEquals("RETURNED",json.readTree(returned.body()).get("status").asText());
        assertEquals(409,teacher.action(second,"RETURN").statusCode(),"Returning twice cannot repeat the transition");
    }
}
