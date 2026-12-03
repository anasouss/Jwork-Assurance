import { apiFetch, apiFetchBlob, buildQueryString } from "@/lib/api/base";
import type {
  ApiResponse,
  ContratListGroup,
  ContratListItem,
  ContratSummary,
  EcheanceAutomobileResponse,
  EcheanceAssistanceResponse,
  FinancialHistoryRecalculation,
  PagedResponse,
  ProductionRegisterResponse,
  TypeContrat,
} from "../types";

import { unwrapApiResponse as unwrap } from "./response";

export type ContractListParams = {
  brancheId?: string;
  typeContrat?: TypeContrat;
  typeDate?: "EFFET" | "ECHEANCE";
  dateDu?: string;
  dateAu?: string;
  search?: string;
  compagnieId?: string;
  compagnieAssistanceId?: string;
  typeAssistance?: string;
  produitAssistanceId?: string;
  numeroPolice?: string;
  clientId?: string;
  contratId?: string;
  page?: number;
  size?: number;
};

export type ProspectionListParams = {
  compagnieId?: string;
  dateDu?: string;
  dateAu?: string;
  search?: string;
  numeroDevis?: string;
  page?: number;
  size?: number;
};

export type ProductionRegisterParams = {
  typeDate: "EFFET" | "VALIDATION";
  dateDu: string;
  dateAu: string;
  brancheId?: string;
  compagnieId?: string;
  compagnieAssistanceId?: string;
  typeAssistance?: string;
  produitAssistanceId?: string;
  categorie?: string;
  typeContrat?: TypeContrat;
  statut?: "VALIDE" | "ANNULE";
  search?: string;
  sortBy?: string;
  sortDirection?: "asc" | "desc";
  page?: number;
  size?: number;
};

