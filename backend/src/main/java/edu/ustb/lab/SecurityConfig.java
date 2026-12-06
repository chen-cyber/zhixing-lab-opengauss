package edu.ustb.lab;

import org.springframework.context.annotation.*;
import org.springframework.security.authentication.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.*;
import org.springframework.security.web.csrf.*;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() {return new BCryptPasswordEncoder(12);}
    @Bean UserDetailsService userDetails(Db db) {
        return username -> {
            var users=db.rows("SELECT username,password_hash,role FROM app_user WHERE username=?",username);
            if(users.isEmpty()) throw new UsernameNotFoundException("Invalid credentials");
            var u=users.get(0);
            return User.withUsername((String)u.get("username")).password((String)u.get("passwordHash")).roles((String)u.get("role")).build();
        };
    }
    @Bean AuthenticationManager authenticationManager(UserDetailsService users,PasswordEncoder encoder) {
        var provider=new org.springframework.security.authentication.dao.DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);return new ProviderManager(provider);
    }
    @Bean SecurityContextRepository contexts() {return new HttpSessionSecurityContextRepository();}
    @Bean CookieCsrfTokenRepository csrfRepository() {
        var repository=CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieCustomizer(c -> c.sameSite("Lax").path("/"));return repository;
    }
    @Bean SecurityFilterChain security(HttpSecurity http,SecurityContextRepository contexts,CookieCsrfTokenRepository csrf) throws Exception {
        return http
            .csrf(c -> c.csrfTokenRepository(csrf).csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .securityContext(c -> c.securityContextRepository(contexts))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/","/index.html","/assets/**","/favicon.svg","/error","/api/auth/csrf","/api/auth/login","/actuator/health","/actuator/health/**").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req,res,ex) -> {res.setStatus(401);res.setContentType("application/json;charset=UTF-8");res.getWriter().write("{\"message\":\"请先登录\"}");})
                .accessDeniedHandler((req,res,ex) -> {res.setStatus(403);res.setContentType("application/json;charset=UTF-8");res.getWriter().write("{\"message\":\"请求未获授权，请刷新页面后重试\"}");}))
            .logout(l -> l.logoutUrl("/api/auth/logout").invalidateHttpSession(true).deleteCookies("JSESSIONID","XSRF-TOKEN")
                .logoutSuccessHandler((req,res,auth) -> {res.setContentType("application/json");res.getWriter().write("{\"ok\":true}");}))
            .headers(h -> h
                .contentSecurityPolicy(c -> c.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'"))
                .referrerPolicy(c -> c.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
            .build();
    }
}
