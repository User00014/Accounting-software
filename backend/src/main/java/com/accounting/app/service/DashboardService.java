package com.accounting.app.service;

import com.accounting.app.domain.Account;
import com.accounting.app.domain.LedgerEntry;
import com.accounting.app.domain.enums.EntryType;
import com.accounting.app.repository.AccountRepository;
import com.accounting.app.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final String[] WEEKDAY_LABELS = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    private final LedgerEntryRepository ledgerEntryRepository;
    private final AccountRepository accountRepository;

    public DashboardService(LedgerEntryRepository ledgerEntryRepository, AccountRepository accountRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> overview(Long userId, String period, String month, LocalDate startDate, LocalDate endDate) {
        DateRange range = resolveRange(period, month, startDate, endDate);
        DateRange previousRange = previousRange(range);
        YearMonth currentMonth = YearMonth.from(range.end());

        List<LedgerEntry> allEntries = ledgerEntryRepository.findByUserIdOrderByTransactionDateDescIdDesc(userId);
        List<LedgerEntry> rangeEntries = allEntries.stream()
                .filter(entry -> inRange(entry, range))
                .toList();
        List<LedgerEntry> previousEntries = allEntries.stream()
                .filter(entry -> inRange(entry, previousRange))
                .toList();

        BigDecimal monthIncome = sumByType(rangeEntries, EntryType.INCOME);
        BigDecimal monthExpense = sumByType(rangeEntries, EntryType.EXPENSE);
        BigDecimal monthNet = monthIncome.subtract(monthExpense);
        BigDecimal previousExpense = sumByType(previousEntries, EntryType.EXPENSE);
        BigDecimal expenseChangeRate = ratio(monthExpense.subtract(previousExpense), previousExpense);
        BigDecimal savingRate = ratio(monthNet, monthIncome);
        int activeDays = new LinkedHashSet<>(rangeEntries.stream().map(LedgerEntry::getTransactionDate).toList()).size();
        BigDecimal avgDailyExpense = activeDays == 0
                ? BigDecimal.ZERO
                : monthExpense.divide(BigDecimal.valueOf(activeDays), 2, RoundingMode.HALF_UP);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("month", currentMonth.toString());
        payload.put("period", normalizePeriod(period));
        payload.put("startDate", range.start());
        payload.put("endDate", range.end());
        payload.put("periodLabel", buildPeriodLabel(range, normalizePeriod(period)));
        payload.put("summary", buildSummary(userId, allEntries, rangeEntries, monthIncome, monthExpense, monthNet,
                previousExpense, expenseChangeRate, savingRate, avgDailyExpense, activeDays));
        payload.put("recentEntries", buildRecentEntries(rangeEntries));
        payload.put("categoryBreakdown", buildCategoryBreakdown(rangeEntries, monthExpense));
        payload.put("monthlyTrend", buildMonthlyTrend(allEntries, currentMonth));
        payload.put("dailyTrend", buildDailyTrend(rangeEntries, range));
        payload.put("dailyExpenseExtremes", buildDailyExpenseExtremes(rangeEntries));
        payload.put("weekdayBreakdown", buildWeekdayBreakdown(rangeEntries, monthExpense));
        payload.put("accountDistribution", buildAccountDistribution(userId, allEntries));
        payload.put("topExpenses", buildTopExpenses(rangeEntries));
        payload.put("insights", buildInsights(rangeEntries, monthIncome, monthExpense, monthNet, expenseChangeRate, activeDays));
        return payload;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> latestMonth(Long userId) {
        YearMonth latest = ledgerEntryRepository.findByUserIdOrderByTransactionDateDescIdDesc(userId).stream()
                .map(entry -> YearMonth.from(entry.getTransactionDate()))
                .max(Comparator.naturalOrder())
                .orElse(YearMonth.now());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("month", latest.toString());
        return payload;
    }

    private Map<String, Object> buildSummary(Long userId,
                                             List<LedgerEntry> allEntries,
                                             List<LedgerEntry> monthEntries,
                                             BigDecimal monthIncome,
                                             BigDecimal monthExpense,
                                             BigDecimal monthNet,
                                             BigDecimal previousExpense,
                                             BigDecimal expenseChangeRate,
                                             BigDecimal savingRate,
                                             BigDecimal avgDailyExpense,
                                             int activeDays) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("income", monthIncome);
        summary.put("expense", monthExpense);
        summary.put("net", monthNet);
        summary.put("totalAsset", totalAsset(userId, allEntries));
        summary.put("entryCount", monthEntries.size());
        summary.put("activeDays", activeDays);
        summary.put("avgDailyExpense", avgDailyExpense);
        summary.put("savingRate", savingRate);
        summary.put("previousExpense", previousExpense);
        summary.put("expenseChangeRate", expenseChangeRate);
        summary.put("largestExpense", largestExpense(monthEntries));
        return summary;
    }

    private List<Map<String, Object>> buildRecentEntries(List<LedgerEntry> monthEntries) {
        return monthEntries.stream()
                .sorted(Comparator.comparing(LedgerEntry::getTransactionDate).reversed()
                        .thenComparing(LedgerEntry::getId).reversed())
                .limit(6)
                .map(entry -> {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("id", entry.getId());
                    payload.put("type", entry.getType());
                    payload.put("amount", entry.getAmount());
                    payload.put("transactionDate", entry.getTransactionDate());
                    payload.put("categoryName", entry.getCategory().getName());
                    payload.put("categoryColor", entry.getCategory().getColor());
                    payload.put("accountName", entry.getAccount().getName());
                    payload.put("note", entry.getNote() == null ? "" : entry.getNote());
                    return payload;
                })
                .toList();
    }

    private BigDecimal totalAsset(Long userId, List<LedgerEntry> allEntries) {
        List<Account> accounts = accountRepository.findByUserIdOrderByIdAsc(userId);
        BigDecimal openingBalance = accounts.stream()
                .map(Account::getOpeningBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal incomes = sumByType(allEntries, EntryType.INCOME);
        BigDecimal expenses = sumByType(allEntries, EntryType.EXPENSE);
        return openingBalance.add(incomes).subtract(expenses);
    }

    private BigDecimal largestExpense(List<LedgerEntry> monthEntries) {
        return monthEntries.stream()
                .filter(entry -> entry.getType() == EntryType.EXPENSE)
                .map(LedgerEntry::getAmount)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
    }

    private BigDecimal sumByType(List<LedgerEntry> entries, EntryType type) {
        return entries.stream()
                .filter(entry -> entry.getType() == type)
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return numerator.multiply(BigDecimal.valueOf(100))
                .divide(denominator, 1, RoundingMode.HALF_UP);
    }

    private List<Map<String, Object>> buildCategoryBreakdown(List<LedgerEntry> monthEntries, BigDecimal monthExpense) {
        Map<String, BigDecimal> grouped = new LinkedHashMap<>();
        Map<String, String> colors = new LinkedHashMap<>();

        monthEntries.stream()
                .filter(entry -> entry.getType() == EntryType.EXPENSE)
                .forEach(entry -> {
                    String categoryName = entry.getCategory().getName();
                    grouped.merge(categoryName, entry.getAmount(), BigDecimal::add);
                    colors.put(categoryName, entry.getCategory().getColor());
                });

        return grouped.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(item -> {
                    BigDecimal percent = monthExpense.compareTo(BigDecimal.ZERO) == 0
                            ? BigDecimal.ZERO
                            : item.getValue().multiply(BigDecimal.valueOf(100))
                            .divide(monthExpense, 1, RoundingMode.HALF_UP);
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("name", item.getKey());
                    payload.put("amount", item.getValue());
                    payload.put("percent", percent);
                    payload.put("color", colors.get(item.getKey()));
                    return payload;
                })
                .toList();
    }

    private List<Map<String, Object>> buildMonthlyTrend(List<LedgerEntry> allEntries, YearMonth currentMonth) {
        List<YearMonth> lastSixMonths = new ArrayList<>();
        YearMonth cursor = currentMonth.minusMonths(5);
        for (int i = 0; i < 6; i++) {
            lastSixMonths.add(cursor.plusMonths(i));
        }

        return lastSixMonths.stream().map(month -> {
            List<LedgerEntry> entries = allEntries.stream()
                    .filter(entry -> YearMonth.from(entry.getTransactionDate()).equals(month))
                    .toList();
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("month", month.format(MONTH_FORMATTER));
            payload.put("income", sumByType(entries, EntryType.INCOME));
            payload.put("expense", sumByType(entries, EntryType.EXPENSE));
            payload.put("net", sumByType(entries, EntryType.INCOME).subtract(sumByType(entries, EntryType.EXPENSE)));
            return payload;
        }).toList();
    }

    private List<Map<String, Object>> buildDailyTrend(List<LedgerEntry> monthEntries, DateRange range) {
        List<Map<String, Object>> dailyTrend = new ArrayList<>();
        for (LocalDate date = range.start(); !date.isAfter(range.end()); date = date.plusDays(1)) {
            LocalDate currentDate = date;
            List<LedgerEntry> entries = monthEntries.stream()
                    .filter(entry -> entry.getTransactionDate().equals(currentDate))
                    .toList();
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("date", currentDate.toString());
            payload.put("label", currentDate.getMonthValue() + "/" + currentDate.getDayOfMonth());
            payload.put("income", sumByType(entries, EntryType.INCOME));
            payload.put("expense", sumByType(entries, EntryType.EXPENSE));
            dailyTrend.add(payload);
        }
        return dailyTrend;
    }

    private Map<String, Object> buildDailyExpenseExtremes(List<LedgerEntry> monthEntries) {
        Map<LocalDate, BigDecimal> grouped = new LinkedHashMap<>();
        monthEntries.stream()
                .filter(entry -> entry.getType() == EntryType.EXPENSE)
                .forEach(entry -> grouped.merge(entry.getTransactionDate(), entry.getAmount(), BigDecimal::add));

        List<Map.Entry<LocalDate, BigDecimal>> expenseDays = grouped.entrySet().stream()
                .filter(item -> item.getValue().compareTo(BigDecimal.ZERO) > 0)
                .toList();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("maxExpenseDay", expenseDays.stream()
                .max(Map.Entry.<LocalDate, BigDecimal>comparingByValue()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(this::dailyExpensePayload)
                .orElse(null));
        payload.put("minExpenseDay", expenseDays.stream()
                .min(Map.Entry.<LocalDate, BigDecimal>comparingByValue()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(this::dailyExpensePayload)
                .orElse(null));
        return payload;
    }

    private Map<String, Object> dailyExpensePayload(Map.Entry<LocalDate, BigDecimal> item) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("date", item.getKey());
        payload.put("label", item.getKey().getMonthValue() + "/" + item.getKey().getDayOfMonth());
        payload.put("expense", item.getValue());
        return payload;
    }

    private List<Map<String, Object>> buildWeekdayBreakdown(List<LedgerEntry> monthEntries, BigDecimal monthExpense) {
        Map<DayOfWeek, BigDecimal> grouped = new LinkedHashMap<>();
        for (DayOfWeek dayOfWeek : DayOfWeek.values()) {
            grouped.put(dayOfWeek, BigDecimal.ZERO);
        }

        monthEntries.stream()
                .filter(entry -> entry.getType() == EntryType.EXPENSE)
                .forEach(entry -> grouped.merge(entry.getTransactionDate().getDayOfWeek(), entry.getAmount(), BigDecimal::add));

        return grouped.entrySet().stream().map(item -> {
            BigDecimal percent = monthExpense.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : item.getValue().multiply(BigDecimal.valueOf(100))
                    .divide(monthExpense, 1, RoundingMode.HALF_UP);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("label", WEEKDAY_LABELS[item.getKey().getValue() - 1]);
            payload.put("amount", item.getValue());
            payload.put("percent", percent);
            return payload;
        }).toList();
    }

    private List<Map<String, Object>> buildAccountDistribution(Long userId, List<LedgerEntry> allEntries) {
        Map<Long, BigDecimal> netByAccount = new LinkedHashMap<>();
        allEntries.forEach(entry -> {
            BigDecimal signedAmount = entry.getType() == EntryType.INCOME
                    ? entry.getAmount()
                    : entry.getAmount().negate();
            netByAccount.merge(entry.getAccount().getId(), signedAmount, BigDecimal::add);
        });

        return accountRepository.findByUserIdOrderByIdAsc(userId).stream()
                .map(account -> {
                    BigDecimal currentBalance = account.getOpeningBalance()
                            .add(netByAccount.getOrDefault(account.getId(), BigDecimal.ZERO));
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("id", account.getId());
                    payload.put("name", account.getName());
                    payload.put("type", account.getType());
                    payload.put("balance", currentBalance);
                    return payload;
                })
                .sorted((left, right) -> ((BigDecimal) right.get("balance")).compareTo((BigDecimal) left.get("balance")))
                .toList();
    }

    private List<Map<String, Object>> buildTopExpenses(List<LedgerEntry> monthEntries) {
        return monthEntries.stream()
                .filter(entry -> entry.getType() == EntryType.EXPENSE)
                .sorted(Comparator.comparing(LedgerEntry::getAmount).reversed())
                .limit(5)
                .map(entry -> {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("id", entry.getId());
                    payload.put("amount", entry.getAmount());
                    payload.put("categoryName", entry.getCategory().getName());
                    payload.put("transactionDate", entry.getTransactionDate());
                    payload.put("note", entry.getNote() == null ? "" : entry.getNote());
                    return payload;
                })
                .toList();
    }

    private List<String> buildInsights(List<LedgerEntry> monthEntries,
                                       BigDecimal monthIncome,
                                       BigDecimal monthExpense,
                                       BigDecimal monthNet,
                                       BigDecimal expenseChangeRate,
                                       int activeDays) {
        List<String> insights = new ArrayList<>();

        if (monthExpense.compareTo(BigDecimal.ZERO) == 0 && monthIncome.compareTo(BigDecimal.ZERO) == 0) {
            insights.add("这个月还没有形成有效账本数据，可以先记录几笔真实消费，统计会很快丰富起来。");
            return insights;
        }

        if (monthNet.compareTo(BigDecimal.ZERO) >= 0) {
            insights.add("本月结余为正，当前收支状态比较健康，可以继续观察储蓄率是否稳定。");
        } else {
            insights.add("本月支出已经超过收入，建议优先关注高频消费分类和大额支出。");
        }

        if (expenseChangeRate.compareTo(BigDecimal.ZERO) > 0) {
            insights.add("和上个月相比，本月支出有明显上升，最近几天的消费节奏值得再看一眼。");
        } else if (expenseChangeRate.compareTo(BigDecimal.ZERO) < 0) {
            insights.add("本月支出比上个月更克制，当前的消费控制是有效的。");
        }

        Map<String, Object> topCategory = buildCategoryBreakdown(monthEntries, monthExpense).stream().findFirst().orElse(null);
        if (topCategory != null) {
            insights.add("当前支出占比最高的是“" + topCategory.get("name") + "”，通常是本月最值得重点优化的一项。");
        }

        if (activeDays <= 5) {
            insights.add("本月记账天数还比较少，如果想让分析更可信，建议保持按天记录。");
        }

        return insights.stream().limit(4).toList();
    }

    private DateRange resolveRange(String period, String month, LocalDate startDate, LocalDate endDate) {
        String normalizedPeriod = normalizePeriod(period);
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

    private DateRange previousRange(DateRange range) {
        long days = ChronoUnit.DAYS.between(range.start(), range.end()) + 1;
        LocalDate previousEnd = range.start().minusDays(1);
        return new DateRange(previousEnd.minusDays(days - 1), previousEnd);
    }

    private boolean inRange(LedgerEntry entry, DateRange range) {
        return !entry.getTransactionDate().isBefore(range.start()) && !entry.getTransactionDate().isAfter(range.end());
    }

    private String normalizePeriod(String period) {
        if (period == null || period.isBlank()) {
            return "MONTH";
        }
        String normalized = period.toUpperCase();
        return switch (normalized) {
            case "WEEK", "MONTH", "QUARTER", "YEAR", "CUSTOM" -> normalized;
            default -> "MONTH";
        };
    }

    private String buildPeriodLabel(DateRange range, String period) {
        return switch (period) {
            case "WEEK" -> range.start() + " 至 " + range.end();
            case "QUARTER" -> range.start().getYear() + " Q" + ((range.start().getMonthValue() - 1) / 3 + 1);
            case "YEAR" -> String.valueOf(range.start().getYear());
            case "CUSTOM" -> range.start() + " 至 " + range.end();
            default -> YearMonth.from(range.start()).toString();
        };
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }
}