export const contractApi = {
  async listContrats(params: ContractListParams = {}) {
    return unwrap(
      await apiFetch<ApiResponse<PagedResponse<ContratListGroup>>>(
        `/api/v1/contrats${buildQueryString(params)}`
      )
    );
  },

  async searchProductionRegister(params: ProductionRegisterParams) {
    return unwrap(
      await apiFetch<ApiResponse<ProductionRegisterResponse>>(
        `/api/v1/contrats/registre-production${buildQueryString(params)}`
      )
    );
  },

  async exportProductionRegister(params: ProductionRegisterParams) {
    return apiFetchBlob(
      `/api/v1/contrats/registre-production/export${buildQueryString(params)}`
    );
  },

  async getContrat(contratId: string, params?: { mouvementId?: string | null }) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/${contratId}${buildQueryString({
          mouvementId: params?.mouvementId ?? undefined,
        })}`
      )
    );
  },

  async downloadFlottePolicyPdf(contratId: string, mouvementId?: string | null) {
    return apiFetchBlob(
      `/api/v1/contrats/${contratId}/police-flotte-pdf${buildQueryString({
        mouvementId: mouvementId ?? undefined,
      })}`
    );
  },

  async createRenouvellementDraft(
    contratId: string,
    modeTermeRenouvellement: "CABINET" | "COMPAGNIE"
  ) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/${contratId}/renouvellements/brouillon`,
        {
          method: "POST",
          body: JSON.stringify({ modeTermeRenouvellement }),
        }
      )
    );
  },

  async finalizeRenouvellementDraft(
    draftId: string,
    modeTermeRenouvellement: "CABINET" | "COMPAGNIE"
  ) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/renouvellements/${draftId}/finaliser`,
        {
          method: "POST",
          body: JSON.stringify({ modeTermeRenouvellement }),
        }
      )
    );
  },

  async downloadPreTermePdf(draftId: string, avecPrime: boolean) {
    return apiFetchBlob(
      `/api/v1/contrats/renouvellements/${draftId}/pre-terme-pdf${buildQueryString({ avecPrime })}`
    );
  },

  async deleteContrat(contratId: string) {
    return unwrap(
      await apiFetch<ApiResponse<void>>(`/api/v1/contrats/${contratId}`, {
        method: "DELETE",
      })
    );
  },

  async deleteMouvement(contratId: string, mouvementId: string) {
    return unwrap(
      await apiFetch<ApiResponse<void>>(
        `/api/v1/contrats/${contratId}/mouvements/${mouvementId}`,
        { method: "DELETE" }
      )
    );
  },

  async previewFinancialHistoryRecalculation(contratId: string) {
    return unwrap(
      await apiFetch<ApiResponse<FinancialHistoryRecalculation>>(
        `/api/v1/contrats/${contratId}/recalcul-financier/preview`
      )
    );
  },

  async applyFinancialHistoryRecalculation(contratId: string) {
    return unwrap(
      await apiFetch<ApiResponse<FinancialHistoryRecalculation>>(
        `/api/v1/contrats/${contratId}/recalcul-financier`,
        { method: "POST" }
      )
    );
  },

  async searchEcheancesAutomobile(params: {
    dateDu: string;
    dateAu: string;
    compagnieId?: string;
    typeContrat?: TypeContrat;
    search?: string;
    page?: number;
    size?: number;
  }) {
    return normalizeAutomobileEcheances(unwrap(
      await apiFetch<ApiResponse<EcheanceAutomobileResponse>>(
        `/api/v1/contrats/echeances/automobile${buildQueryString(params)}`
      )
    ));
  },

  async exportEcheancesAutomobile(params: {
    dateDu: string;
    dateAu: string;
    compagnieId?: string;
    typeContrat?: TypeContrat;
    search?: string;
  }) {
    return apiFetchBlob(
      `/api/v1/contrats/echeances/automobile/export${buildQueryString(params)}`
    );
  },

  async searchEcheancesAssistance(params: {
    dateDu: string;
    dateAu: string;
    compagnieId?: string;
    produitId?: string;
    typeAssistance?: string;
    search?: string;
    page?: number;
    size?: number;
  }) {
    return normalizeAssistanceEcheances(unwrap(
      await apiFetch<ApiResponse<EcheanceAssistanceResponse>>(
        `/api/v1/contrats/echeances/assistance${buildQueryString(params)}`
      )
    ));
  },

  async exportEcheancesAssistance(params: {
    dateDu: string;
    dateAu: string;
    compagnieId?: string;
    produitId?: string;
    typeAssistance?: string;
    search?: string;
  }) {
    return apiFetchBlob(
      `/api/v1/contrats/echeances/assistance/export${buildQueryString(params)}`
    );
  },

  async listProspections(params: ProspectionListParams = {}) {
    return unwrap(
      await apiFetch<ApiResponse<PagedResponse<ContratListItem>>>(
        `/api/v1/contrats/prospections${buildQueryString(params)}`
      )
    );
  },

  async convertProspection(
    contratId: string,
    request: {
      numeroPolice: string;
      vehicules?: { vehiculeId: string; numeroAttestation?: string }[];
      remorques?: { remorqueId: string; numeroAttestation?: string }[];
      assistances?: { assistanceId: string; numeroContratOuQuittance?: string }[];
    }
  ) {
    return unwrap(
      await apiFetch<ApiResponse<ContratSummary>>(
        `/api/v1/contrats/${contratId}/convertir-prospection`,
        { method: "POST", body: JSON.stringify(request) }
      )
    );
  },

  async downloadDevisPdf(
    contratId: string,
    filter?: { vehiculeIds?: string[]; remorqueIds?: string[]; usageIds?: string[] }
  ) {
    return apiFetchBlob(`/api/v1/contrats/${contratId}/devis-pdf`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(filter ?? {}),
    });
  },
};

function normalizeAutomobileEcheances(response: EcheanceAutomobileResponse): EcheanceAutomobileResponse {
  return {
    ...response,
    compagnieId: nullableId(response.compagnieId),
    rows: response.rows.map((row) => ({
      ...row,
      contratId: String(row.contratId),
      compagnieId: nullableId(row.compagnieId),
      preTermeDraftId: nullableId(row.preTermeDraftId),
    })),
  };
}

function normalizeAssistanceEcheances(response: EcheanceAssistanceResponse): EcheanceAssistanceResponse {
  return {
    ...response,
    compagnieId: nullableId(response.compagnieId),
    produitId: nullableId(response.produitId),
    rows: response.rows.map((row) => ({
      ...row,
      assistanceId: String(row.assistanceId),
      contratId: String(row.contratId),
      compagnieId: nullableId(row.compagnieId),
    })),
  };
}

function nullableId(value: string | number | null | undefined) {
  return value == null ? null : String(value);
}
