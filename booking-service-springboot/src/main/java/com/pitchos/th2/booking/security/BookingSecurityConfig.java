package com.pitchos.th2.booking.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.LocalDateTime;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class BookingSecurityConfig {

    public record AuthenticatedUser(Long userId, String username, String role) {
        public boolean isStaffOrAdmin() {
            return "CHUSAN".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role);
        }
    }

    @Bean
    public SecurityFilterChain bookingSecurityFilterChain(
            HttpSecurity http,
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.issuer:pitchos-auth-service}") String issuer) throws Exception {

        Key key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

        OncePerRequestFilter jwtFilter = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                    throws ServletException, IOException {
                String header = req.getHeader("Authorization");
                if (header != null && header.startsWith("Bearer ")) {
                    try {
                        Claims claims = Jwts.parserBuilder()
                                .setSigningKey(key)
                                .requireIssuer(issuer)
                                .build()
                                .parseClaimsJws(header.substring(7))
                                .getBody();
                        Long userId = claims.get("userId", Number.class).longValue();
                        String username = claims.getSubject();
                        String role = String.valueOf(claims.get("role"));
                        AuthenticatedUser principal = new AuthenticatedUser(userId, username, role);
                        var auth = new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase())));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    } catch (Exception ignored) {
                        SecurityContextHolder.clearContext();
                    }
                }
                chain.doFilter(req, res);
            }
        };

        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info",
                                "/actuator/metrics", "/actuator/metrics/**",
                                "/swagger-ui/**", "/swagger-ui.html", "/api-docs/**",
                                "/api/v1/bookings/pitch-instance").permitAll()
                        // Tat ca API Booking deu bat buoc xac thuc JWT
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"timestamp\":\"" + LocalDateTime.now()
                                    + "\",\"status\":401,\"error\":\"Unauthorized\","
                                    + "\"message\":\"Thieu Bearer JWT hoac token khong hop le/het han\","
                                    + "\"path\":\"" + req.getRequestURI() + "\"}");
                        })
                        .accessDeniedHandler((req, res, e) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"timestamp\":\"" + LocalDateTime.now()
                                    + "\",\"status\":403,\"error\":\"Forbidden\","
                                    + "\"message\":\"Ban khong co quyen thuc hien hanh dong nay\","
                                    + "\"path\":\"" + req.getRequestURI() + "\"}");
                        }))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
