package edu.ustb.lab;

import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import javax.sql.DataSource;

@RestController
@RequestMapping("/api")
public class ApiController {
    public record Booking(@Min(1) long resourceId,@NotNull LocalDateTime startAt,@NotNull LocalDateTime endAt,@NotBlank(message="请填写使用目的") @Size(max=500) String purpose,@Min(1) @Max(200) int participants,@NotBlank @Size(max=80) String idempotencyKey) {}
    public record Action(@NotBlank String action,@Size(max=500) String note) {}
    public record ResourceInput(@NotBlank @Size(max=40) @Pattern(regexp="[A-Za-z0-9-]+",message="资源编号只能包含字母、数字和短横线") String code,@NotBlank @Size(max=100) String name,@Pattern(regexp="LAB|EQUIPMENT") @NotNull String kind,@NotBlank @Size(max=40) String category,@NotBlank @Size(max=120) String location,@Min(1) @Max(200) int capacity,@Pattern(regexp="ACTIVE|MAINTENANCE") @NotNull String status,@NotBlank @Size(max=1000) String description,@NotNull @Size(max=400) String features) {}
    private final Db db;private final LabService service;private final DataSource dataSource;private final Clock clock;
    public ApiController(Db db,LabService service,DataSource dataSource,Clock clock) {this.db=db;this.service=service;this.dataSource=dataSource;this.clock=clock;}
    private long uid(Authentication a) {return ((Number)AuthController.current(db,a).get("id")).longValue();}
    private boolean admin(Authentication a) {return a.getAuthorities().stream().anyMatch(r->r.getAuthority().equals("ROLE_ADMIN"));}
    @GetMapping("/resources") Object resources(@RequestParam(required=false) String kind,@RequestParam(required=false) String q,@RequestParam(required=false) String category) {return service.resources(kind,q,category);}
    @GetMapping("/resources/{id}/schedule") Object schedule(@PathVariable long id,@RequestParam LocalDate date,Authentication a) {return service.schedule(id,date,uid(a),admin(a));}
    @GetMapping("/dashboard") Object dashboard(Authentication a) {return service.dashboard(uid(a),admin(a));}
    @PostMapping("/reservations") ResponseEntity<?> reserve(@Valid @RequestBody Booking b,Authentication a) {return ResponseEntity.status(201).body(service.create(uid(a),admin(a),b));}
    @GetMapping("/reservations") Object reservations(Authentication a,@RequestParam(defaultValue="mine") String scope,@RequestParam(required=false) String status,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int pageSize) {
        if(!Set.of("mine","pending","all").contains(scope) || page<1 || page>100000 || pageSize<1 || pageSize>100) throw new ApiError(400,"分页或查询范围不正确");
        return service.reservations(uid(a),admin(a),scope,status,page,pageSize);
    }
    @PostMapping("/reservations/{id}/action") Object action(@PathVariable long id,@Valid @RequestBody Action action,Authentication a) {return service.action(id,uid(a),admin(a),action.action(),action.note());}
    @PostMapping("/resources") @PreAuthorize("hasRole('ADMIN')") Object createResource(@Valid @RequestBody ResourceInput in,Authentication a) {return service.saveResource(null,uid(a),in);}
    @PutMapping("/resources/{id}") @PreAuthorize("hasRole('ADMIN')") Object updateResource(@PathVariable long id,@Valid @RequestBody ResourceInput in,Authentication a) {return service.saveResource(id,uid(a),in);}
    @GetMapping("/audit") @PreAuthorize("hasRole('ADMIN')") Object audit(@RequestParam(defaultValue="1") int page) {
        if(page<1 || page>100000) throw new ApiError(400,"分页不正确");
        return Map.of("items",db.rows("SELECT a.*,u.display_name FROM audit_log a LEFT JOIN app_user u ON a.actor_id=u.id ORDER BY a.id DESC LIMIT 15 OFFSET ?",(page-1)*15),"total",db.count("SELECT COUNT(*) FROM audit_log"));
    }
    @GetMapping("/reservations/export") ResponseEntity<byte[]> export(Authentication a,@RequestParam(defaultValue="mine") String scope) {
        if(!Set.of("mine","all").contains(scope)) throw new ApiError(400,"导出范围不正确");
        @SuppressWarnings("unchecked") var rows=(List<Map<String,Object>>)service.reservations(uid(a),admin(a),scope,null,1,10000).get("items");
        StringBuilder csv=new StringBuilder("\uFEFF预约编号,资源,申请人,开始时间,结束时间,状态,使用目的\r\n");
        for(var r:rows) {for(String key:List.of("id","resourceName","displayName","startAt","endAt","status","purpose")) {String cell=Objects.toString(r.get(key),"");if(cell.matches("^[=+@\\-].*")) cell="'"+cell;csv.append('"').append(cell.replace("\"","\"\"")).append("\",");}csv.setLength(csv.length()-1);csv.append("\r\n");}
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=reservations.csv").contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }
    @GetMapping("/teaching/status") Object teaching() throws Exception {
        try(var c=dataSource.getConnection()) {
            var meta=c.getMetaData();var out=new LinkedHashMap<String,Object>();
            String version=db.jdbc.queryForObject("SELECT version()",String.class);
            out.put("database",version!=null&&version.contains("openGauss")?"openGauss":meta.getDatabaseProductName());out.put("databaseVersion",version);out.put("driver",c.getClass().getName().contains("Hikari")?"org.opengauss.Driver":meta.getDriverName());out.put("driverVersion","6.0.0-og");
            out.put("serverTime",LocalDateTime.now(clock).toString());out.put("resourceCount",db.count("SELECT COUNT(*) FROM resource"));
            if(dataSource instanceof com.zaxxer.hikari.HikariDataSource h && h.getHikariPoolMXBean()!=null) out.put("pool",Map.of("active",h.getHikariPoolMXBean().getActiveConnections(),"idle",h.getHikariPoolMXBean().getIdleConnections(),"total",h.getHikariPoolMXBean().getTotalConnections(),"maximum",h.getMaximumPoolSize()));
            return out;
        }
    }
}
