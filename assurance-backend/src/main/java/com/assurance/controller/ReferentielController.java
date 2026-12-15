package com.assurance.controller;

import com.assurance.activity.ActivityAction;
import com.assurance.activity.CompanyCatalogueActivity;
import com.assurance.activity.GridCatalogueActivity;
import com.assurance.activity.ReferenceCatalogueActivity;
import com.assurance.dto.request.BulkUpdateTarifUsageRequest;
import com.assurance.dto.request.UpsertCategorieClientRequest;
import com.assurance.dto.request.UpsertCodePromoAssistanceRequest;
import com.assurance.dto.request.UpsertCategorieTransportRequest;
import com.assurance.dto.request.UpsertCompagnieAssistanceRequest;
import com.assurance.dto.request.UpsertCodeReferenceRequest;
import com.assurance.dto.request.UpsertSousClasseRequest;
import com.assurance.dto.request.UpsertCompagnieAssuranceRequest;
import com.assurance.dto.request.UpsertConventionRequest;
import com.assurance.dto.request.UpsertFormuleGarantiePersonneRequest;
import com.assurance.dto.request.UpsertGarantieRequest;
import com.assurance.dto.request.UpsertGrilleTarifaireRequest;
import com.assurance.dto.request.UpsertGrilleUsageConfigurationRequest;
import com.assurance.dto.request.UpsertGroupeExclusionGarantieRequest;
import com.assurance.dto.request.UpsertGroupeUsageAttestationRequest;
import com.assurance.dto.request.UpsertLigneGrilleTarifaireRequest;
import com.assurance.dto.request.UpsertProduitAssistanceRequest;
import com.assurance.dto.request.UpsertReferenceRequest;
import com.assurance.dto.request.UpsertTarifProduitAssistanceRequest;
import com.assurance.dto.request.UpsertTarifUsageRequest;
import com.assurance.dto.request.UpsertUsageRequest;
import com.assurance.dto.request.UpdateUsageTauxExtensionRemorqueRequest;
import com.assurance.dto.response.ApiResponse;
import com.assurance.dto.response.AjustementTarifUsageResponse;
import com.assurance.dto.response.GrilleTarifaireCatalogueResponse;
import com.assurance.dto.response.PagedResponse;
import com.assurance.dto.response.ReferenceOptionResponse;
import com.assurance.entity.CategorieClient;
import com.assurance.entity.CodePromoAssistance;
import com.assurance.entity.CategorieTransport;
import com.assurance.entity.Carburant;
import com.assurance.entity.Carrosserie;
import com.assurance.entity.CompagnieAssistance;
import com.assurance.entity.CompagnieAssurance;
import com.assurance.entity.AgenceCompagnieAssurance;
import com.assurance.entity.AgenceCompagnieAssistance;
import com.assurance.entity.CompagnieGarantie;
import com.assurance.entity.Convention;
import com.assurance.entity.Agence;
import com.assurance.entity.FormuleGarantiePersonne;
import com.assurance.entity.Garantie;
import com.assurance.entity.GrilleTarifaire;
import com.assurance.entity.GroupeExclusionGarantie;
import com.assurance.entity.GroupeUsageAttestation;
import com.assurance.entity.LigneGrilleTarifaire;
import com.assurance.entity.Marque;
import com.assurance.entity.ProduitAssistance;
import com.assurance.entity.SousClasse;
import com.assurance.entity.TarifProduitAssistance;
import com.assurance.entity.TarifUsage;
import com.assurance.entity.TarifUsageCompagnie;
import com.assurance.entity.Usage;
import com.assurance.enums.ModeTarificationGarantie;
import com.assurance.enums.CritereSelectionTarif;
import com.assurance.enums.SourceValeurGarantie;
import com.assurance.enums.TypeEcheanceConvention;
import com.assurance.enums.TypeGarantie;
import com.assurance.enums.TypeOperationTarifUsage;
import com.assurance.exception.BadRequestException;
import com.assurance.exception.ResourceNotFoundException;
import com.assurance.repository.*;
import com.assurance.security.TenantContext;
import com.assurance.service.RichTextSanitizer;
import com.assurance.service.GrilleTarifaireCatalogueService;
import com.assurance.service.TarifUsageAjustementService;
import com.assurance.service.UsageTariffOverlap;
import com.assurance.service.TiersCompagnieService;
import com.assurance.service.CatalogueActivityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/referentiel")
@RequiredArgsConstructor
public class ReferentielController {

    private final CategorieTransportRepository categorieTransportRepository;
    private final BrancheAssuranceRepository brancheAssuranceRepository;
    private final UsageRepository usageRepository;
    private final MarqueRepository marqueRepository;
    private final CarrosserieRepository carrosserieRepository;
    private final CarburantRepository carburantRepository;
    private final SousClasseRepository sousClasseRepository;
    private final GarantieRepository garantieRepository;
    private final CompagnieAssuranceRepository compagnieAssuranceRepository;
    private final AgenceCompagnieAssuranceRepository agenceCompagnieAssuranceRepository;
    private final CompagnieGarantieRepository compagnieGarantieRepository;
    private final GrilleTarifaireRepository grilleTarifaireRepository;
    private final LigneGrilleTarifaireRepository ligneGrilleTarifaireRepository;
    private final FormuleGarantiePersonneRepository formuleGarantiePersonneRepository;
    private final TarifUsageRepository tarifUsageRepository;
    private final VilleRepository villeRepository;
    private final CategorieClientRepository categorieClientRepository;
    private final GroupeExclusionGarantieRepository groupeExclusionGarantieRepository;
    private final GroupeUsageAttestationRepository groupeUsageAttestationRepository;
    private final ConventionRepository conventionRepository;
    private final CompagnieAssistanceRepository compagnieAssistanceRepository;
    private final AgenceCompagnieAssistanceRepository agenceCompagnieAssistanceRepository;
    private final ProduitAssistanceRepository produitAssistanceRepository;
    private final TarifProduitAssistanceRepository tarifProduitAssistanceRepository;
    private final CodePromoAssistanceRepository codePromoAssistanceRepository;
    private final AssistanceContratRepository assistanceContratRepository;
    private final AgenceRepository agenceRepository;
    private final RichTextSanitizer richTextSanitizer;
    private final GrilleTarifaireCatalogueService grilleTarifaireCatalogueService;
    private final TarifUsageAjustementService tarifUsageAjustementService;
    private final TiersCompagnieService tiersCompagnieService;
    private final CatalogueActivityService catalogueActivity;

    @GetMapping("/branches-assurance")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> branchesAssurance() {
        return ResponseEntity.ok(ApiResponse.success(brancheAssuranceRepository.findAllByActifTrueOrderByLibelleAsc().stream()
                .map(branch -> option(branch.getId(), branch.getCode(), branch.getLibelle()).map())
                .toList()));
    }

    @GetMapping("/pays")
    public ResponseEntity<ApiResponse<List<Map<String, String>>>> pays() {
        List<Map<String, String>> countries = java.util.Arrays.stream(java.util.Locale.getISOCountries())
                .map(code -> Map.of("id", code, "code", code, "libelle",
                        new java.util.Locale("", code).getDisplayCountry(java.util.Locale.FRENCH)))
                .sorted(Comparator.comparing(item -> item.get("libelle")))
                .toList();
        return ResponseEntity.ok(ApiResponse.success(countries));
    }

    @GetMapping("/usages")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> usages() {
        return ResponseEntity.ok(ApiResponse.success(usageRepository.findAll(Sort.by("code")).stream()
                .filter(usage -> Boolean.TRUE.equals(usage.getActif()))
                .map(usage -> option(usage.getId(), usage.getCode(), usage.getLibelle())
                        .putValue("byCarburant", usage.getByCarburant())
                        .putValue("fermeUniquement", usage.getFermeUniquement())
                        .putValue("periodesAutorisees", usage.getPeriodesAutorisees().stream().sorted().toList())
                        .putValue("byPuissanceFiscale", usage.getByPuissanceFiscale())
                        .putValue("bySousClasse", usage.getBySousClasse())
                        .putValue("byPtc", usage.getByPtc())
                        .putValue("byPrime", usage.getByPrime())
                        .putValue("byCategorieTransport", usage.getByCategorieTransport())
                        .putValue("garantiesPersonne", Boolean.TRUE.equals(usage.getGarantiesPersonne()))
                        .putValue("tauxExtensionRemorque", usage.getTauxExtensionRemorque())
                        .putValue("consommeAttestation", usage.getConsommeAttestation())
                        .putValue("groupeUsageAttestationId", usage.getGroupeUsageAttestation() != null ? usage.getGroupeUsageAttestation().getId() : null)
                        .putValue("groupeUsageAttestationCode", usage.getGroupeUsageAttestation() != null ? usage.getGroupeUsageAttestation().getCode() : null)
                        .map())
                .toList()));
    }

