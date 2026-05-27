package com.tokenplatform.auth.service;

import com.tokenplatform.auth.dto.AuthDtos;
import com.tokenplatform.auth.dto.AuthDtos.*;
import com.tokenplatform.auth.entity.Role;
import com.tokenplatform.auth.entity.User;
import com.tokenplatform.auth.repository.UserRepository;
import com.tokenplatform.auth.security.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /** Injected only when Redis is available; null otherwise. */
    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    /** In-memory fallback when Redis is absent (dev / no-Redis environments). */
    private final ConcurrentHashMap<String, String> tokenStore = new ConcurrentHashMap<>();

    private static final String REFRESH_TOKEN_PREFIX = "refresh_token:";

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    // ── Token store helpers (Redis-first, in-memory fallback) ──────────────────

    private void tokenSet(String key, String value, long ttlDays) {
        if (redisTemplate != null) {
            redisTemplate.opsForValue().set(key, value, ttlDays, TimeUnit.DAYS);
        } else {
            tokenStore.put(key, value);
        }
    }

    private String tokenGet(String key) {
        return redisTemplate != null
                ? redisTemplate.opsForValue().get(key)
                : tokenStore.get(key);
    }

    private void tokenDelete(String key) {
        if (redisTemplate != null) {
            redisTemplate.delete(key);
        } else {
            tokenStore.remove(key);
        }
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already taken");
        }

        User user = User.builder()
                .email(request.getEmail())
                .username(request.getUsername())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .isActive(true)
                .isVerified(false)
                .build();

        User saved = userRepository.save(user);
        log.info("New user registered: userId={} email={}", saved.getId(), saved.getEmail());
        return buildAuthResponse(saved);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmailOrUsername())
                .or(() -> userRepository.findByUsername(request.getEmailOrUsername()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        if (!user.getIsActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is disabled");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }

        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        return buildAuthResponse(user);
    }

    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();
        if (!jwtUtil.validateToken(refreshToken)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token");
        }

        Long userId = jwtUtil.extractUserId(refreshToken);
        String storedToken = tokenGet(REFRESH_TOKEN_PREFIX + userId);
        if (storedToken == null || !storedToken.equals(refreshToken)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token revoked");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        return buildAuthResponse(user);
    }

    public void logout(Long userId) {
        tokenDelete(REFRESH_TOKEN_PREFIX + userId);
        log.info("User logged out: userId={}", userId);
    }

    private AuthResponse buildAuthResponse(User user) {
        String role = user.getRoles().stream()
                .map(Role::getName)
                .findFirst()
                .orElse("ROLE_USER");

        String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getEmail(), role);
        String refreshToken = jwtUtil.generateRefreshToken(user.getId());

        // Store refresh token (Redis when available, in-memory fallback)
        tokenSet(REFRESH_TOKEN_PREFIX + user.getId(), refreshToken, 7);

        AuthResponse.UserInfo userInfo = new AuthResponse.UserInfo();
        userInfo.setId(user.getId());
        userInfo.setEmail(user.getEmail());
        userInfo.setUsername(user.getUsername());
        userInfo.setFullName(user.getFullName());
        userInfo.setRole(role);

        AuthResponse response = new AuthResponse();
        response.setAccessToken(accessToken);
        response.setRefreshToken(refreshToken);
        response.setExpiresIn(900);
        response.setUser(userInfo);
        return response;
    }

    @Transactional
    public void changePassword(Long userId, AuthDtos.ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        // Invalidate all existing refresh tokens so other sessions must re-login
        tokenDelete(REFRESH_TOKEN_PREFIX + userId);
        log.info("Password changed for userId={}", userId);
    }
}
