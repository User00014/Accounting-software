package com.accounting.app.service;

import com.accounting.app.domain.Account;
import com.accounting.app.domain.Category;
import com.accounting.app.domain.LedgerEntry;
import com.accounting.app.domain.User;
import com.accounting.app.domain.enums.EntryType;
import com.accounting.app.dto.EntryRequest;
import com.accounting.app.repository.AccountRepository;
import com.accounting.app.repository.CategoryRepository;
import com.accounting.app.repository.LedgerEntryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class EntryService {

    private final LedgerEntryRepository ledgerEntryRepository;
    private final CategoryRepository categoryRepository;
    private final AccountRepository accountRepository;
    private final AuthService authService;

    public EntryService(LedgerEntryRepository ledgerEntryRepository,
                        CategoryRepository categoryRepository,
                        AccountRepository accountRepository,
                        AuthService authService) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.categoryRepository = categoryRepository;
        this.accountRepository = accountRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listEntries(Long userId,
                                                 String period,
                                                 String month,
                                                 LocalDate startDate,
                                                 LocalDate endDate,
                                                 EntryType type,
                                                 String categoryKeyword,
                                                 String accountKeyword,
                                                 String noteKeyword,
                                                 String keyword) {
        DateRange range = resolveRange(period, month, startDate, endDate);
        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String normalizedCategory = normalizeKeyword(categoryKeyword);
        String normalizedAccount = normalizeKeyword(accountKeyword);
        String normalizedNote = normalizeKeyword(noteKeyword);

        return ledgerEntryRepository.findByUserIdOrderByTransactionDateDescIdDesc(userId).stream()
                .filter(entry -> !entry.getTransactionDate().isBefore(range.start()) && !entry.getTransactionDate().isAfter(range.end()))
                .filter(entry -> type == null || entry.getType() == type)
                .filter(entry -> normalizedCategory.isBlank() || safeContains(entry.getCategory().getName(), normalizedCategory))
                .filter(entry -> normalizedAccount.isBlank() || safeContains(entry.getAccount().getName(), normalizedAccount))
                .filter(entry -> normalizedNote.isBlank() || safeContains(entry.getNote(), normalizedNote))
                .filter(entry -> normalizedKeyword.isBlank()
                        || safeContains(entry.getNote(), normalizedKeyword)
                        || safeContains(entry.getCategory().getName(), normalizedKeyword)
                        || safeContains(entry.getAccount().getName(), normalizedKeyword))
                .map(this::toEntryPayload)
                .toList();
    }

    @Transactional
    public Map<String, Object> createEntry(Long userId, EntryRequest request) {
        User user = authService.getUserById(userId);
        Category category = getCategory(userId, request.categoryId());
        Account account = getAccount(userId, request.accountId());
        validateEntryType(request.type(), category);

        LedgerEntry entry = new LedgerEntry();
        entry.setUser(user);
        entry.setCategory(category);
        entry.setAccount(account);
        entry.setType(request.type());
        entry.setAmount(request.amount());
        entry.setTransactionDate(request.transactionDate());
        entry.setNote(blankToNull(request.note()));

        return toEntryPayload(ledgerEntryRepository.save(entry));
    }

    @Transactional
    public Map<String, Object> updateEntry(Long userId, Long entryId, EntryRequest request) {
        LedgerEntry entry = ledgerEntryRepository.findByIdAndUserId(entryId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "账目不存在"));
        Category category = getCategory(userId, request.categoryId());
        Account account = getAccount(userId, request.accountId());
        validateEntryType(request.type(), category);

        entry.setCategory(category);
        entry.setAccount(account);
        entry.setType(request.type());
        entry.setAmount(request.amount());
        entry.setTransactionDate(request.transactionDate());
        entry.setNote(blankToNull(request.note()));

        return toEntryPayload(ledgerEntryRepository.save(entry));
    }

    @Transactional
    public void deleteEntry(Long userId, Long entryId) {
        LedgerEntry entry = ledgerEntryRepository.findByIdAndUserId(entryId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "账目不存在"));
        ledgerEntryRepository.delete(entry);
    }

    private Category getCategory(Long userId, Long categoryId) {
        return categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类不存在"));
    }

    private Account getAccount(Long userId, Long accountId) {
        return accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "账户不存在"));
    }

    private void validateEntryType(EntryType requestType, Category category) {
        if (category.getType() != requestType) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类类型与账目类型不匹配");
        }
    }

    private Map<String, Object> toEntryPayload(LedgerEntry entry) {
        return Map.of(
                "id", entry.getId(),
                "type", entry.getType(),
                "amount", entry.getAmount(),
                "note", entry.getNote() == null ? "" : entry.getNote(),
                "transactionDate", entry.getTransactionDate(),
                "category", Map.of(
                        "id", entry.getCategory().getId(),
                        "name", entry.getCategory().getName(),
                        "color", entry.getCategory().getColor(),
                        "icon", entry.getCategory().getIcon()
                ),
                "account", Map.of(
                        "id", entry.getAccount().getId(),
                        "name", entry.getAccount().getName(),
                        "type", entry.getAccount().getType()
                ),
                "createdAt", entry.getCreatedAt()
        );
    }

    private boolean safeContains(String source, String keyword) {
        return source != null && source.toLowerCase(Locale.ROOT).contains(keyword);
    }

    private String normalizeKeyword(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private DateRange resolveRange(String period, String month, LocalDate startDate, LocalDate endDate) {
        String normalizedPeriod = period == null || period.isBlank() ? "MONTH" : period.toUpperCase(Locale.ROOT);
        if ("CUSTOM".equals(normalizedPeriod)) {
            LocalDate start = startDate == null ? LocalDate.now().withDayOfMonth(1) : startDate;
            LocalDate end = endDate == null ? start : endDate;
            return start.isAfter(end) ? new DateRange(end, start) : new DateRange(start, end);
        }

        LocalDate anchor = startDate != null
                ? startDate
                : (month == null || month.isBlank() ? LocalDate.now() : YearMonth.parse(month).atDay(1));
        YearMonth targetMonth = YearMonth.from(anchor);
        return switch (normalizedPeriod) {
            case "WEEK" -> new DateRange(
                    anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                    anchor.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            );
            case "QUARTER" -> {
                int quarterStartMonth = ((targetMonth.getMonthValue() - 1) / 3) * 3 + 1;
                YearMonth quarterStart = YearMonth.of(targetMonth.getYear(), quarterStartMonth);
                YearMonth quarterEnd = quarterStart.plusMonths(2);
                yield new DateRange(quarterStart.atDay(1), quarterEnd.atEndOfMonth());
            }
            case "YEAR" -> new DateRange(LocalDate.of(targetMonth.getYear(), 1, 1), LocalDate.of(targetMonth.getYear(), 12, 31));
            default -> new DateRange(targetMonth.atDay(1), targetMonth.atEndOfMonth());
        };
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }
}
