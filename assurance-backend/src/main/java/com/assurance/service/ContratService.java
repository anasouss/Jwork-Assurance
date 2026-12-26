package com.assurance.service;

import com.assurance.activity.ActivityAction;
import com.assurance.activity.ActivityCommand;
import com.assurance.activity.ActivityChange;
import com.assurance.activity.ActivityModule;
import com.assurance.activity.ActivityRecordType;
import com.assurance.activity.ActivityReference;
import com.assurance.activity.ActivityValues;
import com.assurance.activity.AmendmentActivity;
import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.activity.ContractActivity;
import com.assurance.service.renewal.RenewalPolicy;

import com.assurance.dto.request.CreateClientRequest;
import com.assurance.dto.request.CreateContratRequest;
import com.assurance.dto.request.ConvertirProspectionRequest;
import com.assurance.dto.request.AvenantRequest;
import com.assurance.dto.request.MouvementContratRequest;
import com.assurance.dto.request.UpsertAssistanceContratRequest;
import com.assurance.dto.response.AssistanceContratResponse;
import com.assurance.dto.response.AvenantDetailResponse;
import com.assurance.dto.response.ClientResponse;
import com.assurance.dto.response.ContratResponse;
import com.assurance.dto.response.DraftContractSettingsPreview;
import com.assurance.dto.response.QuittanceResponse;
import com.assurance.dto.response.RecalculTarifsBrouillonResponse;
import com.assurance.entity.*;
import com.assurance.enums.CategorieMouvementContrat;
import com.assurance.enums.CategorieQuittance;
import com.assurance.enums.ChampMoteurSousClasse;
import com.assurance.enums.ModeSaisieGarantieContrat;
import com.assurance.enums.ModeFacturationContrat;
import com.assurance.enums.ModeTermeRenouvellement;
import com.assurance.enums.ModeTarificationGarantie;
import com.assurance.enums.NatureSnapshotMouvement;
import com.assurance.enums.NatureElementFacturable;
import com.assurance.enums.RoleClientContrat;
import com.assurance.enums.SourceValeurGarantie;
import com.assurance.enums.StatutContrat;
import com.assurance.enums.StatutElementFacturable;
import com.assurance.enums.StatutMouvementContrat;
import com.assurance.enums.TypeContrat;
import com.assurance.enums.TypeGarantie;
import com.assurance.enums.TypeImpactMouvement;
import com.assurance.enums.TypeMouvementStockAttestation;
import com.assurance.enums.TypePayeurPrime;
import com.assurance.enums.TypeClient;
import com.assurance.exception.BadRequestException;
import com.assurance.exception.ResourceNotFoundException;
import com.assurance.repository.*;
import com.assurance.service.avenant.AvenantExtensionGuaranteeValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ContratService {

    private final AgenceRepository agenceRepository;
    private final BrancheAssuranceRepository brancheAssuranceRepository;
    private final CompagnieAssuranceRepository compagnieAssuranceRepository;
    private final ConventionRepository conventionRepository;
    private final CategorieClientRepository categorieClientRepository;
    private final ClientRepository clientRepository;
    private final VilleRepository villeRepository;
    private final ContratRepository contratRepository;
    private final NumeroDossierSequenceRepository numeroDossierSequenceRepository;
    private final ContratClientRepository contratClientRepository;
    private final VehiculeRepository vehiculeRepository;
    private final RemorqueRepository remorqueRepository;
    private final GarantieRepository garantieRepository;
    private final ContratGarantieRepository contratGarantieRepository;
    private final LigneGrilleTarifaireRepository ligneGrilleTarifaireRepository;
    private final UsageRepository usageRepository;
    private final GrilleTarifaireRepository grilleTarifaireRepository;
    private final MarqueRepository marqueRepository;
    private final CarrosserieRepository carrosserieRepository;
    private final CategorieTransportRepository categorieTransportRepository;
    private final SousClasseRepository sousClasseRepository;
    private final TarifUsageRepository tarifUsageRepository;
    private final FormuleGarantiePersonneRepository formuleGarantiePersonneRepository;
    private final AssistanceContratRepository assistanceContratRepository;
    private final AssistanceContratService assistanceContratService;
    private final ClientService clientService;
    private final GroupeClientService groupeClientService;
    private final CalculGarantieService calculGarantieService;
    private final ParametreApplicationService parametreApplicationService;
    private final QuittanceCalculService quittanceCalculService;
    private final AvenantManualQuittanceService avenantManualQuittanceService;
    private final ElementFacturableCibleService elementFacturableCibleService;
    private final MouvementContratService mouvementContratService;
    private final MouvementContratRepository mouvementContratRepository;
    private final AvenantDraftRepository avenantDraftRepository;
    private final AvenantDraftService avenantDraftService;
    private final MouvementVehiculeRepository mouvementVehiculeRepository;
    private final MouvementRemorqueRepository mouvementRemorqueRepository;
    private final MouvementGarantieRepository mouvementGarantieRepository;
    private final QuittanceRepository quittanceRepository;
    private final LigneQuittanceRepository ligneQuittanceRepository;
    private final AffectationQuittanceCompagnieRepository affectationQuittanceCompagnieRepository;
    private final LigneDocumentClientRepository ligneDocumentClientRepository;
    private final AffectationReglementClientRepository affectationReglementClientRepository;
    private final ElementFacturableRepository elementFacturableRepository;
    private final ElementFacturableCibleRepository elementFacturableCibleRepository;
    private final PieceJointeRepository pieceJointeRepository;
    private final CarteVerteRepository carteVerteRepository;
    private final MouvementStockAttestationRepository mouvementStockAttestationRepository;
    private final AttestationStockService attestationStockService;
    private final EcheanceService echeanceService;
    private final AvenantExtensionGuaranteeValidator avenantExtensionGuaranteeValidator;
    private final RenewalPolicy renewalPolicy;
    private final ContractDirectModificationPolicy directModificationPolicy;
    private final AuditEventService auditEventService;
    private final BusinessActivityRecorder businessActivityRecorder;
    private final AmendmentActivity amendmentActivity;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    private void bindAgence(CreateContratRequest request, Long agenceId) {
        if (agenceId == null) {
            throw new BadRequestException("Aucune agence active pour cette operation");
        }
        request.setAgenceId(agenceId);
    }

    private GrilleTarifaire requireAccessibleGrilleTarifaire(Long agenceId, Long grilleId) {
        return grilleTarifaireRepository.findAccessibleById(agenceId, grilleId)
                .orElseThrow(() -> new ResourceNotFoundException("GrilleTarifaire", grilleId));
    }

    private LigneGrilleTarifaire requireAccessibleLigneGrilleTarifaire(Long agenceId, Long ligneId) {
        return ligneGrilleTarifaireRepository.findAccessibleById(agenceId, ligneId)
                .orElseThrow(() -> new ResourceNotFoundException("LigneGrilleTarifaire", ligneId));
    }

    private BrancheAssurance automobileBranch() {
        return brancheAssuranceRepository.findByCodeIgnoreCase("AUTOMOBILE")
                .filter(branch -> Boolean.TRUE.equals(branch.getActif()))
                .orElseThrow(() -> new IllegalStateException("La branche Automobile n'est pas configurée"));
    }

    private Garantie requireGuaranteeForContract(Contrat contrat, Long guaranteeId) {
        Garantie guarantee = garantieRepository.findById(guaranteeId)
                .orElseThrow(() -> new ResourceNotFoundException("Garantie", guaranteeId));
        if (contrat.getBrancheAssurance() == null || guarantee.getBrancheAssurance() == null
                || !Objects.equals(contrat.getBrancheAssurance().getId(), guarantee.getBrancheAssurance().getId())) {
            throw new BadRequestException("La garantie ne correspond pas à la branche du contrat");
        }
        return guarantee;
    }

    @Transactional
    public ContratResponse create(Long agenceId, CreateContratRequest request) {
        bindAgence(request, agenceId);
        validateSubclassDriverRequirements(request);
        return businessActivityRecorder.perform(() -> createContrat(request), result ->
                ContractActivity.command(null, result, ActivityAction.CREATED,
                        Boolean.TRUE.equals(result.getProspection()) ? "Devis créé" : "Contrat créé", "CONTRACT_CREATION"));
    }

    @Transactional
    public ContratResponse createRenouvellementDraft(
            Long agenceId,
            Long contratOrigineId,
            ModeTermeRenouvellement modeTerme
    ) {
        Contrat source = contratRepository.findByAgenceIdAndIdForUpdate(agenceId, contratOrigineId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratOrigineId));
        validateRenewalSource(source, modeTerme);

        Contrat existingDraft = contratRepository
                .findFirstByAgenceIdAndContratOrigineIdAndStatutAndBrouillonTrueOrderByCreatedAtDesc(
                        agenceId,
                        contratOrigineId,
                        StatutContrat.DRAFT
                )
                .orElse(null);
        if (existingDraft != null) {
            return toResponse(existingDraft);
        }
        return businessActivityRecorder.perform(() -> createRenewalDraftRecord(source, modeTerme), result ->
                ContractActivity.command(null, result, ActivityAction.CREATED,
                        "Brouillon de renouvellement créé", "RENEWAL_DRAFT_CREATION"));
    }

    private ContratResponse createRenewalDraftRecord(Contrat source, ModeTermeRenouvellement modeTerme) {
        List<DraftAssistanceSnapshot> assistanceSnapshots = snapshotDraftAssistances(source, true);
        CreateContratRequest request = buildRenewalDraftRequest(source, modeTerme);
        Contrat draft = Contrat.builder()
                .agence(source.getAgence())
                .contratOrigine(source)
                .brancheAssurance(source.getBrancheAssurance())
                .typeContrat(source.getTypeContrat())
                .modeTermeRenouvellement(modeTerme)
                .statut(StatutContrat.DRAFT)
                .brouillon(true)
                .prospection(false)
                .build();
        draft = contratRepository.save(draft);
        applyDraftRequest(draft, request);
        restoreRenewalDraftAssistances(draft, activeVehicules(draft), assistanceSnapshots);
        return toResponse(draft);
    }

    @Transactional
    public ContratResponse finalizeRenouvellementDraft(
            Long agenceId,
            Long draftId,
            ModeTermeRenouvellement modeTerme
    ) {
        Contrat draftReference = contratRepository.findByAgenceIdAndId(agenceId, draftId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", draftId));
        Contrat sourceReference = draftReference.getContratOrigine();
        if (sourceReference == null) {
            throw new BadRequestException("Ce contrat n'est pas un brouillon de renouvellement");
        }
        Contrat source = contratRepository.findByAgenceIdAndIdForUpdate(agenceId, sourceReference.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", sourceReference.getId()));
        Contrat draft = contratRepository.findByAgenceIdAndIdForUpdate(agenceId, draftId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", draftId));

        if (draft.getStatut() == StatutContrat.ACTIVE
                && !Boolean.TRUE.equals(draft.getBrouillon())
                && Boolean.TRUE.equals(source.getRenouvele())) {
            return toResponse(draft);
        }
        if (draft.getStatut() != StatutContrat.DRAFT || !Boolean.TRUE.equals(draft.getBrouillon())) {
            throw new BadRequestException("Le brouillon de renouvellement a déjà été finalisé ou n'est plus modifiable");
        }
        ContratResponse before = toResponse(draft);
        return businessActivityRecorder.perform(() -> finalizeRenewalDraftRecord(draft, source, modeTerme), result ->
                ContractActivity.command(before, result, ActivityAction.RENEWED,
                        "Renouvellement validé", "RENEWAL_VALIDATION"));
    }

    private ContratResponse finalizeRenewalDraftRecord(Contrat draft, Contrat source, ModeTermeRenouvellement modeTerme) {
        ModeTermeRenouvellement resolvedMode = modeTerme == null
                ? ModeTermeRenouvellement.CABINET
                : modeTerme;
        validateRenewalSource(source, resolvedMode);
        validatePersistedRenewalDraft(draft);

        List<Vehicule> vehicules = activeVehicules(draft);
        List<Remorque> remorques = activeRemorques(draft);
        List<ContratGarantie> garanties = activeGaranties(draft);
        draft.setModeTermeRenouvellement(resolvedMode);
        if (!hasText(draft.getNumeroDossier())) {
            draft.setNumeroDossier(nextNumeroDossier(draft.getAgence(), draft.getCompagnieAssurance(), draft.getDateEffet()));
        }
        draft.setProspection(false);
        draft.setBrouillon(false);
        draft.setStatut(StatutContrat.ACTIVE);
        contratRepository.save(draft);

        mouvementContratService.creerRenouvellement(draft, source, vehicules, remorques, garanties);
        source.setRenouvele(true);
        source.setStatut(StatutContrat.RENEWED);
        contratRepository.save(source);
        return toResponse(draft);
    }

    private void validatePersistedRenewalDraft(Contrat draft) {
        if (draft.getCompagnieAssurance() == null) {
            throw new BadRequestException("La compagnie est obligatoire dans le brouillon de renouvellement");
        }
        if (draft.getDateEffet() == null || draft.getDateEcheance() == null) {
            throw new BadRequestException("La période du brouillon de renouvellement est incomplète");
        }
        if (draft.getDateEffet().isAfter(draft.getDateEcheance())) {
            throw new BadRequestException("La période du brouillon de renouvellement est invalide");
        }
        if (draft.getClients() == null || draft.getClients().isEmpty()) {
            throw new BadRequestException("Le brouillon de renouvellement doit contenir au moins un client");
        }
        if (activeVehicules(draft).isEmpty()) {
            throw new BadRequestException("Le brouillon de renouvellement doit contenir au moins un véhicule");
        }
        if (activeGaranties(draft).isEmpty()) {
            throw new BadRequestException("Le brouillon de renouvellement doit contenir au moins une garantie");
        }
    }

    @Transactional
    public ContratResponse createDraft(Long agenceId, CreateContratRequest request) {
        return businessActivityRecorder.perform(() -> createDraftRecord(agenceId, request), result ->
                ContractActivity.command(null, result, ActivityAction.CREATED,
                        Boolean.TRUE.equals(result.getProspection()) ? "Brouillon de devis créé" : "Brouillon de contrat créé", "CONTRACT_DRAFT_CREATION"));
    }

    private ContratResponse createDraftRecord(Long agenceId, CreateContratRequest request) {
        bindAgence(request, agenceId);
        if (request.getTypeContrat() == null) {
            throw new BadRequestException("Le type de contrat est obligatoire");
        }
        Agence agence = agenceRepository.findById(request.getAgenceId())
                .orElseThrow(() -> new ResourceNotFoundException("Agence", request.getAgenceId()));
        Contrat contrat = Contrat.builder()
                .agence(agence)
                .brancheAssurance(automobileBranch())
                .typeContrat(request.getTypeContrat())
                .statut(StatutContrat.DRAFT)
                .brouillon(true)
                .build();
        contrat = contratRepository.save(contrat);
        applyDraftRequest(contrat, request);
        return toResponse(contrat);
    }

    @Transactional(readOnly = true)
    public ContratResponse getDraft(Long agenceId, Long contratId) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId);
        return toResponse(contrat);
    }

    @Transactional
    public ContratResponse updateDraft(Long agenceId, Long contratId, CreateContratRequest request) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId, true);
        requireContractEditingPermission(contrat);
        ContratResponse before = toResponse(contrat);
        String operation = com.assurance.security.AuditRequestContext.getOperationCode();
        String title = switch (operation == null ? "" : operation) {
            case "CONTRACT_SUBSCRIBER_SAVED" -> "Souscripteur enregistré";
            case "CONTRACT_OWNER_SAVED" -> "Propriétaire enregistré";
            case "CONTRACT_DETAILS_SAVED" -> "Informations du contrat enregistrées";
            case "CONTRACT_TARIFF_GRID_SELECTED" -> "Grille tarifaire sélectionnée";
            case "CONTRACT_GUARANTEES_SAVED" -> "Garanties enregistrées";
            case "CONTRACT_VEHICLE_SAVED" -> "Informations véhicule enregistrées";
            default -> "Dossier enregistré";
        };
        return businessActivityRecorder.perform(() -> updateDraftRecord(agenceId, contrat, request), result ->
                ContractActivity.draftSaveCommand(before, result, title, operation));
    }

    private ContratResponse updateDraftRecord(Long agenceId, Contrat contrat, CreateContratRequest request) {
        bindAgence(request, agenceId);
        enforceRenewalPeriod(contrat, request);
        if (contrat.getTypeContrat() == TypeContrat.FLOTTE
                && !Objects.equals(contrat.getGrilleTarifaire() == null ? null : contrat.getGrilleTarifaire().getId(), request.getGrilleTarifaireId())
                && requiresDraftTariffGridPreview(contrat)) {
            throw new BadRequestException("Previsualisez et confirmez le changement de grille dans la section Grille tarifaire.");
        }
        if (isCorrectionAffaireNouvelle(contrat)) {
            return appliquerCorrectionAffaireNouvelle(contrat, request);
        }
        if (contrat.getGaranties().stream().anyMatch(guarantee -> !Boolean.FALSE.equals(guarantee.getActif()))
                && hasUnconfirmedDraftPricingChanges(contrat, request)) {
            throw new BadRequestException("Enregistrez et confirmez les modifications tarifaires dans la section Contrat.");
        }
        applyDraftRequest(contrat, request);
        return toResponse(contrat);
    }

    private boolean hasUnconfirmedDraftPricingChanges(Contrat contrat, CreateContratRequest request) {
        return contrat.getTypeContrat() != request.getTypeContrat()
                || !Objects.equals(contrat.getDateEffet(), request.getDateEffet())
                || !Objects.equals(contrat.getDateEcheance(), request.getDateEcheance())
                || !Objects.equals(contrat.getCompagnieAssurance() == null ? null : contrat.getCompagnieAssurance().getId(),
                        request.getCompagnieAssuranceId())
                || !Objects.equals(contrat.getConvention() == null ? null : contrat.getConvention().getId(), request.getConventionId())
                || Boolean.TRUE.equals(contrat.getCrmPartage()) != Boolean.TRUE.equals(request.getCrmPartage())
                || !Objects.equals(blankToNull(contrat.getCrmPartageValeur()), blankToNull(request.getCrmPartageValeur()))
                || Boolean.TRUE.equals(contrat.getReductionSaharienne()) != Boolean.TRUE.equals(request.getReductionSaharienne())
                || !sameAmount(contrat.getTauxRc(), request.getTauxRc());
    }

    @Transactional(readOnly = true)
    public DraftContractSettingsPreview previewDraftSettings(
            Long agenceId, Long contratId, CreateContratRequest request
    ) {
        return draftSettingsPlan(agenceId, contratId, request, false).preview();
    }

    @Transactional
    public ContratResponse applyDraftSettings(Long agenceId, Long contratId, CreateContratRequest request, String fingerprint) {
        DraftSettingsPlan plan = draftSettingsPlan(agenceId, contratId, request, true);
        if (!Objects.equals(fingerprint, plan.preview().empreinte())) {
            throw new BadRequestException("Le dossier ou les tarifs ont changé. Relancez la prévisualisation.");
        }
        Contrat contrat = plan.contrat();
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> {
            copyDraftSettings(plan.pricing(), contrat);
            plan.vehicules().forEach((current, next) -> {
                current.setDateEffet(next.getDateEffet());
                current.setDateEcheance(next.getDateEcheance());
                current.setCoefficientProrata(next.getCoefficientProrata());
                current.setCrm(next.getCrm());
            });
            plan.remorques().forEach((current, next) -> {
                current.setDateEffet(next.getDateEffet());
                current.setDateEcheance(next.getDateEcheance());
                current.setCoefficientProrata(next.getCoefficientProrata());
            });
            plan.garanties().forEach(this::applyTariffSnapshot);
            contratRepository.flush();
            return toResponse(contrat);
        }, result -> ContractActivity.draftSaveCommand(before, result,
                "Informations du contrat enregistrées", "CONTRACT_DETAILS_SAVED"));
    }

    private DraftSettingsPlan draftSettingsPlan(Long agenceId, Long contratId, CreateContratRequest request, boolean lock) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId, lock);
        requireContractEditingPermission(contrat);
        if (contrat.getStatut() != StatutContrat.DRAFT || request.getTypeContrat() != contrat.getTypeContrat()) {
            throw new BadRequestException("Cette opération est réservée aux brouillons du même type.");
        }
        bindAgence(request, agenceId);
        enforceRenewalPeriod(contrat, request);
        validateConventionReglement(request);
        ContractDates dates = resolveContractDates(request);
        if (dates.dateEffet() == null || dates.dateEcheance() == null || dates.dateEcheance().isBefore(dates.dateEffet())) {
            throw new BadRequestException("La période de couverture est invalide.");
        }
        Contrat pricing = new Contrat();
        org.springframework.beans.BeanUtils.copyProperties(contrat, pricing, "vehicules", "remorques", "garanties");
        applyDraftScalars(pricing, request);
        pricing.setDateEffet(dates.dateEffet());
        pricing.setDateEcheance(dates.dateEcheance());
        pricing.setEcheance(dates.echeance());
        validateModeSaisiePourTypeContrat(request, pricing.getModeSaisieGaranties(), pricing.getConvention());
        boolean companyChanged = !sameEntity(contrat.getCompagnieAssurance(), pricing.getCompagnieAssurance());
        boolean conventionChanged = !sameEntity(contrat.getConvention(), pricing.getConvention());
        boolean gridChanged = !sameEntity(contrat.getGrilleTarifaire(), pricing.getGrilleTarifaire());
        if (gridChanged && !companyChanged && !conventionChanged) {
            throw new BadRequestException("Enregistrez le changement de grille séparément dans la section Grille tarifaire.");
        }
        if (pricing.getModeSaisieGaranties() == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE
                && (pricing.getGrilleTarifaire() == null || !Boolean.TRUE.equals(pricing.getGrilleTarifaire().getActif()))) {
            throw new BadRequestException("Sélectionnez une grille tarifaire active.");
        }
        if (pricing.getCompagnieAssurance() == null
                || (pricing.getGrilleTarifaire() != null
                    && !sameEntity(pricing.getGrilleTarifaire().getCompagnieAssurance(), pricing.getCompagnieAssurance()))
                || (pricing.getConvention() != null
                    && !sameEntity(pricing.getConvention().getCompagnieAssurance(), pricing.getCompagnieAssurance()))) {
            throw new BadRequestException("La compagnie, la convention et la grille tarifaire doivent être compatibles.");
        }
        List<AssistanceContrat> assistances = assistanceContratRepository.findByContratIdAndActifTrueOrderByCreatedAtDesc(contratId);
        if (companyChanged && !assistances.isEmpty()) {
            throw new BadRequestException("Le changement de compagnie nécessite de retirer les assistances liées au préalable.");
        }
        validateReductionSaharienne(pricing, true);
        resolveContractBilling(pricing, request, false);

        BigDecimal sharedCrm = null;
        BigDecimal previousSharedCrm = parseDecimal(contrat.getCrmPartageValeur());
        if (pricing.getTypeContrat() == TypeContrat.FLOTTE && Boolean.TRUE.equals(pricing.getCrmPartage())) {
            sharedCrm = parseDecimal(pricing.getCrmPartageValeur());
            if (sharedCrm == null || sharedCrm.signum() <= 0) {
                throw new BadRequestException("Saisissez un CRM flotte supérieur à zéro.");
            }
            pricing.setCrmPartageValeur(sharedCrm.stripTrailingZeros().toPlainString());
        }
        List<Vehicule> vehicles = activeVehiculesForView(contrat);
        List<Remorque> trailers = activeRemorquesForView(contrat);
        List<ContratGarantie> current = activeGarantiesForView(contrat).stream()
                .sorted(Comparator.comparing(ContratGarantie::getId)).toList();
        boolean periodChanged = !Objects.equals(contrat.getDateEffet(), pricing.getDateEffet())
                || !Objects.equals(contrat.getDateEcheance(), pricing.getDateEcheance());
        boolean usageChanged = !sameEntity(contrat.getUsage(), pricing.getUsage());
        boolean recalculate = periodChanged || companyChanged || usageChanged || conventionChanged || gridChanged
                || !sameAmount(contrat.getCoefficientSahara(), pricing.getCoefficientSahara())
                || !sameAmount(contrat.getTauxRc(), pricing.getTauxRc())
                || !Objects.equals(contrat.getReductionSaharienne(), pricing.getReductionSaharienne())
                || !Objects.equals(contrat.getCrmPartage(), pricing.getCrmPartage())
                || !sameAmount(previousSharedCrm, sharedCrm)
                || contrat.getModeSaisieGaranties() != pricing.getModeSaisieGaranties();
        if (usageChanged && !vehicles.isEmpty()) {
            throw new BadRequestException("Le changement d’usage d’un véhicule enregistré doit être traité avec ses garanties.");
        }

        Map<Vehicule, Vehicule> nextVehicles = new LinkedHashMap<>();
        for (Vehicule vehicle : vehicles) {
            Vehicule next = new Vehicule();
            org.springframework.beans.BeanUtils.copyProperties(vehicle, next);
            next.setContrat(pricing);
            if (periodChanged) {
                next.setDateEffet(pricing.getDateEffet());
                next.setDateEcheance(pricing.getDateEcheance());
                next.setCoefficientProrata(null);
            }
            if (sharedCrm != null) {
                next.setCrm(pricing.getCrmPartageValeur());
                recalculate |= !sameAmount(parseDecimal(vehicle.getCrm()), sharedCrm);
            }
            nextVehicles.put(vehicle, next);
        }
        Map<Remorque, Remorque> nextTrailers = new LinkedHashMap<>();
        for (Remorque trailer : trailers) {
            Remorque next = new Remorque();
            org.springframework.beans.BeanUtils.copyProperties(trailer, next);
            next.setContrat(pricing);
            if (periodChanged) {
                next.setDateEffet(pricing.getDateEffet());
                next.setDateEcheance(pricing.getDateEcheance());
                next.setCoefficientProrata(null);
            }
            nextTrailers.put(trailer, next);
        }
        pricing.getVehicules().addAll(nextVehicles.values());
        pricing.getRemorques().addAll(nextTrailers.values());
        Map<Long, Vehicule> nextVehiclesById = new HashMap<>();
        nextVehicles.values().forEach(vehicle -> nextVehiclesById.put(vehicle.getId(), vehicle));
        Map<Long, Remorque> nextTrailersById = new HashMap<>();
        nextTrailers.values().forEach(trailer -> nextTrailersById.put(trailer.getId(), trailer));
        if (gridChanged && pricing.getGrilleTarifaire() != null) {
            Set<Long> checkedUsages = new HashSet<>();
            for (Vehicule vehicle : vehicles) {
                validateDraftSettingsGridUsage(pricing, vehicle.getUsage(), vehicle.getImmatriculation(), checkedUsages);
            }
            for (Remorque trailer : trailers) {
                validateDraftSettingsGridUsage(pricing, trailer.getUsage(), trailer.getImmatriculation(), checkedUsages);
            }
        }
        Map<ContratGarantie, ContratGarantie> calculated = new LinkedHashMap<>();
        Set<String> keys = new HashSet<>();
        for (ContratGarantie existing : orderContratGarantiesByPrimeDependency(current)) {
            String key = existing.getGarantie().getId() + ":" + garantieTargetKey(existing.getVehicule(), existing.getRemorque(), existing.getClient());
            if (!keys.add(key)) {
                throw new BadRequestException("Le dossier contient des garanties en double. Corrigez-les avant de modifier le contrat.");
            }
            Vehicule vehicle = existing.getVehicule() == null ? null : nextVehiclesById.get(existing.getVehicule().getId());
            Remorque trailer = existing.getRemorque() == null ? null : nextTrailersById.get(existing.getRemorque().getId());
            if ((existing.getVehicule() != null && vehicle == null) || (existing.getRemorque() != null && trailer == null)) {
                throw new BadRequestException("Une garantie est liée à une cible inactive. Corrigez la garantie avant de modifier le contrat.");
            }
            ContratGarantie next = new ContratGarantie();
            org.springframework.beans.BeanUtils.copyProperties(existing, next);
            next.setContrat(pricing);
            next.setVehicule(vehicle);
            next.setRemorque(trailer);
            if (recalculate && !Boolean.TRUE.equals(pricing.getSaisiePrimeNette())) {
                try {
                    var input = gridChanged ? tariffRecalculationInput(pricing, next)
                            : toRenewalGarantieInput(existing, Map.of(), Map.of());
                    if (Boolean.TRUE.equals(existing.getGarantie().getResponsabiliteCivile())) {
                        input.setTaux(null);
                    }
                    next = buildCalculatedDraftGarantieForTarget(pricing, input, vehicle, trailer, new ArrayList<>(calculated.values()));
                } catch (BadRequestException error) {
                    throw new BadRequestException(tariffRecalculationTargetLabel(existing) + " : " + error.getMessage());
                }
            } else if (companyChanged) {
                requireGuaranteeForContract(pricing, existing.getGarantie().getId());
            }
            calculated.put(existing, next);
        }
        var changes = draftSettingsChanges(contrat, pricing);
        var before = calculateDraftQuittance(contrat, current, vehicles, trailers);
        var after = calculateDraftQuittance(pricing, current.stream().map(calculated::get).toList(),
                new ArrayList<>(nextVehicles.values()), new ArrayList<>(nextTrailers.values()));
        boolean confirmation = (!vehicles.isEmpty() || !trailers.isEmpty() || !current.isEmpty())
                && (recalculate || changes.stream().anyMatch(change -> !"Libellé du relevé".equals(change.champ())));
        List<DraftContractSettingsPreview.Cible> targets = new ArrayList<>();
        for (int index = 0; index < vehicles.size(); index++) {
            Vehicule vehicle = vehicles.get(index);
            targets.add(draftSettingsTarget(index, false, vehicle.getImmatriculation(), vehicle.getUsage()));
        }
        for (int index = 0; index < trailers.size(); index++) {
            Remorque trailer = trailers.get(index);
            targets.add(draftSettingsTarget(index, true, trailer.getImmatriculation(), trailer.getUsage()));
        }
        var displayed = new DraftContractSettingsPreview(null, confirmation, changes, before, after,
                targets.stream().filter(target -> !target.remorque()).map(DraftContractSettingsPreview.Cible::immatriculation).toList(),
                targets.stream().filter(DraftContractSettingsPreview.Cible::remorque).map(DraftContractSettingsPreview.Cible::immatriculation).toList(),
                targets,
                Boolean.TRUE.equals(pricing.getSaisiePrimeNette()), !assistances.isEmpty());
        var revisions = java.util.stream.Stream.of(List.of(contrat), vehicles, trailers, current, assistances)
                .flatMap(Collection::stream).map(entity -> entity.getId() + ":" + entity.getUpdatedAt()).toList();
        var preview = new DraftContractSettingsPreview(
                previewFingerprint(List.of(displayed, revisions, request)), confirmation, changes, before, after,
                displayed.vehicules(), displayed.remorques(), displayed.cibles(), displayed.primesManuelles(), displayed.assistanceInchangee());
        return new DraftSettingsPlan(contrat, pricing, nextVehicles, nextTrailers, calculated, preview);
    }

    private DraftContractSettingsPreview.Cible draftSettingsTarget(int index, boolean trailer, String plate, Usage usage) {
        return new DraftContractSettingsPreview.Cible(index, trailer, firstNonNull(blankToNull(plate), "Sans immatriculation"),
                usage == null ? null : blankToNull(usage.getCode()));
    }

    private record DraftSettingsPlan(Contrat contrat, Contrat pricing, Map<Vehicule, Vehicule> vehicules,
            Map<Remorque, Remorque> remorques, Map<ContratGarantie, ContratGarantie> garanties,
            DraftContractSettingsPreview preview) {}

    private void validateDraftSettingsGridUsage(Contrat pricing, Usage usage, String plate, Set<Long> checkedUsages) {
        Long usageId = usage == null ? null : usage.getId();
        if (usageId == null || (checkedUsages.add(usageId)
                && ligneGrilleTarifaireRepository.findAccessibleOptions(pricing.getAgence().getId(), pricing.getGrilleTarifaire().getId(), usageId, null).isEmpty()
                && formuleGarantiePersonneRepository.findAccessibleOptions(pricing.getAgence().getId(), pricing.getGrilleTarifaire().getId(), usageId, null).isEmpty())) {
            throw new BadRequestException("Usage incompatible avec la grille cible : " + firstNonNull(plate, "sans immatriculation"));
        }
    }

    private void copyDraftSettings(Contrat source, Contrat target) {
        target.setCompagnieAssurance(source.getCompagnieAssurance());
        target.setConvention(source.getConvention());
        target.setGrilleTarifaire(source.getGrilleTarifaire());
        target.setUsage(source.getUsage());
        target.setNumeroPolice(source.getNumeroPolice());
        target.setNumeroAttestation(source.getNumeroAttestation());
        target.setDateEffet(source.getDateEffet());
        target.setDateEcheance(source.getDateEcheance());
        target.setEcheance(source.getEcheance());
        target.setTypeRenouvellement(source.getTypeRenouvellement());
        target.setModeTermeRenouvellement(source.getModeTermeRenouvellement());
        target.setModeReglement(source.getModeReglement());
        target.setNumeroBonCommande(source.getNumeroBonCommande());
        target.setMontantBulletin(source.getMontantBulletin());
        target.setPeriodicite(source.getPeriodicite());
        target.setFractionnement(source.getFractionnement());
        target.setTauxRc(source.getTauxRc());
        target.setReductionSaharienne(source.getReductionSaharienne());
        target.setCoefficientSahara(source.getCoefficientSahara());
        target.setJustificatifSahara(source.getJustificatifSahara());
        target.setCrmPartage(source.getCrmPartage());
        target.setCrmPartageValeur(source.getCrmPartageValeur());
        target.setModeSaisieGaranties(source.getModeSaisieGaranties());
        target.setSaisiePrimeNette(source.getSaisiePrimeNette());
        target.setTypePayeurPrime(source.getTypePayeurPrime());
        target.setPayeurPrime(source.getPayeurPrime());
        target.setGroupeFacturation(source.getGroupeFacturation());
        target.setModeFacturation(source.getModeFacturation());
        target.setLibelleReleve(source.getLibelleReleve());
    }

    private List<DraftContractSettingsPreview.Modification> draftSettingsChanges(Contrat before, Contrat after) {
        var changes = new ArrayList<DraftContractSettingsPreview.Modification>();
        addSettingsChange(changes, "Compagnie", before.getCompagnieAssurance() == null ? null : before.getCompagnieAssurance().getNom(),
                after.getCompagnieAssurance() == null ? null : after.getCompagnieAssurance().getNom());
        addSettingsChange(changes, "Convention", before.getConvention() == null ? null : before.getConvention().getIntitule(),
                after.getConvention() == null ? null : after.getConvention().getIntitule());
        addSettingsChange(changes, "Grille tarifaire", before.getGrilleTarifaire() == null ? null : before.getGrilleTarifaire().getLibelle(),
                after.getGrilleTarifaire() == null ? null : after.getGrilleTarifaire().getLibelle());
        addSettingsChange(changes, "Usage", before.getUsage() == null ? null : before.getUsage().getCode(),
                after.getUsage() == null ? null : after.getUsage().getCode());
        addSettingsChange(changes, "N° police", before.getNumeroPolice(), after.getNumeroPolice());
        addSettingsChange(changes, "N° attestation", before.getNumeroAttestation(), after.getNumeroAttestation());
        addSettingsChange(changes, "Date d’effet", before.getDateEffet(), after.getDateEffet());
        addSettingsChange(changes, "Date d’échéance", before.getDateEcheance(), after.getDateEcheance());
        addSettingsChange(changes, "Échéance", before.getEcheance(), after.getEcheance());
        addSettingsChange(changes, "Type de contrat", before.getTypeRenouvellement(), after.getTypeRenouvellement());
        addSettingsChange(changes, "Terme de renouvellement", before.getModeTermeRenouvellement(), after.getModeTermeRenouvellement());
        addSettingsChange(changes, "Nombre de périodes", before.getPeriodicite(), after.getPeriodicite());
        addSettingsChange(changes, "Fractionnement", before.getFractionnement(), after.getFractionnement());
        addSettingsChange(changes, "CRM partagé", before.getCrmPartage(), after.getCrmPartage());
        addSettingsChange(changes, "CRM flotte", displayCrm(before.getCrmPartageValeur()), displayCrm(after.getCrmPartageValeur()));
        addSettingsChange(changes, "Taux RC", before.getTauxRc(), after.getTauxRc());
        addSettingsChange(changes, "Réduction saharienne", before.getReductionSaharienne(), after.getReductionSaharienne());
        addSettingsChange(changes, "Coefficient Sahara", before.getCoefficientSahara(), after.getCoefficientSahara());
        addSettingsChange(changes, "Justificatif Sahara", before.getJustificatifSahara(), after.getJustificatifSahara());
        addSettingsChange(changes, "Saisie prime nette", before.getSaisiePrimeNette(), after.getSaisiePrimeNette());
        addSettingsChange(changes, "Type de payeur", before.getTypePayeurPrime(), after.getTypePayeurPrime());
        addSettingsChange(changes, "Payeur", before.getPayeurPrime() == null ? null : before.getPayeurPrime().getNomAffichage(),
                after.getPayeurPrime() == null ? null : after.getPayeurPrime().getNomAffichage());
        addSettingsChange(changes, "Groupe de facturation", before.getGroupeFacturation() == null ? null : before.getGroupeFacturation().getLibelle(),
                after.getGroupeFacturation() == null ? null : after.getGroupeFacturation().getLibelle());
        addSettingsChange(changes, "Mode de facturation", before.getModeFacturation(), after.getModeFacturation());
        addSettingsChange(changes, "Mode de règlement", before.getModeReglement(), after.getModeReglement());
        addSettingsChange(changes, "N° bon de commande", before.getNumeroBonCommande(), after.getNumeroBonCommande());
        addSettingsChange(changes, "Montant du bulletin", before.getMontantBulletin(), after.getMontantBulletin());
        addSettingsChange(changes, "Libellé du relevé", before.getLibelleReleve(), after.getLibelleReleve());
        return changes;
    }

    private void addSettingsChange(List<DraftContractSettingsPreview.Modification> changes,
            String label, Object before, Object after) {
        if (before instanceof BigDecimal oldValue && after instanceof BigDecimal newValue
                ? !sameAmount(oldValue, newValue) : !Objects.equals(before, after)) {
            changes.add(new DraftContractSettingsPreview.Modification(
                    label, settingsDisplayValue(before), settingsDisplayValue(after)));
        }
    }

    private String displayCrm(String value) {
        BigDecimal parsed = parseDecimal(value);
        return parsed == null ? value : parsed.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private String settingsDisplayValue(Object value) {
        if (value instanceof Boolean checked) {
            return checked ? "Oui" : "Non";
        }
        if (value instanceof LocalDate date) {
            return date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        }
        return value == null ? null : value.toString();
    }

    static boolean requiresDraftTariffGridPreview(Contrat contrat) {
        return contrat.getGrilleTarifaire() != null && (
                contrat.getVehicules().stream().anyMatch(vehicle -> !Boolean.FALSE.equals(vehicle.getActif())
                        && (vehicle.getUsage() != null || hasText(vehicle.getImmatriculation())))
                || contrat.getRemorques().stream().anyMatch(trailer -> !Boolean.FALSE.equals(trailer.getActif())
                        && (trailer.getUsage() != null || hasText(trailer.getImmatriculation())))
                || contrat.getGaranties().stream().anyMatch(garantie -> !Boolean.FALSE.equals(garantie.getActif())
                        && (garantie.getLigneGrilleTarifaire() != null || garantie.getFormuleGarantiePersonne() != null)));
    }

    @Transactional
    public ContratResponse selectDraftTariffGrid(Long agenceId, Long contratId, Long grilleId) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId, true);
        requireContractEditingPermission(contrat);
        Contrat pricing = tariffGridContext(contrat, grilleId);
        validateDraftForTariffRecalculation(pricing);
        if (sameEntity(contrat.getGrilleTarifaire(), pricing.getGrilleTarifaire())) {
            return toResponse(contrat);
        }
        if (requiresDraftTariffGridPreview(contrat)) {
            throw new BadRequestException("Previsualisez et confirmez le changement de grille dans la section Grille tarifaire.");
        }
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> {
            contrat.setGrilleTarifaire(pricing.getGrilleTarifaire());
            contratRepository.save(contrat);
            return toResponse(contrat);
        }, result -> ContractActivity.draftSaveCommand(before, result,
                "Grille tarifaire sélectionnée", "CONTRACT_TARIFF_GRID_SELECTED"));
    }

    @Transactional
    public ContratResponse saveDraftVehicule(Long agenceId, Long contratId, int index, CreateContratRequest.VehiculeInput input) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId, true);
        requireContractEditingPermission(contrat);
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> {
            enforceRenewalPeriod(contrat, input);
            saveVehiculeTarget(contrat, index, input);
            rafraichirCorrectionAffaireNouvelleSiNecessaire(contrat, null);
            return toResponse(contrat);
        }, result -> ContractActivity.targetSaveCommand(before, result, index, false));
    }

    private ContratResponse saveVehiculeTarget(Contrat contrat, int index, CreateContratRequest.VehiculeInput input) {
        if (index < 0) {
            throw new BadRequestException("Index vehicule invalide");
        }
        validateDraftVehiculeInput(contrat, input);
        List<Vehicule> existing = vehiculeRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId());
        if (index > existing.size()) {
            throw new BadRequestException("Enregistrez les vehicules dans l'ordre");
        }
        boolean created = index >= existing.size();
        Vehicule vehicule = created ? new Vehicule() : existing.get(index);
        if (input.getVehiculeId() != null && !input.getVehiculeId().equals(vehicule.getId())) {
            throw new BadRequestException("Le vehicule ne correspond pas a la cible enregistree");
        }
        vehicule.setContrat(contrat);
        applyVehiculeInput(contrat, vehicule, input);
        vehicule.setActif(true);
        vehiculeRepository.save(vehicule);
        if (!contrat.getVehicules().contains(vehicule)) {
            contrat.getVehicules().add(vehicule);
        }
        contrat.setNombreVehicules(Math.max(contrat.getNombreVehicules() == null ? 0 : contrat.getNombreVehicules(), index + 1));
        contratRepository.save(contrat);
        recalculateAutomaticTargetGuarantees(contrat, vehicule, null);
        auditEventService.recordContractVehicleSaved(contrat.getAgence().getId(), vehicule, created);
        return toResponse(contrat);
    }

    private void recalculateAutomaticTargetGuarantees(Contrat contrat, Vehicule vehicule, Remorque remorque) {
        if (contrat.getModeSaisieGaranties() != ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE) {
            return;
        }

        List<ContratGarantie> allGuarantees = activeGarantiesForView(contrat);
        List<ContratGarantie> targetGuarantees = allGuarantees.stream()
                .filter(item -> !Boolean.FALSE.equals(item.getActif()))
                .filter(item -> vehicule != null ? sameEntity(vehicule, item.getVehicule())
                        : sameEntity(remorque, item.getRemorque()))
                .toList();
        if (targetGuarantees.isEmpty()) {
            return;
        }

        List<ContratGarantie> calculationContext = new ArrayList<>(allGuarantees.stream()
                .filter(item -> !targetGuarantees.contains(item))
                .toList());
        for (ContratGarantie existing : orderContratGarantiesByPrimeDependency(targetGuarantees)) {
            CreateContratRequest.GarantieInput input = tariffRecalculationInput(contrat, existing);
            ContratGarantie recalculated = buildCalculatedDraftGarantieForTarget(
                    contrat,
                    input,
                    vehicule,
                    remorque,
                    calculationContext
            );
            applyTariffSnapshot(existing, recalculated);
            contratGarantieRepository.save(existing);
            calculationContext.add(existing);
        }
    }

    @Transactional
    public ContratResponse saveDraftVehiculeGaranties(Long agenceId, Long contratId, int index, List<CreateContratRequest.GarantieInput> inputs) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId, true);
        requireContractEditingPermission(contrat);
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> {
            MouvementContrat mouvementInitial = preparerCorrectionAffaireNouvelleSiNecessaire(contrat);
            saveVehiculeGarantiesTarget(contrat, index, inputs);
            rafraichirCorrectionAffaireNouvelleSiNecessaire(contrat, mouvementInitial);
            return toResponse(contrat);
        }, result -> ContractActivity.command(before, result, ActivityAction.SAVED,
                "Garanties du véhicule enregistrées", "CONTRACT_VEHICLE_GUARANTEES_SAVE"));
    }

    private ContratResponse saveVehiculeGarantiesTarget(Contrat contrat, int index, List<CreateContratRequest.GarantieInput> inputs) {
        List<Vehicule> existing = vehiculeRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId());
        Vehicule vehicule = resolveVehicule(existing, index, "Vehicule");
        contrat.getGaranties().removeIf(garantie -> garantie.getVehicule() != null && vehicule.getId().equals(garantie.getVehicule().getId()));
        contratGarantieRepository.flush();
        Map<String, Garantie> exclusions = new LinkedHashMap<>();
        for (CreateContratRequest.GarantieInput input : orderGarantieInputsByPrimeDependency(contrat,
                GarantieInputs.uniqueForTarget(inputs, index, null, objectMapper))) {
            if (input.getGarantieId() == null) {
                continue;
            }
            Garantie garantie = requireGuaranteeForContract(contrat, input.getGarantieId());
            registerGarantieExclusion(exclusions, garantie, vehicule, null, null);
            ContratGarantie contratGarantie = saveCalculatedDraftGarantieForTarget(contrat, input, vehicule, null);
            contrat.getGaranties().add(contratGarantie);
        }
        return toResponse(contrat);
    }

    @Transactional
    public ContratResponse saveDraftRemorque(Long agenceId, Long contratId, int index, CreateContratRequest.RemorqueInput input) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId, true);
        requireContractEditingPermission(contrat);
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> {
            enforceRenewalPeriod(contrat, input);
            saveRemorqueTarget(contrat, index, input);
            rafraichirCorrectionAffaireNouvelleSiNecessaire(contrat, null);
            return toResponse(contrat);
        }, result -> ContractActivity.targetSaveCommand(before, result, index, true));
    }

    private ContratResponse saveRemorqueTarget(Contrat contrat, int index, CreateContratRequest.RemorqueInput input) {
        if (index < 0) {
            throw new BadRequestException("Index remorque invalide");
        }
        validateDraftRemorqueInput(input);
        List<Remorque> existing = remorqueRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId());
        if (index > existing.size()) {
            throw new BadRequestException("Enregistrez les remorques dans l'ordre");
        }
        boolean created = index >= existing.size();
        Remorque remorque = created ? new Remorque() : existing.get(index);
        if (input.getRemorqueId() != null && !input.getRemorqueId().equals(remorque.getId())) {
            throw new BadRequestException("La remorque ne correspond pas a la cible enregistree");
        }
        remorque.setContrat(contrat);
        applyRemorqueInput(contrat, remorque, input);
        remorque.setActif(true);
        remorqueRepository.save(remorque);
        if (!contrat.getRemorques().contains(remorque)) {
            contrat.getRemorques().add(remorque);
        }
        contrat.setNombreRemorques(Math.max(contrat.getNombreRemorques() == null ? 0 : contrat.getNombreRemorques(), index + 1));
        contratRepository.save(contrat);
        recalculateAutomaticTargetGuarantees(contrat, null, remorque);
        auditEventService.recordContractTrailerSaved(contrat.getAgence().getId(), remorque, created);
        return toResponse(contrat);
    }

    @Transactional
    public ContratResponse saveDraftRemorqueGaranties(Long agenceId, Long contratId, int index, List<CreateContratRequest.GarantieInput> inputs) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId, true);
        requireContractEditingPermission(contrat);
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> {
            MouvementContrat mouvementInitial = preparerCorrectionAffaireNouvelleSiNecessaire(contrat);
            saveRemorqueGarantiesTarget(contrat, index, inputs);
            rafraichirCorrectionAffaireNouvelleSiNecessaire(contrat, mouvementInitial);
            return toResponse(contrat);
        }, result -> ContractActivity.command(before, result, ActivityAction.SAVED,
                "Garanties de la remorque enregistrées", "CONTRACT_TRAILER_GUARANTEES_SAVE"));
    }

    @Transactional(readOnly = true)
    public RecalculTarifsBrouillonResponse previewDraftTariffRecalculation(Long agenceId, Long contratId) {
        return previewDraftTariffRecalculation(agenceId, contratId, null);
    }

    @Transactional(readOnly = true)
    public RecalculTarifsBrouillonResponse previewDraftTariffRecalculation(Long agenceId, Long contratId, Long grilleId) {
        Contrat contrat = resolveDraft(agenceId, contratId);
        requireContractEditingPermission(contrat);
        return buildDraftTariffRecalculation(contrat, tariffGridContext(contrat, grilleId)).response();
    }

    @Transactional
    public ContratResponse applyDraftTariffRecalculation(Long agenceId, Long contratId) {
        return applyDraftTariffRecalculation(agenceId, contratId, null);
    }

    @Transactional
    public ContratResponse applyDraftTariffRecalculation(Long agenceId, Long contratId,
            com.assurance.dto.request.RecalculTarifsBrouillonRequest request) {
        Contrat contrat = contratRepository.findByAgenceIdAndIdForUpdate(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        requireContractEditingPermission(contrat);
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> applyDraftTariffRecalculationRecord(contrat, request), result ->
                ContractActivity.command(before, result, ActivityAction.RECALCULATED,
                        Boolean.TRUE.equals(result.getProspection()) ? "Tarifs du devis recalculés"
                                : Boolean.TRUE.equals(result.getBrouillon()) ? "Tarifs du brouillon de contrat recalculés"
                                : "Tarifs du contrat recalculés", "CONTRACT_TARIFF_RECALCULATION"));
    }

    private ContratResponse applyDraftTariffRecalculationRecord(Contrat contrat,
            com.assurance.dto.request.RecalculTarifsBrouillonRequest request) {
        Contrat pricing = tariffGridContext(contrat, request == null ? null : request.getGrilleTarifaireId());
        DraftTariffRecalculation recalculation = buildDraftTariffRecalculation(contrat, pricing);
        if (!recalculation.response().isApplicable()) {
            throw new BadRequestException(String.join(" ", recalculation.response().getBlocages()));
        }
        if ((recalculation.response().isChangementGrille() || (request != null && hasText(request.getEmpreinte())))
                && (request == null || !Objects.equals(request.getEmpreinte(), recalculation.response().getEmpreinte()))) {
            throw new BadRequestException("Le dossier ou les tarifs ont change. Relancez la previsualisation avant de confirmer.");
        }
        if (!recalculation.response().isRecalculNecessaire()) {
            return toResponse(contrat);
        }

        List<ContratGarantie> current = recalculation.garantiesActuelles();
        if (current.size() != recalculation.garanties().size()) {
            throw new BadRequestException("Les garanties du brouillon ont change. Relancez la previsualisation");
        }
        for (int index = 0; index < current.size(); index++) {
            applyTariffSnapshot(current.get(index), recalculation.garanties().get(index));
        }
        contrat.setGrilleTarifaire(pricing.getGrilleTarifaire());
        contratGarantieRepository.saveAll(current);
        contratRepository.save(contrat);
        return toResponse(contrat);
    }

    private Contrat tariffGridContext(Contrat contrat, Long grilleId) {
        GrilleTarifaire grid = grilleId == null ? contrat.getGrilleTarifaire()
                : requireAccessibleGrilleTarifaire(contrat.getAgence().getId(), grilleId);
        if (grid == null || !Boolean.TRUE.equals(grid.getActif())) {
            throw new BadRequestException("Selectionnez une grille tarifaire active.");
        }
        if (!sameEntity(grid.getCompagnieAssurance(), contrat.getCompagnieAssurance())) {
            throw new BadRequestException("La grille tarifaire doit appartenir a la compagnie du contrat.");
        }
        Contrat pricing = new Contrat();
        org.springframework.beans.BeanUtils.copyProperties(contrat, pricing);
        pricing.setGrilleTarifaire(grid);
        return pricing;
    }

    private DraftTariffRecalculation buildDraftTariffRecalculation(Contrat contrat, Contrat pricing) {
        validateDraftForTariffRecalculation(pricing);
        List<Vehicule> vehicules = activeVehiculesForView(contrat);
        List<Remorque> remorques = activeRemorquesForView(contrat);
        List<ContratGarantie> current = activeGarantiesForView(contrat).stream()
                .sorted(Comparator.comparing(ContratGarantie::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Set<String> guaranteeKeys = new HashSet<>();
        for (ContratGarantie guarantee : current) {
            String key = guarantee.getGarantie().getId() + ":"
                    + garantieTargetKey(guarantee.getVehicule(), guarantee.getRemorque(), guarantee.getClient());
            if (!guaranteeKeys.add(key)) {
                throw new BadRequestException("Le brouillon contient des garanties en double. Corrigez les garanties avant le recalcul.");
            }
        }
        List<ContratGarantie> recalculatedByDependency = new ArrayList<>();
        Map<Long, ContratGarantie> recalculatedById = new HashMap<>();
        List<String> blockers = new ArrayList<>();
        Map<String, RecalculTarifsBrouillonResponse.BlocageTarif> groupedBlockers = new LinkedHashMap<>();
        int changed = 0;
        boolean switching = !sameEntity(contrat.getGrilleTarifaire(), pricing.getGrilleTarifaire());

        if (switching) {
            Map<Long, List<String>> targetsByUsage = new LinkedHashMap<>();
            for (Vehicule vehicle : vehicules) {
                targetsByUsage.computeIfAbsent(vehicle.getUsage() == null ? null : vehicle.getUsage().getId(), ignored -> new ArrayList<>())
                        .add("Vehicule " + vehicle.getImmatriculation());
            }
            for (Remorque trailer : remorques) {
                targetsByUsage.computeIfAbsent(trailer.getUsage() == null ? null : trailer.getUsage().getId(), ignored -> new ArrayList<>())
                        .add("Remorque " + trailer.getImmatriculation());
            }
            for (var entry : targetsByUsage.entrySet()) {
                if (entry.getKey() == null
                        || (ligneGrilleTarifaireRepository.findAccessibleOptions(contrat.getAgence().getId(), pricing.getGrilleTarifaire().getId(), entry.getKey(), null).isEmpty()
                        && formuleGarantiePersonneRepository.findAccessibleOptions(contrat.getAgence().getId(), pricing.getGrilleTarifaire().getId(), entry.getKey(), null).isEmpty())) {
                    String message = "Usage absent de la grille cible. Choisissez une grille compatible ou configurez cet usage; aucune modification automatique d'usage n'est effectuee.";
                    blockers.addAll(entry.getValue().stream().map(target -> target + " : " + message).toList());
                    Usage usage = vehicules.stream().map(Vehicule::getUsage).filter(Objects::nonNull)
                            .filter(item -> Objects.equals(item.getId(), entry.getKey())).findFirst()
                            .orElseGet(() -> remorques.stream().map(Remorque::getUsage).filter(Objects::nonNull)
                                    .filter(item -> Objects.equals(item.getId(), entry.getKey())).findFirst().orElse(null));
                    groupedBlockers.put("usage:" + entry.getKey(), new RecalculTarifsBrouillonResponse.BlocageTarif(null,
                            "Usage incompatible", entry.getKey(), usage == null ? null : usage.getCode(), message, entry.getValue()));
                }
            }
        }

        for (ContratGarantie existing : orderContratGarantiesByPrimeDependency(current)) {
            try {
                CreateContratRequest.GarantieInput input = tariffRecalculationInput(pricing, existing);
                ContratGarantie next = buildCalculatedDraftGarantieForTarget(
                        pricing,
                        input,
                        existing.getVehicule(),
                        existing.getRemorque(),
                        recalculatedByDependency
                );
                recalculatedByDependency.add(next);
                recalculatedById.put(existing.getId(), next);
                if (!sameTariffSnapshot(existing, next)) {
                    changed++;
                }
            } catch (BadRequestException exception) {
                blockers.add(tariffRecalculationTargetLabel(existing) + " : " + exception.getMessage());
                Usage usage = resolveUsageCible(contrat, existing.getVehicule(), existing.getRemorque());
                Long usageId = usage == null ? null : usage.getId();
                String key = existing.getGarantie().getId() + ":" + usageId + ":" + exception.getMessage();
                var blocker = groupedBlockers.computeIfAbsent(key, ignored ->
                        new RecalculTarifsBrouillonResponse.BlocageTarif(existing.getGarantie().getId(),
                                garantieLabel(existing.getGarantie()), usageId,
                                usage == null ? null : firstNonNull(usage.getCode(), usage.getLibelle()),
                                exception.getMessage(), new ArrayList<>()));
                blocker.cibles().add(tariffRecalculationTargetLabel(existing));
            }
        }

        List<ContratGarantie> recalculated = current.stream()
                .map(garantie -> recalculatedById.get(garantie.getId()))
                .filter(Objects::nonNull)
                .toList();

        QuittanceResponse before = calculateDraftQuittance(contrat, current, vehicules, remorques);
        QuittanceResponse after = blockers.isEmpty()
                ? calculateDraftQuittance(pricing, recalculated, vehicules, remorques)
                : null;
        RecalculTarifsBrouillonResponse response = RecalculTarifsBrouillonResponse.builder()
                .contratId(contrat.getId())
                .grilleActuelleId(contrat.getGrilleTarifaire() == null ? null : contrat.getGrilleTarifaire().getId())
                .grilleActuelle(contrat.getGrilleTarifaire() == null ? null : contrat.getGrilleTarifaire().getLibelle())
                .grilleCibleId(pricing.getGrilleTarifaire().getId())
                .grilleCible(pricing.getGrilleTarifaire().getLibelle())
                .changementGrille(switching)
                .applicable(blockers.isEmpty())
                .recalculNecessaire(blockers.isEmpty() && (changed > 0 || switching))
                .nombreGarantiesModifiees(changed)
                .blocages(blockers)
                .blocagesGroupes(new ArrayList<>(groupedBlockers.values()))
                .avant(before)
                .apres(after)
                .build();
        response = response.toBuilder().empreinte(tariffRecalculationFingerprint(response, contrat, current, vehicules, remorques)).build();
        return new DraftTariffRecalculation(response, current, recalculated);
    }

    private String tariffRecalculationFingerprint(RecalculTarifsBrouillonResponse response, Contrat contrat,
            List<ContratGarantie> garanties, List<Vehicule> vehicules, List<Remorque> remorques) {
        List<String> revisions = new ArrayList<>();
        for (BaseEntity entity : java.util.stream.Stream.of(List.of(contrat), garanties, vehicules, remorques)
                .flatMap(Collection::stream).toList()) {
            revisions.add(org.hibernate.Hibernate.getClass(entity).getName() + ":" + entity.getId() + ":" + entity.getUpdatedAt());
        }
        return previewFingerprint(List.of(response, revisions));
    }

    private String previewFingerprint(Object value) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(objectMapper.writeValueAsBytes(value)));
        } catch (java.io.IOException | java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException("Empreinte de previsualisation indisponible", error);
        }
    }

    private void validateDraftForTariffRecalculation(Contrat contrat) {
        boolean editableProspection = Boolean.TRUE.equals(contrat.getProspection())
                && contrat.getTypeContrat() == TypeContrat.FLOTTE
                && contrat.getStatut() == StatutContrat.DRAFT;
        if (contrat.getStatut() != StatutContrat.DRAFT
                || (!Boolean.TRUE.equals(contrat.getBrouillon()) && !editableProspection)) {
            throw new BadRequestException("Le recalcul tarifaire est reserve aux brouillons modifiables");
        }
        if (contrat.getTypeContrat() != TypeContrat.FLOTTE) {
            throw new BadRequestException("Le recalcul global est disponible uniquement pour les contrats flotte");
        }
        if (contrat.getModeSaisieGaranties() != ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE) {
            throw new BadRequestException("Le recalcul est indisponible pour une saisie manuelle");
        }
        if (contrat.getGrilleTarifaire() == null) {
            throw new BadRequestException("Aucune grille tarifaire n'est selectionnee");
        }
    }

    private CreateContratRequest.GarantieInput tariffRecalculationInput(
            Contrat contrat,
            ContratGarantie existing
    ) {
        CreateContratRequest.GarantieInput input = new CreateContratRequest.GarantieInput();
        input.setGarantieId(existing.getGarantie().getId());
        input.setClientId(existing.getClient() == null ? null : existing.getClient().getId());
        input.setModeSelectionne(existing.getModeSelectionne() == null ? null : existing.getModeSelectionne().name());
        input.setSourceValeurSelectionnee(existing.getSourceValeurSelectionnee() == null
                ? null
                : existing.getSourceValeurSelectionnee().name());

        LigneGrilleTarifaire line = existing.getLigneGrilleTarifaire();
        Garantie garantie = existing.getGarantie();
        Usage usage = resolveUsageCible(contrat, existing.getVehicule(), existing.getRemorque());
        Long agenceId = contrat.getAgence().getId();
        if (garantie.getTypeGarantie() != TypeGarantie.PERSONNE
                && !Boolean.TRUE.equals(garantie.getResponsabiliteCivile())) {
            ModeTarificationGarantie mode = existing.getModeSelectionne() != null ? existing.getModeSelectionne()
                    : line == null ? null : line.getModeTarification();
            List<LigneGrilleTarifaire> candidates = matchingTariffLines(contrat, garantie, usage,
                    existing.getVehicule(), existing.getRemorque(), mode);
            LigneGrilleTarifaire selected = candidates.stream()
                    .filter(candidate -> line != null && Objects.equals(candidate.getId(), line.getId()))
                    .findFirst().orElse(null);
            if (selected == null) {
                if (mode == ModeTarificationGarantie.CAPITAL && line != null && line.getCapital() != null) {
                    candidates = candidates.stream().filter(candidate -> sameAmount(candidate.getCapital(), line.getCapital())).toList();
                }
                if (!candidates.isEmpty()) {
                    int specificity = candidates.stream().mapToInt(candidate -> ligneSpecificity(candidate, usage,
                            existing.getVehicule(), existing.getRemorque())).max().orElse(0);
                    candidates = candidates.stream().filter(candidate -> ligneSpecificity(candidate, usage,
                            existing.getVehicule(), existing.getRemorque()) == specificity).toList();
                }
                if (candidates.isEmpty()) {
                    throw new BadRequestException("Aucune ligne active compatible dans la grille actuelle. Configurez le tarif de cet usage.");
                }
                if (candidates.size() > 1) {
                    throw new BadRequestException("Plusieurs lignes actives compatibles. Selectionnez la ligne dans les garanties de la cible.");
                }
                selected = candidates.get(0);
            }
            input.setLigneGrilleTarifaireId(selected.getId());
            if (mode != null) {
                input.setModeSelectionne(mode.name());
            }
        }

        FormuleGarantiePersonne formula = existing.getFormuleGarantiePersonne();
        if (garantie.getTypeGarantie() == TypeGarantie.PERSONNE) {
            List<FormuleGarantiePersonne> candidates = formuleGarantiePersonneRepository.findAccessibleOptions(
                    agenceId, contrat.getGrilleTarifaire().getId(), usage == null ? null : usage.getId(), garantie.getId());
            FormuleGarantiePersonne selected = candidates.stream()
                    .filter(candidate -> formula != null && Objects.equals(candidate.getId(), formula.getId()))
                    .findFirst().orElse(null);
            if (selected == null) {
                String label = formula == null ? existing.getFormule() : formula.getFormule();
                candidates = candidates.stream().filter(candidate -> hasText(label)
                        && label.trim().equalsIgnoreCase(candidate.getFormule())).toList();
                if (candidates.stream().anyMatch(candidate -> candidate.getUsage() != null)) {
                    candidates = candidates.stream().filter(candidate -> candidate.getUsage() != null).toList();
                }
                if (candidates.size() != 1) {
                    throw new BadRequestException(candidates.isEmpty()
                            ? "Aucune formule active equivalente dans la grille actuelle. Selectionnez une formule dans les garanties de la cible."
                            : "Plusieurs formules actives equivalentes. Selectionnez une formule dans les garanties de la cible.");
                }
                selected = candidates.get(0);
            }
            input.setFormuleGarantiePersonneId(selected.getId());
        }
        if (existing.getSourceValeurSelectionnee() == SourceValeurGarantie.MANUEL) {
            input.setCapital(existing.getCapital());
        }
        return input;
    }

    private List<LigneGrilleTarifaire> matchingTariffLines(Contrat contrat, Garantie garantie, Usage usage,
            Vehicule vehicule, Remorque remorque, ModeTarificationGarantie mode) {
        return ligneGrilleTarifaireRepository.findAccessibleOptions(contrat.getAgence().getId(),
                        contrat.getGrilleTarifaire().getId(), usage == null ? null : usage.getId(), garantie.getId())
                .stream()
                .filter(candidate -> mode == null || candidate.getModeTarification() == null || candidate.getModeTarification() == mode)
                .filter(candidate -> candidate.getCategorieTransport() == null
                        || (vehicule != null && vehicule.getCategorieTransport() != null
                        && Objects.equals(candidate.getCategorieTransport().getId(), vehicule.getCategorieTransport().getId())))
                .filter(candidate -> matchesLigneConstraints(candidate, vehicule, remorque))
                .toList();
    }

    private String tariffRecalculationTargetLabel(ContratGarantie guarantee) {
        String target = guarantee.getVehicule() != null
                ? guarantee.getVehicule().getImmatriculation()
                : guarantee.getRemorque() != null
                ? guarantee.getRemorque().getImmatriculation()
                : "Contrat";
        return target + " / " + garantieLabel(guarantee.getGarantie());
    }

    private ContratResponse saveRemorqueGarantiesTarget(Contrat contrat, int index, List<CreateContratRequest.GarantieInput> inputs) {
        List<Remorque> existing = remorqueRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId());
        Remorque remorque = resolveRemorque(existing, index, "Remorque");
        contrat.getGaranties().removeIf(garantie -> garantie.getRemorque() != null && remorque.getId().equals(garantie.getRemorque().getId()));
        contratGarantieRepository.flush();
        Map<String, Garantie> exclusions = new LinkedHashMap<>();
        for (CreateContratRequest.GarantieInput input : orderGarantieInputsByPrimeDependency(contrat,
                GarantieInputs.uniqueForTarget(inputs, null, index, objectMapper))) {
            if (input.getGarantieId() == null) {
                continue;
            }
            Garantie garantie = requireGuaranteeForContract(contrat, input.getGarantieId());
            registerGarantieExclusion(exclusions, garantie, null, remorque, null);
            ContratGarantie contratGarantie = saveCalculatedDraftGarantieForTarget(contrat, input, null, remorque);
            contrat.getGaranties().add(contratGarantie);
        }
        return toResponse(contrat);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ContratResponse finalizeDraft(Long agenceId, Long contratId, CreateContratRequest request) {
        // Renewal finalization locks the original contract before the draft.
        contratRepository.findOrigineIdByAgenceIdAndId(agenceId, contratId).ifPresent(sourceId ->
                contratRepository.findByAgenceIdAndIdForUpdate(agenceId, sourceId)
                        .orElseThrow(() -> new ResourceNotFoundException("Contrat", sourceId)));
        Contrat contrat = resolveEditableContrat(agenceId, contratId, true);
        requireContractEditingPermission(contrat);
        ContratResponse before = toResponse(contrat);
        boolean correction = isCorrectionAffaireNouvelle(contrat);
        return businessActivityRecorder.perform(() -> finalizeDraftRecord(agenceId, contrat, request), result ->
                ContractActivity.command(before, result,
                        correction ? ActivityAction.UPDATED : Boolean.TRUE.equals(result.getProspection()) ? ActivityAction.SAVED : ActivityAction.VALIDATED,
                        correction ? "Contrat modifié" : Boolean.TRUE.equals(result.getProspection()) ? "Devis enregistré" : "Contrat validé",
                        correction ? "CONTRACT_CORRECTION" : "CONTRACT_VALIDATION"));
    }

    private ContratResponse finalizeDraftRecord(Long agenceId, Contrat contrat, CreateContratRequest request) {
        bindAgence(request, agenceId);
        validateSubclassDriverRequirements(request);
        Contrat contratOrigine = contrat.getContratOrigine();
        boolean correctionContratActif = isCorrectionAffaireNouvelle(contrat);
        if (contratOrigine != null) {
            request.setModeTermeRenouvellement(contrat.getModeTermeRenouvellement());
            enforceRenewalPeriod(contrat, request);
            if (!correctionContratActif) {
                validateRenewalSource(contratOrigine, contrat.getModeTermeRenouvellement());
            }
        }
        if (hasText(request.getNumeroContrat())
                && contratRepository.existsByAgenceIdAndNumeroContratAndIdNot(agenceId, request.getNumeroContrat(), contrat.getId())) {
            throw new BadRequestException("Numero de contrat deja utilise pour cette agence");
        }
        if (correctionContratActif) {
            return appliquerCorrectionAffaireNouvelle(contrat, request);
        }
        PersistedDraftGraph graph = applyFinalRequestToExistingContrat(contrat, request);
        if (!hasText(contrat.getNumeroDossier())) {
            contrat.setNumeroDossier(nextNumeroDossier(contrat.getAgence(), contrat.getCompagnieAssurance(), contrat.getDateEffet()));
        }
        boolean prospection = Boolean.TRUE.equals(request.getProspection());
        if (prospection && !hasText(contrat.getNumeroDevis())) {
            contrat.setNumeroDevis(nextNumeroDevis(contrat.getAgence(), contrat.getCompagnieAssurance()));
        }
        contrat.setProspection(prospection);
        contrat.setStatut(prospection ? StatutContrat.DRAFT : StatutContrat.ACTIVE);
        contrat.setBrouillon(false);
        contratRepository.save(contrat);
        refreshDraftAssistanceReferences(contrat, graph.assistances());
        if (!prospection) {
            MouvementContrat mouvementInitial;
            if (contratOrigine == null) {
                mouvementInitial = mouvementContratService.creerAffaireNouvelle(
                        contrat,
                        graph.vehicules(),
                        graph.remorques(),
                        graph.garanties(),
                        graph.quittanceManuelle()
                );
            } else {
                mouvementInitial = mouvementContratService.creerRenouvellement(
                        contrat,
                        contratOrigine,
                        graph.vehicules(),
                        graph.remorques(),
                        graph.garanties()
                );
                contratOrigine.setRenouvele(true);
                contratOrigine.setStatut(StatutContrat.RENEWED);
                contratRepository.save(contratOrigine);
            }
            bindAssistancesToMovement(graph.assistances(), mouvementInitial);
        }
        return toResponse(contrat);
    }

    private ContratResponse createContrat(CreateContratRequest request) {
        validateContractReference(request);
        validateConventionReglement(request);
        if (hasText(request.getNumeroContrat()) && contratRepository.existsByAgenceIdAndNumeroContrat(request.getAgenceId(), request.getNumeroContrat())) {
            throw new BadRequestException("Numero de contrat deja utilise pour cette agence");
        }

        Agence agence = agenceRepository.findById(request.getAgenceId())
                .orElseThrow(() -> new ResourceNotFoundException("Agence", request.getAgenceId()));
        CompagnieAssurance compagnie = request.getCompagnieAssuranceId() == null ? null :
                compagnieAssuranceRepository.findById(request.getCompagnieAssuranceId())
                        .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", request.getCompagnieAssuranceId()));
        Convention convention = request.getConventionId() == null ? null :
                conventionRepository.findByAgenceIdAndId(request.getAgenceId(), request.getConventionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Convention", request.getConventionId()));
        Usage usageContrat = request.getUsageId() == null ? null :
                usageRepository.findById(request.getUsageId())
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", request.getUsageId()));
        GrilleTarifaire grilleTarifaire = request.getGrilleTarifaireId() == null ? null :
                requireAccessibleGrilleTarifaire(request.getAgenceId(), request.getGrilleTarifaireId());
        ModeSaisieGarantieContrat modeSaisieGaranties = resolveModeSaisieGaranties(request);
        boolean saisiePrimeNette = Boolean.TRUE.equals(request.getSaisiePrimeNette())
                || modeSaisieGaranties == ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE;
        validateModeSaisiePourTypeContrat(request, modeSaisieGaranties, convention);
        if (modeSaisieGaranties == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE && grilleTarifaire == null) {
            throw new BadRequestException("Une grille tarifaire est obligatoire pour un contrat convention ou flotte");
        }
        ContractDates contractDates = resolveContractDates(request);

        Contrat contrat = Contrat.builder()
                .agence(agence)
                .brancheAssurance(automobileBranch())
                .compagnieAssurance(compagnie)
                .convention(convention)
                .usage(usageContrat)
                .grilleTarifaire(grilleTarifaire)
                .modeTermeRenouvellement(request.getModeTermeRenouvellement())
                .typeContrat(request.getTypeContrat())
                .numeroContrat(request.getNumeroContrat())
                .numeroDevis(request.getNumeroDevis())
                .numeroDossier(nextNumeroDossier(agence, compagnie, contractDates.dateEffet()))
                .numeroPolice(request.getNumeroPolice())
                .numeroAttestation(request.getNumeroAttestation())
                .dateEffet(contractDates.dateEffet())
                .dateEcheance(contractDates.dateEcheance())
                .echeance(contractDates.echeance())
                .typeRenouvellement(blankToNull(request.getTypeRenouvellement()))
                .modePaiement(request.getModePaiement())
                .modeReglement(request.getModeReglement())
                .numeroBonCommande(request.getNumeroBonCommande())
                .montantBulletin(request.getMontantBulletin())
                .periodicite(request.getPeriodicite())
                .fractionnement(request.getFractionnement())
                .tauxRc(request.getTauxRc())
                .reductionSaharienne(Boolean.TRUE.equals(request.getReductionSaharienne()))
                .justificatifSahara(Boolean.TRUE.equals(request.getReductionSaharienne())
                        ? blankToNull(request.getJustificatifSahara())
                        : null)
                .coefficientSahara(resolveCoefficientSahara(agence, request.getReductionSaharienne()))
                .modeSaisieGaranties(modeSaisieGaranties)
                .saisiePrimeNette(saisiePrimeNette)
                .nombreVehicules(request.getNombreVehicules())
                .nombreRemorques(request.getNombreRemorques())
                .prospection(request.getProspection() == null ? false : request.getProspection())
                .assistance(request.getAssistance() == null ? false : request.getAssistance())
                .crmPartage(request.getCrmPartage() == null ? false : request.getCrmPartage())
                .crmPartageValeur(request.getCrmPartageValeur())
                .notes(request.getNotes())
                .libelleReleve(blankToNull(request.getLibelleReleve()))
                .build();
        if (Boolean.TRUE.equals(contrat.getProspection()) && !hasText(contrat.getNumeroDevis())) {
            contrat.setNumeroDevis(nextNumeroDevis(agence, compagnie));
        }
        contrat = contratRepository.save(contrat);

        saveClientLinks(contrat, request.getClients(), request.getAgenceId(), Map.of(), true);
        validateReductionSaharienne(contrat, true);
        synchronizeCategorieClient(contrat, true);
        validateUsageForClientCategory(contrat, usageContrat);
        applyContractBilling(contrat, request, true);

        List<Vehicule> vehiculesCrees = new ArrayList<>();
        for (CreateContratRequest.VehiculeInput input : request.getVehicules() == null ? List.<CreateContratRequest.VehiculeInput>of() : request.getVehicules()) {
            validateConditionalVehicleInput(input);
            Usage usage = input.getUsageId() == null ? usageContrat : usageRepository.findById(input.getUsageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Usage", input.getUsageId()));
            validateUsageForClientCategory(contrat, usage);
            Marque marque = resolveMarque(input.getMarqueId(), input.getMarqueLibelle(), true);
            Carrosserie carrosserie = resolveCarrosserie(input.getCarrosserieId(), input.getCarrosserieLibelle(), true);
            CategorieTransport categorieTransport = resolveCategorieTransport(input.getCategorieTransportId());
            validateCategorieTransport(usage, categorieTransport);
            Vehicule vehicule = vehiculeRepository.save(Vehicule.builder()
                    .contrat(contrat)
                    .typeVehicule(input.getTypeVehicule())
                    .usage(usage)
                    .marque(marque)
                    .carrosserie(carrosserie)
                    .categorieTransport(categorieTransport)
                    .immatriculation(input.getImmatriculation())
                    .immatriculationProvisoire(input.getImmatriculationProvisoire())
                    .carburant(input.getCarburant())
                    .puissanceFiscale(input.getPuissanceFiscale())
                    .cylindree(input.getCylindree())
                    .nombrePlaces(input.getNombrePlaces())
                    .sousClasse(input.getSousClasse())
                    .ptc(input.getPtc())
                    .datePremiereCirculation(input.getDatePremiereCirculation())
                    .dateExpirationCarteGrise(input.getDateExpirationCarteGrise())
                    .dateEffet(contractDates.dateEffet())
                    .dateEcheance(contractDates.dateEcheance())
                    .crm(input.getCrm())
                    .numeroAttestation(input.getNumeroAttestation())
                    .remorque(input.getRemorque() == null ? false : input.getRemorque())
                    .numeroRemorque(Boolean.TRUE.equals(input.getRemorque()) ? blankToNull(input.getNumeroRemorque()) : null)
                    .marqueRemorque(Boolean.TRUE.equals(input.getRemorque())
                            ? resolveMarque(input.getMarqueRemorqueId(), input.getMarqueRemorqueLibelle(), true)
                            : null)
                    .coefficientProrata(input.getCoefficientProrata())
                    .valeurVenale(input.getValeurVenale())
                    .valeurNeuf(input.getValeurNeuf())
                    .valeurGlace(input.getValeurGlace())
                    .organismeCredit(Boolean.TRUE.equals(input.getOrganismeCredit()))
                    .nomOrganismeCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? blankToNull(input.getNomOrganismeCredit()) : null)
                    .montantCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? input.getMontantCredit() : null)
                    .dateFinCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? input.getDateFinCredit() : null)
                    .build());
            vehiculesCrees.add(vehicule);
            contrat.getVehicules().add(vehicule);
        }

        List<Remorque> remorquesCreees = new ArrayList<>();
        for (CreateContratRequest.RemorqueInput input : request.getRemorques() == null ? List.<CreateContratRequest.RemorqueInput>of() : request.getRemorques()) {
            Usage usage = input.getUsageId() == null ? usageContrat : usageRepository.findById(input.getUsageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Usage", input.getUsageId()));
            validateUsageForClientCategory(contrat, usage);
            Marque marque = resolveMarque(input.getMarqueId(), input.getMarqueLibelle(), true);
            Remorque remorque = remorqueRepository.save(Remorque.builder()
                    .contrat(contrat)
                    .usage(usage)
                    .marque(marque)
                    .immatriculation(input.getImmatriculation())
                    .ptc(input.getPtc())
                    .dateMiseEnCirculation(input.getDateMiseEnCirculation())
                    .dateEffet(contractDates.dateEffet())
                    .dateEcheance(contractDates.dateEcheance())
                    .crm(input.getCrm())
                    .numeroAttestation(input.getNumeroAttestation())
                    .coefficientProrata(input.getCoefficientProrata())
                    .valeurAssuree(input.getValeurAssuree())
                    .build());
            remorquesCreees.add(remorque);
            contrat.getRemorques().add(remorque);
        }

        List<ContratGarantie> garantiesCreees = new ArrayList<>();
        Map<String, Garantie> exclusions = new LinkedHashMap<>();
        for (CreateContratRequest.GarantieInput input : orderGarantieInputsByPrimeDependency(contrat, request.getGaranties())) {
            Garantie garantie = requireGuaranteeForContract(contrat, input.getGarantieId());
            Client client = input.getClientId() == null ? null :
                    clientRepository.findByAgenceIdAndId(request.getAgenceId(), input.getClientId())
                            .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
            Vehicule vehicule = input.getVehiculeIndex() == null ? null : resolveVehicule(vehiculesCrees, input.getVehiculeIndex(), "Garantie");
            Remorque remorque = input.getRemorqueIndex() == null ? null : resolveRemorque(remorquesCreees, input.getRemorqueIndex(), "Garantie");
            Usage usageCible = resolveUsageCible(contrat, vehicule, remorque);
            LigneGrilleTarifaire ligneGrilleTarifaire = resolveLigneGrilleTarifaire(contrat, garantie, input, usageCible, vehicule, remorque);
            ModeTarificationGarantie modeSelectionne = resolveModeSelectionne(garantie, ligneGrilleTarifaire, input);
            SourceValeurGarantie sourceValeurSelectionnee = resolveSourceValeurSelectionnee(contrat, garantie, input, modeSelectionne, remorque);
            FormuleGarantiePersonne formuleGarantiePersonne = resolveFormuleGarantiePersonne(input.getFormuleGarantiePersonneId(), contrat, garantie, usageCible);
            GarantieMontants montants = resolveGarantieMontants(contrat, input, garantie, ligneGrilleTarifaire, vehicule, remorque, client, usageCible, modeSelectionne, sourceValeurSelectionnee, formuleGarantiePersonne, garantiesCreees);
            validateGarantieTarget(garantie, vehicule, remorque, client);
            registerGarantieExclusion(exclusions, garantie, vehicule, remorque, client);
            validateGarantieConfiguration(contrat, garantie, input, modeSelectionne, sourceValeurSelectionnee, formuleGarantiePersonne, ligneGrilleTarifaire, montants, remorque);
            validateLigneGrilleTarifaire(contrat, garantie, ligneGrilleTarifaire, modeSelectionne, usageCible, vehicule);
            ContratGarantie contratGarantie = contratGarantieRepository.save(ContratGarantie.builder()
                    .contrat(contrat)
                    .garantie(garantie)
                    .vehicule(vehicule)
                    .remorque(remorque)
                    .client(client)
                    .ligneGrilleTarifaire(ligneGrilleTarifaire)
                    .modeSelectionne(modeSelectionne)
                    .sourceValeurSelectionnee(sourceValeurSelectionnee)
                    .formuleGarantiePersonne(formuleGarantiePersonne)
                    .valeurVenale(montants.valeurVenale())
                    .valeurNeuf(montants.valeurNeuf())
                    .valeurGlace(montants.valeurGlace())
                    .formule(montants.formule())
                    .montantDeces(montants.montantDeces())
                    .montantInvalidite(montants.montantInvalidite())
                    .montantFraisMedicaux(montants.montantFraisMedicaux())
                    .montantFraisHospitalisation(montants.montantFraisHospitalisation())
                    .montantFraisFuneraires(montants.montantFraisFuneraires())
                    .montantFraisChirurgie(montants.montantFraisChirurgie())
                    .accessoire(montants.accessoire())
                    .capital(montants.capital())
                    .taux(montants.taux())
                    .prime(montants.prime())
                    .tauxFranchise(montants.tauxFranchise())
                    .franchiseMinimale(montants.franchiseMinimale())
                .build());
            garantiesCreees.add(contratGarantie);
            contrat.getGaranties().add(contratGarantie);
        }

        List<AssistanceContrat> assistancesCreees = request.getAssistances() == null ? List.of()
                : persistCreationAssistances(contrat, vehiculesCrees, request, List.of());
        QuittanceCalculService.Resultat quittanceManuelle = buildManualQuittanceResult(request);
        if (!Boolean.TRUE.equals(contrat.getProspection())) {
            MouvementContrat mouvementInitial = mouvementContratService.creerAffaireNouvelle(
                    contrat,
                    vehiculesCrees,
                    remorquesCreees,
                    garantiesCreees,
                    quittanceManuelle
            );
            bindAssistancesToMovement(assistancesCreees, mouvementInitial);
        }

        return toResponse(contrat);
    }

    @Transactional
    public AssistanceContratResponse saveEditingAssistance(Long agenceId, Long contratId, UpsertAssistanceContratRequest request) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId);
        requireContractEditingPermission(contrat);
        request.setMouvementContratId(null);
        return assistanceContratService.upsert(agenceId, contratId, request);
    }

    @Transactional
    public void removeEditingAssistance(Long agenceId, Long contratId, Long assistanceId) {
        Contrat contrat = resolveEditableContrat(agenceId, contratId);
        requireContractEditingPermission(contrat);
        assistanceContratService.deactivate(agenceId, contratId, assistanceId);
    }

    private void requireContractEditingPermission(Contrat contrat) {
        if (isCorrectionAffaireNouvelle(contrat)) {
            com.assurance.security.BusinessPermission.require("contrat:update");
        } else if (contrat.getContratOrigine() != null) {
            com.assurance.security.BusinessPermission.require("contrat:renew");
        } else if (!com.assurance.security.BusinessPermission.has("contrat:create")) {
            com.assurance.security.BusinessPermission.require("contrat:update");
        }
    }

    private Contrat resolveDraft(Long agenceId, Long contratId) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        boolean editableProspection = Boolean.TRUE.equals(contrat.getProspection())
                && contrat.getTypeContrat() == TypeContrat.FLOTTE
                && contrat.getStatut() == StatutContrat.DRAFT;
        if ((!Boolean.TRUE.equals(contrat.getBrouillon()) && !editableProspection)
                || contrat.getStatut() != StatutContrat.DRAFT) {
            throw new BadRequestException("Ce contrat n'est pas un brouillon modifiable");
        }
        return contrat;
    }

    private Contrat resolveEditableContrat(Long agenceId, Long contratId) {
        return resolveEditableContrat(agenceId, contratId, false);
    }

    private Contrat resolveEditableContrat(Long agenceId, Long contratId, boolean forUpdate) {
        Contrat contrat = (forUpdate ? contratRepository.findByAgenceIdAndIdForUpdate(agenceId, contratId)
                : contratRepository.findByAgenceIdAndId(agenceId, contratId))
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        boolean editableProspection = Boolean.TRUE.equals(contrat.getProspection())
                && contrat.getTypeContrat() == TypeContrat.FLOTTE
                && contrat.getStatut() == StatutContrat.DRAFT;
        boolean editableDraft = contrat.getStatut() == StatutContrat.DRAFT
                && (Boolean.TRUE.equals(contrat.getBrouillon()) || editableProspection);
        if (editableDraft) {
            return contrat;
        }
        if (isCorrectionAffaireNouvelle(contrat)) {
            directModificationPolicy.assertAllowed(agenceId, contrat);
            mouvementContratService.assertCorrectionInitialeAutorisee(contrat);
            return contrat;
        }
        throw new BadRequestException("Ce contrat n'est pas modifiable directement");
    }

    private boolean isCorrectionAffaireNouvelle(Contrat contrat) {
        return contrat.getStatut() == StatutContrat.ACTIVE
                && !Boolean.TRUE.equals(contrat.getBrouillon())
                && !Boolean.TRUE.equals(contrat.getProspection());
    }

    private ContratResponse appliquerCorrectionAffaireNouvelle(Contrat contrat, CreateContratRequest request) {
        validateSubclassDriverRequirements(request);
        request.setProspection(false);
        if (hasText(request.getNumeroContrat())
                && contratRepository.existsByAgenceIdAndNumeroContratAndIdNot(request.getAgenceId(), request.getNumeroContrat(), contrat.getId())) {
            throw new BadRequestException("Numero de contrat deja utilise pour cette agence");
        }
        appliquerScalairesFinaux(contrat, request);
        contrat.setStatut(StatutContrat.ACTIVE);
        contrat.setBrouillon(false);
        contrat.setProspection(false);
        contratRepository.save(contrat);

        MouvementContrat mouvementInitial = mouvementContratService.preparerCorrectionInitiale(contrat);
        remplacerLiensClientsCorrection(contrat, request);
        List<Vehicule> vehiculesActifs = remplacerVehiculesCorrection(contrat, request);
        List<Remorque> remorquesActives = remplacerRemorquesCorrection(contrat, request);
        contrat.getGaranties().clear();
        contratGarantieRepository.flush();
        List<ContratGarantie> garantiesActives = replaceFinalGaranties(contrat, request, vehiculesActifs, remorquesActives);
        updateTargetCounts(contrat);
        mouvementContratService.rafraichirCorrectionInitiale(
                contrat,
                mouvementInitial,
                vehiculesActifs,
                remorquesActives,
                garantiesActives,
                buildManualQuittanceResult(request)
        );
        return toResponse(contrat);
    }

    private void appliquerScalairesFinaux(Contrat contrat, CreateContratRequest request) {
        if (request.getAgenceId() == null) {
            throw new BadRequestException("L'agence est obligatoire");
        }
        if (request.getTypeContrat() == null) {
            throw new BadRequestException("Le type de contrat est obligatoire");
        }
        validateContractReference(request);
        validateConventionReglement(request);
        CompagnieAssurance compagnie = request.getCompagnieAssuranceId() == null ? null :
                compagnieAssuranceRepository.findById(request.getCompagnieAssuranceId())
                        .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", request.getCompagnieAssuranceId()));
        Convention convention = request.getConventionId() == null ? null :
                conventionRepository.findByAgenceIdAndId(request.getAgenceId(), request.getConventionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Convention", request.getConventionId()));
        Usage usageContrat = request.getUsageId() == null ? null :
                usageRepository.findById(request.getUsageId())
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", request.getUsageId()));
        GrilleTarifaire grilleTarifaire = request.getGrilleTarifaireId() == null ? null :
                requireAccessibleGrilleTarifaire(request.getAgenceId(), request.getGrilleTarifaireId());
        ModeSaisieGarantieContrat modeSaisieGaranties = resolveModeSaisieGaranties(request);
        boolean saisiePrimeNette = Boolean.TRUE.equals(request.getSaisiePrimeNette())
                || modeSaisieGaranties == ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE;
        validateModeSaisiePourTypeContrat(request, modeSaisieGaranties, convention);
        if (modeSaisieGaranties == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE && grilleTarifaire == null) {
            throw new BadRequestException("Une grille tarifaire est obligatoire pour un contrat convention ou flotte");
        }
        applyContratScalars(
                contrat,
                request,
                compagnie,
                convention,
                usageContrat,
                grilleTarifaire,
                modeSaisieGaranties,
                saisiePrimeNette,
                resolveContractDates(request)
        );
    }

    private void remplacerLiensClientsCorrection(Contrat contrat, CreateContratRequest request) {
        Map<String, Client> existingClients = new HashMap<>();
        for (ContratClient link : contrat.getClients()) {
            existingClients.put(clientDraftKey(link.getRole(), Boolean.TRUE.equals(link.getPrincipalPourRole())), link.getClient());
        }
        saveClientLinks(contrat, request.getClients(), request.getAgenceId(), existingClients, true);
        synchronizeCategorieClient(contrat, true);
        validateUsageForClientCategory(contrat, contrat.getUsage());
    }

    private List<Vehicule> remplacerVehiculesCorrection(Contrat contrat, CreateContratRequest request) {
        List<Vehicule> existing = vehiculeRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId());
        List<Vehicule> actifs = new ArrayList<>();
        List<CreateContratRequest.VehiculeInput> inputs = request.getVehicules() == null ? List.of() : request.getVehicules();
        for (int index = 0; index < inputs.size(); index++) {
            CreateContratRequest.VehiculeInput input = inputs.get(index);
            validateDraftVehiculeInput(contrat, input);
            Vehicule vehicule = index < existing.size() ? existing.get(index) : new Vehicule();
            vehicule.setContrat(contrat);
            applyVehiculeInput(contrat, vehicule, input);
            vehicule.setActif(true);
            vehiculeRepository.save(vehicule);
            actifs.add(vehicule);
            if (!contrat.getVehicules().contains(vehicule)) {
                contrat.getVehicules().add(vehicule);
            }
        }
        for (int index = inputs.size(); index < existing.size(); index++) {
            Vehicule vehicule = existing.get(index);
            vehicule.setActif(false);
            vehiculeRepository.save(vehicule);
        }
        return actifs;
    }

    private List<Remorque> remplacerRemorquesCorrection(Contrat contrat, CreateContratRequest request) {
        List<Remorque> existing = remorqueRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId());
        List<Remorque> actifs = new ArrayList<>();
        List<CreateContratRequest.RemorqueInput> inputs = request.getRemorques() == null ? List.of() : request.getRemorques();
        for (int index = 0; index < inputs.size(); index++) {
            CreateContratRequest.RemorqueInput input = inputs.get(index);
            validateDraftRemorqueInput(input);
            Remorque remorque = index < existing.size() ? existing.get(index) : new Remorque();
            remorque.setContrat(contrat);
            applyRemorqueInput(contrat, remorque, input);
            remorque.setActif(true);
            remorqueRepository.save(remorque);
            actifs.add(remorque);
            if (!contrat.getRemorques().contains(remorque)) {
                contrat.getRemorques().add(remorque);
            }
        }
        for (int index = inputs.size(); index < existing.size(); index++) {
            Remorque remorque = existing.get(index);
            remorque.setActif(false);
            remorqueRepository.save(remorque);
        }
        return actifs;
    }

    private MouvementContrat preparerCorrectionAffaireNouvelleSiNecessaire(Contrat contrat) {
        return isCorrectionAffaireNouvelle(contrat) ? mouvementContratService.preparerCorrectionInitiale(contrat) : null;
    }

    private void rafraichirCorrectionAffaireNouvelleSiNecessaire(Contrat contrat, MouvementContrat mouvementInitial) {
        if (!isCorrectionAffaireNouvelle(contrat)) {
            return;
        }
        MouvementContrat mouvement = mouvementInitial == null ? mouvementContratService.preparerCorrectionInitiale(contrat) : mouvementInitial;
        mouvementContratService.rafraichirCorrectionInitiale(
                contrat,
                mouvement,
                activeVehicules(contrat),
                activeRemorques(contrat),
                activeGaranties(contrat),
                null
        );
    }

    private void applyDraftRequest(Contrat contrat, CreateContratRequest request) {
        applyDraftScalars(contrat, request);
        contrat = contratRepository.save(contrat);
        replaceDraftChildren(contrat, request, false);
    }

    private PersistedDraftGraph applyFinalRequestToExistingContrat(Contrat contrat, CreateContratRequest request) {
        if (request.getAgenceId() == null) {
            throw new BadRequestException("L'agence est obligatoire");
        }
        if (request.getTypeContrat() == null) {
            throw new BadRequestException("Le type de contrat est obligatoire");
        }
        validateContractReference(request);
        validateConventionReglement(request);
        CompagnieAssurance compagnie = request.getCompagnieAssuranceId() == null ? null :
                compagnieAssuranceRepository.findById(request.getCompagnieAssuranceId())
                        .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", request.getCompagnieAssuranceId()));
        Convention convention = request.getConventionId() == null ? null :
                conventionRepository.findByAgenceIdAndId(request.getAgenceId(), request.getConventionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Convention", request.getConventionId()));
        Usage usageContrat = request.getUsageId() == null ? null :
                usageRepository.findById(request.getUsageId())
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", request.getUsageId()));
        GrilleTarifaire grilleTarifaire = request.getGrilleTarifaireId() == null ? null :
                requireAccessibleGrilleTarifaire(request.getAgenceId(), request.getGrilleTarifaireId());
        ModeSaisieGarantieContrat modeSaisieGaranties = resolveModeSaisieGaranties(request);
        boolean saisiePrimeNette = Boolean.TRUE.equals(request.getSaisiePrimeNette())
                || modeSaisieGaranties == ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE;
        validateModeSaisiePourTypeContrat(request, modeSaisieGaranties, convention);
        if (modeSaisieGaranties == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE && grilleTarifaire == null) {
            throw new BadRequestException("Une grille tarifaire est obligatoire pour un contrat convention ou flotte");
        }
        ContractDates contractDates = resolveContractDates(request);
        applyContratScalars(
                contrat,
                request,
                compagnie,
                convention,
                usageContrat,
                grilleTarifaire,
                modeSaisieGaranties,
                saisiePrimeNette,
                contractDates
        );
        contratRepository.save(contrat);
        return replaceDraftChildren(contrat, request, true);
    }

    private void applyDraftScalars(Contrat contrat, CreateContratRequest request) {
        if (hasText(request.getNumeroContrat())
                && contratRepository.existsByAgenceIdAndNumeroContratAndIdNot(request.getAgenceId(), request.getNumeroContrat(), contrat.getId())) {
            throw new BadRequestException("Numero de contrat deja utilise pour cette agence");
        }
        CompagnieAssurance compagnie = request.getCompagnieAssuranceId() == null ? null :
                compagnieAssuranceRepository.findById(request.getCompagnieAssuranceId())
                        .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", request.getCompagnieAssuranceId()));
        Convention convention = request.getConventionId() == null ? null :
                conventionRepository.findByAgenceIdAndId(request.getAgenceId(), request.getConventionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Convention", request.getConventionId()));
        Usage usageContrat = request.getUsageId() == null ? null :
                usageRepository.findById(request.getUsageId())
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", request.getUsageId()));
        GrilleTarifaire grilleTarifaire = request.getGrilleTarifaireId() == null ? null :
                requireAccessibleGrilleTarifaire(request.getAgenceId(), request.getGrilleTarifaireId());
        ModeSaisieGarantieContrat modeSaisieGaranties = resolveModeSaisieGaranties(request);
        boolean saisiePrimeNette = Boolean.TRUE.equals(request.getSaisiePrimeNette())
                || modeSaisieGaranties == ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE;
        ContractDates contractDates = new ContractDates(request.getDateEffet(), request.getDateEcheance(), blankToNull(request.getEcheance()));
        applyContratScalars(
                contrat,
                request,
                compagnie,
                convention,
                usageContrat,
                grilleTarifaire,
                modeSaisieGaranties,
                saisiePrimeNette,
                contractDates
        );
    }

    private void applyContratScalars(
            Contrat contrat,
            CreateContratRequest request,
            CompagnieAssurance compagnie,
            Convention convention,
            Usage usageContrat,
            GrilleTarifaire grilleTarifaire,
            ModeSaisieGarantieContrat modeSaisieGaranties,
            boolean saisiePrimeNette,
            ContractDates contractDates
    ) {
        if (contrat.getBrancheAssurance() == null) {
            contrat.setBrancheAssurance(automobileBranch());
        }
        contrat.setCompagnieAssurance(compagnie);
        contrat.setConvention(convention);
        contrat.setUsage(usageContrat);
        contrat.setGrilleTarifaire(grilleTarifaire);
        contrat.setTypeContrat(request.getTypeContrat());
        contrat.setNumeroContrat(blankToNull(request.getNumeroContrat()));
        String numeroDevis = blankToNull(request.getNumeroDevis());
        if (numeroDevis != null || !hasText(contrat.getNumeroDevis())) {
            contrat.setNumeroDevis(numeroDevis);
        }
        contrat.setNumeroPolice(blankToNull(request.getNumeroPolice()));
        contrat.setNumeroAttestation(blankToNull(request.getNumeroAttestation()));
        contrat.setDateEffet(contractDates.dateEffet());
        contrat.setDateEcheance(contractDates.dateEcheance());
        contrat.setEcheance(contractDates.echeance());
        contrat.setTypeRenouvellement(blankToNull(request.getTypeRenouvellement()));
        if (contrat.getContratOrigine() == null || request.getModeTermeRenouvellement() != null) {
            contrat.setModeTermeRenouvellement(request.getModeTermeRenouvellement());
        }
        contrat.setModePaiement(blankToNull(request.getModePaiement()));
        contrat.setModeReglement(blankToNull(request.getModeReglement()));
        contrat.setNumeroBonCommande(blankToNull(request.getNumeroBonCommande()));
        contrat.setMontantBulletin(request.getMontantBulletin());
        contrat.setPeriodicite(blankToNull(request.getPeriodicite()));
        contrat.setFractionnement(request.getFractionnement());
        contrat.setTauxRc(request.getTauxRc());
        applyReductionSaharienne(contrat, request);
        contrat.setModeSaisieGaranties(modeSaisieGaranties);
        contrat.setSaisiePrimeNette(saisiePrimeNette);
        contrat.setNombreVehicules(request.getNombreVehicules());
        contrat.setNombreRemorques(request.getNombreRemorques());
        contrat.setProspection(request.getProspection() == null ? false : request.getProspection());
        contrat.setAssistance(request.getAssistance() == null ? false : request.getAssistance());
        contrat.setCrmPartage(request.getCrmPartage() == null ? false : request.getCrmPartage());
        contrat.setCrmPartageValeur(blankToNull(request.getCrmPartageValeur()));
        contrat.setNotes(request.getNotes());
        contrat.setLibelleReleve(blankToNull(request.getLibelleReleve()));
    }

    private void applyReductionSaharienne(Contrat contrat, CreateContratRequest request) {
        boolean enabled = Boolean.TRUE.equals(request.getReductionSaharienne());
        if (!enabled) {
            contrat.setReductionSaharienne(false);
            contrat.setJustificatifSahara(null);
            contrat.setCoefficientSahara(null);
            return;
        }

        contrat.setReductionSaharienne(true);
        contrat.setJustificatifSahara(blankToNull(request.getJustificatifSahara()));
        if (contrat.getCoefficientSahara() == null) {
            contrat.setCoefficientSahara(resolveCoefficientSahara(contrat.getAgence(), true));
        }
    }

    private BigDecimal resolveCoefficientSahara(Agence agence, Boolean enabled) {
        if (!Boolean.TRUE.equals(enabled)) {
            return null;
        }
        Long agenceId = agence == null ? null : agence.getId();
        BigDecimal coefficient = parametreApplicationService.getDecimal(
                agenceId,
                "TAUX_RSS",
                BigDecimal.valueOf(0.60)
        );
        if (coefficient.compareTo(BigDecimal.ZERO) <= 0 || coefficient.compareTo(BigDecimal.ONE) > 0) {
            throw new BadRequestException("Le coefficient de reduction saharienne doit etre compris entre 0 et 1");
        }
        return coefficient;
    }

    private void validateReductionSaharienne(Contrat contrat, boolean finalMode) {
        if (!Boolean.TRUE.equals(contrat.getReductionSaharienne())) {
            return;
        }
        if (finalMode && !hasText(contrat.getJustificatifSahara())) {
            throw new BadRequestException("Le justificatif de la reduction saharienne est obligatoire");
        }

        ContratClient proprietaire = contrat.getClients().stream()
                .filter(link -> link.getRole() == RoleClientContrat.PROPRIETAIRE)
                .sorted(Comparator.comparing(
                        link -> !Boolean.TRUE.equals(link.getPrincipalPourRole())
                ))
                .findFirst()
                .orElse(null);
        if (proprietaire == null) {
            if (finalMode) {
                throw new BadRequestException("Un proprietaire est obligatoire pour appliquer la reduction saharienne");
            }
            return;
        }
        if (proprietaire.getClient() == null
                || proprietaire.getClient().getVille() == null
                || !Boolean.TRUE.equals(proprietaire.getClient().getVille().getSaharienne())) {
            throw new BadRequestException("La reduction saharienne exige un proprietaire domicilie dans une ville saharienne");
        }
    }

    private PersistedDraftGraph replaceDraftChildren(Contrat contrat, CreateContratRequest request, boolean finalMode) {
        Map<String, Client> existingClients = new HashMap<>();
        for (ContratClient link : contrat.getClients()) {
            existingClients.put(clientDraftKey(link.getRole(), Boolean.TRUE.equals(link.getPrincipalPourRole())), link.getClient());
        }
        List<DraftAssistanceSnapshot> assistanceSnapshots = snapshotDraftAssistances(contrat, false);
        List<Vehicule> existingVehicles = vehiculeRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId());
        List<Remorque> existingTrailers = remorqueRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId());
        clearDraftChildren(contrat);

        saveClientLinks(contrat, request.getClients(), request.getAgenceId(), existingClients, finalMode);
        validateReductionSaharienne(contrat, finalMode);
        synchronizeCategorieClient(contrat, true);
        validateUsageForClientCategory(contrat, contrat.getUsage());
        applyContractBilling(contrat, request, finalMode);

        List<Vehicule> vehiculesCrees = new ArrayList<>();
        int vehicleIndex = 0;
        for (CreateContratRequest.VehiculeInput input : request.getVehicules() == null ? List.<CreateContratRequest.VehiculeInput>of() : request.getVehicules()) {
            validateConditionalVehicleInput(input);
            if (input.getTypeVehicule() == null) {
                if (finalMode) {
                    throw new BadRequestException("Le type vehicule est obligatoire");
                }
                continue;
            }
            Vehicule vehicule = input.getVehiculeId() != null
                    ? existingVehicles.stream().filter(item -> input.getVehiculeId().equals(item.getId())).findFirst()
                            .orElseThrow(() -> new BadRequestException("Le vehicule ne fait pas partie de ce dossier"))
                    : vehicleIndex < existingVehicles.size() ? existingVehicles.get(vehicleIndex) : new Vehicule();
            vehicleIndex++;
            if (vehiculesCrees.contains(vehicule)) throw new BadRequestException("Vehicule duplique dans le dossier");
            vehicule.setContrat(contrat);
            applyVehiculeInput(contrat, vehicule, input);
            vehiculeRepository.save(vehicule);
            vehiculesCrees.add(vehicule);
            if (!contrat.getVehicules().contains(vehicule)) contrat.getVehicules().add(vehicule);
        }

        List<Remorque> remorquesCreees = new ArrayList<>();
        int trailerIndex = 0;
        for (CreateContratRequest.RemorqueInput input : request.getRemorques() == null ? List.<CreateContratRequest.RemorqueInput>of() : request.getRemorques()) {
            Remorque remorque = input.getRemorqueId() != null
                    ? existingTrailers.stream().filter(item -> input.getRemorqueId().equals(item.getId())).findFirst()
                            .orElseThrow(() -> new BadRequestException("La remorque ne fait pas partie de ce dossier"))
                    : trailerIndex < existingTrailers.size() ? existingTrailers.get(trailerIndex) : new Remorque();
            trailerIndex++;
            if (remorquesCreees.contains(remorque)) throw new BadRequestException("Remorque dupliquee dans le dossier");
            remorque.setContrat(contrat);
            applyRemorqueInput(contrat, remorque, input);
            remorqueRepository.save(remorque);
            remorquesCreees.add(remorque);
            if (!contrat.getRemorques().contains(remorque)) contrat.getRemorques().add(remorque);
        }
        contrat.getVehicules().removeIf(vehicle -> !vehiculesCrees.contains(vehicle));
        contrat.getRemorques().removeIf(trailer -> !remorquesCreees.contains(trailer));

        List<ContratGarantie> garantiesCreees = finalMode
                ? replaceFinalGaranties(contrat, request, vehiculesCrees, remorquesCreees)
                : replaceRawDraftGaranties(contrat, request, vehiculesCrees, remorquesCreees);
        List<AssistanceContrat> assistancesCreees = finalMode && request.getAssistances() != null
                ? persistCreationAssistances(contrat, vehiculesCrees, request, assistanceSnapshots)
                : restoreDraftAssistances(contrat, vehiculesCrees, assistanceSnapshots);
        return new PersistedDraftGraph(vehiculesCrees, remorquesCreees, garantiesCreees, assistancesCreees, buildManualQuittanceResult(request));
    }

    private List<AssistanceContrat> persistCreationAssistances(
            Contrat contrat,
            List<Vehicule> vehicules,
            CreateContratRequest request,
            List<DraftAssistanceSnapshot> snapshots
    ) {
        Map<Integer, DraftAssistanceSnapshot> previousByVehicle = new HashMap<>();
        snapshots.forEach(snapshot -> previousByVehicle.put(snapshot.vehiculeIndex(), snapshot));
        Set<Integer> selectedVehicles = new HashSet<>();
        List<AssistanceContrat> persisted = new ArrayList<>();
        for (CreateContratRequest.AssistanceInput input : request.getAssistances()) {
            if (input == null) {
                throw new BadRequestException("Une ligne d'assistance est invalide");
            }
            if (Boolean.FALSE.equals(input.getEnabled())) {
                continue;
            }
            Integer index = input.getVehiculeIndex();
            if (index == null || index < 0 || index >= vehicules.size()) {
                throw new BadRequestException("L'assistance cible un vehicule invalide");
            }
            if (!selectedVehicles.add(index)) {
                throw new BadRequestException("Une seule assistance est autorisée par véhicule");
            }
            if (input.getCompagnieAssistanceId() == null || input.getProduitAssistanceId() == null) {
                throw new BadRequestException("La compagnie et le produit d'assistance sont obligatoires");
            }
            Vehicule vehicule = vehicules.get(index);
            UpsertAssistanceContratRequest assistanceRequest = new UpsertAssistanceContratRequest();
            assistanceRequest.setVehiculeId(vehicule.getId());
            assistanceRequest.setCompagnieAssistanceId(input.getCompagnieAssistanceId());
            assistanceRequest.setProduitAssistanceId(input.getProduitAssistanceId());
            assistanceRequest.setDateSouscription(input.getDateSouscription());
            assistanceRequest.setDateEffet(firstNonNull(input.getDateEffet(), request.getDateEffet()));
            assistanceRequest.setEcheanceCode(firstNonNull(input.getEcheanceCode(), request.getEcheance()));
            assistanceRequest.setNumeroContratOuQuittance(blankToNull(input.getNumeroContratOuQuittance()));
            assistanceRequest.setLibelleReleve(input.getLibelleReleve());
            assistanceRequest.setTypeQuittance(hasText(input.getTypeQuittance()) ? input.getTypeQuittance() : "AN");
            assistanceContratService.upsert(contrat.getAgence().getId(), contrat.getId(), assistanceRequest);
            AssistanceContrat assistance = assistanceContratRepository
                    .findFirstByContratIdAndVehiculeIdAndActifTrueOrderByCreatedAtDesc(contrat.getId(), vehicule.getId())
                    .orElseThrow(() -> new BadRequestException("L'assistance enregistrée est introuvable"));
            DraftAssistanceSnapshot previous = previousByVehicle.get(index);
            if (previous != null) {
                assistance.setAssistanceOrigine(previous.assistanceOrigine());
            }
            persisted.add(assistance);
            contrat.getAssistances().add(assistance);
        }
        contrat.setAssistance(!persisted.isEmpty());
        return persisted;
    }

    private void clearDraftChildren(Contrat contrat) {
        List<AssistanceContrat> assistances = assistanceContratRepository.findByContratIdOrderByCreatedAtDesc(contrat.getId());
        List<ElementFacturable> assistanceElements = assistances.stream()
                .map(AssistanceContrat::getElementFacturable)
                .filter(element -> element != null)
                .distinct()
                .toList();
        List<Quittance> assistanceQuittances = new ArrayList<>();
        for (ElementFacturable element : assistanceElements) {
            if (ligneDocumentClientRepository.existsByElementFacturableId(element.getId())
                    || affectationReglementClientRepository.existsByElementFacturableId(element.getId())) {
                throw new BadRequestException("Impossible de reconstruire le brouillon : une assistance est liee a un document client ou un reglement.");
            }
            for (Quittance quittance : quittanceRepository
                    .findByContrat_IdAndElementFacturable_IdOrderByCreatedAtDesc(contrat.getId(), element.getId())) {
                if (Boolean.TRUE.equals(quittance.getPayee())
                        || ligneDocumentClientRepository.existsByQuittanceId(quittance.getId())
                        || affectationQuittanceCompagnieRepository.existsByQuittanceId(quittance.getId())) {
                    throw new BadRequestException("Impossible de reconstruire le brouillon : une quittance assistance est deja utilisee en comptabilite.");
                }
                assistanceQuittances.add(quittance);
            }
        }
        // Remove unused generated quittances before their billable sources.
        contrat.getQuittances().removeAll(assistanceQuittances);
        quittanceRepository.flush();
        contrat.getAssistances().removeAll(assistances);
        assistanceContratRepository.flush();
        if (!assistanceElements.isEmpty()) {
            for (ElementFacturable element : assistanceElements) {
                elementFacturableCibleRepository.deleteByElementFacturableId(element.getId());
            }
            elementFacturableCibleRepository.flush();
            contrat.getElementsFacturables().removeAll(assistanceElements);
            elementFacturableRepository.flush();
        }
        contrat.getGaranties().clear();
        contratGarantieRepository.flush();
    }

    private List<DraftAssistanceSnapshot> snapshotDraftAssistances(
            Contrat contrat,
            boolean establishRenewalOrigin
    ) {
        List<Vehicule> vehicules = activeVehicules(contrat);
        Map<Long, Integer> vehiculeIndexById = new HashMap<>();
        for (int index = 0; index < vehicules.size(); index++) {
            vehiculeIndexById.put(vehicules.get(index).getId(), index);
        }
        List<DraftAssistanceSnapshot> snapshots = new ArrayList<>();
        Set<Long> vehiculeIdsTraites = new HashSet<>();
        for (AssistanceContrat assistance : assistanceContratRepository.findByContratIdAndActifTrueOrderByCreatedAtDesc(contrat.getId())) {
            Long vehiculeId = assistance.getVehicule() == null ? null : assistance.getVehicule().getId();
            Integer vehiculeIndex = vehiculeId == null ? null : vehiculeIndexById.get(vehiculeId);
            if (vehiculeIndex == null || !vehiculeIdsTraites.add(vehiculeId)) {
                continue;
            }
            snapshots.add(new DraftAssistanceSnapshot(
                    vehiculeIndex,
                    establishRenewalOrigin ? assistance : assistance.getAssistanceOrigine(),
                    assistance.getCompagnieAssuranceContrat(),
                    assistance.getCompagnieAssistance(),
                    assistance.getProduitAssistance(),
                    assistance.getTarifProduitAssistance(),
                    assistance.getProduit(),
                    assistance.getDateSouscription(),
                    assistance.getDateEffet(),
                    assistance.getDateEcheance(),
                    assistance.getEcheanceCode(),
                    assistance.getDuree(),
                    assistance.getUnite(),
                    assistance.getNumeroContratOuQuittance(),
                    assistance.getTypeQuittance(),
                    assistance.getPrimeNette(),
                    assistance.getPrimeTotale()
            ));
        }
        return snapshots;
    }

    private List<AssistanceContrat> restoreDraftAssistances(
            Contrat contrat,
            List<Vehicule> vehicules,
            List<DraftAssistanceSnapshot> snapshots
    ) {
        List<AssistanceContrat> restored = new ArrayList<>();
        BrancheAssurance brancheAssistance = brancheAssuranceRepository.findByCodeIgnoreCase("ASSISTANCE")
                .orElseThrow(() -> new BadRequestException("La branche Assistance n'est pas configurée"));
        for (DraftAssistanceSnapshot snapshot : snapshots) {
            if (snapshot.vehiculeIndex() < 0 || snapshot.vehiculeIndex() >= vehicules.size()) {
                continue;
            }
            Vehicule vehicule = vehicules.get(snapshot.vehiculeIndex());
            AssistanceContrat assistance = AssistanceContrat.builder()
                    .brancheAssurance(brancheAssistance)
                    .contrat(contrat)
                    .assistanceOrigine(snapshot.assistanceOrigine())
                    .vehicule(vehicule)
                    .compagnieAssuranceContrat(firstNonNull(snapshot.compagnieAssuranceContrat(), contrat.getCompagnieAssurance()))
                    .compagnieAssistance(snapshot.compagnieAssistance())
                    .produitAssistance(snapshot.produitAssistance())
                    .tarifProduitAssistance(snapshot.tarifProduitAssistance())
                    .produit(snapshot.produit())
                    .dateSouscription(snapshot.dateSouscription())
                    .dateEffet(snapshot.dateEffet())
                    .dateEcheance(snapshot.dateEcheance())
                    .echeanceCode(snapshot.echeanceCode())
                    .duree(snapshot.duree())
                    .unite(snapshot.unite())
                    .numeroDossier(contrat.getNumeroDossier())
                    .numeroPoliceContrat(contrat.getNumeroPolice())
                    .numeroContratOuQuittance(snapshot.numeroContratOuQuittance())
                    .typeQuittance(snapshot.typeQuittance())
                    .primeNette(snapshot.primeNette())
                    .primeTotale(snapshot.primeTotale())
                    .actif(true)
                    .build();
            assistance = assistanceContratRepository.save(assistance);
            ElementFacturable element = ElementFacturable.builder()
                    .agence(contrat.getAgence())
                    .contrat(contrat)
                    .compagnieAssurance(contrat.getCompagnieAssurance())
                    .nature(NatureElementFacturable.ASSISTANCE)
                    .statut(StatutElementFacturable.A_QUITTANCER)
                    .referenceSource(String.valueOf(assistance.getId()))
                    .libelle("Assistance - " + firstNonNull(snapshot.produit(), ""))
                    .dateDebut(snapshot.dateEffet())
                    .dateFin(snapshot.dateEcheance())
                    .primeNette(zeroIfNull(snapshot.primeNette()))
                    .taxe(zeroIfNull(snapshot.primeTotale()).subtract(zeroIfNull(snapshot.primeNette())).max(BigDecimal.ZERO))
                    .taxeParafiscale(BigDecimal.ZERO)
                    .accessoire(BigDecimal.ZERO)
                    .cnpac(BigDecimal.ZERO)
                    .primeTotale(zeroIfNull(snapshot.primeTotale()))
                    .actif(true)
                    .build();
            element = elementFacturableRepository.save(element);
            assistance.setElementFacturable(element);
            assistance = assistanceContratRepository.save(assistance);
            restored.add(assistance);
            contrat.getAssistances().add(assistance);
            contrat.getElementsFacturables().add(element);
        }
        contrat.setAssistance(!restored.isEmpty());
        contratRepository.save(contrat);
        return restored;
    }

    private void restoreRenewalDraftAssistances(
            Contrat contrat,
            List<Vehicule> vehicules,
            List<DraftAssistanceSnapshot> snapshots
    ) {
        for (DraftAssistanceSnapshot snapshot : snapshots) {
            if (snapshot.vehiculeIndex() < 0
                    || snapshot.vehiculeIndex() >= vehicules.size()
                    || snapshot.compagnieAssistance() == null
                    || snapshot.produitAssistance() == null) {
                continue;
            }
            UpsertAssistanceContratRequest request = new UpsertAssistanceContratRequest();
            request.setVehiculeId(vehicules.get(snapshot.vehiculeIndex()).getId());
            request.setCompagnieAssistanceId(snapshot.compagnieAssistance().getId());
            request.setProduitAssistanceId(snapshot.produitAssistance().getId());
            request.setDateSouscription(contrat.getDateEffet());
            request.setDateEffet(contrat.getDateEffet());
            request.setEcheanceCode(contrat.getEcheance());
            request.setNumeroContratOuQuittance(snapshot.numeroContratOuQuittance());
            request.setTypeQuittance("RENOUVELLEMENT");
            AssistanceContratResponse restored = assistanceContratService.upsert(
                    contrat.getAgence().getId(),
                    contrat.getId(),
                    request
            );
            AssistanceContrat assistance = assistanceContratRepository.findById(restored.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("AssistanceContrat", restored.getId()));
            assistance.setAssistanceOrigine(snapshot.assistanceOrigine());
            assistanceContratRepository.save(assistance);
        }
    }

    private void refreshDraftAssistanceReferences(Contrat contrat, List<AssistanceContrat> assistances) {
        if (assistances == null || assistances.isEmpty()) {
            contrat.setAssistance(false);
            contratRepository.save(contrat);
            return;
        }
        for (AssistanceContrat assistance : assistances) {
            assistance.setNumeroDossier(contrat.getNumeroDossier());
            assistance.setNumeroPoliceContrat(contrat.getNumeroPolice());
            ElementFacturable element = assistance.getElementFacturable();
            if (element != null) {
                element.setContrat(contrat);
                element.setCompagnieAssurance(contrat.getCompagnieAssurance());
                elementFacturableRepository.save(element);
            }
        }
        assistanceContratRepository.saveAll(assistances);
        contrat.setAssistance(true);
        contratRepository.save(contrat);
    }

    private void bindAssistancesToMovement(List<AssistanceContrat> assistances, MouvementContrat mouvement) {
        if (assistances == null || assistances.isEmpty() || mouvement == null) {
            return;
        }
        for (AssistanceContrat assistance : assistances) {
            assistance.setMouvementContrat(mouvement);
            ElementFacturable element = assistance.getElementFacturable();
            if (element != null) {
                element.setMouvementContrat(mouvement);
                elementFacturableRepository.save(element);
            }
        }
        assistanceContratRepository.saveAll(assistances);
    }

    private void validateDraftVehiculeInput(Contrat contrat, CreateContratRequest.VehiculeInput input) {
        validateDraftVehiculeInput(contrat, input, true);
    }

    private void validateDraftVehiculeInput(Contrat contrat, CreateContratRequest.VehiculeInput input, boolean requireCrm) {
        if (input == null) {
            throw new BadRequestException("Vehicule obligatoire");
        }
        if (input.getTypeVehicule() == null) {
            throw new BadRequestException("Type vehicule obligatoire");
        }
        if (!hasText(input.getImmatriculation())) {
            throw new BadRequestException("Immatriculation obligatoire");
        }
        if (input.getUsageId() == null && contrat.getUsage() == null) {
            throw new BadRequestException("Usage vehicule obligatoire");
        }
        if (input.getMarqueId() == null && !hasText(input.getMarqueLibelle())) {
            throw new BadRequestException("Marque obligatoire");
        }
        if (input.getCarrosserieId() == null && !hasText(input.getCarrosserieLibelle())) {
            throw new BadRequestException("Carrosserie obligatoire");
        }
        if (!hasText(input.getNombrePlaces())) {
            throw new BadRequestException("Nombre de places obligatoire");
        }
        if (requireCrm && !hasText(input.getCrm())) {
            throw new BadRequestException("CRM obligatoire");
        }
        validateConditionalVehicleInput(input);
        Usage usage = input.getUsageId() == null
                ? contrat.getUsage()
                : usageRepository.findById(input.getUsageId())
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", input.getUsageId()));
        if (usage == null) {
            throw new BadRequestException("Usage vehicule obligatoire");
        }
        validateUsageForClientCategory(contrat, usage);
        if (Boolean.TRUE.equals(usage.getByCarburant()) && !hasText(input.getCarburant())) {
            throw new BadRequestException("Carburant obligatoire pour cet usage");
        }
        if (Boolean.TRUE.equals(usage.getByPuissanceFiscale()) && !hasText(input.getPuissanceFiscale())) {
            throw new BadRequestException("Puissance fiscale obligatoire pour cet usage");
        }
        if (Boolean.TRUE.equals(usage.getBySousClasse())) {
            if (!hasText(input.getSousClasse())) {
                throw new BadRequestException("Sous-classe obligatoire pour cet usage");
            }
            SousClasse sousClasse = sousClasseRepository.findByCodeIgnoreCase(input.getSousClasse())
                    .filter(item -> Boolean.TRUE.equals(item.getActif()))
                    .orElseThrow(() -> new BadRequestException("Sous-classe inactive ou inconnue"));
            boolean cylindreeRequise = sousClasse.getChampMoteur() == ChampMoteurSousClasse.CYLINDREE;
            if (cylindreeRequise && !hasText(input.getCylindree())) {
                throw new BadRequestException("Cylindree obligatoire pour cette sous-classe");
            }
            if (!cylindreeRequise && !hasText(input.getPuissanceFiscale())) {
                throw new BadRequestException("Puissance fiscale obligatoire pour cette sous-classe");
            }
            Long companyId = contrat.getCompagnieAssurance() == null ? null : contrat.getCompagnieAssurance().getId();
            LocalDate tariffDate = input.getDateEffet() != null ? input.getDateEffet()
                    : contrat.getDateEffet() == null ? LocalDate.now() : contrat.getDateEffet();
            boolean sousClasseTarifee = tarifUsageRepository
                        .findByUsage_IdAndActifTrue(usage.getId())
                        .stream()
                        .anyMatch(tarif -> (companyId == null || tarif.hasRateFor(companyId, tariffDate))
                                && tarif.getSousClasse() != null
                                && input.getSousClasse().equalsIgnoreCase(tarif.getSousClasse().getCode()));
            if (!sousClasseTarifee) {
                throw new BadRequestException("Sous-classe non tarifée pour cet usage, cette compagnie et cette date.");
            }
        }
        if (Boolean.TRUE.equals(usage.getByPtc()) && !hasText(input.getPtc())) {
            throw new BadRequestException("PTC obligatoire pour cet usage");
        }
        if (Boolean.TRUE.equals(usage.getByCategorieTransport()) && input.getCategorieTransportId() == null) {
            throw new BadRequestException("Categorie transport obligatoire pour cet usage");
        }
    }

    private void validateConditionalVehicleInput(CreateContratRequest.VehiculeInput input) {
        if (input == null) {
            return;
        }
        if (Boolean.TRUE.equals(input.getRemorque()) && !hasText(input.getNumeroRemorque())) {
            throw new BadRequestException("Numero remorque obligatoire");
        }
        if (!Boolean.TRUE.equals(input.getOrganismeCredit())) {
            return;
        }
        if (!hasText(input.getNomOrganismeCredit())) {
            throw new BadRequestException("Nom de l'organisme de credit obligatoire");
        }
        if (input.getMontantCredit() == null || input.getMontantCredit().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Le montant du credit doit etre superieur a zero");
        }
        if (input.getDateFinCredit() == null) {
            throw new BadRequestException("Date de fin du credit obligatoire");
        }
    }

    private void validateSubclassDriverRequirements(CreateContratRequest request) {
        boolean permisRequis = (request.getVehicules() == null ? List.<CreateContratRequest.VehiculeInput>of() : request.getVehicules())
                .stream()
                .map(CreateContratRequest.VehiculeInput::getSousClasse)
                .filter(ContratService::hasText)
                .map(code -> sousClasseRepository.findByCodeIgnoreCase(code)
                        .filter(item -> Boolean.TRUE.equals(item.getActif()))
                        .orElseThrow(() -> new BadRequestException("Sous-classe inactive ou inconnue")))
                .anyMatch(item -> Boolean.TRUE.equals(item.getConducteurPermisRequis()));
        if (!permisRequis) {
            return;
        }

        boolean permitValidityRequired = request.getTypeContrat() != TypeContrat.FLOTTE
                && !Boolean.TRUE.equals(request.getProspection());

        List<CreateContratRequest.ClientInput> clients = request.getClients() == null ? List.of() : request.getClients();
        CreateContratRequest.ClientInput proprietaire = clients.stream()
                .filter(item -> item.getRole() == RoleClientContrat.PROPRIETAIRE)
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Le proprietaire est obligatoire pour cette sous-classe"));
        DriverDetails proprietaireDetails = driverDetails(request.getAgenceId(), proprietaire, clients, new HashSet<>());
        if (proprietaireDetails.typeClient() == TypeClient.PERSONNE_PHYSIQUE
                && !Boolean.FALSE.equals(proprietaireDetails.conducteurHabituel())) {
            validateDriverPermit(proprietaireDetails, request.getDateEffet(), permitValidityRequired);
            return;
        }

        CreateContratRequest.ClientInput conducteur = clients.stream()
                .filter(item -> item.getRole() == RoleClientContrat.CONDUCTEUR)
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Le conducteur est obligatoire pour cette sous-classe"));
        validateDriverPermit(
                driverDetails(request.getAgenceId(), conducteur, clients, new HashSet<>()),
                request.getDateEffet(),
                permitValidityRequired
        );
    }

    private DriverDetails driverDetails(
            Long agenceId,
            CreateContratRequest.ClientInput input,
            List<CreateContratRequest.ClientInput> clients,
            Set<RoleClientContrat> visitedRoles
    ) {
        if (input.getRole() == null || !visitedRoles.add(input.getRole())) {
            throw new BadRequestException("La reference entre clients est invalide");
        }
        if (input.getClient() != null) {
            CreateClientRequest client = input.getClient();
            return new DriverDetails(client.getTypeClient(), client.getConducteurHabituel(), client.getDateValiditePermis());
        }
        if (input.getSameAsRole() != null) {
            CreateContratRequest.ClientInput referenced = clients.stream()
                    .filter(item -> item.getRole() == input.getSameAsRole())
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("Le client reference est introuvable"));
            return driverDetails(agenceId, referenced, clients, visitedRoles);
        }
        if (input.getClientId() == null) {
            throw new BadRequestException("Les informations du conducteur sont obligatoires");
        }
        Client client = clientRepository.findByAgenceIdAndId(agenceId, input.getClientId())
                .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
        return new DriverDetails(client.getTypeClient(), client.getConducteurHabituel(), client.getDateValiditePermis());
    }

    private void validateDriverPermit(DriverDetails driver, LocalDate dateEffet, boolean permitValidityRequired) {
        if (driver.typeClient() != TypeClient.PERSONNE_PHYSIQUE) {
            throw new BadRequestException("Le conducteur doit etre une personne physique");
        }
        if (driver.dateValiditePermis() == null) {
            if (permitValidityRequired) {
                throw new BadRequestException("La validite du permis est obligatoire pour cette sous-classe");
            }
            return;
        }
        LocalDate referenceDate = dateEffet == null ? LocalDate.now() : dateEffet;
        if (driver.dateValiditePermis().isBefore(referenceDate)) {
            throw new BadRequestException("Le permis doit etre valide a la date d'effet du contrat");
        }
    }

    private record DriverDetails(
            TypeClient typeClient,
            Boolean conducteurHabituel,
            LocalDate dateValiditePermis
    ) {
    }

    private void applyVehiculeInput(Contrat contrat, Vehicule vehicule, CreateContratRequest.VehiculeInput input) {
        Usage usage = input.getUsageId() == null ? contrat.getUsage() : usageRepository.findById(input.getUsageId())
                .orElseThrow(() -> new ResourceNotFoundException("Usage", input.getUsageId()));
        validateUsageForClientCategory(contrat, usage);
        Marque marque = resolveMarque(input.getMarqueId(), input.getMarqueLibelle(), true);
        Carrosserie carrosserie = resolveCarrosserie(input.getCarrosserieId(), input.getCarrosserieLibelle(), true);
        CategorieTransport categorieTransport = resolveCategorieTransport(input.getCategorieTransportId());
        validateCategorieTransport(usage, categorieTransport);
        vehicule.setTypeVehicule(input.getTypeVehicule());
        vehicule.setUsage(usage);
        vehicule.setMarque(marque);
        vehicule.setCarrosserie(carrosserie);
        vehicule.setCategorieTransport(categorieTransport);
        vehicule.setImmatriculation(input.getImmatriculation());
        vehicule.setImmatriculationProvisoire(input.getImmatriculationProvisoire());
        vehicule.setCarburant(input.getCarburant());
        vehicule.setPuissanceFiscale(input.getPuissanceFiscale());
        vehicule.setCylindree(input.getCylindree());
        vehicule.setNombrePlaces(input.getNombrePlaces());
        vehicule.setSousClasse(input.getSousClasse());
        vehicule.setPtc(input.getPtc());
        vehicule.setDatePremiereCirculation(input.getDatePremiereCirculation());
        vehicule.setDateExpirationCarteGrise(input.getDateExpirationCarteGrise());
        vehicule.setDateEffet(contrat.getDateEffet());
        vehicule.setDateEcheance(contrat.getDateEcheance());
        vehicule.setCrm(contrat.getTypeContrat() == TypeContrat.FLOTTE && Boolean.TRUE.equals(contrat.getCrmPartage())
                ? contrat.getCrmPartageValeur() : input.getCrm());
        vehicule.setNumeroAttestation(input.getNumeroAttestation());
        vehicule.setRemorque(input.getRemorque() == null ? false : input.getRemorque());
        vehicule.setNumeroRemorque(Boolean.TRUE.equals(input.getRemorque()) ? blankToNull(input.getNumeroRemorque()) : null);
        vehicule.setMarqueRemorque(Boolean.TRUE.equals(input.getRemorque())
                ? resolveMarque(input.getMarqueRemorqueId(), input.getMarqueRemorqueLibelle(), true)
                : null);
        vehicule.setCoefficientProrata(input.getCoefficientProrata());
        vehicule.setValeurVenale(input.getValeurVenale());
        vehicule.setValeurNeuf(input.getValeurNeuf());
        vehicule.setValeurGlace(input.getValeurGlace());
        vehicule.setOrganismeCredit(Boolean.TRUE.equals(input.getOrganismeCredit()));
        vehicule.setNomOrganismeCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? blankToNull(input.getNomOrganismeCredit()) : null);
        vehicule.setMontantCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? input.getMontantCredit() : null);
        vehicule.setDateFinCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? input.getDateFinCredit() : null);
    }

    private void validateDraftRemorqueInput(CreateContratRequest.RemorqueInput input) {
        if (input == null) {
            throw new BadRequestException("Informations remorque obligatoires");
        }
        if (input.getUsageId() == null) {
            throw new BadRequestException("Usage remorque obligatoire");
        }
    }

    private void applyRemorqueInput(Contrat contrat, Remorque remorque, CreateContratRequest.RemorqueInput input) {
        Usage usage = input.getUsageId() == null ? contrat.getUsage() : usageRepository.findById(input.getUsageId())
                .orElseThrow(() -> new ResourceNotFoundException("Usage", input.getUsageId()));
        validateUsageForClientCategory(contrat, usage);
        Marque marque = resolveMarque(input.getMarqueId(), input.getMarqueLibelle(), true);
        remorque.setUsage(usage);
        remorque.setMarque(marque);
        remorque.setImmatriculation(input.getImmatriculation());
        remorque.setPtc(input.getPtc());
        remorque.setDateMiseEnCirculation(input.getDateMiseEnCirculation());
        remorque.setDateEffet(contrat.getDateEffet());
        remorque.setDateEcheance(contrat.getDateEcheance());
        remorque.setCrm(input.getCrm());
        remorque.setNumeroAttestation(input.getNumeroAttestation());
        remorque.setCoefficientProrata(input.getCoefficientProrata());
        remorque.setValeurAssuree(input.getValeurAssuree());
    }

    private void saveClientLinks(
            Contrat contrat,
            List<CreateContratRequest.ClientInput> inputs,
            Long agenceId,
            Map<String, Client> existingClients,
            boolean finalMode
    ) {
        Map<RoleClientContrat, Client> resolvedByRole = new HashMap<>();
        Map<ClientRoleKey, ClientRoleSelection> selections = new LinkedHashMap<>();
        List<CreateContratRequest.ClientInput> aliasInputs = new ArrayList<>();
        for (CreateContratRequest.ClientInput input : inputs == null ? List.<CreateContratRequest.ClientInput>of() : inputs) {
            if (input.getRole() == null) {
                if (finalMode) {
                    throw new BadRequestException("Le role client est obligatoire");
                }
                continue;
            }
            if (input.getSameAsRole() != null) {
                aliasInputs.add(input);
                continue;
            }
            if (!finalMode && !hasDraftClientData(input)) {
                continue;
            }
            Client client = resolveClientForDraft(agenceId, input, existingClients, finalMode);
            if (client == null) {
                continue;
            }
            if (finalMode) {
                validateClientProfile(client, input.getRole());
            }
            addClientRoleSelection(selections, input, client);
            resolvedByRole.put(input.getRole(), client);
        }
        for (CreateContratRequest.ClientInput input : aliasInputs) {
            Client client = resolvedByRole.get(input.getSameAsRole());
            if (client == null) {
                client = existingClientForRole(existingClients, input.getSameAsRole());
            }
            if (client == null) {
                if (finalMode) {
                    throw new BadRequestException("Le role " + input.getRole() + " reference un client non resolu: " + input.getSameAsRole());
                }
                continue;
            }
            if (input.getClient() != null) {
                CreateClientRequest aliasRequest = new CreateClientRequest();
                org.springframework.beans.BeanUtils.copyProperties(input.getClient(), aliasRequest);
                // An alias carries role details, not a second category for the same person.
                if (client.getCategorieClient() != null) {
                    aliasRequest.setCategorieClientId(client.getCategorieClient().getId());
                }
                aliasRequest.setTypePieceIdentite(client.getTypePieceIdentite());
                aliasRequest.setClientEtranger(client.getClientEtranger());
                aliasRequest.setCin(client.getCin());
                aliasRequest.setCinValidite(client.getCinValidite());
                aliasRequest.setPassport(client.getPassport());
                aliasRequest.setPassportValidite(client.getPassportValidite());
                aliasRequest.setCarteResidence(client.getCarteResidence());
                aliasRequest.setCarteResidenceValidite(client.getCarteResidenceValidite());
                aliasRequest.setPaysResidence(client.getPaysResidence());
                aliasRequest.setVilleId(client.getVille() == null ? null : client.getVille().getId());
                aliasRequest.setVilleEtrangere(client.getVilleEtrangere());
                aliasRequest.setAdresse(client.getAdresse());
                client = clientService.updateEntity(agenceId, client.getId(), aliasRequest);
            }
            if (finalMode) {
                validateClientProfile(client, input.getRole());
            }
            addClientRoleSelection(selections, input, client);
            resolvedByRole.put(input.getRole(), client);
        }
        for (ClientRoleSelection selection : selections.values()) {
            applyClientGroupAssignment(agenceId, selection.input(), selection.client(), contrat.getDateEffet());
        }
        reconcileClientLinks(contrat, selections);
    }

    private void addClientRoleSelection(Map<ClientRoleKey, ClientRoleSelection> selections,
            CreateContratRequest.ClientInput input, Client client) {
        var key = new ClientRoleKey(client.getId(), input.getRole());
        if (selections.putIfAbsent(key, new ClientRoleSelection(input, client)) != null) {
            throw new BadRequestException("Ce client est renseigné plusieurs fois pour le rôle " + input.getRole() + ".");
        }
    }

    private void reconcileClientLinks(Contrat contrat, Map<ClientRoleKey, ClientRoleSelection> selections) {
        contrat.getClients().removeIf(link -> {
            var selection = selections.remove(new ClientRoleKey(link.getClient().getId(), link.getRole()));
            if (selection == null) {
                return true;
            }
            link.setPrincipalPourRole(selection.input().isPrincipalPourRole());
            return false;
        });
        for (ClientRoleSelection selection : selections.values()) {
            ContratClient link = contratClientRepository.save(ContratClient.builder()
                    .contrat(contrat)
                    .client(selection.client())
                    .role(selection.input().getRole())
                    .principalPourRole(selection.input().isPrincipalPourRole())
                    .build());
            contrat.getClients().add(link);
        }
    }

    private record ClientRoleKey(Long clientId, RoleClientContrat role) {
    }

    private record ClientRoleSelection(CreateContratRequest.ClientInput input, Client client) {
    }

    private void validateClientProfile(Client client, com.assurance.enums.RoleClientContrat role) {
        CreateClientRequest profile = ClientProfilePolicy.profile(client);
        ClientProfilePolicy.validateIdentity(profile);
        if (role != com.assurance.enums.RoleClientContrat.CONDUCTEUR) {
            ClientProfilePolicy.validateResidence(profile);
        }
    }

    private void applyClientGroupAssignment(
            Long agenceId,
            CreateContratRequest.ClientInput input,
            Client client,
            LocalDate dateEffetContrat
    ) {
        if (Boolean.TRUE.equals(input.getRetirerGroupesActifs())) {
            if (input.getGroupeClientId() != null) {
                throw new BadRequestException("Le retrait des groupes ne peut pas etre combine avec un rattachement");
            }
            groupeClientService.endActiveMemberships(agenceId, client.getId());
            return;
        }
        if (input.getGroupeClientId() == null) {
            return;
        }
        groupeClientService.assign(
                agenceId,
                client.getId(),
                input.getGroupeClientId(),
                input.getRelationGroupe(),
                true,
                dateEffetContrat == null ? LocalDate.now() : dateEffetContrat
        );
    }

    private void applyContractBilling(Contrat contrat, CreateContratRequest request, boolean finalMode) {
        resolveContractBilling(contrat, request, finalMode);
        contratRepository.save(contrat);
    }

    private void resolveContractBilling(Contrat contrat, CreateContratRequest request, boolean finalMode) {
        Client souscripteur = contrat.getClients().stream()
                .filter(link -> link.getRole() == com.assurance.enums.RoleClientContrat.SOUSCRIPTEUR)
                .map(ContratClient::getClient)
                .findFirst()
                .orElse(null);
        if (souscripteur == null) {
            if (finalMode && (request.getTypePayeurPrime() != null || request.getPayeurPrimeClientId() != null)) {
                throw new BadRequestException("Le souscripteur doit etre enregistre avant le payeur");
            }
            return;
        }

        if (contrat.getTypeContrat() == TypeContrat.CONVENTION
                && "facture".equalsIgnoreCase(contrat.getModeReglement())) {
            contrat.setTypePayeurPrime(TypePayeurPrime.SOUSCRIPTEUR);
            contrat.setPayeurPrime(souscripteur);
            contrat.setGroupeFacturation(null);
            contrat.setModeFacturation(ModeFacturationContrat.DIRECTE);
            return;
        }

        TypePayeurPrime typePayeur = request.getTypePayeurPrime() == null
                ? TypePayeurPrime.SOUSCRIPTEUR
                : request.getTypePayeurPrime();
        LocalDate billingDate = firstNonNull(request.getDateEffet(), contrat.getDateEffet(), LocalDate.now());
        ClientResponse.GroupeView groupeSouscripteur = groupeClientService.activePrincipalMembership(
                contrat.getAgence().getId(),
                souscripteur.getId(),
                billingDate
        );
        Long groupeId = request.getGroupeFacturationId() != null
                ? request.getGroupeFacturationId()
                : groupeSouscripteur == null ? null : groupeSouscripteur.getId();
        GroupeClient groupe = groupeId == null
                ? null
                : groupeClientService.requireGroupe(contrat.getAgence().getId(), groupeId);
        if (groupe != null && !groupeClientService.isActiveMember(
                contrat.getAgence().getId(),
                groupe.getId(),
                souscripteur.getId(),
                billingDate
        )) {
            throw new BadRequestException("Le souscripteur n'appartient pas au groupe de facturation");
        }

        Client payeur;
        switch (typePayeur) {
            case SOUSCRIPTEUR -> payeur = souscripteur;
            case TRESORERIE_GROUPE -> {
                if (groupe == null || groupe.getClientTresorerie() == null) {
                    throw new BadRequestException("La tresorerie du groupe doit etre configuree");
                }
                payeur = groupe.getClientTresorerie();
            }
            case MEMBRE_GROUPE -> {
                if (groupe == null || request.getPayeurPrimeClientId() == null) {
                    throw new BadRequestException("Le groupe et le membre payeur sont obligatoires");
                }
                payeur = requireBillingClient(contrat, request.getPayeurPrimeClientId());
                if (!groupeClientService.isActiveMember(
                        contrat.getAgence().getId(),
                        groupe.getId(),
                        payeur.getId(),
                        billingDate
                )) {
                    throw new BadRequestException("Le payeur selectionne n'appartient pas au groupe");
                }
            }
            case TIERS_MANDATE -> {
                if (request.getPayeurPrimeClientId() == null) {
                    throw new BadRequestException("Le payeur est obligatoire");
                }
                payeur = requireBillingClient(contrat, request.getPayeurPrimeClientId());
            }
            default -> throw new BadRequestException("Type de payeur non supporte");
        }

        ModeFacturationContrat modeFacturation = request.getModeFacturation();
        if (modeFacturation == null) {
            modeFacturation = groupe != null && Boolean.TRUE.equals(groupe.getFacturationConsolideeDefaut())
                    ? ModeFacturationContrat.CONSOLIDEE_GROUPE
                    : ModeFacturationContrat.DIRECTE;
        }
        if (typePayeur == TypePayeurPrime.TRESORERIE_GROUPE) {
            modeFacturation = ModeFacturationContrat.CONSOLIDEE_GROUPE;
        }
        if (modeFacturation == ModeFacturationContrat.CONSOLIDEE_GROUPE && groupe == null) {
            throw new BadRequestException("Un groupe est obligatoire pour la facturation consolidee");
        }

        contrat.setTypePayeurPrime(typePayeur);
        contrat.setPayeurPrime(payeur);
        contrat.setGroupeFacturation(groupe);
        contrat.setModeFacturation(modeFacturation);
    }

    private Client requireBillingClient(Contrat contrat, Long clientId) {
        return clientRepository.findByAgenceIdAndId(contrat.getAgence().getId(), clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client payeur", clientId));
    }

    private void buildPreviewClientLinks(Contrat contrat, List<CreateContratRequest.ClientInput> inputs, Long agenceId) {
        Map<com.assurance.enums.RoleClientContrat, Client> resolvedByRole = new HashMap<>();
        List<CreateContratRequest.ClientInput> aliasInputs = new ArrayList<>();
        for (CreateContratRequest.ClientInput input : inputs == null ? List.<CreateContratRequest.ClientInput>of() : inputs) {
            if (input.getRole() == null) {
                continue;
            }
            if (input.getSameAsRole() != null) {
                aliasInputs.add(input);
                continue;
            }
            Client client = resolveClientForPreview(agenceId, input);
            if (client == null) {
                continue;
            }
            addPreviewClientLink(contrat, input, client);
            resolvedByRole.put(input.getRole(), client);
        }
        for (CreateContratRequest.ClientInput input : aliasInputs) {
            Client client = resolvedByRole.get(input.getSameAsRole());
            if (client == null) {
                continue;
            }
            if (client.getCategorieClient() == null) {
                applySubmittedClientCategory(client, input);
            }
            addPreviewClientLink(contrat, input, client);
            resolvedByRole.put(input.getRole(), client);
        }
    }

    private void addPreviewClientLink(Contrat contrat, CreateContratRequest.ClientInput input, Client client) {
        contrat.getClients().add(ContratClient.builder()
                .contrat(contrat)
                .client(client)
                .role(input.getRole())
                .principalPourRole(input.isPrincipalPourRole())
                .build());
    }

    private Client resolveClientForDraft(
            Long agenceId,
            CreateContratRequest.ClientInput input,
            Map<String, Client> existingClients,
            boolean finalMode
    ) {
        if (input.getRole() == null) {
            if (finalMode) {
                throw new BadRequestException("Le role client est obligatoire");
            }
            return null;
        }
        if (input.getClientId() != null) {
            Client client = clientRepository.findByAgenceIdAndId(agenceId, input.getClientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
            if (input.getClient() != null && input.getClient().getTypeClient() != null) {
                if (input.getClient().getTypeClient() != client.getTypeClient()) {
                    throw new BadRequestException("Le type d'un client existant ne peut pas etre modifie");
                }
                CreateClientRequest profile = new CreateClientRequest();
                org.springframework.beans.BeanUtils.copyProperties(input.getClient(), profile);
                if (profile.getCategorieClientId() == null && client.getCategorieClient() != null) {
                    profile.setCategorieClientId(client.getCategorieClient().getId());
                }
                return clientService.updateEntity(agenceId, client.getId(), profile);
            }
            applySubmittedClientCategory(client, input);
            return client;
        }
        if (input.getClient() == null) {
            if (finalMode) {
                throw new BadRequestException("Le role " + input.getRole() + " doit renseigner clientId ou client");
            }
            return null;
        }
        Client existing = existingClients.get(clientDraftKey(input.getRole(), input.isPrincipalPourRole()));
        if (existing != null) {
            return clientService.updateEntity(agenceId, existing.getId(), input.getClient());
        }
        return clientService.createEntity(agenceId, input.getClient());
    }

    private String clientDraftKey(com.assurance.enums.RoleClientContrat role, boolean principal) {
        return role.name() + ":" + principal;
    }

    private boolean hasDraftClientData(CreateContratRequest.ClientInput input) {
        if (input.getClientId() != null || input.getClient() == null) {
            return input.getClientId() != null;
        }
        CreateClientRequest client = input.getClient();
        return hasText(client.getCodeClient())
                || hasText(client.getCin())
                || hasText(client.getPassport())
                || hasText(client.getCarteResidence())
                || hasText(client.getRc())
                || hasText(client.getNom())
                || hasText(client.getPrenom())
                || hasText(client.getRaisonSociale())
                || hasText(client.getTelephone())
                || hasText(client.getEmail())
                || hasText(client.getAdresse())
                || (client.getTelephones() != null && client.getTelephones().stream()
                        .anyMatch(telephone -> hasText(telephone.getNumero())));
    }

    private Client existingClientForRole(Map<String, Client> existingClients, com.assurance.enums.RoleClientContrat role) {
        Client principal = existingClients.get(clientDraftKey(role, true));
        if (principal != null) {
            return principal;
        }
        return existingClients.get(clientDraftKey(role, false));
    }

    private List<ContratGarantie> replaceFinalGaranties(
            Contrat contrat,
            CreateContratRequest request,
            List<Vehicule> vehiculesCrees,
            List<Remorque> remorquesCreees
    ) {
        return replaceFinalGaranties(contrat, request, vehiculesCrees, remorquesCreees, List.of());
    }

    private List<ContratGarantie> replaceFinalGaranties(
            Contrat contrat,
            CreateContratRequest request,
            List<Vehicule> vehiculesCrees,
            List<Remorque> remorquesCreees,
            List<ContratGarantie> preserved
    ) {
        Contrat pricingContext = garantiePricingContext(contrat, request);
        List<ContratGarantie> garantiesCreees = new ArrayList<>();
        Map<String, Garantie> exclusions = new LinkedHashMap<>();
        for (CreateContratRequest.GarantieInput input : orderGarantieInputsByPrimeDependency(contrat, request.getGaranties())) {
            Garantie garantie = requireGuaranteeForContract(contrat, input.getGarantieId());
            Client client = input.getClientId() == null ? null :
                    clientRepository.findByAgenceIdAndId(request.getAgenceId(), input.getClientId())
                            .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
            Vehicule vehicule = input.getVehiculeIndex() == null ? null : resolveVehicule(vehiculesCrees, input.getVehiculeIndex(), "Garantie");
            Remorque remorque = input.getRemorqueIndex() == null ? null : resolveRemorque(remorquesCreees, input.getRemorqueIndex(), "Garantie");
            ContratGarantie existing = preservedGarantie(preserved, garantie, vehicule, remorque, client);
            Contrat linePricing = existing == null ? pricingContext : primeEntryContext(pricingContext, true);
            Usage usageCible = resolveUsageCible(contrat, vehicule, remorque);
            LigneGrilleTarifaire ligneGrilleTarifaire = resolveLigneGrilleTarifaire(contrat, garantie, input, usageCible, vehicule, remorque);
            ModeTarificationGarantie modeSelectionne = resolveModeSelectionne(garantie, ligneGrilleTarifaire, input);
            SourceValeurGarantie sourceValeurSelectionnee = resolveSourceValeurSelectionnee(linePricing, garantie, input, modeSelectionne, remorque);
            FormuleGarantiePersonne formuleGarantiePersonne = resolveFormuleGarantiePersonne(input.getFormuleGarantiePersonneId(), contrat, garantie, usageCible);
            GarantieMontants montants = resolveGarantieMontants(linePricing, input, garantie, ligneGrilleTarifaire, vehicule, remorque, client, usageCible, modeSelectionne, sourceValeurSelectionnee, formuleGarantiePersonne, garantiesCreees);
            validateGarantieTarget(garantie, vehicule, remorque, client);
            registerGarantieExclusion(exclusions, garantie, vehicule, remorque, client);
            validateGarantieConfiguration(existing != null && existing.getPrime() == null
                    ? primeEntryContext(linePricing, false) : linePricing,
                    garantie, input, modeSelectionne, sourceValeurSelectionnee, formuleGarantiePersonne, ligneGrilleTarifaire, montants, remorque);
            validateLigneGrilleTarifaire(contrat, garantie, ligneGrilleTarifaire, modeSelectionne, usageCible, vehicule);
            ContratGarantie contratGarantie = saveContratGarantie(
                    contrat,
                    garantie,
                    vehicule,
                    remorque,
                    client,
                    ligneGrilleTarifaire,
                    modeSelectionne,
                    sourceValeurSelectionnee,
                    formuleGarantiePersonne,
                    montants
            );
            garantiesCreees.add(contratGarantie);
            contrat.getGaranties().add(contratGarantie);
        }
        return garantiesCreees;
    }

    private List<ContratGarantie> replaceRawDraftGaranties(
            Contrat contrat,
            CreateContratRequest request,
            List<Vehicule> vehiculesCrees,
            List<Remorque> remorquesCreees
    ) {
        List<ContratGarantie> garantiesCreees = new ArrayList<>();
        Map<String, Garantie> exclusions = new LinkedHashMap<>();
        for (CreateContratRequest.GarantieInput input : GarantieInputs.unique(request.getGaranties(), objectMapper)) {
            if (input.getGarantieId() == null) {
                continue;
            }
            Garantie garantie = requireGuaranteeForContract(contrat, input.getGarantieId());
            Client client = input.getClientId() == null ? null :
                    clientRepository.findByAgenceIdAndId(request.getAgenceId(), input.getClientId())
                            .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
            Vehicule vehicule = input.getVehiculeIndex() == null ? null : resolveVehicule(vehiculesCrees, input.getVehiculeIndex(), "Garantie");
            Remorque remorque = input.getRemorqueIndex() == null ? null : resolveRemorque(remorquesCreees, input.getRemorqueIndex(), "Garantie");
            LigneGrilleTarifaire ligne = input.getLigneGrilleTarifaireId() == null ? null :
                    requireAccessibleLigneGrilleTarifaire(request.getAgenceId(), input.getLigneGrilleTarifaireId());
            FormuleGarantiePersonne formule = input.getFormuleGarantiePersonneId() == null ? null :
                    formuleGarantiePersonneRepository.findById(input.getFormuleGarantiePersonneId())
                            .orElseThrow(() -> new ResourceNotFoundException("FormuleGarantiePersonne", input.getFormuleGarantiePersonneId()));
            ModeTarificationGarantie mode = parseMode(input.getModeSelectionne());
            SourceValeurGarantie source = parseSource(input.getSourceValeurSelectionnee());
            validateGarantieTarget(garantie, vehicule, remorque, client);
            registerGarantieExclusion(exclusions, garantie, vehicule, remorque, client);
            ContratGarantie contratGarantie = contratGarantieRepository.save(ContratGarantie.builder()
                    .contrat(contrat)
                    .garantie(garantie)
                    .vehicule(vehicule)
                    .remorque(remorque)
                    .client(client)
                    .ligneGrilleTarifaire(ligne)
                    .modeSelectionne(mode)
                    .sourceValeurSelectionnee(source)
                    .formuleGarantiePersonne(formule)
                    .valeurVenale(input.getValeurVenale())
                    .valeurNeuf(input.getValeurNeuf())
                    .valeurGlace(input.getValeurGlace())
                    .formule(input.getFormule())
                    .montantDeces(input.getMontantDeces())
                    .montantInvalidite(input.getMontantInvalidite())
                    .montantFraisMedicaux(input.getMontantFraisMedicaux())
                    .montantFraisHospitalisation(input.getMontantFraisHospitalisation())
                    .montantFraisFuneraires(input.getMontantFraisFuneraires())
                    .montantFraisChirurgie(input.getMontantFraisChirurgie())
                    .accessoire(input.getAccessoire())
                    .capital(firstNonNull(input.getCapital(), input.getValeurAssuree()))
                    .taux(input.getTaux())
                    .prime(input.getPrime())
                    .tauxFranchise(input.getTauxFranchise())
                    .franchiseMinimale(input.getFranchiseMinimale())
                    .build());
            garantiesCreees.add(contratGarantie);
            contrat.getGaranties().add(contratGarantie);
        }
        return garantiesCreees;
    }

    private ContratGarantie saveCalculatedDraftGarantieForTarget(
            Contrat contrat,
            CreateContratRequest.GarantieInput input,
            Vehicule vehicule,
            Remorque remorque
    ) {
        return contratGarantieRepository.save(buildCalculatedDraftGarantieForTarget(
                contrat,
                input,
                vehicule,
                remorque,
                contrat.getGaranties()
        ));
    }

    private ContratGarantie buildCalculatedDraftGarantieForTarget(
            Contrat contrat,
            CreateContratRequest.GarantieInput input,
            Vehicule vehicule,
            Remorque remorque,
            List<ContratGarantie> garantiesCalculees
    ) {
        Garantie garantie = requireGuaranteeForContract(contrat, input.getGarantieId());
        Client client = input.getClientId() == null ? null :
                clientRepository.findByAgenceIdAndId(contrat.getAgence().getId(), input.getClientId())
                        .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
        Usage usageCible = resolveUsageCible(contrat, vehicule, remorque);
        LigneGrilleTarifaire ligneGrilleTarifaire = resolveLigneGrilleTarifaire(contrat, garantie, input, usageCible, vehicule, remorque);
        ModeTarificationGarantie modeSelectionne = resolveModeSelectionne(garantie, ligneGrilleTarifaire, input);
        SourceValeurGarantie sourceValeurSelectionnee = resolveSourceValeurSelectionnee(contrat, garantie, input, modeSelectionne, remorque);
        FormuleGarantiePersonne formuleGarantiePersonne = resolveFormuleGarantiePersonne(input.getFormuleGarantiePersonneId(), contrat, garantie, usageCible);
        GarantieMontants montants = resolveGarantieMontants(contrat, input, garantie, ligneGrilleTarifaire, vehicule, remorque, client, usageCible, modeSelectionne, sourceValeurSelectionnee, formuleGarantiePersonne, garantiesCalculees);
        validateGarantieTarget(garantie, vehicule, remorque, client);
        validateGarantieConfiguration(contrat, garantie, input, modeSelectionne, sourceValeurSelectionnee, formuleGarantiePersonne, ligneGrilleTarifaire, montants, remorque);
        validateLigneGrilleTarifaire(contrat, garantie, ligneGrilleTarifaire, modeSelectionne, usageCible, vehicule);
        return buildContratGarantie(
                contrat,
                garantie,
                vehicule,
                remorque,
                client,
                ligneGrilleTarifaire,
                modeSelectionne,
                sourceValeurSelectionnee,
                formuleGarantiePersonne,
                montants
        );
    }

    private ContratGarantie saveContratGarantie(
            Contrat contrat,
            Garantie garantie,
            Vehicule vehicule,
            Remorque remorque,
            Client client,
            LigneGrilleTarifaire ligneGrilleTarifaire,
            ModeTarificationGarantie modeSelectionne,
            SourceValeurGarantie sourceValeurSelectionnee,
            FormuleGarantiePersonne formuleGarantiePersonne,
            GarantieMontants montants
    ) {
        return contratGarantieRepository.save(buildContratGarantie(
                contrat,
                garantie,
                vehicule,
                remorque,
                client,
                ligneGrilleTarifaire,
                modeSelectionne,
                sourceValeurSelectionnee,
                formuleGarantiePersonne,
                montants
        ));
    }

    private ContratGarantie buildContratGarantie(
            Contrat contrat,
            Garantie garantie,
            Vehicule vehicule,
            Remorque remorque,
            Client client,
            LigneGrilleTarifaire ligneGrilleTarifaire,
            ModeTarificationGarantie modeSelectionne,
            SourceValeurGarantie sourceValeurSelectionnee,
            FormuleGarantiePersonne formuleGarantiePersonne,
            GarantieMontants montants
    ) {
        return ContratGarantie.builder()
                .contrat(contrat)
                .garantie(garantie)
                .vehicule(vehicule)
                .remorque(remorque)
                .client(client)
                .ligneGrilleTarifaire(ligneGrilleTarifaire)
                .modeSelectionne(modeSelectionne)
                .sourceValeurSelectionnee(sourceValeurSelectionnee)
                .formuleGarantiePersonne(formuleGarantiePersonne)
                .valeurVenale(montants.valeurVenale())
                .valeurNeuf(montants.valeurNeuf())
                .valeurGlace(montants.valeurGlace())
                .formule(montants.formule())
                .montantDeces(montants.montantDeces())
                .montantInvalidite(montants.montantInvalidite())
                .montantFraisMedicaux(montants.montantFraisMedicaux())
                .montantFraisHospitalisation(montants.montantFraisHospitalisation())
                .montantFraisFuneraires(montants.montantFraisFuneraires())
                .montantFraisChirurgie(montants.montantFraisChirurgie())
                .accessoire(montants.accessoire())
                .capital(montants.capital())
                .taux(montants.taux())
                .prime(montants.prime())
                .tauxFranchise(montants.tauxFranchise())
                .franchiseMinimale(montants.franchiseMinimale())
                .build();
    }

    @Transactional
    public ContratResponse convertirProspection(Long agenceId, Long contratId, ConvertirProspectionRequest request) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> convertProspectionRecord(contrat, request), result ->
                ContractActivity.command(before, result, ActivityAction.VALIDATED,
                        "Devis converti en contrat", "QUOTE_CONVERSION"));
    }

    private ContratResponse convertProspectionRecord(Contrat contrat, ConvertirProspectionRequest request) {
        if (!Boolean.TRUE.equals(contrat.getProspection())) {
            throw new BadRequestException("Ce devis est deja converti en contrat");
        }
        if (contrat.getTypeContrat() != TypeContrat.FLOTTE) {
            throw new BadRequestException("La prospection est disponible uniquement pour les flottes");
        }
        if (contrat.getCompagnieAssurance() == null) {
            throw new BadRequestException("La compagnie est obligatoire pour convertir le devis");
        }
        if (contrat.getDateEffet() == null || contrat.getDateEcheance() == null) {
            throw new BadRequestException("Les dates du contrat sont obligatoires pour convertir le devis");
        }
        if ((contrat.getVehicules() == null || contrat.getVehicules().isEmpty())
                && (contrat.getRemorques() == null || contrat.getRemorques().isEmpty())) {
            throw new BadRequestException("Au moins un vehicule ou une remorque est obligatoire pour convertir le devis");
        }
        if (contrat.getGaranties() == null || contrat.getGaranties().isEmpty()) {
            throw new BadRequestException("Au moins une garantie est obligatoire pour convertir le devis");
        }
        if (request == null || !hasText(request.getNumeroPolice())) {
            throw new BadRequestException("Numero de police obligatoire pour convertir le devis");
        }
        contrat.setNumeroPolice(blankToNull(request.getNumeroPolice()));
        if (!hasText(contrat.getNumeroDevis())) {
            contrat.setNumeroDevis(nextNumeroDevis(contrat.getAgence(), contrat.getCompagnieAssurance()));
        }
        appliquerAttestationsProspection(contrat, request);
        appliquerReferencesAssistanceProspection(contrat, request);
        if (!hasText(contrat.getNumeroDossier())) {
            contrat.setNumeroDossier(nextNumeroDossier(contrat.getAgence(), contrat.getCompagnieAssurance(), contrat.getDateEffet()));
        }
        contrat.setProspection(false);
        contrat.setBrouillon(false);
        contrat.setStatut(StatutContrat.ACTIVE);
        contrat = contratRepository.save(contrat);
        if (contrat.getMouvements() == null || contrat.getMouvements().isEmpty()) {
            mouvementContratService.creerAffaireNouvelle(
                    contrat,
                    contrat.getVehicules(),
                    contrat.getRemorques(),
                    contrat.getGaranties()
            );
        }
        return toResponse(contrat);
    }

    private void appliquerAttestationsProspection(Contrat contrat, ConvertirProspectionRequest request) {
        Map<Long, String> attestationsVehicules = new HashMap<>();
        Map<Long, String> attestationsRemorques = new HashMap<>();
        if (request != null && request.getVehicules() != null) {
            for (ConvertirProspectionRequest.AttestationVehicule ligne : request.getVehicules()) {
                if (ligne.getVehiculeId() != null) {
                    attestationsVehicules.put(ligne.getVehiculeId(), blankToNull(ligne.getNumeroAttestation()));
                }
            }
        }
        if (request != null && request.getRemorques() != null) {
            for (ConvertirProspectionRequest.AttestationRemorque ligne : request.getRemorques()) {
                if (ligne.getRemorqueId() != null) {
                    attestationsRemorques.put(ligne.getRemorqueId(), blankToNull(ligne.getNumeroAttestation()));
                }
            }
        }

        for (Vehicule vehicule : contrat.getVehicules() == null ? List.<Vehicule>of() : contrat.getVehicules()) {
            String numero = attestationsVehicules.containsKey(vehicule.getId())
                    ? attestationsVehicules.get(vehicule.getId())
                    : blankToNull(vehicule.getNumeroAttestation());
            if (vehiculeConsommeAttestation(vehicule) && !hasText(numero)) {
                throw new BadRequestException("Le numero d'attestation est obligatoire pour le vehicule " + libelleVehicule(vehicule));
            }
            vehicule.setNumeroAttestation(numero);
        }

        for (Remorque remorque : contrat.getRemorques() == null ? List.<Remorque>of() : contrat.getRemorques()) {
            String numero = attestationsRemorques.containsKey(remorque.getId())
                    ? attestationsRemorques.get(remorque.getId())
                    : blankToNull(remorque.getNumeroAttestation());
            if (remorqueConsommeAttestation(remorque) && !hasText(numero)) {
                throw new BadRequestException("Le numero d'attestation est obligatoire pour la remorque " + libelleRemorque(remorque));
            }
            remorque.setNumeroAttestation(numero);
        }
    }

    private void appliquerReferencesAssistanceProspection(Contrat contrat, ConvertirProspectionRequest request) {
        Map<Long, String> references = new HashMap<>();
        if (request != null && request.getAssistances() != null) {
            for (ConvertirProspectionRequest.Assistance ligne : request.getAssistances()) {
                if (ligne.getAssistanceId() != null) {
                    references.put(ligne.getAssistanceId(), blankToNull(ligne.getNumeroContratOuQuittance()));
                }
            }
        }

        for (AssistanceContrat assistance : contrat.getAssistances() == null ? List.<AssistanceContrat>of() : contrat.getAssistances()) {
            if (!Boolean.TRUE.equals(assistance.getActif())) {
                continue;
            }
            String reference = references.containsKey(assistance.getId())
                    ? references.get(assistance.getId())
                    : blankToNull(assistance.getNumeroContratOuQuittance());
            if (!hasText(reference)) {
                throw new BadRequestException("Le numero de contrat/quittance assistance est obligatoire");
            }
            assistance.setNumeroContratOuQuittance(reference);
            assistance.setNumeroPoliceContrat(contrat.getNumeroPolice());
            assistanceContratRepository.save(assistance);
        }
    }

    private boolean vehiculeConsommeAttestation(Vehicule vehicule) {
        return vehicule != null && vehicule.getUsage() != null && Boolean.TRUE.equals(vehicule.getUsage().getConsommeAttestation());
    }

    private boolean remorqueConsommeAttestation(Remorque remorque) {
        return remorque != null && remorque.getUsage() != null && Boolean.TRUE.equals(remorque.getUsage().getConsommeAttestation());
    }

    private String libelleVehicule(Vehicule vehicule) {
        if (vehicule == null) {
            return "";
        }
        return hasText(vehicule.getImmatriculation()) ? vehicule.getImmatriculation() : "#" + vehicule.getId();
    }

    private String libelleRemorque(Remorque remorque) {
        if (remorque == null) {
            return "";
        }
        return hasText(remorque.getImmatriculation()) ? remorque.getImmatriculation() : "#" + remorque.getId();
    }

    @Transactional
    public ContratResponse get(Long agenceId, Long contratId) {
        return get(agenceId, contratId, null);
    }

    @Transactional
    public ContratResponse get(Long agenceId, Long contratId, Long mouvementId) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        return toResponse(ensureNumeroDossier(ensureNumeroDevis(contrat)), true, mouvementId);
    }

    @Transactional
    public ContratResponse getAvenantContext(Long agenceId, Long contratId) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        return toResponse(ensureNumeroDossier(ensureNumeroDevis(contrat)), false, null, false, false);
    }

    @Transactional(readOnly = true)
    public AvenantDetailResponse getAvenantDetail(Long agenceId, Long contratId, Long mouvementId) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        MouvementContrat mouvement = requireAvenantMovement(agenceId, contrat, mouvementId);
        return AvenantDetailResponse.builder()
                .contratId(contrat.getId())
                .mouvement(toMouvementView(mouvement, 1))
                .donneesEnregistrees(toAvenantRequest(mouvement))
                .impactFinancier(buildSavedQuittanceMouvement(contrat, mouvementId))
                .build();
    }

    private MouvementContrat requireAvenantMovement(Long agenceId, Contrat contrat, Long mouvementId) {
        MouvementContrat mouvement = mouvementContratRepository.findByContratIdAndId(contrat.getId(), mouvementId)
                .orElseThrow(() -> new ResourceNotFoundException("MouvementContrat", mouvementId));
        if (mouvement.getAgence() == null || !agenceId.equals(mouvement.getAgence().getId())) {
            throw new ResourceNotFoundException("MouvementContrat", mouvementId);
        }
        if (mouvement.getTypeMouvement() == null
                || mouvement.getTypeMouvement().getCategorie() != CategorieMouvementContrat.AVENANT) {
            throw new BadRequestException("Le mouvement demande n'est pas un avenant");
        }
        return mouvement;
    }

    @Transactional(readOnly = true)
    public AvenantRequest getAvenantRectification(Long agenceId, Long contratId, Long mouvementId) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        MouvementContrat mouvement = resolveRectifiableMovement(agenceId, contrat, mouvementId);
        return toAvenantRequest(mouvement);
    }

    @Transactional
    public QuittanceResponse rectifierAvenant(
            Long agenceId,
            Long contratId,
            Long mouvementId,
            AvenantRequest request
    ) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        MouvementContrat mouvement = resolveRectifiableMovement(agenceId, contrat, mouvementId);
        ContratResponse before = toResponse(contrat);
        AvenantDetailResponse previous = getAvenantDetail(agenceId, contratId, mouvementId);
        Map<String, String> previousValues = amendmentActivity.snapshot(previous.getDonneesEnregistrees(), contrat);
        return businessActivityRecorder.perform(() -> rectifyAmendmentRecord(agenceId, contrat, mouvement, request), result ->
                amendmentCommand(contrat, before, result, ActivityAction.REPLACED,
                        "Avenant rectifie", "AMENDMENT_RECTIFICATION", previous, previousValues));
    }

    private QuittanceResponse rectifyAmendmentRecord(Long agenceId, Contrat contrat,
            MouvementContrat mouvement, AvenantRequest request) {
        Long mouvementId = mouvement.getId();
        String originalCode = mouvement.getTypeMouvement().getCode();
        if (request == null || !originalCode.equalsIgnoreCase(request.getCodeTypeMouvement())) {
            throw new BadRequestException("Le type de l'avenant rectifie ne peut pas etre modifie");
        }
        if (pieceJointeRepository.countByMouvementContratId(mouvementId) > 0
                || pieceJointeRepository.countDocumentUsagesByMouvementId(mouvementId) > 0) {
            throw new BadRequestException("Cet avenant contient des pieces jointes. Retirez-les avant la rectification.");
        }
        if (carteVerteRepository.countByMouvementContratIdAndActifTrue(mouvementId) > 0) {
            throw new BadRequestException("Cet avenant contient une carte verte. Retirez-la avant la rectification.");
        }
        if (quittanceRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvementId).stream()
                .anyMatch(quittance -> Boolean.TRUE.equals(quittance.getPayee()))) {
            throw new BadRequestException("Une quittance de cet avenant est payee. Utilisez un mouvement comptable de correction.");
        }
        if (ligneDocumentClientRepository.countByMouvementContratId(mouvementId) > 0) {
            throw new BadRequestException("Une quittance de cet avenant est deja liee a un document client et ne peut pas etre rectifiee.");
        }
        if (isModificationGarantiesAvenant(request)
                && mouvementGarantieRepository.findByMouvementContratId(mouvementId).stream()
                .noneMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.AVANT)) {
            throw new BadRequestException("Cet ancien avenant ne contient pas l'etat garanties avant modification et ne peut pas etre rectifie automatiquement.");
        }
        if ("CHV_M".equalsIgnoreCase(originalCode)) {
            boolean hasVehiculeBefore = mouvementVehiculeRepository.findByMouvementContratId(mouvementId).stream()
                    .anyMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.AVANT);
            boolean hasGarantiesBefore = mouvementGarantieRepository.findByMouvementContratId(mouvementId).stream()
                    .anyMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.AVANT);
            if (!hasVehiculeBefore || !hasGarantiesBefore) {
                throw new BadRequestException("Cet ancien changement de vehicule ne contient pas les snapshots AVANT requis pour la rectification.");
            }
        }
        assertTargetIdentitySnapshots(mouvement);

        libererStockMouvement(contrat, mouvement);
        desactiverDependancesMouvement(mouvementId);
        rollbackCurrentStateForMovementDeletion(mouvement);
        mouvement.setStatut(StatutMouvementContrat.ANNULE);
        mouvement.setNotes(appendNote(mouvement.getNotes(), "Rectifie le " + LocalDate.now()));
        mouvementContratRepository.save(mouvement);
        refreshContratStatusAfterMovementDeletion(contrat);

        request.setNumeroMouvement(null);
        request.setNotes(appendNote(request.getNotes(), "Rectification du mouvement " + mouvement.getNumeroMouvement()));
        return createAmendmentRecord(agenceId, contrat.getId(), request);
    }

    private MouvementContrat resolveRectifiableMovement(Long agenceId, Contrat contrat, Long mouvementId) {
        MouvementContrat mouvement = mouvementContratRepository.findByContratIdAndId(contrat.getId(), mouvementId)
                .orElseThrow(() -> new ResourceNotFoundException("MouvementContrat", mouvementId));
        if (mouvement.getAgence() == null || !agenceId.equals(mouvement.getAgence().getId())) {
            throw new ResourceNotFoundException("MouvementContrat", mouvementId);
        }
        List<MouvementContrat> actifs = mouvementsActifsChronologiquesDesc(contrat);
        if (actifs.isEmpty() || !mouvementId.equals(actifs.get(0).getId())) {
            throw new BadRequestException("Seul le dernier avenant valide peut etre rectifie");
        }
        if (mouvement.getStatut() != StatutMouvementContrat.VALIDE
                || mouvement.getTypeMouvement() == null
                || mouvement.getTypeMouvement().getCategorie() == CategorieMouvementContrat.AFFAIRE_NOUVELLE
                || Boolean.TRUE.equals(mouvement.getTypeMouvement().getClotureContrat())) {
            throw new BadRequestException("Ce mouvement ne peut pas etre rectifie");
        }
        return mouvement;
    }

    private AvenantRequest toAvenantRequest(MouvementContrat mouvement) {
        AvenantRequest request = new AvenantRequest();
        request.setCodeTypeMouvement(mouvement.getTypeMouvement().getCode());
        request.setDateEffet(mouvement.getDateEffet());
        request.setDateEcheance(mouvement.getDateEcheance());
        request.setNotes(mouvement.getNotes());
        request.setLibelleReleve(mouvement.getLibelleReleve());
        request.setModeReglement(mouvement.getModeReglementConvention());
        request.setSaisiePrimeNette(mouvement.getSaisiePrimeNette() != null
                ? mouvement.getSaisiePrimeNette() : mouvement.getContrat().getSaisiePrimeNette());
        if (mouvement.getContrat().getTypeContrat() == TypeContrat.PARTICULIER
                && isModificationGarantiesAvenant(request)) {
            quittanceRepository.findFirstByMouvementContratIdOrderByCreatedAtAsc(mouvement.getId())
                    .ifPresent(quittance -> request.setQuittances(quittance.getLignes().stream()
                            .filter(ligne -> ligne.getCategorie() != CategorieQuittance.TOTAL)
                            .map(ligne -> {
                                CreateContratRequest.QuittanceInput input = new CreateContratRequest.QuittanceInput();
                                input.setCategorie(ligne.getCategorie());
                                input.setOrdre(ligne.getOrdre());
                                input.setPrimeNette(ligne.getPrimeNette());
                                input.setTaxe(ligne.getTaxe());
                                input.setTaxeParafiscale(ligne.getTaxeParafiscale());
                                input.setAccessoire(ligne.getAccessoire());
                                input.setCnpac(ligne.getCnpac());
                                return input;
                            }).toList()));
        }

        List<MouvementVehicule> vehiculeSnapshots = mouvementVehiculeRepository
                .findByMouvementContratId(mouvement.getId()).stream()
                .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.AVANT)
                .sorted(Comparator.comparing(MouvementVehicule::getId))
                .toList();
        List<MouvementRemorque> remorqueSnapshots = mouvementRemorqueRepository
                .findByMouvementContratId(mouvement.getId()).stream()
                .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.AVANT)
                .sorted(Comparator.comparing(MouvementRemorque::getId))
                .toList();
        List<MouvementGarantie> garantieSnapshots = mouvementGarantieRepository
                .findByMouvementContratId(mouvement.getId()).stream()
                .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.AVANT
                        && snapshot.getNature() != NatureSnapshotMouvement.DIFFERENTIEL)
                .sorted(Comparator.comparing(MouvementGarantie::getId))
                .toList();

        boolean snapshotsCommeCibles = "INC_F".equalsIgnoreCase(request.getCodeTypeMouvement())
                || "EXR_M".equalsIgnoreCase(request.getCodeTypeMouvement())
                || "CHV_M".equalsIgnoreCase(request.getCodeTypeMouvement())
                || "PRO_M".equalsIgnoreCase(request.getCodeTypeMouvement());
        if (snapshotsCommeCibles) {
            request.setVehicules(vehiculeSnapshots.stream().map(this::toVehiculeInput).toList());
            request.setRemorques(remorqueSnapshots.stream().map(this::toRemorqueInput).toList());
        } else {
            request.setVehiculeIds(distinctIds(vehiculeSnapshots.stream()
                    .map(MouvementVehicule::getVehicule).toList()));
            request.setRemorqueIds(distinctIds(remorqueSnapshots.stream()
                    .map(MouvementRemorque::getRemorque).toList()));
        }

        Map<Long, Integer> vehiculeIndexes = targetIndexes(
                snapshotsCommeCibles ? vehiculeSnapshots.stream().map(MouvementVehicule::getVehicule).toList()
                        : activeVehicules(mouvement.getContrat())
        );
        Map<Long, Integer> remorqueIndexes = targetIndexes(
                snapshotsCommeCibles ? remorqueSnapshots.stream().map(MouvementRemorque::getRemorque).toList()
                        : activeRemorques(mouvement.getContrat())
        );
        request.setGaranties(garantieSnapshots.stream()
                .map(snapshot -> toGarantieInput(snapshot, vehiculeIndexes, remorqueIndexes))
                .toList());
        request.setAssistances(toAssistanceInputs(mouvement.getId(), vehiculeIndexes));

        if ("PRI_F".equalsIgnoreCase(request.getCodeTypeMouvement())
                || "PRI_M".equalsIgnoreCase(request.getCodeTypeMouvement())) {
            request.setPrecisions(toPrecisionInputs(vehiculeSnapshots, remorqueSnapshots));
        }
        if ("DUP_F".equalsIgnoreCase(request.getCodeTypeMouvement())
                || "DUP_M".equalsIgnoreCase(request.getCodeTypeMouvement())) {
            request.setAttestations(toAttestationInputs(vehiculeSnapshots, remorqueSnapshots));
        }
        return request;
    }

    private CreateContratRequest.VehiculeInput toVehiculeInput(MouvementVehicule snapshot) {
        CreateContratRequest.VehiculeInput input = new CreateContratRequest.VehiculeInput();
        input.setTypeVehicule(snapshot.getTypeVehicule());
        input.setUsageId(snapshot.getUsage() != null ? snapshot.getUsage().getId() : null);
        input.setMarqueId(snapshot.getMarque() != null ? snapshot.getMarque().getId() : null);
        input.setCarrosserieId(snapshot.getCarrosserie() != null ? snapshot.getCarrosserie().getId() : null);
        input.setCategorieTransportId(snapshot.getCategorieTransport() != null ? snapshot.getCategorieTransport().getId() : null);
        input.setImmatriculation(snapshot.getImmatriculation());
        input.setImmatriculationProvisoire(snapshot.getImmatriculationProvisoire());
        input.setCarburant(snapshot.getCarburant());
        input.setPuissanceFiscale(snapshot.getPuissanceFiscale());
        input.setCylindree(snapshot.getCylindree());
        input.setNombrePlaces(snapshot.getNombrePlaces());
        input.setSousClasse(snapshot.getSousClasse());
        input.setPtc(snapshot.getPtc());
        input.setDatePremiereCirculation(snapshot.getDatePremiereCirculation());
        input.setDateExpirationCarteGrise(snapshot.getDateExpirationCarteGrise());
        input.setDateEffet(snapshot.getDateEffet());
        input.setDateEcheance(snapshot.getDateEcheance());
        input.setCrm(snapshot.getCrm());
        input.setNumeroAttestation(snapshot.getNumeroAttestation());
        input.setRemorque(Boolean.TRUE.equals(snapshot.getRemorque()));
        input.setNumeroRemorque(snapshot.getNumeroRemorque());
        input.setMarqueRemorqueId(snapshot.getMarqueRemorque() != null ? snapshot.getMarqueRemorque().getId() : null);
        input.setCoefficientProrata(snapshot.getCoefficientProrata());
        input.setValeurVenale(snapshot.getValeurVenale());
        input.setValeurNeuf(snapshot.getValeurNeuf());
        input.setValeurGlace(snapshot.getValeurGlace());
        input.setOrganismeCredit(snapshot.getOrganismeCredit());
        input.setNomOrganismeCredit(snapshot.getNomOrganismeCredit());
        input.setMontantCredit(snapshot.getMontantCredit());
        input.setDateFinCredit(snapshot.getDateFinCredit());
        return input;
    }

    private CreateContratRequest.RemorqueInput toRemorqueInput(MouvementRemorque snapshot) {
        CreateContratRequest.RemorqueInput input = new CreateContratRequest.RemorqueInput();
        input.setUsageId(snapshot.getUsage() != null ? snapshot.getUsage().getId() : null);
        input.setMarqueId(snapshot.getMarque() != null ? snapshot.getMarque().getId() : null);
        input.setImmatriculation(snapshot.getImmatriculation());
        input.setPtc(snapshot.getPtc());
        input.setDateMiseEnCirculation(snapshot.getDateMiseEnCirculation());
        input.setDateEffet(snapshot.getDateEffet());
        input.setDateEcheance(snapshot.getDateEcheance());
        input.setCrm(snapshot.getCrm());
        input.setNumeroAttestation(snapshot.getNumeroAttestation());
        input.setCoefficientProrata(snapshot.getCoefficientProrata());
        input.setValeurAssuree(snapshot.getValeurAssuree());
        return input;
    }

    private CreateContratRequest.GarantieInput toGarantieInput(
            MouvementGarantie snapshot,
            Map<Long, Integer> vehiculeIndexes,
            Map<Long, Integer> remorqueIndexes
    ) {
        CreateContratRequest.GarantieInput input = new CreateContratRequest.GarantieInput();
        input.setGarantieId(snapshot.getGarantie().getId());
        input.setLigneGrilleTarifaireId(snapshot.getLigneGrilleTarifaire() != null ? snapshot.getLigneGrilleTarifaire().getId() : null);
        input.setClientId(snapshot.getClient() != null ? snapshot.getClient().getId() : null);
        input.setVehiculeIndex(snapshot.getVehicule() != null ? vehiculeIndexes.get(snapshot.getVehicule().getId()) : null);
        input.setRemorqueIndex(snapshot.getRemorque() != null ? remorqueIndexes.get(snapshot.getRemorque().getId()) : null);
        input.setModeSelectionne(snapshot.getModeSelectionne() != null ? snapshot.getModeSelectionne().name() : null);
        input.setSourceValeurSelectionnee(snapshot.getSourceValeurSelectionnee() != null ? snapshot.getSourceValeurSelectionnee().name() : null);
        input.setFormuleGarantiePersonneId(snapshot.getFormuleGarantiePersonne() != null ? snapshot.getFormuleGarantiePersonne().getId() : null);
        input.setValeurVenale(snapshot.getValeurVenale());
        input.setValeurNeuf(snapshot.getValeurNeuf());
        input.setValeurGlace(snapshot.getValeurGlace());
        input.setValeurAssuree(snapshot.getCapital());
        input.setFormule(snapshot.getFormule());
        input.setMontantDeces(snapshot.getMontantDeces());
        input.setMontantInvalidite(snapshot.getMontantInvalidite());
        input.setMontantFraisMedicaux(snapshot.getMontantFraisMedicaux());
        input.setMontantFraisHospitalisation(snapshot.getMontantFraisHospitalisation());
        input.setMontantFraisFuneraires(snapshot.getMontantFraisFuneraires());
        input.setMontantFraisChirurgie(snapshot.getMontantFraisChirurgie());
        input.setAccessoire(snapshot.getAccessoire());
        input.setCapital(snapshot.getCapital());
        input.setTaux(snapshot.getTaux());
        input.setPrime(snapshot.getPrime());
        input.setTauxFranchise(snapshot.getTauxFranchise());
        input.setFranchiseMinimale(snapshot.getFranchiseMinimale());
        return input;
    }

    private List<AvenantRequest.AssistanceInput> toAssistanceInputs(
            Long mouvementId,
            Map<Long, Integer> vehiculeIndexes
    ) {
        return assistanceContratRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvementId).stream()
                .filter(assistance -> Boolean.TRUE.equals(assistance.getActif()))
                .filter(assistance -> assistance.getVehicule() != null
                        && vehiculeIndexes.containsKey(assistance.getVehicule().getId()))
                .map(assistance -> {
                    AvenantRequest.AssistanceInput input = new AvenantRequest.AssistanceInput();
                    input.setAssistanceId(assistance.getId());
                    input.setVehiculeIndex(vehiculeIndexes.get(assistance.getVehicule().getId()));
                    input.setEnabled(true);
                    input.setCompagnieAssistanceId(assistance.getCompagnieAssistance() != null
                            ? assistance.getCompagnieAssistance().getId() : null);
                    input.setProduitAssistanceId(assistance.getProduitAssistance() != null
                            ? assistance.getProduitAssistance().getId() : null);
                    input.setDateSouscription(assistance.getDateSouscription());
                    input.setDateEffet(assistance.getDateEffet());
                    input.setEcheanceCode(assistance.getEcheanceCode());
                    input.setNumeroContratOuQuittance(assistance.getNumeroContratOuQuittance());
                    input.setLibelleReleve(assistance.getLibelleReleve());
                    input.setTypeQuittance(assistance.getTypeQuittance());
                    return input;
                })
                .toList();
    }

    private List<AvenantRequest.TargetPrecision> toPrecisionInputs(
            List<MouvementVehicule> vehicules,
            List<MouvementRemorque> remorques
    ) {
        List<AvenantRequest.TargetPrecision> result = new ArrayList<>();
        for (MouvementVehicule snapshot : vehicules) {
            if (snapshot.getVehicule() == null) {
                continue;
            }
            AvenantRequest.TargetPrecision precision = new AvenantRequest.TargetPrecision();
            precision.setVehiculeId(snapshot.getVehicule().getId());
            precision.setImmatriculation(snapshot.getImmatriculation());
            precision.setImmatriculationProvisoire(snapshot.getImmatriculationProvisoire());
            precision.setNumeroAttestation(snapshot.getNumeroAttestation());
            result.add(precision);
        }
        for (MouvementRemorque snapshot : remorques) {
            if (snapshot.getRemorque() == null) {
                continue;
            }
            AvenantRequest.TargetPrecision precision = new AvenantRequest.TargetPrecision();
            precision.setRemorqueId(snapshot.getRemorque().getId());
            precision.setImmatriculation(snapshot.getImmatriculation());
            precision.setNumeroAttestation(snapshot.getNumeroAttestation());
            result.add(precision);
        }
        return result;
    }

    private List<AvenantRequest.TargetAttestation> toAttestationInputs(
            List<MouvementVehicule> vehicules,
            List<MouvementRemorque> remorques
    ) {
        List<AvenantRequest.TargetAttestation> result = new ArrayList<>();
        for (MouvementVehicule snapshot : vehicules) {
            if (snapshot.getVehicule() == null) {
                continue;
            }
            AvenantRequest.TargetAttestation attestation = new AvenantRequest.TargetAttestation();
            attestation.setVehiculeId(snapshot.getVehicule().getId());
            attestation.setNumeroAttestation(snapshot.getNumeroAttestation());
            result.add(attestation);
        }
        for (MouvementRemorque snapshot : remorques) {
            if (snapshot.getRemorque() == null) {
                continue;
            }
            AvenantRequest.TargetAttestation attestation = new AvenantRequest.TargetAttestation();
            attestation.setRemorqueId(snapshot.getRemorque().getId());
            attestation.setNumeroAttestation(snapshot.getNumeroAttestation());
            result.add(attestation);
        }
        return result;
    }

    private <T extends BaseEntity> List<Long> distinctIds(List<T> targets) {
        return targets.stream()
                .filter(target -> target != null && target.getId() != null)
                .map(BaseEntity::getId)
                .distinct()
                .toList();
    }

    private <T extends BaseEntity> Map<Long, Integer> targetIndexes(List<T> targets) {
        Map<Long, Integer> indexes = new HashMap<>();
        for (int index = 0; index < targets.size(); index++) {
            T target = targets.get(index);
            if (target != null && target.getId() != null) {
                indexes.putIfAbsent(target.getId(), index);
            }
        }
        return indexes;
    }

    private void libererStockMouvement(Contrat contrat, MouvementContrat mouvement) {
        Set<Long> liberated = new LinkedHashSet<>();
        for (MouvementStockAttestation stockMovement
                : mouvementStockAttestationRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvement.getId())) {
            if (stockMovement.getTypeMouvement() != TypeMouvementStockAttestation.UTILISATION
                    || stockMovement.getAttestationStock() == null
                    || !liberated.add(stockMovement.getAttestationStock().getId())) {
                continue;
            }
            AttestationStock attestation = stockMovement.getAttestationStock();
            attestationStockService.liberer(contrat, mouvement, attestation);
        }
    }

    private void desactiverDependancesMouvement(Long mouvementId) {
        for (AssistanceContrat assistance
                : assistanceContratRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvementId)) {
            assistance.setActif(false);
            if (assistance.getElementFacturable() != null) {
                assistance.getElementFacturable().setActif(false);
                assistance.getElementFacturable().setStatut(StatutElementFacturable.ANNULE);
                elementFacturableRepository.save(assistance.getElementFacturable());
            }
            assistanceContratRepository.save(assistance);
        }
        for (ElementFacturable element
                : elementFacturableRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvementId)) {
            element.setActif(false);
            element.setStatut(StatutElementFacturable.ANNULE);
            elementFacturableRepository.save(element);
        }
        for (Quittance quittance : quittanceRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvementId)) {
            affectationQuittanceCompagnieRepository.deleteByQuittanceId(quittance.getId());
        }
        affectationQuittanceCompagnieRepository.flush();
    }

    private String appendNote(String current, String addition) {
        return hasText(current) ? current.trim() + "\n" + addition : addition;
    }

    @Transactional
    public void deleteContrat(Long agenceId, Long contratId) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        if (!mouvementsChronologiquesDesc(contrat).isEmpty()) {
            throw new BadRequestException("Impossible de supprimer ce contrat: supprimez ou annulez d'abord ses mouvements.");
        }
        if (!isDraftLike(contrat)) {
            throw new BadRequestException("Impossible de supprimer un contrat valide. Utilisez un avenant d'annulation ou de resiliation.");
        }
        ContratResponse before = toResponse(contrat);
        contratRepository.delete(contrat);
        businessActivityRecorder.record(ContractActivity.command(before, null, ActivityAction.DELETED,
                Boolean.TRUE.equals(before.getProspection()) ? "Devis supprimé" : "Brouillon de contrat supprimé",
                "CONTRACT_DELETION"));
    }

    @Transactional
    public void deleteMouvement(Long agenceId, Long contratId, Long mouvementId) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        MouvementContrat mouvement = mouvementContratRepository.findByContratIdAndId(contrat.getId(), mouvementId)
                .orElseThrow(() -> new ResourceNotFoundException("MouvementContrat", mouvementId));
        if (mouvement.getAgence() == null || !agenceId.equals(mouvement.getAgence().getId())) {
            throw new ResourceNotFoundException("MouvementContrat", mouvementId);
        }
        List<MouvementContrat> mouvements = mouvementsActifsChronologiquesDesc(contrat);
        if (mouvements.isEmpty() || !mouvement.getId().equals(mouvements.get(0).getId())) {
            throw new BadRequestException("Impossible de supprimer ce mouvement: supprimez d'abord les mouvements plus recents.");
        }
        if (mouvement.getTypeMouvement() == null || mouvement.getTypeMouvement().getCategorie() == CategorieMouvementContrat.AFFAIRE_NOUVELLE) {
            throw new BadRequestException("L'affaire nouvelle ne se supprime pas depuis les actions. Supprimez le contrat brouillon ou creez un avenant d'annulation.");
        }
        assertNoBlockingMovementReferences(mouvement.getId());
        assertTargetIdentitySnapshots(mouvement);
        ContratResponse before = toResponse(contrat);
        ActivityReference movementReference = movementActivityReference(mouvement);
        businessActivityRecorder.perform(() -> {
            deleteMovementRecord(contrat, mouvement);
            return toResponse(contrat);
        }, after -> {
            var changes = new ArrayList<>(ContractActivity.changes(before, after));
            changes.add(new ActivityChange("Mouvement supprimé", movementReference.label(), null));
            var references = new ArrayList<>(ContractActivity.references(before, after).stream()
                    .filter(reference -> reference.type() != ActivityRecordType.MOUVEMENT_CONTRAT).toList());
            references.add(ContractActivity.reference(contrat));
            return new ActivityCommand(contrat.getAgence().getId(), ActivityModule.PRODUCTION, ActivityAction.DELETED,
                    "Mouvement de contrat supprimé", "CONTRACT_MOVEMENT_DELETION", movementReference,
                    references, changes);
        });
    }

    private void deleteMovementRecord(Contrat contrat, MouvementContrat mouvement) {
        libererStockMouvement(contrat, mouvement);
        rollbackCurrentStateForMovementDeletion(mouvement);
        deleteMovementGeneratedData(mouvement.getId());
        contrat.getMouvements().removeIf(item -> mouvement.getId().equals(item.getId()));
        mouvementContratRepository.delete(mouvement);
        refreshContratStatusAfterMovementDeletion(contrat);
    }

    private List<MouvementContrat> mouvementsChronologiquesDesc(Contrat contrat) {
        return (contrat.getMouvements() == null ? List.<MouvementContrat>of() : contrat.getMouvements()).stream()
                .sorted(Comparator.comparing(MouvementContrat::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(MouvementContrat::getId, Comparator.nullsLast(Comparator.naturalOrder()))
                        .reversed())
                .toList();
    }

    private List<MouvementContrat> mouvementsActifsChronologiquesDesc(Contrat contrat) {
        return mouvementsChronologiquesDesc(contrat).stream()
                .filter(mouvement -> mouvement.getStatut() != StatutMouvementContrat.ANNULE)
                .toList();
    }

    private boolean isDraftLike(Contrat contrat) {
        return contrat.getStatut() == StatutContrat.DRAFT || Boolean.TRUE.equals(contrat.getBrouillon()) || Boolean.TRUE.equals(contrat.getProspection());
    }

    private void assertNoBlockingMovementReferences(Long mouvementId) {
        if (pieceJointeRepository.countByMouvementContratId(mouvementId) > 0
                || pieceJointeRepository.countDocumentUsagesByMouvementId(mouvementId) > 0) {
            throw new BadRequestException("Impossible de supprimer ce mouvement: des pieces jointes y sont liees.");
        }
        if (assistanceContratRepository.countByMouvementContratIdAndActifTrue(mouvementId) > 0) {
            throw new BadRequestException("Impossible de supprimer ce mouvement : supprimez d’abord l’assistance active qui y est liée.");
        }
        if (carteVerteRepository.countByMouvementContratIdAndActifTrue(mouvementId) > 0) {
            throw new BadRequestException("Impossible de supprimer ce mouvement : supprimez d’abord la carte verte active qui y est liée.");
        }
        if (quittanceRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvementId).stream()
                .anyMatch(quittance -> Boolean.TRUE.equals(quittance.getPayee()))) {
            throw new BadRequestException("Impossible de supprimer ce mouvement : une quittance est déjà payée.");
        }
        if (ligneDocumentClientRepository.countByMouvementContratId(mouvementId) > 0) {
            throw new BadRequestException("Impossible de supprimer ce mouvement : une quittance est déjà liée à un document client.");
        }
    }

    private void assertTargetIdentitySnapshots(MouvementContrat mouvement) {
        if (mouvement == null || mouvement.getId() == null || mouvement.getTypeMouvement() == null
                || !isPrecisionOrDuplicata(mouvement.getTypeMouvement().getCode())) {
            return;
        }
        boolean hasBefore = mouvementVehiculeRepository.findByMouvementContratId(mouvement.getId()).stream()
                .anyMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.AVANT)
                || mouvementRemorqueRepository.findByMouvementContratId(mouvement.getId()).stream()
                .anyMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.AVANT);
        boolean hasAfter = mouvementVehiculeRepository.findByMouvementContratId(mouvement.getId()).stream()
                .anyMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.APRES)
                || mouvementRemorqueRepository.findByMouvementContratId(mouvement.getId()).stream()
                .anyMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.APRES);
        if (!hasBefore || !hasAfter) {
            throw new BadRequestException(
                    "Cet ancien mouvement ne contient pas les snapshots AVANT/APRES requis pour une restauration fiable."
            );
        }
    }

    private void deleteMovementGeneratedData(Long mouvementId) {
        List<AssistanceContrat> assistances = assistanceContratRepository
                .findByMouvementContratIdOrderByCreatedAtDesc(mouvementId);
        if (!assistances.isEmpty()) {
            assistanceContratRepository.deleteAll(assistances);
            assistanceContratRepository.flush();
        }
        List<CarteVerte> cartesVertes = carteVerteRepository
                .findByMouvementContratIdOrderByCreatedAtDesc(mouvementId);
        if (!cartesVertes.isEmpty()) {
            carteVerteRepository.deleteAll(cartesVertes);
            carteVerteRepository.flush();
        }
        for (Quittance quittance : quittanceRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvementId)) {
            affectationQuittanceCompagnieRepository.deleteByQuittanceId(quittance.getId());
            affectationQuittanceCompagnieRepository.flush();
            ligneQuittanceRepository.deleteByQuittanceId(quittance.getId());
            quittanceRepository.delete(quittance);
        }
        for (ElementFacturable element : elementFacturableRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvementId)) {
            elementFacturableCibleRepository.deleteByElementFacturableId(element.getId());
            elementFacturableRepository.delete(element);
        }
        mouvementGarantieRepository.deleteByMouvementContratId(mouvementId);
        mouvementRemorqueRepository.deleteByMouvementContratId(mouvementId);
        mouvementVehiculeRepository.deleteByMouvementContratId(mouvementId);
        mouvementStockAttestationRepository.deleteByMouvementContratId(mouvementId);
        mouvementStockAttestationRepository.flush();
    }

    private void rollbackCurrentStateForMovementDeletion(MouvementContrat mouvement) {
        if (mouvement == null || mouvement.getId() == null) {
            return;
        }
        List<MouvementVehicule> vehiculeSnapshots = mouvementVehiculeRepository.findByMouvementContratId(mouvement.getId());
        List<MouvementRemorque> remorqueSnapshots = mouvementRemorqueRepository.findByMouvementContratId(mouvement.getId());
        List<MouvementGarantie> garantieSnapshots = mouvementGarantieRepository.findByMouvementContratId(mouvement.getId());
        boolean changementVehicule = mouvement.getTypeMouvement() != null
                && "CHV_M".equalsIgnoreCase(mouvement.getTypeMouvement().getCode());
        boolean identiteCible = mouvement.getTypeMouvement() != null
                && isPrecisionOrDuplicata(mouvement.getTypeMouvement().getCode());

        List<Vehicule> vehiculesToSave = new ArrayList<>();
        for (MouvementVehicule snapshot : vehiculeSnapshots) {
            if (snapshot.getVehicule() == null) {
                continue;
            }
            Boolean actif = actifApresSuppressionSnapshot(snapshot.getNature());
            if (identiteCible && snapshot.getNature() == NatureSnapshotMouvement.APRES) {
                actif = null;
            }
            if (actif != null) {
                snapshot.getVehicule().setActif(actif);
            }
            if (snapshot.getNature() == NatureSnapshotMouvement.COURANT
                    || snapshot.getNature() == NatureSnapshotMouvement.AVANT && !changementVehicule) {
                restoreVehiculeSnapshot(snapshot);
            }
            vehiculesToSave.add(snapshot.getVehicule());
        }
        if (!vehiculesToSave.isEmpty()) {
            vehiculeRepository.saveAll(vehiculesToSave);
        }

        List<Remorque> remorquesToSave = new ArrayList<>();
        for (MouvementRemorque snapshot : remorqueSnapshots) {
            if (snapshot.getRemorque() == null) {
                continue;
            }
            Boolean actif = actifApresSuppressionSnapshot(snapshot.getNature());
            if (identiteCible && snapshot.getNature() == NatureSnapshotMouvement.APRES) {
                actif = null;
            }
            if (actif != null) {
                snapshot.getRemorque().setActif(actif);
            }
            if (snapshot.getNature() == NatureSnapshotMouvement.COURANT
                    || snapshot.getNature() == NatureSnapshotMouvement.AVANT) {
                restoreRemorqueSnapshot(snapshot);
            }
            remorquesToSave.add(snapshot.getRemorque());
        }
        if (!remorquesToSave.isEmpty()) {
            remorqueRepository.saveAll(remorquesToSave);
        }

        List<ContratGarantie> garantiesToSave = new ArrayList<>();
        for (MouvementGarantie snapshot : garantieSnapshots) {
            if (snapshot.getContratGarantie() == null) {
                continue;
            }
            Boolean actif = actifApresSuppressionSnapshot(snapshot.getNature());
            if (actif != null) {
                snapshot.getContratGarantie().setActif(actif);
            }
            if (snapshot.getNature() == NatureSnapshotMouvement.AVANT) {
                snapshot.getContratGarantie().setActif(true);
            } else if (snapshot.getNature() == NatureSnapshotMouvement.APRES) {
                snapshot.getContratGarantie().setActif(false);
            }
            garantiesToSave.add(snapshot.getContratGarantie());
        }
        if (!garantiesToSave.isEmpty()) {
            contratGarantieRepository.saveAll(garantiesToSave);
        }
        updateTargetCounts(mouvement.getContrat());
    }

    private void restoreVehiculeSnapshot(MouvementVehicule snapshot) {
        Vehicule vehicule = snapshot.getVehicule();
        vehicule.setTypeVehicule(snapshot.getTypeVehicule());
        vehicule.setUsage(snapshot.getUsage());
        vehicule.setMarque(snapshot.getMarque());
        vehicule.setCarrosserie(snapshot.getCarrosserie());
        vehicule.setCategorieTransport(snapshot.getCategorieTransport());
        vehicule.setImmatriculation(snapshot.getImmatriculation());
        vehicule.setImmatriculationProvisoire(snapshot.getImmatriculationProvisoire());
        vehicule.setCarburant(snapshot.getCarburant());
        vehicule.setPuissanceFiscale(snapshot.getPuissanceFiscale());
        vehicule.setCylindree(snapshot.getCylindree());
        vehicule.setNombrePlaces(snapshot.getNombrePlaces());
        vehicule.setSousClasse(snapshot.getSousClasse());
        vehicule.setPtc(snapshot.getPtc());
        vehicule.setDatePremiereCirculation(snapshot.getDatePremiereCirculation());
        vehicule.setDateExpirationCarteGrise(snapshot.getDateExpirationCarteGrise());
        vehicule.setDateEffet(snapshot.getDateEffet());
        vehicule.setDateEcheance(snapshot.getDateEcheance());
        vehicule.setCrm(snapshot.getCrm());
        vehicule.setNumeroAttestation(snapshot.getNumeroAttestation());
        vehicule.setRemorque(Boolean.TRUE.equals(snapshot.getRemorque()));
        vehicule.setNumeroRemorque(snapshot.getNumeroRemorque());
        vehicule.setMarqueRemorque(snapshot.getMarqueRemorque());
        vehicule.setCoefficientProrata(snapshot.getCoefficientProrata());
        vehicule.setValeurVenale(snapshot.getValeurVenale());
        vehicule.setValeurNeuf(snapshot.getValeurNeuf());
        vehicule.setValeurGlace(snapshot.getValeurGlace());
        vehicule.setOrganismeCredit(snapshot.getOrganismeCredit());
        vehicule.setNomOrganismeCredit(snapshot.getNomOrganismeCredit());
        vehicule.setMontantCredit(snapshot.getMontantCredit());
        vehicule.setDateFinCredit(snapshot.getDateFinCredit());
    }

    private void restoreRemorqueSnapshot(MouvementRemorque snapshot) {
        Remorque remorque = snapshot.getRemorque();
        remorque.setUsage(snapshot.getUsage());
        remorque.setMarque(snapshot.getMarque());
        remorque.setImmatriculation(snapshot.getImmatriculation());
        remorque.setPtc(snapshot.getPtc());
        remorque.setDateMiseEnCirculation(snapshot.getDateMiseEnCirculation());
        remorque.setDateEffet(snapshot.getDateEffet());
        remorque.setDateEcheance(snapshot.getDateEcheance());
        remorque.setCrm(snapshot.getCrm());
        remorque.setNumeroAttestation(snapshot.getNumeroAttestation());
        remorque.setCoefficientProrata(snapshot.getCoefficientProrata());
        remorque.setValeurAssuree(snapshot.getValeurAssuree());
    }

    private Boolean actifApresSuppressionSnapshot(NatureSnapshotMouvement nature) {
        if (nature == NatureSnapshotMouvement.RETRAIT) {
            return true;
        }
        if (nature == NatureSnapshotMouvement.AJOUT) {
            return false;
        }
        if (nature == NatureSnapshotMouvement.AVANT) {
            return true;
        }
        if (nature == NatureSnapshotMouvement.APRES) {
            return false;
        }
        return null;
    }

    private void refreshContratStatusAfterMovementDeletion(Contrat contrat) {
        List<MouvementContrat> actifs = (contrat.getMouvements() == null ? List.<MouvementContrat>of() : contrat.getMouvements()).stream()
                .filter(mouvement -> mouvement.getStatut() != StatutMouvementContrat.ANNULE)
                .sorted(Comparator.comparing(MouvementContrat::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .toList();
        MouvementContrat latest = actifs.isEmpty() ? null : actifs.get(0);
        if (latest != null && latest.getTypeMouvement() != null && Boolean.TRUE.equals(latest.getTypeMouvement().getClotureContrat())) {
            contrat.setStatut(StatutContrat.CANCELLED);
        } else if (!Boolean.TRUE.equals(contrat.getBrouillon()) && !Boolean.TRUE.equals(contrat.getProspection())) {
            contrat.setStatut(StatutContrat.ACTIVE);
        }
        contratRepository.save(contrat);
    }

    @Transactional(readOnly = true)
    public QuittanceResponse previsualiserAvenant(Long agenceId, Long contratId, AvenantRequest request) {
        return previsualiserAvenant(agenceId, contratId, request, null);
    }

    @Transactional(readOnly = true)
    public QuittanceResponse previsualiserAvenant(
            Long agenceId,
            Long contratId,
            AvenantRequest request,
            Long mouvementId
    ) {
        if (request.getQuittances() != null && !isModificationGarantiesAvenant(request)) {
            throw new BadRequestException("La quittance manuelle n'est pas applicable a ce type d'avenant.");
        }
        if (isModificationGarantiesAvenant(request)) {
            AvenantModificationGraph graph = resolveModificationGarantiesAvenantForPreview(
                    agenceId, contratId, request, mouvementId
            );
            validateAvenantAssistances(request, graph.vehicules());
            QuittanceResponse quittance = mouvementContratService.previsualiserMouvementSpecialise(
                    graph.contrat(),
                    graph.typeMouvement(),
                    toMouvementRequest(request, graph.contrat()),
                    graph.nouvellesGaranties(),
                    graph.vehicules(),
                    graph.remorques(),
                    graph.differentiel(),
                    graph.garantiesDifferentielles()
            );
            quittance.setTargetSummaries(graph.targetSummaries());
            quittance.setAssistances(previewAvenantAssistances(graph.contrat(), graph.vehicules(), request));
            return ConventionPaymentPolicy.preview(graph.contrat(), quittance);
        }
        AvenantGraph graph = resolveAvenantGraphForPreview(agenceId, contratId, request, mouvementId);
        validateAvenantAssistances(request, graph.vehicules());
        QuittanceCalculService.Resultat retourPrime = calculerRetourPrime(graph, request);
        QuittanceCalculService.Resultat montantsOverride = retourPrime != null ? retourPrime : graph.montantsOverride();
        List<ContratGarantie> garantiesAffichees = retourPrime != null
                ? garantiesRetourDifferentielles(graph, request)
                : graph.garantiesAffichees();
        if (montantsOverride != null) {
            QuittanceResponse quittance = garantiesAffichees == null
                    ? mouvementContratService.previsualiserMouvementSpecialise(
                            graph.contrat(),
                            graph.typeMouvement(),
                            toMouvementRequest(request, graph.contrat()),
                            graph.garanties(),
                            graph.vehicules(),
                            graph.remorques(),
                            montantsOverride
                    )
                    : mouvementContratService.previsualiserMouvementSpecialise(
                            graph.contrat(),
                            graph.typeMouvement(),
                            toMouvementRequest(request, graph.contrat()),
                            graph.garanties(),
                            graph.vehicules(),
                            graph.remorques(),
                            montantsOverride,
                            garantiesAffichees
                    );
            if (garantiesAffichees != null) {
                quittance.setTargetSummaries(retourPrime != null
                        ? returnTargetSummaries(graph, request, montantsOverride)
                        : differentialTargetSummaries(graph, request, montantsOverride));
            }
            quittance.setAssistances(previewAvenantAssistances(graph.contrat(), graph.vehicules(), request));
            return ConventionPaymentPolicy.preview(graph.contrat(), quittance);
        }
        QuittanceResponse quittance = mouvementContratService.previsualiserMouvementSpecialise(
                graph.contrat(),
                graph.typeMouvement(),
                toMouvementRequest(request, graph.contrat()),
                graph.garanties(),
                graph.vehicules(),
                graph.remorques()
        );
        quittance.setAssistances(previewAvenantAssistances(graph.contrat(), graph.vehicules(), request));
        return ConventionPaymentPolicy.preview(graph.contrat(), quittance);
    }

    @Transactional
    public QuittanceResponse creerAvenant(Long agenceId, Long contratId, AvenantRequest request) {
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        ContratResponse before = toResponse(contrat);
        return businessActivityRecorder.perform(() -> createAmendmentRecord(agenceId, contratId, request), result ->
                amendmentCommand(contrat, before, result, ActivityAction.VALIDATED,
                        "Avenant validé", "AMENDMENT_VALIDATION", null, Map.of()));
    }

    private QuittanceResponse createAmendmentRecord(Long agenceId, Long contratId, AvenantRequest request) {
        if (request.getQuittances() != null && !isModificationGarantiesAvenant(request)) {
            throw new BadRequestException("La quittance manuelle n'est pas applicable a ce type d'avenant.");
        }
        if (isModificationGarantiesAvenant(request)) {
            AvenantModificationGraph graph = resolveModificationGarantiesAvenant(agenceId, contratId, request, true);
            validateAvenantAssistances(request, graph.vehicules());
            QuittanceResponse quittance = mouvementContratService.creerMouvementSpecialise(
                    graph.contrat(),
                    graph.typeMouvement(),
                    toMouvementRequest(request, graph.contrat()),
                    graph.nouvellesGaranties(),
                    graph.vehicules(),
                    graph.remorques(),
                    NatureSnapshotMouvement.COURANT,
                    graph.differentiel()
            );
            if (quittance.getMouvementContratId() != null) {
                mouvementContratRepository.findByContratIdAndId(graph.contrat().getId(), quittance.getMouvementContratId()).ifPresent(mouvement -> {
                    mouvement.setSaisiePrimeNette(createAmendmentPrimeSetting(graph.contrat(), request));
                    mouvementContratRepository.save(mouvement);
                });
                mouvementContratService.remplacerSnapshotsGaranties(
                        quittance.getMouvementContratId(),
                        graph.anciennesGaranties(),
                        graph.nouvellesGaranties()
                );
                mouvementContratService.ajouterSnapshotsGarantiesDifferentielles(
                        quittance.getMouvementContratId(),
                        graph.garantiesDifferentielles()
                );
                replaceMovementTargetSummaries(
                        quittance,
                        graph.targetSummaries(),
                        graph.contrat(),
                        graph.vehicules(),
                        graph.remorques()
                );
            }
            quittance.setAssistances(persistAvenantAssistances(
                    graph.contrat(),
                    graph.vehicules(),
                    request,
                    quittance.getMouvementContratId()
            ));
            deleteAvenantDraft(graph.contrat(), request);
            saveConventionAmendmentPayment(graph.contrat(), request, quittance);
            return quittance;
        }
        AvenantGraph graph = resolveAvenantGraph(agenceId, contratId, request, true);
        validateAvenantAssistances(request, graph.vehicules());
        QuittanceCalculService.Resultat retourPrime = calculerRetourPrime(graph, request);
        QuittanceCalculService.Resultat montantsOverride = retourPrime != null ? retourPrime : graph.montantsOverride();
        List<ContratGarantie> garantiesAffichees = retourPrime != null
                ? garantiesRetourDifferentielles(graph, request)
                : graph.garantiesAffichees();
        boolean attestationsDifferees = isPrecisionOrDuplicata(graph.typeMouvement().getCode());
        if (attestationsDifferees && montantsOverride == null) {
            montantsOverride = calculerMontantsAvenant(
                    graph.contrat(), graph.typeMouvement(), graph.garanties(), graph.vehicules(), graph.remorques(),
                    firstNonNull(request.getDateEffet(), graph.contrat().getDateEffet())
            );
        }
        QuittanceResponse quittance;
        if (attestationsDifferees) {
            quittance = mouvementContratService.creerMouvementSpecialiseAvecAttestationsDifferees(
                    graph.contrat(),
                    graph.typeMouvement(),
                    toMouvementRequest(request, graph.contrat()),
                    graph.garanties(),
                    graph.vehicules(),
                    graph.remorques(),
                    graph.snapshotNature(),
                    montantsOverride
            );
        } else if (montantsOverride == null) {
            quittance = mouvementContratService.creerMouvementSpecialise(
                    graph.contrat(),
                    graph.typeMouvement(),
                    toMouvementRequest(request, graph.contrat()),
                    graph.garanties(),
                    graph.vehicules(),
                    graph.remorques(),
                    graph.snapshotNature()
            );
        } else {
            quittance = mouvementContratService.creerMouvementSpecialise(
                    graph.contrat(),
                    graph.typeMouvement(),
                    toMouvementRequest(request, graph.contrat()),
                    graph.garanties(),
                    graph.vehicules(),
                    graph.remorques(),
                    graph.snapshotNature(),
                    montantsOverride
            );
        }
        if (quittance.getMouvementContratId() != null && garantiesAffichees != null) {
            if ("CHV_M".equalsIgnoreCase(graph.typeMouvement().getCode())) {
                mouvementContratService.remplacerSnapshotsChangementVehicule(
                        quittance.getMouvementContratId(),
                        graph.vehiculesAvant(),
                        graph.garantiesAvant(),
                        graph.vehicules(),
                        graph.garanties()
                );
            }
            mouvementContratService.ajouterSnapshotsGarantiesDifferentielles(
                    quittance.getMouvementContratId(),
                    garantiesAffichees
            );
            replaceMovementTargetSummaries(
                    quittance,
                    retourPrime != null
                            ? returnTargetSummaries(graph, request, montantsOverride)
                            : differentialTargetSummaries(graph, request, montantsOverride),
                    graph.contrat(),
                    graph.vehicules(),
                    graph.remorques()
            );
        }
        quittance.setAssistances(persistAvenantAssistances(
                graph.contrat(),
                graph.vehicules(),
                request,
                quittance.getMouvementContratId()
        ));
        applyAvenantCurrentState(graph, request);
        if (attestationsDifferees && quittance.getMouvementContratId() != null) {
            mouvementContratService.finaliserAttestationsDifferees(
                    quittance.getMouvementContratId(), graph.contrat(), graph.vehicules(), graph.remorques()
            );
        }
        if (quittance.getMouvementContratId() != null) {
            mouvementContratRepository.findByContratIdAndId(graph.contrat().getId(), quittance.getMouvementContratId()).ifPresent(mouvement -> {
                mouvement.setSaisiePrimeNette(createAmendmentPrimeSetting(graph.contrat(), request));
                mouvementContratRepository.save(mouvement);
            });
        }
        deleteAvenantDraft(graph.contrat(), request);
        saveConventionAmendmentPayment(graph.contrat(), request, quittance);
        return quittance;
    }

    private ActivityCommand amendmentCommand(Contrat contrat, ContratResponse before, QuittanceResponse result,
            ActivityAction action, String title, String origin, AvenantDetailResponse previous,
            Map<String, String> previousValues) {
        AvenantDetailResponse saved = getAvenantDetail(contrat.getAgence().getId(), contrat.getId(), result.getMouvementContratId());
        ContratResponse after = toResponse(contrat);
        List<ActivityChange> changes = new ArrayList<>(ContractActivity.changes(before, after));
        ActivityValues.changes(previousValues, amendmentActivity.snapshot(saved.getDonneesEnregistrees(), contrat))
                .forEach(change -> changes.add(new ActivityChange("Avenant - " + change.label(), change.beforeValue(), change.afterValue())));
        var beforeFinancial = new ActivityValues();
        if (previous != null) ContractActivity.valuesFromQuittance(beforeFinancial, previous.getImpactFinancier(), "Impact de l'avenant - ");
        var afterFinancial = new ActivityValues();
        ContractActivity.valuesFromQuittance(afterFinancial, saved.getImpactFinancier(), "Impact de l'avenant - ");
        changes.addAll(ActivityValues.changes(beforeFinancial.snapshot(), afterFinancial.snapshot()));
        var references = new ArrayList<>(amendmentActivity.references(contrat, saved.getDonneesEnregistrees()));
        references.addAll(ContractActivity.references(before, after).stream()
                .filter(reference -> reference.type() != ActivityRecordType.MOUVEMENT_CONTRAT).toList());
        references.addAll(movementTargetReferences(saved.getMouvement().getId()));
        if (previous != null) references.add(ActivityReference.of(ActivityRecordType.MOUVEMENT_CONTRAT,
                previous.getMouvement().getId(), previous.getMouvement().getLibelle() + " - " + previous.getMouvement().getNumeroMouvement()));
        var movement = saved.getMouvement();
        return new ActivityCommand(contrat.getAgence().getId(), ActivityModule.PRODUCTION, action, title, origin,
                ActivityReference.of(ActivityRecordType.MOUVEMENT_CONTRAT, movement.getId(),
                        movement.getLibelle() + " - " + movement.getNumeroMouvement()), references, changes);
    }

    private ActivityReference movementActivityReference(MouvementContrat mouvement) {
        return ActivityReference.of(ActivityRecordType.MOUVEMENT_CONTRAT, mouvement.getId(),
                (mouvement.getTypeMouvement() == null ? "Mouvement" : mouvement.getTypeMouvement().getLibelle())
                        + " - " + mouvement.getNumeroMouvement());
    }

    private List<ActivityReference> movementTargetReferences(Long movementId) {
        List<ActivityReference> references = new ArrayList<>();
        for (MouvementVehicule snapshot : mouvementVehiculeRepository.findByMouvementContratId(movementId)) {
            if (snapshot.getVehicule() != null) references.add(ActivityReference.of(ActivityRecordType.VEHICULE,
                    snapshot.getVehicule().getId(), hasText(snapshot.getImmatriculation())
                            ? snapshot.getImmatriculation() : "Vehicule du mouvement"));
        }
        for (MouvementRemorque snapshot : mouvementRemorqueRepository.findByMouvementContratId(movementId)) {
            if (snapshot.getRemorque() != null) references.add(ActivityReference.of(ActivityRecordType.REMORQUE,
                    snapshot.getRemorque().getId(), hasText(snapshot.getImmatriculation())
                            ? snapshot.getImmatriculation() : "Remorque du mouvement"));
        }
        return references.stream().distinct().toList();
    }

    private void saveConventionAmendmentPayment(Contrat contract, AvenantRequest request, QuittanceResponse response) {
        if (contract.getTypeContrat() != TypeContrat.CONVENTION) {
            ConventionPaymentPolicy.apply(contract, new MouvementContrat(), request, response);
            return;
        }
        MouvementContrat movement = mouvementContratRepository.findByContratIdAndId(contract.getId(), response.getMouvementContratId())
                .orElseThrow(() -> new ResourceNotFoundException("MouvementContrat", response.getMouvementContratId()));
        ConventionPaymentPolicy.apply(contract, movement, request, response);
        mouvementContratRepository.save(movement);
    }

    private void deleteAvenantDraft(Contrat contrat, AvenantRequest request) {
        if (contrat == null) {
            return;
        }
        if (contrat.getStatut() != StatutContrat.ACTIVE) {
            avenantDraftRepository.deleteByContratId(contrat.getId());
            return;
        }
        if (request != null && hasText(request.getCodeTypeMouvement())) {
            avenantDraftRepository.deleteByContratIdAndTypeMouvementCodeIgnoreCase(
                    contrat.getId(),
                    request.getCodeTypeMouvement().trim()
            );
        }
    }

    private AvenantGraph resolveAvenantGraph(Long agenceId, Long contratId, AvenantRequest request, boolean persistIncorporation) {
        if (request == null || !hasText(request.getCodeTypeMouvement())) {
            throw new BadRequestException("Le type d'avenant est obligatoire");
        }
        if (request.getDateEffet() == null) {
            throw new BadRequestException("La date d'effet de l'avenant est obligatoire");
        }
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        if (Boolean.TRUE.equals(contrat.getBrouillon()) || Boolean.TRUE.equals(contrat.getProspection()) || contrat.getStatut() != StatutContrat.ACTIVE) {
            throw new BadRequestException("Le contrat doit etre actif pour creer un avenant");
        }
        validateAvenantDates(contrat, request);
        TypeMouvementContrat typeMouvement = mouvementContratService.resolveTypeMouvementPourContrat(request.getCodeTypeMouvement(), contrat.getTypeContrat());
        String code = typeMouvement.getCode() == null ? "" : typeMouvement.getCode().trim().toUpperCase(Locale.ROOT);
        return switch (code) {
            case "INC_F" -> resolveIncorporationAvenant(contrat, typeMouvement, request, persistIncorporation);
            case "RET_F" -> resolveRetraitAvenant(contrat, typeMouvement, request);
            case "EXR_F" -> resolveExtensionRemorqueAvenant(contrat, typeMouvement, request);
            case "RES_F" -> resolveResiliationAvenant(contrat, typeMouvement);
            case "RCH_F" -> resolveResiliationEcheanceAvenant(contrat, typeMouvement);
            case "PRI_F" -> resolvePrecisionAvenant(contrat, typeMouvement, request, persistIncorporation);
            case "DUP_F" -> resolveDuplicataAvenant(contrat, typeMouvement, request, persistIncorporation);
            case "EXR_M" -> resolveIncorporationAvenant(contrat, typeMouvement, request, persistIncorporation);
            case "CHV_M" -> resolveChangementVehiculeAvenant(contrat, typeMouvement, request, persistIncorporation);
            case "PRO_M" -> resolveProvisoireAvenant(contrat, typeMouvement, request, persistIncorporation);
            case "RES_M", "ANN_M" -> resolveResiliationAvenant(contrat, typeMouvement);
            case "RCH_M" -> resolveResiliationEcheanceAvenant(contrat, typeMouvement);
            case "PRI_M" -> resolvePrecisionAvenant(contrat, typeMouvement, request, persistIncorporation);
            case "DUP_M" -> resolveDuplicataAvenant(contrat, typeMouvement, request, persistIncorporation);
            default -> throw new BadRequestException("Le type d'avenant " + typeMouvement.getCode() + " n'est pas encore pris en charge par l'API specialisee");
        };
    }

    private AvenantGraph resolveAvenantGraphForPreview(
            Long agenceId,
            Long contratId,
            AvenantRequest request,
            Long mouvementId
    ) {
        if (mouvementId == null) {
            return resolveAvenantGraph(agenceId, contratId, request, false);
        }

        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        MouvementContrat mouvement = resolveRectifiableMovement(agenceId, contrat, mouvementId);
        if (request == null || !hasText(request.getCodeTypeMouvement())
                || !request.getCodeTypeMouvement().equalsIgnoreCase(mouvement.getTypeMouvement().getCode())) {
            throw new BadRequestException("Le type de l'avenant rectifie ne peut pas etre modifie");
        }
        validateAvenantDates(contrat, request);
        String code = mouvement.getTypeMouvement().getCode().trim().toUpperCase(Locale.ROOT);
        if ("RET_F".equals(code)
                || "RES_F".equals(code)
                || "RES_M".equals(code)
                || "ANN_M".equals(code)
                || "RCH_F".equals(code)
                || "RCH_M".equals(code)) {
            return savedMovementGraphForPreview(contrat, mouvement);
        }

        AvenantGraph currentGraph = resolveAvenantGraph(agenceId, contratId, request, false);
        if (!"CHV_M".equals(code)) {
            return currentGraph;
        }
        List<Vehicule> vehiculesAvant = mouvementVehiculeRepository.findByMouvementContratId(mouvementId).stream()
                .filter(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.AVANT)
                .sorted(Comparator.comparing(MouvementVehicule::getId))
                .map(MouvementVehicule::getVehicule)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<ContratGarantie> garantiesAvant = mouvementGarantieRepository.findByMouvementContratId(mouvementId).stream()
                .filter(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.AVANT)
                .sorted(Comparator.comparing(MouvementGarantie::getId))
                .map(MouvementGarantie::getContratGarantie)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (vehiculesAvant.isEmpty() || garantiesAvant.isEmpty()) {
            throw new BadRequestException("Cet ancien changement de vehicule ne contient pas les snapshots AVANT requis pour la rectification");
        }
        return resolveChangementVehiculeAvenant(
                currentGraph.contrat(),
                currentGraph.typeMouvement(),
                request,
                false,
                vehiculesAvant,
                garantiesAvant
        );
    }

    private AvenantGraph savedMovementGraphForPreview(Contrat contrat, MouvementContrat mouvement) {
        List<Vehicule> vehicules = mouvementVehiculeRepository.findByMouvementContratId(mouvement.getId()).stream()
                .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.DIFFERENTIEL)
                .sorted(Comparator.comparing(MouvementVehicule::getId))
                .map(MouvementVehicule::getVehicule)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<Remorque> remorques = mouvementRemorqueRepository.findByMouvementContratId(mouvement.getId()).stream()
                .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.DIFFERENTIEL)
                .sorted(Comparator.comparing(MouvementRemorque::getId))
                .map(MouvementRemorque::getRemorque)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<ContratGarantie> garanties = mouvementGarantieRepository.findByMouvementContratId(mouvement.getId()).stream()
                .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.DIFFERENTIEL)
                .sorted(Comparator.comparing(MouvementGarantie::getId))
                .map(MouvementGarantie::getContratGarantie)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return new AvenantGraph(
                contrat,
                mouvement.getTypeMouvement(),
                vehicules,
                remorques,
                garanties,
                NatureSnapshotMouvement.COURANT
        );
    }

    private AvenantGraph resolveIncorporationAvenant(Contrat contrat, TypeMouvementContrat typeMouvement, AvenantRequest request, boolean persist) {
        if ((request.getVehicules() == null || request.getVehicules().isEmpty())
                && (request.getRemorques() == null || request.getRemorques().isEmpty())) {
            throw new BadRequestException("Au moins un vehicule ou une remorque est obligatoire pour l'incorporation");
        }
        AvenantTargets targets = persist
                ? persistAvenantTargets(contrat, request)
                : buildAvenantTargetsPreview(contrat, request);
        if (targets.garanties().isEmpty()) {
            throw new BadRequestException("Au moins une garantie est obligatoire pour l'incorporation");
        }
        validateAvenantAssistances(request, targets.vehicules());
        QuittanceCalculService.Resultat montants = calculerMontantsAvenant(
                contrat,
                typeMouvement,
                targets.garanties(),
                targets.vehicules(),
                targets.remorques(),
                firstNonNull(request.getDateEffet(), contrat.getDateEffet())
        );
        return new AvenantGraph(
                contrat,
                typeMouvement,
                targets.vehicules(),
                targets.remorques(),
                targets.garanties(),
                NatureSnapshotMouvement.AJOUT,
                montants,
                targets.garanties(),
                List.of(),
                List.of()
        );
    }

    private AvenantGraph resolveChangementVehiculeAvenant(Contrat contrat, TypeMouvementContrat typeMouvement, AvenantRequest request, boolean persist) {
        return resolveChangementVehiculeAvenant(contrat, typeMouvement, request, persist, null, null);
    }

    private AvenantGraph resolveChangementVehiculeAvenant(
            Contrat contrat,
            TypeMouvementContrat typeMouvement,
            AvenantRequest request,
            boolean persist,
            List<Vehicule> vehiculesAvantOverride,
            List<ContratGarantie> garantiesAvantOverride
    ) {
        if (request.getVehicules() == null || request.getVehicules().size() != 1) {
            throw new BadRequestException("Un seul vehicule est obligatoire pour le changement de vehicule");
        }
        if (request.getRemorques() != null && !request.getRemorques().isEmpty()) {
            throw new BadRequestException("Le changement de vehicule ne doit pas contenir de remorque");
        }
        List<Vehicule> vehiculesAvant = vehiculesAvantOverride == null
                ? activeVehicules(contrat)
                : vehiculesAvantOverride;
        List<ContratGarantie> garantiesAvant = garantiesAvantOverride == null
                ? activeGaranties(contrat).stream()
                        .filter(garantie -> garantie.getRemorque() == null)
                        .toList()
                : garantiesAvantOverride;
        if (vehiculesAvant.isEmpty()) {
            throw new BadRequestException("Aucun vehicule actif disponible pour le changement de vehicule");
        }
        AvenantTargets targets = persist
                ? persistAvenantTargets(contrat, request, vehiculesAvant)
                : buildAvenantTargetsPreview(contrat, request, vehiculesAvant);
        if (targets.garanties().isEmpty()) {
            throw new BadRequestException("Au moins une garantie est obligatoire pour le changement de vehicule");
        }
        validateAvenantAssistances(request, targets.vehicules());
        List<ContratGarantie> garantiesAvantRestantes = garantiesAvant.stream()
                .map(garantie -> garantieRetourPrime(contrat, request, garantie))
                .toList();
        QuittanceCalculService.Resultat avant = calculerMontantsAvenant(
                contrat,
                typeMouvement,
                garantiesAvantRestantes,
                vehiculesAvant,
                List.of(),
                firstNonNull(request.getDateEffet(), contrat.getDateEffet())
        );
        QuittanceCalculService.Resultat apres = calculerMontantsAvenant(
                contrat, typeMouvement, targets.garanties(), targets.vehicules(), targets.remorques(),
                firstNonNull(request.getDateEffet(), contrat.getDateEffet()));
        QuittanceCalculService.Resultat differentiel = quittanceCalculService.differenceChangementVehicule(apres, avant);
        List<ContratGarantie> garantiesDifferentielles = garantiesDifferentiellesChangementVehicule(
                garantiesAvantRestantes,
                targets.garanties()
        );
        return new AvenantGraph(
                contrat,
                typeMouvement,
                targets.vehicules(),
                targets.remorques(),
                targets.garanties(),
                NatureSnapshotMouvement.APRES,
                differentiel,
                garantiesDifferentielles,
                vehiculesAvant,
                garantiesAvant
        );
    }

    private List<ContratGarantie> garantiesDifferentiellesChangementVehicule(
            List<ContratGarantie> anciennesGaranties,
            List<ContratGarantie> nouvellesGaranties
    ) {
        List<ContratGarantie> result = new ArrayList<>();
        Set<ContratGarantie> anciennesConsommees = new LinkedHashSet<>();
        for (ContratGarantie nouvelle : nouvellesGaranties == null ? List.<ContratGarantie>of() : nouvellesGaranties) {
            ContratGarantie ancienne = (anciennesGaranties == null ? List.<ContratGarantie>of() : anciennesGaranties).stream()
                    .filter(item -> !anciennesConsommees.contains(item))
                    .filter(item -> sameGarantieEtClient(item, nouvelle))
                    .findFirst()
                    .orElse(null);
            if (ancienne != null) {
                anciennesConsommees.add(ancienne);
            }
            BigDecimal primeDifferentielle = zeroIfNull(nouvelle.getPrime())
                    .subtract(zeroIfNull(ancienne == null ? null : ancienne.getPrime()));
            result.add(copierGarantieAvecPrime(nouvelle, scale(primeDifferentielle)));
        }
        Vehicule nouveauVehicule = (nouvellesGaranties == null ? List.<ContratGarantie>of() : nouvellesGaranties).stream()
                .map(ContratGarantie::getVehicule)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
        for (ContratGarantie ancienne : anciennesGaranties == null ? List.<ContratGarantie>of() : anciennesGaranties) {
            if (anciennesConsommees.contains(ancienne)) {
                continue;
            }
            ContratGarantie supprimee = copierGarantieAvecPrime(ancienne, scale(zeroIfNull(ancienne.getPrime()).negate()));
            if (supprimee.getVehicule() != null && nouveauVehicule != null) {
                supprimee.setVehicule(nouveauVehicule);
            }
            result.add(supprimee);
        }
        return result;
    }

    private boolean sameGarantieEtClient(ContratGarantie left, ContratGarantie right) {
        Long leftGarantieId = left.getGarantie() == null ? null : left.getGarantie().getId();
        Long rightGarantieId = right.getGarantie() == null ? null : right.getGarantie().getId();
        Long leftClientId = left.getClient() == null ? null : left.getClient().getId();
        Long rightClientId = right.getClient() == null ? null : right.getClient().getId();
        return java.util.Objects.equals(leftGarantieId, rightGarantieId)
                && java.util.Objects.equals(leftClientId, rightClientId);
    }

    private AvenantGraph resolveProvisoireAvenant(Contrat contrat, TypeMouvementContrat typeMouvement, AvenantRequest request, boolean persist) {
        if (request.getVehicules() == null || request.getVehicules().size() != 1) {
            throw new BadRequestException("Un seul vehicule est obligatoire pour l'avenant provisoire");
        }
        if (request.getRemorques() != null && !request.getRemorques().isEmpty()) {
            throw new BadRequestException("L'avenant provisoire ne doit pas contenir de remorque");
        }
        AvenantTargets targets = persist
                ? persistAvenantTargets(contrat, request)
                : buildAvenantTargetsPreview(contrat, request);
        if (targets.garanties().isEmpty()) {
            throw new BadRequestException("Au moins une garantie est obligatoire pour l'avenant provisoire");
        }
        validateAvenantAssistances(request, targets.vehicules());
        return new AvenantGraph(contrat, typeMouvement, targets.vehicules(), targets.remorques(), targets.garanties(), NatureSnapshotMouvement.AJOUT);
    }

    private void validateAvenantAssistances(AvenantRequest request, List<Vehicule> vehicules) {
        for (AvenantRequest.AssistanceInput input : request.getAssistances() == null
                ? List.<AvenantRequest.AssistanceInput>of()
                : request.getAssistances()) {
            if (input.getVehiculeIndex() == null
                    || input.getVehiculeIndex() < 0
                    || input.getVehiculeIndex() >= vehicules.size()) {
                throw new BadRequestException("L'assistance cible un vehicule invalide");
            }
            if (!Boolean.FALSE.equals(input.getEnabled())
                    && (input.getCompagnieAssistanceId() == null || input.getProduitAssistanceId() == null)) {
                throw new BadRequestException("La compagnie et le produit d'assistance sont obligatoires");
            }
        }
    }

    private List<AssistanceContratResponse> previewAvenantAssistances(
            Contrat contrat,
            List<Vehicule> vehicules,
            AvenantRequest request
    ) {
        List<AssistanceContratResponse> responses = new ArrayList<>();
        for (AvenantRequest.AssistanceInput input : request.getAssistances() == null
                ? List.<AvenantRequest.AssistanceInput>of()
                : request.getAssistances()) {
            if (Boolean.FALSE.equals(input.getEnabled())) {
                continue;
            }
            Vehicule vehicule = vehicules.get(input.getVehiculeIndex());
            responses.add(assistanceContratService.preview(
                    contrat,
                    vehicule,
                    toAssistanceUpsertRequest(input, request, vehicule.getId(), null)
            ));
        }
        return responses;
    }

    private List<AssistanceContratResponse> persistAvenantAssistances(
            Contrat contrat,
            List<Vehicule> vehicules,
            AvenantRequest request,
            Long mouvementContratId
    ) {
        List<AvenantRequest.AssistanceInput> inputs = request.getAssistances() == null
                ? List.of()
                : request.getAssistances();
        if (inputs.isEmpty()) {
            return List.of();
        }
        if (mouvementContratId == null) {
            throw new BadRequestException("Le mouvement de l'avenant est requis pour enregistrer l'assistance");
        }
        List<AssistanceContratResponse> responses = new ArrayList<>();
        for (AvenantRequest.AssistanceInput input : inputs) {
            if (input.getVehiculeIndex() == null
                    || input.getVehiculeIndex() < 0
                    || input.getVehiculeIndex() >= vehicules.size()) {
                throw new BadRequestException("L'assistance cible un vehicule invalide");
            }
            Vehicule vehicule = vehicules.get(input.getVehiculeIndex());
            if (Boolean.FALSE.equals(input.getEnabled())) {
                if (input.getAssistanceId() != null) {
                    assistanceContratService.deactivate(
                            contrat.getAgence().getId(),
                            contrat.getId(),
                            input.getAssistanceId()
                    );
                }
                continue;
            }
            if (input.getCompagnieAssistanceId() == null || input.getProduitAssistanceId() == null) {
                throw new BadRequestException("La compagnie et le produit d'assistance sont obligatoires");
            }
            responses.add(assistanceContratService.upsert(
                    contrat.getAgence().getId(),
                    contrat.getId(),
                    toAssistanceUpsertRequest(input, request, vehicule.getId(), mouvementContratId)
            ));
        }
        return responses;
    }

    private UpsertAssistanceContratRequest toAssistanceUpsertRequest(
            AvenantRequest.AssistanceInput input,
            AvenantRequest request,
            Long vehiculeId,
            Long mouvementContratId
    ) {
        UpsertAssistanceContratRequest assistanceRequest = new UpsertAssistanceContratRequest();
        assistanceRequest.setMouvementContratId(mouvementContratId);
        assistanceRequest.setVehiculeId(vehiculeId);
        assistanceRequest.setCompagnieAssistanceId(input.getCompagnieAssistanceId());
        assistanceRequest.setProduitAssistanceId(input.getProduitAssistanceId());
        assistanceRequest.setDateSouscription(input.getDateSouscription());
        assistanceRequest.setDateEffet(firstNonNull(input.getDateEffet(), request.getDateEffet()));
        assistanceRequest.setEcheanceCode(input.getEcheanceCode());
        assistanceRequest.setNumeroContratOuQuittance(input.getNumeroContratOuQuittance());
        assistanceRequest.setLibelleReleve(input.getLibelleReleve());
        assistanceRequest.setTypeQuittance(hasText(input.getTypeQuittance()) ? input.getTypeQuittance() : "AVENANT");
        return assistanceRequest;
    }

    private AvenantGraph resolveRetraitAvenant(Contrat contrat, TypeMouvementContrat typeMouvement, AvenantRequest request) {
        List<Vehicule> vehicules = selectedActiveVehicules(contrat, request.getVehiculeIds(), false);
        List<Remorque> remorques = selectedActiveRemorques(contrat, request.getRemorqueIds(), false);
        if (vehicules.isEmpty() && remorques.isEmpty()) {
            throw new BadRequestException("Selectionnez au moins un vehicule ou une remorque a retirer");
        }
        List<ContratGarantie> garanties = activeGarantiesForTargets(contrat, vehicules, remorques);
        return new AvenantGraph(contrat, typeMouvement, vehicules, remorques, garanties, NatureSnapshotMouvement.RETRAIT);
    }

    private AvenantGraph resolveExtensionRemorqueAvenant(Contrat contrat, TypeMouvementContrat typeMouvement, AvenantRequest request) {
        List<Remorque> remorques = selectedActiveRemorques(contrat, request.getRemorqueIds(), false);
        if (remorques.isEmpty()) {
            throw new BadRequestException("Selectionnez au moins une remorque pour l'extension");
        }
        List<ContratGarantie> garanties = activeGarantiesForTargets(contrat, List.of(), remorques);
        List<ContratGarantie> garantiesRestantes = garanties.stream()
                .map(garantie -> garantieRetourPrime(contrat, request, garantie))
                .toList();
        QuittanceCalculService.Resultat montants = calculerMontantsAvenant(
                contrat,
                typeMouvement,
                garantiesRestantes,
                List.of(),
                remorques,
                firstNonNull(request.getDateEffet(), contrat.getDateEffet())
        );
        return new AvenantGraph(
                contrat,
                typeMouvement,
                List.of(),
                remorques,
                garanties,
                NatureSnapshotMouvement.COURANT,
                montants,
                garantiesRestantes,
                List.of(),
                List.of()
        );
    }

    private AvenantGraph resolveResiliationAvenant(Contrat contrat, TypeMouvementContrat typeMouvement) {
        List<Vehicule> vehicules = activeVehicules(contrat);
        List<Remorque> remorques = activeRemorques(contrat);
        List<ContratGarantie> garanties = activeGaranties(contrat);
        return new AvenantGraph(contrat, typeMouvement, vehicules, remorques, garanties, NatureSnapshotMouvement.RETRAIT);
    }

    private AvenantGraph resolveResiliationEcheanceAvenant(Contrat contrat, TypeMouvementContrat typeMouvement) {
        return new AvenantGraph(contrat, typeMouvement, activeVehicules(contrat), activeRemorques(contrat), List.of(), NatureSnapshotMouvement.COURANT);
    }

    private AvenantGraph resolvePrecisionAvenant(Contrat contrat, TypeMouvementContrat typeMouvement, AvenantRequest request, boolean persist) {
        SelectionIds ids = precisionSelectionIds(request);
        List<Vehicule> vehicules = selectedActiveVehicules(contrat, ids.vehiculeIds(), false);
        List<Remorque> remorques = selectedActiveRemorques(contrat, ids.remorqueIds(), false);
        if (vehicules.isEmpty() && remorques.isEmpty()) {
            throw new BadRequestException("Selectionnez au moins un vehicule ou une remorque pour la precision");
        }
        applyPrecisionAttestations(typeMouvement, request, vehicules, remorques, false);
        return new AvenantGraph(contrat, typeMouvement, vehicules, remorques, List.of(), NatureSnapshotMouvement.AVANT);
    }

    private void applyPrecisionAttestations(
            TypeMouvementContrat typeMouvement,
            AvenantRequest request,
            List<Vehicule> vehicules,
            List<Remorque> remorques,
            boolean persist
    ) {
        if (!Boolean.TRUE.equals(typeMouvement.getConsommeAttestation())) {
            return;
        }
        Map<Long, String> attestationsVehicule = new HashMap<>();
        Map<Long, String> attestationsRemorque = new HashMap<>();
        for (AvenantRequest.TargetPrecision precision : request.getPrecisions() == null
                ? List.<AvenantRequest.TargetPrecision>of()
                : request.getPrecisions()) {
            if (precision.getVehiculeId() != null) {
                attestationsVehicule.put(precision.getVehiculeId(), precision.getNumeroAttestation());
            }
            if (precision.getRemorqueId() != null) {
                attestationsRemorque.put(precision.getRemorqueId(), precision.getNumeroAttestation());
            }
        }
        validateDuplicataTargetAttestations(vehicules, attestationsVehicule, "vehicule");
        validateDuplicataTargetAttestations(remorques, attestationsRemorque, "remorque");
        if (!persist) {
            return;
        }
        for (Vehicule vehicule : vehicules) {
            String numeroAttestation = vehicule.getId() == null ? null : attestationsVehicule.get(vehicule.getId());
            if (hasText(numeroAttestation)) {
                vehicule.setNumeroAttestation(numeroAttestation);
            }
        }
        for (Remorque remorque : remorques) {
            String numeroAttestation = remorque.getId() == null ? null : attestationsRemorque.get(remorque.getId());
            if (hasText(numeroAttestation)) {
                remorque.setNumeroAttestation(numeroAttestation);
            }
        }
    }

    private AvenantGraph resolveDuplicataAvenant(Contrat contrat, TypeMouvementContrat typeMouvement, AvenantRequest request, boolean persist) {
        List<Vehicule> vehicules = selectedActiveVehicules(contrat, request.getVehiculeIds(), true);
        List<Remorque> remorques = selectedActiveRemorques(contrat, request.getRemorqueIds(), true);
        applyDuplicataAttestations(typeMouvement, request, vehicules, remorques, false);
        return new AvenantGraph(contrat, typeMouvement, vehicules, remorques, List.of(), NatureSnapshotMouvement.AVANT);
    }

    private void applyDuplicataAttestations(
            TypeMouvementContrat typeMouvement,
            AvenantRequest request,
            List<Vehicule> vehicules,
            List<Remorque> remorques,
            boolean persist
    ) {
        if (!Boolean.TRUE.equals(typeMouvement.getConsommeAttestation())) {
            return;
        }
        Map<Long, String> attestationsVehicule = new HashMap<>();
        Map<Long, String> attestationsRemorque = new HashMap<>();
        for (AvenantRequest.TargetAttestation attestation : request.getAttestations() == null
                ? List.<AvenantRequest.TargetAttestation>of()
                : request.getAttestations()) {
            if (attestation.getVehiculeId() != null) {
                attestationsVehicule.put(attestation.getVehiculeId(), attestation.getNumeroAttestation());
            }
            if (attestation.getRemorqueId() != null) {
                attestationsRemorque.put(attestation.getRemorqueId(), attestation.getNumeroAttestation());
            }
        }
        validateDuplicataTargetAttestations(vehicules, attestationsVehicule, "vehicule");
        validateDuplicataTargetAttestations(remorques, attestationsRemorque, "remorque");
        if (!persist) {
            return;
        }
        for (Vehicule vehicule : vehicules) {
            String numeroAttestation = vehicule.getId() == null ? null : attestationsVehicule.get(vehicule.getId());
            if (hasText(numeroAttestation)) {
                vehicule.setNumeroAttestation(numeroAttestation);
            }
        }
        for (Remorque remorque : remorques) {
            String numeroAttestation = remorque.getId() == null ? null : attestationsRemorque.get(remorque.getId());
            if (hasText(numeroAttestation)) {
                remorque.setNumeroAttestation(numeroAttestation);
            }
        }
    }

    private void validateDuplicataTargetAttestations(List<?> targets, Map<Long, String> attestations, String label) {
        List<?> safeTargets = targets == null ? List.of() : targets;
        for (Object target : safeTargets) {
            Long id = null;
            Usage usage = null;
            if (target instanceof Vehicule vehicule) {
                id = vehicule.getId();
                usage = vehicule.getUsage();
            } else if (target instanceof Remorque remorque) {
                id = remorque.getId();
                usage = remorque.getUsage();
            }
            if (id == null || usage == null || !Boolean.TRUE.equals(usage.getConsommeAttestation())) {
                continue;
            }
            if (!hasText(attestations.get(id))) {
                throw new BadRequestException("Le numero d'attestation est obligatoire pour chaque " + label + " du duplicata");
            }
        }
    }

    private void applyAvenantCurrentState(AvenantGraph graph, AvenantRequest request) {
        String code = graph.typeMouvement().getCode() == null ? "" : graph.typeMouvement().getCode().trim().toUpperCase(Locale.ROOT);
        if ("RET_F".equals(code)) {
            desactiverTargets(graph.contrat(), graph.vehicules(), graph.remorques(), graph.garanties());
            return;
        }
        if ("RES_F".equals(code) || "RES_M".equals(code) || "ANN_M".equals(code)) {
            desactiverTargets(graph.contrat(), graph.vehicules(), graph.remorques(), graph.garanties());
            graph.contrat().setStatut(StatutContrat.CANCELLED);
            contratRepository.save(graph.contrat());
            return;
        }
        if ("PRI_F".equals(code) || "PRI_M".equals(code)) {
            appliquerPrecisionAvenant(graph.contrat(), request);
        }
        if ("DUP_F".equals(code) || "DUP_M".equals(code)) {
            applyDuplicataAttestations(graph.typeMouvement(), request, graph.vehicules(), graph.remorques(), true);
            vehiculeRepository.saveAll(graph.vehicules());
            remorqueRepository.saveAll(graph.remorques());
        }
        if ("CHV_M".equals(code)) {
            desactiverActifsHorsNouveaux(graph.contrat(), graph.vehicules(), graph.remorques(), graph.garanties());
        }
    }

    private void desactiverActifsHorsNouveaux(
            Contrat contrat,
            List<Vehicule> nouveauxVehicules,
            List<Remorque> nouvellesRemorques,
            List<ContratGarantie> nouvellesGaranties
    ) {
        Set<Long> nouveauxVehiculeIds = nouveauxVehicules.stream()
                .map(Vehicule::getId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        Set<Long> nouvellesGarantieIds = nouvellesGaranties.stream()
                .map(ContratGarantie::getId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());

        List<ContratGarantie> garantiesADesactiver = activeGaranties(contrat).stream()
                .filter(garantie -> garantie.getId() != null && !nouvellesGarantieIds.contains(garantie.getId()))
                .filter(garantie -> garantie.getRemorque() == null)
                .toList();
        for (ContratGarantie garantie : garantiesADesactiver) {
            garantie.setActif(false);
        }
        contratGarantieRepository.saveAll(garantiesADesactiver);

        List<Vehicule> vehiculesADesactiver = activeVehicules(contrat).stream()
                .filter(vehicule -> vehicule.getId() != null && !nouveauxVehiculeIds.contains(vehicule.getId()))
                .toList();
        for (Vehicule vehicule : vehiculesADesactiver) {
            vehicule.setActif(false);
        }
        vehiculeRepository.saveAll(vehiculesADesactiver);

        updateTargetCounts(contrat);
    }

    private void validateAvenantDates(Contrat contrat, AvenantRequest request) {
        LocalDate dateEffet = request.getDateEffet();
        LocalDate dateEcheance = contrat.getDateEcheance();
        if (dateEcheance != null && dateEffet.isAfter(dateEcheance)) {
            throw new BadRequestException("La date d'effet de l'avenant doit etre inferieure ou egale a sa date d'echeance");
        }
        if (contrat.getDateEffet() != null && dateEffet.isBefore(contrat.getDateEffet())) {
            throw new BadRequestException("La date d'effet de l'avenant ne peut pas etre avant la date d'effet du contrat");
        }
        if (contrat.getDateEcheance() != null && dateEffet.isAfter(contrat.getDateEcheance())) {
            throw new BadRequestException("La date d'effet de l'avenant ne peut pas etre apres l'echeance du contrat");
        }
    }

    private boolean isModificationGarantiesAvenant(AvenantRequest request) {
        String code = request != null && hasText(request.getCodeTypeMouvement())
                ? request.getCodeTypeMouvement().trim().toUpperCase(Locale.ROOT)
                : "";
        return "MOG_F".equals(code) || "MOG_M".equals(code) || "EXG_M".equals(code);
    }

    private boolean isPrecisionOrDuplicata(String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        return "PRI_F".equals(normalized)
                || "PRI_M".equals(normalized)
                || "DUP_F".equals(normalized)
                || "DUP_M".equals(normalized);
    }

    private AvenantModificationGraph resolveModificationGarantiesAvenant(Long agenceId, Long contratId, AvenantRequest request, boolean persist) {
        return resolveModificationGarantiesAvenant(agenceId, contratId, request, persist, null);
    }

    private AvenantModificationGraph resolveModificationGarantiesAvenantForPreview(
            Long agenceId,
            Long contratId,
            AvenantRequest request,
            Long mouvementId
    ) {
        if (mouvementId == null) {
            return resolveModificationGarantiesAvenant(agenceId, contratId, request, false);
        }
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        MouvementContrat mouvement = resolveRectifiableMovement(agenceId, contrat, mouvementId);
        if (request == null || !hasText(request.getCodeTypeMouvement())
                || !request.getCodeTypeMouvement().equalsIgnoreCase(mouvement.getTypeMouvement().getCode())) {
            throw new BadRequestException("Le type de l'avenant rectifie ne peut pas etre modifie");
        }
        List<ContratGarantie> garantiesAvant = mouvementGarantieRepository.findByMouvementContratId(mouvementId).stream()
                .filter(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.AVANT)
                .sorted(Comparator.comparing(MouvementGarantie::getId))
                .map(MouvementGarantie::getContratGarantie)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (garantiesAvant.isEmpty()) {
            throw new BadRequestException("Cet ancien avenant ne contient pas les snapshots AVANT requis pour la rectification");
        }
        return resolveModificationGarantiesAvenant(agenceId, contratId, request, false, garantiesAvant);
    }

    private AvenantModificationGraph resolveModificationGarantiesAvenant(
            Long agenceId,
            Long contratId,
            AvenantRequest request,
            boolean persist,
            List<ContratGarantie> anciennesGarantiesOverride
    ) {
        if (request == null || request.getDateEffet() == null) {
            throw new BadRequestException("La date d'effet de l'avenant est obligatoire");
        }
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        if (Boolean.TRUE.equals(contrat.getBrouillon()) || Boolean.TRUE.equals(contrat.getProspection()) || contrat.getStatut() != StatutContrat.ACTIVE) {
            throw new BadRequestException("Le contrat doit etre actif pour creer un avenant");
        }
        validateAvenantDates(contrat, request);
        TypeMouvementContrat typeMouvement = mouvementContratService.resolveTypeMouvementPourContrat(request.getCodeTypeMouvement(), contrat.getTypeContrat());
        if (!isModificationGarantiesAvenant(request)) {
            throw new BadRequestException("Le type d'avenant doit modifier les garanties");
        }
        if (request.getGaranties() == null || request.getGaranties().isEmpty()) {
            throw new BadRequestException("Au moins une garantie est obligatoire pour la modification");
        }
        List<Vehicule> vehicules = activeVehicules(contrat);
        List<Remorque> remorques = activeRemorques(contrat);
        List<ContratGarantie> anciennesGaranties = anciennesGarantiesOverride == null
                ? activeGaranties(contrat)
                : anciennesGarantiesOverride;
        if (vehicules.isEmpty() && remorques.isEmpty()) {
            throw new BadRequestException("Aucune cible active disponible pour cet avenant");
        }
        CreateContratRequest createRequest = avenantCreateRequest(contrat, request);
        List<ContratGarantie> preserved = "EXG_M".equalsIgnoreCase(request.getCodeTypeMouvement())
                ? anciennesGaranties : List.of();
        List<ContratGarantie> nouvellesGaranties = buildGarantiesPreview(createRequest, contrat, vehicules, remorques, preserved);
        if (nouvellesGaranties.isEmpty()) {
            throw new BadRequestException("Au moins une garantie est obligatoire pour la modification");
        }
        if ("EXG_M".equalsIgnoreCase(request.getCodeTypeMouvement())) {
            avenantExtensionGuaranteeValidator.validatePreservesExisting(
                    anciennesGaranties,
                    nouvellesGaranties
            );
        }
        List<ContratGarantie> anciennesGarantiesRestantes = anciennesGaranties.stream()
                .map(garantie -> garantieRetourPrime(contrat, request, garantie))
                .toList();
        List<ContratGarantie> nouvellesGarantiesRestantes = nouvellesGaranties.stream()
                .map(garantie -> garantieRetourPrime(contrat, request, garantie))
                .toList();
        QuittanceCalculService.Resultat manual = avenantManualQuittanceService.calculate(contrat, request);
        QuittanceCalculService.Resultat differentiel = manual;
        if (differentiel == null) {
            QuittanceCalculService.Resultat avant = calculerMontantsAvenant(
                    contrat, typeMouvement, anciennesGarantiesRestantes, vehicules, remorques,
                    firstNonNull(request.getDateEffet(), contrat.getDateEffet())
            );
            QuittanceCalculService.Resultat apres = calculerMontantsAvenant(
                    contrat, typeMouvement, nouvellesGarantiesRestantes, vehicules, remorques,
                    firstNonNull(request.getDateEffet(), contrat.getDateEffet())
            );
            differentiel = quittanceCalculService.differenceGaranties(apres, avant);
        }
        List<ContratGarantie> garantiesDifferentielles = garantiesDifferentielles(
                anciennesGarantiesRestantes,
                nouvellesGarantiesRestantes
        );
        List<QuittanceResponse.TargetSummary> targetSummaries = manual != null
                ? buildDifferentialTargetSummaries(manual, vehicules, remorques)
                : reconcileTargetSummaries(
                elementFacturableCibleService.calculerDifference(
                        contrat,
                        anciennesGarantiesRestantes,
                        nouvellesGarantiesRestantes,
                        vehicules,
                        remorques,
                        firstNonNull(request.getDateEffet(), contrat.getDateEffet())
                ),
                differentiel
        );
        if (persist) {
            for (ContratGarantie garantie : anciennesGaranties) {
                garantie.setActif(false);
            }
            contratGarantieRepository.saveAll(anciennesGaranties);
            nouvellesGaranties = replaceFinalGaranties(contrat, createRequest, vehicules, remorques, preserved);
        }
        return new AvenantModificationGraph(
                contrat,
                typeMouvement,
                vehicules,
                remorques,
                anciennesGaranties,
                nouvellesGaranties,
                differentiel,
                garantiesDifferentielles,
                targetSummaries
        );
    }

    private List<ContratGarantie> garantiesDifferentielles(
            List<ContratGarantie> anciennesGaranties,
            List<ContratGarantie> nouvellesGaranties
    ) {
        List<ContratGarantie> result = new ArrayList<>();
        Set<ContratGarantie> anciennesConsommees = new LinkedHashSet<>();
        for (ContratGarantie nouvelle : nouvellesGaranties == null ? List.<ContratGarantie>of() : nouvellesGaranties) {
            ContratGarantie ancienne = findMatchingGarantie(anciennesGaranties, nouvelle, anciennesConsommees);
            if (ancienne != null) {
                anciennesConsommees.add(ancienne);
            }
            BigDecimal prime = zeroIfNull(nouvelle.getPrime()).subtract(zeroIfNull(ancienne == null ? null : ancienne.getPrime()));
            result.add(copierGarantieAvecPrime(nouvelle, scale(prime)));
        }
        for (ContratGarantie ancienne : anciennesGaranties == null ? List.<ContratGarantie>of() : anciennesGaranties) {
            if (!anciennesConsommees.contains(ancienne)) {
                result.add(copierGarantieAvecPrime(ancienne, scale(zeroIfNull(ancienne.getPrime()).negate())));
            }
        }
        return result;
    }

    private ContratGarantie findMatchingGarantie(
            List<ContratGarantie> garanties,
            ContratGarantie cible,
            Set<ContratGarantie> exclude
    ) {
        for (ContratGarantie garantie : garanties == null ? List.<ContratGarantie>of() : garanties) {
            if (exclude.contains(garantie)) {
                continue;
            }
            if (sameGarantieCible(garantie, cible)) {
                return garantie;
            }
        }
        return null;
    }

    private boolean sameGarantieCible(ContratGarantie left, ContratGarantie right) {
        Long leftGarantieId = left.getGarantie() == null ? null : left.getGarantie().getId();
        Long rightGarantieId = right.getGarantie() == null ? null : right.getGarantie().getId();
        Long leftVehiculeId = left.getVehicule() == null ? null : left.getVehicule().getId();
        Long rightVehiculeId = right.getVehicule() == null ? null : right.getVehicule().getId();
        Long leftRemorqueId = left.getRemorque() == null ? null : left.getRemorque().getId();
        Long rightRemorqueId = right.getRemorque() == null ? null : right.getRemorque().getId();
        Long leftClientId = left.getClient() == null ? null : left.getClient().getId();
        Long rightClientId = right.getClient() == null ? null : right.getClient().getId();
        return java.util.Objects.equals(leftGarantieId, rightGarantieId)
                && java.util.Objects.equals(leftVehiculeId, rightVehiculeId)
                && java.util.Objects.equals(leftRemorqueId, rightRemorqueId)
                && java.util.Objects.equals(leftClientId, rightClientId);
    }

    private ContratGarantie copierGarantieAvecPrime(ContratGarantie source, BigDecimal prime) {
        return ContratGarantie.builder()
                .contrat(source.getContrat())
                .garantie(source.getGarantie())
                .vehicule(source.getVehicule())
                .remorque(source.getRemorque())
                .client(source.getClient())
                .ligneGrilleTarifaire(source.getLigneGrilleTarifaire())
                .modeSelectionne(source.getModeSelectionne())
                .sourceValeurSelectionnee(source.getSourceValeurSelectionnee())
                .formuleGarantiePersonne(source.getFormuleGarantiePersonne())
                .actif(source.getActif())
                .valeurVenale(source.getValeurVenale())
                .valeurNeuf(source.getValeurNeuf())
                .valeurGlace(source.getValeurGlace())
                .formule(source.getFormule())
                .montantDeces(source.getMontantDeces())
                .montantInvalidite(source.getMontantInvalidite())
                .montantFraisMedicaux(source.getMontantFraisMedicaux())
                .montantFraisHospitalisation(source.getMontantFraisHospitalisation())
                .montantFraisFuneraires(source.getMontantFraisFuneraires())
                .montantFraisChirurgie(source.getMontantFraisChirurgie())
                .accessoire(source.getAccessoire())
                .capital(source.getCapital())
                .taux(source.getTaux())
                .prime(prime)
                .tauxFranchise(source.getTauxFranchise())
                .franchiseMinimale(source.getFranchiseMinimale())
                .build();
    }

    private QuittanceCalculService.Resultat calculerMontantsAvenant(
            Contrat contrat,
            TypeMouvementContrat typeMouvement,
            List<ContratGarantie> garanties,
            List<Vehicule> vehicules,
            List<Remorque> remorques,
            LocalDate dateEffet
    ) {
        int fallbackCnpac = Math.max(1, (vehicules == null ? 0 : vehicules.size()) + (remorques == null ? 0 : remorques.size()));
        int unitesCnpac = quittanceCalculService.compterUnitesCnpac(garanties, fallbackCnpac);
        return quittanceCalculService.calculer(contrat, typeMouvement, garanties, unitesCnpac, dateEffet);
    }

    private List<QuittanceResponse.TargetSummary> buildDifferentialTargetSummaries(
            QuittanceCalculService.Resultat resultat,
            List<Vehicule> vehicules,
            List<Remorque> remorques
    ) {
        if (resultat == null || (vehicules == null || vehicules.isEmpty()) && (remorques == null || remorques.isEmpty())) {
            return List.of();
        }
        QuittanceCalculService.Ligne automobile = resultat.lignes().stream()
                .filter(ligne -> ligne.categorie() == CategorieQuittance.AUTOMOBILE)
                .findFirst()
                .orElse(null);
        QuittanceCalculService.Ligne corporel = resultat.lignes().stream()
                .filter(ligne -> ligne.categorie() == CategorieQuittance.CORPOREL)
                .findFirst()
                .orElse(null);
        QuittanceCalculService.Ligne evcat = resultat.lignes().stream()
                .filter(ligne -> ligne.categorie() == CategorieQuittance.EVCAT)
                .findFirst()
                .orElse(null);
        BigDecimal automobileNet = automobile == null ? BigDecimal.ZERO : automobile.primeNette();
        BigDecimal corporelNet = corporel == null ? BigDecimal.ZERO : corporel.primeNette();
        BigDecimal evcatNet = evcat == null ? BigDecimal.ZERO : evcat.primeNette();
        boolean vehicule = vehicules != null && !vehicules.isEmpty();
        return List.of(QuittanceResponse.TargetSummary.builder()
                .kind(vehicule ? "VEHICULE" : "REMORQUE")
                .vehiculeIndex(vehicule ? 0 : null)
                .remorqueIndex(vehicule ? null : 0)
                .primeNette(resultat.primeNette())
                .primeNetteHorsEvcat(scale(automobileNet.add(corporelNet)))
                .automobilePrimeNette(scale(automobileNet))
                .corporelPrimeNette(scale(corporelNet))
                .evcatPrimeNette(scale(evcatNet))
                .taxe(resultat.taxe())
                .taxeParafiscale(resultat.taxeParafiscale())
                .accessoire(resultat.accessoire())
                .cnpac(resultat.cnpac())
                .primeTotale(resultat.primeTotale())
                .build());
    }

    private List<QuittanceResponse.TargetSummary> differentialTargetSummaries(
            AvenantGraph graph,
            AvenantRequest request,
            QuittanceCalculService.Resultat resultat
    ) {
        if (graph == null || graph.garantiesAffichees() == null) {
            return List.of();
        }
        if ("CHV_M".equalsIgnoreCase(graph.typeMouvement().getCode())) {
            return buildDifferentialTargetSummaries(resultat, graph.vehicules(), graph.remorques());
        }
        return reconcileTargetSummaries(
                elementFacturableCibleService.calculerDifference(
                        graph.contrat(),
                        List.of(),
                        graph.garantiesAffichees(),
                        graph.vehicules(),
                        graph.remorques(),
                        firstNonNull(request.getDateEffet(), graph.contrat().getDateEffet())
                ),
                resultat
        );
    }

    private List<QuittanceResponse.TargetSummary> reconcileTargetSummaries(
            List<QuittanceResponse.TargetSummary> summaries,
            QuittanceCalculService.Resultat resultat
    ) {
        if (summaries == null || summaries.isEmpty() || resultat == null) {
            return summaries == null ? List.of() : summaries;
        }
        List<QuittanceResponse.TargetSummary> reconciled = new ArrayList<>(summaries);
        QuittanceResponse.TargetSummary last = reconciled.get(reconciled.size() - 1);
        BigDecimal automobile = lignePrime(resultat, CategorieQuittance.AUTOMOBILE);
        BigDecimal corporel = lignePrime(resultat, CategorieQuittance.CORPOREL);
        BigDecimal evcat = lignePrime(resultat, CategorieQuittance.EVCAT);
        last.setPrimeNette(adjustLast(reconciled, QuittanceResponse.TargetSummary::getPrimeNette, resultat.primeNette()));
        last.setPrimeNetteHorsEvcat(adjustLast(
                reconciled,
                QuittanceResponse.TargetSummary::getPrimeNetteHorsEvcat,
                scale(automobile.add(corporel))
        ));
        last.setAutomobilePrimeNette(adjustLast(reconciled, QuittanceResponse.TargetSummary::getAutomobilePrimeNette, automobile));
        last.setCorporelPrimeNette(adjustLast(reconciled, QuittanceResponse.TargetSummary::getCorporelPrimeNette, corporel));
        last.setEvcatPrimeNette(adjustLast(reconciled, QuittanceResponse.TargetSummary::getEvcatPrimeNette, evcat));
        last.setTaxe(adjustLast(reconciled, QuittanceResponse.TargetSummary::getTaxe, resultat.taxe()));
        last.setTaxeParafiscale(adjustLast(reconciled, QuittanceResponse.TargetSummary::getTaxeParafiscale, resultat.taxeParafiscale()));
        last.setAccessoire(adjustLast(reconciled, QuittanceResponse.TargetSummary::getAccessoire, resultat.accessoire()));
        last.setCnpac(adjustLast(reconciled, QuittanceResponse.TargetSummary::getCnpac, resultat.cnpac()));
        last.setPrimeTotale(adjustLast(reconciled, QuittanceResponse.TargetSummary::getPrimeTotale, resultat.primeTotale()));
        return reconciled;
    }

    private BigDecimal adjustLast(
            List<QuittanceResponse.TargetSummary> summaries,
            java.util.function.Function<QuittanceResponse.TargetSummary, BigDecimal> getter,
            BigDecimal expected
    ) {
        BigDecimal preceding = summaries.stream()
                .limit(Math.max(0, summaries.size() - 1L))
                .map(getter)
                .map(this::zeroIfNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return scale(zeroIfNull(expected).subtract(preceding));
    }

    private BigDecimal lignePrime(QuittanceCalculService.Resultat resultat, CategorieQuittance categorie) {
        return resultat.lignes().stream()
                .filter(ligne -> ligne.categorie() == categorie)
                .map(QuittanceCalculService.Ligne::primeNette)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }

    private void replaceMovementTargetSummaries(
            QuittanceResponse quittance,
            List<QuittanceResponse.TargetSummary> summaries,
            Contrat contrat,
            List<Vehicule> vehicules,
            List<Remorque> remorques
    ) {
        if (quittance == null || quittance.getElementFacturableId() == null) {
            return;
        }
        ElementFacturable element = elementFacturableRepository.findById(quittance.getElementFacturableId())
                .orElseThrow(() -> new ResourceNotFoundException("ElementFacturable", quittance.getElementFacturableId()));
        elementFacturableCibleRepository.deleteByElementFacturableId(element.getId());
        elementFacturableCibleRepository.flush();
        elementFacturableCibleService.genererDepuisResumes(element, contrat, summaries, vehicules, remorques);
        quittance.setTargetSummaries(summaries == null ? List.of() : summaries);
    }

    private QuittanceCalculService.Resultat calculerRetourPrime(AvenantGraph graph, AvenantRequest request) {
        String code = graph.typeMouvement().getCode() == null ? "" : graph.typeMouvement().getCode().trim().toUpperCase(Locale.ROOT);
        if (!"RET_F".equals(code) && !"RES_F".equals(code) && !"RES_M".equals(code) && !"ANN_M".equals(code)) {
            return null;
        }
        List<ContratGarantie> garantiesRetour = graph.garanties().stream()
                .map(garantie -> garantieRetourPrime(graph.contrat(), request, garantie))
                .toList();
        return calculerMontantsAvenant(
                graph.contrat(), graph.typeMouvement(), garantiesRetour, graph.vehicules(), graph.remorques(),
                firstNonNull(request.getDateEffet(), graph.contrat().getDateEffet()));
    }

    private List<ContratGarantie> garantiesRetourDifferentielles(AvenantGraph graph, AvenantRequest request) {
        return graph.garanties().stream()
                .map(garantie -> garantieRetourPrime(graph.contrat(), request, garantie))
                .map(garantie -> copierGarantieAvecPrime(garantie, scale(zeroIfNull(garantie.getPrime()).negate())))
                .toList();
    }

    private List<QuittanceResponse.TargetSummary> returnTargetSummaries(
            AvenantGraph graph,
            AvenantRequest request,
            QuittanceCalculService.Resultat resultat
    ) {
        List<ContratGarantie> restantes = graph.garanties().stream()
                .map(garantie -> garantieRetourPrime(graph.contrat(), request, garantie))
                .toList();
        return reconcileTargetSummaries(
                elementFacturableCibleService.calculerDifference(
                        graph.contrat(), restantes, List.of(), graph.vehicules(), graph.remorques(),
                        firstNonNull(request.getDateEffet(), graph.contrat().getDateEffet())
                ),
                resultat
        );
    }

    private ContratGarantie garantieRetourPrime(Contrat contrat, AvenantRequest request, ContratGarantie source) {
        BigDecimal primeRetour = primeRetourPrime(contrat, request, source);
        return ContratGarantie.builder()
                .contrat(source.getContrat())
                .garantie(source.getGarantie())
                .vehicule(source.getVehicule())
                .remorque(source.getRemorque())
                .client(source.getClient())
                .ligneGrilleTarifaire(source.getLigneGrilleTarifaire())
                .modeSelectionne(source.getModeSelectionne())
                .sourceValeurSelectionnee(source.getSourceValeurSelectionnee())
                .formuleGarantiePersonne(source.getFormuleGarantiePersonne())
                .actif(source.getActif())
                .valeurVenale(source.getValeurVenale())
                .valeurNeuf(source.getValeurNeuf())
                .valeurGlace(source.getValeurGlace())
                .formule(source.getFormule())
                .montantDeces(source.getMontantDeces())
                .montantInvalidite(source.getMontantInvalidite())
                .montantFraisMedicaux(source.getMontantFraisMedicaux())
                .montantFraisHospitalisation(source.getMontantFraisHospitalisation())
                .montantFraisFuneraires(source.getMontantFraisFuneraires())
                .montantFraisChirurgie(source.getMontantFraisChirurgie())
                .accessoire(source.getAccessoire())
                .capital(source.getCapital())
                .taux(source.getTaux())
                .prime(primeRetour)
                .tauxFranchise(source.getTauxFranchise())
                .franchiseMinimale(source.getFranchiseMinimale())
                .build();
    }

    private BigDecimal primeRetourPrime(Contrat contrat, AvenantRequest request, ContratGarantie garantie) {
        return calculGarantieService.calculerPrimePeriodeRestante(
                contrat,
                garantie,
                firstNonNull(request.getDateEffet(), contrat.getDateEffet())
        );
    }

    private MouvementContratRequest toMouvementRequest(AvenantRequest request, Contrat contrat) {
        MouvementContratRequest mouvementRequest = new MouvementContratRequest();
        mouvementRequest.setCodeTypeMouvement(request.getCodeTypeMouvement());
        mouvementRequest.setNumeroMouvement(request.getNumeroMouvement());
        mouvementRequest.setDateEffet(request.getDateEffet());
        mouvementRequest.setDateEcheance(contrat.getDateEcheance());
        mouvementRequest.setNotes(request.getNotes());
        mouvementRequest.setLibelleReleve(request.getLibelleReleve());
        return mouvementRequest;
    }

    private AvenantTargets buildAvenantTargetsPreview(Contrat contrat, AvenantRequest request) {
        return buildAvenantTargetsPreview(contrat, request,
                contrat.getTypeContrat() == TypeContrat.CONVENTION ? activeVehicules(contrat) : List.of());
    }

    private AvenantTargets buildAvenantTargetsPreview(Contrat contrat, AvenantRequest request, List<Vehicule> crmSources) {
        inheritConventionAvenantVehicleUsage(contrat, request);
        inheritConventionAvenantVehicleCrm(contrat, request, crmSources);
        CreateContratRequest previewRequest = avenantCreateRequest(contrat, request);
        LocalDate dateEffetCible = firstNonNull(request.getDateEffet(), contrat.getDateEffet());
        List<Vehicule> vehicules = buildVehiculesPreview(
                previewRequest,
                contrat,
                contrat.getUsage(),
                dateEffetCible,
                contrat.getDateEcheance()
        );
        List<Remorque> remorques = buildRemorquesPreview(
                previewRequest,
                contrat,
                contrat.getUsage(),
                dateEffetCible,
                contrat.getDateEcheance()
        );
        List<ContratGarantie> garanties = buildGarantiesPreview(previewRequest, contrat, vehicules, remorques);
        return new AvenantTargets(vehicules, remorques, garanties);
    }

    private AvenantTargets persistAvenantTargets(Contrat contrat, AvenantRequest request) {
        return persistAvenantTargets(contrat, request,
                contrat.getTypeContrat() == TypeContrat.CONVENTION ? activeVehicules(contrat) : List.of());
    }

    private AvenantTargets persistAvenantTargets(Contrat contrat, AvenantRequest request, List<Vehicule> crmSources) {
        inheritConventionAvenantVehicleUsage(contrat, request);
        inheritConventionAvenantVehicleCrm(contrat, request, crmSources);
        List<Vehicule> vehicules = new ArrayList<>();
        for (CreateContratRequest.VehiculeInput input : request.getVehicules() == null ? List.<CreateContratRequest.VehiculeInput>of() : request.getVehicules()) {
            validateDraftVehiculeInput(contrat, input, false);
            Vehicule vehicule = new Vehicule();
            vehicule.setContrat(contrat);
            applyVehiculeInput(contrat, vehicule, input);
            vehicule.setDateEffet(firstNonNull(request.getDateEffet(), contrat.getDateEffet()));
            vehicule.setDateEcheance(contrat.getDateEcheance());
            vehicule.setActif(true);
            vehicule = vehiculeRepository.save(vehicule);
            vehicules.add(vehicule);
            contrat.getVehicules().add(vehicule);
        }

        List<Remorque> remorques = new ArrayList<>();
        for (CreateContratRequest.RemorqueInput input : request.getRemorques() == null ? List.<CreateContratRequest.RemorqueInput>of() : request.getRemorques()) {
            validateDraftRemorqueInput(input);
            Remorque remorque = new Remorque();
            remorque.setContrat(contrat);
            applyRemorqueInput(contrat, remorque, input);
            remorque.setDateEffet(firstNonNull(request.getDateEffet(), contrat.getDateEffet()));
            remorque.setDateEcheance(contrat.getDateEcheance());
            remorque.setActif(true);
            remorque = remorqueRepository.save(remorque);
            remorques.add(remorque);
            contrat.getRemorques().add(remorque);
        }

        CreateContratRequest createRequest = avenantCreateRequest(contrat, request);
        List<ContratGarantie> garanties = replaceFinalGaranties(contrat, createRequest, vehicules, remorques);
        updateTargetCounts(contrat);
        return new AvenantTargets(vehicules, remorques, garanties);
    }

    private void inheritConventionAvenantVehicleCrm(Contrat contrat, AvenantRequest request, List<Vehicule> sources) {
        if (contrat.getTypeContrat() != TypeContrat.CONVENTION
                || request.getVehicules() == null || request.getVehicules().isEmpty()) {
            return;
        }
        String crm = Boolean.TRUE.equals(contrat.getCrmPartage()) ? blankToNull(contrat.getCrmPartageValeur()) : null;
        if (crm == null) {
            Set<String> values = new LinkedHashSet<>();
            sources.forEach(vehicle -> values.add(blankToNull(vehicle.getCrm())));
            if (values.size() > 1) {
                throw new BadRequestException("Plusieurs CRM existent sur le contrat convention. Le CRM a reprendre doit etre clarifie sur le contrat.");
            }
            crm = values.isEmpty() ? null : values.iterator().next();
        }
        for (CreateContratRequest.VehiculeInput vehicle : request.getVehicules()) {
            if (vehicle == null) {
                throw new BadRequestException("Vehicule obligatoire");
            }
            vehicle.setCrm(crm);
        }
    }

    private void inheritConventionAvenantVehicleUsage(Contrat contrat, AvenantRequest request) {
        if (contrat.getTypeContrat() != TypeContrat.CONVENTION
                || request.getVehicules() == null || request.getVehicules().isEmpty()) {
            return;
        }
        if (contrat.getUsage() == null) {
            throw new BadRequestException("L'usage du contrat convention doit etre renseigne avant de creer cet avenant");
        }
        Long usageId = contrat.getUsage().getId();
        for (CreateContratRequest.VehiculeInput vehicle : request.getVehicules()) {
            if (vehicle == null) {
                throw new BadRequestException("Vehicule obligatoire");
            }
            if (vehicle.getUsageId() != null && !usageId.equals(vehicle.getUsageId())) {
                throw new BadRequestException("L'usage du vehicule doit correspondre a l'usage du contrat convention");
            }
            vehicle.setUsageId(usageId);
        }
    }

    private CreateContratRequest avenantCreateRequest(Contrat contrat, AvenantRequest request) {
        CreateContratRequest createRequest = new CreateContratRequest();
        createRequest.setAgenceId(contrat.getAgence().getId());
        createRequest.setTypeContrat(contrat.getTypeContrat());
        createRequest.setCompagnieAssuranceId(contrat.getCompagnieAssurance() != null ? contrat.getCompagnieAssurance().getId() : null);
        createRequest.setGrilleTarifaireId(contrat.getGrilleTarifaire() != null ? contrat.getGrilleTarifaire().getId() : null);
        createRequest.setUsageId(contrat.getUsage() != null ? contrat.getUsage().getId() : null);
        createRequest.setDateEffet(request.getDateEffet());
        createRequest.setDateEcheance(contrat.getDateEcheance());
        Boolean saisiePrimeNette = createAmendmentPrimeSetting(contrat, request);
        createRequest.setModeSaisieGaranties(contrat.getTypeContrat() == TypeContrat.PARTICULIER
                ? Boolean.TRUE.equals(saisiePrimeNette) ? ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE
                : ModeSaisieGarantieContrat.MANUELLE : contrat.getModeSaisieGaranties());
        createRequest.setSaisiePrimeNette(saisiePrimeNette);
        createRequest.setTauxRc(contrat.getTauxRc());
        createRequest.setCrmPartage(contrat.getCrmPartage());
        createRequest.setCrmPartageValeur(contrat.getCrmPartageValeur());
        normalizeAvenantTargetEcheances(contrat, request);
        createRequest.setVehicules(request.getVehicules());
        createRequest.setRemorques(request.getRemorques());
        createRequest.setGaranties(request.getGaranties());
        return createRequest;
    }

    private Boolean createAmendmentPrimeSetting(Contrat contrat, AvenantRequest request) {
        if (contrat.getTypeContrat() != TypeContrat.PARTICULIER) {
            if (Boolean.TRUE.equals(request.getSaisiePrimeNette())) {
                throw new BadRequestException("La saisie des primes par garantie est reservee aux contrats particuliers.");
            }
            return contrat.getSaisiePrimeNette();
        }
        return request.getSaisiePrimeNette() != null ? request.getSaisiePrimeNette()
                : Boolean.TRUE.equals(contrat.getSaisiePrimeNette());
    }

    private Contrat garantiePricingContext(Contrat contrat, CreateContratRequest request) {
        if (contrat.getTypeContrat() != TypeContrat.PARTICULIER || request.getSaisiePrimeNette() == null) {
            return contrat;
        }
        return primeEntryContext(contrat, Boolean.TRUE.equals(request.getSaisiePrimeNette()));
    }

    private Contrat primeEntryContext(Contrat contrat, boolean enabled) {
        // Pricing overrides must not dirty the managed contract during preview.
        Contrat context = new Contrat();
        org.springframework.beans.BeanUtils.copyProperties(contrat, context);
        context.setSaisiePrimeNette(enabled);
        context.setModeSaisieGaranties(enabled
                ? ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE : ModeSaisieGarantieContrat.MANUELLE);
        return context;
    }

    private ContratGarantie preservedGarantie(List<ContratGarantie> preserved, Garantie garantie,
            Vehicule vehicule, Remorque remorque, Client client) {
        ContratGarantie target = ContratGarantie.builder().garantie(garantie).vehicule(vehicule)
                .remorque(remorque).client(client).build();
        return preserved.stream().filter(existing -> sameGarantieCible(existing, target)).findFirst().orElse(null);
    }

    private void normalizeAvenantTargetEcheances(Contrat contrat, AvenantRequest request) {
        LocalDate dateEcheance = contrat.getDateEcheance();
        for (CreateContratRequest.VehiculeInput vehicule : request.getVehicules() == null ? List.<CreateContratRequest.VehiculeInput>of() : request.getVehicules()) {
            vehicule.setDateEcheance(dateEcheance);
        }
        for (CreateContratRequest.RemorqueInput remorque : request.getRemorques() == null ? List.<CreateContratRequest.RemorqueInput>of() : request.getRemorques()) {
            remorque.setDateEcheance(dateEcheance);
        }
    }

    private List<Vehicule> selectedActiveVehicules(Contrat contrat, List<Long> ids, boolean defaultAllWhenEmpty) {
        if ((ids == null || ids.isEmpty()) && defaultAllWhenEmpty) {
            return activeVehicules(contrat);
        }
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<Long> expected = new LinkedHashSet<>(ids);
        List<Vehicule> selected = vehiculeRepository.findByContratIdAndIdIn(contrat.getId(), ids).stream()
                .filter(item -> item.getActif() == null || Boolean.TRUE.equals(item.getActif()))
                .toList();
        Set<Long> found = selected.stream().map(Vehicule::getId).collect(java.util.stream.Collectors.toSet());
        if (!found.containsAll(expected)) {
            throw new BadRequestException("Un ou plusieurs vehicules selectionnes sont invalides ou deja retires");
        }
        return selected;
    }

    private List<Remorque> selectedActiveRemorques(Contrat contrat, List<Long> ids, boolean defaultAllWhenEmpty) {
        if ((ids == null || ids.isEmpty()) && defaultAllWhenEmpty) {
            return activeRemorques(contrat);
        }
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<Long> expected = new LinkedHashSet<>(ids);
        List<Remorque> selected = remorqueRepository.findByContratIdAndIdIn(contrat.getId(), ids).stream()
                .filter(item -> item.getActif() == null || Boolean.TRUE.equals(item.getActif()))
                .toList();
        Set<Long> found = selected.stream().map(Remorque::getId).collect(java.util.stream.Collectors.toSet());
        if (!found.containsAll(expected)) {
            throw new BadRequestException("Une ou plusieurs remorques selectionnees sont invalides ou deja retirees");
        }
        return selected;
    }

    private List<ContratGarantie> activeGarantiesForTargets(Contrat contrat, List<Vehicule> vehicules, List<Remorque> remorques) {
        Set<Long> vehiculeIds = vehicules.stream().map(Vehicule::getId).collect(java.util.stream.Collectors.toSet());
        Set<Long> remorqueIds = remorques.stream().map(Remorque::getId).collect(java.util.stream.Collectors.toSet());
        return activeGaranties(contrat).stream()
                .filter(garantie -> (garantie.getVehicule() != null && vehiculeIds.contains(garantie.getVehicule().getId()))
                        || (garantie.getRemorque() != null && remorqueIds.contains(garantie.getRemorque().getId())))
                .toList();
    }

    private void desactiverTargets(Contrat contrat, List<Vehicule> vehicules, List<Remorque> remorques, List<ContratGarantie> garanties) {
        for (ContratGarantie garantie : garanties) {
            garantie.setActif(false);
        }
        contratGarantieRepository.saveAll(garanties);
        for (Vehicule vehicule : vehicules) {
            vehicule.setActif(false);
        }
        vehiculeRepository.saveAll(vehicules);
        for (Remorque remorque : remorques) {
            remorque.setActif(false);
        }
        remorqueRepository.saveAll(remorques);
        updateTargetCounts(contrat);
    }

    private void appliquerPrecisionAvenant(Contrat contrat, AvenantRequest request) {
        if (request.getPrecisions() == null || request.getPrecisions().isEmpty()) {
            return;
        }
        for (AvenantRequest.TargetPrecision precision : request.getPrecisions()) {
            if (precision.getVehiculeId() != null) {
                Vehicule vehicule = selectedActiveVehicules(contrat, List.of(precision.getVehiculeId()), false).get(0);
                if (hasText(precision.getImmatriculation())) {
                    vehicule.setImmatriculation(precision.getImmatriculation());
                }
                if (hasText(precision.getImmatriculationProvisoire())) {
                    vehicule.setImmatriculationProvisoire(precision.getImmatriculationProvisoire());
                }
                if (hasText(precision.getNumeroAttestation())) {
                    vehicule.setNumeroAttestation(precision.getNumeroAttestation());
                }
                vehiculeRepository.save(vehicule);
            }
            if (precision.getRemorqueId() != null) {
                Remorque remorque = selectedActiveRemorques(contrat, List.of(precision.getRemorqueId()), false).get(0);
                if (hasText(precision.getImmatriculation())) {
                    remorque.setImmatriculation(precision.getImmatriculation());
                }
                if (hasText(precision.getNumeroAttestation())) {
                    remorque.setNumeroAttestation(precision.getNumeroAttestation());
                }
                remorqueRepository.save(remorque);
            }
        }
    }

    private SelectionIds precisionSelectionIds(AvenantRequest request) {
        Set<Long> vehiculeIds = new LinkedHashSet<>(request.getVehiculeIds() == null ? List.of() : request.getVehiculeIds());
        Set<Long> remorqueIds = new LinkedHashSet<>(request.getRemorqueIds() == null ? List.of() : request.getRemorqueIds());
        for (AvenantRequest.TargetPrecision precision : request.getPrecisions() == null ? List.<AvenantRequest.TargetPrecision>of() : request.getPrecisions()) {
            if (precision.getVehiculeId() != null) {
                vehiculeIds.add(precision.getVehiculeId());
            }
            if (precision.getRemorqueId() != null) {
                remorqueIds.add(precision.getRemorqueId());
            }
        }
        return new SelectionIds(new ArrayList<>(vehiculeIds), new ArrayList<>(remorqueIds));
    }

    private List<Vehicule> activeVehicules(Contrat contrat) {
        return vehiculeRepository.findActiveByContratIdOrderByCreatedAtAsc(contrat.getId());
    }

    private void validateRenewalSource(Contrat source, ModeTermeRenouvellement modeTerme) {
        if (source.getStatut() != StatutContrat.ACTIVE
                || Boolean.TRUE.equals(source.getBrouillon())
                || Boolean.TRUE.equals(source.getProspection())) {
            throw new BadRequestException("Seul un contrat actif peut être renouvelé");
        }
        if (Boolean.TRUE.equals(source.getRenouvele())) {
            throw new BadRequestException("Le contrat est déjà renouvelé");
        }
        if (!"renouvelable".equalsIgnoreCase(blankToNull(source.getTypeRenouvellement()))
                || (source.getUsage() != null && Boolean.TRUE.equals(source.getUsage().getFermeUniquement()))) {
            throw new BadRequestException("Ce contrat n'est pas renouvelable");
        }
        if (source.getDateEcheance() == null) {
            throw new BadRequestException("La date d'échéance du contrat est obligatoire");
        }
        ModeTermeRenouvellement resolvedMode = modeTerme == null
                ? ModeTermeRenouvellement.CABINET
                : modeTerme;
        if (resolvedMode == ModeTermeRenouvellement.COMPAGNIE && !renewalPolicy.isCompanyTermEligible(source)) {
            throw new BadRequestException("Le terme compagnie est réservé aux échéances trimestrielles de fin de mois");
        }
    }

    private void enforceRenewalPeriod(Contrat contrat, CreateContratRequest request) {
        if (contrat.getContratOrigine() == null) {
            return;
        }
        request.setDateEffet(contrat.getDateEffet());
        request.setDateEcheance(contrat.getDateEcheance());
        request.setEcheance(contrat.getEcheance());
        for (CreateContratRequest.VehiculeInput input : request.getVehicules() == null
                ? List.<CreateContratRequest.VehiculeInput>of()
                : request.getVehicules()) {
            enforceRenewalPeriod(contrat, input);
        }
        for (CreateContratRequest.RemorqueInput input : request.getRemorques() == null
                ? List.<CreateContratRequest.RemorqueInput>of()
                : request.getRemorques()) {
            enforceRenewalPeriod(contrat, input);
        }
    }

    private void enforceRenewalPeriod(Contrat contrat, CreateContratRequest.VehiculeInput input) {
        if (contrat.getContratOrigine() != null && input != null) {
            input.setDateEffet(contrat.getDateEffet());
            input.setDateEcheance(contrat.getDateEcheance());
        }
    }

    private void enforceRenewalPeriod(Contrat contrat, CreateContratRequest.RemorqueInput input) {
        if (contrat.getContratOrigine() != null && input != null) {
            input.setDateEffet(contrat.getDateEffet());
            input.setDateEcheance(contrat.getDateEcheance());
        }
    }

    private CreateContratRequest buildRenewalDraftRequest(
            Contrat source,
            ModeTermeRenouvellement modeTerme
    ) {
        LocalDate dateEffet = source.getDateEcheance().plusDays(1);
        LocalDate dateEcheance = source.getDateEcheance().plusYears(1);
        List<Vehicule> vehicules = activeVehicules(source);
        List<Remorque> remorques = activeRemorques(source);
        Map<Long, Integer> vehiculeIndexes = new HashMap<>();
        Map<Long, Integer> remorqueIndexes = new HashMap<>();
        for (int index = 0; index < vehicules.size(); index++) {
            vehiculeIndexes.put(vehicules.get(index).getId(), index);
        }
        for (int index = 0; index < remorques.size(); index++) {
            remorqueIndexes.put(remorques.get(index).getId(), index);
        }

        CreateContratRequest request = new CreateContratRequest();
        request.setAgenceId(source.getAgence().getId());
        request.setCompagnieAssuranceId(source.getCompagnieAssurance() == null ? null : source.getCompagnieAssurance().getId());
        request.setConventionId(source.getConvention() == null ? null : source.getConvention().getId());
        request.setUsageId(source.getUsage() == null ? null : source.getUsage().getId());
        request.setGrilleTarifaireId(source.getGrilleTarifaire() == null ? null : source.getGrilleTarifaire().getId());
        request.setTypeContrat(source.getTypeContrat());
        request.setNumeroPolice(source.getNumeroPolice());
        request.setDateEffet(dateEffet);
        request.setDateEcheance(dateEcheance);
        request.setEcheance(source.getEcheance());
        request.setTypeRenouvellement(source.getTypeRenouvellement());
        request.setModeTermeRenouvellement(modeTerme);
        request.setModePaiement(source.getModePaiement());
        request.setModeReglement(source.getModeReglement());
        request.setNumeroBonCommande(source.getNumeroBonCommande());
        request.setMontantBulletin(source.getMontantBulletin());
        request.setTypePayeurPrime(source.getTypePayeurPrime());
        request.setPayeurPrimeClientId(source.getPayeurPrime() == null ? null : source.getPayeurPrime().getId());
        request.setGroupeFacturationId(source.getGroupeFacturation() == null ? null : source.getGroupeFacturation().getId());
        request.setModeFacturation(source.getModeFacturation());
        request.setPeriodicite(source.getPeriodicite());
        request.setFractionnement(source.getFractionnement());
        request.setTauxRc(source.getTauxRc());
        request.setReductionSaharienne(source.getReductionSaharienne());
        request.setJustificatifSahara(source.getJustificatifSahara());
        request.setModeSaisieGaranties(source.getModeSaisieGaranties());
        request.setSaisiePrimeNette(source.getSaisiePrimeNette());
        request.setNombreVehicules(vehicules.size());
        request.setNombreRemorques(remorques.size());
        request.setProspection(false);
        request.setAssistance(source.getAssistance());
        request.setCrmPartage(source.getCrmPartage());
        request.setCrmPartageValeur(source.getCrmPartageValeur());
        request.setNotes(source.getNotes());

        request.setClients(source.getClients().stream().map(link -> {
            CreateContratRequest.ClientInput input = new CreateContratRequest.ClientInput();
            input.setClientId(link.getClient().getId());
            input.setRole(link.getRole());
            input.setPrincipalPourRole(Boolean.TRUE.equals(link.getPrincipalPourRole()));
            return input;
        }).toList());
        request.setVehicules(vehicules.stream()
                .map(vehicule -> toRenewalVehiculeInput(vehicule, dateEffet, dateEcheance))
                .toList());
        request.setRemorques(remorques.stream()
                .map(remorque -> toRenewalRemorqueInput(remorque, dateEffet, dateEcheance))
                .toList());
        request.setGaranties(activeGaranties(source).stream()
                .filter(garantie -> garantie.getVehicule() == null
                        || vehiculeIndexes.containsKey(garantie.getVehicule().getId()))
                .filter(garantie -> garantie.getRemorque() == null
                        || remorqueIndexes.containsKey(garantie.getRemorque().getId()))
                .map(garantie -> toRenewalGarantieInput(garantie, vehiculeIndexes, remorqueIndexes))
                .toList());

        if (source.getTypeContrat() == TypeContrat.PARTICULIER) {
            QuittanceResponse sourceQuittance = buildQuittanceGenerale(source, true);
            if (sourceQuittance != null && sourceQuittance.getLignes() != null) {
                request.setQuittances(sourceQuittance.getLignes().stream()
                        .map(this::toRenewalQuittanceInput)
                        .toList());
            }
        }
        return request;
    }

    private CreateContratRequest.VehiculeInput toRenewalVehiculeInput(
            Vehicule source,
            LocalDate dateEffet,
            LocalDate dateEcheance
    ) {
        CreateContratRequest.VehiculeInput input = new CreateContratRequest.VehiculeInput();
        input.setTypeVehicule(source.getTypeVehicule());
        input.setUsageId(source.getUsage() == null ? null : source.getUsage().getId());
        input.setMarqueId(source.getMarque() == null ? null : source.getMarque().getId());
        input.setCarrosserieId(source.getCarrosserie() == null ? null : source.getCarrosserie().getId());
        input.setCategorieTransportId(source.getCategorieTransport() == null ? null : source.getCategorieTransport().getId());
        input.setImmatriculation(source.getImmatriculation());
        input.setImmatriculationProvisoire(source.getImmatriculationProvisoire());
        input.setCarburant(source.getCarburant());
        input.setPuissanceFiscale(source.getPuissanceFiscale());
        input.setCylindree(source.getCylindree());
        input.setNombrePlaces(source.getNombrePlaces());
        input.setSousClasse(source.getSousClasse());
        input.setPtc(source.getPtc());
        input.setDatePremiereCirculation(source.getDatePremiereCirculation());
        input.setDateExpirationCarteGrise(source.getDateExpirationCarteGrise());
        input.setDateEffet(dateEffet);
        input.setDateEcheance(dateEcheance);
        input.setCrm(source.getCrm());
        input.setCoefficientProrata(source.getCoefficientProrata());
        input.setRemorque(source.getRemorque());
        input.setValeurVenale(source.getValeurVenale());
        input.setValeurNeuf(source.getValeurNeuf());
        input.setValeurGlace(source.getValeurGlace());
        input.setOrganismeCredit(source.getOrganismeCredit());
        input.setNomOrganismeCredit(source.getNomOrganismeCredit());
        input.setMontantCredit(source.getMontantCredit());
        input.setDateFinCredit(source.getDateFinCredit());
        return input;
    }

    private CreateContratRequest.RemorqueInput toRenewalRemorqueInput(
            Remorque source,
            LocalDate dateEffet,
            LocalDate dateEcheance
    ) {
        CreateContratRequest.RemorqueInput input = new CreateContratRequest.RemorqueInput();
        input.setUsageId(source.getUsage() == null ? null : source.getUsage().getId());
        input.setMarqueId(source.getMarque() == null ? null : source.getMarque().getId());
        input.setImmatriculation(source.getImmatriculation());
        input.setPtc(source.getPtc());
        input.setDateMiseEnCirculation(source.getDateMiseEnCirculation());
        input.setDateEffet(dateEffet);
        input.setDateEcheance(dateEcheance);
        input.setCrm(source.getCrm());
        input.setCoefficientProrata(source.getCoefficientProrata());
        input.setValeurAssuree(source.getValeurAssuree());
        return input;
    }

    private CreateContratRequest.GarantieInput toRenewalGarantieInput(
            ContratGarantie source,
            Map<Long, Integer> vehiculeIndexes,
            Map<Long, Integer> remorqueIndexes
    ) {
        CreateContratRequest.GarantieInput input = new CreateContratRequest.GarantieInput();
        input.setGarantieId(source.getGarantie().getId());
        input.setLigneGrilleTarifaireId(source.getLigneGrilleTarifaire() == null ? null : source.getLigneGrilleTarifaire().getId());
        input.setClientId(source.getClient() == null ? null : source.getClient().getId());
        input.setVehiculeIndex(source.getVehicule() == null ? null : vehiculeIndexes.get(source.getVehicule().getId()));
        input.setRemorqueIndex(source.getRemorque() == null ? null : remorqueIndexes.get(source.getRemorque().getId()));
        input.setModeSelectionne(source.getModeSelectionne() == null ? null : source.getModeSelectionne().name());
        input.setSourceValeurSelectionnee(source.getSourceValeurSelectionnee() == null ? null : source.getSourceValeurSelectionnee().name());
        input.setFormuleGarantiePersonneId(source.getFormuleGarantiePersonne() == null ? null : source.getFormuleGarantiePersonne().getId());
        input.setValeurVenale(source.getValeurVenale());
        input.setValeurNeuf(source.getValeurNeuf());
        input.setValeurGlace(source.getValeurGlace());
        input.setValeurAssuree(source.getCapital());
        input.setFormule(source.getFormule());
        input.setMontantDeces(source.getMontantDeces());
        input.setMontantInvalidite(source.getMontantInvalidite());
        input.setMontantFraisMedicaux(source.getMontantFraisMedicaux());
        input.setMontantFraisHospitalisation(source.getMontantFraisHospitalisation());
        input.setMontantFraisFuneraires(source.getMontantFraisFuneraires());
        input.setMontantFraisChirurgie(source.getMontantFraisChirurgie());
        input.setAccessoire(source.getAccessoire());
        input.setCapital(source.getCapital());
        input.setTaux(source.getTaux());
        input.setPrime(source.getPrime());
        input.setTauxFranchise(source.getTauxFranchise());
        input.setFranchiseMinimale(source.getFranchiseMinimale());
        return input;
    }

    private CreateContratRequest.QuittanceInput toRenewalQuittanceInput(QuittanceResponse.Ligne source) {
        CreateContratRequest.QuittanceInput input = new CreateContratRequest.QuittanceInput();
        try {
            input.setCategorie(CategorieQuittance.valueOf(source.getCategorie()));
        } catch (IllegalArgumentException | NullPointerException ignored) {
            input.setCategorie(CategorieQuittance.TOTAL);
        }
        input.setOrdre(source.getOrdre());
        input.setGlobale(source.getGlobale());
        input.setPrimeNette(source.getPrimeNette());
        input.setTaxe(source.getTaxe());
        input.setTaxeParafiscale(source.getTaxeParafiscale());
        input.setAccessoire(source.getAccessoire());
        input.setCnpac(source.getCnpac());
        input.setPrimeTotale(source.getPrimeTotale());
        return input;
    }

    private List<Remorque> activeRemorques(Contrat contrat) {
        return remorqueRepository.findActiveByContratIdOrderByCreatedAtAsc(contrat.getId());
    }

    private List<ContratGarantie> activeGaranties(Contrat contrat) {
        return contratGarantieRepository.findActiveByContratId(contrat.getId());
    }

    private void updateTargetCounts(Contrat contrat) {
        contrat.setNombreVehicules(activeVehicules(contrat).size());
        contrat.setNombreRemorques(activeRemorques(contrat).size());
        contratRepository.save(contrat);
    }

    @Transactional(readOnly = true)
    public QuittanceResponse previsualiserQuittance(Long agenceId, CreateContratRequest request) {
        bindAgence(request, agenceId);
        Agence agence = agenceRepository.findById(request.getAgenceId())
                .orElseThrow(() -> new ResourceNotFoundException("Agence", request.getAgenceId()));
        CompagnieAssurance compagnie = request.getCompagnieAssuranceId() == null ? null :
                compagnieAssuranceRepository.findById(request.getCompagnieAssuranceId())
                        .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", request.getCompagnieAssuranceId()));
        Convention convention = request.getConventionId() == null ? null :
                conventionRepository.findByAgenceIdAndId(request.getAgenceId(), request.getConventionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Convention", request.getConventionId()));
        Usage usageContrat = request.getUsageId() == null ? null :
                usageRepository.findById(request.getUsageId())
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", request.getUsageId()));
        GrilleTarifaire grilleTarifaire = request.getGrilleTarifaireId() == null ? null :
                requireAccessibleGrilleTarifaire(request.getAgenceId(), request.getGrilleTarifaireId());
        ModeSaisieGarantieContrat modeSaisieGaranties = resolveModeSaisieGaranties(request);
        boolean saisiePrimeNette = Boolean.TRUE.equals(request.getSaisiePrimeNette())
                || modeSaisieGaranties == ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE;
        validateModeSaisiePourTypeContrat(request, modeSaisieGaranties, convention);
        if (modeSaisieGaranties == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE && grilleTarifaire == null) {
            throw new BadRequestException("Une grille tarifaire est obligatoire pour un contrat convention ou flotte");
        }
        ContractDates contractDates = resolveContractDates(request);

        Contrat contrat = Contrat.builder()
                .agence(agence)
                .brancheAssurance(automobileBranch())
                .compagnieAssurance(compagnie)
                .convention(convention)
                .usage(usageContrat)
                .grilleTarifaire(grilleTarifaire)
                .typeContrat(request.getTypeContrat())
                .numeroContrat(request.getNumeroContrat())
                .numeroDevis(request.getNumeroDevis())
                .numeroPolice(request.getNumeroPolice())
                .numeroAttestation(request.getNumeroAttestation())
                .dateEffet(contractDates.dateEffet())
                .dateEcheance(contractDates.dateEcheance())
                .echeance(contractDates.echeance())
                .typeRenouvellement(blankToNull(request.getTypeRenouvellement()))
                .modePaiement(request.getModePaiement())
                .modeReglement(request.getModeReglement())
                .numeroBonCommande(request.getNumeroBonCommande())
                .montantBulletin(request.getMontantBulletin())
                .periodicite(request.getPeriodicite())
                .fractionnement(request.getFractionnement())
                .tauxRc(request.getTauxRc())
                .reductionSaharienne(Boolean.TRUE.equals(request.getReductionSaharienne()))
                .justificatifSahara(Boolean.TRUE.equals(request.getReductionSaharienne())
                        ? blankToNull(request.getJustificatifSahara())
                        : null)
                .coefficientSahara(resolveCoefficientSahara(agence, request.getReductionSaharienne()))
                .modeSaisieGaranties(modeSaisieGaranties)
                .saisiePrimeNette(saisiePrimeNette)
                .nombreVehicules(request.getNombreVehicules())
                .nombreRemorques(request.getNombreRemorques())
                .prospection(request.getProspection() == null ? false : request.getProspection())
                .assistance(request.getAssistance() == null ? false : request.getAssistance())
                .crmPartage(request.getCrmPartage() == null ? false : request.getCrmPartage())
                .crmPartageValeur(request.getCrmPartageValeur())
                .notes(request.getNotes())
                .build();

        buildPreviewClientLinks(contrat, request.getClients(), request.getAgenceId());
        validateReductionSaharienne(contrat, true);
        synchronizeCategorieClient(contrat, false);
        validateUsageForClientCategory(contrat, usageContrat);

        List<Vehicule> vehicules = buildVehiculesPreview(
                request,
                contrat,
                usageContrat,
                contrat.getDateEffet(),
                contrat.getDateEcheance()
        );
        contrat.getVehicules().addAll(vehicules);
        List<Remorque> remorques = buildRemorquesPreview(
                request,
                contrat,
                usageContrat,
                contrat.getDateEffet(),
                contrat.getDateEcheance()
        );
        contrat.getRemorques().addAll(remorques);
        List<ContratGarantie> garanties = buildGarantiesPreview(request, contrat, vehicules, remorques);
        contrat.getGaranties().addAll(garanties);
        List<AssistanceContratResponse> assistances = previewCreationAssistances(contrat, vehicules, request);

        int unitesCnpac = countCnpacUnits(garanties, vehicules, remorques);
        QuittanceCalculService.Resultat calcul = buildManualQuittanceResult(request);
        boolean quittanceManuelle = calcul != null;
        if (!quittanceManuelle) {
            calcul = quittanceCalculService.calculer(
                    contrat, null, garanties, unitesCnpac, contrat.getDateEffet());
        }
        return QuittanceResponse.builder()
                .numeroContrat(contrat.getNumeroContrat())
                .type("AN")
                .categorie("TOTAL")
                .globale(true)
                .dateDebut(contrat.getDateEffet())
                .dateFin(contrat.getDateEcheance())
                .primeNette(calcul.primeNette())
                .taxe(calcul.taxe())
                .taxeParafiscale(calcul.taxeParafiscale())
                .accessoire(calcul.accessoire())
                .cnpac(calcul.cnpac())
                .primeTotale(calcul.primeTotale())
                .lignes(calcul.lignes().stream().map(this::toQuittanceLigneResponse).toList())
                .garanties(garanties.stream().map(garantie -> toQuittanceGarantieResponse(garantie, vehicules, remorques)).toList())
                .assistances(assistances)
                .targetSummaries(quittanceManuelle ? List.of() : elementFacturableCibleService.calculer(
                        contrat, garanties, vehicules, remorques, contrat.getDateEffet()))
                .build();
    }

    private List<AssistanceContratResponse> previewCreationAssistances(
            Contrat contrat,
            List<Vehicule> vehicules,
            CreateContratRequest request
    ) {
        List<AssistanceContratResponse> responses = new ArrayList<>();
        for (CreateContratRequest.AssistanceInput input : request.getAssistances() == null
                ? List.<CreateContratRequest.AssistanceInput>of()
                : request.getAssistances()) {
            if (Boolean.FALSE.equals(input.getEnabled())) {
                continue;
            }
            if (input.getVehiculeIndex() == null
                    || input.getVehiculeIndex() < 0
                    || input.getVehiculeIndex() >= vehicules.size()) {
                throw new BadRequestException("L'assistance cible un vehicule invalide");
            }
            if (input.getCompagnieAssistanceId() == null || input.getProduitAssistanceId() == null) {
                throw new BadRequestException("La compagnie et le produit d'assistance sont obligatoires");
            }
            Vehicule vehicule = vehicules.get(input.getVehiculeIndex());
            UpsertAssistanceContratRequest assistanceRequest = new UpsertAssistanceContratRequest();
            assistanceRequest.setVehiculeId(vehicule.getId());
            assistanceRequest.setCompagnieAssistanceId(input.getCompagnieAssistanceId());
            assistanceRequest.setProduitAssistanceId(input.getProduitAssistanceId());
            assistanceRequest.setDateSouscription(input.getDateSouscription());
            assistanceRequest.setDateEffet(firstNonNull(input.getDateEffet(), request.getDateEffet()));
            assistanceRequest.setEcheanceCode(firstNonNull(input.getEcheanceCode(), request.getEcheance()));
            assistanceRequest.setNumeroContratOuQuittance(input.getNumeroContratOuQuittance());
            assistanceRequest.setLibelleReleve(input.getLibelleReleve());
            assistanceRequest.setTypeQuittance(hasText(input.getTypeQuittance()) ? input.getTypeQuittance() : "AN");
            responses.add(assistanceContratService.preview(contrat, vehicule, assistanceRequest));
        }
        return responses;
    }

    private Client resolveClientForCreation(Long agenceId, CreateContratRequest.ClientInput input) {
        if (input.getClientId() != null) {
            return clientRepository.findByAgenceIdAndId(agenceId, input.getClientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
        }
        if (input.getClient() == null) {
            throw new BadRequestException("Le role " + input.getRole() + " doit renseigner clientId ou client");
        }
        return clientService.createEntity(agenceId, input.getClient());
    }

    private Client resolveClientForPreview(Long agenceId, CreateContratRequest.ClientInput input) {
        if (input.getClientId() != null) {
            Client persisted = clientRepository.findByAgenceIdAndId(agenceId, input.getClientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
            Client preview = new Client();
            org.springframework.beans.BeanUtils.copyProperties(persisted, preview);
            applySubmittedClientCategory(preview, input);
            return preview;
        }
        if (input.getClient() == null) {
            throw new BadRequestException("Le role " + input.getRole() + " doit renseigner clientId ou client");
        }
        CategorieClient categorieClient = input.getClient().getCategorieClientId() == null
                ? null
                : categorieClientRepository.findByIdWithUsages(input.getClient().getCategorieClientId())
                .orElseThrow(() -> new ResourceNotFoundException("CategorieClient", input.getClient().getCategorieClientId()));
        Ville ville = input.getClient().getVilleId() == null
                ? null
                : villeRepository.findById(input.getClient().getVilleId())
                .orElseThrow(() -> new ResourceNotFoundException("Ville", input.getClient().getVilleId()));
        return Client.builder()
                .typeClient(input.getClient().getTypeClient())
                .prenom(input.getClient().getPrenom())
                .nom(input.getClient().getNom())
                .raisonSociale(input.getClient().getRaisonSociale())
                .categorieClient(categorieClient)
                .ville(ville)
                .build();
    }

    private void applySubmittedClientCategory(Client client, CreateContratRequest.ClientInput input) {
        if (input.getClient() == null || input.getClient().getCategorieClientId() == null) {
            return;
        }
        Long categoryId = input.getClient().getCategorieClientId();
        client.setCategorieClient(categorieClientRepository.findByIdWithUsages(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("CategorieClient", categoryId)));
    }

    private List<Vehicule> buildVehiculesPreview(
            CreateContratRequest request,
            Contrat contrat,
            Usage usageContrat,
            LocalDate dateEffetCible,
            LocalDate dateEcheanceCible
    ) {
        List<Vehicule> vehicules = new ArrayList<>();
        for (CreateContratRequest.VehiculeInput input : request.getVehicules() == null ? List.<CreateContratRequest.VehiculeInput>of() : request.getVehicules()) {
            validateConditionalVehicleInput(input);
            Usage usage = input.getUsageId() == null ? usageContrat : usageRepository.findById(input.getUsageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Usage", input.getUsageId()));
            validateUsageForClientCategory(contrat, usage);
            Marque marque = resolveMarque(input.getMarqueId(), input.getMarqueLibelle(), false);
            Carrosserie carrosserie = resolveCarrosserie(input.getCarrosserieId(), input.getCarrosserieLibelle(), false);
            CategorieTransport categorieTransport = resolveCategorieTransport(input.getCategorieTransportId());
            validateCategorieTransport(usage, categorieTransport);
            vehicules.add(Vehicule.builder()
                    .contrat(contrat)
                    .typeVehicule(input.getTypeVehicule())
                    .usage(usage)
                    .marque(marque)
                    .carrosserie(carrosserie)
                    .categorieTransport(categorieTransport)
                    .immatriculation(input.getImmatriculation())
                    .immatriculationProvisoire(input.getImmatriculationProvisoire())
                    .carburant(input.getCarburant())
                    .puissanceFiscale(input.getPuissanceFiscale())
                    .cylindree(input.getCylindree())
                    .nombrePlaces(input.getNombrePlaces())
                    .sousClasse(input.getSousClasse())
                    .ptc(input.getPtc())
                    .datePremiereCirculation(input.getDatePremiereCirculation())
                    .dateExpirationCarteGrise(input.getDateExpirationCarteGrise())
                    .dateEffet(dateEffetCible)
                    .dateEcheance(dateEcheanceCible)
                    .crm(input.getCrm())
                    .numeroAttestation(input.getNumeroAttestation())
                    .remorque(Boolean.TRUE.equals(input.getRemorque()))
                    .numeroRemorque(Boolean.TRUE.equals(input.getRemorque()) ? blankToNull(input.getNumeroRemorque()) : null)
                    .marqueRemorque(Boolean.TRUE.equals(input.getRemorque())
                            ? resolveMarque(input.getMarqueRemorqueId(), input.getMarqueRemorqueLibelle(), false)
                            : null)
                    .coefficientProrata(input.getCoefficientProrata())
                    .valeurVenale(input.getValeurVenale())
                    .valeurNeuf(input.getValeurNeuf())
                    .valeurGlace(input.getValeurGlace())
                    .organismeCredit(Boolean.TRUE.equals(input.getOrganismeCredit()))
                    .nomOrganismeCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? blankToNull(input.getNomOrganismeCredit()) : null)
                    .montantCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? input.getMontantCredit() : null)
                    .dateFinCredit(Boolean.TRUE.equals(input.getOrganismeCredit()) ? input.getDateFinCredit() : null)
                    .build());
        }
        return vehicules;
    }

    private List<Remorque> buildRemorquesPreview(
            CreateContratRequest request,
            Contrat contrat,
            Usage usageContrat,
            LocalDate dateEffetCible,
            LocalDate dateEcheanceCible
    ) {
        List<Remorque> remorques = new ArrayList<>();
        for (CreateContratRequest.RemorqueInput input : request.getRemorques() == null ? List.<CreateContratRequest.RemorqueInput>of() : request.getRemorques()) {
            Usage usage = input.getUsageId() == null ? usageContrat : usageRepository.findById(input.getUsageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Usage", input.getUsageId()));
            validateUsageForClientCategory(contrat, usage);
            Marque marque = resolveMarque(input.getMarqueId(), input.getMarqueLibelle(), false);
            remorques.add(Remorque.builder()
                    .contrat(contrat)
                    .usage(usage)
                    .marque(marque)
                    .immatriculation(input.getImmatriculation())
                    .ptc(input.getPtc())
                    .dateMiseEnCirculation(input.getDateMiseEnCirculation())
                    .dateEffet(dateEffetCible)
                    .dateEcheance(dateEcheanceCible)
                    .crm(input.getCrm())
                    .numeroAttestation(input.getNumeroAttestation())
                    .coefficientProrata(input.getCoefficientProrata())
                    .valeurAssuree(input.getValeurAssuree())
                    .build());
        }
        return remorques;
    }

    private List<ContratGarantie> buildGarantiesPreview(
            CreateContratRequest request,
            Contrat contrat,
            List<Vehicule> vehicules,
            List<Remorque> remorques
    ) {
        return buildGarantiesPreview(request, contrat, vehicules, remorques, List.of());
    }

    private List<ContratGarantie> buildGarantiesPreview(
            CreateContratRequest request,
            Contrat contrat,
            List<Vehicule> vehicules,
            List<Remorque> remorques,
            List<ContratGarantie> preserved
    ) {
        Contrat pricingContext = garantiePricingContext(contrat, request);
        List<ContratGarantie> garanties = new ArrayList<>();
        Map<String, Garantie> exclusions = new LinkedHashMap<>();
        for (CreateContratRequest.GarantieInput input : orderGarantieInputsByPrimeDependency(contrat, request.getGaranties())) {
            Garantie garantie = requireGuaranteeForContract(contrat, input.getGarantieId());
            Client client = input.getClientId() == null ? null :
                    clientRepository.findByAgenceIdAndId(request.getAgenceId(), input.getClientId())
                            .orElseThrow(() -> new ResourceNotFoundException("Client", input.getClientId()));
            Vehicule vehicule = input.getVehiculeIndex() == null ? null : resolveVehicule(vehicules, input.getVehiculeIndex(), "Garantie");
            Remorque remorque = input.getRemorqueIndex() == null ? null : resolveRemorque(remorques, input.getRemorqueIndex(), "Garantie");
            ContratGarantie existing = preservedGarantie(preserved, garantie, vehicule, remorque, client);
            Contrat linePricing = existing == null ? pricingContext : primeEntryContext(pricingContext, true);
            Usage usageCible = resolveUsageCible(contrat, vehicule, remorque);
            LigneGrilleTarifaire ligneGrilleTarifaire = resolveLigneGrilleTarifaire(contrat, garantie, input, usageCible, vehicule, remorque);
            ModeTarificationGarantie modeSelectionne = resolveModeSelectionne(garantie, ligneGrilleTarifaire, input);
            SourceValeurGarantie sourceValeurSelectionnee = resolveSourceValeurSelectionnee(linePricing, garantie, input, modeSelectionne, remorque);
            FormuleGarantiePersonne formuleGarantiePersonne = resolveFormuleGarantiePersonne(input.getFormuleGarantiePersonneId(), contrat, garantie, usageCible);
            GarantieMontants montants = resolveGarantieMontants(linePricing, input, garantie, ligneGrilleTarifaire, vehicule, remorque, client, usageCible, modeSelectionne, sourceValeurSelectionnee, formuleGarantiePersonne, garanties);
            validateGarantieTarget(garantie, vehicule, remorque, client);
            registerGarantieExclusion(exclusions, garantie, vehicule, remorque, client);
            validateGarantieConfiguration(existing != null && existing.getPrime() == null
                    ? primeEntryContext(linePricing, false) : linePricing,
                    garantie, input, modeSelectionne, sourceValeurSelectionnee, formuleGarantiePersonne, ligneGrilleTarifaire, montants, remorque);
            validateLigneGrilleTarifaire(contrat, garantie, ligneGrilleTarifaire, modeSelectionne, usageCible, vehicule);
            garanties.add(ContratGarantie.builder()
                    .contrat(contrat)
                    .garantie(garantie)
                    .vehicule(vehicule)
                    .remorque(remorque)
                    .client(client)
                    .ligneGrilleTarifaire(ligneGrilleTarifaire)
                    .modeSelectionne(modeSelectionne)
                    .sourceValeurSelectionnee(sourceValeurSelectionnee)
                    .formuleGarantiePersonne(formuleGarantiePersonne)
                    .valeurVenale(montants.valeurVenale())
                    .valeurNeuf(montants.valeurNeuf())
                    .valeurGlace(montants.valeurGlace())
                    .formule(montants.formule())
                    .montantDeces(montants.montantDeces())
                    .montantInvalidite(montants.montantInvalidite())
                    .montantFraisMedicaux(montants.montantFraisMedicaux())
                    .montantFraisHospitalisation(montants.montantFraisHospitalisation())
                    .montantFraisFuneraires(montants.montantFraisFuneraires())
                    .montantFraisChirurgie(montants.montantFraisChirurgie())
                    .accessoire(montants.accessoire())
                    .capital(montants.capital())
                    .taux(montants.taux())
                    .prime(montants.prime())
                    .tauxFranchise(montants.tauxFranchise())
                    .franchiseMinimale(montants.franchiseMinimale())
                    .build());
        }
        return garanties;
    }

    private ContratResponse toResponse(Contrat contrat) {
        return toResponse(contrat, true);
    }

    private ContratResponse toListResponse(Contrat contrat) {
        return toResponse(contrat, false);
    }

    private ContratResponse toResponse(Contrat contrat, boolean includeTargetSummaries) {
        return toResponse(contrat, includeTargetSummaries, null, true);
    }

    private ContratResponse toResponse(Contrat contrat, boolean includeTargetSummaries, Long selectedMouvementId) {
        return toResponse(contrat, includeTargetSummaries, selectedMouvementId, true);
    }

    private ContratResponse.VehiculeView toVehiculeView(Vehicule vehicule, String groupeUsageAttestationCode) {
        return ContratResponse.VehiculeView.builder()
                .vehiculeId(vehicule.getId())
                .typeVehicule(vehicule.getTypeVehicule().name())
                .usageId(vehicule.getUsage() != null ? vehicule.getUsage().getId() : null)
                .usageCode(vehicule.getUsage() != null ? vehicule.getUsage().getCode() : null)
                .usageLibelle(vehicule.getUsage() != null ? vehicule.getUsage().getLibelle() : null)
                .groupeUsageAttestationCode(groupeUsageAttestationCode != null ? groupeUsageAttestationCode : usageStockCode(vehicule.getUsage()))
                .consommeAttestation(vehicule.getUsage() != null ? vehicule.getUsage().getConsommeAttestation() : null)
                .immatriculation(vehicule.getImmatriculation())
                .numeroAttestation(vehicule.getNumeroAttestation())
                .remorque(vehicule.getRemorque())
                .numeroRemorque(vehicule.getNumeroRemorque())
                .marqueRemorqueId(vehicule.getMarqueRemorque() != null ? vehicule.getMarqueRemorque().getId() : null)
                .marqueRemorque(vehicule.getMarqueRemorque() != null ? vehicule.getMarqueRemorque().getLibelle() : null)
                .marqueId(vehicule.getMarque() != null ? vehicule.getMarque().getId() : null)
                .marque(vehicule.getMarque() != null ? vehicule.getMarque().getLibelle() : null)
                .carrosserieId(vehicule.getCarrosserie() != null ? vehicule.getCarrosserie().getId() : null)
                .carrosserie(vehicule.getCarrosserie() != null ? vehicule.getCarrosserie().getLibelle() : null)
                .categorieTransportId(vehicule.getCategorieTransport() != null ? vehicule.getCategorieTransport().getId() : null)
                .categorieTransportCode(vehicule.getCategorieTransport() != null ? vehicule.getCategorieTransport().getCode() : null)
                .categorieTransportLibelle(vehicule.getCategorieTransport() != null ? vehicule.getCategorieTransport().getLibelle() : null)
                .carburant(vehicule.getCarburant())
                .puissanceFiscale(vehicule.getPuissanceFiscale())
                .cylindree(vehicule.getCylindree())
                .nombrePlaces(vehicule.getNombrePlaces())
                .sousClasse(vehicule.getSousClasse())
                .ptc(vehicule.getPtc())
                .datePremiereCirculation(vehicule.getDatePremiereCirculation())
                .dateExpirationCarteGrise(vehicule.getDateExpirationCarteGrise())
                .dateEffet(vehicule.getDateEffet())
                .dateEcheance(vehicule.getDateEcheance())
                .crm(vehicule.getCrm())
                .coefficientProrata(vehicule.getCoefficientProrata())
                .valeurVenale(vehicule.getValeurVenale())
                .valeurNeuf(vehicule.getValeurNeuf())
                .valeurGlace(vehicule.getValeurGlace())
                .organismeCredit(vehicule.getOrganismeCredit())
                .nomOrganismeCredit(vehicule.getNomOrganismeCredit())
                .montantCredit(vehicule.getMontantCredit())
                .dateFinCredit(vehicule.getDateFinCredit())
                .build();
    }

    private ContratResponse.VehiculeView toVehiculeView(MouvementVehicule snapshot, String groupeUsageAttestationCode) {
        Vehicule vehicule = snapshot.getVehicule();
        return ContratResponse.VehiculeView.builder()
                .vehiculeId(vehicule != null ? vehicule.getId() : snapshot.getId())
                .typeVehicule(snapshot.getTypeVehicule() != null ? snapshot.getTypeVehicule().name() : null)
                .usageId(snapshot.getUsage() != null ? snapshot.getUsage().getId() : null)
                .usageCode(snapshot.getUsage() != null ? snapshot.getUsage().getCode() : null)
                .usageLibelle(snapshot.getUsage() != null ? snapshot.getUsage().getLibelle() : null)
                .groupeUsageAttestationCode(groupeUsageAttestationCode != null ? groupeUsageAttestationCode : usageStockCode(snapshot.getUsage()))
                .consommeAttestation(snapshot.getUsage() != null ? snapshot.getUsage().getConsommeAttestation() : null)
                .immatriculation(snapshot.getImmatriculation())
                .numeroAttestation(snapshot.getNumeroAttestation())
                .remorque(Boolean.TRUE.equals(snapshot.getRemorque()))
                .numeroRemorque(snapshot.getNumeroRemorque())
                .marqueRemorqueId(snapshot.getMarqueRemorque() != null ? snapshot.getMarqueRemorque().getId() : null)
                .marqueRemorque(snapshot.getMarqueRemorque() != null ? snapshot.getMarqueRemorque().getLibelle() : null)
                .marqueId(snapshot.getMarque() != null ? snapshot.getMarque().getId() : null)
                .marque(snapshot.getMarque() != null ? snapshot.getMarque().getLibelle() : null)
                .carrosserieId(snapshot.getCarrosserie() != null ? snapshot.getCarrosserie().getId() : null)
                .carrosserie(snapshot.getCarrosserie() != null ? snapshot.getCarrosserie().getLibelle() : null)
                .categorieTransportId(snapshot.getCategorieTransport() != null ? snapshot.getCategorieTransport().getId() : null)
                .categorieTransportCode(snapshot.getCategorieTransport() != null ? snapshot.getCategorieTransport().getCode() : null)
                .categorieTransportLibelle(snapshot.getCategorieTransport() != null ? snapshot.getCategorieTransport().getLibelle() : null)
                .carburant(snapshot.getCarburant())
                .puissanceFiscale(snapshot.getPuissanceFiscale())
                .cylindree(snapshot.getCylindree())
                .nombrePlaces(snapshot.getNombrePlaces())
                .sousClasse(snapshot.getSousClasse())
                .ptc(snapshot.getPtc())
                .datePremiereCirculation(snapshot.getDatePremiereCirculation())
                .dateExpirationCarteGrise(snapshot.getDateExpirationCarteGrise())
                .dateEffet(snapshot.getDateEffet())
                .dateEcheance(snapshot.getDateEcheance())
                .crm(snapshot.getCrm())
                .coefficientProrata(snapshot.getCoefficientProrata())
                .valeurVenale(snapshot.getValeurVenale())
                .valeurNeuf(snapshot.getValeurNeuf())
                .valeurGlace(snapshot.getValeurGlace())
                .organismeCredit(snapshot.getOrganismeCredit())
                .nomOrganismeCredit(snapshot.getNomOrganismeCredit())
                .montantCredit(snapshot.getMontantCredit())
                .dateFinCredit(snapshot.getDateFinCredit())
                .build();
    }

    private ContratResponse.RemorqueView toRemorqueView(Remorque remorque, String groupeUsageAttestationCode) {
        return ContratResponse.RemorqueView.builder()
                .remorqueId(remorque.getId())
                .usageId(remorque.getUsage() != null ? remorque.getUsage().getId() : null)
                .usageCode(remorque.getUsage() != null ? remorque.getUsage().getCode() : null)
                .usageLibelle(remorque.getUsage() != null ? remorque.getUsage().getLibelle() : null)
                .groupeUsageAttestationCode(groupeUsageAttestationCode != null ? groupeUsageAttestationCode : usageStockCode(remorque.getUsage()))
                .consommeAttestation(remorque.getUsage() != null ? remorque.getUsage().getConsommeAttestation() : null)
                .immatriculation(remorque.getImmatriculation())
                .numeroAttestation(remorque.getNumeroAttestation())
                .marqueId(remorque.getMarque() != null ? remorque.getMarque().getId() : null)
                .marque(remorque.getMarque() != null ? remorque.getMarque().getLibelle() : null)
                .ptc(remorque.getPtc())
                .dateMiseEnCirculation(remorque.getDateMiseEnCirculation())
                .dateEffet(remorque.getDateEffet())
                .dateEcheance(remorque.getDateEcheance())
                .crm(remorque.getCrm())
                .coefficientProrata(remorque.getCoefficientProrata())
                .valeurAssuree(remorque.getValeurAssuree())
                .build();
    }

    private ContratResponse.RemorqueView toRemorqueView(MouvementRemorque snapshot, String groupeUsageAttestationCode) {
        Remorque remorque = snapshot.getRemorque();
        return ContratResponse.RemorqueView.builder()
                .remorqueId(remorque != null ? remorque.getId() : snapshot.getId())
                .usageId(snapshot.getUsage() != null ? snapshot.getUsage().getId() : null)
                .usageCode(snapshot.getUsage() != null ? snapshot.getUsage().getCode() : null)
                .usageLibelle(snapshot.getUsage() != null ? snapshot.getUsage().getLibelle() : null)
                .groupeUsageAttestationCode(groupeUsageAttestationCode != null ? groupeUsageAttestationCode : usageStockCode(snapshot.getUsage()))
                .consommeAttestation(snapshot.getUsage() != null ? snapshot.getUsage().getConsommeAttestation() : null)
                .immatriculation(snapshot.getImmatriculation())
                .numeroAttestation(snapshot.getNumeroAttestation())
                .marqueId(snapshot.getMarque() != null ? snapshot.getMarque().getId() : null)
                .marque(snapshot.getMarque() != null ? snapshot.getMarque().getLibelle() : null)
                .ptc(snapshot.getPtc())
                .dateMiseEnCirculation(snapshot.getDateMiseEnCirculation())
                .dateEffet(snapshot.getDateEffet())
                .dateEcheance(snapshot.getDateEcheance())
                .crm(snapshot.getCrm())
                .coefficientProrata(snapshot.getCoefficientProrata())
                .valeurAssuree(snapshot.getValeurAssuree())
                .build();
    }

    private String usageStockCode(Usage usage) {
        return usage != null && usage.getGroupeUsageAttestation() != null
                ? usage.getGroupeUsageAttestation().getCode()
                : null;
    }

    private ContratResponse.GarantieView toGarantieView(ContratGarantie contratGarantie) {
        return ContratResponse.GarantieView.builder()
                .contratGarantieId(contratGarantie.getId())
                .garantieId(contratGarantie.getGarantie().getId())
                .code(contratGarantie.getGarantie().getCode())
                .libelle(contratGarantie.getGarantie().getLibelle())
                .typeGarantie(contratGarantie.getGarantie().getTypeGarantie().name())
                .clientId(contratGarantie.getClient() != null ? contratGarantie.getClient().getId() : null)
                .vehiculeId(contratGarantie.getVehicule() != null ? contratGarantie.getVehicule().getId() : null)
                .remorqueId(contratGarantie.getRemorque() != null ? contratGarantie.getRemorque().getId() : null)
                .ligneGrilleTarifaireId(contratGarantie.getLigneGrilleTarifaire() != null ? contratGarantie.getLigneGrilleTarifaire().getId() : null)
                .modeSelectionne(contratGarantie.getModeSelectionne() != null ? contratGarantie.getModeSelectionne().name() : null)
                .sourceValeurSelectionnee(contratGarantie.getSourceValeurSelectionnee() != null ? contratGarantie.getSourceValeurSelectionnee().name() : null)
                .formuleGarantiePersonneId(contratGarantie.getFormuleGarantiePersonne() != null ? contratGarantie.getFormuleGarantiePersonne().getId() : null)
                .valeurVenale(contratGarantie.getValeurVenale())
                .valeurNeuf(contratGarantie.getValeurNeuf())
                .valeurGlace(contratGarantie.getValeurGlace())
                .valeurAssuree(contratGarantie.getCapital())
                .formule(contratGarantie.getFormule())
                .montantDeces(contratGarantie.getMontantDeces())
                .montantInvalidite(contratGarantie.getMontantInvalidite())
                .montantFraisMedicaux(contratGarantie.getMontantFraisMedicaux())
                .montantFraisHospitalisation(contratGarantie.getMontantFraisHospitalisation())
                .montantFraisFuneraires(contratGarantie.getMontantFraisFuneraires())
                .montantFraisChirurgie(contratGarantie.getMontantFraisChirurgie())
                .accessoire(contratGarantie.getAccessoire())
                .capital(contratGarantie.getCapital())
                .taux(contratGarantie.getTaux())
                .prime(contratGarantie.getPrime())
                .tauxFranchise(contratGarantie.getTauxFranchise())
                .franchiseMinimale(contratGarantie.getFranchiseMinimale())
                .build();
    }

    private ContratResponse.GarantieView toGarantieView(MouvementGarantie snapshot) {
        Garantie garantie = snapshot.getGarantie();
        ContratGarantie contratGarantie = snapshot.getContratGarantie();
        return ContratResponse.GarantieView.builder()
                .contratGarantieId(contratGarantie != null ? contratGarantie.getId() : snapshot.getId())
                .garantieId(garantie.getId())
                .code(garantie.getCode())
                .libelle(garantie.getLibelle())
                .typeGarantie(garantie.getTypeGarantie().name())
                .clientId(snapshot.getClient() != null ? snapshot.getClient().getId() : null)
                .vehiculeId(snapshot.getVehicule() != null ? snapshot.getVehicule().getId() : null)
                .remorqueId(snapshot.getRemorque() != null ? snapshot.getRemorque().getId() : null)
                .ligneGrilleTarifaireId(snapshot.getLigneGrilleTarifaire() != null ? snapshot.getLigneGrilleTarifaire().getId() : null)
                .modeSelectionne(snapshot.getModeSelectionne() != null ? snapshot.getModeSelectionne().name() : null)
                .sourceValeurSelectionnee(snapshot.getSourceValeurSelectionnee() != null ? snapshot.getSourceValeurSelectionnee().name() : null)
                .formuleGarantiePersonneId(snapshot.getFormuleGarantiePersonne() != null ? snapshot.getFormuleGarantiePersonne().getId() : null)
                .valeurVenale(snapshot.getValeurVenale())
                .valeurNeuf(snapshot.getValeurNeuf())
                .valeurGlace(snapshot.getValeurGlace())
                .valeurAssuree(snapshot.getCapital())
                .formule(snapshot.getFormule())
                .montantDeces(snapshot.getMontantDeces())
                .montantInvalidite(snapshot.getMontantInvalidite())
                .montantFraisMedicaux(snapshot.getMontantFraisMedicaux())
                .montantFraisHospitalisation(snapshot.getMontantFraisHospitalisation())
                .montantFraisFuneraires(snapshot.getMontantFraisFuneraires())
                .montantFraisChirurgie(snapshot.getMontantFraisChirurgie())
                .accessoire(snapshot.getAccessoire())
                .capital(snapshot.getCapital())
                .taux(snapshot.getTaux())
                .prime(snapshot.getPrime())
                .tauxFranchise(snapshot.getTauxFranchise())
                .franchiseMinimale(snapshot.getFranchiseMinimale())
                .build();
    }

    private ContratResponse toResponse(Contrat contrat, boolean includeTargetSummaries, Long selectedMouvementId, boolean fallbackInactiveForView) {
        return toResponse(contrat, includeTargetSummaries, selectedMouvementId, fallbackInactiveForView, true);
    }

    private ContratResponse toResponse(
            Contrat contrat,
            boolean includeTargetSummaries,
            Long selectedMouvementId,
            boolean fallbackInactiveForView,
            boolean includeFinancialHistory
    ) {
        List<ContratResponse.ClientLink> clients = new ArrayList<>();
        for (ContratClient link : contrat.getClients()) {
            clients.add(ContratResponse.ClientLink.builder()
                    .clientId(link.getClient().getId())
                    .nomAffichage(link.getClient().getNomAffichage())
                    .role(link.getRole().name())
                    .principalPourRole(Boolean.TRUE.equals(link.getPrincipalPourRole()))
                    .client(clientService.toResponse(link.getClient()))
                    .build());
        }

        MouvementContrat selectedMouvement = selectedMouvementId == null
                ? null
                : mouvementContratRepository.findByContratIdAndId(contrat.getId(), selectedMouvementId)
                        .orElseThrow(() -> new ResourceNotFoundException("MouvementContrat", selectedMouvementId));
        List<ContratResponse.VehiculeView> vehicules;
        List<ContratResponse.RemorqueView> remorques;
        List<ContratResponse.GarantieView> garanties;
        String groupeUsageAttestationCode = contrat.getCategorieClient() != null
                && contrat.getCategorieClient().getGroupeUsageAttestation() != null
                ? contrat.getCategorieClient().getGroupeUsageAttestation().getCode()
                : null;
        if (selectedMouvement == null) {
            List<Vehicule> vehiculesActifs = fallbackInactiveForView ? activeVehiculesForView(contrat) : activeVehicules(contrat);
            List<Remorque> remorquesActives = fallbackInactiveForView ? activeRemorquesForView(contrat) : activeRemorques(contrat);
            List<ContratGarantie> garantiesActives = fallbackInactiveForView ? activeGarantiesForView(contrat) : activeGaranties(contrat);
            vehicules = vehiculesActifs.stream()
                    .map(vehicule -> toVehiculeView(vehicule, groupeUsageAttestationCode))
                    .toList();
            remorques = remorquesActives.stream()
                    .map(remorque -> toRemorqueView(remorque, groupeUsageAttestationCode))
                    .toList();
            garanties = garantiesActives.stream().map(this::toGarantieView).toList();
        } else {
            vehicules = mouvementVehiculeRepository.findByMouvementContratId(selectedMouvement.getId()).stream()
                    .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.AVANT)
                    .sorted(Comparator.comparing(MouvementVehicule::getId))
                    .map(snapshot -> toVehiculeView(snapshot, groupeUsageAttestationCode))
                    .toList();
            remorques = mouvementRemorqueRepository.findByMouvementContratId(selectedMouvement.getId()).stream()
                    .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.AVANT)
                    .sorted(Comparator.comparing(MouvementRemorque::getId))
                    .map(snapshot -> toRemorqueView(snapshot, groupeUsageAttestationCode))
                    .toList();
            List<MouvementGarantie> garantieSnapshots = mouvementGarantieRepository
                    .findByMouvementContratId(selectedMouvement.getId());
            boolean differentialMovement = selectedMouvement.getTypeMouvement() != null
                    && selectedMouvement.getTypeMouvement().getTypeImpact() == TypeImpactMouvement.DIFFERENTIEL;
            boolean hasDifferentialSnapshots = garantieSnapshots.stream()
                    .anyMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.DIFFERENTIEL);
            garanties = garantieSnapshots.stream()
                    .filter(snapshot -> differentialMovement || hasDifferentialSnapshots
                            ? snapshot.getNature() == NatureSnapshotMouvement.DIFFERENTIEL
                            : snapshot.getNature() != NatureSnapshotMouvement.AVANT)
                    .sorted(Comparator.comparing(MouvementGarantie::getId))
                    .map(this::toGarantieView)
                    .toList();
            if (garanties.isEmpty()) {
                garanties = inheritedGuaranteesAtMovement(contrat, selectedMouvement, vehicules, remorques);
            }
        }

        List<ContratResponse.MouvementView> mouvements = new ArrayList<>();
        if (includeFinancialHistory) {
            List<MouvementContrat> mouvementsActifs = contrat.getMouvements().stream()
                    .filter(mouvement -> mouvement.getStatut() != StatutMouvementContrat.ANNULE)
                    .sorted(Comparator
                            .comparing(MouvementContrat::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(MouvementContrat::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
            for (int mouvementIndex = 0; mouvementIndex < mouvementsActifs.size(); mouvementIndex++) {
                MouvementContrat mouvement = mouvementsActifs.get(mouvementIndex);
                mouvements.add(toMouvementView(mouvement, mouvementIndex + 1));
            }
        }

        List<ContratResponse.ElementFacturableView> elementsFacturables = new ArrayList<>();
        if (includeFinancialHistory) {
            for (ElementFacturable element : contrat.getElementsFacturables()) {
                elementsFacturables.add(ContratResponse.ElementFacturableView.builder()
                        .id(element.getId())
                        .mouvementContratId(element.getMouvementContrat() != null ? element.getMouvementContrat().getId() : null)
                        .nature(element.getNature() != null ? element.getNature().name() : null)
                        .statut(element.getStatut() != null ? element.getStatut().name() : null)
                        .referenceSource(element.getReferenceSource())
                        .libelle(element.getLibelle())
                        .dateDebut(element.getDateDebut())
                        .dateFin(element.getDateFin())
                        .primeNette(element.getPrimeNette())
                        .taxe(element.getTaxe())
                        .taxeParafiscale(element.getTaxeParafiscale())
                        .accessoire(element.getAccessoire())
                        .cnpac(element.getCnpac())
                        .primeTotale(element.getPrimeTotale())
                        .build());
            }
        }
        List<AssistanceContratResponse> assistances = (selectedMouvement == null
                ? assistanceContratRepository.findByContratIdAndActifTrueOrderByCreatedAtDesc(contrat.getId())
                : assistanceContratRepository.findByContratIdOrderByCreatedAtDesc(contrat.getId()).stream()
                        .filter(assistance -> assistance.getMouvementContrat() != null
                                && selectedMouvement.getId().equals(assistance.getMouvementContrat().getId()))
                        .toList())
                .stream()
                .map(this::toAssistanceResponse)
                .toList();
        QuittanceResponse quittanceGenerale = !includeFinancialHistory
                ? null
                : selectedMouvementId == null
                        ? buildQuittanceGenerale(contrat, includeTargetSummaries)
                        : buildSavedQuittanceMouvement(contrat, selectedMouvementId);
        List<QuittanceResponse.TargetSummary> targetSummaries = quittanceGenerale == null
                ? List.of()
                : quittanceGenerale.getTargetSummaries();

        ContratResponse response = ContratResponse.builder()
                .id(contrat.getId())
                .numeroContrat(contrat.getNumeroContrat())
                .numeroDevis(contrat.getNumeroDevis())
                .numeroDossier(contrat.getNumeroDossier())
                .numeroPolice(contrat.getNumeroPolice())
                .createdAt(contrat.getCreatedAt())
                .typeContrat(contrat.getTypeContrat())
                .statut(contrat.getStatut())
                .agenceId(contrat.getAgence() != null ? contrat.getAgence().getId() : null)
                .brancheAssuranceId(contrat.getBrancheAssurance() != null ? contrat.getBrancheAssurance().getId() : null)
                .brancheAssuranceCode(contrat.getBrancheAssurance() != null ? contrat.getBrancheAssurance().getCode() : null)
                .brancheAssuranceLibelle(contrat.getBrancheAssurance() != null ? contrat.getBrancheAssurance().getLibelle() : null)
                .compagnieAssuranceId(contrat.getCompagnieAssurance() != null ? contrat.getCompagnieAssurance().getId() : null)
                .compagnieAssuranceNom(contrat.getCompagnieAssurance() != null ? contrat.getCompagnieAssurance().getNom() : null)
                .conventionId(contrat.getConvention() != null ? contrat.getConvention().getId() : null)
                .conventionIntitule(contrat.getConvention() != null ? contrat.getConvention().getIntitule() : null)
                .categorieClientId(contrat.getCategorieClient() != null ? contrat.getCategorieClient().getId() : null)
                .categorieClientCode(contrat.getCategorieClient() != null ? contrat.getCategorieClient().getCode() : null)
                .categorieClientLibelle(contrat.getCategorieClient() != null ? contrat.getCategorieClient().getLibelle() : null)
                .contratOrigineId(contrat.getContratOrigine() != null ? contrat.getContratOrigine().getId() : null)
                .contratOrigineReference(contrat.getContratOrigine() != null ? ContractActivity.reference(contrat.getContratOrigine()).label() : null)
                .renouvele(contrat.getRenouvele())
                .modeTermeRenouvellement(contrat.getModeTermeRenouvellement())
                .renouvellementTermeCompagnieEligible(renewalPolicy.isCompanyTermEligible(contrat))
                .usageId(contrat.getUsage() != null ? contrat.getUsage().getId() : null)
                .usageCode(contrat.getUsage() != null ? contrat.getUsage().getCode() : null)
                .usageLibelle(contrat.getUsage() != null ? contrat.getUsage().getLibelle() : null)
                .groupeUsageAttestationCode(groupeUsageAttestationCode != null ? groupeUsageAttestationCode : usageStockCode(contrat.getUsage()))
                .groupeUsageAttestationLibelle(contrat.getCategorieClient() != null && contrat.getCategorieClient().getGroupeUsageAttestation() != null
                        ? contrat.getCategorieClient().getGroupeUsageAttestation().getLibelle()
                        : contrat.getUsage() != null && contrat.getUsage().getGroupeUsageAttestation() != null
                                ? contrat.getUsage().getGroupeUsageAttestation().getLibelle()
                                : null)
                .consommeAttestation(contrat.getUsage() != null ? contrat.getUsage().getConsommeAttestation() : null)
                .grilleTarifaireId(contrat.getGrilleTarifaire() != null ? contrat.getGrilleTarifaire().getId() : null)
                .grilleTarifaireLibelle(contrat.getGrilleTarifaire() != null ? contrat.getGrilleTarifaire().getLibelle() : null)
                .dateEffet(contrat.getDateEffet())
                .dateEcheance(contrat.getDateEcheance())
                .numeroAttestation(contrat.getNumeroAttestation())
                .echeance(contrat.getEcheance())
                .typeRenouvellement(contrat.getTypeRenouvellement())
                .modePaiement(contrat.getModePaiement())
                .modeReglement(contrat.getModeReglement())
                .numeroBonCommande(contrat.getNumeroBonCommande())
                .montantBulletin(contrat.getMontantBulletin())
                .typePayeurPrime(contrat.getTypePayeurPrime() == null
                        ? TypePayeurPrime.SOUSCRIPTEUR
                        : contrat.getTypePayeurPrime())
                .payeurPrimeClientId(contrat.getPayeurPrime() == null ? null : contrat.getPayeurPrime().getId())
                .payeurPrimeNom(contrat.getPayeurPrime() == null ? null : contrat.getPayeurPrime().getNomAffichage())
                .groupeFacturationId(contrat.getGroupeFacturation() == null ? null : contrat.getGroupeFacturation().getId())
                .groupeFacturationNom(contrat.getGroupeFacturation() == null ? null : contrat.getGroupeFacturation().getLibelle())
                .modeFacturation(contrat.getModeFacturation() == null
                        ? ModeFacturationContrat.DIRECTE
                        : contrat.getModeFacturation())
                .periodicite(contrat.getPeriodicite())
                .fractionnement(contrat.getFractionnement())
                .tauxRc(contrat.getTauxRc())
                .reductionSaharienne(contrat.getReductionSaharienne())
                .justificatifSahara(contrat.getJustificatifSahara())
                .coefficientSahara(contrat.getCoefficientSahara())
                .modeSaisieGaranties(contrat.getModeSaisieGaranties())
                .saisiePrimeNette(contrat.getSaisiePrimeNette())
                .nombreVehicules(contrat.getNombreVehicules())
                .nombreRemorques(contrat.getNombreRemorques())
                .brouillon(contrat.getBrouillon())
                .prospection(contrat.getProspection())
                .assistance(selectedMouvement == null
                        ? Boolean.TRUE.equals(contrat.getAssistance()) || !assistances.isEmpty()
                        : !assistances.isEmpty())
                .crmPartage(contrat.getCrmPartage())
                .crmPartageValeur(contrat.getCrmPartageValeur())
                .libelleReleve(contrat.getLibelleReleve())
                .notes(contrat.getNotes())
                .clients(clients)
                .vehicules(vehicules)
                .remorques(remorques)
                .garanties(garanties)
                .assistances(assistances)
                .mouvements(mouvements)
                .elementsFacturables(elementsFacturables)
                .targetSummaries(targetSummaries)
                .quittanceGenerale(quittanceGenerale)
                .build();
        applyMovementHeaderSnapshot(response, selectedMouvement);
        return response;
    }

    private void applyMovementHeaderSnapshot(ContratResponse response, MouvementContrat mouvement) {
        if (mouvement == null) return;
        String attestation = response.getVehicules().stream()
                .map(ContratResponse.VehiculeView::getNumeroAttestation)
                .filter(value -> value != null && !value.isBlank()).findFirst().orElse(null);
        if (attestation == null) {
            attestation = response.getRemorques().stream()
                    .map(ContratResponse.RemorqueView::getNumeroAttestation)
                    .filter(value -> value != null && !value.isBlank()).findFirst().orElse(null);
        }
        boolean initialMovement = mouvement.getTypeMouvement() != null
                && (mouvement.getTypeMouvement().getCategorie() == CategorieMouvementContrat.AFFAIRE_NOUVELLE
                || mouvement.getTypeMouvement().getCategorie() == CategorieMouvementContrat.RENOUVELLEMENT);
        // Older initial snapshots predate assignment of the contract-header attestation.
        if (attestation != null || !initialMovement) {
            response.setNumeroAttestation(attestation);
        }
        if (response.getTypeContrat() == TypeContrat.CONVENTION && mouvement.getTypeMouvement() != null
                && mouvement.getTypeMouvement().getCategorie() == CategorieMouvementContrat.AVENANT) {
            response.setModeReglement(mouvement.getModeReglementConvention() == null ? null
                    : mouvement.getModeReglementConvention().name().toLowerCase(Locale.ROOT));
            response.setNumeroBonCommande(mouvement.getNumeroBonCommande());
            response.setMontantBulletin(mouvement.getMontantBulletin());
        }
    }

    private List<ContratResponse.GarantieView> inheritedGuaranteesAtMovement(
            Contrat contrat,
            MouvementContrat selectedMouvement,
            List<ContratResponse.VehiculeView> vehicules,
            List<ContratResponse.RemorqueView> remorques
    ) {
        Set<Long> vehiculeIds = vehicules.stream()
                .map(ContratResponse.VehiculeView::getVehiculeId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        Set<Long> remorqueIds = remorques.stream()
                .map(ContratResponse.RemorqueView::getRemorqueId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());

        List<MouvementContrat> chronology = contrat.getMouvements().stream()
                .filter(mouvement -> mouvement.getStatut() != StatutMouvementContrat.ANNULE)
                .sorted(Comparator
                        .comparing(MouvementContrat::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(MouvementContrat::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        int selectedIndex = chronology.indexOf(selectedMouvement);
        for (int index = selectedIndex; index >= 0; index--) {
            List<MouvementGarantie> effectiveSnapshots = effectiveGuaranteeSnapshots(
                    mouvementGarantieRepository.findByMouvementContratId(chronology.get(index).getId())
            );
            if (!effectiveSnapshots.isEmpty()) {
                return effectiveSnapshots.stream()
                        .filter(snapshot -> guaranteeTargets(snapshot, vehiculeIds, remorqueIds))
                        .sorted(Comparator.comparing(MouvementGarantie::getId))
                        .map(this::toGarantieView)
                        .toList();
            }
        }

        return activeGarantiesForView(contrat).stream()
                .filter(garantie -> guaranteeTargets(garantie, vehiculeIds, remorqueIds))
                .map(this::toGarantieView)
                .toList();
    }

    private List<MouvementGarantie> effectiveGuaranteeSnapshots(List<MouvementGarantie> snapshots) {
        for (NatureSnapshotMouvement nature : List.of(
                NatureSnapshotMouvement.APRES,
                NatureSnapshotMouvement.AJOUT,
                NatureSnapshotMouvement.COURANT
        )) {
            List<MouvementGarantie> matching = snapshots.stream()
                    .filter(snapshot -> snapshot.getNature() == nature)
                    .toList();
            if (!matching.isEmpty()) {
                return matching;
            }
        }
        return List.of();
    }

    private boolean guaranteeTargets(
            MouvementGarantie snapshot,
            Set<Long> vehiculeIds,
            Set<Long> remorqueIds
    ) {
        if (snapshot.getVehicule() != null) {
            return vehiculeIds.contains(snapshot.getVehicule().getId());
        }
        if (snapshot.getRemorque() != null) {
            return remorqueIds.contains(snapshot.getRemorque().getId());
        }
        return true;
    }

    private boolean guaranteeTargets(
            ContratGarantie garantie,
            Set<Long> vehiculeIds,
            Set<Long> remorqueIds
    ) {
        if (garantie.getVehicule() != null) {
            return vehiculeIds.contains(garantie.getVehicule().getId());
        }
        if (garantie.getRemorque() != null) {
            return remorqueIds.contains(garantie.getRemorque().getId());
        }
        return true;
    }

    private String numeroActeAffiche(MouvementContrat mouvement, int positionChronologique) {
        String numero = mouvement.getNumeroMouvement();
        if (numero != null && numero.trim().matches("\\d+")) {
            return numero.trim();
        }
        return String.valueOf(positionChronologique);
    }

    private ContratResponse.MouvementView toMouvementView(
            MouvementContrat mouvement,
            int fallbackPosition
    ) {
        return ContratResponse.MouvementView.builder()
                .id(mouvement.getId())
                .code(mouvement.getTypeMouvement() != null ? mouvement.getTypeMouvement().getCode() : null)
                .libelle(mouvement.getTypeMouvement() != null ? mouvement.getTypeMouvement().getLibelle() : null)
                .categorie(mouvement.getTypeMouvement() != null && mouvement.getTypeMouvement().getCategorie() != null
                        ? mouvement.getTypeMouvement().getCategorie().name()
                        : null)
                .statut(mouvement.getStatut() != null ? mouvement.getStatut().name() : null)
                .numeroMouvement(numeroActeAffiche(mouvement, fallbackPosition))
                .dateEffet(mouvement.getDateEffet())
                .dateEcheance(mouvement.getDateEcheance())
                .primeNette(mouvement.getPrimeNette())
                .taxe(mouvement.getTaxe())
                .taxeParafiscale(mouvement.getTaxeParafiscale())
                .accessoire(mouvement.getAccessoire())
                .cnpac(mouvement.getCnpac())
                .primeTotale(mouvement.getPrimeTotale())
                .build();
    }

    private AssistanceContratResponse toAssistanceResponse(AssistanceContrat assistance) {
        int trimestres = "MOIS".equalsIgnoreCase(assistance.getUnite()) && assistance.getDuree() != null
                ? Math.max(1, (int) Math.ceil(assistance.getDuree() / 3.0))
                : assistance.getDuree() == null
                        ? AssistanceContratService.resolveAssistanceQuarterCount(
                                assistance.getDateEffet(), assistance.getDateEcheance()
                        )
                        : assistance.getDuree();
        BigDecimal prorata = BigDecimal.valueOf(trimestres).divide(BigDecimal.valueOf(4), 8, RoundingMode.HALF_UP);
        return AssistanceContratResponse.builder()
                .brancheAssuranceId(assistance.getBrancheAssurance() == null
                        ? null : assistance.getBrancheAssurance().getId())
                .brancheAssuranceCode(assistance.getBrancheAssurance() == null
                        ? "ASSISTANCE" : assistance.getBrancheAssurance().getCode())
                .brancheAssuranceLibelle(assistance.getBrancheAssurance() == null
                        ? "Assistance" : assistance.getBrancheAssurance().getLibelle())
                .typeAssistance(assistance.getProduitAssistance() == null
                        ? "Assistance Automobile"
                        : assistance.getProduitAssistance().getType())
                .id(assistance.getId())
                .contratId(assistance.getContrat() != null ? assistance.getContrat().getId() : null)
                .mouvementContratId(assistance.getMouvementContrat() != null ? assistance.getMouvementContrat().getId() : null)
                .vehiculeId(assistance.getVehicule() != null ? assistance.getVehicule().getId() : null)
                .vehiculeImmatriculation(assistance.getVehicule() != null ? assistance.getVehicule().getImmatriculation() : null)
                .compagnieAssistanceId(assistance.getCompagnieAssistance() != null ? assistance.getCompagnieAssistance().getId() : null)
                .compagnieAssistanceLibelle(assistance.getCompagnieAssistance() != null ? assistance.getCompagnieAssistance().getNom() : null)
                .produitAssistanceId(assistance.getProduitAssistance() != null ? assistance.getProduitAssistance().getId() : null)
                .tarifProduitAssistanceId(assistance.getTarifProduitAssistance() != null ? assistance.getTarifProduitAssistance().getId() : null)
                .produit(assistance.getProduit())
                .libelleReleve(assistance.getLibelleReleve())
                .dateSouscription(assistance.getDateSouscription())
                .dateEffet(assistance.getDateEffet())
                .dateEcheance(assistance.getDateEcheance())
                .echeanceCode(assistance.getEcheanceCode())
                .numeroContratOuQuittance(assistance.getNumeroContratOuQuittance())
                .duree(assistance.getDuree())
                .unite(assistance.getUnite())
                .codePromo(assistance.getCodePromo())
                .montantReduction(assistance.getMontantReduction())
                .trimestres(trimestres)
                .prorataRatio(prorata.setScale(2, RoundingMode.HALF_UP))
                .primeNette(assistance.getPrimeNette())
                .primeTotale(assistance.getPrimeTotale())
                .elementFacturableId(assistance.getElementFacturable() != null ? assistance.getElementFacturable().getId() : null)
                .lignesTarification(assistance.getLignesTarification() == null ? List.of()
                        : assistance.getLignesTarification().stream()
                                .map(line -> AssistanceContratResponse.LigneTarification.builder()
                                        .assureId(line.getAssure().getId())
                                        .assureNom(line.getAssure().getNomAffichage())
                                        .age(line.getAge())
                                        .dureeTarifMois(line.getTarifProduitAssistance().getDureeMois())
                                        .ageMin(line.getTarifProduitAssistance().getAgeMin())
                                        .ageMax(line.getTarifProduitAssistance().getAgeMax())
                                        .primeNette(line.getPrimeNette())
                                        .primeTotale(line.getPrimeTotale())
                                        .montantReduction(line.getMontantReduction())
                                        .build())
                                .toList())
                .build();
    }

    private QuittanceResponse buildQuittanceGenerale(Contrat contrat, boolean include) {
        if (!include) {
            return null;
        }
        QuittanceResponse saved = buildSavedQuittanceGenerale(contrat);
        if (saved != null) {
            return saved;
        }
        if (contrat.getDateEffet() == null) {
            return null;
        }
        List<Vehicule> vehiculesActifs = activeVehiculesForView(contrat);
        List<Remorque> remorquesActives = activeRemorquesForView(contrat);
        List<ContratGarantie> garantiesActives = activeGarantiesForView(contrat);
        if (garantiesActives.isEmpty()) {
            return null;
        }
        return calculateDraftQuittance(contrat, garantiesActives, vehiculesActifs, remorquesActives);
    }

    private QuittanceResponse calculateDraftQuittance(
            Contrat contrat,
            List<ContratGarantie> garanties,
            List<Vehicule> vehicules,
            List<Remorque> remorques
    ) {
        if (contrat.getDateEffet() == null || garanties == null || garanties.isEmpty()) {
            return null;
        }
        int unitesCnpac = countCnpacUnits(garanties, vehicules, remorques);
        QuittanceCalculService.Resultat calcul = quittanceCalculService.calculer(
                contrat, null, garanties, unitesCnpac, contrat.getDateEffet());
        List<QuittanceResponse.TargetSummary> targetSummaries = elementFacturableCibleService.calculer(
                contrat,
                garanties,
                vehicules,
                remorques,
                contrat.getDateEffet()
        );
        return QuittanceResponse.builder()
                .numeroContrat(contrat.getNumeroContrat())
                .type("AN")
                .categorie("TOTAL")
                .globale(true)
                .dateDebut(contrat.getDateEffet())
                .dateFin(contrat.getDateEcheance())
                .primeNette(calcul.primeNette())
                .taxe(calcul.taxe())
                .taxeParafiscale(calcul.taxeParafiscale())
                .accessoire(calcul.accessoire())
                .cnpac(calcul.cnpac())
                .primeTotale(calcul.primeTotale())
                .lignes(calcul.lignes().stream().map(this::toQuittanceLigneResponse).toList())
                .garanties(garanties.stream()
                        .map(garantie -> toQuittanceGarantieResponse(garantie, vehicules, remorques))
                        .toList())
                .targetSummaries(targetSummaries)
                .build();
    }

    private boolean sameTariffSnapshot(ContratGarantie left, ContratGarantie right) {
        return sameEntity(left.getLigneGrilleTarifaire(), right.getLigneGrilleTarifaire())
                && sameEntity(left.getFormuleGarantiePersonne(), right.getFormuleGarantiePersonne())
                && left.getModeSelectionne() == right.getModeSelectionne()
                && left.getSourceValeurSelectionnee() == right.getSourceValeurSelectionnee()
                && sameAmount(left.getValeurVenale(), right.getValeurVenale())
                && sameAmount(left.getValeurNeuf(), right.getValeurNeuf())
                && sameAmount(left.getValeurGlace(), right.getValeurGlace())
                && Objects.equals(left.getFormule(), right.getFormule())
                && sameAmount(left.getMontantDeces(), right.getMontantDeces())
                && sameAmount(left.getMontantInvalidite(), right.getMontantInvalidite())
                && sameAmount(left.getMontantFraisMedicaux(), right.getMontantFraisMedicaux())
                && sameAmount(left.getMontantFraisHospitalisation(), right.getMontantFraisHospitalisation())
                && sameAmount(left.getMontantFraisFuneraires(), right.getMontantFraisFuneraires())
                && sameAmount(left.getMontantFraisChirurgie(), right.getMontantFraisChirurgie())
                && sameAmount(left.getAccessoire(), right.getAccessoire())
                && sameAmount(left.getCapital(), right.getCapital())
                && sameAmount(left.getTaux(), right.getTaux())
                && sameAmount(left.getPrime(), right.getPrime())
                && sameAmount(left.getTauxFranchise(), right.getTauxFranchise())
                && sameAmount(left.getFranchiseMinimale(), right.getFranchiseMinimale());
    }

    private void applyTariffSnapshot(ContratGarantie target, ContratGarantie source) {
        target.setLigneGrilleTarifaire(source.getLigneGrilleTarifaire());
        target.setModeSelectionne(source.getModeSelectionne());
        target.setSourceValeurSelectionnee(source.getSourceValeurSelectionnee());
        target.setFormuleGarantiePersonne(source.getFormuleGarantiePersonne());
        target.setValeurVenale(source.getValeurVenale());
        target.setValeurNeuf(source.getValeurNeuf());
        target.setValeurGlace(source.getValeurGlace());
        target.setFormule(source.getFormule());
        target.setMontantDeces(source.getMontantDeces());
        target.setMontantInvalidite(source.getMontantInvalidite());
        target.setMontantFraisMedicaux(source.getMontantFraisMedicaux());
        target.setMontantFraisHospitalisation(source.getMontantFraisHospitalisation());
        target.setMontantFraisFuneraires(source.getMontantFraisFuneraires());
        target.setMontantFraisChirurgie(source.getMontantFraisChirurgie());
        target.setAccessoire(source.getAccessoire());
        target.setCapital(source.getCapital());
        target.setTaux(source.getTaux());
        target.setPrime(source.getPrime());
        target.setTauxFranchise(source.getTauxFranchise());
        target.setFranchiseMinimale(source.getFranchiseMinimale());
    }

    private boolean sameEntity(BaseEntity left, BaseEntity right) {
        return Objects.equals(left == null ? null : left.getId(), right == null ? null : right.getId());
    }

    private boolean sameAmount(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    private QuittanceResponse buildSavedQuittanceGenerale(Contrat contrat) {
        Quittance quittance = (contrat.getQuittances() == null ? List.<Quittance>of() : contrat.getQuittances()).stream()
                .filter(item -> Boolean.TRUE.equals(item.getGlobale()))
                .filter(this::isContratQuittanceGenerale)
                .max(Comparator.comparing(Quittance::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
        if (quittance == null) {
            return null;
        }
        return buildSavedQuittanceResponse(contrat, quittance);
    }

    private QuittanceResponse buildSavedQuittanceMouvement(Contrat contrat, Long mouvementId) {
        MouvementContrat mouvement = mouvementContratRepository.findByContratIdAndId(contrat.getId(), mouvementId)
                .orElseThrow(() -> new ResourceNotFoundException("MouvementContrat", mouvementId));
        return quittanceRepository.findByMouvementContratIdOrderByCreatedAtDesc(mouvement.getId()).stream()
                .findFirst()
                .map(quittance -> buildSavedQuittanceResponse(contrat, quittance))
                .orElse(null);
    }

    private QuittanceResponse buildSavedQuittanceResponse(Contrat contrat, Quittance quittance) {
        ElementFacturable elementFacturable = quittance.getElementFacturable();
        Long elementFacturableId = elementFacturable == null ? null : elementFacturable.getId();
        List<QuittanceResponse.TargetSummary> targetSummaries = elementFacturableId == null
                ? List.of()
                : elementFacturableCibleService.listByElementFacturable(elementFacturableId);
        return QuittanceResponse.builder()
                .id(quittance.getId())
                .contratId(contrat.getId())
                .numeroContrat(contrat.getNumeroContrat())
                .mouvementContratId(quittance.getMouvementContrat() == null ? null : quittance.getMouvementContrat().getId())
                .codeMouvement(quittance.getMouvementContrat() != null && quittance.getMouvementContrat().getTypeMouvement() != null ? quittance.getMouvementContrat().getTypeMouvement().getCode() : null)
                .typeImpactMouvement(quittance.getMouvementContrat() != null && quittance.getMouvementContrat().getTypeMouvement() != null && quittance.getMouvementContrat().getTypeMouvement().getTypeImpact() != null ? quittance.getMouvementContrat().getTypeMouvement().getTypeImpact().name() : null)
                .elementFacturableId(elementFacturableId)
                .numeroQuittance(quittance.getNumeroQuittance())
                .type(quittance.getType())
                .categorie(quittance.getCategorie())
                .globale(quittance.getGlobale())
                .dateDebut(quittance.getDateDebut())
                .dateFin(quittance.getDateFin())
                .primeNette(quittance.getPrimeNette())
                .taxe(quittance.getTaxe())
                .taxeParafiscale(quittance.getTaxeParafiscale())
                .accessoire(quittance.getAccessoire())
                .cnpac(quittance.getCnpac())
                .primeTotale(quittance.getPrimeTotale())
                .lignes((quittance.getLignes() == null ? List.<LigneQuittance>of() : quittance.getLignes()).stream()
                        .sorted(Comparator.comparing(LigneQuittance::getOrdre, Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(this::toSavedQuittanceLigneResponse)
                        .toList())
                .garanties(buildSavedQuittanceGaranties(quittance))
                .targetSummaries(targetSummaries)
                .build();
    }

    private List<QuittanceResponse.GarantieLigne> buildSavedQuittanceGaranties(Quittance quittance) {
        MouvementContrat mouvement = quittance.getMouvementContrat();
        if (mouvement == null) {
            return List.of();
        }

        List<Vehicule> vehicules = mouvementVehiculeRepository.findByMouvementContratId(mouvement.getId()).stream()
                .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.AVANT)
                .sorted(Comparator.comparing(MouvementVehicule::getId))
                .map(MouvementVehicule::getVehicule)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<Remorque> remorques = mouvementRemorqueRepository.findByMouvementContratId(mouvement.getId()).stream()
                .filter(snapshot -> snapshot.getNature() != NatureSnapshotMouvement.AVANT)
                .sorted(Comparator.comparing(MouvementRemorque::getId))
                .map(MouvementRemorque::getRemorque)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<MouvementGarantie> snapshots = mouvementGarantieRepository.findByMouvementContratId(mouvement.getId());
        boolean differentialMovement = mouvement.getTypeMouvement() != null
                && mouvement.getTypeMouvement().getTypeImpact() == TypeImpactMouvement.DIFFERENTIEL;
        boolean hasDifferentialSnapshots = snapshots.stream()
                .anyMatch(snapshot -> snapshot.getNature() == NatureSnapshotMouvement.DIFFERENTIEL);

        return snapshots.stream()
                .filter(snapshot -> differentialMovement || hasDifferentialSnapshots
                        ? snapshot.getNature() == NatureSnapshotMouvement.DIFFERENTIEL
                        : snapshot.getNature() != NatureSnapshotMouvement.AVANT)
                .sorted(Comparator.comparing(MouvementGarantie::getId))
                .map(snapshot -> toQuittanceGarantieResponse(snapshot, vehicules, remorques))
                .toList();
    }

    private boolean isContratQuittanceGenerale(Quittance quittance) {
        ElementFacturable elementFacturable = quittance.getElementFacturable();
        if (elementFacturable == null) {
            return quittance.getMouvementContrat() == null;
        }
        return elementFacturable.getNature() == NatureElementFacturable.CONTRAT;
    }

    private int countCnpacUnits(List<ContratGarantie> garanties, List<Vehicule> vehicules, List<Remorque> remorques) {
        Set<String> units = new LinkedHashSet<>();
        for (ContratGarantie garantie : garanties == null ? List.<ContratGarantie>of() : garanties) {
            if (!isResponsabiliteCivile(garantie)) {
                continue;
            }
            String key = targetUnitKey(garantie, vehicules, remorques);
            if (key != null) {
                units.add(key);
            }
        }
        if (!units.isEmpty()) {
            return units.size();
        }
        int fallbackUnits = (vehicules == null ? 0 : vehicules.size()) + (remorques == null ? 0 : remorques.size());
        return Math.max(1, fallbackUnits);
    }

    private boolean isResponsabiliteCivile(ContratGarantie contratGarantie) {
        if (contratGarantie == null || contratGarantie.getGarantie() == null) {
            return false;
        }
        Garantie garantie = contratGarantie.getGarantie();
        String code = garantie.getCode() == null ? "" : garantie.getCode().trim().toUpperCase(Locale.ROOT);
        return Boolean.TRUE.equals(garantie.getResponsabiliteCivile()) || "RC".equals(code);
    }

    private String targetUnitKey(ContratGarantie garantie, List<Vehicule> vehicules, List<Remorque> remorques) {
        if (garantie.getVehicule() != null) {
            Long id = garantie.getVehicule().getId();
            return "V:" + (id != null ? id : identityIndex(vehicules, garantie.getVehicule()));
        }
        if (garantie.getRemorque() != null) {
            Long id = garantie.getRemorque().getId();
            return "R:" + (id != null ? id : identityIndex(remorques, garantie.getRemorque()));
        }
        return "CONTRAT";
    }

    private int identityIndex(List<?> items, Object target) {
        if (items != null) {
            for (int index = 0; index < items.size(); index++) {
                if (items.get(index) == target) {
                    return index;
                }
            }
        }
        return System.identityHashCode(target);
    }

    private Marque resolveMarque(Long marqueId, String marqueLibelle, boolean createIfMissing) {
        if (marqueId != null) {
            return marqueRepository.findById(marqueId)
                    .orElseThrow(() -> new ResourceNotFoundException("Marque", marqueId));
        }
        if (!hasText(marqueLibelle)) {
            return null;
        }
        String libelle = marqueLibelle.trim();
        return marqueRepository.findByLibelleIgnoreCase(libelle)
                .orElseGet(() -> createIfMissing ? marqueRepository.save(Marque.builder()
                        .libelle(libelle)
                        .actif(true)
                        .build()) : Marque.builder().libelle(libelle).actif(true).build());
    }

    private Carrosserie resolveCarrosserie(Long carrosserieId, String carrosserieLibelle, boolean createIfMissing) {
        if (carrosserieId != null) {
            return carrosserieRepository.findById(carrosserieId)
                    .orElseThrow(() -> new ResourceNotFoundException("Carrosserie", carrosserieId));
        }
        if (!hasText(carrosserieLibelle)) {
            return null;
        }
        String libelle = carrosserieLibelle.trim();
        return carrosserieRepository.findByLibelleIgnoreCase(libelle)
                .orElseGet(() -> createIfMissing ? carrosserieRepository.save(Carrosserie.builder()
                        .libelle(libelle)
                        .actif(true)
                        .build()) : Carrosserie.builder().libelle(libelle).actif(true).build());
    }

    private CategorieTransport resolveCategorieTransport(Long categorieTransportId) {
        if (categorieTransportId == null) {
            return null;
        }
        return categorieTransportRepository.findById(categorieTransportId)
                .orElseThrow(() -> new ResourceNotFoundException("CategorieTransport", categorieTransportId));
    }

    private void validateCategorieTransport(Usage usage, CategorieTransport categorieTransport) {
        if (usage == null) {
            return;
        }
        if (Boolean.TRUE.equals(usage.getByCategorieTransport()) && categorieTransport == null) {
            throw new BadRequestException("La categorie transport est obligatoire pour l'usage " + usage.getCode());
        }
        if (!Boolean.TRUE.equals(usage.getByCategorieTransport()) && categorieTransport != null) {
            throw new BadRequestException("La categorie transport n'est pas applicable pour l'usage " + usage.getCode());
        }
    }

    private QuittanceCalculService.Resultat buildManualQuittanceResult(CreateContratRequest request) {
        if (request.getQuittances() == null || request.getQuittances().isEmpty()) {
            return null;
        }
        if (request.getTypeContrat() != com.assurance.enums.TypeContrat.PARTICULIER) {
            throw new BadRequestException("La quittance manuelle est autorisee uniquement pour les contrats particuliers");
        }

        List<QuittanceCalculService.Ligne> lignes = new ArrayList<>();
        BigDecimal primeNette = BigDecimal.ZERO;
        BigDecimal taxe = BigDecimal.ZERO;
        BigDecimal taxeParafiscale = BigDecimal.ZERO;
        BigDecimal accessoire = BigDecimal.ZERO;
        BigDecimal cnpac = BigDecimal.ZERO;
        BigDecimal primeTotale = BigDecimal.ZERO;

        for (CreateContratRequest.QuittanceInput input : request.getQuittances()) {
            if (input == null || input.getCategorie() == null || input.getCategorie() == CategorieQuittance.TOTAL) {
                continue;
            }
            BigDecimal lignePrimeNette = scale(zeroIfNull(input.getPrimeNette()));
            BigDecimal ligneTaxe = scale(zeroIfNull(input.getTaxe()));
            BigDecimal ligneTaxeParafiscale = scale(zeroIfNull(input.getTaxeParafiscale()));
            BigDecimal ligneAccessoire = scale(zeroIfNull(input.getAccessoire()));
            BigDecimal ligneCnpac = scale(zeroIfNull(input.getCnpac()));
            BigDecimal lignePrimeTotale = input.getPrimeTotale() == null
                    ? scale(lignePrimeNette.add(ligneTaxe).add(ligneTaxeParafiscale).add(ligneAccessoire).add(ligneCnpac))
                    : scale(input.getPrimeTotale());

            lignes.add(new QuittanceCalculService.Ligne(
                    input.getCategorie(),
                    input.getOrdre() == null ? defaultQuittanceOrder(input.getCategorie()) : input.getOrdre(),
                    false,
                    lignePrimeNette,
                    ligneTaxe,
                    ligneTaxeParafiscale,
                    ligneAccessoire,
                    ligneCnpac,
                    lignePrimeTotale
            ));
            primeNette = primeNette.add(lignePrimeNette);
            taxe = taxe.add(ligneTaxe);
            taxeParafiscale = taxeParafiscale.add(ligneTaxeParafiscale);
            accessoire = accessoire.add(ligneAccessoire);
            cnpac = cnpac.add(ligneCnpac);
            primeTotale = primeTotale.add(lignePrimeTotale);
        }

        if (lignes.isEmpty()) {
            return null;
        }
        lignes.sort((left, right) -> Integer.compare(left.ordre(), right.ordre()));
        lignes.add(new QuittanceCalculService.Ligne(
                CategorieQuittance.TOTAL,
                99,
                true,
                scale(primeNette),
                scale(taxe),
                scale(taxeParafiscale),
                scale(accessoire),
                scale(cnpac),
                scale(primeTotale)
        ));
        return new QuittanceCalculService.Resultat(
                lignes,
                scale(primeNette),
                scale(taxe),
                scale(taxeParafiscale),
                scale(accessoire),
                scale(cnpac),
                scale(primeTotale)
        );
    }

    private int defaultQuittanceOrder(CategorieQuittance categorie) {
        return switch (categorie) {
            case AUTOMOBILE -> 10;
            case CORPOREL -> 20;
            case EVCAT -> 30;
            case ASSISTANCE -> 40;
            case TOTAL -> 99;
        };
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private QuittanceResponse.Ligne toQuittanceLigneResponse(QuittanceCalculService.Ligne ligne) {
        return QuittanceResponse.Ligne.builder()
                .categorie(ligne.categorie().name())
                .ordre(ligne.ordre())
                .globale(ligne.globale())
                .primeNette(ligne.primeNette())
                .taxe(ligne.taxe())
                .taxeParafiscale(ligne.taxeParafiscale())
                .accessoire(ligne.accessoire())
                .cnpac(ligne.cnpac())
                .primeTotale(ligne.primeTotale())
                .build();
    }

    private QuittanceResponse.Ligne toSavedQuittanceLigneResponse(LigneQuittance ligne) {
        return QuittanceResponse.Ligne.builder()
                .categorie(ligne.getCategorie() == null ? null : ligne.getCategorie().name())
                .ordre(ligne.getOrdre())
                .globale(ligne.getGlobale())
                .primeNette(ligne.getPrimeNette())
                .taxe(ligne.getTaxe())
                .taxeParafiscale(ligne.getTaxeParafiscale())
                .accessoire(ligne.getAccessoire())
                .cnpac(ligne.getCnpac())
                .primeTotale(ligne.getPrimeTotale())
                .build();
    }

    private QuittanceResponse.GarantieLigne toQuittanceGarantieResponse(
            ContratGarantie contratGarantie,
            List<Vehicule> vehicules,
            List<Remorque> remorques
    ) {
        Garantie garantie = contratGarantie.getGarantie();
        LigneGrilleTarifaire ligne = contratGarantie.getLigneGrilleTarifaire();
        return QuittanceResponse.GarantieLigne.builder()
                .garantieId(garantie == null ? null : garantie.getId())
                .code(garantie == null ? null : garantie.getCode())
                .libelle(garantie == null ? null : garantie.getLibelle())
                .typeGarantie(garantie == null || garantie.getTypeGarantie() == null ? null : garantie.getTypeGarantie().name())
                .vehiculeIndex(indexOfIdentity(vehicules, contratGarantie.getVehicule()))
                .remorqueIndex(indexOfIdentity(remorques, contratGarantie.getRemorque()))
                .ligneGrilleTarifaireId(ligne == null ? null : ligne.getId())
                .modeSelectionne(contratGarantie.getModeSelectionne() == null ? null : contratGarantie.getModeSelectionne().name())
                .sourceValeurSelectionnee(contratGarantie.getSourceValeurSelectionnee() == null ? null : contratGarantie.getSourceValeurSelectionnee().name())
                .formuleGarantiePersonneId(contratGarantie.getFormuleGarantiePersonne() == null ? null : contratGarantie.getFormuleGarantiePersonne().getId())
                .formule(contratGarantie.getFormule())
                .montantDeces(contratGarantie.getMontantDeces())
                .montantInvalidite(contratGarantie.getMontantInvalidite())
                .montantFraisMedicaux(contratGarantie.getMontantFraisMedicaux())
                .montantFraisHospitalisation(contratGarantie.getMontantFraisHospitalisation())
                .montantFraisFuneraires(contratGarantie.getMontantFraisFuneraires())
                .montantFraisChirurgie(contratGarantie.getMontantFraisChirurgie())
                .accessoire(contratGarantie.getAccessoire())
                .capital(contratGarantie.getCapital())
                .valeurVenale(contratGarantie.getValeurVenale())
                .valeurNeuf(contratGarantie.getValeurNeuf())
                .valeurGlace(contratGarantie.getValeurGlace())
                .taux(contratGarantie.getTaux())
                .primeAnnuelle(resolvePrimeAnnuelle(contratGarantie))
                .primeNette(contratGarantie.getPrime())
                .tauxFranchise(contratGarantie.getTauxFranchise())
                .franchiseMinimale(contratGarantie.getFranchiseMinimale())
                .build();
    }

    private QuittanceResponse.GarantieLigne toQuittanceGarantieResponse(
            MouvementGarantie snapshot,
            List<Vehicule> vehicules,
            List<Remorque> remorques
    ) {
        Garantie garantie = snapshot.getGarantie();
        LigneGrilleTarifaire ligne = snapshot.getLigneGrilleTarifaire();
        return QuittanceResponse.GarantieLigne.builder()
                .garantieId(garantie == null ? null : garantie.getId())
                .code(garantie == null ? null : garantie.getCode())
                .libelle(garantie == null ? null : garantie.getLibelle())
                .typeGarantie(garantie == null || garantie.getTypeGarantie() == null ? null : garantie.getTypeGarantie().name())
                .vehiculeIndex(indexOfIdentity(vehicules, snapshot.getVehicule()))
                .remorqueIndex(indexOfIdentity(remorques, snapshot.getRemorque()))
                .ligneGrilleTarifaireId(ligne == null ? null : ligne.getId())
                .modeSelectionne(snapshot.getModeSelectionne() == null ? null : snapshot.getModeSelectionne().name())
                .sourceValeurSelectionnee(snapshot.getSourceValeurSelectionnee() == null ? null : snapshot.getSourceValeurSelectionnee().name())
                .formuleGarantiePersonneId(snapshot.getFormuleGarantiePersonne() == null ? null : snapshot.getFormuleGarantiePersonne().getId())
                .formule(snapshot.getFormule())
                .montantDeces(snapshot.getMontantDeces())
                .montantInvalidite(snapshot.getMontantInvalidite())
                .montantFraisMedicaux(snapshot.getMontantFraisMedicaux())
                .montantFraisHospitalisation(snapshot.getMontantFraisHospitalisation())
                .montantFraisFuneraires(snapshot.getMontantFraisFuneraires())
                .montantFraisChirurgie(snapshot.getMontantFraisChirurgie())
                .accessoire(snapshot.getAccessoire())
                .capital(snapshot.getCapital())
                .valeurVenale(snapshot.getValeurVenale())
                .valeurNeuf(snapshot.getValeurNeuf())
                .valeurGlace(snapshot.getValeurGlace())
                .taux(snapshot.getTaux())
                .primeNette(snapshot.getPrime())
                .tauxFranchise(snapshot.getTauxFranchise())
                .franchiseMinimale(snapshot.getFranchiseMinimale())
                .build();
    }

    private BigDecimal resolvePrimeAnnuelle(ContratGarantie contratGarantie) {
        BigDecimal primeNette = contratGarantie.getPrime();
        if (primeNette == null) {
            return null;
        }
        BigDecimal prorata = calculGarantieService.resolveProrata(
                contratGarantie.getContrat(),
                contratGarantie.getVehicule(),
                contratGarantie.getRemorque(),
                contratGarantie.getGarantie()
        );
        if (prorata == null || prorata.compareTo(BigDecimal.ZERO) <= 0) {
            return primeNette;
        }
        return primeNette.divide(prorata, 2, RoundingMode.HALF_UP);
    }

    private <T> Integer indexOfIdentity(List<T> source, T target) {
        if (target == null) {
            return null;
        }
        for (int index = 0; index < source.size(); index++) {
            if (source.get(index) == target) {
                return index;
            }
        }
        return null;
    }

    private Vehicule resolveVehicule(List<Vehicule> vehicules, Integer index, String contexte) {
        if (index == null || index < 0 || index >= vehicules.size()) {
            throw new BadRequestException(contexte + " cible un vehicule invalide");
        }
        return vehicules.get(index);
    }

    private Remorque resolveRemorque(List<Remorque> remorques, Integer index, String contexte) {
        if (index == null || index < 0 || index >= remorques.size()) {
            throw new BadRequestException(contexte + " cible une remorque invalide");
        }
        return remorques.get(index);
    }

    private Contrat ensureNumeroDossier(Contrat contrat) {
        if (hasText(contrat.getNumeroDossier())
                || Boolean.TRUE.equals(contrat.getBrouillon())
                || contrat.getStatut() == StatutContrat.DRAFT) {
            return contrat;
        }
        if (contrat.getAgence() == null
                || contrat.getCompagnieAssurance() == null
                || !hasText(contrat.getCompagnieAssurance().getCode())) {
            return contrat;
        }
        contrat.setNumeroDossier(nextNumeroDossier(contrat.getAgence(), contrat.getCompagnieAssurance(), contrat.getDateEffet()));
        return contratRepository.save(contrat);
    }

    private Contrat ensureNumeroDevis(Contrat contrat) {
        if (contrat == null
                || !Boolean.TRUE.equals(contrat.getProspection())
                || hasText(contrat.getNumeroDevis())) {
            return contrat;
        }
        contrat.setNumeroDevis(nextNumeroDevis(contrat.getAgence(), contrat.getCompagnieAssurance()));
        return contratRepository.save(contrat);
    }

    private synchronized String nextNumeroDossier(Agence agence, CompagnieAssurance compagnie, LocalDate dateEffet) {
        if (agence == null || agence.getId() == null) {
            throw new BadRequestException("L'agence est obligatoire pour generer le numero de dossier");
        }
        if (compagnie == null || compagnie.getId() == null || !hasText(compagnie.getCode())) {
            throw new BadRequestException("La compagnie est obligatoire pour generer le numero de dossier");
        }
        int annee = (dateEffet == null ? LocalDate.now() : dateEffet).getYear();
        NumeroDossierSequence sequence = resolveNumeroDossierSequence(agence, compagnie, annee);
        String prefixe = compagnie.getCode().trim().toUpperCase(Locale.ROOT);
        String numeroDossier;
        do {
            int numero = sequence.getProchainNumero() == null ? 1 : sequence.getProchainNumero();
            sequence.setProchainNumero(numero + 1);
            numeroDossier = formatNumeroDossier(compagnie, prefixe, annee, numero);
        } while (contratRepository.existsByAgenceIdAndNumeroDossier(agence.getId(), numeroDossier));
        numeroDossierSequenceRepository.save(sequence);
        return numeroDossier;
    }

    static String formatNumeroDossier(
            CompagnieAssurance compagnie,
            String legacyPrefix,
            int annee,
            int numero
    ) {
        String configuredPrefix = compagnie == null ? null : compagnie.getPrefixeDossier();
        if (configuredPrefix != null && !configuredPrefix.isBlank()) {
            return configuredPrefix.trim().toUpperCase(Locale.ROOT)
                    + String.format(Locale.ROOT, "%02d", Math.floorMod(annee, 100))
                    + "-"
                    + String.format(Locale.ROOT, "%04d", numero);
        }
        return legacyPrefix + "/" + annee + "/" + String.format(Locale.ROOT, "%05d", numero);
    }

    private synchronized String nextNumeroDevis(Agence agence, CompagnieAssurance compagnie) {
        if (agence == null || agence.getId() == null) {
            throw new BadRequestException("L'agence est obligatoire pour generer le numero de devis");
        }
        if (compagnie == null || compagnie.getId() == null) {
            throw new BadRequestException("La compagnie est obligatoire pour generer le numero de devis");
        }
        LocalDate referenceDate = LocalDate.now();
        String prefixe = extractCompagniePrefix(compagnie) +
                String.format(Locale.ROOT, "%02d", referenceDate.getMonthValue()) +
                String.format(Locale.ROOT, "%02d", referenceDate.getYear() % 100);
        int previousNumber = contratRepository.findNumeroDevisByAgenceIdAndPrefix(agence.getId(), prefixe).stream()
                .map(String::trim)
                .map(String::toUpperCase)
                .filter(value -> value.startsWith(prefixe))
                .map(value -> value.substring(prefixe.length()))
                .filter(value -> value.matches("\\d+"))
                .mapToInt(Integer::parseInt)
                .max()
                .orElse(0);
        String numeroDevis;
        do {
            previousNumber++;
            numeroDevis = prefixe + String.format(Locale.ROOT, "%03d", previousNumber);
        } while (contratRepository.existsByAgenceIdAndNumeroDevis(agence.getId(), numeroDevis));
        return numeroDevis;
    }

    private String extractCompagniePrefix(CompagnieAssurance compagnie) {
        String label = compagnie == null ? null : compagnie.getNom();
        if (!hasText(label) && compagnie != null) {
            label = compagnie.getCode();
        }
        if (!hasText(label)) {
            return "XX";
        }
        String withoutAccents = Normalizer.normalize(label, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String lettersOnly = withoutAccents.replaceAll("[^A-Za-z]", "").toUpperCase(Locale.ROOT);
        if (lettersOnly.length() >= 2) {
            return lettersOnly.substring(0, 2);
        }
        if (lettersOnly.length() == 1) {
            return lettersOnly + "X";
        }
        return "XX";
    }

    private NumeroDossierSequence resolveNumeroDossierSequence(Agence agence, CompagnieAssurance compagnie, int annee) {
        return numeroDossierSequenceRepository
                .findByAgenceIdAndCompagnieAssuranceIdAndAnnee(agence.getId(), compagnie.getId(), annee)
                .orElseGet(() -> numeroDossierSequenceRepository.save(NumeroDossierSequence.builder()
                        .agence(agence)
                        .compagnieAssurance(compagnie)
                        .annee(annee)
                        .prochainNumero(1)
                        .build()));
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String blankToNull(String value) {
        return hasText(value) ? value.trim() : null;
    }

    private void validateContractReference(CreateContratRequest request) {
        if (request.getTypeContrat() == null) {
            throw new BadRequestException("Le type de contrat est obligatoire");
        }
        if (Boolean.TRUE.equals(request.getProspection())) {
            return;
        }
        if (!hasText(request.getNumeroPolice())) {
            throw new BadRequestException("Numero de police obligatoire");
        }
    }

    private void validateConventionReglement(CreateContratRequest request) {
        if (request.getTypeContrat() != TypeContrat.CONVENTION) {
            return;
        }
        if (!hasText(request.getModeReglement())) {
            throw new BadRequestException("Mode de reglement obligatoire");
        }
        if (!"facture".equalsIgnoreCase(request.getModeReglement())) {
            return;
        }
        if (!hasText(request.getNumeroBonCommande())) {
            throw new BadRequestException("Numero de bon de commande obligatoire");
        }
        if (request.getMontantBulletin() == null || request.getMontantBulletin().signum() <= 0) {
            throw new BadRequestException("Montant du bulletin obligatoire");
        }
    }

    private void validateUsageForClientCategory(Contrat contrat, Usage usage) {
        if (usage == null) {
            return;
        }
        if (!Boolean.TRUE.equals(usage.getActif())) {
            throw new BadRequestException("L'usage selectionne est inactif");
        }

        CategorieClient categorie = resolveUsageCategorieClient(contrat);
        if (contrat.getConvention() != null) {
            boolean usageAutoriseConvention = contrat.getConvention().getUsages() != null
                    && contrat.getConvention().getUsages().stream()
                    .anyMatch(autorise -> autorise.getId().equals(usage.getId()));
            if (!usageAutoriseConvention) {
                throw new BadRequestException("L'usage selectionne n'est pas autorise par la convention");
            }
        }

        if (categorie == null) {
            if (contrat.getTypeContrat() == TypeContrat.PARTICULIER || contrat.getTypeContrat() == TypeContrat.FLOTTE) {
                throw new BadRequestException("La categorie client est obligatoire avant de selectionner un usage");
            }
            return;
        }
        if (!Boolean.TRUE.equals(categorie.getActif())) {
            throw new BadRequestException("La categorie client selectionnee est inactive");
        }
        boolean categorieRestreinte = categorie.getUsages() != null && !categorie.getUsages().isEmpty();
        boolean usageAutoriseCategorie = !categorieRestreinte
                || categorie.getUsages().stream().anyMatch(autorise -> autorise.getId().equals(usage.getId()));
        if (!usageAutoriseCategorie) {
            throw new BadRequestException("L'usage selectionne ne correspond pas a la categorie client");
        }
    }

    private CategorieClient resolveUsageCategorieClient(Contrat contrat) {
        return contrat.getCategorieClient();
    }

    private void synchronizeCategorieClient(Contrat contrat, boolean persist) {
        CategorieClient categorie = deriveCategorieClient(contrat);
        contrat.setCategorieClient(categorie);
        if (persist) {
            contratRepository.save(contrat);
        }
    }

    private CategorieClient deriveCategorieClient(Contrat contrat) {
        if (contrat.getConvention() != null && contrat.getConvention().getCategorieClient() != null) {
            return contrat.getConvention().getCategorieClient();
        }
        com.assurance.enums.RoleClientContrat preferredRole = contrat.getTypeContrat() == TypeContrat.FLOTTE
                ? com.assurance.enums.RoleClientContrat.PROPRIETAIRE
                : com.assurance.enums.RoleClientContrat.SOUSCRIPTEUR;
        CategorieClient preferred = categorieClientForRole(contrat, preferredRole);
        if (preferred != null || contrat.getTypeContrat() != TypeContrat.FLOTTE) {
            return preferred;
        }
        return categorieClientForRole(contrat, com.assurance.enums.RoleClientContrat.SOUSCRIPTEUR);
    }

    private CategorieClient categorieClientForRole(
            Contrat contrat,
            com.assurance.enums.RoleClientContrat role
    ) {
        return (contrat.getClients() == null ? List.<ContratClient>of() : contrat.getClients()).stream()
                .filter(link -> link.getRole() == role)
                .map(ContratClient::getClient)
                .filter(Objects::nonNull)
                .map(Client::getCategorieClient)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private ModeSaisieGarantieContrat resolveModeSaisieGaranties(CreateContratRequest request) {
        if (request.getModeSaisieGaranties() != null) {
            return request.getModeSaisieGaranties();
        }
        if (request.getTypeContrat() == null) {
            throw new BadRequestException("Le type de contrat est obligatoire");
        }
        return switch (request.getTypeContrat()) {
            case PARTICULIER -> Boolean.TRUE.equals(request.getSaisiePrimeNette())
                    ? ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE
                    : ModeSaisieGarantieContrat.MANUELLE;
            case CONVENTION, FLOTTE -> ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE;
        };
    }

    private void validateModeSaisiePourTypeContrat(
            CreateContratRequest request,
            ModeSaisieGarantieContrat modeSaisieGaranties,
            Convention convention
    ) {
        switch (request.getTypeContrat()) {
            case PARTICULIER -> {
                if (modeSaisieGaranties == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE) {
                    throw new BadRequestException("Un contrat particulier doit utiliser une saisie manuelle des garanties");
                }
            }
            case CONVENTION -> {
                if (convention == null) {
                    throw new BadRequestException("Une convention est obligatoire pour un contrat convention");
                }
                if (modeSaisieGaranties != ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE) {
                    throw new BadRequestException("Un contrat convention doit utiliser la saisie automatique par grille");
                }
            }
            case FLOTTE -> {
                if (modeSaisieGaranties != ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE) {
                    throw new BadRequestException("Un contrat flotte doit utiliser la saisie automatique par grille");
                }
            }
        }
    }

    private void validateGarantieTarget(Garantie garantie, Vehicule vehicule, Remorque remorque, Client client) {
        int targetCount = (vehicule == null ? 0 : 1) + (remorque == null ? 0 : 1) + (client == null ? 0 : 1);
        if (targetCount > 1) {
            throw new BadRequestException("Une garantie ne peut avoir qu'une seule cible");
        }
        if (garantie.getTypeGarantie() == TypeGarantie.PERSONNE && remorque != null) {
            throw new BadRequestException("Une garantie personne ne doit pas cibler une remorque");
        }
        if (garantie.getTypeGarantie() == TypeGarantie.VEHICULE && client != null) {
            throw new BadRequestException("Une garantie vehicule ne doit pas cibler un client");
        }
    }

    private void registerGarantieExclusion(
            Map<String, Garantie> exclusions,
            Garantie garantie,
            Vehicule vehicule,
            Remorque remorque,
            Client client
    ) {
        GroupeExclusionGarantie groupeExclusion = garantie.getGroupeExclusion();
        if (groupeExclusion == null || !Boolean.TRUE.equals(groupeExclusion.getActif())) {
            return;
        }
        String key = garantieTargetKey(vehicule, remorque, client) + ":" + groupeExclusion.getId();
        Garantie existing = exclusions.putIfAbsent(key, garantie);
        if (existing != null && !Objects.equals(existing.getId(), garantie.getId())) {
            throw new BadRequestException("Les garanties " + garantieLabel(existing) + " et " + garantieLabel(garantie)
                    + " ne peuvent pas etre selectionnees ensemble sur la meme cible");
        }
    }

    private String garantieTargetKey(Vehicule vehicule, Remorque remorque, Client client) {
        if (vehicule != null) {
            return "VEHICULE:" + entityKey(vehicule.getId(), vehicule);
        }
        if (remorque != null) {
            return "REMORQUE:" + entityKey(remorque.getId(), remorque);
        }
        if (client != null) {
            return "CLIENT:" + entityKey(client.getId(), client);
        }
        return "CONTRAT";
    }

    private String entityKey(Long id, Object entity) {
        return id != null ? String.valueOf(id) : "NEW:" + System.identityHashCode(entity);
    }

    private List<CreateContratRequest.GarantieInput> orderGarantieInputsByPrimeDependency(
            Contrat contrat,
            List<CreateContratRequest.GarantieInput> inputs
    ) {
        List<CreateContratRequest.GarantieInput> ordered = GarantieInputs.unique(inputs, objectMapper);
        Map<Long, Garantie> garanties = new HashMap<>();
        for (CreateContratRequest.GarantieInput input : ordered) {
            if (input != null && input.getGarantieId() != null) {
                garanties.computeIfAbsent(
                        input.getGarantieId(),
                        id -> requireGuaranteeForContract(contrat, id)
                );
            }
        }
        Map<Long, Integer> depths = new HashMap<>();
        ordered.sort(Comparator.comparingInt(input -> {
            if (input == null || input.getGarantieId() == null) {
                return 0;
            }
            return primeDependencyDepth(garanties.get(input.getGarantieId()), depths, new HashSet<>());
        }));
        return ordered;
    }

    private List<ContratGarantie> orderContratGarantiesByPrimeDependency(List<ContratGarantie> garanties) {
        List<ContratGarantie> ordered = new ArrayList<>(garanties);
        Map<Long, Integer> depths = new HashMap<>();
        ordered.sort(Comparator.comparingInt(garantie ->
                primeDependencyDepth(garantie.getGarantie(), depths, new HashSet<>())));
        return ordered;
    }

    private int primeDependencyDepth(Garantie garantie, Map<Long, Integer> depths, Set<Long> visiting) {
        if (garantie == null || garantie.getGarantieReferencePrime() == null) {
            return 0;
        }
        Long garantieId = garantie.getId();
        if (garantieId != null && depths.containsKey(garantieId)) {
            return depths.get(garantieId);
        }
        if (garantieId != null && !visiting.add(garantieId)) {
            throw new BadRequestException("Une dependance circulaire existe entre les garanties de reference");
        }
        int depth = 1 + primeDependencyDepth(garantie.getGarantieReferencePrime(), depths, visiting);
        if (garantieId != null) {
            visiting.remove(garantieId);
            depths.put(garantieId, depth);
        }
        return depth;
    }

    private BigDecimal resolvePrimeGarantieReference(
            Garantie garantie,
            Vehicule vehicule,
            Remorque remorque,
            Client client,
            List<ContratGarantie> garantiesCalculees
    ) {
        Garantie reference = garantie.getGarantieReferencePrime();
        ContratGarantie ligneReference = (garantiesCalculees == null ? List.<ContratGarantie>of() : garantiesCalculees)
                .stream()
                .filter(candidate -> candidate.getGarantie() != null
                        && Objects.equals(candidate.getGarantie().getId(), reference.getId()))
                .filter(candidate -> sameEntity(candidate.getVehicule(), vehicule)
                        && sameEntity(candidate.getRemorque(), remorque)
                        && sameEntity(candidate.getClient(), client))
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "La garantie " + garantie.getCode() + " exige la garantie de reference " + reference.getCode()
                                + " sur la meme cible"
                ));
        if (ligneReference.getPrime() == null) {
            throw new BadRequestException(
                    "La prime nette de la garantie " + reference.getCode() + " doit etre calculee avant " + garantie.getCode()
            );
        }
        return ligneReference.getPrime();
    }

    private String garantieLabel(Garantie garantie) {
        String code = blankToNull(garantie.getCode());
        return code == null ? garantie.getLibelle() : code + " - " + garantie.getLibelle();
    }

    private Usage resolveUsageCible(Contrat contrat, Vehicule vehicule, Remorque remorque) {
        if (vehicule != null) {
            return vehicule.getUsage();
        }
        if (remorque != null) {
            return remorque.getUsage();
        }
        return contrat.getUsage();
    }

    private ModeTarificationGarantie resolveModeSelectionne(Garantie garantie, LigneGrilleTarifaire ligneGrilleTarifaire, CreateContratRequest.GarantieInput input) {
        ModeTarificationGarantie mode = parseMode(input.getModeSelectionne());
        if (mode != null) {
            return mode;
        }
        if (garantie.getTypeGarantie() == TypeGarantie.PERSONNE || input.getFormuleGarantiePersonneId() != null) {
            return ModeTarificationGarantie.PROTECTION;
        }
        if (ligneGrilleTarifaire != null && ligneGrilleTarifaire.getModeTarification() != null) {
            return ligneGrilleTarifaire.getModeTarification();
        }
        if (garantie.getModeParDefaut() != null) {
            return garantie.getModeParDefaut();
        }
        if (Boolean.TRUE.equals(garantie.getAvecCapital())) {
            return ModeTarificationGarantie.CAPITAL;
        }
        return ModeTarificationGarantie.TAUX;
    }

    private boolean usesTrailerInsuredValue(Contrat contrat, Garantie garantie,
            ModeTarificationGarantie mode, Remorque remorque) {
        return contrat.getModeSaisieGaranties() == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE
                && isTrailerValueGuarantee(garantie, mode, remorque);
    }

    private boolean isTrailerValueGuarantee(Garantie garantie, ModeTarificationGarantie mode, Remorque remorque) {
        return remorque != null && mode == ModeTarificationGarantie.TAUX
                && garantie.getTypeGarantie() == TypeGarantie.VEHICULE
                && Boolean.TRUE.equals(garantie.getAvecCapital())
                && !Boolean.TRUE.equals(garantie.getResponsabiliteCivile());
    }

    private boolean hasTrailerCapitalSnapshot(Garantie garantie, CreateContratRequest.GarantieInput input,
            ModeTarificationGarantie mode, Remorque remorque) {
        return isTrailerValueGuarantee(garantie, mode, remorque)
                && parseSource(input.getSourceValeurSelectionnee()) == SourceValeurGarantie.AUCUNE
                && (input.getValeurAssuree() != null || input.getCapital() != null);
    }

    private String trailerGuaranteeLabel(Remorque remorque, Garantie garantie) {
        String registration = remorque.getImmatriculation();
        return (hasText(registration) ? "Remorque " + registration : "Remorque") + " / " + garantieLabel(garantie);
    }

    private SourceValeurGarantie resolveSourceValeurSelectionnee(
            Contrat contrat,
            Garantie garantie,
            CreateContratRequest.GarantieInput input,
            ModeTarificationGarantie modeSelectionne,
            Remorque remorque
    ) {
        if (usesTrailerInsuredValue(contrat, garantie, modeSelectionne, remorque)
                || hasTrailerCapitalSnapshot(garantie, input, modeSelectionne, remorque)) {
            return SourceValeurGarantie.AUCUNE;
        }
        SourceValeurGarantie source = parseSource(input.getSourceValeurSelectionnee());
        boolean valeurRemorque = remorque != null
                && garantie.getTypeGarantie() == TypeGarantie.VEHICULE
                && Boolean.TRUE.equals(garantie.getAvecCapital())
                && !Boolean.TRUE.equals(garantie.getResponsabiliteCivile())
                && modeSelectionne != ModeTarificationGarantie.CAPITAL
                && modeSelectionne != ModeTarificationGarantie.PROTECTION;
        if (valeurRemorque && (source == null || source == SourceValeurGarantie.AUCUNE)) {
            if (remorque.getValeurAssuree() == null) {
                throw new BadRequestException("La garantie " + garantie.getCode() + " exige une valeur assuree pour la remorque");
            }
            return SourceValeurGarantie.MANUEL;
        }
        if (source != null) {
            return source;
        }
        if (modeSelectionne == ModeTarificationGarantie.PROTECTION || garantie.getTypeGarantie() == TypeGarantie.PERSONNE) {
            return SourceValeurGarantie.AUCUNE;
        }
        if (input.getValeurVenale() != null) {
            return SourceValeurGarantie.VENALE;
        }
        if (input.getValeurNeuf() != null) {
            return SourceValeurGarantie.NEUF;
        }
        if (input.getValeurGlace() != null) {
            return SourceValeurGarantie.GLACE;
        }
        if (input.getValeurAssuree() != null || input.getCapital() != null) {
            return SourceValeurGarantie.MANUEL;
        }
        if (remorque != null && remorque.getValeurAssuree() != null) {
            return SourceValeurGarantie.MANUEL;
        }
        if (modeSelectionne == ModeTarificationGarantie.CAPITAL) {
            return SourceValeurGarantie.AUCUNE;
        }
        if (garantie.getSourceValeurParDefaut() != null) {
            return garantie.getSourceValeurParDefaut();
        }
        Set<SourceValeurGarantie> sources = allowedSources(garantie);
        if (sources.contains(SourceValeurGarantie.VENALE)) {
            return SourceValeurGarantie.VENALE;
        }
        if (sources.contains(SourceValeurGarantie.NEUF)) {
            return SourceValeurGarantie.NEUF;
        }
        if (sources.contains(SourceValeurGarantie.GLACE)) {
            return SourceValeurGarantie.GLACE;
        }
        if (sources.contains(SourceValeurGarantie.MANUEL)) {
            return SourceValeurGarantie.MANUEL;
        }
        return SourceValeurGarantie.AUCUNE;
    }

    private FormuleGarantiePersonne resolveFormuleGarantiePersonne(Long formuleId, Contrat contrat, Garantie garantie, Usage usageCible) {
        FormuleGarantiePersonne formule;
        if (garantie.getTypeGarantie() == TypeGarantie.PERSONNE
                && usageCible != null
                && !Boolean.TRUE.equals(usageCible.getGarantiesPersonne())) {
            throw new BadRequestException("L'usage " + usageCible.getCode() + " n'autorise pas les garanties personne");
        }
        if (formuleId == null) {
            if (contrat.getModeSaisieGaranties() != ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE
                    || contrat.getGrilleTarifaire() == null
                    || garantie.getTypeGarantie() != TypeGarantie.PERSONNE) {
                return null;
            }
            formule = formuleGarantiePersonneRepository
                    .findByGrilleTarifaireIdAndGarantieIdAndActifTrueOrderByOrdreAffichageAscFormuleAsc(
                            contrat.getGrilleTarifaire().getId(),
                            garantie.getId()
                    )
                    .stream()
                    .filter(candidate -> candidate.getUsage() == null || (usageCible != null && candidate.getUsage().getId().equals(usageCible.getId())))
                    .findFirst()
                    .orElse(null);
            return formule;
        }
        formule = formuleGarantiePersonneRepository.findById(formuleId)
                .orElseThrow(() -> new ResourceNotFoundException("FormuleGarantiePersonne", formuleId));
        if (!formule.getGarantie().getId().equals(garantie.getId())) {
            throw new BadRequestException("La formule personne ne correspond pas a la garantie " + garantie.getCode());
        }
        if (contrat.getGrilleTarifaire() != null && !formule.getGrilleTarifaire().getId().equals(contrat.getGrilleTarifaire().getId())) {
            throw new BadRequestException("La formule personne ne correspond pas a la grille du contrat");
        }
        if (formule.getUsage() != null && usageCible != null && !formule.getUsage().getId().equals(usageCible.getId())) {
            throw new BadRequestException("La formule personne ne correspond pas a l'usage de la cible");
        }
        return formule;
    }

    private GarantieMontants resolveGarantieMontants(
            Contrat contrat,
            CreateContratRequest.GarantieInput input,
            Garantie garantie,
            LigneGrilleTarifaire ligneGrilleTarifaire,
            Vehicule vehicule,
            Remorque remorque,
            Client client,
            Usage usageCible,
            ModeTarificationGarantie modeSelectionne,
            SourceValeurGarantie sourceValeurSelectionnee,
            FormuleGarantiePersonne formuleGarantiePersonne,
            List<ContratGarantie> garantiesCalculees
    ) {
        BigDecimal valeurVenale = firstNonNull(input.getValeurVenale(), vehicule != null ? vehicule.getValeurVenale() : null);
        BigDecimal valeurNeuf = firstNonNull(input.getValeurNeuf(), vehicule != null ? vehicule.getValeurNeuf() : null);
        BigDecimal valeurGlace = firstNonNull(input.getValeurGlace(), vehicule != null ? vehicule.getValeurGlace() : null);

        boolean trailerInsuredValue = usesTrailerInsuredValue(contrat, garantie, modeSelectionne, remorque);
        if (trailerInsuredValue) {
            if (remorque.getValeurAssuree() == null || remorque.getValeurAssuree().signum() <= 0) {
                throw new BadRequestException(trailerGuaranteeLabel(remorque, garantie) + " : une valeur assurée supérieure à zéro est obligatoire.");
            }
            valeurVenale = null;
            valeurNeuf = null;
            valeurGlace = null;
        } else if (remorque != null) {
            switch (sourceValeurSelectionnee) {
                case VENALE -> valeurVenale = firstNonNull(valeurVenale, remorque.getValeurAssuree());
                case NEUF -> valeurNeuf = firstNonNull(valeurNeuf, remorque.getValeurAssuree());
                case GLACE -> valeurGlace = firstNonNull(valeurGlace, remorque.getValeurAssuree());
                default -> { }
            }
            boolean valeurManquante = switch (sourceValeurSelectionnee) {
                case VENALE -> valeurVenale == null;
                case NEUF -> valeurNeuf == null;
                case GLACE -> valeurGlace == null;
                default -> false;
            };
            if (valeurManquante) {
                throw new BadRequestException("La garantie " + garantie.getCode() + " exige une valeur assuree pour la remorque");
            }
        }

        if (modeSelectionne == ModeTarificationGarantie.PROTECTION && formuleGarantiePersonne != null) {
            BigDecimal primeProtection = contrat.getModeSaisieGaranties() == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE
                    ? calculGarantieService.appliquerProrata(formuleGarantiePersonne.getPrimeNette(), calculGarantieService.resolveProrata(contrat, vehicule, remorque, garantie))
                    : firstNonNull(input.getPrime(), formuleGarantiePersonne.getPrimeNette());
            return new GarantieMontants(
                    valeurVenale,
                    valeurNeuf,
                    valeurGlace,
                    formuleGarantiePersonne.getFormule(),
                    formuleGarantiePersonne.getMontantDeces(),
                    formuleGarantiePersonne.getMontantInvalidite(),
                    formuleGarantiePersonne.getMontantFraisMedicaux(),
                    formuleGarantiePersonne.getMontantFraisHospitalisation(),
                    formuleGarantiePersonne.getMontantFraisFuneraires(),
                    formuleGarantiePersonne.getMontantFraisChirurgie(),
                    formuleGarantiePersonne.getAccessoire(),
                    null,
                    null,
                    primeProtection,
                    null,
                    null
            );
        }

        BigDecimal capital = trailerInsuredValue ? remorque.getValeurAssuree()
                : resolveCapital(input, garantie, ligneGrilleTarifaire, vehicule, remorque, usageCible, modeSelectionne, sourceValeurSelectionnee, valeurVenale, valeurNeuf, valeurGlace);
        boolean trailerGridPricing = remorque != null && ligneGrilleTarifaire != null
                && contrat.getModeSaisieGaranties() == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE
                && !Boolean.TRUE.equals(garantie.getResponsabiliteCivile());
        BigDecimal taux = Boolean.TRUE.equals(garantie.getResponsabiliteCivile())
                ? firstNonNull(input.getTaux(), calculGarantieService.resolveMultiplicateurRc(contrat, usageCible))
                : firstNonNull(trailerGridPricing ? null : input.getTaux(), calculGarantieService.resolveTauxLigne(ligneGrilleTarifaire, remorque != null));
        BigDecimal tauxFranchise = Boolean.TRUE.equals(garantie.getAvecFranchise())
                ? firstNonNull(trailerGridPricing ? null : input.getTauxFranchise(), calculGarantieService.resolveTauxFranchiseLigne(ligneGrilleTarifaire, remorque != null))
                : null;
        BigDecimal franchiseMinimale = Boolean.TRUE.equals(garantie.getAvecFranchiseMinimale())
                ? firstNonNull(trailerGridPricing ? null : input.getFranchiseMinimale(), calculGarantieService.resolveFranchiseMinimaleLigne(ligneGrilleTarifaire, remorque != null))
                : null;
        BigDecimal prime = resolvePrime(contrat, garantie, input, ligneGrilleTarifaire, vehicule, remorque, client, modeSelectionne, capital, taux, garantiesCalculees);

        return new GarantieMontants(
                valeurVenale,
                valeurNeuf,
                valeurGlace,
                input.getFormule(),
                input.getMontantDeces(),
                input.getMontantInvalidite(),
                input.getMontantFraisMedicaux(),
                input.getMontantFraisHospitalisation(),
                input.getMontantFraisFuneraires(),
                input.getMontantFraisChirurgie(),
                input.getAccessoire(),
                capital,
                taux,
                prime,
                tauxFranchise,
                franchiseMinimale
        );
    }

    private BigDecimal resolveCapital(
            CreateContratRequest.GarantieInput input,
            Garantie garantie,
            LigneGrilleTarifaire ligneGrilleTarifaire,
            Vehicule vehicule,
            Remorque remorque,
            Usage usageCible,
            ModeTarificationGarantie modeSelectionne,
            SourceValeurGarantie sourceValeurSelectionnee,
            BigDecimal valeurVenale,
            BigDecimal valeurNeuf,
            BigDecimal valeurGlace
    ) {
        if (Boolean.TRUE.equals(garantie.getResponsabiliteCivile())) {
            return calculGarantieService.resolveCapitalResponsabiliteCivile(usageCible);
        }
        if (modeSelectionne == ModeTarificationGarantie.CAPITAL && ligneGrilleTarifaire != null && ligneGrilleTarifaire.getCapital() != null) {
            return ligneGrilleTarifaire.getCapital();
        }
        BigDecimal valeurDirecte = firstNonNull(input.getValeurAssuree(), input.getCapital());
        if (valeurDirecte != null) {
            return valeurDirecte;
        }
        if (sourceValeurSelectionnee == SourceValeurGarantie.VENALE) {
            return valeurVenale;
        }
        if (sourceValeurSelectionnee == SourceValeurGarantie.NEUF) {
            return valeurNeuf;
        }
        if (sourceValeurSelectionnee == SourceValeurGarantie.GLACE) {
            return valeurGlace;
        }
        if (remorque != null && remorque.getValeurAssuree() != null) {
            return remorque.getValeurAssuree();
        }
        if (ligneGrilleTarifaire != null) {
            return ligneGrilleTarifaire.getCapital();
        }
        return vehicule != null ? firstNonNull(vehicule.getValeurVenale(), vehicule.getValeurNeuf(), vehicule.getValeurGlace()) : null;
    }

    private BigDecimal resolvePrime(
            Contrat contrat,
            Garantie garantie,
            CreateContratRequest.GarantieInput input,
            LigneGrilleTarifaire ligneGrilleTarifaire,
            Vehicule vehicule,
            Remorque remorque,
            Client client,
            ModeTarificationGarantie modeSelectionne,
            BigDecimal capital,
            BigDecimal taux,
            List<ContratGarantie> garantiesCalculees
    ) {
        boolean contratManuel = contrat.getModeSaisieGaranties() != ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE;
        if (contratManuel && Boolean.TRUE.equals(contrat.getSaisiePrimeNette())) {
            return input.getPrime();
        }
        if (contratManuel && garantie.getTypeGarantie() == TypeGarantie.PERSONNE) {
            return input.getPrime();
        }
        if (garantie.getGarantieReferencePrime() != null) {
            if (modeSelectionne != ModeTarificationGarantie.TAUX) {
                throw new BadRequestException("La garantie " + garantie.getCode() + " doit etre tarifee au taux pour utiliser une prime de reference");
            }
            BigDecimal primeReference = resolvePrimeGarantieReference(
                    garantie,
                    vehicule,
                    remorque,
                    client,
                    garantiesCalculees
            );
            if (taux == null) {
                throw new BadRequestException("Le taux est obligatoire pour la garantie " + garantie.getCode());
            }
            return scale(primeReference.multiply(taux).divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP));
        }
        if (Boolean.TRUE.equals(garantie.getResponsabiliteCivile())) {
            BigDecimal primeRc = calculGarantieService.calculerPrimeResponsabiliteCivile(contrat, vehicule, remorque, garantie);
            if (primeRc == null) {
                Usage usage = resolveUsageCible(contrat, vehicule, remorque);
                String plate = remorque != null ? remorque.getImmatriculation()
                        : vehicule != null ? vehicule.getImmatriculation() : null;
                String company = contrat.getCompagnieAssurance() == null ? null : contrat.getCompagnieAssurance().getNom();
                throw new BadRequestException("Tarif RC manquant"
                        + (hasText(plate) ? " pour " + plate : "")
                        + (usage != null ? " (usage " + usage.getCode() + ")" : "")
                        + (hasText(company) ? " chez " + company : "")
                        + ". Vérifiez les critères du véhicule et la période du tarif.");
            }
            return primeRc;
        }
        if (contratManuel) {
            if (capital != null && taux != null) {
                BigDecimal primeAnnuelle = capital.multiply(taux).divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP);
                BigDecimal prorata = calculGarantieService.resolveProrata(contrat, vehicule, remorque, garantie);
                return scale(primeAnnuelle.multiply(prorata));
            }
            return null;
        }
        return calculGarantieService.calculerPrimeLigne(
                ligneGrilleTarifaire,
                modeSelectionne,
                capital,
                calculGarantieService.resolveProrata(contrat, vehicule, remorque, garantie),
                remorque != null
        );
    }

    private void validateGarantieConfiguration(
            Contrat contrat,
            Garantie garantie,
            CreateContratRequest.GarantieInput input,
            ModeTarificationGarantie modeSelectionne,
            SourceValeurGarantie sourceValeurSelectionnee,
            FormuleGarantiePersonne formuleGarantiePersonne,
            LigneGrilleTarifaire ligneGrilleTarifaire,
            GarantieMontants montants,
            Remorque remorque
    ) {
        if (contrat.getModeSaisieGaranties() == ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE) {
            if (garantie.getTypeGarantie() == TypeGarantie.PERSONNE && formuleGarantiePersonne == null) {
                throw new BadRequestException("La garantie personne " + garantie.getCode() + " exige une formule de grille");
            }
            if (garantie.getTypeGarantie() == TypeGarantie.VEHICULE
                    && !Boolean.TRUE.equals(garantie.getResponsabiliteCivile())) {
                if (ligneGrilleTarifaire == null) {
                    if (remorque != null) {
                        throw new BadRequestException(trailerGuaranteeLabel(remorque, garantie) + " : aucune ligne de grille compatible.");
                    }
                    throw new BadRequestException("La garantie " + garantie.getCode() + " exige une ligne de grille tarifaire");
                }
                if (remorque != null && (!Boolean.TRUE.equals(ligneGrilleTarifaire.getActif())
                        || !matchesLigneConstraints(ligneGrilleTarifaire, null, remorque))) {
                    throw new BadRequestException(trailerGuaranteeLabel(remorque, garantie) + " : la ligne de grille est inactive ou incompatible avec la remorque.");
                }
            }
        }

        Set<ModeTarificationGarantie> modes = allowedModes(garantie);
        if (!modes.isEmpty() && !modes.contains(modeSelectionne)) {
            throw new BadRequestException("Le mode " + modeSelectionne + " n'est pas autorise pour la garantie " + garantie.getCode());
        }

        Set<SourceValeurGarantie> sources = allowedSources(garantie);
        boolean contratManuel = contrat.getModeSaisieGaranties() != ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE;
        boolean saisiePrimeNette = Boolean.TRUE.equals(contrat.getSaisiePrimeNette());
        if (contratManuel && saisiePrimeNette && montants.prime() == null) {
            throw new BadRequestException("La prime nette est obligatoire pour la garantie " + garantie.getCode());
        }
        boolean saisieManuelleContrat = contratManuel && sourceValeurSelectionnee == SourceValeurGarantie.MANUEL;
        boolean sourceValeurRequise = garantie.getTypeGarantie() == TypeGarantie.VEHICULE
                && modeSelectionne != ModeTarificationGarantie.CAPITAL
                && Boolean.TRUE.equals(garantie.getAvecCapital())
                && sources.stream().anyMatch(source -> source == SourceValeurGarantie.VENALE
                || source == SourceValeurGarantie.NEUF
                || source == SourceValeurGarantie.GLACE
                || source == SourceValeurGarantie.MANUEL);
        if (sourceValeurRequise && sourceValeurSelectionnee == SourceValeurGarantie.AUCUNE
                && !usesTrailerInsuredValue(contrat, garantie, modeSelectionne, remorque)
                && !hasTrailerCapitalSnapshot(garantie, input, modeSelectionne, remorque)) {
            throw new BadRequestException("La source de valeur est obligatoire pour la garantie " + garantie.getCode());
        }
        if (sourceValeurSelectionnee != SourceValeurGarantie.AUCUNE && !sources.contains(sourceValeurSelectionnee) && !saisieManuelleContrat) {
            throw new BadRequestException("La source " + sourceValeurSelectionnee + " n'est pas autorisee pour la garantie " + garantie.getCode());
        }
        boolean valeurIssueRemorque = remorque != null
                && remorque.getValeurAssuree() != null
                && montants.capital() != null
                && remorque.getValeurAssuree().compareTo(montants.capital()) == 0;
        if (sourceValeurSelectionnee == SourceValeurGarantie.MANUEL
                && !Boolean.TRUE.equals(garantie.getSaisieManuelleAutorisee())
                && !contratManuel && !valeurIssueRemorque) {
            throw new BadRequestException("La saisie manuelle n'est pas autorisee pour la garantie " + garantie.getCode());
        }

        if (garantie.getTypeGarantie() == TypeGarantie.PERSONNE) {
            if (modeSelectionne != ModeTarificationGarantie.PROTECTION) {
                throw new BadRequestException("La garantie personne " + garantie.getCode() + " doit utiliser le mode PROTECTION");
            }
            return;
        }

        if (formuleGarantiePersonne != null) {
            throw new BadRequestException("Une garantie vehicule ne doit pas utiliser une formule personne");
        }
        if (sourceValeurSelectionnee == SourceValeurGarantie.VENALE && montants.valeurVenale() == null) {
            throw new BadRequestException("La garantie " + garantie.getCode() + " exige une valeur venale");
        }
        if (sourceValeurSelectionnee == SourceValeurGarantie.NEUF && montants.valeurNeuf() == null) {
            throw new BadRequestException("La garantie " + garantie.getCode() + " exige une valeur a neuf");
        }
        if (sourceValeurSelectionnee == SourceValeurGarantie.GLACE && montants.valeurGlace() == null) {
            throw new BadRequestException("La garantie " + garantie.getCode() + " exige une valeur glace");
        }
        if (Boolean.TRUE.equals(garantie.getAvecCapital()) && montants.capital() == null) {
            throw new BadRequestException("La garantie " + garantie.getCode() + " exige un capital ou une valeur assuree");
        }
    }

    private void validateLigneGrilleTarifaire(
            Contrat contrat,
            Garantie garantie,
            LigneGrilleTarifaire ligneGrilleTarifaire,
            ModeTarificationGarantie modeSelectionne,
            Usage usageCible,
            Vehicule vehicule
    ) {
        if (ligneGrilleTarifaire == null) {
            return;
        }
        if (!ligneGrilleTarifaire.getGarantie().getId().equals(garantie.getId())) {
            throw new BadRequestException("La ligne de grille tarifaire ne correspond pas a la garantie " + garantie.getCode());
        }
        if (contrat.getGrilleTarifaire() != null && !ligneGrilleTarifaire.getGrilleTarifaire().getId().equals(contrat.getGrilleTarifaire().getId())) {
            throw new BadRequestException("La ligne de grille tarifaire ne correspond pas a la grille du contrat");
        }
        if (ligneGrilleTarifaire.getModeTarification() != null && ligneGrilleTarifaire.getModeTarification() != modeSelectionne) {
            throw new BadRequestException("La ligne de grille tarifaire ne correspond pas au mode " + modeSelectionne);
        }
        if (ligneGrilleTarifaire.getUsage() != null && usageCible != null && !ligneGrilleTarifaire.getUsage().getId().equals(usageCible.getId())) {
            throw new BadRequestException("La ligne de grille tarifaire ne correspond pas a l'usage de la cible");
        }
        if (ligneGrilleTarifaire.getCategorieTransport() != null) {
            if (vehicule == null || vehicule.getCategorieTransport() == null
                    || !ligneGrilleTarifaire.getCategorieTransport().getId().equals(vehicule.getCategorieTransport().getId())) {
                throw new BadRequestException("La ligne de grille tarifaire ne correspond pas a la categorie transport du vehicule");
            }
        }
    }

    private LigneGrilleTarifaire resolveLigneGrilleTarifaire(
            Contrat contrat,
            Garantie garantie,
            CreateContratRequest.GarantieInput input,
            Usage usageCible,
            Vehicule vehicule,
            Remorque remorque
    ) {
        if (input.getLigneGrilleTarifaireId() != null) {
            Long agenceId = contrat.getAgence() == null ? null : contrat.getAgence().getId();
            return requireAccessibleLigneGrilleTarifaire(agenceId, input.getLigneGrilleTarifaireId());
        }
        if (contrat.getModeSaisieGaranties() != ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE
                || contrat.getGrilleTarifaire() == null
                || Boolean.TRUE.equals(garantie.getResponsabiliteCivile())
                || garantie.getTypeGarantie() == TypeGarantie.PERSONNE) {
            return null;
        }

        ModeTarificationGarantie requestedMode = parseMode(input.getModeSelectionne());
        return ligneGrilleTarifaireRepository.findByGrilleTarifaireIdAndActifTrue(contrat.getGrilleTarifaire().getId()).stream()
                .filter(ligne -> ligne.getGarantie() != null && ligne.getGarantie().getId().equals(garantie.getId()))
                .filter(ligne -> requestedMode == null || ligne.getModeTarification() == null || ligne.getModeTarification() == requestedMode)
                .filter(ligne -> ligne.getUsage() == null || (usageCible != null && ligne.getUsage().getId().equals(usageCible.getId())))
                .filter(ligne -> ligne.getCategorieTransport() == null
                        || (vehicule != null
                        && vehicule.getCategorieTransport() != null
                        && ligne.getCategorieTransport().getId().equals(vehicule.getCategorieTransport().getId())))
                .filter(ligne -> matchesLigneConstraints(ligne, vehicule, remorque))
                .max(Comparator.comparingInt(ligne -> ligneSpecificity(ligne, usageCible, vehicule, remorque)))
                .orElse(null);
    }

    private int ligneSpecificity(LigneGrilleTarifaire ligne, Usage usageCible, Vehicule vehicule, Remorque remorque) {
        int score = 0;
        if (ligne.getUsage() != null && usageCible != null && ligne.getUsage().getId().equals(usageCible.getId())) {
            score += 10;
        }
        if (ligne.getCategorieTransport() != null
                && vehicule != null
                && vehicule.getCategorieTransport() != null
                && ligne.getCategorieTransport().getId().equals(vehicule.getCategorieTransport().getId())) {
            score += 5;
        }
        if (ligne.getModeTarification() != null) {
            score += 1;
        }
        if (matchesSousClasse(ligne, vehicule)) {
            score += 1;
        }
        if (matchesText(ligne.getCarburant(), vehicule != null ? vehicule.getCarburant() : null)) {
            score += 1;
        }
        return score;
    }

    private boolean matchesLigneConstraints(LigneGrilleTarifaire ligne, Vehicule vehicule, Remorque remorque) {
        if (vehicule != null) {
            return inRange(parseDecimal(vehicule.getPuissanceFiscale()), ligne.getPuissanceFiscaleMin(), ligne.getPuissanceFiscaleMax())
                    && inRange(parseDecimal(vehicule.getNombrePlaces()), ligne.getNombrePlacesMin(), ligne.getNombrePlacesMax())
                    && inRange(parseDecimal(vehicule.getPtc()), ligne.getPtcMin(), ligne.getPtcMax())
                    && matchesSousClasse(ligne, vehicule)
                    && matchesText(ligne.getCarburant(), vehicule.getCarburant());
        }
        if (remorque != null) {
            return inRange(parseDecimal(remorque.getPtc()), ligne.getPtcMin(), ligne.getPtcMax())
                    && ligne.getPuissanceFiscaleMin() == null
                    && ligne.getPuissanceFiscaleMax() == null
                    && ligne.getNombrePlacesMin() == null
                    && ligne.getNombrePlacesMax() == null
                    && ligne.getSousClasse() == null
                    && !hasText(ligne.getCarburant());
        }
        return ligne.getPuissanceFiscaleMin() == null
                && ligne.getPuissanceFiscaleMax() == null
                && ligne.getNombrePlacesMin() == null
                && ligne.getNombrePlacesMax() == null
                && ligne.getPtcMin() == null
                && ligne.getPtcMax() == null
                && ligne.getSousClasse() == null
                && !hasText(ligne.getCarburant());
    }

    private boolean inRange(BigDecimal value, BigDecimal min, BigDecimal max) {
        if (min == null && max == null) {
            return true;
        }
        if (value == null) {
            return false;
        }
        return (min == null || value.compareTo(min) >= 0) && (max == null || value.compareTo(max) <= 0);
    }

    private boolean matchesText(String expected, String actual) {
        return !hasText(expected) || (hasText(actual) && expected.trim().equalsIgnoreCase(actual.trim()));
    }

    private boolean matchesSousClasse(LigneGrilleTarifaire ligne, Vehicule vehicule) {
        return ligne.getSousClasse() == null
                || (vehicule != null && matchesText(ligne.getSousClasse().getCode(), vehicule.getSousClasse()));
    }

    private BigDecimal parseDecimal(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return new BigDecimal(value.trim().replace(',', '.'));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private ModeTarificationGarantie parseMode(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().replace("-", "_").replace(" ", "_").toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "RATE", "TAUX" -> ModeTarificationGarantie.TAUX;
            case "CAPITAL" -> ModeTarificationGarantie.CAPITAL;
            case "PROTECTION" -> ModeTarificationGarantie.PROTECTION;
            case "PRIME", "PRIME_FIXE", "FIXE" -> ModeTarificationGarantie.PRIME_FIXE;
            default -> throw new BadRequestException("Mode de tarification inconnu: " + raw);
        };
    }

    private SourceValeurGarantie parseSource(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().replace("-", "_").replace(" ", "_").toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "AUCUNE", "NONE" -> SourceValeurGarantie.AUCUNE;
            case "VENALE", "VENAL", "VALEUR_VENALE" -> SourceValeurGarantie.VENALE;
            case "NEUF", "VALEUR_NEUF", "VALEUR_A_NEUF" -> SourceValeurGarantie.NEUF;
            case "GLACE", "BRIS_GLACE", "VALEUR_GLACE" -> SourceValeurGarantie.GLACE;
            case "MANUEL", "MANUAL", "SAISIE_MANUELLE" -> SourceValeurGarantie.MANUEL;
            default -> throw new BadRequestException("Source de valeur inconnue: " + raw);
        };
    }

    private Set<ModeTarificationGarantie> allowedModes(Garantie garantie) {
        Set<ModeTarificationGarantie> modes = new LinkedHashSet<>();
        if (garantie.getModesAutorises() != null) {
            modes.addAll(garantie.getModesAutorises());
        }
        if (modes.isEmpty()) {
            if (garantie.getTypeGarantie() == TypeGarantie.PERSONNE) {
                modes.add(ModeTarificationGarantie.PROTECTION);
            } else if (Boolean.TRUE.equals(garantie.getAvecCapital())) {
                modes.add(ModeTarificationGarantie.CAPITAL);
            } else {
                modes.add(ModeTarificationGarantie.TAUX);
            }
        }
        return modes;
    }

    private Set<SourceValeurGarantie> allowedSources(Garantie garantie) {
        Set<SourceValeurGarantie> sources = new LinkedHashSet<>();
        if (garantie.getSourcesValeurAutorisees() != null) {
            sources.addAll(garantie.getSourcesValeurAutorisees());
        }
        if (Boolean.TRUE.equals(garantie.getRequiertValeurVenale())) {
            sources.add(SourceValeurGarantie.VENALE);
        }
        if (Boolean.TRUE.equals(garantie.getRequiertValeurNeuf())) {
            sources.add(SourceValeurGarantie.NEUF);
        }
        if (Boolean.TRUE.equals(garantie.getRequiertValeurGlace())) {
            sources.add(SourceValeurGarantie.GLACE);
        }
        if (Boolean.TRUE.equals(garantie.getSaisieManuelleAutorisee()) || Boolean.TRUE.equals(garantie.getAvecCapital())) {
            sources.add(SourceValeurGarantie.MANUEL);
        }
        return sources;
    }

    private ContractDates resolveContractDates(CreateContratRequest request) {
        Usage usage = request.getUsageId() == null ? null : usageRepository.findById(request.getUsageId())
                .orElseThrow(() -> new ResourceNotFoundException("Usage", request.getUsageId()));
        String normalizedEcheance = echeanceService.normalizeCode(request.getEcheance());
        LocalDate dateEcheance = normalizedEcheance == null
                ? request.getDateEcheance()
                : echeanceService.resolveDateEcheance(request.getDateEffet(), normalizedEcheance, request.getDateEcheance());
        dateEcheance = UsageContractPolicy.resolveExpiration(usage, request, dateEcheance);
        if (usage != null && (Boolean.TRUE.equals(usage.getFermeUniquement()) || !usage.getPeriodesAutorisees().isEmpty())) {
            normalizedEcheance = null;
        }
        return new ContractDates(request.getDateEffet(), dateEcheance, normalizedEcheance);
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

    private List<Vehicule> activeVehiculesForView(Contrat contrat) {
        if (contrat.getId() == null) {
            return (contrat.getVehicules() == null ? List.<Vehicule>of() : contrat.getVehicules()).stream()
                    .filter(item -> item.getActif() == null || Boolean.TRUE.equals(item.getActif()))
                    .toList();
        }
        List<Vehicule> active = activeVehicules(contrat);
        return active.isEmpty() ? vehiculeRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId()) : active;
    }

    private List<Remorque> activeRemorquesForView(Contrat contrat) {
        if (contrat.getId() == null) {
            return (contrat.getRemorques() == null ? List.<Remorque>of() : contrat.getRemorques()).stream()
                    .filter(item -> item.getActif() == null || Boolean.TRUE.equals(item.getActif()))
                    .toList();
        }
        List<Remorque> active = activeRemorques(contrat);
        return active.isEmpty() ? remorqueRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId()) : active;
    }

    private List<ContratGarantie> activeGarantiesForView(Contrat contrat) {
        if (contrat.getId() == null) {
            return (contrat.getGaranties() == null ? List.<ContratGarantie>of() : contrat.getGaranties()).stream()
                    .filter(item -> item.getActif() == null || Boolean.TRUE.equals(item.getActif()))
                    .toList();
        }
        List<ContratGarantie> active = activeGaranties(contrat);
        return active.isEmpty() ? contratGarantieRepository.findByContratIdOrderByCreatedAtAsc(contrat.getId()) : active;
    }

    private record GarantieMontants(
            BigDecimal valeurVenale,
            BigDecimal valeurNeuf,
            BigDecimal valeurGlace,
            String formule,
            BigDecimal montantDeces,
            BigDecimal montantInvalidite,
            BigDecimal montantFraisMedicaux,
            BigDecimal montantFraisHospitalisation,
            BigDecimal montantFraisFuneraires,
            BigDecimal montantFraisChirurgie,
            BigDecimal accessoire,
            BigDecimal capital,
            BigDecimal taux,
            BigDecimal prime,
            BigDecimal tauxFranchise,
            BigDecimal franchiseMinimale
    ) {
    }

    private record ContractDates(
            java.time.LocalDate dateEffet,
            java.time.LocalDate dateEcheance,
            String echeance
    ) {
    }

    private record PersistedDraftGraph(
            List<Vehicule> vehicules,
            List<Remorque> remorques,
            List<ContratGarantie> garanties,
            List<AssistanceContrat> assistances,
            QuittanceCalculService.Resultat quittanceManuelle
    ) {
    }

    private record DraftAssistanceSnapshot(
            int vehiculeIndex,
            AssistanceContrat assistanceOrigine,
            CompagnieAssurance compagnieAssuranceContrat,
            CompagnieAssistance compagnieAssistance,
            ProduitAssistance produitAssistance,
            TarifProduitAssistance tarifProduitAssistance,
            String produit,
            LocalDate dateSouscription,
            LocalDate dateEffet,
            LocalDate dateEcheance,
            String echeanceCode,
            Integer duree,
            String unite,
            String numeroContratOuQuittance,
            String typeQuittance,
            BigDecimal primeNette,
            BigDecimal primeTotale
    ) {
    }

    private record DraftTariffRecalculation(
            RecalculTarifsBrouillonResponse response,
            List<ContratGarantie> garantiesActuelles,
            List<ContratGarantie> garanties
    ) {
    }

    private record AvenantGraph(
            Contrat contrat,
            TypeMouvementContrat typeMouvement,
            List<Vehicule> vehicules,
            List<Remorque> remorques,
            List<ContratGarantie> garanties,
            NatureSnapshotMouvement snapshotNature,
            QuittanceCalculService.Resultat montantsOverride,
            List<ContratGarantie> garantiesAffichees,
            List<Vehicule> vehiculesAvant,
            List<ContratGarantie> garantiesAvant
    ) {
        private AvenantGraph(
                Contrat contrat,
                TypeMouvementContrat typeMouvement,
                List<Vehicule> vehicules,
                List<Remorque> remorques,
                List<ContratGarantie> garanties,
                NatureSnapshotMouvement snapshotNature
        ) {
            this(contrat, typeMouvement, vehicules, remorques, garanties, snapshotNature, null, null, List.of(), List.of());
        }
    }

    private record AvenantModificationGraph(
            Contrat contrat,
            TypeMouvementContrat typeMouvement,
            List<Vehicule> vehicules,
            List<Remorque> remorques,
            List<ContratGarantie> anciennesGaranties,
            List<ContratGarantie> nouvellesGaranties,
            QuittanceCalculService.Resultat differentiel,
            List<ContratGarantie> garantiesDifferentielles,
            List<QuittanceResponse.TargetSummary> targetSummaries
    ) {
    }

    private record AvenantTargets(
            List<Vehicule> vehicules,
            List<Remorque> remorques,
            List<ContratGarantie> garanties
    ) {
    }

    private record SelectionIds(
            List<Long> vehiculeIds,
            List<Long> remorqueIds
    ) {
    }
}
