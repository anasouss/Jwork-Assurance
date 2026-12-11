package com.assurance.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.Valid;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Data
public class UpsertTarifUsageRequest {
    @NotNull
    private Long usageId;

    private Long categorieTransportId;
    private BigDecimal puissanceFiscaleMin;
    private BigDecimal puissanceFiscaleMax;
    private BigDecimal nombrePlacesMin;
    private BigDecimal nombrePlacesMax;
    private BigDecimal ptcMin;
    private BigDecimal ptcMax;
    private Long sousClasseId;
    private Set<Long> carburantIds;
    @DecimalMin("0") @Digits(integer = 12, fraction = 2)
    private BigDecimal primeNette;
    @DecimalMin("0") @Digits(integer = 12, fraction = 2)
    private BigDecimal primeParPlace;
    private List<@NotNull @Valid TarifCompagnie> tarifsCompagnies;
    private Boolean actif;

    public record TarifCompagnie(
            @NotEmpty Set<@NotNull Long> compagnieIds,
            @NotNull LocalDate dateDebut,
            LocalDate dateFin,
            @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal primeNette,
            @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal primeParPlace
    ) {}
}
