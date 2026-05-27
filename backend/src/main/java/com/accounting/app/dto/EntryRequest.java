package com.accounting.app.dto;

import com.accounting.app.domain.enums.EntryType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EntryRequest(
        @NotNull(message = "账目类型不能为空")
        EntryType type,

        @NotNull(message = "金额不能为空")
        @DecimalMin(value = "0.01", message = "金额必须大于 0")
        BigDecimal amount,

        @NotNull(message = "分类不能为空")
        Long categoryId,

        @NotNull(message = "账户不能为空")
        Long accountId,

        @NotNull(message = "日期不能为空")
        LocalDate transactionDate,

        @Size(max = 255, message = "备注不能超过 255 字")
        String note
) {
}
