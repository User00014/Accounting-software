package com.accounting.app.config;

import com.accounting.app.domain.AuthToken;
import com.accounting.app.repository.AuthTokenRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;
import java.util.Map;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final AuthTokenRepository authTokenRepository;

    public AuthInterceptor(AuthTokenRepository authTokenRepository) {
        this.authTokenRepository = authTokenRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            writeUnauthorized(response, "请先登录");
            return false;
        }

        String tokenValue = authorization.substring(7).trim();
        AuthToken authToken = authTokenRepository.findByTokenAndExpiresAtAfter(tokenValue, LocalDateTime.now())
                .orElse(null);
        if (authToken == null) {
            writeUnauthorized(response, "登录状态已失效，请重新登录");
            return false;
        }

        request.setAttribute("currentUserId", authToken.getUser().getId());
        return true;
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("""
                {"status":401,"message":"%s"}
                """.formatted(message).trim());
    }
}
