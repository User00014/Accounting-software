package com.accounting.app.controller;

import com.accounting.app.domain.enums.EntryType;
import com.accounting.app.dto.EntryRequest;
import com.accounting.app.service.EntryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/entries")
public class EntryController {

    private final EntryService entryService;

    public EntryController(EntryService entryService) {
        this.entryService = entryService;
    }

    @GetMapping
    public List<Map<String, Object>> list(HttpServletRequest request,
                                          @RequestParam(required = false) String period,
                                          @RequestParam(required = false) String month,
                                          @RequestParam(required = false) LocalDate startDate,
                                          @RequestParam(required = false) LocalDate endDate,
                                          @RequestParam(required = false) EntryType type,
                                          @RequestParam(required = false) String categoryKeyword,
                                          @RequestParam(required = false) String accountKeyword,
                                          @RequestParam(required = false) String noteKeyword,
                                          @RequestParam(required = false) String keyword) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return entryService.listEntries(userId, period, month, startDate, endDate, type,
                categoryKeyword, accountKeyword, noteKeyword, keyword);
    }

    @PostMapping
    public Map<String, Object> create(HttpServletRequest request, @Valid @RequestBody EntryRequest body) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return entryService.createEntry(userId, body);
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(HttpServletRequest request,
                                      @PathVariable Long id,
                                      @Valid @RequestBody EntryRequest body) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return entryService.updateEntry(userId, id, body);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(HttpServletRequest request, @PathVariable Long id) {
        Long userId = (Long) request.getAttribute("currentUserId");
        entryService.deleteEntry(userId, id);
        return Map.of("success", true);
    }
}
