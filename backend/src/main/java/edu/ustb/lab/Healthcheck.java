package edu.ustb.lab;

import java.net.*;
import java.nio.charset.StandardCharsets;

/** Standalone JDK-only container probe, independent of the Spring class loader. */
public class Healthcheck {
    public static void main(String[] args) {
        try {
            var c=(HttpURLConnection)new URI("http://127.0.0.1:"+System.getenv().getOrDefault("PORT","8080")+"/actuator/health/readiness").toURL().openConnection();
            c.setConnectTimeout(2500);c.setReadTimeout(2500);
            if(c.getResponseCode()==200 && new String(c.getInputStream().readAllBytes(),StandardCharsets.UTF_8).contains("\"UP\"")) System.exit(0);
        } catch(Exception ignored) { /* Docker records the non-zero exit without exposing internals. */ }
        System.exit(1);
    }
}