    @PostMapping("/usages")
    @PreAuthorize("hasAuthority('PERM_usage:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createUsage(@Valid @RequestBody UpsertUsageRequest request) {
        return catalogueActivity.perform(() -> createUsageRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createUsageRecord(UpsertUsageRequest request) {
        usageRepository.findByCodeIgnoreCase(request.getCode()).ifPresent(existing -> {
            throw new BadRequestException("Code usage deja utilise");
        });
        Usage usage = new Usage();
        applyUsageRequest(usage, request);
        usage = usageRepository.save(usage);
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(usage),
                ActivityAction.CREATED, "Usage cree", "USAGE_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toUsageResponse(usage), "Usage cree"));
    }

    @PutMapping("/usages/{id}")
    @PreAuthorize("hasAuthority('PERM_usage:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateUsage(
            @PathVariable Long id,
            @Valid @RequestBody UpsertUsageRequest request
    ) {
        return catalogueActivity.perform(() -> updateUsageRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateUsageRecord(Long id, UpsertUsageRequest request) {
        Usage usage = usageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usage", id));
        var before = ReferenceCatalogueActivity.state(usage);
        usageRepository.findByCodeIgnoreCase(request.getCode())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Code usage deja utilise");
                });
        applyUsageRequest(usage, request);
        usage = usageRepository.save(usage);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(usage),
                ActivityAction.UPDATED, "Usage modifie", "USAGE_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toUsageResponse(usage), "Usage modifie"));
    }

    @PutMapping("/usages/taux-extension-remorque")
    @PreAuthorize("hasAuthority('PERM_usage:update')")
    @Transactional
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> updateUsageTauxExtensionRemorque(
            @Valid @RequestBody UpdateUsageTauxExtensionRemorqueRequest request
    ) {
        return catalogueActivity.perform(() -> updateUsageTauxExtensionRemorqueRecord(request));
    }

    private ResponseEntity<ApiResponse<List<Map<String, Object>>>> updateUsageTauxExtensionRemorqueRecord(
            UpdateUsageTauxExtensionRemorqueRequest request) {
        Set<Long> usageIds = new HashSet<>();
        List<ReferenceCatalogueActivity.State> before = new java.util.ArrayList<>();
        List<Usage> usages = request.getLignes().stream().map(ligne -> {
            if (!usageIds.add(ligne.getUsageId())) {
                throw new BadRequestException("Un usage ne peut etre renseigne qu'une seule fois");
            }
            Usage usage = usageRepository.findById(ligne.getUsageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Usage", ligne.getUsageId()));
            before.add(ReferenceCatalogueActivity.state(usage));
            usage.setTauxExtensionRemorque(ligne.getTaux());
            return usage;
        }).toList();
        List<Usage> saved = usageRepository.saveAll(usages);
        catalogueActivity.record(ReferenceCatalogueActivity.trailerRatesCommand(before,
                saved.stream().map(ReferenceCatalogueActivity::state).toList()));
        return ResponseEntity.ok(ApiResponse.success(
                saved.stream().map(this::toUsageResponse).toList(),
                "Majorations RC remorque modifiees"
        ));
    }

    @GetMapping("/marques")
    public ResponseEntity<ApiResponse<List<ReferenceOptionResponse>>> marques() {
        return ResponseEntity.ok(ApiResponse.success(marqueRepository.findAll(Sort.by("libelle")).stream()
                .map(marque -> ReferenceOptionResponse.builder().id(marque.getId()).libelle(marque.getLibelle()).actif(marque.getActif()).build())
                .toList()));
    }

    @PostMapping("/marques")
    @PreAuthorize("hasAuthority('PERM_marque:create')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> createMarque(@Valid @RequestBody UpsertReferenceRequest request) {
        return catalogueActivity.perform(() -> createMarqueRecord(request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> createMarqueRecord(UpsertReferenceRequest request) {
        marqueRepository.findByLibelleIgnoreCase(request.getLibelle()).ifPresent(existing -> {
            throw new BadRequestException("Marque deja existante");
        });
        Marque marque = marqueRepository.save(Marque.builder()
                .libelle(request.getLibelle())
                .actif(request.getActif() == null ? true : request.getActif())
                .build());
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(marque),
                ActivityAction.CREATED, "Marque creee", "VEHICLE_MAKE_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(marque), "Marque creee"));
    }

    @PutMapping("/marques/{id}")
    @PreAuthorize("hasAuthority('PERM_marque:update')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateMarque(
            @PathVariable Long id,
            @Valid @RequestBody UpsertReferenceRequest request
    ) {
        return catalogueActivity.perform(() -> updateMarqueRecord(id, request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateMarqueRecord(Long id, UpsertReferenceRequest request) {
        Marque marque = marqueRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Marque", id));
        var before = ReferenceCatalogueActivity.state(marque);
        marqueRepository.findByLibelleIgnoreCase(request.getLibelle())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Marque deja existante");
                });
        marque.setLibelle(request.getLibelle());
        marque.setActif(request.getActif() == null ? true : request.getActif());
        marque = marqueRepository.save(marque);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(marque),
                ActivityAction.UPDATED, "Marque modifiee", "VEHICLE_MAKE_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(marque), "Marque modifiee"));
    }

    @GetMapping("/carrosseries")
    public ResponseEntity<ApiResponse<List<ReferenceOptionResponse>>> carrosseries() {
        return ResponseEntity.ok(ApiResponse.success(carrosserieRepository.findAll(Sort.by("libelle")).stream()
                .map(carrosserie -> ReferenceOptionResponse.builder().id(carrosserie.getId()).libelle(carrosserie.getLibelle()).actif(carrosserie.getActif()).build())
                .toList()));
    }

    @PostMapping("/carrosseries")
    @PreAuthorize("hasAuthority('PERM_carrosserie:create')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> createCarrosserie(@Valid @RequestBody UpsertReferenceRequest request) {
        return catalogueActivity.perform(() -> createCarrosserieRecord(request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> createCarrosserieRecord(UpsertReferenceRequest request) {
        carrosserieRepository.findByLibelleIgnoreCase(request.getLibelle()).ifPresent(existing -> {
            throw new BadRequestException("Carrosserie deja existante");
        });
        Carrosserie carrosserie = carrosserieRepository.save(Carrosserie.builder()
                .libelle(request.getLibelle())
                .actif(request.getActif() == null ? true : request.getActif())
                .build());
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(carrosserie),
                ActivityAction.CREATED, "Carrosserie creee", "VEHICLE_BODY_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(carrosserie), "Carrosserie creee"));
    }

    @PutMapping("/carrosseries/{id}")
    @PreAuthorize("hasAuthority('PERM_carrosserie:update')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateCarrosserie(
            @PathVariable Long id,
            @Valid @RequestBody UpsertReferenceRequest request
    ) {
        return catalogueActivity.perform(() -> updateCarrosserieRecord(id, request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateCarrosserieRecord(Long id, UpsertReferenceRequest request) {
        Carrosserie carrosserie = carrosserieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Carrosserie", id));
        var before = ReferenceCatalogueActivity.state(carrosserie);
        carrosserieRepository.findByLibelleIgnoreCase(request.getLibelle())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Carrosserie deja existante");
                });
        carrosserie.setLibelle(request.getLibelle());
        carrosserie.setActif(request.getActif() == null ? true : request.getActif());
        carrosserie = carrosserieRepository.save(carrosserie);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(carrosserie),
                ActivityAction.UPDATED, "Carrosserie modifiee", "VEHICLE_BODY_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(carrosserie), "Carrosserie modifiee"));
    }

    @GetMapping("/carburants")
    public ResponseEntity<ApiResponse<List<ReferenceOptionResponse>>> carburants() {
        return ResponseEntity.ok(ApiResponse.success(carburantRepository.findAll(Sort.by("code")).stream()
                .map(this::toResponse)
                .toList()));
    }

    @PostMapping("/carburants")
    @PreAuthorize("hasAuthority('PERM_carburant:create')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> createCarburant(@Valid @RequestBody UpsertCodeReferenceRequest request) {
        return catalogueActivity.perform(() -> createCarburantRecord(request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> createCarburantRecord(UpsertCodeReferenceRequest request) {
        carburantRepository.findByCodeIgnoreCase(request.getCode()).ifPresent(existing -> {
            throw new BadRequestException("Code carburant deja utilise");
        });
        Carburant carburant = carburantRepository.save(Carburant.builder()
                .code(request.getCode())
                .libelle(request.getLibelle())
                .actif(request.getActif() == null ? true : request.getActif())
                .build());
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(carburant),
                ActivityAction.CREATED, "Carburant cree", "VEHICLE_FUEL_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(carburant), "Carburant cree"));
    }

    @PutMapping("/carburants/{id}")
    @PreAuthorize("hasAuthority('PERM_carburant:update')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateCarburant(
            @PathVariable Long id,
            @Valid @RequestBody UpsertCodeReferenceRequest request
    ) {
        return catalogueActivity.perform(() -> updateCarburantRecord(id, request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateCarburantRecord(Long id, UpsertCodeReferenceRequest request) {
        Carburant carburant = carburantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Carburant", id));
        var before = ReferenceCatalogueActivity.state(carburant);
        carburantRepository.findByCodeIgnoreCase(request.getCode())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Code carburant deja utilise");
                });
        carburant.setCode(request.getCode());
        carburant.setLibelle(request.getLibelle());
        carburant.setActif(request.getActif() == null ? true : request.getActif());
        carburant = carburantRepository.save(carburant);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(carburant),
                ActivityAction.UPDATED, "Carburant modifie", "VEHICLE_FUEL_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(carburant), "Carburant modifie"));
    }

    @GetMapping("/sous-classes")
    public ResponseEntity<ApiResponse<List<ReferenceOptionResponse>>> sousClasses() {
        return ResponseEntity.ok(ApiResponse.success(sousClasseRepository.findAll(Sort.by("code")).stream()
                .map(this::toResponse)
                .toList()));
    }

    @PostMapping("/sous-classes")
    @PreAuthorize("hasAuthority('PERM_sous-classe:create')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> createSousClasse(@Valid @RequestBody UpsertSousClasseRequest request) {
        return catalogueActivity.perform(() -> createSousClasseRecord(request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> createSousClasseRecord(UpsertSousClasseRequest request) {
        sousClasseRepository.findByCodeIgnoreCase(request.getCode()).ifPresent(existing -> {
            throw new BadRequestException("Code sous-classe deja utilise");
        });
        SousClasse sousClasse = sousClasseRepository.save(SousClasse.builder()
                .code(request.getCode())
                .libelle(request.getLibelle())
                .champMoteur(request.getChampMoteur())
                .conducteurPermisRequis(Boolean.TRUE.equals(request.getConducteurPermisRequis()))
                .assistanceAutorisee(Boolean.TRUE.equals(request.getAssistanceAutorisee()))
                .actif(request.getActif() == null ? true : request.getActif())
                .build());
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(sousClasse),
                ActivityAction.CREATED, "Sous-classe creee", "VEHICLE_SUBCLASS_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(sousClasse), "Sous-classe creee"));
    }

    @PutMapping("/sous-classes/{id}")
    @PreAuthorize("hasAuthority('PERM_sous-classe:update')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateSousClasse(
            @PathVariable Long id,
            @Valid @RequestBody UpsertSousClasseRequest request
    ) {
        return catalogueActivity.perform(() -> updateSousClasseRecord(id, request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateSousClasseRecord(Long id, UpsertSousClasseRequest request) {
        SousClasse sousClasse = sousClasseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SousClasse", id));
        var before = ReferenceCatalogueActivity.state(sousClasse);
        sousClasseRepository.findByCodeIgnoreCase(request.getCode())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Code sous-classe deja utilise");
                });
        sousClasse.setCode(request.getCode());
        sousClasse.setLibelle(request.getLibelle());
        sousClasse.setChampMoteur(request.getChampMoteur());
        sousClasse.setConducteurPermisRequis(Boolean.TRUE.equals(request.getConducteurPermisRequis()));
        sousClasse.setAssistanceAutorisee(Boolean.TRUE.equals(request.getAssistanceAutorisee()));
        sousClasse.setActif(request.getActif() == null ? true : request.getActif());
        sousClasse = sousClasseRepository.save(sousClasse);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(sousClasse),
                ActivityAction.UPDATED, "Sous-classe modifiee", "VEHICLE_SUBCLASS_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(sousClasse), "Sous-classe modifiee"));
    }

    @GetMapping("/compagnies-assurance")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> compagniesAssurance() {
        Long agenceId = TenantContext.getCurrentAgence();
        Map<Long, String> codesIntermediaires = agenceCompagnieAssuranceRepository.findByAgenceId(agenceId).stream()
                .filter(configuration -> configuration.getCodeIntermediaire() != null)
                .collect(java.util.stream.Collectors.toMap(
                        configuration -> configuration.getCompagnieAssurance().getId(),
                        AgenceCompagnieAssurance::getCodeIntermediaire
                ));
        return ResponseEntity.ok(ApiResponse.success(compagnieAssuranceRepository.findAll(Sort.by("ordreAffichage").ascending().and(Sort.by("nom").ascending())).stream()
                .map(compagnie -> toCompagnieAssuranceResponse(compagnie, codesIntermediaires.get(compagnie.getId())))
                .toList()));
    }

    @PostMapping("/compagnies-assurance")
    @PreAuthorize("hasAuthority('PERM_compagnie-assurance:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createCompagnieAssurance(
            @Valid @RequestBody UpsertCompagnieAssuranceRequest request
    ) {
        return catalogueActivity.perform(() -> createCompagnieAssuranceRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createCompagnieAssuranceRecord(UpsertCompagnieAssuranceRequest request) {
        validateCompagnieDossierPrefix(request.getPrefixeDossier(), null);
        CompagnieAssurance compagnie = new CompagnieAssurance();
        compagnie.setCode(nextCompagnieAssuranceCode(request.getNom()));
        applyCompagnieAssuranceRequest(compagnie, request);
        compagnie = compagnieAssuranceRepository.save(compagnie);
        tiersCompagnieService.resolveAssurance(compagnie);
        String codeIntermediaire = saveCodeIntermediaire(compagnie, request.getCodeIntermediaire());
        catalogueActivity.record(null, CompanyCatalogueActivity.state(compagnie), ActivityAction.CREATED,
                "Compagnie d'assurance creee", "INSURANCE_COMPANY_CREATE");
        return ResponseEntity.ok(ApiResponse.success(
                toCompagnieAssuranceResponse(compagnie, codeIntermediaire),
                "Compagnie creee"
        ));
    }

    @PutMapping("/compagnies-assurance/{id}")
    @PreAuthorize("hasAuthority('PERM_compagnie-assurance:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateCompagnieAssurance(
            @PathVariable Long id,
            @Valid @RequestBody UpsertCompagnieAssuranceRequest request
    ) {
        return catalogueActivity.perform(() -> updateCompagnieAssuranceRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateCompagnieAssuranceRecord(Long id, UpsertCompagnieAssuranceRequest request) {
        CompagnieAssurance compagnie = compagnieAssuranceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", id));
        var before = CompanyCatalogueActivity.state(compagnie);
        validateCompagnieDossierPrefix(request.getPrefixeDossier(), id);
        applyCompagnieAssuranceRequest(compagnie, request);
        compagnie = compagnieAssuranceRepository.save(compagnie);
        String codeIntermediaire = saveCodeIntermediaire(compagnie, request.getCodeIntermediaire());
        catalogueActivity.record(before, CompanyCatalogueActivity.state(compagnie), ActivityAction.UPDATED,
                "Compagnie d'assurance modifiee", "INSURANCE_COMPANY_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(
                toCompagnieAssuranceResponse(compagnie, codeIntermediaire),
                "Compagnie modifiee"
        ));
    }

    @GetMapping("/compagnies-assistance")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> compagniesAssistance(
            @RequestParam(defaultValue = "false") boolean includeInactive
    ) {
        Long agenceId = TenantContext.getCurrentAgence();
        Map<Long, String> codesIntermediaires = new LinkedHashMap<>();
        agenceCompagnieAssistanceRepository.findByAgenceId(agenceId).forEach(configuration ->
                codesIntermediaires.put(configuration.getCompagnieAssistance().getId(), configuration.getCodeIntermediaire()));
        return ResponseEntity.ok(ApiResponse.success(compagnieAssistanceRepository.findAll(Sort.by("nom")).stream()
                .filter(compagnie -> includeInactive || Boolean.TRUE.equals(compagnie.getActif()))
                .map(compagnie -> toCompagnieAssistanceResponse(compagnie, codesIntermediaires.get(compagnie.getId())))
                .toList()));
    }

    @PostMapping("/compagnies-assistance")
    @PreAuthorize("hasAuthority('PERM_compagnie-assistance:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createCompagnieAssistance(
            @Valid @RequestBody UpsertCompagnieAssistanceRequest request
    ) {
        return catalogueActivity.perform(() -> createCompagnieAssistanceRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createCompagnieAssistanceRecord(UpsertCompagnieAssistanceRequest request) {
        CompagnieAssistance compagnie = new CompagnieAssistance();
        compagnie.setCode(nextCompagnieAssistanceCode(request.getNom()));
        applyCompagnieAssistanceRequest(compagnie, request);
        compagnie = compagnieAssistanceRepository.save(compagnie);
        tiersCompagnieService.resolveAssistance(compagnie);
        String codeIntermediaire = saveAssistanceCodeIntermediaire(compagnie, request.getCodeIntermediaire());
        catalogueActivity.record(null, CompanyCatalogueActivity.state(compagnie), ActivityAction.CREATED,
                "Compagnie d'assistance creee", "ASSISTANCE_COMPANY_CREATE");
        return ResponseEntity.ok(ApiResponse.success(
                toCompagnieAssistanceResponse(compagnie, codeIntermediaire),
                "Compagnie d'assistance creee"
        ));
    }

    @PutMapping("/compagnies-assistance/{id}")
    @PreAuthorize("hasAuthority('PERM_compagnie-assistance:update')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateCompagnieAssistance(
            @PathVariable Long id,
            @Valid @RequestBody UpsertCompagnieAssistanceRequest request
    ) {
        return catalogueActivity.perform(() -> updateCompagnieAssistanceRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateCompagnieAssistanceRecord(Long id, UpsertCompagnieAssistanceRequest request) {
        CompagnieAssistance compagnie = compagnieAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssistance", id));
        var before = CompanyCatalogueActivity.state(compagnie);
        if (!java.util.Objects.equals(Boolean.TRUE.equals(compagnie.getActif()), request.getActif() == null || request.getActif())) {
            com.assurance.security.BusinessPermission.require("compagnie-assistance:deactivate");
        }
        applyCompagnieAssistanceRequest(compagnie, request);
        compagnie = compagnieAssistanceRepository.save(compagnie);
        String codeIntermediaire = saveAssistanceCodeIntermediaire(compagnie, request.getCodeIntermediaire());
        catalogueActivity.record(before, CompanyCatalogueActivity.state(compagnie), ActivityAction.UPDATED,
                "Compagnie d'assistance modifiee", "ASSISTANCE_COMPANY_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(
                toCompagnieAssistanceResponse(compagnie, codeIntermediaire),
                "Compagnie d'assistance modifiee"
        ));
    }

    @DeleteMapping("/compagnies-assistance/{id}")
    @PreAuthorize("hasAuthority('PERM_compagnie-assistance:deactivate')")
    public ResponseEntity<ApiResponse<Void>> deleteCompagnieAssistance(@PathVariable Long id) {
        return catalogueActivity.perform(() -> deleteCompagnieAssistanceRecord(id));
    }

    private ResponseEntity<ApiResponse<Void>> deleteCompagnieAssistanceRecord(Long id) {
        CompagnieAssistance compagnie = compagnieAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssistance", id));
        var before = CompanyCatalogueActivity.state(compagnie);
        compagnie.setActif(false);
        compagnieAssistanceRepository.save(compagnie);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(compagnie), ActivityAction.UPDATED,
                "Compagnie d'assistance desactivee", "ASSISTANCE_COMPANY_DEACTIVATE");
        return ResponseEntity.ok(ApiResponse.success((Void) null, "Compagnie d'assistance desactivee"));
    }

    @GetMapping("/produits-assistance")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> produitsAssistance(
            @RequestParam(required = false) String recherche,
            @RequestParam(required = false) Long compagnieAssistanceId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long categorieClientId,
            @RequestParam(required = false) Long usageId,
            @RequestParam(defaultValue = "false") boolean includeInactive
    ) {
        return ResponseEntity.ok(ApiResponse.success(produitAssistanceRepository.search(
                        blankToNull(recherche),
                        compagnieAssistanceId,
                        blankToNull(type),
                        categorieClientId,
                        usageId,
                        includeInactive ? null : true
                ).stream()
                .map(this::toProduitAssistanceResponse)
                .toList()));
    }

    @PostMapping("/produits-assistance")
    @PreAuthorize("hasAuthority('PERM_produit-assistance:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createProduitAssistance(
            @Valid @RequestBody UpsertProduitAssistanceRequest request
    ) {
        return catalogueActivity.perform(() -> createProduitAssistanceRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createProduitAssistanceRecord(UpsertProduitAssistanceRequest request) {
        ProduitAssistance produit = new ProduitAssistance();
        applyProduitAssistanceRequest(produit, request);
        produit = produitAssistanceRepository.save(produit);
        catalogueActivity.record(null, CompanyCatalogueActivity.state(produit), ActivityAction.CREATED,
                "Produit d'assistance cree", "ASSISTANCE_PRODUCT_CREATE");
        return ResponseEntity.ok(ApiResponse.success(
                toProduitAssistanceResponse(produit),
                "Produit d'assistance cree"
        ));
    }

    @PutMapping("/produits-assistance/{id}")
    @PreAuthorize("hasAuthority('PERM_produit-assistance:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateProduitAssistance(
            @PathVariable Long id,
            @Valid @RequestBody UpsertProduitAssistanceRequest request
    ) {
        return catalogueActivity.perform(() -> updateProduitAssistanceRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateProduitAssistanceRecord(Long id, UpsertProduitAssistanceRequest request) {
        ProduitAssistance produit = produitAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", id));
        var before = CompanyCatalogueActivity.state(produit);
        if (!java.util.Objects.equals(Boolean.TRUE.equals(produit.getActif()), request.getActif() == null || request.getActif())) {
            com.assurance.security.BusinessPermission.require("produit-assistance:deactivate");
        }
        applyProduitAssistanceRequest(produit, request);
        produit = produitAssistanceRepository.save(produit);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(produit), ActivityAction.UPDATED,
                "Produit d'assistance modifie", "ASSISTANCE_PRODUCT_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(
                toProduitAssistanceResponse(produit),
                "Produit d'assistance modifie"
        ));
    }

    @DeleteMapping("/produits-assistance/{id}")
    @PreAuthorize("hasAuthority('PERM_produit-assistance:deactivate')")
    public ResponseEntity<ApiResponse<Void>> deleteProduitAssistance(@PathVariable Long id) {
        return catalogueActivity.perform(() -> deleteProduitAssistanceRecord(id));
    }

    private ResponseEntity<ApiResponse<Void>> deleteProduitAssistanceRecord(Long id) {
        ProduitAssistance produit = produitAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", id));
        var before = CompanyCatalogueActivity.state(produit);
        produit.setActif(false);
        produitAssistanceRepository.save(produit);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(produit), ActivityAction.UPDATED,
                "Produit d'assistance desactive", "ASSISTANCE_PRODUCT_DEACTIVATE");
        return ResponseEntity.ok(ApiResponse.success((Void) null, "Produit d'assistance desactive"));
    }

    @DeleteMapping("/produits-assistance/{id}/permanent")
    @PreAuthorize("hasAuthority('PERM_produit-assistance:delete')")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteProduitAssistancePermanently(@PathVariable Long id) {
        return catalogueActivity.perform(() -> deleteProduitAssistancePermanentlyRecord(id));
    }

    private ResponseEntity<ApiResponse<Void>> deleteProduitAssistancePermanentlyRecord(Long id) {
        ProduitAssistance produit = produitAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", id));
        if (assistanceContratRepository.existsByProduitOrTarifProduit(id)) {
            throw new BadRequestException(
                    "Ce produit est deja utilise par un contrat et ne peut pas etre supprime. Desactivez-le plutot."
            );
        }
        var before = CompanyCatalogueActivity.productDeletion(produit);
        produitAssistanceRepository.delete(produit);
        catalogueActivity.record(before, null, ActivityAction.DELETED, "Produit d'assistance supprime", "ASSISTANCE_PRODUCT_DELETE");
        return ResponseEntity.ok(ApiResponse.success((Void) null, "Produit d'assistance supprime"));
    }

    @GetMapping("/produits-assistance/{id}/tarifs")
    @PreAuthorize("hasAnyAuthority('PERM_tarif-assistance:view', 'PERM_produit-assistance:view')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> tarifsProduitAssistance(@PathVariable Long id) {
        ProduitAssistance produit = produitAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", id));
        return ResponseEntity.ok(ApiResponse.success(tarifProduitAssistanceRepository
                .findByProduitAssistanceAndActifTrueOrderByDateDebutDescCreatedAtDesc(produit)
                .stream()
                .map(this::toTarifProduitAssistanceResponse)
                .toList()));
    }

    @PostMapping("/produits-assistance/{id}/tarifs")
    @PreAuthorize("hasAuthority('PERM_tarif-assistance:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createTarifProduitAssistance(
            @PathVariable Long id,
            @Valid @RequestBody UpsertTarifProduitAssistanceRequest request
    ) {
        return catalogueActivity.perform(() -> createTarifProduitAssistanceRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createTarifProduitAssistanceRecord(Long id, UpsertTarifProduitAssistanceRequest request) {
        ProduitAssistance produit = produitAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", id));
        TarifProduitAssistance tarif = new TarifProduitAssistance();
        applyTarifProduitAssistanceRequest(tarif, produit, request);
        tarif = tarifProduitAssistanceRepository.save(tarif);
        catalogueActivity.record(null, CompanyCatalogueActivity.state(tarif), ActivityAction.CREATED,
                "Tarif d'assistance cree", "ASSISTANCE_RATE_CREATE");
        return ResponseEntity.ok(ApiResponse.success(
                toTarifProduitAssistanceResponse(tarif),
                "Tarif assistance cree"
        ));
    }

    @PutMapping("/produits-assistance/{produitId}/tarifs/{tarifId}")
    @PreAuthorize("hasAuthority('PERM_tarif-assistance:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateTarifProduitAssistance(
            @PathVariable Long produitId,
            @PathVariable Long tarifId,
            @Valid @RequestBody UpsertTarifProduitAssistanceRequest request
    ) {
        return catalogueActivity.perform(() -> updateTarifProduitAssistanceRecord(produitId, tarifId, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateTarifProduitAssistanceRecord(Long produitId, Long tarifId,
            UpsertTarifProduitAssistanceRequest request) {
        ProduitAssistance produit = produitAssistanceRepository.findById(produitId)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", produitId));
        TarifProduitAssistance tarif = tarifProduitAssistanceRepository.findById(tarifId)
                .orElseThrow(() -> new ResourceNotFoundException("TarifProduitAssistance", tarifId));
        if (tarif.getProduitAssistance() == null || !tarif.getProduitAssistance().getId().equals(produitId)) {
            throw new BadRequestException("Tarif incompatible avec le produit selectionne");
        }
        var before = CompanyCatalogueActivity.state(tarif);
        applyTarifProduitAssistanceRequest(tarif, produit, request);
        tarif = tarifProduitAssistanceRepository.save(tarif);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(tarif), ActivityAction.UPDATED,
                "Tarif d'assistance modifie", "ASSISTANCE_RATE_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(
                toTarifProduitAssistanceResponse(tarif),
                "Tarif assistance modifie"
        ));
    }

    @DeleteMapping("/produits-assistance/{produitId}/tarifs/{tarifId}")
    @PreAuthorize("hasAuthority('PERM_tarif-assistance:delete')")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteTarifProduitAssistance(
            @PathVariable Long produitId,
            @PathVariable Long tarifId
    ) {
        return catalogueActivity.perform(() -> deleteTarifProduitAssistanceRecord(produitId, tarifId));
    }

    private ResponseEntity<ApiResponse<Void>> deleteTarifProduitAssistanceRecord(Long produitId, Long tarifId) {
        TarifProduitAssistance tarif = tarifProduitAssistanceRepository.findById(tarifId)
                .orElseThrow(() -> new ResourceNotFoundException("TarifProduitAssistance", tarifId));
        if (tarif.getProduitAssistance() == null || !tarif.getProduitAssistance().getId().equals(produitId)) {
            throw new BadRequestException("Tarif incompatible avec le produit selectionne");
        }
        var before = CompanyCatalogueActivity.state(tarif);
        tarif.setActif(false);
        tarifProduitAssistanceRepository.save(tarif);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(tarif), ActivityAction.UPDATED,
                "Tarif d'assistance desactive", "ASSISTANCE_RATE_DEACTIVATE");
        return ResponseEntity.ok(ApiResponse.success((Void) null, "Tarif assistance supprime"));
    }

    @GetMapping("/produits-assistance/{id}/codes-promo")
    @PreAuthorize("hasAnyAuthority('PERM_promo-assistance:view', 'PERM_produit-assistance:view')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> codesPromoAssistance(@PathVariable Long id) {
        ProduitAssistance produit = produitAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", id));
        return ResponseEntity.ok(ApiResponse.success(codePromoAssistanceRepository
                .findByProduitAssistanceOrderByDateDebutDescCreatedAtDesc(produit)
                .stream()
                .map(this::toCodePromoAssistanceResponse)
                .toList()));
    }

    @PostMapping("/produits-assistance/{id}/codes-promo")
    @PreAuthorize("hasAuthority('PERM_promo-assistance:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createCodePromoAssistance(
            @PathVariable Long id,
            @Valid @RequestBody UpsertCodePromoAssistanceRequest request
    ) {
        return catalogueActivity.perform(() -> createCodePromoAssistanceRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createCodePromoAssistanceRecord(Long id, UpsertCodePromoAssistanceRequest request) {
        ProduitAssistance produit = produitAssistanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", id));
        CodePromoAssistance promo = new CodePromoAssistance();
        applyCodePromoAssistanceRequest(promo, produit, request);
        promo = codePromoAssistanceRepository.save(promo);
        catalogueActivity.record(null, CompanyCatalogueActivity.state(promo), ActivityAction.CREATED,
                "Promotion d'assistance creee", "ASSISTANCE_PROMOTION_CREATE");
        return ResponseEntity.ok(ApiResponse.success(
                toCodePromoAssistanceResponse(promo),
                "Code promo assistance cree"
        ));
    }

    @PutMapping("/produits-assistance/{produitId}/codes-promo/{promoId}")
    @PreAuthorize("hasAuthority('PERM_promo-assistance:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateCodePromoAssistance(
            @PathVariable Long produitId,
            @PathVariable Long promoId,
            @Valid @RequestBody UpsertCodePromoAssistanceRequest request
    ) {
        return catalogueActivity.perform(() -> updateCodePromoAssistanceRecord(produitId, promoId, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateCodePromoAssistanceRecord(Long produitId, Long promoId,
            UpsertCodePromoAssistanceRequest request) {
        ProduitAssistance produit = produitAssistanceRepository.findById(produitId)
                .orElseThrow(() -> new ResourceNotFoundException("ProduitAssistance", produitId));
        CodePromoAssistance promo = codePromoAssistanceRepository.findById(promoId)
                .orElseThrow(() -> new ResourceNotFoundException("CodePromoAssistance", promoId));
        if (promo.getProduitAssistance() == null || !promo.getProduitAssistance().getId().equals(produitId)) {
            throw new BadRequestException("Code promo incompatible avec le produit selectionne");
        }
        var before = CompanyCatalogueActivity.state(promo);
        applyCodePromoAssistanceRequest(promo, produit, request);
        promo = codePromoAssistanceRepository.save(promo);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(promo), ActivityAction.UPDATED,
                "Promotion d'assistance modifiee", "ASSISTANCE_PROMOTION_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(
                toCodePromoAssistanceResponse(promo),
                "Code promo assistance modifie"
        ));
    }

    @DeleteMapping("/produits-assistance/{produitId}/codes-promo/{promoId}")
    @PreAuthorize("hasAuthority('PERM_promo-assistance:delete')")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> deleteCodePromoAssistance(
            @PathVariable Long produitId,
            @PathVariable Long promoId
    ) {
        return catalogueActivity.perform(() -> deleteCodePromoAssistanceRecord(produitId, promoId));
    }

    private ResponseEntity<ApiResponse<Void>> deleteCodePromoAssistanceRecord(Long produitId, Long promoId) {
        CodePromoAssistance promo = codePromoAssistanceRepository.findById(promoId)
                .orElseThrow(() -> new ResourceNotFoundException("CodePromoAssistance", promoId));
        if (promo.getProduitAssistance() == null || !promo.getProduitAssistance().getId().equals(produitId)) {
            throw new BadRequestException("Code promo incompatible avec le produit selectionne");
        }
        var before = CompanyCatalogueActivity.state(promo);
        promo.setActif(false);
        codePromoAssistanceRepository.save(promo);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(promo), ActivityAction.UPDATED,
                "Promotion d'assistance desactivee", "ASSISTANCE_PROMOTION_DEACTIVATE");
        return ResponseEntity.ok(ApiResponse.success((Void) null, "Code promo assistance desactive"));
    }

    @GetMapping("/grilles-tarifaires")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ReferenceOptionResponse>>> grillesTarifaires(
            @RequestParam(required = false) Long compagnieAssuranceId
    ) {
        List<GrilleTarifaire> grilles = grilleTarifaireRepository.findAccessibleByCompany(TenantContext.getCurrentAgence(),
                compagnieAssuranceId, compagnieAssuranceId == null ? Sort.by("createdAt").descending() : Sort.by("libelle"));
        return ResponseEntity.ok(ApiResponse.success(grilles.stream()
                .filter(grille -> Boolean.TRUE.equals(grille.getActif()))
                .map(grille -> ReferenceOptionResponse.builder()
                        .id(grille.getId())
                        .libelle(grille.getLibelle())
                        .description(grille.getDescription())
                        .code(grille.getCompagnieAssurance() != null ? grille.getCompagnieAssurance().getCode() : null)
                        .compagnieAssuranceId(grille.getCompagnieAssurance() != null ? grille.getCompagnieAssurance().getId() : null)
                        .compagnieAssuranceLibelle(grille.getCompagnieAssurance() != null ? grille.getCompagnieAssurance().getNom() : null)
                        .actif(grille.getActif())
                        .build())
                .toList()));
    }

    @GetMapping("/grilles-tarifaires/catalogue")
    @PreAuthorize("hasAuthority('PERM_grille-tarifaire:view')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<GrilleTarifaireCatalogueResponse>>> catalogueGrillesTarifaires(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long compagnieAssuranceId,
            @RequestParam(required = false) Long conventionId,
            @RequestParam(required = false) Long usageId,
            @RequestParam(required = false) Boolean actif
    ) {
        return ResponseEntity.ok(ApiResponse.success(grilleTarifaireCatalogueService.search(
                TenantContext.getCurrentAgence(),
                query,
                compagnieAssuranceId,
                conventionId,
                usageId,
                actif
        )));
    }

    @GetMapping("/tarifs-usage")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> tarifsUsage(
            @RequestParam(required = false) Long usageId,
            @RequestParam(required = false) Long compagnieAssuranceId,
            @RequestParam(required = false)
            @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
            LocalDate dateReference
    ) {
        List<TarifUsage> tarifs = usageId == null
                ? tarifUsageRepository.findAll()
                : tarifUsageRepository.findByUsage_IdAndActifTrue(usageId);
        LocalDate date = dateReference == null ? LocalDate.now() : dateReference;
        var effectivePremiums = tarifUsageAjustementService.resolvePremiums(tarifs, date, compagnieAssuranceId);
        return ResponseEntity.ok(ApiResponse.success(tarifs.stream()
                .filter(tarif -> Boolean.TRUE.equals(tarif.getActif()))
                .filter(tarif -> compagnieAssuranceId == null || effectivePremiums.get(tarif.getId()).amount() != null)
                .sorted(Comparator
                        .comparing((TarifUsage tarif) -> tarif.getUsage() != null ? tarif.getUsage().getCode() : "")
                        .thenComparing(TarifUsage::getPuissanceFiscaleMin, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(tarif -> toTarifUsageResponse(tarif, effectivePremiums.get(tarif.getId()),
                        tarif.tarifPour(compagnieAssuranceId, date)))
                .toList()));
    }

    @PostMapping("/tarifs-usage")
    @PreAuthorize("hasAuthority('PERM_tarif-usage:create')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createTarifUsage(@Valid @RequestBody UpsertTarifUsageRequest request) {
        return catalogueActivity.perform(() -> createTarifUsageRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createTarifUsageRecord(UpsertTarifUsageRequest request) {
        TarifUsage tarif = new TarifUsage();
        applyTarifUsageRequest(tarif, request, lockUsageForTariff(request.getUsageId()));
        tarif = tarifUsageRepository.save(tarif);
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(tarif),
                ActivityAction.CREATED, "Tarif d'usage cree", "USAGE_RATE_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toTarifUsageResponse(tarif), "Tarif usage cree"));
    }

    @PutMapping("/tarifs-usage/{id}")
    @PreAuthorize("hasAuthority('PERM_tarif-usage:update')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateTarifUsage(
            @PathVariable Long id,
            @Valid @RequestBody UpsertTarifUsageRequest request
    ) {
        return catalogueActivity.perform(() -> updateTarifUsageRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateTarifUsageRecord(Long id, UpsertTarifUsageRequest request) {
        Usage usage = lockUsageForTariff(request.getUsageId());
        TarifUsage tarif = tarifUsageRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("TarifUsage", id));
        var before = ReferenceCatalogueActivity.state(tarif);
        if (tarifUsageAjustementService.hasHistory(id)
                && amountsDiffer(tarif.getPrimeNette(), request.getPrimeNette())) {
            throw new BadRequestException("Le tarif initial ne peut plus etre modifie apres un ajustement");
        }
        applyTarifUsageRequest(tarif, request, usage);
        tarif = tarifUsageRepository.save(tarif);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(tarif),
                ActivityAction.UPDATED, "Tarif d'usage modifie", "USAGE_RATE_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toTarifUsageResponse(tarif), "Tarif usage modifie"));
    }

    @DeleteMapping("/tarifs-usage/{id}")
    @PreAuthorize("hasAuthority('PERM_tarif-usage:delete')")
    public ResponseEntity<ApiResponse<Void>> deleteTarifUsage(@PathVariable Long id) {
        return catalogueActivity.perform(() -> deleteTarifUsageRecord(id));
    }

    private ResponseEntity<ApiResponse<Void>> deleteTarifUsageRecord(Long id) {
        TarifUsage tarif = tarifUsageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("TarifUsage", id));
        var before = ReferenceCatalogueActivity.state(tarif);
        tarif.setActif(false);
        tarif = tarifUsageRepository.save(tarif);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(tarif),
                ActivityAction.UPDATED, "Tarif d'usage desactive", "USAGE_RATE_DEACTIVATE"));
        return ResponseEntity.ok(ApiResponse.success((Void) null, "Tarif usage supprime"));
    }

    @PostMapping("/tarifs-usage/bulk-prime-nette")
    @PreAuthorize("hasAuthority('PERM_tarif-usage:adjust')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> bulkUpdatePrimeNette(
            @Valid @RequestBody BulkUpdateTarifUsageRequest request
    ) {
        AjustementTarifUsageResponse result = tarifUsageAjustementService.apply(request);
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("id", result.getId(), "updatedRows", result.getNombreTarifs()),
                request.getTypeOperation() == TypeOperationTarifUsage.REINITIALISATION
                        ? "Tarifs reinitialises"
                        : "Ajustement tarifaire enregistre"
        ));
    }

    @GetMapping("/tarifs-usage/ajustements")
    @PreAuthorize("hasAuthority('PERM_tarif-usage:view')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PagedResponse<AjustementTarifUsageResponse>>> tarifUsageAdjustmentHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long tarifId,
            @RequestParam(required = false) Long compagnieAssuranceId
    ) {
        return ResponseEntity.ok(ApiResponse.success(tarifUsageAjustementService.history(page, size, tarifId, compagnieAssuranceId)));
    }

    @GetMapping("/conventions")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> conventions(
            @RequestParam(required = false) Long compagnieAssuranceId
    ) {
        Long agenceId = TenantContext.getCurrentAgence();
        List<Convention> conventions = compagnieAssuranceId == null
                ? conventionRepository.findByAgenceIdAndActifTrueOrderByIntituleAsc(agenceId)
                : conventionRepository.findByAgenceIdAndCompagnieAssuranceIdAndActifTrueOrderByIntituleAsc(agenceId, compagnieAssuranceId);
        return ResponseEntity.ok(ApiResponse.success(conventions.stream()
                .map(this::toConventionResponse)
                .toList()));
    }

    @PostMapping("/conventions")
    @PreAuthorize("hasAuthority('PERM_convention:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createConvention(@Valid @RequestBody UpsertConventionRequest request) {
        return catalogueActivity.perform(() -> createConventionRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createConventionRecord(UpsertConventionRequest request) {
        Convention convention = new Convention();
        applyConventionRequest(convention, request);
        convention = conventionRepository.save(convention);
        catalogueActivity.record(null, CompanyCatalogueActivity.state(convention), ActivityAction.CREATED,
                "Convention creee", "CONVENTION_CREATE");
        return ResponseEntity.ok(ApiResponse.success(toConventionResponse(convention), "Convention creee"));
    }

    @PutMapping("/conventions/{id}")
    @PreAuthorize("hasAuthority('PERM_convention:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateConvention(
            @PathVariable Long id,
            @Valid @RequestBody UpsertConventionRequest request
    ) {
        return catalogueActivity.perform(() -> updateConventionRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateConventionRecord(Long id, UpsertConventionRequest request) {
        Long agenceId = TenantContext.getCurrentAgence();
        Convention convention = conventionRepository.findByAgenceIdAndId(agenceId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Convention", id));
        var before = CompanyCatalogueActivity.state(convention);
        applyConventionRequest(convention, request);
        convention = conventionRepository.save(convention);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(convention), ActivityAction.UPDATED,
                "Convention modifiee", "CONVENTION_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(toConventionResponse(convention), "Convention modifiee"));
    }

    @PostMapping("/grilles-tarifaires")
    @PreAuthorize("hasAuthority('PERM_grille-tarifaire:create')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> createGrilleTarifaire(
            @Valid @RequestBody UpsertGrilleTarifaireRequest request
    ) {
        return catalogueActivity.perform(() -> createGrilleTarifaireRecord(request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> createGrilleTarifaireRecord(UpsertGrilleTarifaireRequest request) {
        CompagnieAssurance compagnie = compagnieAssuranceRepository.findById(request.getCompagnieAssuranceId())
                .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", request.getCompagnieAssuranceId()));
        GrilleTarifaire grille = grilleTarifaireRepository.save(GrilleTarifaire.builder()
                .agence(null)
                .compagnieAssurance(compagnie)
                .libelle(request.getLibelle())
                .description(request.getDescription())
                .actif(request.getActif() == null ? true : request.getActif())
                .build());
        catalogueActivity.record(null, GridCatalogueActivity.state(grille), ActivityAction.CREATED, "Grille tarifaire creee", "GRID_CREATE");
        return ResponseEntity.ok(ApiResponse.success(toGrilleResponse(grille), "Grille tarifaire creee"));
    }

    @PutMapping("/grilles-tarifaires/{id}")
    @PreAuthorize("hasAuthority('PERM_grille-tarifaire:update')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateGrilleTarifaire(
            @PathVariable Long id,
            @Valid @RequestBody UpsertGrilleTarifaireRequest request
    ) {
        return catalogueActivity.perform(() -> updateGrilleTarifaireRecord(id, request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateGrilleTarifaireRecord(Long id, UpsertGrilleTarifaireRequest request) {
        GrilleTarifaire grille = accessibleGrid(id);
        var before = GridCatalogueActivity.state(grille);
        CompagnieAssurance compagnie = compagnieAssuranceRepository.findById(request.getCompagnieAssuranceId())
                .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", request.getCompagnieAssuranceId()));
        grille.setCompagnieAssurance(compagnie);
        grille.setLibelle(request.getLibelle());
        grille.setDescription(request.getDescription());
        grille.setActif(request.getActif() == null ? true : request.getActif());
        grille = grilleTarifaireRepository.save(grille);
        catalogueActivity.record(before, GridCatalogueActivity.state(grille), ActivityAction.UPDATED, "Grille tarifaire modifiee", "GRID_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(toGrilleResponse(grille), "Grille tarifaire modifiee"));
    }

    @GetMapping("/garanties")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> garanties(
            @RequestParam(defaultValue = "AUTOMOBILE") String brancheCode
    ) {
        return ResponseEntity.ok(ApiResponse.success(garantieRepository.findAll(Sort.by("ordreAffichage", "code")).stream()
                .filter(garantie -> Boolean.TRUE.equals(garantie.getActif()))
                .filter(garantie -> garantie.getBrancheAssurance() != null
                        && garantie.getBrancheAssurance().getCode().equalsIgnoreCase(brancheCode))
                .map(this::toGarantieResponse)
                .toList()));
    }

    @GetMapping("/garanties/parametrage")
    @PreAuthorize("hasAnyAuthority('PERM_garantie:view', 'PERM_regle-fiscale:view', 'PERM_grille-tarifaire:view', 'PERM_specialite-prestataire:view')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> garantiesParametrage() {
        return ResponseEntity.ok(ApiResponse.success(garantieRepository.findAll(Sort.by("ordreAffichage", "code")).stream()
                .map(this::toGarantieResponse)
                .toList()));
    }

    @GetMapping("/groupes-exclusion-garanties")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> groupesExclusionGaranties() {
        return ResponseEntity.ok(ApiResponse.success(groupeExclusionGarantieRepository.findAll(Sort.by("typeGarantie", "code")).stream()
                .filter(groupe -> Boolean.TRUE.equals(groupe.getActif()))
                .map(this::toGroupeExclusionGarantieResponse)
                .toList()));
    }

    @GetMapping("/groupes-exclusion-garanties/parametrage")
    @PreAuthorize("hasAuthority('PERM_garantie:view')")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> groupesExclusionGarantiesParametrage() {
        return ResponseEntity.ok(ApiResponse.success(groupeExclusionGarantieRepository.findAll(Sort.by("typeGarantie", "code")).stream()
                .map(this::toGroupeExclusionGarantieResponse)
                .toList()));
    }

    @PostMapping("/groupes-exclusion-garanties")
    @PreAuthorize("hasAuthority('PERM_garantie:create')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createGroupeExclusionGarantie(@Valid @RequestBody UpsertGroupeExclusionGarantieRequest request) {
        return catalogueActivity.perform(() -> createGroupeExclusionGarantieRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createGroupeExclusionGarantieRecord(UpsertGroupeExclusionGarantieRequest request) {
        groupeExclusionGarantieRepository.findByCodeIgnoreCase(request.getCode()).ifPresent(existing -> {
            throw new BadRequestException("Code groupe exclusion deja utilise");
        });
        GroupeExclusionGarantie groupe = new GroupeExclusionGarantie();
        applyGroupeExclusionGarantieRequest(groupe, request);
        groupe = groupeExclusionGarantieRepository.save(groupe);
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(groupe),
                ActivityAction.CREATED, "Groupe d'exclusion cree", "GUARANTEE_EXCLUSION_GROUP_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toGroupeExclusionGarantieResponse(groupe), "Groupe exclusion cree"));
    }

    @PutMapping("/groupes-exclusion-garanties/{id}")
    @PreAuthorize("hasAuthority('PERM_garantie:update')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateGroupeExclusionGarantie(
            @PathVariable Long id,
            @Valid @RequestBody UpsertGroupeExclusionGarantieRequest request
    ) {
        return catalogueActivity.perform(() -> updateGroupeExclusionGarantieRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateGroupeExclusionGarantieRecord(Long id, UpsertGroupeExclusionGarantieRequest request) {
        GroupeExclusionGarantie groupe = groupeExclusionGarantieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("GroupeExclusionGarantie", id));
        var before = ReferenceCatalogueActivity.state(groupe);
        groupeExclusionGarantieRepository.findByCodeIgnoreCase(request.getCode()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new BadRequestException("Code groupe exclusion deja utilise");
            }
        });
        applyGroupeExclusionGarantieRequest(groupe, request);
        groupe = groupeExclusionGarantieRepository.save(groupe);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(groupe),
                ActivityAction.UPDATED, "Groupe d'exclusion modifie", "GUARANTEE_EXCLUSION_GROUP_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toGroupeExclusionGarantieResponse(groupe), "Groupe exclusion modifie"));
    }

    @PostMapping("/garanties")
    @PreAuthorize("hasAuthority('PERM_garantie:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createGarantie(@Valid @RequestBody UpsertGarantieRequest request) {
        return catalogueActivity.perform(() -> createGarantieRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createGarantieRecord(UpsertGarantieRequest request) {
        garantieRepository.findByCode(request.getCode()).ifPresent(existing -> {
            throw new BadRequestException("Code garantie deja utilise");
        });
        Garantie garantie = new Garantie();
        applyGarantieRequest(garantie, request);
        garantieRepository.save(garantie);
        applyCompagnieProrataRequest(garantie, request.getCompagniesSansProrataIds());
        catalogueActivity.record(ReferenceCatalogueActivity.command(null,
                ReferenceCatalogueActivity.state(garantie, compagnieGarantieRepository.findByGarantieId(garantie.getId())),
                ActivityAction.CREATED, "Garantie creee", "GUARANTEE_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toGarantieResponse(garantie), "Garantie creee"));
    }

    @PutMapping("/garanties/{id}")
    @PreAuthorize("hasAuthority('PERM_garantie:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateGarantie(
            @PathVariable Long id,
            @Valid @RequestBody UpsertGarantieRequest request
    ) {
        return catalogueActivity.perform(() -> updateGarantieRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateGarantieRecord(Long id, UpsertGarantieRequest request) {
        Garantie garantie = garantieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Garantie", id));
        var before = ReferenceCatalogueActivity.state(garantie, compagnieGarantieRepository.findByGarantieId(garantie.getId()));
        garantieRepository.findByCode(request.getCode()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new BadRequestException("Code garantie deja utilise");
            }
        });
        applyGarantieRequest(garantie, request);
        garantieRepository.save(garantie);
        applyCompagnieProrataRequest(garantie, request.getCompagniesSansProrataIds());
        catalogueActivity.record(ReferenceCatalogueActivity.command(before,
                ReferenceCatalogueActivity.state(garantie, compagnieGarantieRepository.findByGarantieId(garantie.getId())),
                ActivityAction.UPDATED, "Garantie modifiee", "GUARANTEE_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toGarantieResponse(garantie), "Garantie modifiee"));
    }

    @GetMapping("/lignes-grille-tarifaire")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> lignesGrilleTarifaire(
            @RequestParam Long grilleId,
            @RequestParam(required = false) Long usageId,
            @RequestParam(required = false) Long garantieId
    ) {
        if (grilleId == null) {
            throw new BadRequestException("La grille tarifaire est obligatoire");
        }
        accessibleGrid(grilleId);
        return ResponseEntity.ok(ApiResponse.success(ligneGrilleTarifaireRepository.findAccessibleOptions(TenantContext.getCurrentAgence(), grilleId, usageId, garantieId).stream()
                .map(this::toLigneResponse)
                .toList()));
    }

    @GetMapping("/formules-garantie-personne")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> formulesGarantiePersonne(
            @RequestParam Long grilleId,
            @RequestParam(required = false) Long usageId,
            @RequestParam(required = false) Long garantieId
    ) {
        if (grilleId == null) {
            throw new BadRequestException("La grille tarifaire est obligatoire");
        }
        accessibleGrid(grilleId);
        Usage usageFilter = usageId == null ? null :
                usageRepository.findById(usageId)
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", usageId));
        if (usageFilter != null && !usageAllowsGarantiesPersonne(usageFilter)) {
            return ResponseEntity.ok(ApiResponse.success(List.<Map<String, Object>>of()));
        }
        return ResponseEntity.ok(ApiResponse.success(formuleGarantiePersonneRepository.findAccessibleOptions(TenantContext.getCurrentAgence(), grilleId, usageId, garantieId).stream()
                .map(this::toFormulePersonneResponse)
                .toList()));
    }

    @PostMapping("/grilles-tarifaires/{grilleId}/lignes")
    @PreAuthorize("hasAuthority('PERM_grille-tarifaire:create')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createLigneGrilleTarifaire(
            @PathVariable Long grilleId,
            @Valid @RequestBody UpsertLigneGrilleTarifaireRequest request
    ) {
        return catalogueActivity.perform(() -> createLigneGrilleTarifaireRecord(grilleId, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createLigneGrilleTarifaireRecord(Long grilleId, UpsertLigneGrilleTarifaireRequest request) {
        GrilleTarifaire grille = accessibleGrid(grilleId);
        LigneGrilleTarifaire ligne = new LigneGrilleTarifaire();
        ligne.setGrilleTarifaire(grille);
        applyLigneRequest(ligne, request);
        ligne = ligneGrilleTarifaireRepository.save(ligne);
        catalogueActivity.record(null, GridCatalogueActivity.state(ligne), ActivityAction.CREATED, "Ligne de grille creee", "GRID_LINE_CREATE");
        return ResponseEntity.ok(ApiResponse.success(toLigneResponse(ligne), "Ligne de grille creee"));
    }

    @PutMapping("/lignes-grille-tarifaire/{id}")
    @PreAuthorize("hasAuthority('PERM_grille-tarifaire:update')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateLigneGrilleTarifaire(
            @PathVariable Long id,
            @Valid @RequestBody UpsertLigneGrilleTarifaireRequest request
    ) {
        return catalogueActivity.perform(() -> updateLigneGrilleTarifaireRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateLigneGrilleTarifaireRecord(Long id, UpsertLigneGrilleTarifaireRequest request) {
        LigneGrilleTarifaire ligne = ligneGrilleTarifaireRepository.findAccessibleById(TenantContext.getCurrentAgence(), id)
                .orElseThrow(() -> new ResourceNotFoundException("LigneGrilleTarifaire", id));
        var before = GridCatalogueActivity.state(ligne);
        applyLigneRequest(ligne, request);
        ligne = ligneGrilleTarifaireRepository.save(ligne);
        catalogueActivity.record(before, GridCatalogueActivity.state(ligne), ActivityAction.UPDATED, "Ligne de grille modifiee", "GRID_LINE_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(toLigneResponse(ligne), "Ligne de grille modifiee"));
    }

    @PostMapping("/grilles-tarifaires/{grilleId}/usages/{usageId}/configuration")
    @PreAuthorize("hasAuthority('PERM_grille-tarifaire:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> replaceGrilleUsageConfiguration(
            @PathVariable Long grilleId,
            @PathVariable Long usageId,
            @Valid @RequestBody UpsertGrilleUsageConfigurationRequest request
    ) {
        return catalogueActivity.perform(() -> replaceGrilleUsageConfigurationRecord(grilleId, usageId, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> replaceGrilleUsageConfigurationRecord(Long grilleId, Long usageId,
            UpsertGrilleUsageConfigurationRequest request) {
        GrilleTarifaire grille = accessibleGrid(grilleId);
        Usage usage = usageRepository.findById(usageId)
                .orElseThrow(() -> new ResourceNotFoundException("Usage", usageId));
        var before = gridUsageActivity(grille, usage);

        Set<Long> ligneIds = new HashSet<>();
        List<UpsertLigneGrilleTarifaireRequest> requestedLignes = request.getLignes() == null ? List.of() : request.getLignes();
        List<UpsertFormuleGarantiePersonneRequest> requestedFormules = request.getFormulesPersonne() == null ? List.of() : request.getFormulesPersonne();

        for (UpsertLigneGrilleTarifaireRequest ligneRequest : requestedLignes) {
            ligneRequest.setUsageId(usage.getId());
            ligneRequest.setActif(true);
            LigneGrilleTarifaire ligne = ligneRequest.getId() == null
                    ? new LigneGrilleTarifaire()
                    : ligneGrilleTarifaireRepository.findAccessibleById(TenantContext.getCurrentAgence(), ligneRequest.getId())
                            .orElseThrow(() -> new ResourceNotFoundException("LigneGrilleTarifaire", ligneRequest.getId()));
            if (ligne.getGrilleTarifaire() != null && !ligne.getGrilleTarifaire().getId().equals(grille.getId())) {
                throw new BadRequestException("La ligne n'appartient pas a cette grille tarifaire");
            }
            if (ligne.getUsage() != null && !ligne.getUsage().getId().equals(usageId)) {
                throw new BadRequestException("La ligne n'appartient pas a cet usage");
            }
            ligne.setGrilleTarifaire(grille);
            applyLigneRequest(ligne, ligneRequest);
            ligneIds.add(ligneGrilleTarifaireRepository.save(ligne).getId());
        }
        for (LigneGrilleTarifaire ligne : ligneGrilleTarifaireRepository.findByGrilleTarifaireIdAndUsageIdAndActifTrue(grilleId, usageId)) {
            if (!ligneIds.contains(ligne.getId())) {
                ligne.setActif(false);
                ligneGrilleTarifaireRepository.save(ligne);
            }
        }

        if (request.getFormulesPersonne() != null) {
            Set<Long> formuleIds = new HashSet<>();
            for (UpsertFormuleGarantiePersonneRequest formuleRequest : requestedFormules) {
                formuleRequest.setUsageId(usage.getId());
                formuleRequest.setActif(true);
                FormuleGarantiePersonne formule = formuleRequest.getId() == null
                        ? new FormuleGarantiePersonne()
                        : formuleGarantiePersonneRepository.findAccessibleById(TenantContext.getCurrentAgence(), formuleRequest.getId())
                                .orElseThrow(() -> new ResourceNotFoundException("FormuleGarantiePersonne", formuleRequest.getId()));
                if (formule.getGrilleTarifaire() != null && !formule.getGrilleTarifaire().getId().equals(grille.getId())) {
                    throw new BadRequestException("La formule n'appartient pas a cette grille tarifaire");
                }
                if (formule.getUsage() != null && !formule.getUsage().getId().equals(usageId)) {
                    throw new BadRequestException("La formule n'appartient pas a cet usage");
                }
                formule.setGrilleTarifaire(grille);
                applyFormulePersonneRequest(formule, formuleRequest);
                formuleIds.add(formuleGarantiePersonneRepository.save(formule).getId());
            }
            for (FormuleGarantiePersonne formule : formuleGarantiePersonneRepository.findByGrilleTarifaireIdAndUsageIdAndActifTrue(grilleId, usageId)) {
                if (!formuleIds.contains(formule.getId())) {
                    formule.setActif(false);
                    formuleGarantiePersonneRepository.save(formule);
                }
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("lignes", ligneGrilleTarifaireRepository.findByGrilleTarifaireIdAndUsageIdAndActifTrue(grilleId, usageId).stream()
                .map(this::toLigneResponse)
                .toList());
        data.put("formulesPersonne", formuleGarantiePersonneRepository.findByGrilleTarifaireIdAndUsageIdAndActifTrue(grilleId, usageId).stream()
                .map(this::toFormulePersonneResponse)
                .toList());
        catalogueActivity.record(GridCatalogueActivity.configurationCommand(before, gridUsageActivity(grille, usage)));
        return ResponseEntity.ok(ApiResponse.success(data, "Configuration de l'usage enregistree"));
    }

    @PostMapping("/grilles-tarifaires/{grilleId}/formules-personne")
    @PreAuthorize("hasAuthority('PERM_grille-tarifaire:create')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createFormuleGarantiePersonne(
            @PathVariable Long grilleId,
            @Valid @RequestBody UpsertFormuleGarantiePersonneRequest request
    ) {
        return catalogueActivity.perform(() -> createFormuleGarantiePersonneRecord(grilleId, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createFormuleGarantiePersonneRecord(Long grilleId, UpsertFormuleGarantiePersonneRequest request) {
        GrilleTarifaire grille = accessibleGrid(grilleId);
        FormuleGarantiePersonne formule = new FormuleGarantiePersonne();
        formule.setGrilleTarifaire(grille);
        applyFormulePersonneRequest(formule, request);
        formule = formuleGarantiePersonneRepository.save(formule);
        catalogueActivity.record(null, GridCatalogueActivity.state(formule), ActivityAction.CREATED, "Formule personne creee", "GRID_FORMULA_CREATE");
        return ResponseEntity.ok(ApiResponse.success(toFormulePersonneResponse(formule), "Formule garantie personne creee"));
    }

    @PutMapping("/formules-garantie-personne/{id}")
    @PreAuthorize("hasAuthority('PERM_grille-tarifaire:update')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateFormuleGarantiePersonne(
            @PathVariable Long id,
            @Valid @RequestBody UpsertFormuleGarantiePersonneRequest request
    ) {
        return catalogueActivity.perform(() -> updateFormuleGarantiePersonneRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateFormuleGarantiePersonneRecord(Long id, UpsertFormuleGarantiePersonneRequest request) {
        FormuleGarantiePersonne formule = formuleGarantiePersonneRepository.findAccessibleById(TenantContext.getCurrentAgence(), id)
                .orElseThrow(() -> new ResourceNotFoundException("FormuleGarantiePersonne", id));
        var before = GridCatalogueActivity.state(formule);
        applyFormulePersonneRequest(formule, request);
        formule = formuleGarantiePersonneRepository.save(formule);
        catalogueActivity.record(before, GridCatalogueActivity.state(formule), ActivityAction.UPDATED, "Formule personne modifiee", "GRID_FORMULA_UPDATE");
        return ResponseEntity.ok(ApiResponse.success(toFormulePersonneResponse(formule), "Formule garantie personne modifiee"));
    }

    private GrilleTarifaire accessibleGrid(Long id) {
        return grilleTarifaireRepository.findAccessibleById(TenantContext.getCurrentAgence(), id)
                .orElseThrow(() -> new ResourceNotFoundException("GrilleTarifaire", id));
    }

    private GridCatalogueActivity.Configuration gridUsageActivity(GrilleTarifaire grid, Usage usage) {
        Long agencyId = TenantContext.getCurrentAgence();
        return GridCatalogueActivity.configuration(grid, usage,
                ligneGrilleTarifaireRepository.findAccessibleOptions(agencyId, grid.getId(), usage.getId(), null),
                formuleGarantiePersonneRepository.findAccessibleOptions(agencyId, grid.getId(), usage.getId(), null));
    }

    @GetMapping("/villes")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> villes() {
        return ResponseEntity.ok(ApiResponse.success(villeRepository.findAll(Sort.by("nom")).stream()
                .map(ville -> option(ville.getId(), null, ville.getNom())
                        .putValue("saharienne", ville.getSaharienne())
                        .map())
                .toList()));
    }

    @GetMapping("/categories-client")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> categoriesClient() {
        return ResponseEntity.ok(ApiResponse.success(categorieClientRepository.findAllByOrderByLibelleAsc().stream()
                .map(this::toCategorieClientResponse)
                .toList()));
    }

    @PostMapping("/categories-client")
    @PreAuthorize("hasAuthority('PERM_categorie-client:create')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createCategorieClient(
            @Valid @RequestBody UpsertCategorieClientRequest request
    ) {
        return catalogueActivity.perform(() -> createCategorieClientRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createCategorieClientRecord(UpsertCategorieClientRequest request) {
        categorieClientRepository.findByCodeIgnoreCase(request.getCode()).ifPresent(existing -> {
            throw new BadRequestException("Code categorie client deja utilise");
        });
        CategorieClient categorie = new CategorieClient();
        applyCategorieClientRequest(categorie, request);
        categorie = categorieClientRepository.save(categorie);
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(categorie),
                ActivityAction.CREATED, "Categorie client creee", "CLIENT_CATEGORY_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toCategorieClientResponse(categorie), "Categorie client creee"));
    }

    @PutMapping("/categories-client/{id}")
    @PreAuthorize("hasAuthority('PERM_categorie-client:update')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateCategorieClient(
            @PathVariable Long id,
            @Valid @RequestBody UpsertCategorieClientRequest request
    ) {
        return catalogueActivity.perform(() -> updateCategorieClientRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateCategorieClientRecord(Long id, UpsertCategorieClientRequest request) {
        CategorieClient categorie = categorieClientRepository.findByIdWithUsages(id)
                .orElseThrow(() -> new ResourceNotFoundException("CategorieClient", id));
        var before = ReferenceCatalogueActivity.state(categorie);
        categorieClientRepository.findByCodeIgnoreCase(request.getCode())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Code categorie client deja utilise");
                });
        applyCategorieClientRequest(categorie, request);
        categorie = categorieClientRepository.save(categorie);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(categorie),
                ActivityAction.UPDATED, "Categorie client modifiee", "CLIENT_CATEGORY_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toCategorieClientResponse(categorie), "Categorie client modifiee"));
    }

    @GetMapping("/groupes-usage-attestation")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> groupesUsageAttestation() {
        return ResponseEntity.ok(ApiResponse.success(groupeUsageAttestationRepository.findAll(Sort.by("code")).stream()
                .filter(groupe -> Boolean.TRUE.equals(groupe.getActif()) && Boolean.TRUE.equals(groupe.getVisibleStock()))
                .map(this::toGroupeUsageAttestationResponse)
                .toList()));
    }

    @GetMapping("/groupes-usage-attestation/parametrage")
    @PreAuthorize("hasAuthority('PERM_groupe-usage-attestation:view')")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> groupesUsageAttestationParametrage() {
        return ResponseEntity.ok(ApiResponse.success(groupeUsageAttestationRepository.findAll(Sort.by("code")).stream()
                .map(this::toGroupeUsageAttestationResponse)
                .toList()));
    }

    @PostMapping("/groupes-usage-attestation")
    @PreAuthorize("hasAuthority('PERM_groupe-usage-attestation:create')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createGroupeUsageAttestation(@Valid @RequestBody UpsertGroupeUsageAttestationRequest request) {
        return catalogueActivity.perform(() -> createGroupeUsageAttestationRecord(request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> createGroupeUsageAttestationRecord(UpsertGroupeUsageAttestationRequest request) {
        groupeUsageAttestationRepository.findByCodeIgnoreCase(request.getCode()).ifPresent(existing -> {
            throw new BadRequestException("Code groupe usage attestation deja utilise");
        });
        GroupeUsageAttestation groupe = new GroupeUsageAttestation();
        applyGroupeUsageAttestationRequest(groupe, request);
        groupe = groupeUsageAttestationRepository.save(groupe);
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(groupe),
                ActivityAction.CREATED, "Groupe de stock d'attestations cree", "ATTESTATION_USAGE_GROUP_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(
                toGroupeUsageAttestationResponse(groupe),
                "Groupe usage attestation cree"
        ));
    }

    @PutMapping("/groupes-usage-attestation/{id}")
    @PreAuthorize("hasAuthority('PERM_groupe-usage-attestation:update')")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateGroupeUsageAttestation(
            @PathVariable Long id,
            @Valid @RequestBody UpsertGroupeUsageAttestationRequest request
    ) {
        return catalogueActivity.perform(() -> updateGroupeUsageAttestationRecord(id, request));
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> updateGroupeUsageAttestationRecord(Long id, UpsertGroupeUsageAttestationRequest request) {
        GroupeUsageAttestation groupe = groupeUsageAttestationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("GroupeUsageAttestation", id));
        var before = ReferenceCatalogueActivity.state(groupe);
        groupeUsageAttestationRepository.findByCodeIgnoreCase(request.getCode())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Code groupe usage attestation deja utilise");
                });
        applyGroupeUsageAttestationRequest(groupe, request);
        groupe = groupeUsageAttestationRepository.save(groupe);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(groupe),
                ActivityAction.UPDATED, "Groupe de stock d'attestations modifie", "ATTESTATION_USAGE_GROUP_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(
                toGroupeUsageAttestationResponse(groupe),
                "Groupe usage attestation modifie"
        ));
    }

    @GetMapping("/categories-transport")
    public ResponseEntity<ApiResponse<List<ReferenceOptionResponse>>> categoriesTransport() {
        List<ReferenceOptionResponse> categories = categorieTransportRepository.findByActifTrueOrderByLibelleAsc().stream()
                .map(this::toResponse)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(categories));
    }

    @PostMapping("/categories-transport")
    @PreAuthorize("hasAuthority('PERM_categorie-transport:create')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> createCategorieTransport(
            @Valid @RequestBody UpsertCategorieTransportRequest request
    ) {
        return catalogueActivity.perform(() -> createCategorieTransportRecord(request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> createCategorieTransportRecord(UpsertCategorieTransportRequest request) {
        categorieTransportRepository.findByCodeIgnoreCase(request.getCode()).ifPresent(existing -> {
            throw new BadRequestException("Code categorie transport deja utilise");
        });
        CategorieTransport categorie = categorieTransportRepository.save(CategorieTransport.builder()
                .code(request.getCode())
                .libelle(request.getLibelle())
                .description(request.getDescription())
                .actif(request.getActif() == null ? true : request.getActif())
                .build());
        catalogueActivity.record(ReferenceCatalogueActivity.command(null, ReferenceCatalogueActivity.state(categorie),
                ActivityAction.CREATED, "Categorie transport creee", "TRANSPORT_CATEGORY_CREATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(categorie), "Categorie transport creee"));
    }

    @PutMapping("/categories-transport/{id}")
    @PreAuthorize("hasAuthority('PERM_categorie-transport:update')")
    public ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateCategorieTransport(
            @PathVariable Long id,
            @Valid @RequestBody UpsertCategorieTransportRequest request
    ) {
        return catalogueActivity.perform(() -> updateCategorieTransportRecord(id, request));
    }

    private ResponseEntity<ApiResponse<ReferenceOptionResponse>> updateCategorieTransportRecord(Long id, UpsertCategorieTransportRequest request) {
        CategorieTransport categorie = categorieTransportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CategorieTransport", id));
        var before = ReferenceCatalogueActivity.state(categorie);
        categorieTransportRepository.findByCodeIgnoreCase(request.getCode())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Code categorie transport deja utilise");
                });
        categorie.setCode(request.getCode());
        categorie.setLibelle(request.getLibelle());
        categorie.setDescription(request.getDescription());
        categorie.setActif(request.getActif() == null ? true : request.getActif());
        categorie = categorieTransportRepository.save(categorie);
        catalogueActivity.record(ReferenceCatalogueActivity.command(before, ReferenceCatalogueActivity.state(categorie),
                ActivityAction.UPDATED, "Categorie transport modifiee", "TRANSPORT_CATEGORY_UPDATE"));
        return ResponseEntity.ok(ApiResponse.success(toResponse(categorie), "Categorie transport modifiee"));
    }

    private ReferenceOptionResponse toResponse(CategorieTransport categorie) {
        return ReferenceOptionResponse.builder()
                .id(categorie.getId())
                .code(categorie.getCode())
                .libelle(categorie.getLibelle())
                .description(categorie.getDescription())
                .actif(categorie.getActif())
                .build();
    }

    private ReferenceOptionResponse toResponse(Marque marque) {
        return ReferenceOptionResponse.builder()
                .id(marque.getId())
                .libelle(marque.getLibelle())
                .actif(marque.getActif())
                .build();
    }

    private ReferenceOptionResponse toResponse(Carrosserie carrosserie) {
        return ReferenceOptionResponse.builder()
                .id(carrosserie.getId())
                .libelle(carrosserie.getLibelle())
                .actif(carrosserie.getActif())
                .build();
    }

    private ReferenceOptionResponse toResponse(Carburant carburant) {
        return ReferenceOptionResponse.builder()
                .id(carburant.getId())
                .code(carburant.getCode())
                .libelle(carburant.getLibelle())
                .actif(carburant.getActif())
                .build();
    }

    private ReferenceOptionResponse toResponse(SousClasse sousClasse) {
        return ReferenceOptionResponse.builder()
                .id(sousClasse.getId())
                .code(sousClasse.getCode())
                .libelle(sousClasse.getLibelle())
                .champMoteur(sousClasse.getChampMoteur())
                .conducteurPermisRequis(sousClasse.getConducteurPermisRequis())
                .assistanceAutorisee(sousClasse.getAssistanceAutorisee())
                .actif(sousClasse.getActif())
                .build();
    }

    private ReferenceOptionResponse toGrilleResponse(GrilleTarifaire grille) {
        return ReferenceOptionResponse.builder()
                .id(grille.getId())
                .code(grille.getCompagnieAssurance() != null ? grille.getCompagnieAssurance().getCode() : null)
                .libelle(grille.getLibelle())
                .description(grille.getDescription())
                .compagnieAssuranceId(grille.getCompagnieAssurance() != null ? grille.getCompagnieAssurance().getId() : null)
                .compagnieAssuranceLibelle(grille.getCompagnieAssurance() != null ? grille.getCompagnieAssurance().getNom() : null)
                .actif(grille.getActif())
                .build();
    }

    private void applyConventionRequest(Convention convention, UpsertConventionRequest request) {
        Long agenceId = TenantContext.getCurrentAgence();
        Agence agence = agenceRepository.findById(agenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Agence", agenceId));
        CompagnieAssurance compagnie = compagnieAssuranceRepository.findById(request.getCompagnieAssuranceId())
                .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", request.getCompagnieAssuranceId()));
        CategorieClient categorieClient = categorieClientRepository.findById(request.getCategorieClientId())
                .orElseThrow(() -> new ResourceNotFoundException("CategorieClient", request.getCategorieClientId()));
        GrilleTarifaire grille = grilleTarifaireRepository.findAccessibleById(agenceId, request.getGrilleTarifaireId())
                .orElseThrow(() -> new ResourceNotFoundException("GrilleTarifaire", request.getGrilleTarifaireId()));
        if (grille.getCompagnieAssurance() == null || !grille.getCompagnieAssurance().getId().equals(compagnie.getId())) {
            throw new BadRequestException("La grille tarifaire doit appartenir a la compagnie selectionnee");
        }

        Set<Long> usageIds = new LinkedHashSet<>(request.getUsageIds() == null ? List.of() : request.getUsageIds());
        if (usageIds.isEmpty()) {
            throw new BadRequestException("Au moins un usage doit etre autorise pour la convention");
        }
        Set<Usage> usages = new LinkedHashSet<>(usageRepository.findAllById(usageIds));
        if (usages.size() != usageIds.size()) {
            throw new BadRequestException("Un ou plusieurs usages sont introuvables");
        }
        if (categorieClient.getUsages() != null && !categorieClient.getUsages().isEmpty()) {
            Set<Long> allowedUsageIds = categorieClient.getUsages().stream()
                    .filter(usage -> Boolean.TRUE.equals(usage.getActif()))
                    .map(Usage::getId)
                    .collect(java.util.stream.Collectors.toSet());
            boolean hasInvalidUsage = usages.stream().anyMatch(usage -> !allowedUsageIds.contains(usage.getId()));
            if (hasInvalidUsage) {
                throw new BadRequestException("Les usages selectionnes ne correspondent pas a la categorie client");
            }
        }

        TypeEcheanceConvention typeEcheance = request.getTypeEcheance() == null
                ? TypeEcheanceConvention.DATE_A_DATE
                : request.getTypeEcheance();
        String echeance = blankToNull(request.getEcheance());
        if (typeEcheance == TypeEcheanceConvention.A_ECHEANCE
                && (echeance == null || !echeance.matches("\\d{2}/\\d{2}"))) {
            throw new BadRequestException("Echeance convention invalide. Format attendu: JJ/MM");
        }
        convention.setAgence(agence);
        convention.setCompagnieAssurance(compagnie);
        convention.setCode(request.getCode());
        convention.setIntitule(request.getIntitule());
        convention.setDescription(blankToNull(request.getDescription()));
        convention.setOrganismeConventionne(blankToNull(request.getOrganismeConventionne()));
        convention.setAdresse(blankToNull(request.getAdresse()));
        convention.setVille(request.getVilleId() == null ? null : villeRepository.findById(request.getVilleId())
                .orElseThrow(() -> new ResourceNotFoundException("Ville", request.getVilleId())));
        convention.setCategorieClient(categorieClient);
        convention.setGrilleTarifaire(grille);
        convention.setDateEffet(request.getDateEffet());
        convention.setDateEcheance(request.getDateEcheance());
        convention.setTypeEcheance(typeEcheance);
        convention.setEcheance(typeEcheance == TypeEcheanceConvention.A_ECHEANCE ? echeance : null);
        convention.setFractionnement(request.getFractionnement());
        convention.setActif(request.getActif() == null ? true : request.getActif());
        convention.getUsages().clear();
        convention.getUsages().addAll(usages);
    }

    private Map<String, Object> toConventionResponse(Convention convention) {
        CompagnieAssurance compagnie = convention.getCompagnieAssurance();
        CategorieClient categorieClient = convention.getCategorieClient();
        GrilleTarifaire grille = convention.getGrilleTarifaire();
        return option(convention.getId(), convention.getCode(), convention.getIntitule())
                .putValue("description", convention.getDescription())
                .putValue("compagnieAssuranceId", compagnie != null ? compagnie.getId() : null)
                .putValue("compagnieAssuranceLibelle", compagnie != null ? compagnie.getNom() : null)
                .putValue("organismeConventionne", convention.getOrganismeConventionne())
                .putValue("adresse", convention.getAdresse())
                .putValue("villeId", convention.getVille() == null ? null : convention.getVille().getId())
                .putValue("ville", convention.getVille() == null ? null : convention.getVille().getNom())
                .putValue("categorieClientId", categorieClient != null ? categorieClient.getId() : null)
                .putValue("categorieClientLibelle", categorieClient != null ? categorieClient.getLibelle() : null)
                .putValue("grilleTarifaireId", grille != null ? grille.getId() : null)
                .putValue("grilleTarifaireLibelle", grille != null ? grille.getLibelle() : null)
                .putValue("dateEffet", convention.getDateEffet())
                .putValue("dateEcheance", convention.getDateEcheance())
                .putValue("typeEcheance", convention.getTypeEcheance())
                .putValue("echeance", convention.getEcheance())
                .putValue("fractionnement", convention.getFractionnement())
                .putValue("usageIds", convention.getUsages().stream().map(Usage::getId).toList())
                .putValue("usageLibelles", convention.getUsages().stream()
                        .sorted(Comparator.comparing(Usage::getCode, Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(usage -> (usage.getCode() == null ? "" : usage.getCode() + " - ") + usage.getLibelle())
                        .toList())
                .putValue("actif", convention.getActif())
                .map();
    }

    private void applyCompagnieAssuranceRequest(CompagnieAssurance compagnie, UpsertCompagnieAssuranceRequest request) {
        compagnie.setNom(request.getNom().trim());
        compagnie.setNomAbrege(blankToNull(request.getNomAbrege()));
        compagnie.setAdresse(blankToNull(request.getAdresse()));
        compagnie.setVille(blankToNull(request.getVille()));
        compagnie.setEmail(blankToNull(request.getEmail()));
        compagnie.setTelephone(blankToNull(request.getTelephone()));
        compagnie.setRc(blankToNull(request.getRc()));
        compagnie.setIce(blankToNull(request.getIce()));
        compagnie.setPrefixeAttestation(blankToNull(request.getPrefixeAttestation()));
        compagnie.setPrefixeCarteVerte(blankToNull(request.getPrefixeCarteVerte()));
        compagnie.setPrefixeDossier(normalizeDossierPrefix(request.getPrefixeDossier()));
        compagnie.setOrdreAffichage(request.getOrdreAffichage() == null ? 100 : request.getOrdreAffichage());
        compagnie.setActif(request.getActif() == null ? true : request.getActif());
    }

    private Map<String, Object> toCompagnieAssuranceResponse(
            CompagnieAssurance compagnie,
            String codeIntermediaire
    ) {
        return option(compagnie.getId(), compagnie.getCode(), compagnie.getNom())
                .putValue("nom", compagnie.getNom())
                .putValue("nomAbrege", compagnie.getNomAbrege())
                .putValue("codeIntermediaire", codeIntermediaire)
                .putValue("adresse", compagnie.getAdresse())
                .putValue("ville", compagnie.getVille())
                .putValue("email", compagnie.getEmail())
                .putValue("telephone", compagnie.getTelephone())
                .putValue("rc", compagnie.getRc())
                .putValue("ice", compagnie.getIce())
                .putValue("prefixeAttestation", compagnie.getPrefixeAttestation())
                .putValue("prefixeCarteVerte", compagnie.getPrefixeCarteVerte())
                .putValue("prefixeDossier", compagnie.getPrefixeDossier())
                .putValue("ordreAffichage", compagnie.getOrdreAffichage())
                .putValue("actif", compagnie.getActif())
                .map();
    }

    private String saveCodeIntermediaire(CompagnieAssurance compagnie, String value) {
        Long agenceId = TenantContext.getCurrentAgence();
        String codeIntermediaire = blankToNull(value);
        var existing = agenceCompagnieAssuranceRepository
                .findByAgenceIdAndCompagnieAssuranceId(agenceId, compagnie.getId());
        var before = existing.map(CompanyCatalogueActivity::state).orElse(null);
        if (codeIntermediaire == null) {
            existing.ifPresent(agenceCompagnieAssuranceRepository::delete);
            if (before != null) catalogueActivity.record(before, null, ActivityAction.DELETED,
                    "Code intermediaire retire", "AGENCY_COMPANY_INTERMEDIARY_REMOVE");
            return null;
        }
        AgenceCompagnieAssurance configuration = existing
                .orElseGet(() -> AgenceCompagnieAssurance.builder()
                        .agence(agenceRepository.findById(agenceId)
                                .orElseThrow(() -> new ResourceNotFoundException("Agence", agenceId)))
                        .compagnieAssurance(compagnie)
                        .build());
        configuration.setCodeIntermediaire(codeIntermediaire);
        configuration = agenceCompagnieAssuranceRepository.save(configuration);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(configuration),
                before == null ? ActivityAction.CREATED : ActivityAction.UPDATED,
                "Code intermediaire enregistre", "AGENCY_COMPANY_INTERMEDIARY_SAVE");
        return codeIntermediaire;
    }

    private String nextCompagnieAssuranceCode(String name) {
        String base = Normalizer.normalize(name == null ? "" : name.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (base.isBlank()) {
            base = "COMPAGNIE";
        }
        base = base.substring(0, Math.min(base.length(), 70));
        String candidate = base;
        int suffix = 2;
        while (compagnieAssuranceRepository.findByCodeIgnoreCase(candidate).isPresent()) {
            candidate = base + "_" + suffix++;
        }
        return candidate;
    }

    private String saveAssistanceCodeIntermediaire(CompagnieAssistance compagnie, String value) {
        Long agenceId = TenantContext.getCurrentAgence();
        String codeIntermediaire = blankToNull(value);
        var existing = agenceCompagnieAssistanceRepository
                .findByAgenceIdAndCompagnieAssistanceId(agenceId, compagnie.getId());
        var before = existing.map(CompanyCatalogueActivity::state).orElse(null);
        if (codeIntermediaire == null) {
            existing.ifPresent(agenceCompagnieAssistanceRepository::delete);
            if (before != null) catalogueActivity.record(before, null, ActivityAction.DELETED,
                    "Code intermediaire d'assistance retire", "AGENCY_ASSISTANCE_INTERMEDIARY_REMOVE");
            return null;
        }
        AgenceCompagnieAssistance configuration = existing.orElseGet(() -> AgenceCompagnieAssistance.builder()
                .agence(agenceRepository.findById(agenceId)
                        .orElseThrow(() -> new ResourceNotFoundException("Agence", agenceId)))
                .compagnieAssistance(compagnie)
                .build());
        configuration.setCodeIntermediaire(codeIntermediaire);
        configuration = agenceCompagnieAssistanceRepository.save(configuration);
        catalogueActivity.record(before, CompanyCatalogueActivity.state(configuration),
                before == null ? ActivityAction.CREATED : ActivityAction.UPDATED,
                "Code intermediaire d'assistance enregistre", "AGENCY_ASSISTANCE_INTERMEDIARY_SAVE");
        return codeIntermediaire;
    }

    private String nextCompagnieAssistanceCode(String name) {
        String base = Normalizer.normalize(name == null ? "" : name.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (base.isBlank()) base = "ASSISTANCE";
        base = base.substring(0, Math.min(base.length(), 70));
        String candidate = base;
        int suffix = 2;
        while (compagnieAssistanceRepository.findByCodeIgnoreCase(candidate).isPresent()) {
            candidate = base + "_" + suffix++;
        }
        return candidate;
    }

    private void validateCompagnieDossierPrefix(String value, Long currentCompanyId) {
        String prefix = normalizeDossierPrefix(value);
        if (prefix == null) {
            return;
        }
        compagnieAssuranceRepository.findByPrefixeDossierIgnoreCase(prefix)
                .filter(existing -> !existing.getId().equals(currentCompanyId))
                .ifPresent(existing -> {
                    throw new BadRequestException("Préfixe dossier deja utilise");
                });
    }

    private String normalizeDossierPrefix(String value) {
        String prefix = blankToNull(value);
        return prefix == null ? null : prefix.toUpperCase(Locale.ROOT);
    }

    private void applyGarantieRequest(Garantie garantie, UpsertGarantieRequest request) {
        TypeGarantie typeGarantie = request.getTypeGarantie() == null ? TypeGarantie.VEHICULE : request.getTypeGarantie();
        LinkedHashSet<ModeTarificationGarantie> modes = new LinkedHashSet<>(
                request.getModesAutorises() == null || request.getModesAutorises().isEmpty()
                        ? defaultModesFor(typeGarantie)
                        : request.getModesAutorises()
        );
        ModeTarificationGarantie modeParDefaut = request.getModeParDefaut() == null ? modes.iterator().next() : request.getModeParDefaut();
        if (!modes.contains(modeParDefaut)) {
            throw new BadRequestException("Le mode par defaut doit faire partie des modes autorises");
        }
        if (typeGarantie == TypeGarantie.PERSONNE && (modeParDefaut != ModeTarificationGarantie.PROTECTION || !modes.contains(ModeTarificationGarantie.PROTECTION))) {
            throw new BadRequestException("Une garantie personne doit utiliser le mode PROTECTION");
        }
        if (typeGarantie == TypeGarantie.VEHICULE && (modeParDefaut == ModeTarificationGarantie.PROTECTION || modes.contains(ModeTarificationGarantie.PROTECTION))) {
            throw new BadRequestException("Le mode PROTECTION est reserve aux garanties personne");
        }
        if (Boolean.TRUE.equals(request.getResponsabiliteCivile()) && Boolean.TRUE.equals(request.getDefenseRecours())) {
            throw new BadRequestException("Une garantie ne peut pas etre a la fois RC et defense et recours");
        }
        if (typeGarantie == TypeGarantie.PERSONNE
                && (Boolean.TRUE.equals(request.getResponsabiliteCivile())
                || Boolean.TRUE.equals(request.getDefenseRecours())
                || Boolean.TRUE.equals(request.getAvecFranchise())
                || Boolean.TRUE.equals(request.getAvecFranchiseMinimale())
                || Boolean.TRUE.equals(request.getSaisieManuelleAutorisee()))) {
            throw new BadRequestException("Les traitements vehicule, franchises et saisies de valeur ne sont pas autorises pour une garantie personne");
        }
        if (Boolean.TRUE.equals(request.getAvecFranchise()) && !modes.contains(ModeTarificationGarantie.TAUX)) {
            throw new BadRequestException("Le taux de franchise necessite le mode TAUX");
        }
        if (Boolean.TRUE.equals(request.getAvecFranchiseMinimale()) && !Boolean.TRUE.equals(request.getAvecFranchise())) {
            throw new BadRequestException("La franchise minimale necessite un taux de franchise");
        }
        if (Boolean.TRUE.equals(request.getSaisieManuelleAutorisee()) && !Boolean.TRUE.equals(request.getAvecCapital())) {
            throw new BadRequestException("La saisie manuelle necessite une valeur assuree");
        }
        LinkedHashSet<ModeTarificationGarantie> modesTarificationMultiple = new LinkedHashSet<>(
                request.getModesTarificationMultiple() == null ? Set.of() : request.getModesTarificationMultiple()
        );
        modesTarificationMultiple.removeIf(mode -> !modes.contains(mode));
        if (modesTarificationMultiple.size() > 1) {
            throw new BadRequestException("Un seul mode multiple est autorise");
        }
        if (Boolean.TRUE.equals(request.getTarificationMultiple()) && modesTarificationMultiple.isEmpty() && typeGarantie == TypeGarantie.VEHICULE) {
            modesTarificationMultiple.add(modeParDefaut);
        }

        CritereSelectionTarif critereSelectionTarif = request.getCritereSelectionTarif() == null
                ? CritereSelectionTarif.TAUX_PRIME
                : request.getCritereSelectionTarif();
        if (critereSelectionTarif == CritereSelectionTarif.TAUX_FRANCHISE
                && (typeGarantie != TypeGarantie.VEHICULE
                || !Boolean.TRUE.equals(request.getAvecFranchise())
                || !modes.contains(ModeTarificationGarantie.TAUX)
                || !modesTarificationMultiple.contains(ModeTarificationGarantie.TAUX))) {
            throw new BadRequestException("Le taux de franchise ne peut piloter qu'un selecteur multi-formules d'une garantie vehicule tarifee au taux avec franchise");
        }

        LinkedHashSet<SourceValeurGarantie> sources = new LinkedHashSet<>(
                request.getSourcesValeurAutorisees() == null ? Set.of() : request.getSourcesValeurAutorisees()
        );
        boolean saisieManuelleAutorisee = Boolean.TRUE.equals(request.getSaisieManuelleAutorisee());
        if (saisieManuelleAutorisee) {
            sources.add(SourceValeurGarantie.MANUEL);
        } else {
            sources.remove(SourceValeurGarantie.MANUEL);
        }
        SourceValeurGarantie sourceParDefaut = request.getSourceValeurParDefaut() == null ? SourceValeurGarantie.AUCUNE : request.getSourceValeurParDefaut();
        if (!saisieManuelleAutorisee && sourceParDefaut == SourceValeurGarantie.MANUEL) {
            sourceParDefaut = SourceValeurGarantie.AUCUNE;
        }
        if (sourceParDefaut != SourceValeurGarantie.AUCUNE && !sources.contains(sourceParDefaut)) {
            throw new BadRequestException("La source de valeur par defaut doit faire partie des sources autorisees");
        }

        Garantie garantieReferencePrime = resolveGarantieReferencePrime(garantie, request, typeGarantie, modes);

        garantie.setCode(request.getCode());
        garantie.setLibelle(request.getLibelle());
        garantie.setDescription(blankToNull(request.getDescription()));
        garantie.setBrancheAssurance(brancheAssuranceRepository.findById(request.getBrancheAssuranceId())
                .filter(branch -> Boolean.TRUE.equals(branch.getActif()))
                .orElseThrow(() -> new ResourceNotFoundException("BrancheAssurance", request.getBrancheAssuranceId())));
        GroupeExclusionGarantie groupeExclusion = request.getGroupeExclusionId() == null ? null :
                groupeExclusionGarantieRepository.findById(request.getGroupeExclusionId())
                        .orElseThrow(() -> new ResourceNotFoundException("GroupeExclusionGarantie", request.getGroupeExclusionId()));
        if (groupeExclusion != null && groupeExclusion.getTypeGarantie() != typeGarantie) {
            throw new BadRequestException("Le groupe d'exclusion ne correspond pas au type de garantie");
        }
        garantie.setGroupeExclusion(groupeExclusion);
        garantie.setTypeGarantie(typeGarantie);
        garantie.setObligatoire(Boolean.TRUE.equals(request.getObligatoire()));
        garantie.setResponsabiliteCivile(Boolean.TRUE.equals(request.getResponsabiliteCivile()));
        garantie.setDefenseRecours(Boolean.TRUE.equals(request.getDefenseRecours()));
        garantie.setRequiertValeurVenale(Boolean.TRUE.equals(request.getRequiertValeurVenale()));
        garantie.setRequiertValeurNeuf(Boolean.TRUE.equals(request.getRequiertValeurNeuf()));
        garantie.setRequiertValeurGlace(Boolean.TRUE.equals(request.getRequiertValeurGlace()));
        garantie.setAvecFranchise(Boolean.TRUE.equals(request.getAvecFranchise()));
        garantie.setAvecFranchiseMinimale(Boolean.TRUE.equals(request.getAvecFranchiseMinimale()));
        garantie.setAvecCapital(Boolean.TRUE.equals(request.getAvecCapital()));
        garantie.setTarificationMultiple(!modesTarificationMultiple.isEmpty());
        garantie.getModesTarificationMultiple().clear();
        garantie.getModesTarificationMultiple().addAll(modesTarificationMultiple);
        garantie.setModeParDefaut(modeParDefaut);
        garantie.setCritereSelectionTarif(critereSelectionTarif);
        garantie.getModesAutorises().clear();
        garantie.getModesAutorises().addAll(modes);
        garantie.setSourceValeurParDefaut(sourceParDefaut);
        garantie.getSourcesValeurAutorisees().clear();
        garantie.getSourcesValeurAutorisees().addAll(sources);
        garantie.setGarantieReferencePrime(garantieReferencePrime);
        garantie.setSaisieManuelleAutorisee(saisieManuelleAutorisee);
        garantie.setVerrouillee(Boolean.TRUE.equals(request.getVerrouillee()));
        garantie.setOrdreAffichage(request.getOrdreAffichage());
        garantie.setActif(request.getActif() == null ? true : request.getActif());
    }

    private Set<ModeTarificationGarantie> defaultModesFor(TypeGarantie typeGarantie) {
        return typeGarantie == TypeGarantie.PERSONNE
                ? Set.of(ModeTarificationGarantie.PROTECTION)
                : Set.of(ModeTarificationGarantie.TAUX);
    }

    private Map<String, Object> toGarantieResponse(Garantie garantie) {
        return option(garantie.getId(), garantie.getCode(), garantie.getLibelle())
                .putValue("description", garantie.getDescription())
                .putValue("brancheAssuranceId", garantie.getBrancheAssurance() != null ? garantie.getBrancheAssurance().getId() : null)
                .putValue("brancheCode", garantie.getBrancheAssurance() != null ? garantie.getBrancheAssurance().getCode() : null)
                .putValue("brancheLibelle", garantie.getBrancheAssurance() != null ? garantie.getBrancheAssurance().getLibelle() : null)
                .putValue("groupeExclusionId", garantie.getGroupeExclusion() != null ? garantie.getGroupeExclusion().getId() : null)
                .putValue("groupeExclusionCode", garantie.getGroupeExclusion() != null ? garantie.getGroupeExclusion().getCode() : null)
                .putValue("groupeExclusionLibelle", garantie.getGroupeExclusion() != null ? garantie.getGroupeExclusion().getLibelle() : null)
                .putValue("groupeExclusionActif", garantie.getGroupeExclusion() != null ? garantie.getGroupeExclusion().getActif() : null)
                .putValue("typeGarantie", garantie.getTypeGarantie())
                .putValue("obligatoire", garantie.getObligatoire())
                .putValue("responsabiliteCivile", garantie.getResponsabiliteCivile())
                .putValue("defenseRecours", garantie.getDefenseRecours())
                .putValue("requiertValeurVenale", garantie.getRequiertValeurVenale())
                .putValue("requiertValeurNeuf", garantie.getRequiertValeurNeuf())
                .putValue("requiertValeurGlace", garantie.getRequiertValeurGlace())
                .putValue("avecFranchise", garantie.getAvecFranchise())
                .putValue("avecFranchiseMinimale", garantie.getAvecFranchiseMinimale())
                .putValue("avecCapital", garantie.getAvecCapital())
                .putValue("tarificationMultiple", garantie.getTarificationMultiple())
                .putValue("modesTarificationMultiple", new LinkedHashSet<>(garantie.getModesTarificationMultiple()))
                .putValue("modeParDefaut", garantie.getModeParDefaut())
                .putValue("critereSelectionTarif", garantie.getCritereSelectionTarif())
                .putValue("modesAutorises", new LinkedHashSet<>(garantie.getModesAutorises()))
                .putValue("sourceValeurParDefaut", garantie.getSourceValeurParDefaut())
                .putValue("sourcesValeurAutorisees", new LinkedHashSet<>(garantie.getSourcesValeurAutorisees()))
                .putValue("garantieReferencePrimeId", garantie.getGarantieReferencePrime() != null ? garantie.getGarantieReferencePrime().getId() : null)
                .putValue("garantieReferencePrimeCode", garantie.getGarantieReferencePrime() != null ? garantie.getGarantieReferencePrime().getCode() : null)
                .putValue("garantieReferencePrimeLibelle", garantie.getGarantieReferencePrime() != null ? garantie.getGarantieReferencePrime().getLibelle() : null)
                .putValue("saisieManuelleAutorisee", garantie.getSaisieManuelleAutorisee())
                .putValue("verrouillee", garantie.getVerrouillee())
                .putValue("compagniesSansProrataIds", compagnieGarantieRepository.findByGarantieId(garantie.getId()).stream()
                        .filter(configuration -> Boolean.FALSE.equals(configuration.getProrataApplicable()))
                        .map(configuration -> configuration.getCompagnieAssurance().getId())
                        .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new)))
                .putValue("ordreAffichage", garantie.getOrdreAffichage())
                .putValue("actif", garantie.getActif())
                .map();
    }

    private Garantie resolveGarantieReferencePrime(
            Garantie garantie,
            UpsertGarantieRequest request,
            TypeGarantie typeGarantie,
            Set<ModeTarificationGarantie> modes
    ) {
        if (request.getGarantieReferencePrimeId() == null) {
            return null;
        }
        if (typeGarantie != TypeGarantie.VEHICULE || !modes.contains(ModeTarificationGarantie.TAUX)) {
            throw new BadRequestException("Une prime de garantie de reference necessite une garantie vehicule tarifee au taux");
        }
        if (Boolean.TRUE.equals(request.getResponsabiliteCivile())) {
            throw new BadRequestException("La responsabilite civile ne peut pas dependre de la prime d'une autre garantie");
        }
        if (!Boolean.TRUE.equals(request.getAvecCapital()) || !Boolean.TRUE.equals(request.getSaisieManuelleAutorisee())) {
            throw new BadRequestException("Une garantie basee sur une autre prime exige la saisie de son propre capital");
        }

        Garantie reference = garantieRepository.findById(request.getGarantieReferencePrimeId())
                .filter(candidate -> Boolean.TRUE.equals(candidate.getActif()))
                .orElseThrow(() -> new ResourceNotFoundException("Garantie", request.getGarantieReferencePrimeId()));
        if (reference.getTypeGarantie() != TypeGarantie.VEHICULE) {
            throw new BadRequestException("La garantie de reference doit etre une garantie vehicule");
        }
        if (reference.getBrancheAssurance() == null
                || !Objects.equals(reference.getBrancheAssurance().getId(), request.getBrancheAssuranceId())) {
            throw new BadRequestException("La garantie de reference doit appartenir a la meme branche");
        }
        if (garantie.getId() != null && garantie.getId().equals(reference.getId())) {
            throw new BadRequestException("Une garantie ne peut pas utiliser sa propre prime comme reference");
        }

        Set<Long> visited = new HashSet<>();
        Garantie cursor = reference;
        while (cursor != null) {
            if (cursor.getId() != null && !visited.add(cursor.getId())) {
                throw new BadRequestException("Une dependance circulaire existe entre les garanties de reference");
            }
            if (garantie.getId() != null && garantie.getId().equals(cursor.getId())) {
                throw new BadRequestException("La garantie de reference creerait une dependance circulaire");
            }
            cursor = cursor.getGarantieReferencePrime();
        }
        return reference;
    }

    private void applyCompagnieProrataRequest(Garantie garantie, Set<Long> compagniesSansProrataIds) {
        if (compagniesSansProrataIds == null) {
            return;
        }
        Set<Long> disabledIds = new HashSet<>(compagniesSansProrataIds);
        Map<Long, CompagnieGarantie> configurations = compagnieGarantieRepository.findByGarantieId(garantie.getId()).stream()
                .collect(java.util.stream.Collectors.toMap(configuration -> configuration.getCompagnieAssurance().getId(), configuration -> configuration));
        for (Long compagnieId : disabledIds) {
            CompagnieAssurance compagnie = compagnieAssuranceRepository.findById(compagnieId)
                    .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", compagnieId));
            configurations.computeIfAbsent(compagnieId, ignored -> CompagnieGarantie.builder()
                    .compagnieAssurance(compagnie)
                    .garantie(garantie)
                    .build());
        }
        configurations.forEach((compagnieId, configuration) -> {
            configuration.setProrataApplicable(!disabledIds.contains(compagnieId));
            compagnieGarantieRepository.save(configuration);
        });
    }

    private void applyGroupeExclusionGarantieRequest(GroupeExclusionGarantie groupe, UpsertGroupeExclusionGarantieRequest request) {
        groupe.setCode(request.getCode());
        groupe.setLibelle(request.getLibelle());
        groupe.setTypeGarantie(request.getTypeGarantie() == null ? TypeGarantie.VEHICULE : request.getTypeGarantie());
        groupe.setActif(request.getActif() == null ? true : request.getActif());
    }

    private Map<String, Object> toGroupeExclusionGarantieResponse(GroupeExclusionGarantie groupe) {
        return option(groupe.getId(), groupe.getCode(), groupe.getLibelle())
                .putValue("typeGarantie", groupe.getTypeGarantie())
                .putValue("actif", groupe.getActif())
                .map();
    }

    private void applyUsageRequest(Usage usage, UpsertUsageRequest request) {
        GroupeUsageAttestation groupe = request.getGroupeUsageAttestationId() == null ? null :
                groupeUsageAttestationRepository.findById(request.getGroupeUsageAttestationId())
                        .orElseThrow(() -> new ResourceNotFoundException("GroupeUsageAttestation", request.getGroupeUsageAttestationId()));
        usage.setCode(request.getCode());
        usage.setLibelle(request.getLibelle());
        usage.setCriteria(request.getCriteria());
        if (request.getFermeUniquement() != null) {
            usage.setFermeUniquement(request.getFermeUniquement());
        }
        if (request.getPeriodesAutorisees() != null) {
            usage.getPeriodesAutorisees().clear();
            usage.getPeriodesAutorisees().addAll(request.getPeriodesAutorisees());
        }
        usage.setGroupeUsageAttestation(groupe);
        usage.setConsommeAttestation(request.getConsommeAttestation() == null ? true : request.getConsommeAttestation());
        usage.setByCarburant(Boolean.TRUE.equals(request.getByCarburant()));
        usage.setByPuissanceFiscale(Boolean.TRUE.equals(request.getByPuissanceFiscale()));
        usage.setBySousClasse(Boolean.TRUE.equals(request.getBySousClasse()));
        usage.setByPtc(Boolean.TRUE.equals(request.getByPtc()));
        usage.setByPrime(Boolean.TRUE.equals(request.getByPrime()));
        usage.setByCategorieTransport(Boolean.TRUE.equals(request.getByCategorieTransport()));
        usage.setGarantiesPersonne(Boolean.TRUE.equals(request.getGarantiesPersonne()));
        if (request.getTauxExtensionRemorque() != null) {
            usage.setTauxExtensionRemorque(request.getTauxExtensionRemorque());
        }
        usage.setActif(request.getActif() == null ? true : request.getActif());
    }

    private Map<String, Object> toUsageResponse(Usage usage) {
        return option(usage.getId(), usage.getCode(), usage.getLibelle())
                .putValue("fermeUniquement", usage.getFermeUniquement())
                .putValue("periodesAutorisees", usage.getPeriodesAutorisees().stream().sorted().toList())
                .putValue("criteria", usage.getCriteria())
                .putValue("byCarburant", usage.getByCarburant())
                .putValue("byPuissanceFiscale", usage.getByPuissanceFiscale())
                .putValue("bySousClasse", usage.getBySousClasse())
                .putValue("byPtc", usage.getByPtc())
                .putValue("byPrime", usage.getByPrime())
                .putValue("byCategorieTransport", usage.getByCategorieTransport())
                .putValue("garantiesPersonne", Boolean.TRUE.equals(usage.getGarantiesPersonne()))
                .putValue("tauxExtensionRemorque", usage.getTauxExtensionRemorque())
                .putValue("consommeAttestation", usage.getConsommeAttestation())
                .putValue("groupeUsageAttestationId", usage.getGroupeUsageAttestation() != null ? usage.getGroupeUsageAttestation().getId() : null)
                .putValue("groupeUsageAttestationCode", usage.getGroupeUsageAttestation() != null ? usage.getGroupeUsageAttestation().getCode() : null)
                .putValue("actif", usage.getActif())
                .map();
    }

    private void applyGroupeUsageAttestationRequest(GroupeUsageAttestation groupe, UpsertGroupeUsageAttestationRequest request) {
        String couleur = blankToNull(request.getCouleur());
        if (couleur != null && !couleur.matches("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")) {
            throw new BadRequestException("Couleur invalide");
        }
        Set<CompagnieAssurance> restrictions = new LinkedHashSet<>();
        if (request.getCompagnieRestrictionIds() != null) {
            for (Long compagnieId : request.getCompagnieRestrictionIds()) {
                if (compagnieId != null) {
                    restrictions.add(compagnieAssuranceRepository.findById(compagnieId)
                            .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", compagnieId)));
                }
            }
        }
        groupe.setCode(request.getCode());
        groupe.setLibelle(request.getLibelle());
        groupe.setCouleur(couleur);
        groupe.getCompagniesRestreintes().clear();
        groupe.getCompagniesRestreintes().addAll(restrictions);
        groupe.setVisibleStock(request.getVisibleStock() == null ? true : request.getVisibleStock());
        groupe.setActif(request.getActif() == null ? true : request.getActif());
    }

    private Map<String, Object> toGroupeUsageAttestationResponse(GroupeUsageAttestation groupe) {
        List<CompagnieAssurance> restrictions = groupe.getCompagniesRestreintes().stream()
                .sorted(Comparator.comparing(CompagnieAssurance::getOrdreAffichage, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(CompagnieAssurance::getNom, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
        return option(groupe.getId(), groupe.getCode(), groupe.getLibelle())
                .putValue("couleur", groupe.getCouleur())
                .putValue("compagnieRestrictionIds", restrictions.stream().map(CompagnieAssurance::getId).toList())
                .putValue("compagnieRestrictionCodes", restrictions.stream().map(CompagnieAssurance::getCode).toList())
                .putValue("compagnieRestrictionLibelles", restrictions.stream().map(CompagnieAssurance::getNom).toList())
                .putValue("visibleStock", groupe.getVisibleStock())
                .putValue("actif", groupe.getActif())
                .map();
    }

    private Usage lockUsageForTariff(Long usageId) {
        return usageRepository.findForTariffUpdate(usageId)
                .orElseThrow(() -> new ResourceNotFoundException("Usage", usageId));
    }

    private void applyTarifUsageRequest(TarifUsage tarif, UpsertTarifUsageRequest request, Usage usage) {
        CategorieTransport categorieTransport = request.getCategorieTransportId() == null ? null :
                categorieTransportRepository.findById(request.getCategorieTransportId())
                        .orElseThrow(() -> new ResourceNotFoundException("CategorieTransport", request.getCategorieTransportId()));
        SousClasse sousClasse = resolveSousClasse(request.getSousClasseId());
        if (Boolean.TRUE.equals(usage.getBySousClasse()) && sousClasse == null) {
            throw new BadRequestException("Sous-classe obligatoire pour cet usage");
        }
        if (!Boolean.TRUE.equals(usage.getBySousClasse())) {
            sousClasse = null;
        }
        Set<Carburant> carburants = resolveTarifUsageCarburants(request);
        if (Boolean.TRUE.equals(usage.getByCarburant()) && carburants.isEmpty()) {
            throw new BadRequestException("Au moins un carburant est obligatoire pour cet usage");
        }
        if (!Boolean.TRUE.equals(usage.getByCarburant())) {
            carburants = Set.of();
        }
        BigDecimal pfMin = Boolean.TRUE.equals(usage.getByPuissanceFiscale()) ? request.getPuissanceFiscaleMin() : null;
        BigDecimal pfMax = Boolean.TRUE.equals(usage.getByPuissanceFiscale()) ? request.getPuissanceFiscaleMax() : null;
        boolean active = !Boolean.FALSE.equals(request.getActif());
        List<TarifUsage> otherTariffs = active
                ? tarifUsageRepository.findByUsage_IdAndActifTrue(usage.getId()).stream()
                        .filter(other -> !Objects.equals(other.getId(), tarif.getId())).toList()
                : List.of();
        validateUsageTariffRange("Puissance fiscale", pfMin, pfMax);
        if (Boolean.TRUE.equals(usage.getByPrime())) {
            validateUsageTariffRange("Nombre de places", request.getNombrePlacesMin(), request.getNombrePlacesMax());
        }
        if (Boolean.TRUE.equals(usage.getByPtc())) {
            validateUsageTariffRange("PTC", request.getPtcMin(), request.getPtcMax());
        }
        tarif.setUsage(usage);
        tarif.setCategorieTransport(categorieTransport);
        tarif.setPuissanceFiscaleMin(pfMin);
        tarif.setPuissanceFiscaleMax(pfMax);
        tarif.setNombrePlacesMin(request.getNombrePlacesMin());
        tarif.setNombrePlacesMax(request.getNombrePlacesMax());
        tarif.setPtcMin(request.getPtcMin());
        tarif.setPtcMax(request.getPtcMax());
        tarif.setSousClasse(sousClasse);
        tarif.getCarburants().clear();
        tarif.getCarburants().addAll(carburants);
        tarif.setPrimeNette(request.getPrimeNette());
        tarif.setPrimeParPlace(request.getPrimeNette() == null ? null : request.getPrimeParPlace());
        applyCompanyUsageRates(tarif, request.getTarifsCompagnies());
        if (tarif.getPrimeNette() == null && tarif.getTarifsCompagnies().isEmpty()) {
            throw new BadRequestException("Saisissez un tarif pour toutes les compagnies ou pour une compagnie.");
        }
        for (TarifUsage other : otherTariffs) {
            if (UsageTariffOverlap.sameCriteria(tarif, other)) {
                throw new BadRequestException("Un tarif actif existe déjà pour ces critères. Modifiez ses tarifs par compagnie.");
            }
            if (UsageTariffOverlap.conflicts(tarif, other)) {
                throw new BadRequestException("Les critères se chevauchent avec le tarif actif n° " + other.getId()
                        + " pour une même compagnie et période.");
            }
        }
        tarif.setActif(active);
    }

    private void validateUsageTariffRange(String field, BigDecimal min, BigDecimal max) {
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0)
                || (min != null && max != null && min.compareTo(max) > 0)) {
            throw new BadRequestException(field + " : renseignez des bornes positives ou nulles, avec un minimum inférieur ou égal au maximum.");
        }
    }

    private void applyCompanyUsageRates(TarifUsage tarif, List<UpsertTarifUsageRequest.TarifCompagnie> rates) {
        if (rates == null) {
            return;
        }
        record Key(Long compagnieId, LocalDate debut) {}
        Map<Key, TarifUsageCompagnie> existing = new LinkedHashMap<>();
        tarif.getTarifsCompagnies().forEach(row -> existing.put(new Key(row.getCompagnie().getId(), row.getDateDebut()), row));
        Map<Long, List<UpsertTarifUsageRequest.TarifCompagnie>> periods = new LinkedHashMap<>();
        for (var rate : rates) {
            if (rate.dateFin() != null && rate.dateFin().isBefore(rate.dateDebut())) {
                throw new BadRequestException("La fin du tarif compagnie doit suivre son début.");
            }
            for (Long companyId : rate.compagnieIds()) {
                var companyRates = periods.computeIfAbsent(companyId, ignored -> new ArrayList<>());
                if (companyRates.stream().anyMatch(previous ->
                        (rate.dateFin() == null || !previous.dateDebut().isAfter(rate.dateFin()))
                        && (previous.dateFin() == null || !rate.dateDebut().isAfter(previous.dateFin())))) {
                    throw new BadRequestException("Deux tarifs se chevauchent pour la même compagnie.");
                }
                companyRates.add(rate);
            }
        }
        for (var entry : periods.entrySet()) {
            var company = compagnieAssuranceRepository.findById(entry.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssurance", entry.getKey()));
            for (var rate : entry.getValue()) {
                var row = existing.remove(new Key(company.getId(), rate.dateDebut()));
                if (row == null) {
                    row = new TarifUsageCompagnie();
                    row.setTarifUsage(tarif);
                    row.setCompagnie(company);
                    row.setDateDebut(rate.dateDebut());
                    tarif.getTarifsCompagnies().add(row);
                }
                row.setDateFin(rate.dateFin());
                row.setPrimeNette(rate.primeNette());
                row.setPrimeParPlace(rate.primeParPlace());
            }
        }
        tarif.getTarifsCompagnies().removeAll(existing.values());
    }

    private Map<String, Object> toTarifUsageResponse(TarifUsage tarif) {
        return toTarifUsageResponse(tarif, new TarifUsageAjustementService.ResolvedPremium(tarif.getPrimeNette(), null, null), null);
    }

    private Map<String, Object> toTarifUsageResponse(
            TarifUsage tarif, TarifUsageAjustementService.ResolvedPremium premium, TarifUsageCompagnie scopedRate) {
        Usage usage = tarif.getUsage();
        CategorieTransport categorieTransport = tarif.getCategorieTransport();
        List<Carburant> carburants = tarif.getCarburants().stream()
                .sorted(Comparator.comparing(Carburant::getLibelle, String.CASE_INSENSITIVE_ORDER))
                .toList();
        SousClasse sousClasse = tarif.getSousClasse();
        return option(tarif.getId(), usage != null ? usage.getCode() : null, usage != null ? usage.getLibelle() : "Tarif usage")
                .putValue("usageId", usage != null ? usage.getId() : null)
                .putValue("usageCode", usage != null ? usage.getCode() : null)
                .putValue("usageLibelle", usage != null ? usage.getLibelle() : null)
                .putValue("byCarburant", usage != null ? usage.getByCarburant() : null)
                .putValue("byPuissanceFiscale", usage != null ? usage.getByPuissanceFiscale() : null)
                .putValue("bySousClasse", usage != null ? usage.getBySousClasse() : null)
                .putValue("byPtc", usage != null ? usage.getByPtc() : null)
                .putValue("byPrime", usage != null ? usage.getByPrime() : null)
                .putValue("byCategorieTransport", usage != null ? usage.getByCategorieTransport() : null)
                .putValue("categorieTransportId", categorieTransport != null ? categorieTransport.getId() : null)
                .putValue("categorieTransportLibelle", categorieTransport != null ? categorieTransport.getLibelle() : null)
                .putValue("puissanceFiscaleMin", tarif.getPuissanceFiscaleMin())
                .putValue("puissanceFiscaleMax", tarif.getPuissanceFiscaleMax())
                .putValue("nombrePlacesMin", tarif.getNombrePlacesMin())
                .putValue("nombrePlacesMax", tarif.getNombrePlacesMax())
                .putValue("ptcMin", tarif.getPtcMin())
                .putValue("ptcMax", tarif.getPtcMax())
                .putValue("sousClasseId", sousClasse != null ? sousClasse.getId() : null)
                .putValue("sousClasseCode", sousClasse != null ? sousClasse.getCode() : null)
                .putValue("sousClasseLibelle", sousClasse != null ? sousClasse.getLibelle() : null)
                .putValue("carburantIds", carburants.stream().map(Carburant::getId).toList())
                .putValue("carburantCodes", carburants.stream().map(Carburant::getCode).toList())
                .putValue("carburantLibelles", carburants.stream().map(Carburant::getLibelle).toList())
                .putValue("carburant", carburants.stream()
                        .map(Carburant::getLibelle)
                        .collect(java.util.stream.Collectors.joining(", ")))
                .putValue("primeNetteInitiale", tarif.getPrimeNette())
                .putValue("primeNette", premium.amount())
                .putValue("ajustementApplique", premium.adjustment())
                .putValue("primeParPlace", tarif.getPrimeParPlace())
                .putValue("primeNetteRetenue", scopedRate == null ? tarif.getPrimeNette() : scopedRate.getPrimeNette())
                .putValue("primeParPlaceRetenue", scopedRate == null ? tarif.getPrimeParPlace() : scopedRate.getPrimeParPlace())
                .putValue("tarifCompagnieApplique", scopedRate != null)
                .putValue("tarifsCompagnies", tarif.getTarifsCompagnies().stream()
                        .sorted(Comparator.comparing(TarifUsageCompagnie::getDateDebut)
                                .thenComparing(row -> row.getCompagnie().getId()))
                        .map(row -> option(row.getId(), null, row.getCompagnie().getNom())
                                .putValue("compagnieAssuranceId", row.getCompagnie().getId())
                                .putValue("compagnieAssuranceNom", row.getCompagnie().getNom())
                                .putValue("dateDebut", row.getDateDebut())
                                .putValue("dateFin", row.getDateFin())
                                .putValue("primeNette", row.getPrimeNette())
                                .putValue("primeParPlace", row.getPrimeParPlace())
                                .map()).toList())
                .putValue("actif", tarif.getActif())
                .map();
    }

    private Set<Carburant> resolveTarifUsageCarburants(UpsertTarifUsageRequest request) {
        Set<Long> ids = request.getCarburantIds() == null
                ? Set.of()
                : request.getCarburantIds().stream()
                        .filter(Objects::nonNull)
                        .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        if (ids.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<Carburant> carburants = carburantRepository.findAllById(ids);
        if (carburants.size() != ids.size()) {
            throw new BadRequestException("Un ou plusieurs carburants sont inconnus");
        }
        return carburants.stream()
                .sorted(Comparator.comparing(Carburant::getLibelle, String.CASE_INSENSITIVE_ORDER))
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    private boolean amountsDiffer(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left != right;
        }
        return left.compareTo(right) != 0;
    }

    private void applyLigneRequest(LigneGrilleTarifaire ligne, UpsertLigneGrilleTarifaireRequest request) {
        Garantie garantie = garantieRepository.findById(request.getGarantieId())
                .orElseThrow(() -> new ResourceNotFoundException("Garantie", request.getGarantieId()));
        if (garantie.getTypeGarantie() == TypeGarantie.PERSONNE) {
            throw new BadRequestException("Les garanties personne doivent etre configurees dans les formules personne");
        }
        Usage usage = request.getUsageId() == null ? null :
                usageRepository.findById(request.getUsageId())
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", request.getUsageId()));
        CategorieTransport categorieTransport = request.getCategorieTransportId() == null ? null :
                categorieTransportRepository.findById(request.getCategorieTransportId())
                        .orElseThrow(() -> new ResourceNotFoundException("CategorieTransport", request.getCategorieTransportId()));
        ligne.setGarantie(garantie);
        ligne.setUsage(usage);
        ligne.setCategorieTransport(categorieTransport);
        ligne.setPuissanceFiscaleMin(request.getPuissanceFiscaleMin());
        ligne.setPuissanceFiscaleMax(request.getPuissanceFiscaleMax());
        ligne.setNombrePlacesMin(request.getNombrePlacesMin());
        ligne.setNombrePlacesMax(request.getNombrePlacesMax());
        ligne.setPtcMin(request.getPtcMin());
        ligne.setPtcMax(request.getPtcMax());
        ligne.setSousClasse(null);
        ligne.setCarburant(request.getCarburant());
        ligne.setTaux(request.getTaux());
        ligne.setTauxFranchise(request.getTauxFranchise());
        ligne.setFranchiseMinimale(request.getFranchiseMinimale());
        ligne.setPrime(request.getPrime());
        ligne.setCapital(request.getCapital());
        ligne.setLibelleOption(request.getLibelleOption());
        ligne.setOrdreAffichage(request.getOrdreAffichage());
        ligne.setModeTarification(request.getModeTarification());
        ligne.setActif(request.getActif() == null ? true : request.getActif());
    }

    private void applyFormulePersonneRequest(FormuleGarantiePersonne formule, UpsertFormuleGarantiePersonneRequest request) {
        Garantie garantie = garantieRepository.findById(request.getGarantieId())
                .orElseThrow(() -> new ResourceNotFoundException("Garantie", request.getGarantieId()));
        if (garantie.getTypeGarantie() != TypeGarantie.PERSONNE) {
            throw new BadRequestException("La garantie doit etre de type personne");
        }
        Usage usage = request.getUsageId() == null ? null :
                usageRepository.findById(request.getUsageId())
                        .orElseThrow(() -> new ResourceNotFoundException("Usage", request.getUsageId()));
        if (usage != null && !usageAllowsGarantiesPersonne(usage)) {
            throw new BadRequestException("Cet usage n'autorise pas les garanties personne");
        }
        formule.setGarantie(garantie);
        formule.setUsage(usage);
        formule.setFormule(request.getFormule() == null || request.getFormule().isBlank() ? garantie.getCode() : request.getFormule());
        formule.setMontantDeces(request.getMontantDeces());
        formule.setMontantInvalidite(request.getMontantInvalidite());
        formule.setMontantFraisMedicaux(request.getMontantFraisMedicaux());
        formule.setMontantFraisHospitalisation(request.getMontantFraisHospitalisation());
        formule.setMontantFraisFuneraires(request.getMontantFraisFuneraires());
        formule.setMontantFraisChirurgie(request.getMontantFraisChirurgie());
        formule.setPrimeNette(request.getPrimeNette());
        formule.setAccessoire(request.getAccessoire());
        formule.setOrdreAffichage(request.getOrdreAffichage());
        formule.setActif(request.getActif() == null ? true : request.getActif());
    }

    private void applyCompagnieAssistanceRequest(CompagnieAssistance compagnie, UpsertCompagnieAssistanceRequest request) {
        compagnie.setNom(request.getNom().trim());
        compagnie.setNomAbrege(blankToNull(request.getNomAbrege()));
        compagnie.setEmail(blankToNull(request.getEmail()));
        compagnie.setTelephone(blankToNull(request.getTelephone()));
        compagnie.setActif(request.getActif() == null ? true : request.getActif());
    }

    private void applyProduitAssistanceRequest(ProduitAssistance produit, UpsertProduitAssistanceRequest request) {
        CompagnieAssistance compagnie = compagnieAssistanceRepository.findById(request.getCompagnieAssistanceId())
                .orElseThrow(() -> new ResourceNotFoundException("CompagnieAssistance", request.getCompagnieAssistanceId()));
        boolean voyage = "Assistance Voyage".equalsIgnoreCase(request.getType());
        CategorieClient categorieClient = voyage || request.getCategorieClientId() == null ? null :
                categorieClientRepository.findByIdWithUsages(request.getCategorieClientId())
                        .orElseThrow(() -> new ResourceNotFoundException("CategorieClient", request.getCategorieClientId()));

        Set<Usage> usages = new LinkedHashSet<>();
        if (!voyage && request.getUsageIds() != null && !request.getUsageIds().isEmpty()) {
            List<Usage> foundUsages = usageRepository.findAllById(request.getUsageIds());
            if (foundUsages.size() != request.getUsageIds().size()) {
                throw new ResourceNotFoundException("Usage", request.getUsageIds());
            }
            if (categorieClient != null && categorieClient.getUsages() != null && !categorieClient.getUsages().isEmpty()) {
                Set<Long> allowedUsageIds = categorieClient.getUsages().stream()
                        .map(Usage::getId)
                        .collect(java.util.stream.Collectors.toSet());
                boolean incompatibleUsage = foundUsages.stream()
                        .map(Usage::getId)
                        .anyMatch(usageId -> !allowedUsageIds.contains(usageId));
                if (incompatibleUsage) {
                    throw new BadRequestException("Les usages selectionnes ne correspondent pas a la categorie client");
                }
            }
            usages.addAll(foundUsages.stream()
                    .sorted(Comparator.comparing(Usage::getCode, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                    .toList());
        }

        produit.setCompagnieAssistance(compagnie);
        produit.setCategorieClient(categorieClient);
        produit.setLibelle(request.getLibelle().trim());
        produit.setType(blankToNull(request.getType()));
        produit.setPrestations(richTextSanitizer.sanitize(request.getPrestations()));
        if (produit.getUsages() == null) {
            produit.setUsages(new LinkedHashSet<>());
        }
        produit.getUsages().clear();
        produit.getUsages().addAll(usages);
        produit.setActif(request.getActif() == null ? true : request.getActif());
    }

    private void applyCategorieClientRequest(CategorieClient categorie, UpsertCategorieClientRequest request) {
        List<Usage> usages = request.getUsageIds() == null || request.getUsageIds().isEmpty()
                ? List.of()
                : usageRepository.findAllById(request.getUsageIds());
        if (request.getUsageIds() != null && usages.size() != request.getUsageIds().size()) {
            throw new ResourceNotFoundException("Usage", request.getUsageIds());
        }
        GroupeUsageAttestation groupeUsageAttestation = request.getGroupeUsageAttestationId() == null
                ? null
                : groupeUsageAttestationRepository.findById(request.getGroupeUsageAttestationId())
                        .filter(groupe -> Boolean.TRUE.equals(groupe.getActif()) && Boolean.TRUE.equals(groupe.getVisibleStock()))
                        .orElseThrow(() -> new BadRequestException("Groupe de stock d'attestations inactif ou inconnu"));
        categorie.setCode(request.getCode().trim().toUpperCase());
        categorie.setLibelle(request.getLibelle().trim());
        categorie.setGroupeUsageAttestation(groupeUsageAttestation);
        if (categorie.getUsages() == null) {
            categorie.setUsages(new HashSet<>());
        }
        categorie.getUsages().clear();
        categorie.getUsages().addAll(usages);
        categorie.setActif(request.getActif() == null ? true : request.getActif());
    }

    private void applyTarifProduitAssistanceRequest(
            TarifProduitAssistance tarif,
            ProduitAssistance produit,
            UpsertTarifProduitAssistanceRequest request
    ) {
        if (request.getDateFin() != null && request.getDateFin().isBefore(request.getDateDebut())) {
            throw new BadRequestException("La date fin doit etre superieure ou egale a la date debut");
        }
        if (request.getMontantHt().compareTo(BigDecimal.ZERO) < 0 || request.getMontantTtc().compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Les montants d'assistance doivent etre positifs");
        }
        if (request.getMontantTtc().compareTo(request.getMontantHt()) < 0) {
            throw new BadRequestException("Le montant TTC ne peut pas etre inferieur au montant net");
        }
        if (request.getAgeMin() != null && request.getAgeMin() < 0
                || request.getAgeMax() != null && request.getAgeMax() < 0
                || request.getAgeMin() != null && request.getAgeMax() != null
                && request.getAgeMin() > request.getAgeMax()) {
            throw new BadRequestException("La tranche d'age est invalide");
        }
        if ("Assistance Voyage".equalsIgnoreCase(produit.getType())
                && request.getDureeMois() != 6
                && request.getDureeMois() != 12) {
            throw new BadRequestException("La base tarifaire doit etre 6 mois ou annuelle");
        }
        if ("Assistance Automobile".equalsIgnoreCase(produit.getType())
                && (request.getAgeMin() != null || request.getAgeMax() != null)) {
            throw new BadRequestException("Une tranche d'age ne s'applique pas a l'assistance automobile");
        }
        validateTarifOverlap(tarif, produit, request);
        tarif.setProduitAssistance(produit);
        tarif.setDateDebut(request.getDateDebut());
        tarif.setDateFin(request.getDateFin());
        tarif.setAgeMin(request.getAgeMin());
        tarif.setAgeMax(request.getAgeMax());
        tarif.setDureeMois(request.getDureeMois());
        tarif.setMontantHt(request.getMontantHt());
        tarif.setMontantTtc(request.getMontantTtc());
        tarif.setActif(request.getActif() == null ? true : request.getActif());
    }

    private void applyCodePromoAssistanceRequest(
            CodePromoAssistance promo,
            ProduitAssistance produit,
            UpsertCodePromoAssistanceRequest request
    ) {
        if (!"Assistance Voyage".equalsIgnoreCase(produit.getType())) {
            throw new BadRequestException("Les codes promo sont reserves aux produits Assistance Voyage");
        }
        if (request.getDateFin() != null && request.getDateFin().isBefore(request.getDateDebut())) {
            throw new BadRequestException("La date fin doit etre superieure ou egale a la date debut");
        }
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        boolean overlap = codePromoAssistanceRepository
                .findByProduitAssistanceOrderByDateDebutDescCreatedAtDesc(produit)
                .stream()
                .filter(existing -> !Objects.equals(existing.getId(), promo.getId()))
                .filter(existing -> Boolean.TRUE.equals(existing.getActif()))
                .filter(existing -> existing.getCode().equalsIgnoreCase(code))
                .anyMatch(existing -> dateRangesOverlap(
                        request.getDateDebut(), request.getDateFin(), existing.getDateDebut(), existing.getDateFin()
                ));
        if (overlap && !Boolean.FALSE.equals(request.getActif())) {
            throw new BadRequestException("Ce code promo existe deja sur une periode qui se chevauche");
        }
        promo.setProduitAssistance(produit);
        promo.setCode(code);
        promo.setTauxReduction(request.getTauxReduction());
        promo.setDateDebut(request.getDateDebut());
        promo.setDateFin(request.getDateFin());
        promo.setActif(request.getActif() == null ? true : request.getActif());
    }

    private void validateTarifOverlap(
            TarifProduitAssistance tarif,
            ProduitAssistance produit,
            UpsertTarifProduitAssistanceRequest request
    ) {
        boolean overlap = tarifProduitAssistanceRepository
                .findByProduitAssistanceOrderByDateDebutDescCreatedAtDesc(produit)
                .stream()
                .filter(existing -> !Objects.equals(existing.getId(), tarif.getId()))
                .filter(existing -> Boolean.TRUE.equals(existing.getActif()))
                .filter(existing -> Objects.equals(existing.getDureeMois(), request.getDureeMois()))
                .filter(existing -> dateRangesOverlap(
                        request.getDateDebut(), request.getDateFin(), existing.getDateDebut(), existing.getDateFin()
                ))
                .anyMatch(existing -> numberRangesOverlap(
                        request.getAgeMin(), request.getAgeMax(), existing.getAgeMin(), existing.getAgeMax()
                ));
        if (overlap && !Boolean.FALSE.equals(request.getActif())) {
            throw new BadRequestException("Un tarif actif couvre deja cette duree, cette tranche d'age et cette periode");
        }
    }

    private boolean dateRangesOverlap(LocalDate start1, LocalDate end1, LocalDate start2, LocalDate end2) {
        return (end1 == null || !end1.isBefore(start2)) && (end2 == null || !end2.isBefore(start1));
    }

    private boolean numberRangesOverlap(Integer min1, Integer max1, Integer min2, Integer max2) {
        int start1 = min1 == null ? 0 : min1;
        int end1 = max1 == null ? Integer.MAX_VALUE : max1;
        int start2 = min2 == null ? 0 : min2;
        int end2 = max2 == null ? Integer.MAX_VALUE : max2;
        return start1 <= end2 && start2 <= end1;
    }

    private Map<String, Object> toLigneResponse(LigneGrilleTarifaire ligne) {
        SousClasse sousClasse = ligne.getSousClasse();
        return option(ligne.getId(), null, ligne.getLibelleOption() != null ? ligne.getLibelleOption() : ligne.getGarantie().getLibelle())
                .putValue("grilleId", ligne.getGrilleTarifaire() != null ? ligne.getGrilleTarifaire().getId() : null)
                .putValue("garantieId", ligne.getGarantie() != null ? ligne.getGarantie().getId() : null)
                .putValue("garantieCode", ligne.getGarantie() != null ? ligne.getGarantie().getCode() : null)
                .putValue("garantieLibelle", ligne.getGarantie() != null ? ligne.getGarantie().getLibelle() : null)
                .putValue("critereSelectionTarif", effectiveCritereSelectionTarif(ligne.getGarantie()))
                .putValue("usageId", ligne.getUsage() != null ? ligne.getUsage().getId() : null)
                .putValue("categorieTransportId", ligne.getCategorieTransport() != null ? ligne.getCategorieTransport().getId() : null)
                .putValue("modeTarification", ligne.getModeTarification())
                .putValue("puissanceFiscaleMin", ligne.getPuissanceFiscaleMin())
                .putValue("puissanceFiscaleMax", ligne.getPuissanceFiscaleMax())
                .putValue("nombrePlacesMin", ligne.getNombrePlacesMin())
                .putValue("nombrePlacesMax", ligne.getNombrePlacesMax())
                .putValue("ptcMin", ligne.getPtcMin())
                .putValue("ptcMax", ligne.getPtcMax())
                .putValue("sousClasseId", sousClasse != null ? sousClasse.getId() : null)
                .putValue("sousClasseCode", sousClasse != null ? sousClasse.getCode() : null)
                .putValue("sousClasseLibelle", sousClasse != null ? sousClasse.getLibelle() : null)
                .putValue("carburant", ligne.getCarburant())
                .putValue("prime", ligne.getPrime())
                .putValue("capital", ligne.getCapital())
                .putValue("taux", ligne.getTaux())
                .putValue("tauxFranchise", ligne.getTauxFranchise())
                .putValue("franchiseMinimale", ligne.getFranchiseMinimale())
                .putValue("ordreAffichage", ligne.getOrdreAffichage())
                .putValue("actif", ligne.getActif())
                .map();
    }

    private SousClasse resolveSousClasse(Long sousClasseId) {
        if (sousClasseId == null) {
            return null;
        }
        return sousClasseRepository.findById(sousClasseId)
                .filter(sousClasse -> Boolean.TRUE.equals(sousClasse.getActif()))
                .orElseThrow(() -> new BadRequestException("Sous-classe inactive ou inconnue"));
    }

    private CritereSelectionTarif effectiveCritereSelectionTarif(Garantie garantie) {
        if (garantie != null
                && garantie.getCritereSelectionTarif() == CritereSelectionTarif.TAUX_FRANCHISE
                && garantie.getTypeGarantie() == TypeGarantie.VEHICULE
                && Boolean.TRUE.equals(garantie.getAvecFranchise())
                && garantie.getModesTarificationMultiple() != null
                && garantie.getModesTarificationMultiple().contains(ModeTarificationGarantie.TAUX)) {
            return CritereSelectionTarif.TAUX_FRANCHISE;
        }
        return CritereSelectionTarif.TAUX_PRIME;
    }

    private Map<String, Object> toFormulePersonneResponse(FormuleGarantiePersonne formule) {
        return option(formule.getId(), null, formule.getFormule())
                .putValue("grilleId", formule.getGrilleTarifaire() != null ? formule.getGrilleTarifaire().getId() : null)
                .putValue("garantieId", formule.getGarantie() != null ? formule.getGarantie().getId() : null)
                .putValue("garantieCode", formule.getGarantie() != null ? formule.getGarantie().getCode() : null)
                .putValue("garantieLibelle", formule.getGarantie() != null ? formule.getGarantie().getLibelle() : null)
                .putValue("usageId", formule.getUsage() != null ? formule.getUsage().getId() : null)
                .putValue("usageCode", formule.getUsage() != null ? formule.getUsage().getCode() : null)
                .putValue("usageLibelle", formule.getUsage() != null ? formule.getUsage().getLibelle() : null)
                .putValue("montantDeces", formule.getMontantDeces())
                .putValue("montantInvalidite", formule.getMontantInvalidite())
                .putValue("montantFraisMedicaux", formule.getMontantFraisMedicaux())
                .putValue("montantFraisHospitalisation", formule.getMontantFraisHospitalisation())
                .putValue("montantFraisFuneraires", formule.getMontantFraisFuneraires())
                .putValue("montantFraisChirurgie", formule.getMontantFraisChirurgie())
                .putValue("primeNette", formule.getPrimeNette())
                .putValue("accessoire", formule.getAccessoire())
                .putValue("ordreAffichage", formule.getOrdreAffichage())
                .putValue("actif", formule.getActif())
                .map();
    }

    private Map<String, Object> toCompagnieAssistanceResponse(CompagnieAssistance compagnie, String codeIntermediaire) {
        return option(compagnie.getId(), compagnie.getCode(), compagnie.getNom())
                .putValue("codeIntermediaire", codeIntermediaire)
                .putValue("nom", compagnie.getNom())
                .putValue("nomAbrege", compagnie.getNomAbrege())
                .putValue("email", compagnie.getEmail())
                .putValue("telephone", compagnie.getTelephone())
                .putValue("actif", compagnie.getActif())
                .map();
    }

    private Map<String, Object> toProduitAssistanceResponse(ProduitAssistance produit) {
        TarifProduitAssistance tarif = produit.getTarifs() == null ? null : produit.getTarifs().stream()
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .findFirst()
                .orElse(null);
        return option(produit.getId(), null, produit.getLibelle())
                .putValue("type", produit.getType())
                .putValue("compagnieAssistanceId", produit.getCompagnieAssistance() != null ? produit.getCompagnieAssistance().getId() : null)
                .putValue("compagnieAssistanceLibelle", produit.getCompagnieAssistance() != null ? produit.getCompagnieAssistance().getNom() : null)
                .putValue("categorieClientId", produit.getCategorieClient() != null ? produit.getCategorieClient().getId() : null)
                .putValue("categorieClientLibelle", produit.getCategorieClient() != null ? produit.getCategorieClient().getLibelle() : null)
                .putValue("usageIds", produit.getUsages() == null ? List.of() : produit.getUsages().stream().map(Usage::getId).toList())
                .putValue("usageCodes", produit.getUsages() == null ? List.of() : produit.getUsages().stream().map(Usage::getCode).toList())
                .putValue("prestations", produit.getPrestations())
                .putValue("montantHt", tarif != null ? tarif.getMontantHt() : null)
                .putValue("montantTtc", tarif != null ? tarif.getMontantTtc() : null)
                .putValue("dateDebutTarif", tarif != null ? tarif.getDateDebut() : null)
                .putValue("dateFinTarif", tarif != null ? tarif.getDateFin() : null)
                .putValue("nombreTarifs", produit.getTarifs() == null ? 0 : produit.getTarifs().stream()
                        .filter(item -> Boolean.TRUE.equals(item.getActif()))
                        .count())
                .putValue("nombreCodesPromo", produit.getCodesPromo() == null ? 0 : produit.getCodesPromo().stream()
                        .filter(item -> Boolean.TRUE.equals(item.getActif()))
                        .count())
                .putValue("dureesTarifaires", produit.getTarifs() == null ? List.of()
                        : produit.getTarifs().stream()
                                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                                .map(TarifProduitAssistance::getDureeMois)
                                .filter(Objects::nonNull)
                                .distinct()
                                .sorted()
                                .toList())
                .putValue("actif", produit.getActif())
                .map();
    }

    private Map<String, Object> toCategorieClientResponse(CategorieClient categorie) {
        List<Usage> usages = categorie.getUsages() == null ? List.of() : categorie.getUsages().stream()
                .sorted(Comparator.comparing(Usage::getCode, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
        return option(categorie.getId(), categorie.getCode(), categorie.getLibelle())
                .putValue("usageIds", usages.stream().map(Usage::getId).toList())
                .putValue("usageCodes", usages.stream().map(Usage::getCode).toList())
                .putValue("usageLibelles", usages.stream().map(Usage::getLibelle).toList())
                .putValue("groupeUsageAttestationId", categorie.getGroupeUsageAttestation() != null ? categorie.getGroupeUsageAttestation().getId() : null)
                .putValue("groupeUsageAttestationCode", categorie.getGroupeUsageAttestation() != null ? categorie.getGroupeUsageAttestation().getCode() : null)
                .putValue("groupeUsageAttestationLibelle", categorie.getGroupeUsageAttestation() != null ? categorie.getGroupeUsageAttestation().getLibelle() : null)
                .putValue("actif", categorie.getActif())
                .map();
    }

    private Map<String, Object> toTarifProduitAssistanceResponse(TarifProduitAssistance tarif) {
        return option(tarif.getId(), null, tarif.getProduitAssistance() != null ? tarif.getProduitAssistance().getLibelle() : null)
                .putValue("produitAssistanceId", tarif.getProduitAssistance() != null ? tarif.getProduitAssistance().getId() : null)
                .putValue("dateDebut", tarif.getDateDebut())
                .putValue("dateFin", tarif.getDateFin())
                .putValue("ageMin", tarif.getAgeMin())
                .putValue("ageMax", tarif.getAgeMax())
                .putValue("dureeMois", tarif.getDureeMois())
                .putValue("montantHt", tarif.getMontantHt())
                .putValue("montantTtc", tarif.getMontantTtc())
                .putValue("actif", tarif.getActif())
                .map();
    }

    private Map<String, Object> toCodePromoAssistanceResponse(CodePromoAssistance promo) {
        return option(promo.getId(), promo.getCode(), promo.getCode())
                .putValue("produitAssistanceId", promo.getProduitAssistance() != null
                        ? promo.getProduitAssistance().getId() : null)
                .putValue("tauxReduction", promo.getTauxReduction())
                .putValue("dateDebut", promo.getDateDebut())
                .putValue("dateFin", promo.getDateFin())
                .putValue("actif", promo.getActif())
                .map();
    }

    private boolean usageAllowsGarantiesPersonne(Usage usage) {
        return usage != null && Boolean.TRUE.equals(usage.getGarantiesPersonne());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private OptionMap option(Long id, String code, String libelle) {
        return new OptionMap()
                .putValue("id", id)
                .putValue("code", code)
                .putValue("libelle", libelle);
    }

    private static final class OptionMap {
        private final Map<String, Object> values = new LinkedHashMap<>();

        private OptionMap putValue(String key, Object value) {
            values.put(key, value);
            return this;
        }

        private Map<String, Object> map() {
            return values;
        }
    }
}
