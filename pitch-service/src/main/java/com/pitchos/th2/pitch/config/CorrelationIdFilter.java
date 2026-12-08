package com.pitchos.th2.pitch.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);
    public static final String HEADER = "X-Correlation-ID";

    @Value("${pitchos.instance-id:pitch-1}")
    private String instanceId;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String cid = req.getHeader(HEADER);
        if (cid == null || cid.isBlank()) {
            cid = UUID.randomUUID().toString();
        }
        MDC.put("correlationId", cid);
        res.setHeader(HEADER, cid);
        long start = System.currentTimeMillis();
        try {
            chain.doFilter(req, res);
        } finally {
            long durationMs = System.currentTimeMillis() - start;
            log.info("[instance={}] {} {} -> status={} duration={}ms",
                    instanceId, req.getMethod(), req.getRequestURI(), res.getStatus(), durationMs);
            MDC.clear();
        }
    }
}
