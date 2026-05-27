package com.accounting.app.repository;

import com.accounting.app.domain.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {
    List<LedgerEntry> findByUserIdOrderByTransactionDateDescIdDesc(Long userId);

    Optional<LedgerEntry> findByIdAndUserId(Long id, Long userId);
}
