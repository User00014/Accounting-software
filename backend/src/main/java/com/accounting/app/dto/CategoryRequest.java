package com.accounting.app.dto;

import com.accounting.app.domain.enums.EntryType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "分类名称不能为空")
        @Size(max = 50, message = "分类名称不能超过 50 字")
        String name,

        @NotNull(message = "分类类型不能为空")
        EntryType type,

        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "颜色必须是十六进制颜色")
        String color,

        @Size(max = 8, message = "图标不能超过 8 字")
        String icon,

        @Size(max = 50, message = "父分类名称不能超过 50 字")
        String parentName
) {
}
