package com.example.subject_competition_management_system.security;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DebugFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        System.out.println(">>> [DebugFilter] Request: " + req.getMethod() + " " + req.getRequestURI());
        String authHeader = req.getHeader("Authorization");
        if (authHeader != null) {
            System.out.println(">>> [DebugFilter] Auth Header: " + authHeader.substring(0, Math.min(authHeader.length(), 20)) + "...");
        } else {
            System.out.println(">>> [DebugFilter] No Auth Header");
        }
        chain.doFilter(request, response);
    }
}
