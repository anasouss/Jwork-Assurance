package com.assurance.service;

import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.activity.TariffAdjustmentActivity;
import com.assurance.dto.request.BulkUpdateTarifUsageRequest;
import com.assurance.dto.response.AjustementTarifUsageResponse;
import com.assurance.dto.response.AjustementTarifUsageResponse.StatutApplication;
import com.assurance.dto.response.PageMetadata;
import com.assurance.dto.response.PagedResponse;
import com.assurance.entity.AjustementTarifUsage;
import com.assurance.entity.Carburant;
import com.assurance.entity.CompagnieAssurance;
import com.assurance.entity.LigneAjustementTarifUsage;
import com.assurance.entity.TarifUsage;
import com.assurance.enums.SensAjustementTarifUsage;
import com.assurance.enums.TypeCalculAjustementTarifUsage;
import com.assurance.enums.TypeOperationTarifUsage;
import com.assurance.exception.BadRequestException;
import com.assurance.repository.AjustementTarifUsageRepository;
import com.assurance.repository.CompagnieAssuranceRepository;
import com.assurance.repository.LigneAjustementTarifUsageRepository;
import com.assurance.repository.TarifUsageRepository;
import com.assurance.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TarifUsageAjustementService {

    private final TarifUsageRepository tarifUsageRepository;
    private final AjustementTarifUsageRepository ajustementRepository;
    private final LigneAjustementTarifUsageRepository ligneRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final BusinessActivityRecorder activityRecorder;
    private final CompagnieAssuranceRepository compagnieRepository;

    @Transactional
    public AjustementTarifUsageResponse apply(BulkUpdateTarifUsageRequest request) {
        validate(request);
        List<TarifUsage> targets = resolveTargets(request);
        if (targets.isEmpty()) {
            throw new BadRequestException("Aucun tarif actif ne correspond a la selection");
        }

        Set<Long> companyIds = new java.util.LinkedHashSet<>(request.getCompagnieIds() == null
                ? List.of() : request.getCompagnieIds());
        if (companyIds.isEmpty()) {
            return applyBatch(request, targets, null);
        }
        List<CompagnieAssurance> companies = compagnieRepository.findAllById(companyIds);
        if (companies.size() != companyIds.size()) {
            throw new BadRequestException("Une compagnie sélectionnée est introuvable.");
        }
        AjustementTarifUsageResponse result = null;
        Set<Long> treated = new HashSet<>();
        for (CompagnieAssurance company : companies) {
            List<TarifUsage> applicable = targets.stream().filter(tarif -> tarif.getPrimeNette() != null
                    || tarif.getTarifsCompagnies().stream().anyMatch(rate -> company.getId().equals(rate.getCompagnie().getId())
                            && (request.getDateFin() == null || !rate.getDateDebut().isAfter(request.getDateFin()))
                            && (rate.getDateFin() == null || !rate.getDateFin().isBefore(request.getDateDebut())))).toList();
            if (applicable.isEmpty()) {
                throw new BadRequestException("Aucun tarif applicable à la compagnie " + company.getNom() + ".");
            }
            var current = applyBatch(request, applicable, company);
            if (result == null) {
                result = current;
            }
            applicable.forEach(tarif -> treated.add(tarif.getId()));
        }
        result.setNombreTarifs(treated.size());
        return result;
    }

    private AjustementTarifUsageResponse applyBatch(BulkUpdateTarifUsageRequest request, List<TarifUsage> targets,
            CompagnieAssurance company) {
        boolean adjustment = request.getTypeOperation() == TypeOperationTarifUsage.AJUSTEMENT;
        AjustementTarifUsage batch = ajustementRepository.save(AjustementTarifUsage.builder()
                .compagnie(company)
                .typeOperation(request.getTypeOperation())
                .typeCalcul(adjustment ? request.getTypeCalcul() : null)
                .sens(adjustment ? request.getSens() : null)
                .valeur(adjustment ? request.getValue() : null)
                .dateDebut(request.getDateDebut())
                .dateFin(request.getDateFin())
                .motif(normalizeMotif(request.getMotif(), request.getTypeOperation()))
                .build());
        List<LigneAjustementTarifUsage> lines = targets.stream()
                .map(tarif -> createLine(batch, tarif, request))
                .toList();
        ligneRepository.saveAll(lines);
        activityRecorder.recordGlobalReference(TariffAdjustmentActivity.command(batch, lines));
        return toResponse(batch, lines, null, null);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AjustementTarifUsageResponse> history(int page, int size, Long tarifId, Long compagnieId) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<AjustementTarifUsage> result = tarifId == null && compagnieId == null
                ? ajustementRepository.findAllByOrderByCreatedAtDescIdDesc(pageable)
                : ajustementRepository.findHistory(tarifId, compagnieId, pageable);
        Map<Long, String> users = userNames(result.getContent());
        LocalDate today = LocalDate.now();
        Long effectiveOperationId = tarifId == null || result.isEmpty() ? null : tarifUsageRepository.findById(tarifId)
                .filter(tarif -> Boolean.TRUE.equals(tarif.getActif()))
                .map(tarif -> resolvePremiums(List.of(tarif), today, compagnieId).get(tarifId))
                .map(ResolvedPremium::operationId)
                .orElse(null);
        List<AjustementTarifUsageResponse> items = result.getContent().stream()
                .map(batch -> toResponse(
                        batch,
                        tarifId == null
                                ? ligneRepository.findByAjustementIdOrderByTarifUsageIdAsc(batch.getId())
                                : ligneRepository.findByAjustementIdAndTarifUsageId(batch.getId(), tarifId),
                        users.get(batch.getCreatedByUserId()),
                        tarifId == null ? null : applicationStatus(batch, effectiveOperationId, today)
                ))
                .toList();
        return PagedResponse.<AjustementTarifUsageResponse>builder()
                .items(items)
                .page(PageMetadata.from(result))
                .build();
    }

    private StatutApplication applicationStatus(AjustementTarifUsage batch, Long effectiveOperationId, LocalDate today) {
        if (batch.getDateDebut().isAfter(today)) {
            return StatutApplication.PROGRAMME;
        }
        return batch.getId().equals(effectiveOperationId) ? StatutApplication.EN_VIGUEUR : null;
    }

    @Transactional(readOnly = true)
    public BigDecimal resolvePrimeNette(TarifUsage tarif, LocalDate referenceDate) {
        return resolveMontantAjuste(
                tarif,
                referenceDate,
                tarif == null ? null : tarif.getPrimeNette()
        );
    }

    @Transactional(readOnly = true)
    public BigDecimal resolveMontantAjuste(
            TarifUsage tarif,
            LocalDate referenceDate,
            BigDecimal montantInitial
    ) {
        return resolveMontantAjuste(tarif, referenceDate, montantInitial, null);
    }

    @Transactional(readOnly = true)
    public BigDecimal resolveMontantAjuste(TarifUsage tarif, LocalDate referenceDate, BigDecimal montantInitial, Long companyId) {
        if (tarif == null || tarif.getId() == null || montantInitial == null) {
            return montantInitial;
        }
        LocalDate reference = referenceDate == null ? LocalDate.now() : referenceDate;
        List<LigneAjustementTarifUsage> lines = companyId == null
                ? ligneRepository.findApplicable(tarif.getId(), reference, PageRequest.of(0, 1))
                : ligneRepository.findApplicableForCompany(List.of(tarif.getId()), reference, companyId);
        return lines.stream()
                .map(line -> applyAdjustment(line.getAjustement(), montantInitial))
                .findFirst()
                .orElse(montantInitial);
    }

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> resolvePrimeNettes(Collection<TarifUsage> tarifs, LocalDate referenceDate) {
        return resolvePrimeNettes(tarifs, referenceDate, null);
    }

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> resolvePrimeNettes(Collection<TarifUsage> tarifs, LocalDate referenceDate, Long companyId) {
        Map<Long, BigDecimal> amounts = new LinkedHashMap<>();
        resolvePremiums(tarifs, referenceDate, companyId)
                .forEach((id, premium) -> amounts.put(id, premium.amount()));
        return amounts;
    }

    public record AppliedAdjustment(
            TypeCalculAjustementTarifUsage typeCalcul,
            SensAjustementTarifUsage sens,
            BigDecimal valeur,
            LocalDate dateDebut,
            LocalDate dateFin
    ) {}

    public record ResolvedPremium(BigDecimal amount, AppliedAdjustment adjustment, Long operationId) {}

    @Transactional(readOnly = true)
    public Map<Long, ResolvedPremium> resolvePremiums(Collection<TarifUsage> tarifs, LocalDate referenceDate, Long companyId) {
        if (tarifs == null || tarifs.isEmpty()) {
            return Map.of();
        }
        Map<Long, ResolvedPremium> result = new LinkedHashMap<>();
        LocalDate date = referenceDate == null ? LocalDate.now() : referenceDate;
        tarifs.stream()
                .filter(tarif -> tarif.getId() != null)
                .forEach(tarif -> result.put(tarif.getId(), new ResolvedPremium(basePremium(tarif, companyId, date), null, null)));
        if (result.isEmpty()) {
            return result;
        }
        Set<Long> adjusted = new HashSet<>();
        var lines = companyId == null ? ligneRepository.findApplicable(result.keySet(), date)
                : ligneRepository.findApplicableForCompany(result.keySet(), date, companyId);
        lines.forEach(line -> {
            Long tarifId = line.getTarifUsage().getId();
            ResolvedPremium base = result.get(tarifId);
            if (base != null && base.amount() != null && adjusted.add(tarifId)) {
                AjustementTarifUsage adjustment = line.getAjustement();
                AppliedAdjustment applied = adjustment != null && adjustment.getTypeOperation() == TypeOperationTarifUsage.AJUSTEMENT
                        ? new AppliedAdjustment(adjustment.getTypeCalcul(), adjustment.getSens(), adjustment.getValeur(),
                                adjustment.getDateDebut(), adjustment.getDateFin())
                        : null;
                result.put(tarifId, new ResolvedPremium(applyAdjustment(adjustment, base.amount()), applied,
                        adjustment == null ? null : adjustment.getId()));
            }
        });
        return result;
    }

    private BigDecimal basePremium(TarifUsage tarif, Long companyId, LocalDate date) {
        var specific = tarif.tarifPour(companyId, date);
        return specific == null ? tarif.getPrimeNette() : specific.getPrimeNette();
    }

    @Transactional(readOnly = true)
    public boolean hasHistory(Long tarifUsageId) {
        return tarifUsageId != null && ligneRepository.existsByTarifUsageId(tarifUsageId);
    }

    private void validate(BulkUpdateTarifUsageRequest request) {
        if (request.getDateFin() != null && request.getDateFin().isBefore(request.getDateDebut())) {
            throw new BadRequestException("La date de fin doit etre posterieure ou egale a la date de debut");
        }
        if (request.getTypeOperation() == TypeOperationTarifUsage.AJUSTEMENT
                && (request.getTypeCalcul() == null || request.getSens() == null
                || request.getValue() == null || request.getValue().signum() <= 0)) {
            throw new BadRequestException("Le type, le sens et une valeur positive sont obligatoires");
        }
    }

    private List<TarifUsage> resolveTargets(BulkUpdateTarifUsageRequest request) {
        Set<Long> tarifIds = new HashSet<>(request.getTarifIds() == null ? List.of() : request.getTarifIds());
        Set<Long> usageIds = new HashSet<>(request.getUsageIds() == null ? List.of() : request.getUsageIds());
        return tarifUsageRepository.findAll().stream()
                .filter(tarif -> Boolean.TRUE.equals(tarif.getActif()))
                .filter(tarif -> tarifIds.isEmpty() || tarifIds.contains(tarif.getId()))
                .filter(tarif -> !tarifIds.isEmpty()
                        || usageIds.isEmpty()
                        || (tarif.getUsage() != null && usageIds.contains(tarif.getUsage().getId())))
                .toList();
    }

    private LigneAjustementTarifUsage createLine(
            AjustementTarifUsage batch,
            TarifUsage tarif,
            BulkUpdateTarifUsageRequest request
    ) {
        BigDecimal initial = basePremium(tarif, batch.getCompagnie() == null ? null : batch.getCompagnie().getId(),
                request.getDateDebut());
        BigDecimal applied = initial == null ? null : applyAdjustment(batch, initial);
        return LigneAjustementTarifUsage.builder()
                .ajustement(batch)
                .tarifUsage(tarif)
                .primeNetteInitiale(initial)
                .primeNetteAppliquee(applied)
                .usageCodeSnapshot(tarif.getUsage() == null ? null : tarif.getUsage().getCode())
                .descriptionSnapshot(describe(tarif))
                .build();
    }

    private BigDecimal adjust(
            BigDecimal initial,
            TypeCalculAjustementTarifUsage type,
            SensAjustementTarifUsage direction,
            BigDecimal value
    ) {
        BigDecimal adjusted;
        if (type == TypeCalculAjustementTarifUsage.POURCENTAGE) {
            BigDecimal factor = value.divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP);
            adjusted = direction == SensAjustementTarifUsage.BAISSE
                    ? initial.multiply(BigDecimal.ONE.subtract(factor))
                    : initial.multiply(BigDecimal.ONE.add(factor));
        } else {
            adjusted = direction == SensAjustementTarifUsage.BAISSE
                    ? initial.subtract(value)
                    : initial.add(value);
        }
        return money(adjusted.max(BigDecimal.ZERO));
    }

    private BigDecimal applyAdjustment(AjustementTarifUsage adjustment, BigDecimal initial) {
        if (adjustment == null || adjustment.getTypeOperation() == TypeOperationTarifUsage.REINITIALISATION) {
            return money(initial);
        }
        return adjust(initial, adjustment.getTypeCalcul(), adjustment.getSens(), adjustment.getValeur());
    }

    private AjustementTarifUsageResponse toResponse(
            AjustementTarifUsage batch,
            List<LigneAjustementTarifUsage> lines,
            String userName,
            StatutApplication statutApplication
    ) {
        return AjustementTarifUsageResponse.builder()
                .id(batch.getId())
                .compagnieAssuranceId(batch.getCompagnie() == null ? null : batch.getCompagnie().getId())
                .compagnieAssuranceNom(batch.getCompagnie() == null ? null : batch.getCompagnie().getNom())
                .typeOperation(batch.getTypeOperation())
                .typeCalcul(batch.getTypeCalcul())
                .sens(batch.getSens())
                .valeur(batch.getValeur())
                .dateDebut(batch.getDateDebut())
                .dateFin(batch.getDateFin())
                .statutApplication(statutApplication)
                .motif(batch.getMotif())
                .createdByUserId(batch.getCreatedByUserId())
                .createdByName(userName)
                .createdAt(batch.getCreatedAt())
                .nombreTarifs(lines.size())
                .lignes(lines.stream().map(this::toLineResponse).toList())
                .build();
    }

    private AjustementTarifUsageResponse.Ligne toLineResponse(LigneAjustementTarifUsage line) {
        TarifUsage tarif = line.getTarifUsage();
        return AjustementTarifUsageResponse.Ligne.builder()
                .tarifUsageId(tarif.getId())
                .usageCode(line.getUsageCodeSnapshot())
                .description(line.getDescriptionSnapshot())
                .primeNetteInitiale(line.getPrimeNetteInitiale())
                .primeNetteAppliquee(line.getPrimeNetteAppliquee())
                .build();
    }

    private String describe(TarifUsage tarif) {
        return List.of(
                        text(tarif.getCategorieTransport() == null ? null : tarif.getCategorieTransport().getLibelle()),
                        tarif.getCarburants().stream()
                                .map(Carburant::getLibelle)
                                .sorted(String.CASE_INSENSITIVE_ORDER)
                                .collect(Collectors.joining(", ")),
                        text(tarif.getSousClasse() == null ? null : tarif.getSousClasse().getCode()),
                        range("PF", tarif.getPuissanceFiscaleMin(), tarif.getPuissanceFiscaleMax()),
                        range("Places", tarif.getNombrePlacesMin(), tarif.getNombrePlacesMax()),
                        range("PTC", tarif.getPtcMin(), tarif.getPtcMax())
                ).stream()
                .filter(value -> !value.isBlank())
                .collect(Collectors.joining(" · "));
    }

    private Map<Long, String> userNames(List<AjustementTarifUsage> adjustments) {
        Set<Long> ids = adjustments.stream()
                .map(AjustementTarifUsage::getCreatedByUserId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> result = new HashMap<>();
        utilisateurRepository.findAllById(ids).forEach(user -> result.put(user.getId(), user.getFullName()));
        return result;
    }

    private String normalizeMotif(String motif, TypeOperationTarifUsage operation) {
        String normalized = motif == null ? "" : motif.trim();
        if (!normalized.isEmpty()) {
            return normalized;
        }
        return operation == TypeOperationTarifUsage.REINITIALISATION
                ? "Reinitialisation au tarif initial"
                : "Ajustement tarifaire";
    }

    private String range(String label, BigDecimal min, BigDecimal max) {
        if (min == null && max == null) {
            return "";
        }
        return label + " " + text(min) + "/" + text(max);
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
