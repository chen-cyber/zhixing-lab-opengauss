package edu.ustb.lab;

import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    record Login(@NotBlank @Size(max=60) String username,@NotBlank @Size(max=200) String password) {}
    private final Db db;private final AuthenticationManager manager;private final SecurityContextRepository contexts;
    private final CookieCsrfTokenRepository csrf;private final Clock clock;
    private final Map<String,Deque<Instant>> attempts=new ConcurrentHashMap<>();
    public AuthController(Db db,AuthenticationManager manager,SecurityContextRepository contexts,CookieCsrfTokenRepository csrf,Clock clock) {
        this.db=db;this.manager=manager;this.contexts=contexts;this.csrf=csrf;this.clock=clock;
    }
    @GetMapping("/csrf") Map<String,String> token(CsrfToken token) {return Map.of("token",token.getToken(),"headerName",token.getHeaderName());}
    @PostMapping("/login") Map<String,Object> login(@Valid @RequestBody Login login,HttpServletRequest req,HttpServletResponse res) {
        checkRate(req.getRemoteAddr());
        try {
            Authentication authentication=manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(login.username().trim(),login.password()));
            req.getSession(true);req.changeSessionId();
            var context=SecurityContextHolder.createEmptyContext();context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);contexts.saveContext(context,req,res);
            csrf.saveToken(null,req,res);
            var user=current(db,authentication);db.audit(((Number)user.get("id")).longValue(),"LOGIN",null,"登录系统");
            return user;
        } catch(AuthenticationException e) {throw new ApiError(401,"账号或密码不正确");}
    }
    @GetMapping("/me") Map<String,Object> me(Authentication authentication) {return current(db,authentication);}
    public static Map<String,Object> current(Db db,Authentication auth) {
        return db.one("SELECT id,username,display_name,role,department FROM app_user WHERE username=?",auth.getName());
    }
    private void checkRate(String address) {
        Instant now=clock.instant();
        if(attempts.size()>5000) attempts.entrySet().removeIf(e -> e.getValue().isEmpty() || e.getValue().peekLast().isBefore(now.minusSeconds(60)));
        var bucket=attempts.computeIfAbsent(address,k->new ArrayDeque<>());
        synchronized(bucket) {
            while(!bucket.isEmpty() && bucket.peekFirst().isBefore(now.minusSeconds(60))) bucket.removeFirst();
            if(bucket.size()>=15) throw new ApiError(429,"登录尝试过于频繁，请一分钟后重试");
            bucket.addLast(now);
        }
    }
}
