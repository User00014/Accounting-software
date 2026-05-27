package com.accounting.app.service;

import com.accounting.app.domain.Account;
import com.accounting.app.domain.Category;
import com.accounting.app.domain.User;
import com.accounting.app.domain.enums.AccountType;
import com.accounting.app.domain.enums.EntryType;
import com.accounting.app.repository.AccountRepository;
import com.accounting.app.repository.CategoryRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class SeedService {

    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;

    public SeedService(AccountRepository accountRepository, CategoryRepository categoryRepository) {
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
    }

    public void createStarterDataForUser(User user) {
        Account account = new Account();
        account.setUser(user);
        account.setName("日常账户");
        account.setType(AccountType.DIGITAL_WALLET);
        account.setOpeningBalance(BigDecimal.ZERO);
        account.setDefault(true);
        accountRepository.save(account);

        List<Category> categories = List.of(
                buildCategory(user, "餐饮", EntryType.EXPENSE, "#f59e0b", "餐"),
                buildCategory(user, "交通", EntryType.EXPENSE, "#3b82f6", "行"),
                buildCategory(user, "购物", EntryType.EXPENSE, "#ef4444", "购"),
                buildCategory(user, "住房", EntryType.EXPENSE, "#8b5cf6", "住"),
                buildCategory(user, "娱乐", EntryType.EXPENSE, "#14b8a6", "乐"),
                buildCategory(user, "医疗", EntryType.EXPENSE, "#10b981", "医"),
                buildCategory(user, "工资", EntryType.INCOME, "#22c55e", "薪"),
                buildCategory(user, "兼职", EntryType.INCOME, "#06b6d4", "副"),
                buildCategory(user, "红包", EntryType.INCOME, "#fb7185", "礼")
        );
        categoryRepository.saveAll(categories);
    }

    private Category buildCategory(User user, String name, EntryType type, String color, String icon) {
        Category category = new Category();
        category.setUser(user);
        category.setName(name);
        category.setType(type);
        category.setColor(color);
        category.setIcon(icon);
        category.setBuiltIn(true);
        return category;
    }
}
