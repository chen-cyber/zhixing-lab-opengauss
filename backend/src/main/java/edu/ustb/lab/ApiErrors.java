package edu.ustb.lab;

import java.util.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.slf4j.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.stereotype.Component;

@RestControllerAdvice
public class ApiErrors {
    private static final Logger log=LoggerFactory.getLogger(ApiErrors.class);
    @ExceptionHandler(ApiError.class) ResponseEntity<?> domain(ApiError e,HttpServletRequest req) {return body(e.status,e.getMessage(),req);}
    @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<?> validation(MethodArgumentNotValidException e,HttpServletRequest req) {
        return body(400,e.getBindingResult().getAllErrors().get(0).getDefaultMessage(),req);
    }
    @ExceptionHandler({IllegalArgumentException.class,org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    ResponseEntity<?> invalid(Exception e,HttpServletRequest req) {return body(400,"请求格式不正确，请检查填写内容",req);}
    @ExceptionHandler(DataIntegrityViolationException.class) ResponseEntity<?> conflict(Exception e,HttpServletRequest req) {return body(409,"数据发生冲突，请刷新后重试；资源编号不能重复",req);}
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class) ResponseEntity<?> forbidden(Exception e,HttpServletRequest req) {return body(403,"没有执行此操作的权限",req);}
    @ExceptionHandler(Exception.class) ResponseEntity<?> unexpected(Exception e,HttpServletRequest req) {log.error("Request failed [{}]",req.getAttribute("requestId"),e);return body(500,"服务暂时不可用，请稍后重试",req);}
    private ResponseEntity<?> body(int status,String message,HttpServletRequest req) {return ResponseEntity.status(status).body(Map.of("message",message,"requestId",Objects.toString(req.getAttribute("requestId"),"")));}
}

@Component
class RequestIdFilter extends OncePerRequestFilter {
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
        String id=UUID.randomUUID().toString();req.setAttribute("requestId",id);res.setHeader("X-Request-ID",id);
        chain.doFilter(req,res);
    }
}
