package com.accounting.app;

import com.accounting.app.domain.enums.EntryType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Iterator;

import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.ai.deepseek.base-url=http://127.0.0.1:1",
        "app.ai.deepseek.api-key="
})
class AccountingApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registerAndAccessProtectedApis() throws Exception {
        String requestBody = """
                {
                  "accountName": "smoke_user"
                }
                """;

        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        MvcResult accountsResult = mockMvc.perform(get("/api/auth/accounts"))
                .andExpect(status().isOk())
                .andReturn();
        org.junit.jupiter.api.Assertions.assertTrue(readJson(accountsResult).findValuesAsText("accountName").contains("smoke_user"));

        JsonNode registerJson = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String token = registerJson.get("token").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountName").value("smoke_user"))
                .andExpect(jsonPath("$.displayName").value("smoke_user"));

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9));

        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/dashboard/overview?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-05"))
                .andExpect(jsonPath("$.summary.entryCount").value(0))
                .andExpect(jsonPath("$.categoryBreakdown").isArray())
                .andExpect(jsonPath("$.monthlyTrend").isArray())
                .andExpect(jsonPath("$.dailyTrend").isArray())
                .andExpect(jsonPath("$.weekdayBreakdown").isArray())
                .andExpect(jsonPath("$.accountDistribution").isArray())
                .andExpect(jsonPath("$.insights").isArray());

        mockMvc.perform(get("/api/entries?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void registerRejectsTooShortAccountName() throws Exception {
        String requestBody = """
                {
                  "accountName": "1"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.accountName").value("账户名长度需为 2-20 位"));
    }

    @Test
    void loginRejectsUnknownAccountName() throws Exception {
        String requestBody = """
                {
                  "accountName": "1234"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("账户不存在，请先注册"));
    }

    @Test
    void aiSummaryEndpointIsReservedWithoutApiKey() throws Exception {
        String token = registerAndGetToken("ai_user");

        mockMvc.perform(post("/api/ai/summary")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "prompt": "先预留接口"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(false))
                .andExpect(jsonPath("$.model").value("deepseek-v4-flash"));
    }

    @Test
    void aiSummaryEndpointAcceptsRequestApiKey() throws Exception {
        String token = registerAndGetToken("ai_key_user");

        mockMvc.perform(post("/api/ai/summary")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "prompt": "先预留接口",
                                  "apiKey": "test-key"
                                }
                                """))
                .andExpect(status().isBadGateway());
    }

    @Test
    void dashboardIncludesDailyExpenseExtremes() throws Exception {
        String token = registerAndGetToken("daily_extreme_user");

        JsonNode categories = readJson(mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode accounts = readJson(mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn());

        long expenseCategoryId = findCategoryByType(categories, EntryType.EXPENSE.name()).get("id").asLong();
        long accountId = accounts.get(0).get("id").asLong();

        mockMvc.perform(post("/api/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "EXPENSE",
                                  "amount": 20.00,
                                  "categoryId": %d,
                                  "accountId": %d,
                                  "transactionDate": "2026-05-02",
                                  "note": "small"
                                }
                                """.formatted(expenseCategoryId, accountId)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "EXPENSE",
                                  "amount": 88.80,
                                  "categoryId": %d,
                                  "accountId": %d,
                                  "transactionDate": "2026-05-05",
                                  "note": "large"
                                }
                                """.formatted(expenseCategoryId, accountId)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dashboard/overview?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyExpenseExtremes.maxExpenseDay.date").value("2026-05-05"))
                .andExpect(jsonPath("$.dailyExpenseExtremes.maxExpenseDay.expense").value(88.80))
                .andExpect(jsonPath("$.dailyExpenseExtremes.minExpenseDay.date").value("2026-05-02"))
                .andExpect(jsonPath("$.dailyExpenseExtremes.minExpenseDay.expense").value(20.00));
    }

    @Test
    void bookkeepingCrudAndQueryFlowWorks() throws Exception {
        String token = registerAndGetToken("ledger_user");

        JsonNode categories = readJson(mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode accounts = readJson(mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn());

        long accountId = accounts.get(0).get("id").asLong();
        JsonNode expenseCategory = findCategoryByType(categories, EntryType.EXPENSE.name());
        JsonNode incomeCategory = findCategoryByType(categories, EntryType.INCOME.name());
        long expenseCategoryId = expenseCategory.get("id").asLong();
        long incomeCategoryId = incomeCategory.get("id").asLong();
        String expenseBody = """
                {
                  "type": "EXPENSE",
                  "amount": 28.50,
                  "categoryId": %d,
                  "accountId": %d,
                  "transactionDate": "2026-05-02",
                  "note": "lunch"
                }
                """.formatted(expenseCategoryId, accountId);

        String incomeBody = """
                {
                  "type": "INCOME",
                  "amount": 5000.00,
                  "categoryId": %d,
                  "accountId": %d,
                  "transactionDate": "2026-05-03",
                  "note": "salary"
                }
                """.formatted(incomeCategoryId, accountId);

        JsonNode createdExpense = readJson(mockMvc.perform(post("/api/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expenseBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category.id").value((int) expenseCategoryId))
                .andReturn());
        JsonNode createdIncome = readJson(mockMvc.perform(post("/api/entries")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(incomeBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category.id").value((int) incomeCategoryId))
                .andReturn());

        long expenseEntryId = createdExpense.get("id").asLong();
        long incomeEntryId = createdIncome.get("id").asLong();

        mockMvc.perform(get("/api/entries?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/entries?month=2026-05&type=EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].note").value("lunch"));

        mockMvc.perform(get("/api/entries?month=2026-05&keyword=salary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((int) incomeEntryId));

        mockMvc.perform(get("/api/entries?period=CUSTOM&startDate=2026-05-01&endDate=2026-05-31&categoryKeyword=餐&accountKeyword=日常&noteKeyword=lun")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((int) expenseEntryId));

        mockMvc.perform(get("/api/dashboard/overview?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.income").value(5000.00))
                .andExpect(jsonPath("$.summary.expense").value(28.50))
                .andExpect(jsonPath("$.summary.net").value(4971.50))
                .andExpect(jsonPath("$.summary.entryCount").value(2))
                .andExpect(jsonPath("$.categoryBreakdown[0].amount").value(28.50))
                .andExpect(jsonPath("$.topExpenses[0].id").value((int) expenseEntryId));

        mockMvc.perform(get("/api/dashboard/latest-month")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-05"));

        mockMvc.perform(get("/api/dashboard/overview?period=YEAR&month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("YEAR"))
                .andExpect(jsonPath("$.startDate").value("2026-01-01"))
                .andExpect(jsonPath("$.endDate").value("2026-12-31"))
                .andExpect(jsonPath("$.summary.entryCount").value(2));

        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].currentBalance").value(4971.50));

        mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "测试分类",
                                  "type": "EXPENSE",
                                  "color": "#64748b",
                                  "icon": "测"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("测试分类"))
                .andExpect(jsonPath("$.builtIn").value(false));

        mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "测试账户",
                                  "type": "DIGITAL_WALLET",
                                  "openingBalance": 12.34
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("测试账户"))
                .andExpect(jsonPath("$.openingBalance").value(12.34));

        String updateExpenseBody = """
                {
                  "type": "EXPENSE",
                  "amount": 35.20,
                  "categoryId": %d,
                  "accountId": %d,
                  "transactionDate": "2026-05-04",
                  "note": "dinner"
                }
                """.formatted(expenseCategoryId, accountId);

        mockMvc.perform(put("/api/entries/{id}", expenseEntryId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateExpenseBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(35.20))
                .andExpect(jsonPath("$.note").value("dinner"))
                .andExpect(jsonPath("$.transactionDate").value("2026-05-04"));

        mockMvc.perform(get("/api/dashboard/overview?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.expense").value(35.20))
                .andExpect(jsonPath("$.summary.net").value(4964.80));

        mockMvc.perform(delete("/api/entries/{id}", incomeEntryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/entries?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((int) expenseEntryId));

        mockMvc.perform(get("/api/dashboard/overview?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.income").value(0))
                .andExpect(jsonPath("$.summary.expense").value(35.20))
                .andExpect(jsonPath("$.summary.net").value(-35.20))
                .andExpect(jsonPath("$.summary.entryCount").value(1));

        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].currentBalance").value(-35.20));
    }

    @Test
    void csvImportExportSkipsInvalidAndDuplicateRows() throws Exception {
        String token = registerAndGetToken("csv_user");
        String csv = """
                transactionDate,type,amount,categoryName,accountName,note
                2026-05-05,支出,12.345,餐饮,现金,午饭
                2026-05-05,支出,12.35,餐饮,现金,重复午饭
                ,支出,10.00,餐饮,现金,缺少日期
                2026-05-06,收入,100.00,工资,现金,红包
                """;
        org.springframework.mock.web.MockMultipartFile previewFile =
                new org.springframework.mock.web.MockMultipartFile("file", "custom.csv", "text/csv", csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/import-export/preview")
                        .file(previewFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("ENTRY"))
                .andExpect(jsonPath("$.suggestedMapping.date").value("transactionDate"))
                .andExpect(jsonPath("$.suggestedMapping.amount").value("amount"));

        org.springframework.mock.web.MockMultipartFile importFile =
                new org.springframework.mock.web.MockMultipartFile("files", "custom.csv", "text/csv", csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/import-export/import")
                        .file(importFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedEntries").value(2))
                .andExpect(jsonPath("$.skippedDuplicates").value(1))
                .andExpect(jsonPath("$.skippedInvalid").value(1));

        mockMvc.perform(get("/api/entries?month=2026-05&keyword=现金")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/import-export/export?month=2026-05")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    String body = result.getResponse().getContentAsString();
                    org.junit.jupiter.api.Assertions.assertTrue(body.contains("transactionDate,type,amount,categoryName,accountName,note"));
                    org.junit.jupiter.api.Assertions.assertTrue(body.contains("\"2026-05-05\",\"支出\",12.35,\"餐饮\",\"现金\",\"午饭\""));
                    org.junit.jupiter.api.Assertions.assertTrue(body.contains("\"2026-05-06\",\"收入\",100.00,\"工资\",\"现金\",\"红包\""));
                });
    }

    @Test
    void fullLegacyCsvImportKeepsHouseholdBookkeepingRows() throws Exception {
        java.nio.file.Path csvDir = java.nio.file.Paths.get("..", "账本");
        java.nio.file.Path categoryCsv = csvDir.resolve("2009家庭账簿-收支分类表.csv");
        java.nio.file.Path accountCsv = csvDir.resolve("2009家庭账簿-账户列表.csv");
        java.nio.file.Path entryCsv = csvDir.resolve("2009家庭账簿-记账记录.csv");
        org.junit.jupiter.api.Assumptions.assumeTrue(java.nio.file.Files.exists(categoryCsv));
        org.junit.jupiter.api.Assumptions.assumeTrue(java.nio.file.Files.exists(accountCsv));
        org.junit.jupiter.api.Assumptions.assumeTrue(java.nio.file.Files.exists(entryCsv));

        String token = registerAndGetToken("legacy_csv_user");
        org.springframework.mock.web.MockMultipartFile categoryFile =
                new org.springframework.mock.web.MockMultipartFile("files", "2009家庭账簿-收支分类表.csv", "text/csv", java.nio.file.Files.readAllBytes(categoryCsv));
        org.springframework.mock.web.MockMultipartFile accountFile =
                new org.springframework.mock.web.MockMultipartFile("files", "2009家庭账簿-账户列表.csv", "text/csv", java.nio.file.Files.readAllBytes(accountCsv));
        org.springframework.mock.web.MockMultipartFile entryFile =
                new org.springframework.mock.web.MockMultipartFile("files", "2009家庭账簿-记账记录.csv", "text/csv", java.nio.file.Files.readAllBytes(entryCsv));

        MvcResult result = mockMvc.perform(multipart("/api/import-export/import")
                        .file(entryFile)
                        .file(categoryFile)
                        .file(accountFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receivedFiles").value(3))
                .andReturn();

        JsonNode resultJson = readJson(result);
        org.junit.jupiter.api.Assertions.assertTrue(resultJson.get("importedEntries").asInt() > 14000);
        org.junit.jupiter.api.Assertions.assertTrue(resultJson.get("skippedInvalid").asInt() > 200);

        JsonNode importedCategories = readJson(mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode legacyGroup = findFirstCategoryGroup(importedCategories);
        org.junit.jupiter.api.Assertions.assertTrue(legacyGroup.get("groupCategory").asBoolean());
        org.junit.jupiter.api.Assertions.assertFalse(legacyGroup.get("selectable").asBoolean());
        JsonNode childCategory = findChildCategory(importedCategories, legacyGroup.get("displayName").asText());
        org.junit.jupiter.api.Assertions.assertTrue(childCategory.get("selectable").asBoolean());

        mockMvc.perform(get("/api/entries?month=2009-07&keyword=生活")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/api/dashboard/overview?month=2009-07")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.entryCount").isNumber())
                .andExpect(jsonPath("$.categoryBreakdown").isArray());
    }

    private String registerAndGetToken(String accountName) throws Exception {
        String requestBody = """
                {
                  "accountName": "%s"
                }
                """.formatted(accountName);

        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        return readJson(registerResult).get("token").asText();
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode findCategoryByType(JsonNode categories, String type) {
        Iterator<JsonNode> iterator = categories.elements();
        while (iterator.hasNext()) {
            JsonNode item = iterator.next();
            if (type.equals(item.get("type").asText())) {
                return item;
            }
        }
        fail("Category type not found: " + type);
        return null;
    }

    private JsonNode findFirstCategoryGroup(JsonNode categories) {
        Iterator<JsonNode> iterator = categories.elements();
        while (iterator.hasNext()) {
            JsonNode item = iterator.next();
            if (item.get("groupCategory").asBoolean() && !item.get("selectable").asBoolean()) {
                return item;
            }
        }
        fail("Category group not found");
        return null;
    }

    private JsonNode findChildCategory(JsonNode categories, String parentName) {
        Iterator<JsonNode> iterator = categories.elements();
        while (iterator.hasNext()) {
            JsonNode item = iterator.next();
            if (item.hasNonNull("parentName") && parentName.equals(item.get("parentName").asText())) {
                return item;
            }
        }
        fail("Child category not found for parent: " + parentName);
        return null;
    }
}
