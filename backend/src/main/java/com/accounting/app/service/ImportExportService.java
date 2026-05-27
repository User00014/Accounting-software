package com.accounting.app.service;

import com.accounting.app.domain.Account;
import com.accounting.app.domain.Category;
import com.accounting.app.domain.LedgerEntry;
import com.accounting.app.domain.User;
import com.accounting.app.domain.enums.AccountType;
import com.accounting.app.domain.enums.EntryType;
import com.accounting.app.repository.AccountRepository;
import com.accounting.app.repository.CategoryRepository;
import com.accounting.app.repository.LedgerEntryRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class ImportExportService {

    private static final DateTimeFormatter EXPORT_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final List<String> CATEGORY_COLORS = List.of(
            "#d57544", "#1f9d68", "#3b82f6", "#a855f7", "#f59e0b", "#14b8a6", "#ef4444", "#64748b"
    );
    private final LedgerEntryRepository ledgerEntryRepository;
    private final CategoryRepository categoryRepository;
    private final AccountRepository accountRepository;
    private final AuthService authService;
    private final ObjectMapper objectMapper;

    public ImportExportService(LedgerEntryRepository ledgerEntryRepository,
                               CategoryRepository categoryRepository,
                               AccountRepository accountRepository,
                               AuthService authService,
                               ObjectMapper objectMapper) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.categoryRepository = categoryRepository;
        this.accountRepository = accountRepository;
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Map<String, Object> importFiles(Long userId, MultipartFile[] files, String mappingJson) {
        if (files == null || files.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择至少一个 CSV 文件");
        }

        User user = authService.getUserById(userId);
        Map<String, String> mapping = parseMapping(mappingJson);
        ImportContext context = new ImportContext(userId);
        List<CsvFile> parsedFiles = parseFiles(files);

        parsedFiles.stream()
                .filter(file -> file.kind() == CsvKind.CATEGORY)
                .forEach(file -> importCategories(user, file, context));
        parsedFiles.stream()
                .filter(file -> file.kind() == CsvKind.ACCOUNT)
                .forEach(file -> importAccounts(user, file, context));
        parsedFiles.stream()
                .filter(file -> file.kind() == CsvKind.ENTRY)
                .forEach(file -> importEntries(user, file, mapping, context));

        long unsupportedFiles = parsedFiles.stream().filter(file -> file.kind() == CsvKind.UNKNOWN).count();
        context.skippedUnsupported += unsupportedFiles;
        if (unsupportedFiles > 0) {
            context.messages.add("有 " + unsupportedFiles + " 个文件未识别为账户、分类或账目 CSV，已跳过。");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("receivedFiles", parsedFiles.size());
        payload.put("importedAccounts", context.importedAccounts);
        payload.put("importedCategories", context.importedCategories);
        payload.put("importedEntries", context.importedEntries);
        payload.put("skippedDuplicates", context.skippedDuplicates);
        payload.put("skippedInvalid", context.skippedInvalid);
        payload.put("skippedUnsupported", context.skippedUnsupported);
        payload.put("messages", context.messages);
        return payload;
    }

    @Transactional(readOnly = true)
    public String exportEntries(Long userId,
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

        List<LedgerEntry> entries = ledgerEntryRepository.findByUserIdOrderByTransactionDateDescIdDesc(userId).stream()
                .filter(entry -> !entry.getTransactionDate().isBefore(range.start()) && !entry.getTransactionDate().isAfter(range.end()))
                .filter(entry -> type == null || entry.getType() == type)
                .filter(entry -> normalizedCategory.isBlank() || contains(entry.getCategory().getName(), normalizedCategory))
                .filter(entry -> normalizedAccount.isBlank() || contains(entry.getAccount().getName(), normalizedAccount))
                .filter(entry -> normalizedNote.isBlank() || contains(entry.getNote(), normalizedNote))
                .filter(entry -> normalizedKeyword.isBlank()
                        || contains(entry.getNote(), normalizedKeyword)
                        || contains(entry.getCategory().getName(), normalizedKeyword)
                        || contains(entry.getAccount().getName(), normalizedKeyword))
                .sorted(Comparator.comparing(LedgerEntry::getTransactionDate)
                        .thenComparing(LedgerEntry::getId))
                .toList();

        StringBuilder csv = new StringBuilder();
        csv.append("transactionDate,type,amount,categoryName,accountName,note\n");
        for (LedgerEntry entry : entries) {
            csv.append(csvValue(EXPORT_DATE.format(entry.getTransactionDate()))).append(',');
            csv.append(csvValue(entry.getType() == EntryType.INCOME ? "收入" : "支出")).append(',');
            csv.append(entry.getAmount().setScale(2, RoundingMode.HALF_UP)).append(',');
            csv.append(csvValue(entry.getCategory().getName())).append(',');
            csv.append(csvValue(entry.getAccount().getName())).append(',');
            csv.append(csvValue(entry.getNote() == null ? "" : entry.getNote())).append('\n');
        }
        return csv.toString();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> previewFields(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择 CSV 文件");
        }
        CsvFile parsed = parseFile(file);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("fileName", parsed.fileName());
        payload.put("kind", parsed.kind().name());
        payload.put("headers", parsed.headers());
        payload.put("sampleRows", parsed.rows().stream().limit(3).map(CsvRow::originalValues).toList());
        payload.put("suggestedMapping", suggestMapping(parsed.headers()));
        return payload;
    }

    private void importCategories(User user, CsvFile file, ImportContext context) {
        Map<String, String> categoryNameByCode = new HashMap<>();
        for (CsvRow row : file.rows()) {
            String code = firstValue(row, "aino", "id");
            String name = firstValue(row, "ainame", "category", "categoryname", "分类", "分类名称");
            if (!isBlank(code) && !isBlank(name)) {
                categoryNameByCode.put(normalizeLegacyCode(code), cleanLegacyGroupName(name));
            }
        }

        for (CsvRow row : file.rows()) {
            String state = row.get("state");
            String name = firstValue(row, "ainame", "category", "categoryname", "分类", "分类名称");
            String typeValue = firstValue(row, "aitype", "type", "类型", "收支类型");
            String legacyId = firstValue(row, "id");
            String legacyCode = firstValue(row, "aino", "id");
            String parentCode = firstValue(row, "aiparent");
            String parentName = isBlank(parentCode) ? null : categoryNameByCode.get(normalizeLegacyCode(parentCode));
            boolean groupCategory = isLegacyGroupName(name) && isBlank(parentCode);

            if (isBlank(name) || "0".equals(state) || !isIncomeExpense(typeValue)) {
                context.skippedUnsupported++;
                continue;
            }

            EntryType type = toEntryType(typeValue).orElse(null);
            if (type == null) {
                context.legacyCategories.add(name);
                continue;
            }

            Category category = findCategory(user.getId(), name, type)
                    .orElseGet(() -> {
                        context.importedCategories++;
                        return buildCategory(user, name, type);
                    });
            category.setParentName(parentName);
            category.setGroupCategory(groupCategory);
            categoryRepository.save(category);
            if (!isBlank(legacyId)) {
                context.categoryByLegacyId.put(normalizeLegacyCode(legacyId), category);
            }
            if (!isBlank(legacyCode)) {
                context.categoryByLegacyId.put(normalizeLegacyCode(legacyCode), category);
            }
            context.legacyCategories.add(name);
        }
    }

    private void importAccounts(User user, CsvFile file, ImportContext context) {
        for (CsvRow row : file.rows()) {
            String legacyId = firstValue(row, "id");
            String name = firstValue(row, "accountname", "account", "账户", "账户名称");
            String typeValue = firstValue(row, "accounttype", "accountclass", "账户类型");
            String balanceValue = firstValue(row, "balance", "openingbalance", "初始余额", "余额");
            String state = row.get("state");

            if (isBlank(name) || "1".equals(state)) {
                context.skippedUnsupported++;
                continue;
            }

            Account account = accountRepository.findByUserIdAndNameIgnoreCase(user.getId(), name)
                    .orElseGet(() -> {
                        Account created = new Account();
                        created.setUser(user);
                        created.setName(truncate(name, 80));
                        created.setType(toAccountType(typeValue));
                        created.setOpeningBalance(parseAmount(balanceValue).orElse(BigDecimal.ZERO));
                        created.setDefault(false);
                        context.importedAccounts++;
                        return accountRepository.save(created);
                    });

            if (!isBlank(legacyId)) {
                context.accountByLegacyId.put(legacyId, account);
            }
        }
    }

    private void importEntries(User user, CsvFile file, Map<String, String> mapping, ImportContext context) {
        Set<String> duplicateKeys = duplicateKeys(user.getId());
        Account fallbackAccount = defaultAccount(user);

        for (CsvRow row : file.rows()) {
            ImportEntry entry = toImportEntry(row, mapping, context);
            if (entry == null) {
                continue;
            }

            if (shouldSkipLegacyEntry(row, entry, context)) {
                continue;
            }

            Category category = resolveCategory(user, row, entry, context);
            Account account = resolveAccount(user, row, entry.accountName(), fallbackAccount, context);
            String duplicateKey = duplicateKey(entry.transactionDate(), entry.amount(), category.getName());
            if (duplicateKeys.contains(duplicateKey)) {
                context.skippedDuplicates++;
                continue;
            }

            LedgerEntry ledgerEntry = new LedgerEntry();
            ledgerEntry.setUser(user);
            ledgerEntry.setAccount(account);
            ledgerEntry.setCategory(category);
            ledgerEntry.setType(entry.type());
            ledgerEntry.setAmount(entry.amount());
            ledgerEntry.setTransactionDate(entry.transactionDate());
            ledgerEntry.setNote(truncate(blankToNull(entry.note()), 255));
            ledgerEntryRepository.save(ledgerEntry);
            duplicateKeys.add(duplicateKey);
            context.importedEntries++;
        }
    }

    private ImportEntry toImportEntry(CsvRow row, Map<String, String> mapping, ImportContext context) {
        String dateValue = mappedValue(row, mapping, "date", "transactiondate", "trandate", "日期", "交易日期", "记账日期");
        LocalDate date = parseDate(dateValue).orElse(null);

        AmountAndType amountAndType = resolveAmountAndType(row, mapping);
        if (date == null || amountAndType.amount() == null || amountAndType.amount().compareTo(BigDecimal.ZERO) <= 0) {
            context.skippedInvalid++;
            return null;
        }

        String categoryName = mappedValue(row, mapping, "category", "categoryname", "分类", "收支分类");
        EntryType type = amountAndType.type();
        if (type == null) {
            type = inferTypeFromCategory(categoryName).orElse(EntryType.EXPENSE);
        }
        if (isBlank(categoryName)) {
            categoryName = type == EntryType.INCOME ? "未分类收入" : "未分类支出";
        }

        String accountName = mappedValue(row, mapping, "account", "accountname", "账户", "账户名称");
        String note = mappedValue(row, mapping, "note", "memo", "tranmemo", "remark", "备注", "说明");
        return new ImportEntry(date, type, amountAndType.amount(), categoryName, accountName, note);
    }

    private AmountAndType resolveAmountAndType(CsvRow row, Map<String, String> mapping) {
        String typeValue = mappedValue(row, mapping, "type", "trantype", "收支类型", "类型");
        Optional<EntryType> explicitType = toEntryType(typeValue);

        String amountValue = mappedValue(row, mapping, "amount", "金额");
        Optional<BigDecimal> amount = parseAmount(amountValue);
        if (amount.isPresent()) {
            BigDecimal value = amount.get().setScale(2, RoundingMode.HALF_UP);
            EntryType type = explicitType.orElse(value.compareTo(BigDecimal.ZERO) < 0 ? EntryType.EXPENSE : null);
            return new AmountAndType(value.abs(), type);
        }

        Optional<BigDecimal> receive = parseAmount(mappedValue(row, mapping, "receive", "income", "收入", "收入金额"));
        Optional<BigDecimal> expend = parseAmount(mappedValue(row, mapping, "expend", "expense", "支出", "支出金额"));
        if (receive.isPresent() && receive.get().compareTo(BigDecimal.ZERO) > 0) {
            return new AmountAndType(receive.get().setScale(2, RoundingMode.HALF_UP), EntryType.INCOME);
        }
        if (expend.isPresent() && expend.get().compareTo(BigDecimal.ZERO) > 0) {
            return new AmountAndType(expend.get().setScale(2, RoundingMode.HALF_UP), EntryType.EXPENSE);
        }
        return new AmountAndType(null, explicitType.orElse(null));
    }

    private boolean shouldSkipLegacyEntry(CsvRow row, ImportEntry entry, ImportContext context) {
        String state = row.get("state");
        if (!isBlank(state) && !"0".equals(state)) {
            context.skippedInvalid++;
            return true;
        }

        return false;
    }

    private Category ensureCategory(User user, String name, EntryType type, ImportContext context) {
        return findCategory(user.getId(), name, type)
                .orElseGet(() -> {
                    Category category = buildCategory(user, name, type);
                    context.importedCategories++;
                    return categoryRepository.save(category);
                });
    }

    private Category resolveCategory(User user, CsvRow row, ImportEntry entry, ImportContext context) {
        String legacyCategoryId = firstValue(row, "categoryid", "category_id");
        if (!isBlank(legacyCategoryId)) {
            Category category = context.categoryByLegacyId.get(normalizeLegacyCode(legacyCategoryId));
            if (category != null && category.getType() == entry.type()) {
                return category;
            }
        }
        return ensureCategory(user, entry.categoryName(), entry.type(), context);
    }

    private Category buildCategory(User user, String name, EntryType type) {
        Category category = new Category();
        category.setUser(user);
        category.setName(truncate(name, 50));
        category.setType(type);
        category.setColor(CATEGORY_COLORS.get(Math.abs(name.hashCode()) % CATEGORY_COLORS.size()));
        category.setIcon(truncate(name, 1));
        category.setBuiltIn(false);
        category.setGroupCategory(isLegacyGroupName(name));
        return category;
    }

    private Account resolveAccount(User user, CsvRow row, String accountName, Account fallbackAccount, ImportContext context) {
        String legacyAccountId = firstValue(row, "aid", "accountid");
        if (!isBlank(legacyAccountId) && context.accountByLegacyId.containsKey(legacyAccountId)) {
            return context.accountByLegacyId.get(legacyAccountId);
        }
        if (isBlank(accountName)) {
            return fallbackAccount;
        }
        return accountRepository.findByUserIdAndNameIgnoreCase(user.getId(), accountName)
                .orElseGet(() -> {
                    Account account = new Account();
                    account.setUser(user);
                    account.setName(truncate(accountName, 80));
                    account.setType(AccountType.DIGITAL_WALLET);
                    account.setOpeningBalance(BigDecimal.ZERO);
                    account.setDefault(false);
                    context.importedAccounts++;
                    return accountRepository.save(account);
                });
    }

    private Account defaultAccount(User user) {
        return accountRepository.findByUserIdOrderByIdAsc(user.getId()).stream()
                .filter(account -> Boolean.TRUE.equals(account.getDefault()))
                .findFirst()
                .orElseGet(() -> accountRepository.findByUserIdOrderByIdAsc(user.getId()).stream().findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先创建账户后再导入")));
    }

    private Set<String> duplicateKeys(Long userId) {
        Set<String> keys = new HashSet<>();
        ledgerEntryRepository.findByUserIdOrderByTransactionDateDescIdDesc(userId)
                .forEach(entry -> keys.add(duplicateKey(entry.getTransactionDate(), entry.getAmount(), entry.getCategory().getName())));
        return keys;
    }

    private String duplicateKey(LocalDate date, BigDecimal amount, String categoryName) {
        return date + "|" + amount.setScale(2, RoundingMode.HALF_UP) + "|" + normalize(categoryName);
    }

    private Optional<Category> findCategory(Long userId, String name, EntryType type) {
        Optional<Category> exact = categoryRepository.findByUserIdAndNameIgnoreCaseAndType(userId, truncate(name, 50), type);
        if (exact.isPresent()) {
            return exact;
        }
        return categoryRepository.findByUserIdOrderByTypeAscIdAsc(userId).stream()
                .filter(category -> category.getType() == type)
                .filter(category -> isLegacyGroupName(category.getName()))
                .filter(category -> cleanLegacyGroupName(category.getName()).equalsIgnoreCase(name))
                .findFirst();
    }

    private List<CsvFile> parseFiles(MultipartFile[] files) {
        List<CsvFile> parsed = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty()) {
                parsed.add(parseFile(file));
            }
        }
        return parsed;
    }

    private CsvFile parseFile(MultipartFile file) {
        try {
            String text = decode(file.getBytes());
            List<List<String>> records = parseCsv(text);
            if (records.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, file.getOriginalFilename() + " 是空文件");
            }
            List<String> headers = records.get(0).stream().map(ImportExportService::cleanHeader).toList();
            List<CsvRow> rows = records.stream()
                    .skip(1)
                    .filter(values -> values.stream().anyMatch(value -> !isBlank(value)))
                    .map(values -> new CsvRow(headers, values))
                    .toList();
            return new CsvFile(file.getOriginalFilename(), headers, rows, detectKind(file.getOriginalFilename(), headers));
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "读取 CSV 文件失败");
        }
    }

    private CsvKind detectKind(String fileName, List<String> headers) {
        Set<String> normalizedHeaders = new LinkedHashSet<>(headers.stream().map(ImportExportService::normalize).toList());
        String name = fileName == null ? "" : fileName;
        if (normalizedHeaders.contains("ainame") && normalizedHeaders.contains("aitype") || name.contains("收支分类")) {
            return CsvKind.CATEGORY;
        }
        if (normalizedHeaders.contains("accountname") && normalizedHeaders.contains("balance") || name.contains("账户列表")) {
            return CsvKind.ACCOUNT;
        }
        if (normalizedHeaders.contains("trandate") || normalizedHeaders.contains("transactiondate")
                || normalizedHeaders.contains("日期") || name.contains("记账记录")) {
            return CsvKind.ENTRY;
        }
        return CsvKind.UNKNOWN;
    }

    private String decode(byte[] bytes) {
        try {
            return decodeStrict(bytes, StandardCharsets.UTF_8);
        } catch (CharacterCodingException ignored) {
            return Charset.forName("GB18030").decode(ByteBuffer.wrap(bytes)).toString();
        }
    }

    private String decodeStrict(byte[] bytes, Charset charset) throws CharacterCodingException {
        CharsetDecoder decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        return decoder.decode(ByteBuffer.wrap(bytes)).toString();
    }

    private List<List<String>> parseCsv(String text) {
        List<List<String>> records = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        Character quote = null;

        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            if (quote != null) {
                if (current == quote) {
                    if (i + 1 < text.length() && text.charAt(i + 1) == quote) {
                        cell.append(current);
                        i++;
                    } else {
                        quote = null;
                    }
                } else {
                    cell.append(current);
                }
                continue;
            }

            if (current == '\'' || current == '"') {
                quote = current;
            } else if (current == ',') {
                row.add(cleanValue(cell.toString()));
                cell.setLength(0);
            } else if (current == '\n') {
                row.add(cleanValue(cell.toString()));
                records.add(row);
                row = new ArrayList<>();
                cell.setLength(0);
            } else if (current != '\r') {
                cell.append(current);
            }
        }
        row.add(cleanValue(cell.toString()));
        if (row.stream().anyMatch(value -> !value.isBlank())) {
            records.add(row);
        }
        return records;
    }

    private Map<String, String> parseMapping(String mappingJson) {
        if (isBlank(mappingJson)) {
            return Map.of();
        }
        try {
            Map<String, String> raw = objectMapper.readValue(mappingJson, new TypeReference<>() {
            });
            Map<String, String> normalized = new HashMap<>();
            raw.forEach((key, value) -> {
                if (!isBlank(key) && !isBlank(value)) {
                    normalized.put(normalize(key), normalize(value));
                }
            });
            return normalized;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "字段映射不是有效 JSON");
        }
    }

    private Map<String, String> suggestMapping(List<String> headers) {
        Map<String, String> suggested = new LinkedHashMap<>();
        suggest(headers, suggested, "date", "transactiondate", "trandate", "日期", "交易日期");
        suggest(headers, suggested, "type", "type", "trantype", "收支类型", "类型");
        suggest(headers, suggested, "amount", "amount", "金额");
        suggest(headers, suggested, "receive", "receive", "income", "收入", "收入金额");
        suggest(headers, suggested, "expend", "expend", "expense", "支出", "支出金额");
        suggest(headers, suggested, "category", "category", "categoryname", "分类", "收支分类");
        suggest(headers, suggested, "account", "account", "accountname", "账户", "账户名称");
        suggest(headers, suggested, "note", "note", "memo", "tranmemo", "remark", "备注");
        return suggested;
    }

    private void suggest(List<String> headers, Map<String, String> suggested, String target, String... candidates) {
        for (String candidate : candidates) {
            for (String header : headers) {
                if (normalize(header).equals(normalize(candidate))) {
                    suggested.put(target, header);
                    return;
                }
            }
        }
    }

    private String mappedValue(CsvRow row, Map<String, String> mapping, String target, String... autoCandidates) {
        String mappedHeader = mapping.get(normalize(target));
        if (!isBlank(mappedHeader)) {
            String value = row.get(mappedHeader);
            if (!isBlank(value)) {
                return value;
            }
        }
        String targetValue = row.get(target);
        if (!isBlank(targetValue)) {
            return targetValue;
        }
        return firstValue(row, autoCandidates);
    }

    private static String firstValue(CsvRow row, String... keys) {
        for (String key : keys) {
            String value = row.get(key);
            if (!isBlank(value)) {
                return value;
            }
        }
        return "";
    }

    private static Optional<BigDecimal> parseAmount(String value) {
        if (isBlank(value)) {
            return Optional.empty();
        }
        try {
            String normalized = value.replace("￥", "").replace(",", "").trim();
            if (normalized.equalsIgnoreCase("NULL")) {
                return Optional.empty();
            }
            return Optional.of(new BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP));
        } catch (NumberFormatException error) {
            return Optional.empty();
        }
    }

    private Optional<LocalDate> parseDate(String value) {
        if (isBlank(value)) {
            return Optional.empty();
        }
        String normalized = value.trim();
        if (normalized.length() >= 10) {
            normalized = normalized.substring(0, 10);
        }
        try {
            return Optional.of(LocalDate.parse(normalized));
        } catch (DateTimeParseException error) {
            return Optional.empty();
        }
    }

    private Optional<EntryType> toEntryType(String value) {
        if (isBlank(value)) {
            return Optional.empty();
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("收入") || normalized.equals("income") || normalized.equals("in")) {
            return Optional.of(EntryType.INCOME);
        }
        if (normalized.equals("支出") || normalized.equals("expense") || normalized.equals("out")) {
            return Optional.of(EntryType.EXPENSE);
        }
        return Optional.empty();
    }

    private Optional<EntryType> inferTypeFromCategory(String categoryName) {
        if (categoryName != null && (categoryName.contains("工资") || categoryName.contains("奖金")
                || categoryName.contains("收入") || categoryName.contains("利息"))) {
            return Optional.of(EntryType.INCOME);
        }
        return Optional.empty();
    }

    private boolean isIncomeExpense(String value) {
        return toEntryType(value).isPresent();
    }

    private AccountType toAccountType(String value) {
        if (value != null && value.contains("现金")) {
            return AccountType.CASH;
        }
        if (value != null && (value.contains("银行") || value.contains("活期") || value.contains("信用卡") || value.contains("卡"))) {
            return AccountType.BANK_CARD;
        }
        return AccountType.DIGITAL_WALLET;
    }

    private static String csvValue(String value) {
        String escaped = value == null ? "" : value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    private boolean contains(String source, String keyword) {
        return source != null && source.toLowerCase(Locale.ROOT).contains(keyword);
    }

    private String normalizeKeyword(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String cleanHeader(String value) {
        String cleaned = cleanValue(value).replace("\uFEFF", "");
        if (cleaned.startsWith("[") && cleaned.endsWith("]")) {
            cleaned = cleaned.substring(1, cleaned.length() - 1);
        }
        return cleaned.trim();
    }

    private static String cleanValue(String value) {
        String cleaned = value == null ? "" : value.trim();
        if (cleaned.equalsIgnoreCase("NULL")) {
            return "";
        }
        return cleaned;
    }

    private static String normalize(String value) {
        return cleanHeader(value).replace(" ", "").replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
    }

    private String blankToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private boolean isLegacyGroupName(String name) {
        return name != null && name.length() > 2 && name.startsWith("<") && name.endsWith(">");
    }

    private String cleanLegacyGroupName(String name) {
        if (isLegacyGroupName(name)) {
            return name.substring(1, name.length() - 1);
        }
        return name == null ? "" : name.trim();
    }

    private String normalizeLegacyCode(String code) {
        if (code == null) {
            return "";
        }
        return code.replace("'", "").trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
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

    private enum CsvKind {
        ENTRY,
        CATEGORY,
        ACCOUNT,
        UNKNOWN
    }

    private record CsvFile(String fileName, List<String> headers, List<CsvRow> rows, CsvKind kind) {
    }

    private record ImportEntry(LocalDate transactionDate,
                               EntryType type,
                               BigDecimal amount,
                               String categoryName,
                               String accountName,
                               String note) {
    }

    private record AmountAndType(BigDecimal amount, EntryType type) {
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }

    private static final class CsvRow {
        private final Map<String, String> values = new LinkedHashMap<>();
        private final Map<String, String> originalValues = new LinkedHashMap<>();

        private CsvRow(List<String> headers, List<String> rawValues) {
            for (int i = 0; i < headers.size(); i++) {
                String header = headers.get(i);
                String value = i < rawValues.size() ? cleanValue(rawValues.get(i)) : "";
                values.put(normalize(header), value);
                originalValues.put(header, value);
            }
        }

        private String get(String key) {
            return values.getOrDefault(normalize(key), "");
        }

        private Map<String, String> originalValues() {
            return originalValues;
        }
    }

    private static final class ImportContext {
        private final Long userId;
        private final Map<String, Account> accountByLegacyId = new HashMap<>();
        private final Map<String, Category> categoryByLegacyId = new HashMap<>();
        private final Set<String> legacyCategories = new HashSet<>();
        private final List<String> messages = new ArrayList<>();
        private int importedAccounts;
        private int importedCategories;
        private int importedEntries;
        private int skippedDuplicates;
        private int skippedInvalid;
        private long skippedUnsupported;

        private ImportContext(Long userId) {
            this.userId = userId;
        }
    }
}
