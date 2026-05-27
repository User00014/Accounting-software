package com.accounting.app.service;

import com.accounting.app.domain.AuthToken;
import com.accounting.app.domain.User;
import com.accounting.app.dto.LoginRequest;
import com.accounting.app.dto.RegisterRequest;
import com.accounting.app.repository.AuthTokenRepository;
import com.accounting.app.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final AuthTokenRepository authTokenRepository;
    private final SeedService seedService;

    @Value("${app.auth.token-expire-days:14}")
    private long tokenExpireDays;

    public AuthService(UserRepository userRepository,
                       AuthTokenRepository authTokenRepository,
                       SeedService seedService) {
        this.userRepository = userRepository;
        this.authTokenRepository = authTokenRepository;
        this.seedService = seedService;
    }

    @Transactional
    public Map<String, Object> register(RegisterRequest request) {
        String accountName = request.accountName().trim();
        if (userRepository.existsByUsername(accountName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "账户名已存在");
        }

        User user = new User();
        user.setUsername(accountName);
        user.setDisplayName(accountName);
        user.setPasswordSalt("LOCAL_ONLY");
        user.setPasswordHash("LOCAL_ONLY");
        userRepository.save(user);

        seedService.createStarterDataForUser(user);
        AuthToken token = issueToken(user);
        return buildAuthPayload(user, token.getToken());
    }

    @Transactional
    public Map<String, Object> login(LoginRequest request) {
        User user = userRepository.findByUsername(request.accountName().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账户不存在，请先注册"));

        AuthToken token = issueToken(user);
        return buildAuthPayload(user, token.getToken());
    }

    public Map<String, Object> me(Long userId) {
        User user = getUserById(userId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", user.getId());
        payload.put("accountName", user.getUsername());
        payload.put("displayName", user.getDisplayName());
        payload.put("createdAt", user.getCreatedAt());
        return payload;
    }

    public List<Map<String, Object>> listAccountOptions() {
        return userRepository.findAllByOrderByUsernameAsc().stream()
                .map(user -> {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("id", user.getId());
                    payload.put("accountName", user.getUsername());
                    payload.put("displayName", user.getDisplayName());
                    return payload;
                })
                .toList();
    }

    public User getUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在"));
    }

    private AuthToken issueToken(User user) {
        AuthToken authToken = new AuthToken();
        authToken.setUser(user);
        authToken.setToken(UUID.randomUUID().toString().replace("-", ""));
        authToken.setExpiresAt(LocalDateTime.now().plusDays(tokenExpireDays));
        return authTokenRepository.save(authToken);
    }

    private Map<String, Object> buildAuthPayload(User user, String token) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("token", token);
        Map<String, Object> userPayload = new LinkedHashMap<>();
        userPayload.put("id", user.getId());
        userPayload.put("accountName", user.getUsername());
        userPayload.put("displayName", user.getDisplayName());
        payload.put("user", userPayload);
        return payload;
    }
}
