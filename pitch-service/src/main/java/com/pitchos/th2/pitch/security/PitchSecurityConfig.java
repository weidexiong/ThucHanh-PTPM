package com.pitchos.th2.pitch.security;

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
import org.springframework.http.HttpMethod;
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
public class PitchSecurityConfig {

    @Bean
    public SecurityFilterChain pitchSecurityFilterChain(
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
                        String username = claims.getSubject();
                        String role = String.valueOf(claims.get("role"));
                        var auth = new UsernamePasswordAuthenticationToken(
                                username,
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
                        // API tra cuu san bong cong khai (tuong tu tra cuu chuyen bay trong TH5)
                        .requestMatchers(HttpMethod.GET, "/api/v1/pitches/**", "/api/v2/pitches/**", "/api/v1/instance-info").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info",
                                "/actuator/metrics", "/actuator/metrics/**",
                                "/swagger-ui/**", "/swagger-ui.html", "/api-docs/**").permitAll()
                        // API quan ly san (POST/PUT/PATCH/DELETE) bat buoc dang nhap & dung role CHUSAN/ADMIN
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"timestamp\":\"" + LocalDateTime.now()
                                    + "\",\"status\":401,\"error\":\"Unauthorized\","
                                    + "\"message\":\"Can dang nhap voi Bearer JWT hop le\","
                                    + "\"path\":\"" + req.getRequestURI() + "\"}");
                        })
                        .accessDeniedHandler((req, res, e) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"timestamp\":\"" + LocalDateTime.now()
                                    + "\",\"status\":403,\"error\":\"Forbidden\","
                                    + "\"message\":\"Chi vai tro CHUSAN hoac ADMIN moi duoc quan ly san bong\","
                                    + "\"path\":\"" + req.getRequestURI() + "\"}");
                        }))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
