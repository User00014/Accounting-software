package com.accounting.app.dto;

import jakarta.validation.constraints.Size;

public record AiSummaryRequest(
        @Size(max = 1000, message = "分析要求不能超过 1000 字")
        String prompt,

        String period,

        String month,

        String startDate,

        String endDate,

        @Size(max = 200, message = "API Key 不能超过 200 字")
        String apiKey
) {
}
