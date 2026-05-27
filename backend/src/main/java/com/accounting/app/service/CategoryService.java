package com.accounting.app.service;

import com.accounting.app.domain.Category;
import com.accounting.app.domain.User;
import com.accounting.app.dto.CategoryRequest;
import com.accounting.app.repository.CategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final AuthService authService;

    public CategoryService(CategoryRepository categoryRepository, AuthService authService) {
        this.categoryRepository = categoryRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCategories(Long userId) {
        return categoryRepository.findByUserIdOrderByTypeAscIdAsc(userId).stream()
                .map(this::toPayload)
                .toList();
    }

    @Transactional
    public Map<String, Object> createCategory(Long userId, CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.findByUserIdAndNameIgnoreCaseAndType(userId, name, request.type()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "同类型分类已存在");
        }

        User user = authService.getUserById(userId);
        Category category = new Category();
        category.setUser(user);
        category.setName(name);
        category.setType(request.type());
        category.setColor(request.color() == null || request.color().isBlank() ? "#64748b" : request.color());
        category.setIcon(request.icon() == null || request.icon().isBlank() ? name.substring(0, 1) : request.icon().trim());
        category.setParentName(blankToNull(request.parentName()));
        category.setGroupCategory(false);
        category.setBuiltIn(false);
        return toPayload(categoryRepository.save(category));
    }

    private Map<String, Object> toPayload(Category category) {
        boolean groupCategory = isGroupCategory(category);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", category.getId());
        payload.put("name", category.getName());
        payload.put("displayName", displayName(category.getName()));
        payload.put("type", category.getType());
        payload.put("color", category.getColor());
        payload.put("icon", category.getIcon());
        payload.put("builtIn", category.getBuiltIn());
        payload.put("parentName", category.getParentName());
        payload.put("groupCategory", groupCategory);
        payload.put("selectable", !groupCategory);
        return payload;
    }

    private boolean isGroupCategory(Category category) {
        return Boolean.TRUE.equals(category.getGroupCategory()) || isLegacyGroupName(category.getName());
    }

    private String displayName(String name) {
        if (isLegacyGroupName(name)) {
            return name.substring(1, name.length() - 1);
        }
        return name;
    }

    private boolean isLegacyGroupName(String name) {
        return name != null && name.length() > 2 && name.startsWith("<") && name.endsWith(">");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
