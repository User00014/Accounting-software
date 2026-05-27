package com.accounting.app.service;

import com.accounting.app.domain.Account;
import com.accounting.app.domain.LedgerEntry;
import com.accounting.app.domain.User;
import com.accounting.app.domain.enums.EntryType;
import com.accounting.app.dto.AccountRequest;
import com.accounting.app.repository.AccountRepository;
import com.accounting.app.repository.LedgerEntryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AuthService authService;

    public AccountService(AccountRepository accountRepository,
                          LedgerEntryRepository ledgerEntryRepository,
                          AuthService authService) {
        this.accountRepository = accountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAccounts(Long userId) {
        List<Account> accounts = accountRepository.findByUserIdOrderByIdAsc(userId);
        List<LedgerEntry> entries = ledgerEntryRepository.findByUserIdOrderByTransactionDateDescIdDesc(userId);

        Map<Long, BigDecimal> amountByAccount = new HashMap<>();
        for (LedgerEntry entry : entries) {
            BigDecimal signedAmount = entry.getType() == EntryType.INCOME
                    ? entry.getAmount()
                    : entry.getAmount().negate();
            amountByAccount.merge(entry.getAccount().getId(), signedAmount, BigDecimal::add);
        }

        return accounts.stream()
                .map(account -> toPayload(account, account.getOpeningBalance()
                        .add(amountByAccount.getOrDefault(account.getId(), BigDecimal.ZERO))))
                .toList();
    }

    @Transactional
    public Map<String, Object> createAccount(Long userId, AccountRequest request) {
        String name = request.name().trim();
        if (accountRepository.findByUserIdAndNameIgnoreCase(userId, name).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "账户已存在");
        }

        User user = authService.getUserById(userId);
        Account account = new Account();
        account.setUser(user);
        account.setName(name);
        account.setType(request.type());
        account.setOpeningBalance(request.openingBalance().setScale(2, RoundingMode.HALF_UP));
        account.setDefault(accountRepository.findByUserIdOrderByIdAsc(userId).isEmpty());
        return toPayload(accountRepository.save(account), account.getOpeningBalance());
    }

    private Map<String, Object> toPayload(Account account, BigDecimal currentBalance) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", account.getId());
        payload.put("name", account.getName());
        payload.put("type", account.getType());
        payload.put("openingBalance", account.getOpeningBalance());
        payload.put("currentBalance", currentBalance);
        payload.put("isDefault", account.getDefault());
        return payload;
    }
}
