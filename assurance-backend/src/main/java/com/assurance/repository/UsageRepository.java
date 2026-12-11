package com.assurance.repository;

import com.assurance.entity.Usage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UsageRepository extends JpaRepository<Usage, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usage u where u.id = :id")
    Optional<Usage> findForTariffUpdate(@Param("id") Long id);

    Optional<Usage> findByCodeIgnoreCase(String code);
    Optional<Usage> findByLibelleIgnoreCase(String libelle);
}
