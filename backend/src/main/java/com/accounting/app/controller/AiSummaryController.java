package com.accounting.app.controller;

import com.accounting.app.dto.AiSummaryRequest;
import com.accounting.app.service.AiSummaryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiSummaryController {

    private final AiSummaryService aiSummaryService;

    public AiSummaryController(AiSummaryService aiSummaryService) {
        this.aiSummaryService = aiSummaryService;
    }

    @PostMapping("/summary")
    public Map<String, Object> summarize(HttpServletRequest servletRequest, @Valid @RequestBody AiSummaryRequest request) {
        Long userId = (Long) servletRequest.getAttribute("currentUserId");
        return aiSummaryService.summarize(userId, request);
    }
}
