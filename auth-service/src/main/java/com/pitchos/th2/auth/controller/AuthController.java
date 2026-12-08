package com.pitchos.th2.auth.controller;

import com.pitchos.th2.auth.entity.UserAccount;
import com.pitchos.th2.auth.repository.UserAccountRepository;
import com.pitchos.th2.auth.security.JwtService;
import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(UserAccountRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostConstruct
    public void seedDemoUsers() {
        if (userRepository.count() > 0) return;
        String demoHash = passwordEncoder.encode("DemoPassword123!");
        userRepository.saveAll(List.of(
                new UserAccount("user01", demoHash, "USER", true, "Nguyen Van A (Khach 1)"),
                new UserAccount("user02", demoHash, "USER", true, "Tran Thi B (Khach 2)"),
                new UserAccount("chusan01", demoHash, "CHUSAN", true, "Le Chu San"),
                new UserAccount("admin01", demoHash, "ADMIN", true, "Quan Tri Vien PitchOS"),
                new UserAccount("locked01", demoHash, "USER", false, "Tai khoan bi khoa")
        ));
        log.info("Da nap 5 tai khoan mau PitchOS (mat khau duoc bam BCrypt, khong in mat khau ra log)");
    }

    public record LoginRequest(
            @NotBlank(message = "username khong duoc de trong") String username,
            @NotBlank(message = "password khong duoc de trong") String password) {}

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotBlank String fullName) {}

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        UserAccount user = userRepository.findByUsername(req.username().trim()).orElse(null);

        // Thong bao loi chung, KHONG tiet lo tai khoan co ton tai hay khong
        if (user == null || !user.isActive() || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            log.warn("Dang nhap that bai cho username={}", req.username());
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("timestamp", LocalDateTime.now().toString());
            err.put("status", 401);
            err.put("error", "Unauthorized");
            err.put("message", "Thong tin dang nhap khong hop le hoac tai khoan bi vo hieu hoa");
            err.put("path", "/api/v1/auth/login");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(err);
        }

        String token = jwtService.generateToken(user.getId(), user.getUsername(), user.getRole());
        log.info("Dang nhap thanh cong: userId={} username={} role={}", user.getId(), user.getUsername(), user.getRole());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accessToken", token);
        body.put("tokenType", "Bearer");
        body.put("expiresIn", jwtService.getExpirationSeconds());
        body.put("userId", user.getId());
        body.put("username", user.getUsername());
        body.put("role", user.getRole());
        return ResponseEntity.ok(body);
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody RegisterRequest req) {
        if (userRepository.existsByUsername(req.username().trim())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "status", 409, "error", "Conflict", "message", "Ten dang nhap da ton tai"));
        }
        UserAccount saved = userRepository.save(new UserAccount(
                req.username().trim(),
                passwordEncoder.encode(req.password()),
                "USER",
                true,
                req.fullName().trim()));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", saved.getId(),
                "username", saved.getUsername(),
                "role", saved.getRole(),
                "active", saved.isActive()));
    }

    @GetMapping("/me")
    public ResponseEntity<Object> me(Authentication authentication) {
        return ResponseEntity.ok(authentication.getPrincipal());
    }
}
