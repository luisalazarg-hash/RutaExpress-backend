package com.rutaexpress.ms_envios.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ShipmentErrorResponseLoggingFilter extends OncePerRequestFilter {

    private static final Logger log =
            LoggerFactory.getLogger(ShipmentErrorResponseLoggingFilter.class);

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } finally {
            if ("PATCH".equals(request.getMethod())
                    || response.getStatus() >= HttpServletResponse.SC_BAD_REQUEST) {
                log.warn(
                        "Shipment HTTP trace: method={}, path={}, status={}, authorizationPresent={}",
                        request.getMethod(),
                        request.getRequestURI(),
                        response.getStatus(),
                        request.getHeader("Authorization") != null);
            }
        }
    }
}
