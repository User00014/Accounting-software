package com.accounting.app.controller;

import com.accounting.app.dto.AccountRequest;
import com.accounting.app.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public List<Map<String, Object>> list(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return accountService.listAccounts(userId);
    }

    @PostMapping
    public Map<String, Object> create(HttpServletRequest request, @Valid @RequestBody AccountRequest body) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return accountService.createAccount(userId, body);
    }
}
