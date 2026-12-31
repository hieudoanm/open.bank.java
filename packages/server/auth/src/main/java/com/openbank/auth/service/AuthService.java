package com.openbank.auth.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openbank.auth.api.AuthResponse;
import com.openbank.auth.api.LoginRequest;
import com.openbank.auth.api.RefreshRequest;
import com.openbank.auth.api.RegisterRequest;
import com.openbank.auth.domain.RefreshTokenEntity;
import com.openbank.auth.domain.UserEntity;
import com.openbank.auth.repository.RefreshTokenRepository;
import com.openbank.auth.repository.UserRepository;
import com.openbank.common.api.ApiException;
import com.openbank.common.config.JwtService;
import com.openbank.common.event.UserCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String userTopic;

    public AuthService(
            UserRepository users,
            RefreshTokenRepository refreshTokens,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${openbank.kafka.user-topic}") String userTopic
    ) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.userTopic = userTopic;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "Email is already registered");
        }
        String displayName = email.substring(0, Math.min(email.indexOf('@'), 120));
        UserEntity user = users.save(new UserEntity(
                email,
                passwordEncoder.encode(request.password()),
                displayName.isBlank() ? "Open Bank user" : displayName
        ));
        publishUserCreatedAfterCommit(user);
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        UserEntity user = users.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password");
        }
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        RefreshTokenEntity current = refreshTokens.findByTokenHash(hash(request.refreshToken()))
                .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token"));
        if (!current.isActive()) {
            throw ApiException.unauthorized("Invalid refresh token");
        }
        current.revoke();
        UserEntity user = users.findById(current.getUserId())
                .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token"));
        return issueTokens(user);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.findByTokenHash(hash(refreshToken)).ifPresent(RefreshTokenEntity::revoke);
    }

    private AuthResponse issueTokens(UserEntity user) {
        String refreshToken = newRefreshToken();
        refreshTokens.save(new RefreshTokenEntity(
                user.getId(),
                hash(refreshToken),
                Instant.now().plus(7, ChronoUnit.DAYS)
        ));
        return new AuthResponse(
                user.getId(),
                user.getAccountId(),
                jwtService.createAccessToken(user.getId(), user.getEmail()),
                refreshToken,
                "Bearer",
                jwtService.getAccessTokenSeconds()
        );
    }

    private void publishUserCreatedAfterCommit(UserEntity user) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                UserCreatedEvent event = new UserCreatedEvent(
                        UUID.randomUUID(),
                        user.getId(),
                        user.getAccountId(),
                        user.getEmail(),
                        Instant.now()
                );
                try {
                    kafkaTemplate.send(userTopic, user.getId().toString(), objectMapper.writeValueAsString(event));
                } catch (JsonProcessingException exception) {
                    log.error("Unable to serialize user-created event for {}", user.getId(), exception);
                }
            }
        });
    }

    private static String newRefreshToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
