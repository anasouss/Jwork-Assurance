import { apiFetch, apiFetchBlob, apiUpload, buildQueryString } from "@/lib/api/base";
import type {
  ApiResponse,
  ContratSummary,
  CreateContratRequest,
  DraftContractSettingsPreview,
  DraftTariffRecalculation,
  QuittancePreview,
  VehicleImportPreview,
} from "../types";

import { unwrapApiResponse as unwrap } from "./response";

export type ContractDraftAuditOperation =
  | "CONTRACT_DRAFT_UPDATED"
  | "CONTRACT_SUBSCRIBER_SAVED"
  | "CONTRACT_OWNER_SAVED"
  | "CONTRACT_DETAILS_SAVED"
  | "CONTRACT_TARIFF_GRID_SELECTED"
  | "CONTRACT_GUARANTEES_SAVED"
  | "CONTRACT_VEHICLE_SAVED"
  | "CONTRACT_VEHICLE_GUARANTEES_SAVED";

export const contractCreationApi = {
  async createContrat(request: CreateContratRequest) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>("/api/v1/contrats", {
        method: "POST",
        body: JSON.stringify(request),
      })
    );
  },

  async createContratDraft(request: CreateContratRequest) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>("/api/v1/contrats/drafts", {
        method: "POST",
        body: JSON.stringify(request),
      })
    );
  },

  async getContratDraft(id: string) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(`/api/v1/contrats/drafts/${id}`)
    );
  },

  async previewVehicleImport(id: string, file: File) {
    const formData = new FormData();
    formData.append("file", file);
    return unwrap(
      await apiUpload<ApiResponse<VehicleImportPreview>>(
        `/api/v1/contrats/drafts/${id}/vehicules/import-preview`,
        formData
      )
    );
  },

  async downloadVehicleImportTemplate(id: string) {
    return apiFetchBlob(`/api/v1/contrats/drafts/${id}/vehicules/import-modele`);
  },

  async exportSubmittedVehicles(id: string) {
    return apiFetchBlob(`/api/v1/contrats/drafts/${id}/vehicules/export`);
  },

  async updateContratDraft(
    id: string,
    request: CreateContratRequest,
    auditOperation: ContractDraftAuditOperation = "CONTRACT_DRAFT_UPDATED"
  ) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(`/api/v1/contrats/drafts/${id}`, {
        method: "PUT",
        headers: { "X-Audit-Operation": auditOperation },
        body: JSON.stringify(request),
      })
    );
  },

  async selectDraftTariffGrid(id: string, grilleTarifaireId: string) {
    return unwrap(await apiFetch<ApiResponse<ContratSummary>>(
      `/api/v1/contrats/drafts/${id}/grille-tarifaire/${grilleTarifaireId}`,
      { method: "PUT" }
    ));
  },

  async previewDraftSettings(id: string, request: CreateContratRequest) {
    return unwrap(await apiFetch<ApiResponse<DraftContractSettingsPreview>>(
      `/api/v1/contrats/drafts/${id}/parametres/preview`,
      { method: "POST", body: JSON.stringify(request) }
    ));
  },

  async applyDraftSettings(id: string, request: CreateContratRequest, fingerprint: string) {
    return unwrap(await apiFetch<ApiResponse<ContratSummary>>(
      `/api/v1/contrats/drafts/${id}/parametres`,
      { method: "PUT", headers: { "X-Preview-Fingerprint": fingerprint }, body: JSON.stringify(request) }
    ));
  },

  async saveDraftVehicule(
    id: string,
    index: number,
    vehicule: CreateContratRequest["vehicules"][number]
  ) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/drafts/${id}/vehicules/${index}`,
        { method: "PUT", body: JSON.stringify(vehicule) }
      )
    );
  },

  async saveDraftVehiculeGaranties(
    id: string,
    index: number,
    garanties: CreateContratRequest["garanties"]
  ) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/drafts/${id}/vehicules/${index}/garanties`,
        { method: "PUT", body: JSON.stringify(garanties) }
      )
    );
  },

  async saveDraftRemorque(
    id: string,
    index: number,
    remorque: CreateContratRequest["remorques"][number]
  ) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/drafts/${id}/remorques/${index}`,
        { method: "PUT", body: JSON.stringify(remorque) }
      )
    );
  },

  async saveDraftRemorqueGaranties(
    id: string,
    index: number,
    garanties: CreateContratRequest["garanties"]
  ) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/drafts/${id}/remorques/${index}/garanties`,
        { method: "PUT", body: JSON.stringify(garanties) }
      )
    );
  },

  async finalizeContratDraft(id: string, request: CreateContratRequest) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/drafts/${id}/finaliser`,
        { method: "POST", body: JSON.stringify(request) }
      )
    );
  },

  async previewDraftTariffRecalculation(id: string, grilleTarifaireId?: string) {
    return unwrap(
      await apiFetch<ApiResponse<DraftTariffRecalculation>>(
        `/api/v1/contrats/drafts/${id}/recalcul-tarifs/preview${buildQueryString({ grilleTarifaireId })}`
      )
    );
  },

  async applyDraftTariffRecalculation(id: string, request?: { grilleTarifaireId?: string; empreinte?: string }) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/drafts/${id}/recalcul-tarifs`,
        { method: "POST", body: JSON.stringify(request ?? {}) }
      )
    );
  },

  async previewQuittance(request: CreateContratRequest) {
    return unwrap(
      await apiFetch<ApiResponse<QuittancePreview>>("/api/v1/contrats/previsualisation-quittance", {
        method: "POST",
        body: JSON.stringify(request),
      })
    );
  },
};
