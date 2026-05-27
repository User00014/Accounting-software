package com.accounting.app.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "账户名不能为空")
        String accountName
) {
}
