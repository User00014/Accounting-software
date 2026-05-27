package com.accounting.app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "账户名不能为空")
        @Size(min = 2, max = 20, message = "账户名长度需为 2-20 位")
        @Pattern(regexp = "^[\\p{L}\\p{N}_-]+$", message = "账户名仅支持中文、字母、数字、下划线和短横线")
        String accountName
) {
}
