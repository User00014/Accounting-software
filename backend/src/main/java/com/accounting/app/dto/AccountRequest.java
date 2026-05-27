package com.accounting.app.dto;

import com.accounting.app.domain.enums.AccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AccountRequest(
        @NotBlank(message = "账户名称不能为空")
        @Size(max = 80, message = "账户名称不能超过 80 字")
        String name,

        @NotNull(message = "账户类型不能为空")
        AccountType type,

        @NotNull(message = "初始余额不能为空")
        @DecimalMin(value = "-9999999999.99", message = "初始余额超出范围")
        BigDecimal openingBalance
) {
}
