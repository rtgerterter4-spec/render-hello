package com.example.hellox.config;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class LoginInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (Boolean.TRUE.equals(request.getSession(false) == null ? null : request.getSession(false).getAttribute("authenticated"))) return true;
        if (request.getRequestURI().startsWith("/api/")) { response.sendError(401); }
        else { response.sendRedirect("/"); }
        return false;
    }
}
