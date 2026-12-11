package com.assurance.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "tarifs_usage_compagnies", uniqueConstraints = @UniqueConstraint(
        name = "uk_tarif_usage_compagnie_debut", columnNames = {"tarif_usage_id", "compagnie_assurance_id", "date_debut"}))
@Getter
@Setter
public class TarifUsageCompagnie extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tarif_usage_id", nullable = false)
    private TarifUsage tarifUsage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compagnie_assurance_id", nullable = false)
    private CompagnieAssurance compagnie;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin")
    private LocalDate dateFin;

    @Column(name = "prime_nette", nullable = false, precision = 14, scale = 2)
    private BigDecimal primeNette;

    @Column(name = "prime_par_place", precision = 14, scale = 2)
    private BigDecimal primeParPlace;
}
