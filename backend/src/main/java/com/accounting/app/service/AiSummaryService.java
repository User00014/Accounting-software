package com.accounting.app.service;

import com.accounting.app.domain.LedgerEntry;
import com.accounting.app.domain.enums.EntryType;
import com.accounting.app.dto.AiSummaryRequest;
import com.accounting.app.repository.LedgerEntryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AiSummaryService {

    private static final int MAX_TOOL_ROUNDS = 3;

    private final ObjectMapper objectMapper;
    private HttpClient httpClient;
    private final DashboardService dashboardService;
    private final LedgerEntryRepository ledgerEntryRepository;

    @Value("${app.ai.deepseek.base-url:https://api.deepseek.com}")
    private String baseUrl;

    @Value("${app.ai.deepseek.api-key:}")
    private String apiKey;

    @Value("${app.ai.deepseek.model:deepseek-v4-flash}")
    private String model;

    public AiSummaryService(ObjectMapper objectMapper,
                            DashboardService dashboardService,
                            LedgerEntryRepository ledgerEntryRepository) {
        this.objectMapper = objectMapper;
        this.dashboardService = dashboardService;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> summarize(Long userId, AiSummaryRequest request) {
        String effectiveApiKey = resolveApiKey(request);
        if (effectiveApiKey.isBlank()) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("configured", false);
            payload.put("model", model);
            payload.put("message", "AI 工具调用流程已接好，请先在页面或应用配置中填写 DeepSeek API Key。");
            payload.put("toolDesign", List.of(
                    "overview：收支摘要、Top 分类、Top 支出。",
                    "large：大额收支。",
                    "structure：分类结构变化。",
                    "anomaly：异常候选。"
            ));
            return payload;
        }

        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", buildSystemPrompt()));
        messages.add(Map.of("role", "user", "content", buildUserPrompt(request)));

        List<Map<String, Object>> tools = buildTools();
        List<String> calledTools = new ArrayList<>();

        try {
            JsonNode message = requestChatCompletion(messages, tools, effectiveApiKey);
            int rounds = 0;
            while (hasToolCalls(message) && rounds < MAX_TOOL_ROUNDS) {
                rounds++;
                messages.add(objectMapper.convertValue(message, new TypeReference<>() {
                }));

                for (JsonNode toolCall : message.path("tool_calls")) {
                    String toolName = toolCall.path("function").path("name").asText("");
                    calledTools.add(toolName);
                    messages.add(Map.of(
                            "role", "tool",
                            "tool_call_id", toolCall.path("id").asText(),
                            "content", handleToolCall(userId, request, toolCall)
                    ));
                }

                message = requestChatCompletion(messages, tools, effectiveApiKey);
            }

            String content = message.path("content").asText("");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("configured", true);
            payload.put("model", model);
            payload.put("summary", content.isBlank() ? "AI 没有返回可展示的分析内容，请稍后重试。" : content);
            payload.put("analysisMode", "tool_call");
            payload.put("calledTools", calledTools.stream().distinct().toList());
            return payload;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI 服务请求失败");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI 服务请求被中断");
        }
    }

    private String buildSystemPrompt() {
        return """
                你是家庭账本分析助手。必须先调用工具，不编造数据。
                用中文简洁输出：一句结论，然后写收支概况、大额/异常、结构变化、建议。
                金额保留到元或两位小数；数据不足就直说。
                """;
    }

    private String buildUserPrompt(AiSummaryRequest request) {
        String userPrompt = request.prompt() == null || request.prompt().isBlank()
                ? "分析大额收支、整体支出、异常和结构变化。"
                : request.prompt().trim();
        return """
                要求：%s
                周期：%s，月份：%s，日期：%s 至 %s
                """.formatted(
                userPrompt,
                blankToDash(request.period()),
                blankToDash(request.month()),
                blankToDash(request.startDate()),
                blankToDash(request.endDate())
        );
    }

    private JsonNode requestChatCompletion(List<Map<String, Object>> messages,
                                           List<Map<String, Object>> tools,
                                           String effectiveApiKey) throws IOException, InterruptedException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("tools", tools);
        body.put("tool_choice", "auto");
        body.put("temperature", 0.2);
        body.put("max_tokens", 900);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl.replaceAll("/+$", "") + "/chat/completions"))
                .timeout(java.time.Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + effectiveApiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient().send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI 服务返回异常：" + response.statusCode());
        }
        return objectMapper.readTree(response.body()).path("choices").path(0).path("message");
    }

    private String resolveApiKey(AiSummaryRequest request) {
        if (request != null && request.apiKey() != null && !request.apiKey().isBlank()) {
            return request.apiKey().trim();
        }
        return apiKey == null ? "" : apiKey.trim();
    }

    private HttpClient httpClient() {
        if (httpClient == null) {
            httpClient = HttpClient.newBuilder()
                    .connectTimeout(java.time.Duration.ofSeconds(12))
                    .build();
        }
        return httpClient;
    }

    private boolean hasToolCalls(JsonNode message) {
        return message.path("tool_calls").isArray() && !message.path("tool_calls").isEmpty();
    }

    private String handleToolCall(Long userId, AiSummaryRequest request, JsonNode toolCall) throws JsonProcessingException {
        String name = toolCall.path("function").path("name").asText("");
        JsonNode arguments = parseArguments(toolCall);

        Map<String, Object> result = switch (name) {
            case "get_period_finance_overview" -> getPeriodFinanceOverview(userId, request, arguments);
            case "get_large_transactions" -> getLargeTransactions(userId, request, arguments);
            case "get_category_structure_change" -> getCategoryStructureChange(userId, request, arguments);
            case "get_anomaly_candidates" -> getAnomalyCandidates(userId, request, arguments);
            default -> Map.of("error", "未知工具：" + name);
        };
        return objectMapper.writeValueAsString(result);
    }

    private JsonNode parseArguments(JsonNode toolCall) throws JsonProcessingException {
        String rawArguments = toolCall.path("function").path("arguments").asText("{}");
        if (rawArguments == null || rawArguments.isBlank()) {
            rawArguments = "{}";
        }
        return objectMapper.readTree(rawArguments);
    }

    private Map<String, Object> getPeriodFinanceOverview(Long userId, AiSummaryRequest request, JsonNode arguments) {
        DateRange range = resolveRangeFrom(arguments, request);
        Map<String, Object> overview = dashboardService.overview(
                userId,
                argText(arguments, "period", request.period()),
                argText(arguments, "month", request.month()),
                range.start(),
                range.end()
        );
        return compactOverview(overview);
    }

    private Map<String, Object> compactOverview(Map<String, Object> overview) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("periodLabel", overview.get("periodLabel"));
        payload.put("startDate", overview.get("startDate"));
        payload.put("endDate", overview.get("endDate"));
        payload.put("summary", overview.get("summary"));
        payload.put("topCategories", topMaps(overview.get("categoryBreakdown"), 6,
                "name", "amount", "percent"));
        payload.put("topExpenses", topMaps(overview.get("topExpenses"), 5,
                "amount", "categoryName", "transactionDate", "note"));
        payload.put("recentTrend", recentMaps(overview.get("monthlyTrend"), 3,
                "month", "income", "expense", "net"));
        payload.put("highExpenseDays", highExpenseDays(overview.get("dailyTrend")));
        payload.put("insights", mapsOrStrings(overview.get("insights"), 3));
        return payload;
    }

    private Map<String, Object> getLargeTransactions(Long userId, AiSummaryRequest request, JsonNode arguments) {
        DateRange range = resolveRangeFrom(arguments, request);
        EntryType type = parseType(argText(arguments, "type", "EXPENSE"));
        int limit = clamp(arguments.path("limit").asInt(6), 1, 6);
        BigDecimal minAmount = arguments.hasNonNull("minAmount")
                ? BigDecimal.valueOf(arguments.path("minAmount").asDouble(0))
                : BigDecimal.ZERO;

        List<Map<String, Object>> entries = entriesInRange(userId, range).stream()
                .filter(entry -> type == null || entry.getType() == type)
                .filter(entry -> entry.getAmount().compareTo(minAmount) >= 0)
                .sorted(Comparator.comparing(LedgerEntry::getAmount).reversed())
                .limit(limit)
                .map(this::entryPayload)
                .toList();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("startDate", range.start());
        payload.put("endDate", range.end());
        payload.put("type", type == null ? "ALL" : type.name());
        payload.put("minAmount", minAmount);
        payload.put("entries", entries);
        return payload;
    }

    private Map<String, Object> getCategoryStructureChange(Long userId, AiSummaryRequest request, JsonNode arguments) {
        DateRange currentRange = resolveRangeFrom(arguments, request);
        DateRange previousRange = previousRange(currentRange);
        EntryType type = parseType(argText(arguments, "type", "EXPENSE"));

        List<LedgerEntry> currentEntries = entriesInRange(userId, currentRange);
        List<LedgerEntry> previousEntries = entriesInRange(userId, previousRange);
        Map<String, BigDecimal> current = sumByCategory(currentEntries, type);
        Map<String, BigDecimal> previous = sumByCategory(previousEntries, type);
        BigDecimal currentTotal = sumByType(currentEntries, type);
        BigDecimal previousTotal = sumByType(previousEntries, type);

        LinkedHashSet<String> categoryNames = new LinkedHashSet<>();
        categoryNames.addAll(current.keySet());
        categoryNames.addAll(previous.keySet());

        List<Map<String, Object>> changes = categoryNames.stream()
                .map(name -> {
                    BigDecimal currentAmount = current.getOrDefault(name, BigDecimal.ZERO);
                    BigDecimal previousAmount = previous.getOrDefault(name, BigDecimal.ZERO);
                    BigDecimal changeAmount = currentAmount.subtract(previousAmount);
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("categoryName", name);
                    payload.put("currentAmount", currentAmount);
                    payload.put("previousAmount", previousAmount);
                    payload.put("changeAmount", changeAmount);
                    payload.put("changeRate", ratio(changeAmount, previousAmount));
                    payload.put("currentPercent", percent(currentAmount, currentTotal));
                    payload.put("previousPercent", percent(previousAmount, previousTotal));
                    payload.put("trend", categoryTrend(currentAmount, previousAmount));
                    return payload;
                })
                .sorted((left, right) -> ((BigDecimal) right.get("changeAmount")).abs()
                        .compareTo(((BigDecimal) left.get("changeAmount")).abs()))
                .limit(6)
                .toList();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", type == null ? "ALL" : type.name());
        payload.put("currentStartDate", currentRange.start());
        payload.put("currentEndDate", currentRange.end());
        payload.put("previousStartDate", previousRange.start());
        payload.put("previousEndDate", previousRange.end());
        payload.put("currentTotal", currentTotal);
        payload.put("previousTotal", previousTotal);
        payload.put("totalChangeRate", ratio(currentTotal.subtract(previousTotal), previousTotal));
        payload.put("changes", changes);
        return payload;
    }

    private Map<String, Object> getAnomalyCandidates(Long userId, AiSummaryRequest request, JsonNode arguments) {
        DateRange range = resolveRangeFrom(arguments, request);
        DateRange previous = previousRange(range);
        List<LedgerEntry> entries = entriesInRange(userId, range);
        List<LedgerEntry> previousEntries = entriesInRange(userId, previous);
        List<Map<String, Object>> candidates = new ArrayList<>();

        addLargeExpenseCandidates(entries, candidates);
        addDailySpikeCandidates(entries, previousEntries, candidates);
        addCategorySpikeCandidates(entries, previousEntries, candidates);
        addDuplicateCandidates(entries, candidates);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("startDate", range.start());
        payload.put("endDate", range.end());
        payload.put("previousStartDate", previous.start());
        payload.put("previousEndDate", previous.end());
        payload.put("candidateCount", candidates.size());
        payload.put("candidates", candidates.stream().limit(8).toList());
        return payload;
    }

    private void addLargeExpenseCandidates(List<LedgerEntry> entries, List<Map<String, Object>> candidates) {
        List<LedgerEntry> expenses = entries.stream()
                .filter(entry -> entry.getType() == EntryType.EXPENSE)
                .toList();
        BigDecimal total = sumByType(expenses, EntryType.EXPENSE);
        BigDecimal average = expenses.isEmpty()
                ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(expenses.size()), 2, RoundingMode.HALF_UP);

        expenses.stream()
                .sorted(Comparator.comparing(LedgerEntry::getAmount).reversed())
                .limit(5)
                .filter(entry -> average.compareTo(BigDecimal.ZERO) == 0
                        || entry.getAmount().compareTo(average.multiply(BigDecimal.valueOf(2))) >= 0
                        || candidates.size() < 3)
                .forEach(entry -> {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("kind", "LARGE_EXPENSE");
                    payload.put("reason", "单笔支出明显偏大");
                    payload.put("entry", entryPayload(entry));
                    payload.put("averageExpenseEntry", average);
                    candidates.add(payload);
                });
    }

    private void addDailySpikeCandidates(List<LedgerEntry> entries,
                                         List<LedgerEntry> previousEntries,
                                         List<Map<String, Object>> candidates) {
        Map<LocalDate, BigDecimal> daily = sumDailyExpense(entries);
        BigDecimal previousExpense = sumByType(previousEntries, EntryType.EXPENSE);
        BigDecimal previousDailyAverage = previousExpense.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : previousExpense.divide(BigDecimal.valueOf(Math.max(1, activeDays(previousEntries))), 2, RoundingMode.HALF_UP);

        daily.entrySet().stream()
                .sorted(Map.Entry.<LocalDate, BigDecimal>comparingByValue().reversed())
                .limit(4)
                .filter(item -> previousDailyAverage.compareTo(BigDecimal.ZERO) == 0
                        || item.getValue().compareTo(previousDailyAverage.multiply(BigDecimal.valueOf(2))) >= 0)
                .forEach(item -> {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("kind", "DAILY_SPIKE");
                    payload.put("reason", "单日支出高于上一周期日均支出");
                    payload.put("date", item.getKey());
                    payload.put("amount", item.getValue());
                    payload.put("previousDailyAverage", previousDailyAverage);
                    candidates.add(payload);
                });
    }

    private void addCategorySpikeCandidates(List<LedgerEntry> entries,
                                            List<LedgerEntry> previousEntries,
                                            List<Map<String, Object>> candidates) {
        Map<String, BigDecimal> current = sumByCategory(entries, EntryType.EXPENSE);
        Map<String, BigDecimal> previous = sumByCategory(previousEntries, EntryType.EXPENSE);
        current.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .limit(6)
                .filter(item -> {
                    BigDecimal previousAmount = previous.getOrDefault(item.getKey(), BigDecimal.ZERO);
                    return previousAmount.compareTo(BigDecimal.ZERO) == 0
                            || ratio(item.getValue().subtract(previousAmount), previousAmount).compareTo(BigDecimal.valueOf(80)) >= 0;
                })
                .forEach(item -> {
                    BigDecimal previousAmount = previous.getOrDefault(item.getKey(), BigDecimal.ZERO);
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("kind", previousAmount.compareTo(BigDecimal.ZERO) == 0 ? "NEW_CATEGORY_EXPENSE" : "CATEGORY_SPIKE");
                    payload.put("reason", previousAmount.compareTo(BigDecimal.ZERO) == 0 ? "上一周期没有该分类支出" : "分类支出较上一周期显著上升");
                    payload.put("categoryName", item.getKey());
                    payload.put("currentAmount", item.getValue());
                    payload.put("previousAmount", previousAmount);
                    payload.put("changeRate", ratio(item.getValue().subtract(previousAmount), previousAmount));
                    candidates.add(payload);
                });
    }

    private void addDuplicateCandidates(List<LedgerEntry> entries, List<Map<String, Object>> candidates) {
        Map<String, List<LedgerEntry>> grouped = new LinkedHashMap<>();
        entries.forEach(entry -> grouped.computeIfAbsent(duplicateKey(entry), ignored -> new ArrayList<>()).add(entry));

        grouped.values().stream()
                .filter(group -> group.size() > 1)
                .limit(3)
                .forEach(group -> {
                    LedgerEntry first = group.get(0);
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("kind", "POSSIBLE_DUPLICATE");
                    payload.put("reason", "同一天、同账户、同分类、同金额出现多笔记录");
                    payload.put("count", group.size());
                    payload.put("sample", entryPayload(first));
                    candidates.add(payload);
                });
    }

    private List<LedgerEntry> entriesInRange(Long userId, DateRange range) {
        return ledgerEntryRepository.findByUserIdOrderByTransactionDateDescIdDesc(userId).stream()
                .filter(entry -> inRange(entry, range))
                .toList();
    }

    private Map<String, Object> entryPayload(LedgerEntry entry) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", entry.getType());
        payload.put("amount", entry.getAmount());
        payload.put("date", entry.getTransactionDate());
        payload.put("category", entry.getCategory().getName());
        payload.put("account", entry.getAccount().getName());
        String note = shorten(entry.getNote(), 40);
        if (!note.isBlank()) {
            payload.put("note", note);
        }
        return payload;
    }

    private List<Map<String, Object>> topMaps(Object source, int limit, String... fields) {
        return maps(source).stream()
                .limit(limit)
                .map(item -> pickFields(item, fields))
                .toList();
    }

    private List<Map<String, Object>> recentMaps(Object source, int limit, String... fields) {
        List<Map<String, Object>> items = maps(source);
        return items.stream()
                .skip(Math.max(0, items.size() - limit))
                .map(item -> pickFields(item, fields))
                .toList();
    }

    private List<Map<String, Object>> highExpenseDays(Object source) {
        return maps(source).stream()
                .filter(item -> asBigDecimal(item.get("expense")).compareTo(BigDecimal.ZERO) > 0)
                .sorted((left, right) -> asBigDecimal(right.get("expense")).compareTo(asBigDecimal(left.get("expense"))))
                .limit(5)
                .map(item -> pickFields(item, "date", "expense"))
                .toList();
    }

    private Map<String, Object> pickFields(Map<String, Object> source, String... fields) {
        Map<String, Object> payload = new LinkedHashMap<>();
        for (String field : fields) {
            Object value = source.get(field);
            if (value instanceof String text) {
                value = shorten(text, 40);
            }
            if (value != null && !(value instanceof String text && text.isBlank())) {
                payload.put(field, value);
            }
        }
        return payload;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> maps(Object source) {
        if (!(source instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> (Map<String, Object>) item)
                .toList();
    }

    private List<String> mapsOrStrings(Object source, int limit) {
        if (!(source instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(String::valueOf)
                .limit(limit)
                .toList();
    }

    private BigDecimal asBigDecimal(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return BigDecimal.ZERO;
    }

    private String shorten(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength) + "...";
    }

    private Map<String, BigDecimal> sumByCategory(List<LedgerEntry> entries, EntryType type) {
        Map<String, BigDecimal> grouped = new LinkedHashMap<>();
        entries.stream()
                .filter(entry -> type == null || entry.getType() == type)
                .forEach(entry -> grouped.merge(entry.getCategory().getName(), entry.getAmount(), BigDecimal::add));
        return grouped;
    }

    private Map<LocalDate, BigDecimal> sumDailyExpense(List<LedgerEntry> entries) {
        Map<LocalDate, BigDecimal> grouped = new LinkedHashMap<>();
        entries.stream()
                .filter(entry -> entry.getType() == EntryType.EXPENSE)
                .forEach(entry -> grouped.merge(entry.getTransactionDate(), entry.getAmount(), BigDecimal::add));
        return grouped;
    }

    private BigDecimal sumByType(List<LedgerEntry> entries, EntryType type) {
        return entries.stream()
                .filter(entry -> type == null || entry.getType() == type)
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private int activeDays(List<LedgerEntry> entries) {
        return new LinkedHashSet<>(entries.stream().map(LedgerEntry::getTransactionDate).toList()).size();
    }

    private String duplicateKey(LedgerEntry entry) {
        return entry.getTransactionDate() + "|"
                + entry.getType() + "|"
                + entry.getAmount() + "|"
                + entry.getCategory().getId() + "|"
                + entry.getAccount().getId();
    }

    private String categoryTrend(BigDecimal current, BigDecimal previous) {
        if (previous.compareTo(BigDecimal.ZERO) == 0 && current.compareTo(BigDecimal.ZERO) > 0) {
            return "NEW";
        }
        if (previous.compareTo(BigDecimal.ZERO) > 0 && current.compareTo(BigDecimal.ZERO) == 0) {
            return "REMOVED";
        }
        BigDecimal changeRate = ratio(current.subtract(previous), previous);
        if (changeRate.compareTo(BigDecimal.valueOf(20)) > 0) {
            return "UP";
        }
        if (changeRate.compareTo(BigDecimal.valueOf(-20)) < 0) {
            return "DOWN";
        }
        return "STABLE";
    }

    private BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return numerator.multiply(BigDecimal.valueOf(100))
                .divide(denominator, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal percent(BigDecimal amount, BigDecimal total) {
        return ratio(amount, total);
    }

    private DateRange resolveRangeFrom(JsonNode arguments, AiSummaryRequest request) {
        String period = argText(arguments, "period", request.period());
        String month = argText(arguments, "month", request.month());
        LocalDate startDate = parseDate(argText(arguments, "startDate", request.startDate()));
        LocalDate endDate = parseDate(argText(arguments, "endDate", request.endDate()));
        return resolveRange(period, month, startDate, endDate);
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
                : parseMonth(month, YearMonth.now()).atDay(1);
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

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank() || "-".equals(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private YearMonth parseMonth(String value, YearMonth fallback) {
        if (value == null || value.isBlank() || "-".equals(value)) {
            return fallback;
        }
        try {
            return YearMonth.parse(value);
        } catch (DateTimeParseException ignored) {
            return fallback;
        }
    }

    private EntryType parseType(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value)) {
            return null;
        }
        try {
            return EntryType.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return EntryType.EXPENSE;
        }
    }

    private String argText(JsonNode arguments, String field, String fallback) {
        if (arguments == null || !arguments.hasNonNull(field) || arguments.path(field).asText().isBlank()) {
            return fallback;
        }
        return arguments.path(field).asText();
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private String blankToDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private List<Map<String, Object>> buildTools() {
        return List.of(
                toolSpec("get_period_finance_overview",
                        "收支摘要、Top分类、Top支出、近月趋势。",
                        commonProperties()),
                toolSpec("get_large_transactions",
                        "大额收入或支出。",
                        withExtraProperties(commonProperties(), Map.of(
                                "type", enumProperty("类型", List.of("EXPENSE", "INCOME", "ALL")),
                                "limit", numberProperty("最多6条"),
                                "minAmount", numberProperty("最低金额")
                        ))),
                toolSpec("get_category_structure_change",
                        "分类结构环比变化。",
                        withExtraProperties(commonProperties(), Map.of(
                                "type", enumProperty("类型", List.of("EXPENSE", "INCOME", "ALL"))
                        ))),
                toolSpec("get_anomaly_candidates",
                        "异常候选：大额、单日/分类突增、疑似重复。",
                        commonProperties())
        );
    }

    private Map<String, Object> toolSpec(String name, String description, Map<String, Object> properties) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", properties);
        parameters.put("required", List.of());

        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", name);
        function.put("description", description);
        function.put("parameters", parameters);

        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("type", "function");
        tool.put("function", function);
        return tool;
    }

    private Map<String, Object> commonProperties() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("period", enumProperty("周期", List.of("WEEK", "MONTH", "QUARTER", "YEAR", "CUSTOM")));
        properties.put("month", stringProperty("yyyy-MM"));
        properties.put("startDate", stringProperty("yyyy-MM-dd"));
        properties.put("endDate", stringProperty("yyyy-MM-dd"));
        return properties;
    }

    private Map<String, Object> withExtraProperties(Map<String, Object> base, Map<String, Object> extra) {
        Map<String, Object> merged = new LinkedHashMap<>(base);
        merged.putAll(extra);
        return merged;
    }

    private Map<String, Object> stringProperty(String description) {
        return Map.of("type", "string", "description", description);
    }

    private Map<String, Object> numberProperty(String description) {
        return Map.of("type", "number", "description", description);
    }

    private Map<String, Object> enumProperty(String description, List<String> values) {
        Map<String, Object> property = new LinkedHashMap<>();
        property.put("type", "string");
        property.put("description", description);
        property.put("enum", values);
        return property;
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }
}
