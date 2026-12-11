package com.assurance.service;

import com.assurance.entity.CapitalResponsabiliteCivile;
import com.assurance.entity.Carburant;
import com.assurance.entity.CategorieClient;
import com.assurance.entity.Client;
import com.assurance.entity.Contrat;
import com.assurance.entity.ContratClient;
import com.assurance.entity.ContratGarantie;
import com.assurance.entity.Garantie;
import com.assurance.entity.LigneGrilleTarifaire;
import com.assurance.entity.Remorque;
import com.assurance.entity.TarifUsage;
import com.assurance.entity.Usage;
import com.assurance.entity.Vehicule;
import com.assurance.enums.ModeTarificationGarantie;
import com.assurance.enums.RoleClientContrat;
import com.assurance.repository.CapitalResponsabiliteCivileRepository;
import com.assurance.repository.CompagnieGarantieRepository;
import com.assurance.repository.LigneGrilleTarifaireRepository;
import com.assurance.repository.TarifUsageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CalculGarantieService {

    private static final BigDecimal DEFAULT_CAPITAL_RC = BigDecimal.valueOf(50_000_000L);
    private static final BigDecimal CYCLOS_CAPITAL_RC = BigDecimal.valueOf(5_000_000L);

    private final ParametreApplicationService parametreApplicationService;
    private final TarifUsageRepository tarifUsageRepository;
    private final TarifUsageAjustementService tarifUsageAjustementService;
    private final CapitalResponsabiliteCivileRepository capitalResponsabiliteCivileRepository;
    private final LigneGrilleTarifaireRepository ligneGrilleTarifaireRepository;
    private final CompagnieGarantieRepository compagnieGarantieRepository;

    public BigDecimal calculerProrata(LocalDate dateEffet, LocalDate dateEcheance) {
        if (dateEffet == null || dateEcheance == null || dateEcheance.isBefore(dateEffet)) {
            return BigDecimal.ONE;
        }
        long joursAnnee = Math.max(1, ChronoUnit.DAYS.between(dateEffet, dateEffet.plusYears(1)));
        long joursCouverts = ChronoUnit.DAYS.between(dateEffet, dateEcheance.plusDays(1));
        return BigDecimal.valueOf(joursCouverts)
                .divide(BigDecimal.valueOf(joursAnnee), 8, RoundingMode.HALF_UP);
    }

    public BigDecimal resolveProrata(Contrat contrat, Vehicule vehicule, Remorque remorque) {
        LocalDate dateEffet = vehicule != null ? vehicule.getDateEffet() : remorque != null ? remorque.getDateEffet() : null;
        LocalDate dateEcheance = vehicule != null ? vehicule.getDateEcheance() : remorque != null ? remorque.getDateEcheance() : null;
        if (dateEffet != null && dateEcheance != null) {
            return calculerProrata(dateEffet, dateEcheance);
        }
        BigDecimal coefficient = vehicule != null ? vehicule.getCoefficientProrata()
                : remorque != null ? remorque.getCoefficientProrata() : null;
        if (coefficient != null && coefficient.compareTo(BigDecimal.ZERO) > 0) {
            return coefficient;
        }
        return contrat == null ? BigDecimal.ONE : calculerProrata(contrat.getDateEffet(), contrat.getDateEcheance());
    }

    public BigDecimal resolveProrata(Contrat contrat, Vehicule vehicule, Remorque remorque, Garantie garantie) {
        return isProrataApplicable(contrat, garantie)
                ? resolveProrata(contrat, vehicule, remorque)
                : BigDecimal.ONE;
    }

    public boolean isProrataApplicable(Contrat contrat, Garantie garantie) {
        if (contrat == null || garantie == null || contrat.getCompagnieAssurance() == null) {
            return true;
        }
        return compagnieGarantieRepository
                .findByCompagnieAssuranceIdAndGarantieId(contrat.getCompagnieAssurance().getId(), garantie.getId())
                .map(configuration -> !Boolean.FALSE.equals(configuration.getProrataApplicable()))
                .orElse(true);
    }

    public BigDecimal appliquerProrata(BigDecimal montant, BigDecimal prorata) {
        if (montant == null) {
            return null;
        }
        return montant.multiply(prorata == null ? BigDecimal.ONE : prorata).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculerPrimePeriodeRestante(
            Contrat contrat,
            ContratGarantie garantie,
            LocalDate dateEffetMouvement
    ) {
        if (contrat == null || garantie == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal primeContrat = garantie.getPrime() == null ? BigDecimal.ZERO : garantie.getPrime();
        BigDecimal prorataOrigine = resolveProrataOrigine(contrat, garantie);
        BigDecimal primeAnnuelle = prorataOrigine.compareTo(BigDecimal.ZERO) > 0
                ? primeContrat.divide(prorataOrigine, 8, RoundingMode.HALF_UP)
                : primeContrat;
        BigDecimal prorataRestant = resolveProrataRestant(contrat, garantie, dateEffetMouvement);
        return primeAnnuelle.multiply(prorataRestant).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal resolveProrataOrigine(Contrat contrat, ContratGarantie garantie) {
        if (!isProrataApplicable(contrat, garantie.getGarantie())) {
            return BigDecimal.ONE;
        }
        BigDecimal coefficient = garantie.getVehicule() != null ? garantie.getVehicule().getCoefficientProrata()
                : garantie.getRemorque() != null ? garantie.getRemorque().getCoefficientProrata() : null;
        if (coefficient != null && coefficient.compareTo(BigDecimal.ZERO) > 0) {
            return coefficient;
        }
        LocalDate dateEffet = garantie.getVehicule() != null ? garantie.getVehicule().getDateEffet()
                : garantie.getRemorque() != null ? garantie.getRemorque().getDateEffet()
                : contrat.getDateEffet();
        LocalDate dateEcheance = garantie.getVehicule() != null ? garantie.getVehicule().getDateEcheance()
                : garantie.getRemorque() != null ? garantie.getRemorque().getDateEcheance()
                : contrat.getDateEcheance();
        return calculerProrata(dateEffet, dateEcheance);
    }

    private BigDecimal resolveProrataRestant(
            Contrat contrat,
            ContratGarantie garantie,
            LocalDate dateEffetMouvement
    ) {
        LocalDate dateDebutCible = garantie.getVehicule() != null ? garantie.getVehicule().getDateEffet()
                : garantie.getRemorque() != null ? garantie.getRemorque().getDateEffet()
                : contrat.getDateEffet();
        LocalDate dateDebutRetour = dateEffetMouvement == null ? dateDebutCible
                : dateDebutCible != null && dateDebutCible.isAfter(dateEffetMouvement)
                        ? dateDebutCible : dateEffetMouvement;
        LocalDate dateEcheance = contrat.getDateEcheance();
        if (dateEcheance == null || dateDebutRetour == null || dateDebutRetour.isAfter(dateEcheance)) {
            return BigDecimal.ZERO;
        }
        if (!isProrataApplicable(contrat, garantie.getGarantie())) {
            return BigDecimal.ONE;
        }
        return calculerProrata(dateDebutRetour, dateEcheance);
    }

    public BigDecimal calculerPrimeLigne(
            LigneGrilleTarifaire ligne,
            ModeTarificationGarantie modeSelectionne,
            BigDecimal capital,
            BigDecimal prorata,
            boolean remorque
    ) {
        if (ligne == null) {
            return null;
        }
        BigDecimal primeLigne = ligne.getPrime();
        BigDecimal taux = resolveTauxLigne(ligne, remorque);
        BigDecimal prime;
        if (modeSelectionne == ModeTarificationGarantie.CAPITAL || modeSelectionne == ModeTarificationGarantie.PRIME_FIXE) {
            prime = taux != null && taux.compareTo(BigDecimal.ZERO) != 0
                    ? percent(taux).multiply(firstNonNull(primeLigne, BigDecimal.ZERO))
                    : primeLigne;
        } else {
            prime = taux == null || capital == null ? primeLigne : percent(taux).multiply(capital);
        }
        return appliquerProrata(prime, prorata);
    }

    public BigDecimal calculerPrimeResponsabiliteCivile(Contrat contrat, Vehicule vehicule, Remorque remorque, Garantie garantie) {
        if (remorque != null) {
            return calculerPrimeRcRemorque(contrat, remorque, garantie);
        }
        if (vehicule != null) {
            return calculerPrimeRcVehicule(contrat, vehicule, garantie);
        }
        return null;
    }

    public BigDecimal resolveCapitalResponsabiliteCivile(Usage usage) {
        String codeUsage = usage == null || usage.getCode() == null ? "DEFAULT" : usage.getCode();
        return capitalResponsabiliteCivileRepository.findByUsageCodeIgnoreCaseAndActifTrue(codeUsage)
                .or(() -> capitalResponsabiliteCivileRepository.findByUsageCodeIgnoreCaseAndActifTrue("DEFAULT"))
                .map(CapitalResponsabiliteCivile::getCapital)
                .orElse(isCyclos(codeUsage) ? CYCLOS_CAPITAL_RC : DEFAULT_CAPITAL_RC);
    }

    public BigDecimal resolveMultiplicateurRc(Contrat contrat, Usage usage) {
        BigDecimal tauxLocationGrille = resolveTauxRcLocationGrille(contrat, usage);
        if (tauxLocationGrille != null) {
            return tauxLocationGrille;
        }
        if (contrat != null && contrat.getTauxRc() != null && contrat.getTauxRc().compareTo(BigDecimal.ZERO) > 0) {
            return contrat.getTauxRc();
        }
        Long agenceId = contrat != null && contrat.getAgence() != null ? contrat.getAgence().getId() : null;
        if (isUsageTpv(contrat, usage)) {
            return parametreApplicationService.getDecimal(agenceId, "MULTIPLICATEUR_RC_TPV", BigDecimal.ONE);
        }
        return parametreApplicationService.getDecimal(agenceId, "MULTIPLICATEUR_RC_DEFAUT", BigDecimal.ONE);
    }

    private BigDecimal resolveTauxRcLocationGrille(Contrat contrat, Usage usage) {
        if (!isContratLocation(contrat) || usage == null || usage.getId() == null || contrat.getGrilleTarifaire() == null) {
            return null;
        }
        Long grilleId = contrat.getGrilleTarifaire().getId();
        if (grilleId == null) {
            return null;
        }
        return ligneGrilleTarifaireRepository
                .findByGrilleTarifaireIdAndUsageIdAndGarantieResponsabiliteCivileTrueAndActifTrueOrderByOrdreAffichageAsc(grilleId, usage.getId())
                .stream()
                .map(LigneGrilleTarifaire::getTaux)
                .filter(taux -> taux != null && taux.compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .orElse(null);
    }

    public BigDecimal resolveTauxLigne(LigneGrilleTarifaire ligne, boolean remorque) {
        if (ligne == null) {
            return null;
        }
        return ligne.getTaux();
    }

    public BigDecimal resolveTauxFranchiseLigne(LigneGrilleTarifaire ligne, boolean remorque) {
        if (ligne == null) {
            return null;
        }
        return ligne.getTauxFranchise();
    }

    public BigDecimal resolveFranchiseMinimaleLigne(LigneGrilleTarifaire ligne, boolean remorque) {
        if (ligne == null) {
            return null;
        }
        return ligne.getFranchiseMinimale();
    }

    private BigDecimal calculerPrimeRcVehicule(Contrat contrat, Vehicule vehicule, Garantie garantie) {
        BigDecimal prime = calculerPrimeRcVehiculeBase(contrat, vehicule, garantie);
        if (prime == null) {
            return null;
        }
        if (Boolean.TRUE.equals(vehicule.getRemorque())) {
            prime = prime.add(prime.multiply(resolveTauxRemorque(contrat, vehicule.getUsage())));
        }
        return prime.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculerPrimeRcVehiculeBase(Contrat contrat, Vehicule vehicule, Garantie garantie) {
        Long companyId = compagnieId(contrat);
        LocalDate date = resolveTarifReferenceDate(contrat, vehicule == null ? null : vehicule.getDateEffet());
        TarifUsage tarif = resolveTarifUsage(vehicule, companyId, date);
        if (tarif == null) {
            return null;
        }
        var specific = tarif.tarifPour(companyId, date);
        BigDecimal prime = specific == null ? tarif.getPrimeNette() : specific.getPrimeNette();
        BigDecimal primeParPlace = specific == null ? tarif.getPrimeParPlace() : specific.getPrimeParPlace();
        BigDecimal nombrePlaces = parsePositiveDecimal(vehicule.getNombrePlaces());
        if (primeParPlace != null && nombrePlaces != null) {
            prime = prime.add(primeParPlace.multiply(nombrePlaces));
        }
        prime = adjustRcTariff(tarif, date, prime, companyId);
        prime = prime.multiply(resolveProrata(contrat, vehicule, null, garantie));
        prime = prime.multiply(resolveCrm(vehicule.getCrm()));
        prime = prime.multiply(resolveCoefficientSahara(contrat));
        prime = prime.multiply(resolveMultiplicateurRc(contrat, vehicule.getUsage()));
        return prime;
    }

    private BigDecimal calculerPrimeRcRemorque(Contrat contrat, Remorque remorque, Garantie garantie) {
        BigDecimal prorata = resolveProrata(contrat, null, remorque, garantie);
        BigDecimal crm = resolveCrm(remorque.getCrm());
        BigDecimal referenceRc = resolveReferenceRcVehicule(contrat, garantie);
        if (referenceRc != null && referenceRc.compareTo(BigDecimal.ZERO) > 0) {
            return referenceRc
                    .multiply(resolveTauxRemorque(contrat))
                    .multiply(prorata)
                    .multiply(crm)
                    .setScale(2, RoundingMode.HALF_UP);
        }

        Long companyId = compagnieId(contrat);
        LocalDate date = resolveTarifReferenceDate(contrat, remorque == null ? null : remorque.getDateEffet());
        TarifUsage tarif = resolveTarifUsageRemorque(remorque, companyId, date);
        if (tarif == null) {
            return null;
        }
        var specific = tarif.tarifPour(companyId, date);
        BigDecimal primeNette = adjustRcTariff(tarif, date,
                specific == null ? tarif.getPrimeNette() : specific.getPrimeNette(), companyId);
        if (primeNette == null) {
            return null;
        }
        return primeNette
                .multiply(prorata)
                .multiply(crm)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal resolveReferenceRcVehicule(Contrat contrat, Garantie garantie) {
        if (contrat == null || contrat.getVehicules() == null || contrat.getVehicules().isEmpty()) {
            return null;
        }
        return contrat.getVehicules().stream()
                .filter(Objects::nonNull)
                .map(vehicule -> calculerPrimeRcVehiculeBase(contrat, vehicule, garantie))
                .filter(prime -> prime != null && prime.compareTo(BigDecimal.ZERO) > 0)
                .max(Comparator.naturalOrder())
                .orElse(null);
    }

    private BigDecimal resolveTauxRemorque(Contrat contrat) {
        return resolveTauxRemorque(contrat, null);
    }

    private BigDecimal resolveTauxRemorque(Contrat contrat, Usage usage) {
        Usage effectiveUsage = usage != null ? usage : resolveUsageDominantVehicules(contrat);
        BigDecimal tauxPourcentage = effectiveUsage == null
                ? BigDecimal.ZERO
                : Optional.ofNullable(effectiveUsage.getTauxExtensionRemorque()).orElse(BigDecimal.ZERO);
        return tauxPourcentage.movePointLeft(2);
    }

    private Usage resolveUsageDominantVehicules(Contrat contrat) {
        if (contrat == null || contrat.getVehicules() == null) {
            return null;
        }
        Map<String, Long> counts = contrat.getVehicules().stream()
                .filter(Objects::nonNull)
                .map(Vehicule::getUsage)
                .filter(Objects::nonNull)
                .map(Usage::getCode)
                .filter(Objects::nonNull)
                .map(code -> code.toUpperCase(Locale.ROOT))
                .collect(Collectors.groupingBy(code -> code, Collectors.counting()));
        String dominantCode = counts.entrySet().stream()
                .max(Comparator.comparingLong((Map.Entry<String, Long> entry) -> entry.getValue())
                        .thenComparingInt(entry -> usagePriority(entry.getKey())))
                .map(Map.Entry::getKey)
                .orElse(null);
        if (dominantCode == null) {
            return null;
        }
        return contrat.getVehicules().stream()
                .filter(Objects::nonNull)
                .map(Vehicule::getUsage)
                .filter(Objects::nonNull)
                .filter(candidate -> dominantCode.equalsIgnoreCase(candidate.getCode()))
                .findFirst()
                .orElse(null);
    }

    private Long compagnieId(Contrat contrat) {
        return contrat == null || contrat.getCompagnieAssurance() == null ? null : contrat.getCompagnieAssurance().getId();
    }

    private BigDecimal adjustRcTariff(TarifUsage tarif, LocalDate date, BigDecimal initial, Long companyId) {
        return companyId == null ? tarifUsageAjustementService.resolveMontantAjuste(tarif, date, initial)
                : tarifUsageAjustementService.resolveMontantAjuste(tarif, date, initial, companyId);
    }

    private TarifUsage resolveTarifUsage(Vehicule vehicule, Long companyId, LocalDate date) {
        if (vehicule == null || vehicule.getUsage() == null) {
            return null;
        }
        List<TarifUsage> tarifs = tarifUsageRepository.findByUsage_IdAndActifTrue(vehicule.getUsage().getId());
        Optional<TarifUsage> exact = tarifs.stream().filter(tarif -> tarif.hasRateFor(companyId, date))
                .filter(tarif -> matchesVehicule(tarif, vehicule)).findFirst();
        if (exact.isPresent()) {
            return exact.get();
        }
        if (Boolean.TRUE.equals(vehicule.getUsage().getByCategorieTransport())) {
            return null;
        }
        return tarifs.size() == 1 && tarifs.get(0).hasRateFor(companyId, date) ? tarifs.get(0) : null;
    }

    private LocalDate resolveTarifReferenceDate(Contrat contrat, LocalDate itemDateEffet) {
        if (itemDateEffet != null) {
            return itemDateEffet;
        }
        if (contrat != null && contrat.getDateEffet() != null) {
            return contrat.getDateEffet();
        }
        return LocalDate.now();
    }

    private TarifUsage resolveTarifUsageRemorque(Remorque remorque, Long companyId, LocalDate date) {
        if (remorque == null || remorque.getUsage() == null) {
            return null;
        }
        List<TarifUsage> tarifs = tarifUsageRepository.findByUsage_IdAndActifTrue(remorque.getUsage().getId());
        Optional<TarifUsage> exact = tarifs.stream().filter(tarif -> tarif.hasRateFor(companyId, date))
                .filter(tarif -> matchesRemorque(tarif, remorque)).findFirst();
        if (exact.isPresent()) {
            return exact.get();
        }
        return tarifs.size() == 1 && tarifs.get(0).hasRateFor(companyId, date) ? tarifs.get(0) : null;
    }

    private boolean matchesVehicule(TarifUsage tarif, Vehicule vehicule) {
        Usage usage = vehicule.getUsage();
        if (!matchesCategorieTransport(tarif.getCategorieTransport(), vehicule.getCategorieTransport(), Boolean.TRUE.equals(usage.getByCategorieTransport()))) {
            return false;
        }
        if (Boolean.TRUE.equals(usage.getBySousClasse())) {
            if (tarif.getSousClasse() == null
                    || !equalsIgnoreCase(tarif.getSousClasse().getCode(), vehicule.getSousClasse())) {
                return false;
            }
        }
        if (Boolean.TRUE.equals(usage.getByPtc())
                && !inRange(parsePositiveDecimal(vehicule.getPtc()), tarif.getPtcMin(), tarif.getPtcMax())) {
            return false;
        }
        if (Boolean.TRUE.equals(usage.getByPuissanceFiscale())
                && !inRange(parsePositiveDecimal(vehicule.getPuissanceFiscale()), tarif.getPuissanceFiscaleMin(), tarif.getPuissanceFiscaleMax())) {
            return false;
        }
        if (Boolean.TRUE.equals(usage.getByCarburant())
                && !matchesCarburant(tarif.getCarburants(), vehicule.getCarburant())) {
            return false;
        }
        return !Boolean.TRUE.equals(usage.getByPrime())
                || inRange(parsePositiveDecimal(vehicule.getNombrePlaces()), tarif.getNombrePlacesMin(), tarif.getNombrePlacesMax());
    }

    private boolean matchesCarburant(Set<Carburant> tarifCarburants, String vehiculeCarburant) {
        if (tarifCarburants == null || tarifCarburants.isEmpty()) {
            return true;
        }
        return tarifCarburants.stream().anyMatch(carburant ->
                equalsIgnoreCase(carburant.getCode(), vehiculeCarburant)
                        || equalsIgnoreCase(carburant.getLibelle(), vehiculeCarburant));
    }

    private boolean matchesCategorieTransport(
            com.assurance.entity.CategorieTransport tarifCategorie,
            com.assurance.entity.CategorieTransport vehiculeCategorie,
            boolean obligatoire
    ) {
        if (tarifCategorie == null) {
            return !obligatoire || vehiculeCategorie == null;
        }
        return vehiculeCategorie != null && tarifCategorie.getId().equals(vehiculeCategorie.getId());
    }

    private boolean matchesRemorque(TarifUsage tarif, Remorque remorque) {
        if (Boolean.TRUE.equals(remorque.getUsage().getByPtc())) {
            return inRange(parsePositiveDecimal(remorque.getPtc()), tarif.getPtcMin(), tarif.getPtcMax());
        }
        return true;
    }

    private BigDecimal resolveCoefficientSahara(Contrat contrat) {
        if (contrat == null || !Boolean.TRUE.equals(contrat.getReductionSaharienne())) {
            return BigDecimal.ONE;
        }
        BigDecimal coefficient = contrat.getCoefficientSahara();
        return coefficient == null ? BigDecimal.ONE : coefficient;
    }

    private boolean isUsageTpv(Contrat contrat, Usage usage) {
        if (usage != null && isUsageInCategorie(usage, "TPV")) {
            return true;
        }
        if (contrat != null && contrat.getUsage() != null && isUsageInCategorie(contrat.getUsage(), "TPV")) {
            return true;
        }
        if (contrat == null || contrat.getVehicules() == null) {
            return false;
        }
        return contrat.getVehicules().stream()
                .map(Vehicule::getUsage)
                .filter(Objects::nonNull)
                .anyMatch(candidate -> isUsageInCategorie(candidate, "TPV"));
    }

    private boolean isContratLocation(Contrat contrat) {
        if (contrat == null || contrat.getClients() == null) {
            return false;
        }
        boolean proprietaireLocation = contrat.getClients().stream()
                .filter(Objects::nonNull)
                .filter(link -> link.getRole() == RoleClientContrat.PROPRIETAIRE)
                .map(ContratClient::getClient)
                .anyMatch(this::isClientLocation);
        if (proprietaireLocation) {
            return true;
        }
        return contrat.getClients().stream()
                .filter(Objects::nonNull)
                .map(ContratClient::getClient)
                .anyMatch(this::isClientLocation);
    }

    private boolean isClientLocation(Client client) {
        if (client == null) {
            return false;
        }
        CategorieClient categorieClient = client.getCategorieClient();
        return categorieClient != null && equalsIgnoreCase(categorieClient.getCode(), "LOCATION");
    }

    private boolean isUsageInCategorie(Usage usage, String codeCategorie) {
        if (usage == null || usage.getCode() == null) {
            return false;
        }
        return usage.getCode().startsWith("B") || (usage.getCriteria() != null && usage.getCriteria().equalsIgnoreCase(codeCategorie));
    }

    private BigDecimal resolveCrm(String crm) {
        BigDecimal parsed = parsePositiveDecimal(crm);
        return parsed == null ? BigDecimal.ONE : parsed;
    }

    private BigDecimal parsePositiveDecimal(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(raw.trim().replace(",", "."));
            return value.compareTo(BigDecimal.ZERO) > 0 ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private boolean inRange(BigDecimal value, BigDecimal min, BigDecimal max) {
        if (value == null) {
            return false;
        }
        return (min == null || value.compareTo(min) >= 0) && (max == null || value.compareTo(max) <= 0);
    }

    private boolean equalsIgnoreCase(String left, String right) {
        if (left == null || right == null) {
            return false;
        }
        return left.trim().equalsIgnoreCase(right.trim());
    }

    private boolean isCyclos(String usageCode) {
        return usageCode != null && usageCode.toUpperCase(Locale.ROOT).contains("CYCLO");
    }

    private int usagePriority(String usageCode) {
        return switch (usageCode) {
            case "C2" -> 3;
            case "C1" -> 2;
            case "A" -> 1;
            default -> 0;
        };
    }

    private BigDecimal percent(BigDecimal value) {
        return value.divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP);
    }

    @SafeVarargs
    private final <T> T firstNonNull(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
