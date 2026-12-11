package com.assurance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinTable;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "tarifs_usage", indexes = {
        @Index(name = "idx_tarif_usage", columnList = "usage_id"),
        @Index(name = "idx_tarif_usage_sous_classe", columnList = "sous_classe_id"),
        @Index(name = "idx_tarif_usage_categorie_transport", columnList = "categorie_transport_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TarifUsage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usage_id", nullable = false)
    private Usage usage;

    @Column(name = "puissance_fiscale_min", precision = 10, scale = 2)
    private BigDecimal puissanceFiscaleMin;

    @Column(name = "puissance_fiscale_max", precision = 10, scale = 2)
    private BigDecimal puissanceFiscaleMax;

    @Column(name = "nombre_places_min", precision = 10, scale = 2)
    private BigDecimal nombrePlacesMin;

    @Column(name = "nombre_places_max", precision = 10, scale = 2)
    private BigDecimal nombrePlacesMax;

    @Column(name = "ptc_min", precision = 10, scale = 2)
    private BigDecimal ptcMin;

    @Column(name = "ptc_max", precision = 10, scale = 2)
    private BigDecimal ptcMax;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sous_classe_id")
    private SousClasse sousClasse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categorie_transport_id")
    private CategorieTransport categorieTransport;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "tarif_usage_carburants",
            joinColumns = @JoinColumn(name = "tarif_usage_id"),
            inverseJoinColumns = @JoinColumn(name = "carburant_id")
    )
    @Builder.Default
    private Set<Carburant> carburants = new LinkedHashSet<>();

    @Column(name = "prime_nette", precision = 14, scale = 2)
    private BigDecimal primeNette;

    @Column(name = "prime_par_place", precision = 14, scale = 2)
    private BigDecimal primeParPlace;

    @OneToMany(mappedBy = "tarifUsage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private Set<TarifUsageCompagnie> tarifsCompagnies = new LinkedHashSet<>();

    public TarifUsageCompagnie tarifPour(Long compagnieId, LocalDate date) {
        if (compagnieId == null) {
            return null;
        }
        return tarifsCompagnies.stream()
                .filter(tarif -> compagnieId.equals(tarif.getCompagnie().getId()))
                .filter(tarif -> !date.isBefore(tarif.getDateDebut())
                        && (tarif.getDateFin() == null || !date.isAfter(tarif.getDateFin())))
                .max(java.util.Comparator.comparing(TarifUsageCompagnie::getDateDebut))
                .orElse(null);
    }

    public boolean hasRateFor(Long compagnieId, LocalDate date) {
        return primeNette != null || tarifPour(compagnieId, date) != null;
    }

    @Builder.Default
    @Column(nullable = false)
    private Boolean actif = true;
}
