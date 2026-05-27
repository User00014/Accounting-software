package com.accounting.app.config;

import com.accounting.app.dto.RegisterRequest;
import com.accounting.app.service.AuthService;
import com.accounting.app.service.CategoryService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "app.smoke-run", havingValue = "true")
public class SmokeCheckRunner implements CommandLineRunner {

    private final AuthService authService;
    private final CategoryService categoryService;
    private final ApplicationContext applicationContext;

    public SmokeCheckRunner(AuthService authService,
                            CategoryService categoryService,
                            ApplicationContext applicationContext) {
        this.authService = authService;
        this.categoryService = categoryService;
        this.applicationContext = applicationContext;
    }

    @Override
    public void run(String... args) {
        Map<String, Object> authPayload = authService.register(
                new RegisterRequest("smoke_user")
        );
        @SuppressWarnings("unchecked")
        Map<String, Object> userPayload = (Map<String, Object>) authPayload.get("user");
        Long userId = ((Number) userPayload.get("id")).longValue();
        List<Map<String, Object>> categories = categoryService.listCategories(userId);

        System.out.println("SMOKE_OK user=" + userPayload.get("accountName") + " categories=" + categories.size());
        System.exit(org.springframework.boot.SpringApplication.exit(applicationContext, () -> 0));
    }
}
