package com.assurance.controller;

import com.assurance.dto.request.CreateAssistanceAutomobileRequest;
import com.assurance.dto.request.CreateAssistanceVoyageRequest;
import com.assurance.dto.request.CreateContratRequest;
import com.assurance.dto.request.QuoteAssistanceAutomobileRequest;
import com.assurance.dto.request.QuoteAssistanceVoyageRequest;
import com.assurance.dto.request.SaveAssistanceAutomobileDraftSectionRequest;
import com.assurance.dto.request.SaveAssistanceVoyageDraftSectionRequest;
import com.assurance.dto.request.CreateRenouvellementDraftRequest;
import com.assurance.dto.request.FinalizeRenouvellementRequest;
import com.assurance.dto.request.ConvertirProspectionRequest;
import com.assurance.dto.request.DevisPdfFilterRequest;
import com.assurance.dto.request.MouvementContratRequest;
import com.assurance.dto.request.RegistreProductionFilter;
import com.assurance.dto.request.UpsertAssistanceContratRequest;
import com.assurance.dto.request.UpsertCarteVerteRequest;
import com.assurance.dto.response.ApiResponse;
import com.assurance.dto.response.AssistanceAutomobileCreationResponse;
import com.assurance.dto.response.AssistanceAutomobileQuoteResponse;
import com.assurance.dto.response.AssistanceDraftResponse;
import com.assurance.dto.response.AssistanceContratContextResponse;
import com.assurance.dto.response.AssistanceContratResponse;
import com.assurance.dto.response.AssistanceVoyageCreationResponse;
import com.assurance.dto.response.AssistanceVoyageQuoteResponse;
import com.assurance.dto.response.CarteVerteContextResponse;
import com.assurance.dto.response.CarteVerteResponse;
import com.assurance.dto.response.ContratActionsResponse;
import com.assurance.dto.response.ContratListGroupResponse;
import com.assurance.dto.response.ContratListItemResponse;
import com.assurance.dto.response.ContratResponse;
import com.assurance.dto.response.EcheanceAssistanceResponse;
import com.assurance.dto.response.EcheanceAutomobileResponse;
import com.assurance.dto.response.PagedResponse;
import com.assurance.dto.response.QuittanceResponse;
import com.assurance.dto.response.RecalculHistoriqueFinancierResponse;
import com.assurance.dto.response.RecalculTarifsBrouillonResponse;
import com.assurance.dto.response.RegistreProductionResponse;
import com.assurance.dto.response.VehiculeImportPreviewResponse;
import com.assurance.enums.CategorieMouvementContrat;
import com.assurance.enums.AuditOperationCode;
import com.assurance.enums.StatutMouvementContrat;
import com.assurance.enums.TypeContrat;
import com.assurance.security.AuditRequestContext;
import com.assurance.security.TenantContext;
import com.assurance.service.AssistanceContratService;
import com.assurance.service.AssistanceAutomobileService;
import com.assurance.service.AssistanceVoyageService;
import com.assurance.service.CarteVerteService;
import com.assurance.service.ContratActionService;
import com.assurance.service.ContratService;
import com.assurance.service.ContratSearchService;
import com.assurance.service.DevisPdfService;
import com.assurance.service.FlottePolicePdfService;
import com.assurance.service.PreTermeFlottePdfService;
import com.assurance.service.EcheanceProductionService;
import com.assurance.service.MouvementContratService;
import com.assurance.service.RegistreProductionService;
import com.assurance.service.VehiculeImportService;
import com.assurance.service.HistoriqueFinancierRecalculService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/contrats")
@RequiredArgsConstructor
public class ContratController {

