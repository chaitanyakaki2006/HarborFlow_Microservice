package com.harborflow.yard.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class YardInstanceHeaderFilter extends OncePerRequestFilter {

    private final String instanceName;

    public YardInstanceHeaderFilter(
            @Value("${spring.application.name:yard-service}") String applicationName,
            @Value("${server.port:8083}") int serverPort) {
        this.instanceName = applicationName + ":" + serverPort;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        response.setHeader("X-Yard-Instance", instanceName);
        filterChain.doFilter(request, response);
    }
}
