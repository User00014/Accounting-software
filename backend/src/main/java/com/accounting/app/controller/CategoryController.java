package com.accounting.app.controller;

import com.accounting.app.dto.CategoryRequest;
import com.accounting.app.service.CategoryService;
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
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<Map<String, Object>> list(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return categoryService.listCategories(userId);
    }

    @PostMapping
    public Map<String, Object> create(HttpServletRequest request, @Valid @RequestBody CategoryRequest body) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return categoryService.createCategory(userId, body);
    }
}