    private final ContratService contratService;
    private final ContratSearchService contratSearchService;
    private final ContratActionService contratActionService;
    private final AssistanceContratService assistanceContratService;
    private final AssistanceAutomobileService assistanceAutomobileService;
    private final AssistanceVoyageService assistanceVoyageService;
    private final CarteVerteService carteVerteService;
    private final DevisPdfService devisPdfService;
    private final FlottePolicePdfService flottePolicePdfService;
    private final PreTermeFlottePdfService preTermeFlottePdfService;
    private final MouvementContratService mouvementContratService;
    private final EcheanceProductionService echeanceProductionService;
    private final HistoriqueFinancierRecalculService historiqueFinancierRecalculService;
    private final RegistreProductionService registreProductionService;
    private final VehiculeImportService vehiculeImportService;

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_contrat:create')")
    public ResponseEntity<ApiResponse<ContratResponse>> create(@Valid @RequestBody CreateContratRequest request) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_CREATED);
        return ResponseEntity.ok(ApiResponse.success(
                contratService.create(TenantContext.getCurrentAgence(), request),
                "Contrat cree"
        ));
    }

    @PostMapping("/assistance-voyage")
    @PreAuthorize("hasAuthority('PERM_contrat:create')")
    public ResponseEntity<ApiResponse<AssistanceVoyageCreationResponse>> createTravelAssistance(
            @Valid @RequestBody CreateAssistanceVoyageRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                assistanceVoyageService.create(TenantContext.getCurrentAgence(), request),
                "Assistance voyage créée"
        ));
    }

    @PostMapping("/assistance-voyage/brouillons/{section}")
    @PreAuthorize("hasAuthority('PERM_contrat:create')")
    public ResponseEntity<ApiResponse<AssistanceDraftResponse>> createTravelAssistanceDraftSection(
            @PathVariable String section,
            @Valid @RequestBody SaveAssistanceVoyageDraftSectionRequest request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_DRAFT_CREATED);
        return ResponseEntity.ok(ApiResponse.success(
                assistanceVoyageService.saveDraftSection(TenantContext.getCurrentAgence(), null, section, request),
                "Section du brouillon enregistrée"
        ));
    }

    @PutMapping("/drafts/{id}/assistance-voyage/{section}")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update')")
    public ResponseEntity<ApiResponse<AssistanceDraftResponse>> updateTravelAssistanceDraftSection(
            @PathVariable Long id,
            @PathVariable String section,
            @Valid @RequestBody SaveAssistanceVoyageDraftSectionRequest request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_DRAFT_UPDATED);
        return ResponseEntity.ok(ApiResponse.success(
                assistanceVoyageService.saveDraftSection(TenantContext.getCurrentAgence(), id, section, request),
                "Section du brouillon enregistrée"
        ));
    }

    @PostMapping("/drafts/{id}/assistance-voyage/finaliser")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update')")
    public ResponseEntity<ApiResponse<AssistanceVoyageCreationResponse>> finalizeTravelAssistanceDraft(
            @PathVariable Long id,
            @Valid @RequestBody CreateAssistanceVoyageRequest request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_FINALIZED);
        return ResponseEntity.ok(ApiResponse.success(
                assistanceVoyageService.finalizeDraft(TenantContext.getCurrentAgence(), id, request),
                "Assistance voyage créée"
        ));
    }

    @PutMapping("/{id}/assistance-voyage")
    @PreAuthorize("hasAuthority('PERM_contrat:update')")
    public ResponseEntity<ApiResponse<AssistanceVoyageCreationResponse>> updateTravelAssistance(
            @PathVariable Long id,
            @Valid @RequestBody CreateAssistanceVoyageRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                assistanceVoyageService.update(TenantContext.getCurrentAgence(), id, request),
                "Assistance voyage modifiée"
        ));
    }

    @PostMapping("/{id}/assistance-voyage/renouvellements")
    @PreAuthorize("hasAuthority('PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<AssistanceVoyageCreationResponse>> renewTravelAssistance(
            @PathVariable Long id,
            @Valid @RequestBody CreateAssistanceVoyageRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                assistanceVoyageService.renew(TenantContext.getCurrentAgence(), id, request),
                "Assistance voyage renouvelée"
        ));
    }

    @PostMapping("/assistance-voyage/tarification")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<AssistanceVoyageQuoteResponse>> quoteTravelAssistance(
            @Valid @RequestBody QuoteAssistanceVoyageRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(assistanceVoyageService.quote(request)));
    }

    @PostMapping("/assistance-automobile")
    @PreAuthorize("hasAuthority('PERM_contrat:create')")
    public ResponseEntity<ApiResponse<AssistanceAutomobileCreationResponse>> createAutomobileAssistance(
            @Valid @RequestBody CreateAssistanceAutomobileRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                assistanceAutomobileService.create(TenantContext.getCurrentAgence(), request),
                "Assistance automobile créée"
        ));
    }

    @PostMapping("/assistance-automobile/brouillons/{section}")
    @PreAuthorize("hasAuthority('PERM_contrat:create')")
    public ResponseEntity<ApiResponse<AssistanceDraftResponse>> createAutomobileAssistanceDraftSection(
            @PathVariable String section,
            @Valid @RequestBody SaveAssistanceAutomobileDraftSectionRequest request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_DRAFT_CREATED);
        return ResponseEntity.ok(ApiResponse.success(
                assistanceAutomobileService.saveDraftSection(TenantContext.getCurrentAgence(), null, section, request),
                "Section du brouillon enregistrée"
        ));
    }

    @PutMapping("/drafts/{id}/assistance-automobile/{section}")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update')")
    public ResponseEntity<ApiResponse<AssistanceDraftResponse>> updateAutomobileAssistanceDraftSection(
            @PathVariable Long id,
            @PathVariable String section,
            @Valid @RequestBody SaveAssistanceAutomobileDraftSectionRequest request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_DRAFT_UPDATED);
        return ResponseEntity.ok(ApiResponse.success(
                assistanceAutomobileService.saveDraftSection(TenantContext.getCurrentAgence(), id, section, request),
                "Section du brouillon enregistrée"
        ));
    }

    @PostMapping("/drafts/{id}/assistance-automobile/finaliser")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update')")
    public ResponseEntity<ApiResponse<AssistanceAutomobileCreationResponse>> finalizeAutomobileAssistanceDraft(
            @PathVariable Long id,
            @Valid @RequestBody CreateAssistanceAutomobileRequest request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_FINALIZED);
        return ResponseEntity.ok(ApiResponse.success(
                assistanceAutomobileService.finalizeDraft(TenantContext.getCurrentAgence(), id, request),
                "Assistance automobile créée"
        ));
    }

    @PutMapping("/{id}/assistance-automobile")
    @PreAuthorize("hasAuthority('PERM_contrat:update')")
    public ResponseEntity<ApiResponse<AssistanceAutomobileCreationResponse>> updateAutomobileAssistance(
            @PathVariable Long id,
            @Valid @RequestBody CreateAssistanceAutomobileRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                assistanceAutomobileService.update(TenantContext.getCurrentAgence(), id, request),
                "Assistance automobile modifiée"
        ));
    }

    @PostMapping("/{id}/assistance-automobile/renouvellements")
    @PreAuthorize("hasAuthority('PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<AssistanceAutomobileCreationResponse>> renewAutomobileAssistance(
            @PathVariable Long id,
            @Valid @RequestBody CreateAssistanceAutomobileRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                assistanceAutomobileService.renew(TenantContext.getCurrentAgence(), id, request),
                "Assistance automobile renouvelée"
        ));
    }

    @PostMapping("/assistance-automobile/tarification")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<AssistanceAutomobileQuoteResponse>> quoteAutomobileAssistance(
            @Valid @RequestBody QuoteAssistanceAutomobileRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(assistanceAutomobileService.quote(request)));
    }

    @PostMapping("/drafts")
    @PreAuthorize("hasAuthority('PERM_contrat:create')")
    public ResponseEntity<ApiResponse<ContratResponse>> createDraft(@RequestBody CreateContratRequest request) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_DRAFT_CREATED);
        return ResponseEntity.ok(ApiResponse.success(
                contratService.createDraft(TenantContext.getCurrentAgence(), request),
                "Brouillon cree"
        ));
    }

    @GetMapping("/drafts/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:view', 'PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> getDraft(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(contratService.getDraft(TenantContext.getCurrentAgence(), id)));
    }

    @GetMapping("/drafts/{id}/vehicules/import-modele")
    @PreAuthorize("hasAuthority('PERM_contrat:import') and hasAuthority('PERM_contrat:view') and hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<byte[]> downloadVehicleImportTemplate(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=modele-import-vehicules.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(vehiculeImportService.template(TenantContext.getCurrentAgence(), id));
    }

    @GetMapping("/drafts/{id}/vehicules/export")
    @PreAuthorize("hasAuthority('PERM_contrat:export') and hasAuthority('PERM_contrat:view')")
    public ResponseEntity<byte[]> exportSubmittedVehicles(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=vehicules-flotte.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(vehiculeImportService.exportSubmittedVehicles(TenantContext.getCurrentAgence(), id));
    }

    @PostMapping(value = "/drafts/{id}/vehicules/import-preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PERM_contrat:import') and hasAuthority('PERM_contrat:view') and hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<VehiculeImportPreviewResponse>> previewVehicleImport(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                vehiculeImportService.preview(TenantContext.getCurrentAgence(), id, file)
        ));
    }

    @PutMapping("/drafts/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> updateDraft(
            @PathVariable Long id,
            @RequestHeader(value = "X-Audit-Operation", required = false) String auditOperation,
            @RequestBody CreateContratRequest request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.draftSection(auditOperation));
        return ResponseEntity.ok(ApiResponse.success(contratService.updateDraft(TenantContext.getCurrentAgence(), id, request), "Brouillon enregistre"));
    }

    @PostMapping("/drafts/{id}/parametres/preview")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ApiResponse<com.assurance.dto.response.DraftContractSettingsPreview> previewDraftSettings(
            @PathVariable Long id, @RequestBody CreateContratRequest request
    ) {
        return ApiResponse.success(contratService.previewDraftSettings(TenantContext.getCurrentAgence(), id, request));
    }

    @PutMapping("/drafts/{id}/parametres")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ApiResponse<ContratResponse> applyDraftSettings(
            @PathVariable Long id, @RequestHeader("X-Preview-Fingerprint") String fingerprint,
            @RequestBody CreateContratRequest request
    ) {
        return ApiResponse.success(contratService.applyDraftSettings(TenantContext.getCurrentAgence(), id, request, fingerprint));
    }

    @PutMapping("/drafts/{id}/grille-tarifaire/{grilleId}")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> selectDraftTariffGrid(
            @PathVariable Long id, @PathVariable Long grilleId
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_TARIFF_GRID_SELECTED);
        return ResponseEntity.ok(ApiResponse.success(
                contratService.selectDraftTariffGrid(TenantContext.getCurrentAgence(), id, grilleId),
                "Grille tarifaire enregistree"
        ));
    }

    @PutMapping("/drafts/{id}/vehicules/{index}")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> saveDraftVehicule(
            @PathVariable Long id,
            @PathVariable Integer index,
            @RequestBody CreateContratRequest.VehiculeInput request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_VEHICLE_SAVED);
        return ResponseEntity.ok(ApiResponse.success(contratService.saveDraftVehicule(TenantContext.getCurrentAgence(), id, index, request), "Vehicule enregistre"));
    }

    @PutMapping("/drafts/{id}/vehicules/{index}/garanties")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> saveDraftVehiculeGaranties(
            @PathVariable Long id,
            @PathVariable Integer index,
            @RequestBody(required = false) List<CreateContratRequest.GarantieInput> request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_VEHICLE_GUARANTEES_SAVED);
        return ResponseEntity.ok(ApiResponse.success(contratService.saveDraftVehiculeGaranties(TenantContext.getCurrentAgence(), id, index, request), "Garanties vehicule enregistrees"));
    }

    @PutMapping("/drafts/{id}/remorques/{index}")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> saveDraftRemorque(
            @PathVariable Long id,
            @PathVariable Integer index,
            @RequestBody CreateContratRequest.RemorqueInput request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_TRAILER_SAVED);
        return ResponseEntity.ok(ApiResponse.success(contratService.saveDraftRemorque(TenantContext.getCurrentAgence(), id, index, request), "Remorque enregistree"));
    }

    @PutMapping("/drafts/{id}/remorques/{index}/garanties")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> saveDraftRemorqueGaranties(
            @PathVariable Long id,
            @PathVariable Integer index,
            @RequestBody(required = false) List<CreateContratRequest.GarantieInput> request
    ) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_TRAILER_GUARANTEES_SAVED);
        return ResponseEntity.ok(ApiResponse.success(contratService.saveDraftRemorqueGaranties(TenantContext.getCurrentAgence(), id, index, request), "Garanties remorque enregistrees"));
    }

    @GetMapping("/drafts/{id}/recalcul-tarifs/preview")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<RecalculTarifsBrouillonResponse>> previewDraftTariffRecalculation(
            @PathVariable Long id,
            @RequestParam(required = false) Long grilleTarifaireId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                contratService.previewDraftTariffRecalculation(TenantContext.getCurrentAgence(), id, grilleTarifaireId)
        ));
    }

    @PostMapping("/drafts/{id}/recalcul-tarifs")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> applyDraftTariffRecalculation(@PathVariable Long id,
            @Valid @RequestBody(required = false) com.assurance.dto.request.RecalculTarifsBrouillonRequest request) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_TARIFFS_RECALCULATED);
        return ResponseEntity.ok(ApiResponse.success(
                contratService.applyDraftTariffRecalculation(TenantContext.getCurrentAgence(), id, request),
                "Tarifs du brouillon recalcules"
        ));
    }

    @PostMapping("/drafts/{id}/finaliser")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> finalizeDraft(@PathVariable Long id, @Valid @RequestBody CreateContratRequest request) {
        AuditRequestContext.setOperation(AuditOperationCode.CONTRACT_FINALIZED);
        return ResponseEntity.ok(ApiResponse.success(contratService.finalizeDraft(TenantContext.getCurrentAgence(), id, request), "Contrat cree"));
    }

    @PostMapping("/previsualisation-quittance")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<QuittanceResponse>> previsualiserQuittanceCreation(@RequestBody CreateContratRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                contratService.previsualiserQuittance(TenantContext.getCurrentAgence(), request)
        ));
    }

    @PostMapping("/{id}/renouvellements/brouillon")
    @PreAuthorize("hasAuthority('PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> createRenouvellementDraft(
            @PathVariable Long id,
            @Valid @RequestBody CreateRenouvellementDraftRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                contratService.createRenouvellementDraft(
                        TenantContext.getCurrentAgence(),
                        id,
                        request.getModeTermeRenouvellement()
                ),
                "Brouillon de renouvellement prêt"
        ));
    }

    @PostMapping("/renouvellements/{draftId}/finaliser")
    @PreAuthorize("hasAuthority('PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<ContratResponse>> finalizeRenouvellementDraft(
            @PathVariable Long draftId,
            @Valid @RequestBody FinalizeRenouvellementRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                contratService.finalizeRenouvellementDraft(
                        TenantContext.getCurrentAgence(),
                        draftId,
                        request.getModeTermeRenouvellement()
                ),
                "Contrat renouvelé"
        ));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<ApiResponse<PagedResponse<ContratListGroupResponse>>> list(
            @RequestParam(required = false) Long brancheId,
            @RequestParam(required = false) TypeContrat typeContrat,
            @RequestParam(defaultValue = "EFFET") String typeDate,
            @RequestParam(required = false) LocalDate dateDu,
            @RequestParam(required = false) LocalDate dateAu,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long compagnieId,
            @RequestParam(required = false) Long compagnieAssistanceId,
            @RequestParam(required = false) String typeAssistance,
            @RequestParam(required = false) Long produitAssistanceId,
            @RequestParam(required = false) String numeroPolice,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long contratId,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "25") Integer size
    ) {
        return ResponseEntity.ok(ApiResponse.success(contratSearchService.searchContracts(
                TenantContext.getCurrentAgence(),
                brancheId,
                typeContrat,
                typeDate,
                dateDu,
                dateAu,
                search,
                compagnieId,
                compagnieAssistanceId,
                typeAssistance,
                produitAssistanceId,
                numeroPolice,
                clientId,
                contratId,
                page,
                size
        )));
    }

    @GetMapping("/registre-production")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<ApiResponse<RegistreProductionResponse>> registreProduction(
            @RequestParam(defaultValue = "EFFET") String typeDate,
            @RequestParam LocalDate dateDu,
            @RequestParam LocalDate dateAu,
            @RequestParam(required = false) Long brancheId,
            @RequestParam(required = false) Long compagnieId,
            @RequestParam(required = false) Long compagnieAssistanceId,
            @RequestParam(required = false) String typeAssistance,
            @RequestParam(required = false) Long produitAssistanceId,
            @RequestParam(required = false) CategorieMouvementContrat categorie,
            @RequestParam(required = false) TypeContrat typeContrat,
            @RequestParam(required = false) StatutMouvementContrat statut,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "DATE") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "25") Integer size
    ) {
        return ResponseEntity.ok(ApiResponse.success(registreProductionService.search(
                TenantContext.getCurrentAgence(),
                registreFilter(typeDate, dateDu, dateAu, brancheId, compagnieId, compagnieAssistanceId,
                        typeAssistance, produitAssistanceId, categorie,
                        typeContrat, statut, search, sortBy, sortDirection),
                page,
                size
        )));
    }

    @GetMapping("/registre-production/export")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<byte[]> exportRegistreProduction(
            @RequestParam(defaultValue = "EFFET") String typeDate,
            @RequestParam LocalDate dateDu,
            @RequestParam LocalDate dateAu,
            @RequestParam(required = false) Long brancheId,
            @RequestParam(required = false) Long compagnieId,
            @RequestParam(required = false) Long compagnieAssistanceId,
            @RequestParam(required = false) String typeAssistance,
            @RequestParam(required = false) Long produitAssistanceId,
            @RequestParam(required = false) CategorieMouvementContrat categorie,
            @RequestParam(required = false) TypeContrat typeContrat,
            @RequestParam(required = false) StatutMouvementContrat statut,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "DATE") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        byte[] content = registreProductionService.export(
                TenantContext.getCurrentAgence(),
                registreFilter(typeDate, dateDu, dateAu, brancheId, compagnieId, compagnieAssistanceId,
                        typeAssistance, produitAssistanceId, categorie,
                        typeContrat, statut, search, sortBy, sortDirection)
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=registre-production.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(content);
    }

    private RegistreProductionFilter registreFilter(
            String typeDate,
            LocalDate dateDu,
            LocalDate dateAu,
            Long brancheId,
            Long compagnieId,
            Long compagnieAssistanceId,
            String typeAssistance,
            Long produitAssistanceId,
            CategorieMouvementContrat categorie,
            TypeContrat typeContrat,
            StatutMouvementContrat statut,
            String search,
            String sortBy,
            String sortDirection
    ) {
        return RegistreProductionFilter.builder()
                .typeDate(typeDate)
                .dateDu(dateDu)
                .dateAu(dateAu)
                .brancheId(brancheId)
                .compagnieId(compagnieId)
                .compagnieAssistanceId(compagnieAssistanceId)
                .typeAssistance(typeAssistance)
                .produitAssistanceId(produitAssistanceId)
                .categorie(categorie)
                .typeContrat(typeContrat)
                .statut(statut)
                .search(search)
                .sortBy(sortBy)
                .sortDirection(sortDirection)
                .build();
    }

    @GetMapping("/prospections")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<ApiResponse<PagedResponse<ContratListItemResponse>>> listProspections(
            @RequestParam(required = false) Long compagnieId,
            @RequestParam(required = false) LocalDate dateDu,
            @RequestParam(required = false) LocalDate dateAu,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String numeroDevis,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "25") Integer size
    ) {
        return ResponseEntity.ok(ApiResponse.success(contratSearchService.searchProspections(
                TenantContext.getCurrentAgence(),
                compagnieId,
                dateDu,
                dateAu,
                search,
                numeroDevis,
                page,
                size
        )));
    }

    @GetMapping("/echeances/automobile")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<ApiResponse<EcheanceAutomobileResponse>> echeancesAutomobile(
            @RequestParam LocalDate dateDu,
            @RequestParam LocalDate dateAu,
            @RequestParam(required = false) Long compagnieId,
            @RequestParam(required = false) TypeContrat typeContrat,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "25") Integer size
    ) {
        return ResponseEntity.ok(ApiResponse.success(echeanceProductionService.searchAutomobile(
                TenantContext.getCurrentAgence(),
                dateDu,
                dateAu,
                compagnieId,
                typeContrat,
                search,
                page,
                size
        )));
    }

    @GetMapping("/echeances/automobile/export")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<byte[]> exportEcheancesAutomobile(
            @RequestParam LocalDate dateDu,
            @RequestParam LocalDate dateAu,
            @RequestParam(required = false) Long compagnieId,
            @RequestParam(required = false) TypeContrat typeContrat,
            @RequestParam(required = false) String search
    ) {
        byte[] export = echeanceProductionService.exportAutomobile(
                TenantContext.getCurrentAgence(),
                dateDu,
                dateAu,
                compagnieId,
                typeContrat,
                search
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=echeances-automobile-" + dateDu + "-" + dateAu + ".xls")
                .contentType(MediaType.parseMediaType("application/vnd.ms-excel"))
                .body(export);
    }

    @GetMapping("/echeances/assistance")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<ApiResponse<EcheanceAssistanceResponse>> echeancesAssistance(
            @RequestParam LocalDate dateDu,
            @RequestParam LocalDate dateAu,
            @RequestParam(required = false) Long compagnieId,
            @RequestParam(required = false) Long produitId,
            @RequestParam(required = false) String typeAssistance,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "25") Integer size
    ) {
        return ResponseEntity.ok(ApiResponse.success(echeanceProductionService.searchAssistance(
                TenantContext.getCurrentAgence(),
                dateDu,
                dateAu,
                compagnieId,
                produitId,
                typeAssistance,
                search,
                page,
                size
        )));
    }

    @GetMapping("/echeances/assistance/export")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<byte[]> exportEcheancesAssistance(
            @RequestParam LocalDate dateDu,
            @RequestParam LocalDate dateAu,
            @RequestParam(required = false) Long compagnieId,
            @RequestParam(required = false) Long produitId,
            @RequestParam(required = false) String typeAssistance,
            @RequestParam(required = false) String search
    ) {
        byte[] export = echeanceProductionService.exportAssistance(
                TenantContext.getCurrentAgence(),
                dateDu,
                dateAu,
                compagnieId,
                produitId,
                typeAssistance,
                search
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=echeances-assistance-"
                        + dateDu + "-" + dateAu + ".xls")
                .contentType(MediaType.parseMediaType("application/vnd.ms-excel"))
                .body(export);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<ApiResponse<ContratResponse>> get(
            @PathVariable Long id,
            @RequestParam(required = false) Long mouvementId
    ) {
        return ResponseEntity.ok(ApiResponse.success(contratService.get(TenantContext.getCurrentAgence(), id, mouvementId)));
    }

    @GetMapping("/{id}/recalcul-financier/preview")
    @PreAuthorize("hasAuthority('PERM_contrat:recalculate-financial-history')")
    public ResponseEntity<ApiResponse<RecalculHistoriqueFinancierResponse>> previewRecalculFinancier(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.success(historiqueFinancierRecalculService.preview(id)));
    }

    @PostMapping("/{id}/recalcul-financier")
    @PreAuthorize("hasAuthority('PERM_contrat:recalculate-financial-history')")
    public ResponseEntity<ApiResponse<RecalculHistoriqueFinancierResponse>> appliquerRecalculFinancier(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                historiqueFinancierRecalculService.appliquer(id),
                "Historique financier recalculé"
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_contrat:delete')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        contratService.deleteContrat(TenantContext.getCurrentAgence(), id);
        return ResponseEntity.ok(ApiResponse.success(null, "Contrat supprime"));
    }

    @DeleteMapping("/{id}/mouvements/{mouvementId}")
    @PreAuthorize("hasAuthority('PERM_avenant:delete')")
    public ResponseEntity<ApiResponse<Void>> deleteMouvement(@PathVariable Long id, @PathVariable Long mouvementId) {
        contratService.deleteMouvement(TenantContext.getCurrentAgence(), id, mouvementId);
        return ResponseEntity.ok(ApiResponse.success(null, "Mouvement supprime"));
    }

    @PostMapping("/{id}/convertir-prospection")
    @PreAuthorize("hasAuthority('PERM_contrat:update')")
    public ResponseEntity<ApiResponse<ContratResponse>> convertirProspection(
            @PathVariable Long id,
            @RequestBody(required = false) ConvertirProspectionRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(contratService.convertirProspection(TenantContext.getCurrentAgence(), id, request), "Devis converti en contrat"));
    }

    @PostMapping("/{id}/devis-pdf")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<byte[]> devisPdf(@PathVariable Long id, @RequestBody(required = false) DevisPdfFilterRequest request) {
        byte[] pdf = devisPdfService.generate(TenantContext.getCurrentAgence(), id, request);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=devis-" + id + ".pdf")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/{id}/police-flotte-pdf")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<byte[]> policeFlottePdf(
            @PathVariable Long id,
            @RequestParam(required = false) Long mouvementId
    ) {
        byte[] pdf = flottePolicePdfService.generate(TenantContext.getCurrentAgence(), id, mouvementId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=police-flotte-" + id + ".pdf")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/renouvellements/{draftId}/pre-terme-pdf")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:view', 'PERM_contrat:renew', 'PERM_contrat:update')")
    public ResponseEntity<byte[]> preTermePdf(
            @PathVariable Long draftId,
            @RequestParam(defaultValue = "false") boolean avecPrime
    ) {
        byte[] pdf = preTermeFlottePdfService.generate(TenantContext.getCurrentAgence(), draftId, avecPrime);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=pre-terme-" + draftId + ".pdf")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/{id}/actions")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<ApiResponse<ContratActionsResponse>> actions(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(contratActionService.getActions(TenantContext.getCurrentAgence(), id)));
    }

    @GetMapping("/{id}/quittances")
    @PreAuthorize("hasAuthority('PERM_contrat:view')")
    public ResponseEntity<ApiResponse<List<QuittanceResponse>>> quittances(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(mouvementContratService.listQuittances(TenantContext.getCurrentAgence(), id)));
    }

    @PostMapping("/{id}/mouvements/previsualisation-quittance")
    @PreAuthorize("hasAuthority('PERM_avenant:create')")
    public ResponseEntity<ApiResponse<QuittanceResponse>> previsualiserQuittance(
            @PathVariable Long id,
            @Valid @RequestBody MouvementContratRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(mouvementContratService.previsualiserQuittance(TenantContext.getCurrentAgence(), id, request)));
    }

    @PostMapping("/{id}/mouvements")
    @PreAuthorize("hasAuthority('PERM_avenant:create')")
    public ResponseEntity<ApiResponse<QuittanceResponse>> creerMouvement(
            @PathVariable Long id,
            @Valid @RequestBody MouvementContratRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(mouvementContratService.creerMouvement(TenantContext.getCurrentAgence(), id, request), "Mouvement cree"));
    }

    @PostMapping("/drafts/{id}/assistances")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<AssistanceContratResponse>> saveEditingAssistance(
            @PathVariable Long id,
            @Valid @RequestBody UpsertAssistanceContratRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                contratService.saveEditingAssistance(TenantContext.getCurrentAgence(), id, request),
                "Assistance du dossier enregistree"));
    }

    @DeleteMapping("/drafts/{id}/assistances/{assistanceId}")
    @PreAuthorize("hasAnyAuthority('PERM_contrat:create', 'PERM_contrat:update', 'PERM_contrat:renew')")
    public ResponseEntity<ApiResponse<Void>> removeEditingAssistance(@PathVariable Long id, @PathVariable Long assistanceId) {
        contratService.removeEditingAssistance(TenantContext.getCurrentAgence(), id, assistanceId);
        return ResponseEntity.ok(ApiResponse.success(null, "Assistance du dossier retiree"));
    }

    @PostMapping("/{id}/assistances")
    @PreAuthorize("hasAnyAuthority('PERM_assistance:create', 'PERM_assistance:update')")
    public ResponseEntity<ApiResponse<AssistanceContratResponse>> upsertAssistance(
            @PathVariable Long id,
            @Valid @RequestBody UpsertAssistanceContratRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(assistanceContratService.saveStandalone(TenantContext.getCurrentAgence(), id, request), "Assistance enregistree"));
    }

    @GetMapping("/{id}/assistances")
    @PreAuthorize("hasAnyAuthority('PERM_assistance:view', 'PERM_contrat:view')")
    public ResponseEntity<ApiResponse<AssistanceContratContextResponse>> assistanceContext(
            @PathVariable Long id,
            @RequestParam(required = false) Long mouvementId,
            @RequestParam(required = false) LocalDate dateSouscription
    ) {
        return ResponseEntity.ok(ApiResponse.success(assistanceContratService.getContext(TenantContext.getCurrentAgence(), id, mouvementId, dateSouscription)));
    }

    @DeleteMapping("/{id}/assistances/{assistanceId}")
    @PreAuthorize("hasAuthority('PERM_assistance:deactivate')")
    public ResponseEntity<ApiResponse<Void>> deleteAssistance(@PathVariable Long id, @PathVariable Long assistanceId) {
        assistanceContratService.deactivate(TenantContext.getCurrentAgence(), id, assistanceId);
        return ResponseEntity.ok(ApiResponse.success(null, "Assistance supprimee"));
    }

    @GetMapping("/{id}/cartes-vertes")
    @PreAuthorize("hasAnyAuthority('PERM_carte-verte:view', 'PERM_contrat:view')")
    public ResponseEntity<ApiResponse<CarteVerteContextResponse>> carteVerteContext(
            @PathVariable Long id,
            @RequestParam(required = false) Long mouvementId
    ) {
        return ResponseEntity.ok(ApiResponse.success(carteVerteService.getContext(TenantContext.getCurrentAgence(), id, mouvementId)));
    }

    @PostMapping("/{id}/cartes-vertes")
    @PreAuthorize("hasAnyAuthority('PERM_carte-verte:create', 'PERM_carte-verte:update')")
    public ResponseEntity<ApiResponse<CarteVerteResponse>> upsertCarteVerte(
            @PathVariable Long id,
            @Valid @RequestBody UpsertCarteVerteRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(carteVerteService.saveStandalone(TenantContext.getCurrentAgence(), id, request), "Carte verte enregistree"));
    }

    @DeleteMapping("/{id}/cartes-vertes/{carteVerteId}")
    @PreAuthorize("hasAuthority('PERM_carte-verte:deactivate')")
    public ResponseEntity<ApiResponse<Void>> deleteCarteVerte(@PathVariable Long id, @PathVariable Long carteVerteId) {
        carteVerteService.deactivate(TenantContext.getCurrentAgence(), id, carteVerteId);
        return ResponseEntity.ok(ApiResponse.success(null, "Carte verte supprimee"));
    }
}
