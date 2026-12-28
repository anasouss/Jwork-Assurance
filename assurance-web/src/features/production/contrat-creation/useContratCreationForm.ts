import { useCallback, useEffect, useEffectEvent, useMemo, useState, type Dispatch, type SetStateAction } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useNavigate, useSearchParams } from "react-router-dom";
import { useAuthStore } from "@/store/auth-store";
import { toast } from "@/lib/toast";
import { ApiError } from "@/lib/api/base";
import { attestationStockKeys, contractKeys } from "@/lib/query-keys";
import { clientApi } from "../api/clients";
import {
  contractCreationApi,
  type ContractDraftAuditOperation,
} from "../api/contract-creation";
import { contractServiceApi } from "../api/contract-services";
import { referenceApi } from "../api/references";
import { computeDateEcheanceFromCode, computeDateEcheanceFromMonths } from "../date";
import { coverageExpiration, periodesForUsage } from "../coverage-periods";
import { clientIdentityErrors, foreignResidence } from "../client-profile";
import { renewalReturnPath } from "../renewals/navigation";
import { contratSchema } from "../schemas";
import { emptyClient } from "../components/ClientSection";
import { emptyVehicule } from "../components/VehiculeSection";
import { validateValeurVenale } from "../utils/vehicle-validation";
import { hasUnsavedFleetPricing, requiresDraftTariffGridPreview } from "./tariff-grid-switch";
import type {
  AssistanceDraft,
  ClientInput,
  ContratSummary,
  CreateContratRequest,
  DraftContractSettingsPreview,
  GarantieInput,
  ModeSaisieGaranties,
  QuittanceInput,
  QuittancePreview,
  ReferenceOption,
  RemorqueInput,
  TypeContrat,
  VehiculeInput,
  TypePayeurPrime,
  ModeFacturationContrat,
} from "../types";

export type SavableContratSectionKey = "souscripteur" | "proprietaire" | "contrat" | "grille" | "vehicule" | "garanties";
export type ContratSectionKey = SavableContratSectionKey | "remorque" | "flotteTargets" | "quittances";
export type ContratTargetKey = { kind: "vehicule" | "remorque"; index: number };

export function useContratCreationForm(
  typeContrat: TypeContrat,
  draftId?: string,
  options?: { prospectionMode?: boolean; renewalMode?: boolean; initialCategorieClientId?: string }
) {
  const permissions = useAuthStore(state => state.user?.permissions ?? []);
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const initialCategorieClientId = options?.initialCategorieClientId;
  const [numeroPolice, setNumeroPolice] = useState("");
  const [libelleReleve, setLibelleReleve] = useState("");
  const [numeroAttestation, setNumeroAttestation] = useState("");
  const [numeroAttestationInitiale, setNumeroAttestationInitiale] = useState("");
  const [compagnieAssuranceId, setCompagnieAssuranceId] = useState("");
  const [conventionId, setConventionId] = useState("");
  const [usageId, setUsageId] = useState("");
  const [grilleTarifaireId, setGrilleTarifaireId] = useState("");
  const [pendingGrilleTarifaireId, setPendingGrilleTarifaireId] = useState<string | null>(null);
  const [dateEffet, setDateEffet] = useState<string | undefined>();
  const [dateEcheance, setDateEcheance] = useState<string | undefined>();
  const [typeRenouvellement, setTypeRenouvellement] = useState<"renouvelable" | "ferme">("renouvelable");
  const [periodeCouverture, setPeriodeCouverture] = useState("");
  const [modeTermeRenouvellement, setModeTermeRenouvellement] = useState<"CABINET" | "COMPAGNIE">("CABINET");
  const [echeance, setEcheance] = useState<string | undefined>();
  const [modeReglement, setModeReglement] = useState("bureau");
  const [numeroBonCommande, setNumeroBonCommande] = useState("");
  const [montantBulletin, setMontantBulletin] = useState("");
  const [typePayeurPrime, setTypePayeurPrime] = useState<TypePayeurPrime>("SOUSCRIPTEUR");
  const [payeurPrimeClientId, setPayeurPrimeClientId] = useState("");
  const [groupeFacturationId, setGroupeFacturationId] = useState("");
  const [modeFacturation, setModeFacturation] = useState<ModeFacturationContrat>("DIRECTE");
  const [fractionnement, setFractionnement] = useState<CreateContratRequest["fractionnement"]>("ANNUEL");
  const [crmPartage, setCrmPartage] = useState(false);
  const [crmPartageValeur, setCrmPartageValeur] = useState("");
  const [tauxRc, setTauxRc] = useState("");
  const [reductionSaharienne, setReductionSaharienne] = useState(false);
  const [justificatifSahara, setJustificatifSahara] = useState("");
  const [assistanceEnabled, setAssistanceEnabled] = useState(false);
  const [assistanceDraft, setAssistanceDraft] = useState<AssistanceDraft>({ enabled: false });
  const [targetAssistances, setTargetAssistances] = useState<Record<string, AssistanceDraft>>({});
  const [saisiePrimeNette, setSaisiePrimeNette] = useState(false);
  const [clients, setClientsState] = useState<ClientInput[]>(() => initialClients(initialCategorieClientId));
  const setClients = useCallback<Dispatch<SetStateAction<ClientInput[]>>>((next) => {
    setClientsState((current) => withInitialCategorieClient(
      typeof next === "function" ? next(current) : next,
      initialCategorieClientId
    ));
  }, [initialCategorieClientId]);
  const [vehicules, setVehicules] = useState<VehiculeInput[]>(() => typeContrat === "FLOTTE" ? [] : [emptyVehicule()]);
  const [remorques, setRemorques] = useState<RemorqueInput[]>([]);
  const [garanties, setGaranties] = useState<GarantieInput[]>([]);
  const [quittances, setQuittances] = useState<QuittanceInput[]>(defaultQuittanceLines());
  const [preview, setPreview] = useState<QuittancePreview | null>(null);
  const [targetPreview, setTargetPreview] = useState<QuittancePreview | null>(null);
  const [creationSuccess, setCreationSuccess] = useState<ContratSummary | null>(null);
  const [validationErrors, setValidationErrors] = useState<Record<string, string>>({});
  const [savedSections, setSavedSections] = useState<Partial<Record<SavableContratSectionKey, boolean>>>({});
  const [hydratedDraftId, setHydratedDraftId] = useState<string | null>(null);

  const refs = {
    usages: useReference("usages"),
    marques: useReference("marques"),
    carrosseries: useReference("carrosseries"),
    categoriesTransport: useReference("categories-transport"),
    sousClasses: useReference("sous-classes"),
    tarifsUsage: useReference("tarifs-usage", typeContrat === "FLOTTE" ? undefined : {
      compagnieAssuranceId: compagnieAssuranceId || undefined,
      dateReference: dateEffet,
    }),
    garanties: useReference("garanties"),
    compagnies: useReference("compagnies-assurance/production"),
    conventions: useReference("conventions"),
    grilles: useReference("grilles-tarifaires"),
    villes: useReference("villes"),
    categoriesClient: useReference("categories-client"),
  };

  const draftQuery = useQuery({
    queryKey: ["contrat-draft", draftId],
    queryFn: () => contractCreationApi.getContratDraft(draftId ?? ""),
    enabled: Boolean(draftId),
  });

  const assistanceContext = useQuery({
    queryKey: ["contrat-draft", draftId, "assistance-context", dateEffet],
    queryFn: () => contractServiceApi.getAssistanceContext(draftId ?? "", {
      dateSouscription: dateEffet,
    }),
    enabled: Boolean(draftId),
  });

  const selectedConvention = useMemo(
    () => refs.conventions.data?.find((item) => item.id === conventionId) ?? null,
    [conventionId, refs.conventions.data]
  );

  const conventionUsageIds = useMemo(
    () => referenceStringArray(selectedConvention, "usageIds"),
    [selectedConvention]
  );
  const categorieClientId = useMemo(() => {
    const proprietaire = clients.find((client) => client.role === "PROPRIETAIRE")?.client.categorieClientId;
    const souscripteur = clients.find((client) => client.role === "SOUSCRIPTEUR")?.client.categorieClientId;
    const persistedCategory = idString(draftQuery.data?.categorieClientId) || initialCategorieClientId || "";
    return typeContrat === "FLOTTE"
      ? proprietaire || souscripteur || persistedCategory
      : souscripteur || persistedCategory;
  }, [clients, draftQuery.data?.categorieClientId, initialCategorieClientId, typeContrat]);
  const selectedCategorieClient = useMemo(
    () => refs.categoriesClient.data?.find((item) => item.id === categorieClientId) ?? null,
    [categorieClientId, refs.categoriesClient.data]
  );
  const groupeUsageAttestationCode = String(selectedCategorieClient?.groupeUsageAttestationCode ?? "") || undefined;
  const isFlotteLocationCategory = typeContrat === "FLOTTE" && String(selectedCategorieClient?.code ?? "").trim().toUpperCase() === "LOCATION";
  const categorieUsageIds = useMemo(
    () => referenceStringArray(selectedCategorieClient, "usageIds"),
    [selectedCategorieClient]
  );
  const persistedFleetUsageIds = useMemo(() => new Set([
    ...(draftQuery.data?.vehicules ?? []).map((vehicule) => idString(vehicule.usageId)),
    ...(draftQuery.data?.remorques ?? []).map((remorque) => idString(remorque.usageId)),
  ].filter(Boolean)), [draftQuery.data?.remorques, draftQuery.data?.vehicules]);
  const preservePersistedFleetUsages = typeContrat === "FLOTTE"
    && Boolean(categorieClientId)
    && categorieClientId === idString(draftQuery.data?.categorieClientId);

  const availableUsages = useMemo(() => {
    const usages = refs.usages.data ?? [];
    if (typeContrat === "FLOTTE" || typeContrat === "PARTICULIER") {
      if (!categorieClientId) return [];
      if (categorieUsageIds.length === 0) return usages;
      const allowedIds = new Set(categorieUsageIds);
      return usages.filter((usage) => allowedIds.has(usage.id)
        || (preservePersistedFleetUsages && persistedFleetUsageIds.has(usage.id)));
    }
    if (typeContrat !== "CONVENTION") {
      return usages;
    }
    if (!conventionId || !selectedConvention) {
      return [];
    }
    const allowedIds = new Set(conventionUsageIds);
    return usages.filter((usage) => allowedIds.has(usage.id));
  }, [
    categorieClientId,
    categorieUsageIds,
    conventionId,
    conventionUsageIds,
    persistedFleetUsageIds,
    preservePersistedFleetUsages,
    refs.usages.data,
    selectedConvention,
    typeContrat,
  ]);

  const selectedUsage = useMemo(
    () => availableUsages.find((usage) => usage.id === usageId),
    [availableUsages, usageId]
  );
  const selectedSousClasse = useMemo(() => {
    const code = vehicules[0]?.sousClasse;
    return refs.sousClasses.data?.find((item) => (item.code ?? item.libelle) === code);
  }, [refs.sousClasses.data, vehicules]);
  const requireDriverDetails = !(
    typeContrat === "CONVENTION"
    && selectedUsage?.bySousClasse
    && !selectedSousClasse?.conducteurPermisRequis
  );
  const requireDriverPermitValidity = requireDriverDetails
    && typeContrat !== "FLOTTE"
    && !options?.prospectionMode;

  useEffect(() => {
    if (typeContrat !== "CONVENTION" || !usageId || !selectedConvention) {
      return;
    }
    if (conventionUsageIds.includes(usageId)) {
      return;
    }
    setUsageId("");
    setVehicules((current) => current.map((vehicule) => ({ ...vehicule, usageId: "" })));
    setRemorques((current) => current.map((remorque) => ({ ...remorque, usageId: "" })));
  }, [conventionUsageIds, selectedConvention, typeContrat, usageId]);

  useEffect(() => {
    if (typeContrat !== "FLOTTE" && typeContrat !== "PARTICULIER") {
      return;
    }
    if (!categorieClientId) {
      setUsageId("");
      setVehicules((current) => current.map((vehicule) => ({ ...vehicule, usageId: "" })));
      setRemorques((current) => current.map((remorque) => ({ ...remorque, usageId: "" })));
      return;
    }
    if (!selectedCategorieClient) return;
    if (categorieUsageIds.length === 0) return;
    const allowedIds = new Set(categorieUsageIds);
    if (preservePersistedFleetUsages) {
      persistedFleetUsageIds.forEach((id) => allowedIds.add(id));
    }
    if (usageId && !allowedIds.has(usageId)) {
      setUsageId("");
    }
    setVehicules((current) => {
      const next = current.map((vehicule) => (
        vehicule.usageId && !allowedIds.has(vehicule.usageId) ? { ...vehicule, usageId: "" } : vehicule
      ));
      return next.some((vehicule, index) => vehicule.usageId !== current[index]?.usageId) ? next : current;
    });
    setRemorques((current) => {
      const next = current.map((remorque) => (
        remorque.usageId && !allowedIds.has(remorque.usageId) ? { ...remorque, usageId: "" } : remorque
      ));
      return next.some((remorque, index) => remorque.usageId !== current[index]?.usageId) ? next : current;
    });
  }, [
    categorieClientId,
    categorieUsageIds,
    persistedFleetUsageIds,
    preservePersistedFleetUsages,
    selectedCategorieClient,
    typeContrat,
    usageId,
  ]);

  const grilleUsageFilter = typeContrat === "CONVENTION" ? usageId : undefined;
  const selectedConventionTypeEcheance = selectedConvention?.typeEcheance;
  const selectedConventionEcheance = typeof selectedConvention?.echeance === "string" ? selectedConvention.echeance : undefined;
  const conventionHasFixedEcheance = typeContrat === "CONVENTION" && selectedConventionTypeEcheance === "A_ECHEANCE";
  const conventionUsesPeriodicite = typeContrat === "CONVENTION" && selectedConventionTypeEcheance === "DATE_A_DATE";
  const fermeUniquement = Boolean(selectedUsage?.fermeUniquement);
  const periodesAutorisees = periodesForUsage(selectedUsage);
  const hasCoveragePeriods = periodesAutorisees.length > 0;
  const effectivePeriodeCouverture = periodesAutorisees.some((periode) => periode.value === periodeCouverture)
    ? periodeCouverture : periodesAutorisees[0]?.value;
  const effectiveTypeRenouvellement = fermeUniquement ? "ferme" : typeRenouvellement;
  const effectiveEcheance = typeContrat === "CONVENTION" && selectedConventionTypeEcheance === "A_ECHEANCE"
    ? selectedConventionEcheance
    : echeance;
  const showContractEcheance = !hasCoveragePeriods && effectiveTypeRenouvellement === "renouvelable"
    && (typeContrat === "CONVENTION"
      ? conventionHasFixedEcheance
      : typeContrat === "FLOTTE" || fractionnement === "ANNUEL");
  const lockDateEcheance = showContractEcheance || conventionUsesPeriodicite || hasCoveragePeriods;

  const lignesGrille = useQuery({
    queryKey: ["lignes-grille", grilleTarifaireId, grilleUsageFilter],
    queryFn: () => referenceApi.pricingLines({ grilleId: grilleTarifaireId, usageId: grilleUsageFilter }),
    enabled: Boolean(grilleTarifaireId),
  });

  const groupesClients = useQuery({
    queryKey: ["groupes-clients"],
    queryFn: clientApi.listGroupesClients,
    staleTime: 60_000,
  });

  const formulesPersonne = useQuery({
    queryKey: ["formules-garantie-personne", grilleTarifaireId, grilleUsageFilter],
    queryFn: () => referenceApi.personGuaranteeFormulas({ grilleId: grilleTarifaireId, usageId: grilleUsageFilter }),
    enabled: Boolean(grilleTarifaireId),
  });

  const correctionMode = String(draftQuery.data?.statut ?? "").toUpperCase() === "ACTIVE"
    && !draftQuery.data?.prospection
    && !draftQuery.data?.brouillon;
  const canEditForm = !draftId ? permissions.includes("contrat:create")
    : correctionMode ? permissions.includes("contrat:update")
    : draftQuery.data?.contratOrigineId ? permissions.includes("contrat:renew")
    : permissions.includes("contrat:create") || permissions.includes("contrat:update");
  const correctionBlocked = correctionMode && (draftQuery.data?.mouvements ?? []).some((movement) => {
    const code = String(movement.code ?? "").trim().toUpperCase();
    const status = String(movement.statut ?? "").trim().toUpperCase();
    return status === "VALIDE" && code !== "AN" && code !== "REN";
  });

  useEffect(() => {
    const draft = draftQuery.data;
    if (!draftId || !draft || hydratedDraftId === draftId) {
      return;
    }
    const hydrated = hydrateDraft(draft);
    setNumeroPolice(hydrated.numeroPolice);
    setLibelleReleve(hydrated.libelleReleve);
    setNumeroAttestation(hydrated.numeroAttestation);
    setNumeroAttestationInitiale(hydrated.numeroAttestation);
    setCompagnieAssuranceId(hydrated.compagnieAssuranceId);
    setConventionId(hydrated.conventionId);
    setUsageId(hydrated.usageId);
    setGrilleTarifaireId(hydrated.grilleTarifaireId);
    setDateEffet(hydrated.dateEffet);
    setDateEcheance(hydrated.dateEcheance);
    setTypeRenouvellement(hydrated.typeRenouvellement);
    setPeriodeCouverture(draft.periodicite ?? "");
    setModeTermeRenouvellement(hydrated.modeTermeRenouvellement);
    setEcheance(hydrated.echeance);
    setModeReglement(hydrated.modeReglement);
    setNumeroBonCommande(hydrated.numeroBonCommande);
    setMontantBulletin(hydrated.montantBulletin);
    setTypePayeurPrime(hydrated.typePayeurPrime);
    setPayeurPrimeClientId(hydrated.payeurPrimeClientId);
    setGroupeFacturationId(hydrated.groupeFacturationId);
    setModeFacturation(hydrated.modeFacturation);
    setFractionnement(hydrated.fractionnement);
    setCrmPartage(hydrated.crmPartage);
    setCrmPartageValeur(hydrated.crmPartageValeur);
    setTauxRc(hydrated.tauxRc);
    setReductionSaharienne(hydrated.reductionSaharienne);
    setJustificatifSahara(hydrated.justificatifSahara);
    setAssistanceEnabled(hydrated.assistanceEnabled);
    setAssistanceDraft(hydrated.assistanceDraft);
    setTargetAssistances(hydrated.targetAssistances);
    setSaisiePrimeNette(hydrated.saisiePrimeNette);
    setClients(withInitialCategorieClient(hydrated.clients, initialCategorieClientId));
    setVehicules(hydrated.vehicules);
    setRemorques(hydrated.remorques);
    setGaranties(hydrated.garanties);
    setQuittances(hydrated.quittances);
    setPreview(hydrated.preview);
    setTargetPreview(hydrated.targetPreview);
    setHydratedDraftId(draftId);
  }, [draftId, draftQuery.data, hydratedDraftId, initialCategorieClientId]);

  const initialLoading = Boolean(draftId) && (
    draftQuery.isLoading
    || (!draftQuery.isError && hydratedDraftId !== draftId)
    || Object.values(refs).some((query) => query.isLoading)
    || groupesClients.isLoading
    || lignesGrille.isLoading
    || formulesPersonne.isLoading
  );

  useEffect(() => {
    if (!isFlotteLocationCategory && tauxRc) {
      setTauxRc("");
    }
  }, [isFlotteLocationCategory, tauxRc]);

  useEffect(() => {
    if (typeContrat === "FLOTTE") return;
    const garantiesReference = refs.garanties.data ?? [];
    const mandatory = garantiesReference.filter((garantie) => garantie.responsabiliteCivile);
    if (mandatory.length === 0) {
      return;
    }
    setGaranties((current) => {
      const existingIds = new Set(current.map((item) => item.garantieId));
      const missing = mandatory.filter((garantie) => !existingIds.has(garantie.id));
      if (missing.length === 0) {
        return current;
      }
      return [
        ...current,
        ...missing.map((garantie) => ({
          garantieId: garantie.id,
          vehiculeIndex: String(garantie.typeGarantie ?? "VEHICULE") === "VEHICULE" ? 0 : undefined,
          modeSelectionne: String(garantie.modeParDefaut ?? "TAUX"),
          sourceValeurSelectionnee: String(garantie.sourceValeurParDefaut ?? "AUCUNE"),
        })),
      ];
    });
  }, [refs.garanties.data, typeContrat]);

  const modeSaisieGaranties: ModeSaisieGaranties = typeContrat === "PARTICULIER"
    ? saisiePrimeNette ? "MANUELLE_AVEC_PRIME_NETTE" : "MANUELLE"
    : "AUTOMATIQUE_GRILLE";
  const contractUsageFallback = typeContrat === "FLOTTE" ? "" : usageId;
  const isConventionInvoice = typeContrat === "CONVENTION" && modeReglement === "facture";
  const effectiveModeFacturation: ModeFacturationContrat = isConventionInvoice || !groupeFacturationId
    ? "DIRECTE"
    : typePayeurPrime === "TRESORERIE_GROUPE"
      ? "CONSOLIDEE_GROUPE"
      : modeFacturation;

  const request = useMemo<CreateContratRequest>(() => ({
    typeContrat,
    numeroPolice,
    libelleReleve: emptyToUndefined(libelleReleve),
    numeroAttestation: typeContrat === "FLOTTE" ? undefined : numeroAttestation,
    compagnieAssuranceId: emptyToUndefined(compagnieAssuranceId),
    conventionId: typeContrat === "CONVENTION" ? emptyToUndefined(conventionId) : undefined,
    usageId: typeContrat === "FLOTTE" ? undefined : emptyToUndefined(usageId),
    grilleTarifaireId: typeContrat === "PARTICULIER" ? undefined : emptyToUndefined(grilleTarifaireId),
    dateEffet,
    dateEcheance,
    echeance: showContractEcheance ? effectiveEcheance : undefined,
    typeRenouvellement: effectiveTypeRenouvellement,
    modeTermeRenouvellement: options?.renewalMode ? modeTermeRenouvellement : undefined,
    periodicite: hasCoveragePeriods ? effectivePeriodeCouverture : periodiciteFromFractionnement(fractionnement),
    modeReglement: typeContrat === "CONVENTION" ? modeReglement : undefined,
    numeroBonCommande: typeContrat === "CONVENTION" && modeReglement === "facture" ? emptyToUndefined(numeroBonCommande) : undefined,
    montantBulletin: typeContrat === "CONVENTION" && modeReglement === "facture" ? positiveNumberOrUndefined(montantBulletin) : undefined,
    typePayeurPrime: isConventionInvoice ? "SOUSCRIPTEUR" : typePayeurPrime,
    payeurPrimeClientId: !isConventionInvoice && (typePayeurPrime === "MEMBRE_GROUPE" || typePayeurPrime === "TIERS_MANDATE")
      ? emptyToUndefined(payeurPrimeClientId)
      : undefined,
    groupeFacturationId: isConventionInvoice ? undefined : emptyToUndefined(groupeFacturationId),
    modeFacturation: effectiveModeFacturation,
    fractionnement,
    modeSaisieGaranties,
    saisiePrimeNette: typeContrat === "PARTICULIER" ? saisiePrimeNette : false,
    nombreVehicules: vehicules.length,
    nombreRemorques: typeContrat === "PARTICULIER" ? 0 : remorques.length,
    prospection: Boolean(options?.prospectionMode),
    assistance: assistanceEnabled || assistanceDraft.enabled,
    assistances: typeContrat === "FLOTTE"
      ? Object.entries(targetAssistances).flatMap(([key, assistance]) => {
          const [kind, indexText] = key.split(":");
          const vehiculeIndex = Number(indexText);
          return kind === "vehicule" && Number.isInteger(vehiculeIndex)
            ? assistanceRequestInput(assistance, vehiculeIndex, !options?.prospectionMode)
            : [];
        })
      : assistanceRequestInput(assistanceDraft, 0, !options?.prospectionMode),
    crmPartage: typeContrat === "FLOTTE" ? crmPartage : false,
    crmPartageValeur: typeContrat === "FLOTTE" && crmPartage ? crmPartageValeur : undefined,
    tauxRc: isFlotteLocationCategory ? positiveNumberOrUndefined(tauxRc) : undefined,
    reductionSaharienne,
    justificatifSahara: reductionSaharienne ? emptyToUndefined(justificatifSahara) : undefined,
    clients: clients.filter(shouldPersistClientInput).map((client) => {
      const safeClient = { ...client.client } as ClientInput["client"] & { agenceId?: string };
      delete safeClient.agenceId;
      return {
        ...client,
        client: {
          ...safeClient,
          telephone: principalTelephone(client.client.telephones),
          telephones: (client.client.telephones ?? []).filter((telephone) => telephone.numero.trim()),
        },
      };
    }),
    vehicules: vehicules.map((source) => {
      const vehicule = { ...source };
      delete vehicule.numeroAttestationInitiale;
      return {
        ...vehicule,
        coefficientProrata: undefined,
        usageId: vehicule.usageId || contractUsageFallback || undefined,
        dateEffet,
        dateEcheance,
        crm: typeContrat === "FLOTTE" && crmPartage ? crmPartageValeur : vehicule.crm,
      };
    }),
    remorques: typeContrat === "PARTICULIER"
      ? []
      : remorques.map((source) => {
          const remorque = { ...source };
          delete remorque.numeroAttestationInitiale;
          return {
            ...remorque,
            coefficientProrata: undefined,
            usageId: remorque.usageId || contractUsageFallback || undefined,
            dateEffet,
            dateEcheance,
          };
        }),
    garanties: typeContrat === "PARTICULIER"
      ? garanties.filter((garantie) => garantie.remorqueIndex == null)
      : garanties,
    quittances: typeContrat === "PARTICULIER"
      ? quittances.map((ligne) => ({
          ...ligne,
          primeTotale: totalLine(ligne),
        }))
      : undefined,
  }), [
    typeContrat,
    numeroPolice,
    libelleReleve,
    numeroAttestation,
    compagnieAssuranceId,
    conventionId,
    usageId,
    contractUsageFallback,
    grilleTarifaireId,
    dateEffet,
    dateEcheance,
    effectiveEcheance,
    showContractEcheance,
    typeRenouvellement,
    effectiveTypeRenouvellement,
    hasCoveragePeriods,
    effectivePeriodeCouverture,
    modeTermeRenouvellement,
    modeReglement,
    isConventionInvoice,
    effectiveModeFacturation,
    numeroBonCommande,
    montantBulletin,
    typePayeurPrime,
    payeurPrimeClientId,
    groupeFacturationId,
    modeFacturation,
    fractionnement,
    crmPartage,
    crmPartageValeur,
    isFlotteLocationCategory,
    tauxRc,
    reductionSaharienne,
    justificatifSahara,
    assistanceEnabled,
    assistanceDraft,
    targetAssistances,
    modeSaisieGaranties,
    saisiePrimeNette,
    vehicules,
    remorques,
    clients,
    garanties,
    quittances,
    options?.prospectionMode,
    options?.renewalMode,
  ]);

  useEffect(() => {
    setValidationErrors((current) => {
      const today = dateOnly(new Date());
      const next = Object.fromEntries(
        Object.entries(current).filter(([key]) => !isValidationErrorResolved(key, request, today))
      );
      return Object.keys(next).length === Object.keys(current).length ? current : next;
    });
  }, [request]);

  const previewMutation = useMutation({
    mutationFn: contractCreationApi.previewQuittance,
    onSuccess: (data) => {
      setPreview((current) => preservePreviewAssistances(
        data,
        current,
        assistanceEnabled || assistanceDraft.enabled
      ));
      setTargetPreview(null);
    },
    onError: (error) => toast.error(error instanceof Error ? error.message : "Prévisualisation impossible"),
  });

  const targetPreviewMutation = useMutation({
    mutationFn: contractCreationApi.previewQuittance,
    onSuccess: setTargetPreview,
    onError: (error) => toast.error(error instanceof Error ? error.message : "Calcul impossible"),
  });

  const autoPreviewMutation = useMutation({
    mutationFn: contractCreationApi.previewQuittance,
    onSuccess: (data) => {
      setPreview((current) => preservePreviewAssistances(
        data,
        current,
        assistanceEnabled || assistanceDraft.enabled
      ));
      setTargetPreview(null);
    },
    onError: () => setPreview(null),
  });
  const runAutoPreview = useEffectEvent((payload: CreateContratRequest) => {
    autoPreviewMutation.mutate(payload);
  });

  const createMutation = useMutation({
    mutationFn: (payload: CreateContratRequest) => {
      if (draftId && options?.renewalMode) {
        return contractCreationApi.updateContratDraft(draftId, payload);
      }
      return draftId
        ? contractCreationApi.finalizeContratDraft(draftId, payload)
        : contractCreationApi.createContrat(payload);
    },
    onSuccess: async (contrat) => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: contractKeys.all }),
        queryClient.invalidateQueries({ queryKey: attestationStockKeys.all }),
      ]);
      if (draftId) {
        await queryClient.invalidateQueries({ queryKey: ["contrat-draft", draftId] });
      }
      if (options?.prospectionMode) {
        toast.success("Devis créé");
        navigate("/app/production/prospection");
        return;
      }
      if (correctionMode) {
        toast.success("Contrat modifié");
        navigate("/app/production/contrats");
        return;
      }
      if (options?.renewalMode) {
        toast.success("Brouillon de renouvellement enregistré");
        navigate(renewalReturnPath(searchParams.get("returnTo")));
        return;
      }
      setCreationSuccess(contrat);
    },
    onError: (error) => {
      if (error instanceof ApiError && error.code === "CONTRACT_INITIAL_MOVEMENT_CORRECTION_BLOCKED") {
        return;
      }
      toast.error(error instanceof Error
      ? error.message
      : options?.renewalMode
        ? "Enregistrement du brouillon de renouvellement impossible"
        : correctionMode
          ? "Modification impossible"
          : "Création impossible");
    },
  });

  const saveDraftMutation = useMutation({
    mutationFn: async (input:
      | { payload: CreateContratRequest; auditOperation?: ContractDraftAuditOperation }
      | { grilleTarifaireId: string },
    ) => {
      if (!draftId) {
        throw new Error("Brouillon introuvable pour enregistrer cette section");
      }
      if ("grilleTarifaireId" in input) {
        return contractCreationApi.selectDraftTariffGrid(draftId, input.grilleTarifaireId);
      }
      const { payload, auditOperation = "CONTRACT_DRAFT_UPDATED" } = input;
      const draft = await contractCreationApi.updateContratDraft(draftId, payload, auditOperation);
      if (typeContrat === "FLOTTE") {
        return draft;
      }
      if (assistanceDraft.enabled
          && (!assistanceDraft.compagnieAssistanceId || !assistanceDraft.produitAssistanceId)) {
        return draft;
      }
      return syncDraftVehiculeAssistance(
        draftId,
        draft,
        { kind: "vehicule", index: 0 },
        assistanceDraft,
        !options?.prospectionMode
      );
    },
    onSuccess: async (draft, input) => {
      if ("grilleTarifaireId" in input) {
        queryClient.setQueryData(["contrat-draft", draftId], draft);
      }
      await queryClient.invalidateQueries({ queryKey: ["contrat-draft", draftId] });
    },
    onError: (error) => toast.error(error instanceof Error ? error.message : "Enregistrement impossible"),
  });

  type SettingsSave = { id: string; payload: CreateContratRequest; onSaved?: () => void };
  const [settingsReview, setSettingsReview] = useState<SettingsSave>();
  const savedSettingsDraft = draftQuery.data;
  const reviewDraftSettings = savedSettingsDraft?.statut === "DRAFT" && hasSavedContractTargets(savedSettingsDraft);
  const selectContractSettingsGrid = Boolean(reviewDraftSettings && typeContrat !== "PARTICULIER"
    && (compagnieAssuranceId !== idString(savedSettingsDraft?.compagnieAssuranceId)
      || conventionId !== idString(savedSettingsDraft?.conventionId)));
  const applySettings = useMutation({
    mutationFn: ({ save, preview }: { save: SettingsSave; preview: DraftContractSettingsPreview }) =>
      contractCreationApi.applyDraftSettings(save.id, save.payload, preview.empreinte),
    onSuccess: async (draft, { save }) => {
      const hydrated = hydrateDraft(draft);
      setDateEffet(hydrated.dateEffet);
      setDateEcheance(hydrated.dateEcheance);
      setEcheance(hydrated.echeance);
      setGrilleTarifaireId(hydrated.grilleTarifaireId);
      setCrmPartage(hydrated.crmPartage);
      setCrmPartageValeur(hydrated.crmPartageValeur);
      setVehicules((current) => current.map((vehicle) => {
        const saved = hydrated.vehicules.find((item) => item.vehiculeId === vehicle.vehiculeId);
        return saved ? { ...vehicle, crm: saved.crm, dateEffet: saved.dateEffet, dateEcheance: saved.dateEcheance } : vehicle;
      }));
      setRemorques((current) => current.map((trailer) => {
        const saved = hydrated.remorques.find((item) => item.remorqueId === trailer.remorqueId);
        return saved ? { ...trailer, dateEffet: saved.dateEffet, dateEcheance: saved.dateEcheance } : trailer;
      }));
      setGaranties(hydrated.garanties);
      setPreview(hydrated.preview);
      setTargetPreview(hydrated.targetPreview);
      queryClient.setQueryData(["contrat-draft", save.id], draft);
      await queryClient.invalidateQueries({ queryKey: ["contrat-draft", save.id] });
      await queryClient.invalidateQueries({ queryKey: contractKeys.all });
      setSavedSections((current) => ({ ...current, contrat: true }));
      setSettingsReview(undefined);
      save.onSaved?.();
      toast.success("Contrat enregistré");
    },
  });
  const previewSettings = useMutation({
    mutationFn: (save: SettingsSave) => contractCreationApi.previewDraftSettings(save.id, save.payload),
    onSuccess: (preview, save) => {
      if (!preview.confirmationRequise) {
        applySettings.mutate({ save, preview });
      }
    },
  });

  const saveTargetDraftMutation = useMutation({
    mutationFn: async ({ target, part }: { target: ContratTargetKey; part: "info" | "garanties" }) => {
      if (!draftId) {
        throw new Error("Brouillon introuvable pour enregistrer cette section");
      }
      if (target.kind === "vehicule" && part === "info") {
        return contractCreationApi.saveDraftVehicule(draftId, target.index, request.vehicules[target.index]);
      }
      if (target.kind === "vehicule") {
        const draft = await contractCreationApi.saveDraftVehiculeGaranties(draftId, target.index, targetGaranties(request.garanties, target));
        return syncDraftVehiculeAssistance(
          draftId,
          draft,
          target,
          targetAssistances[targetKey(target)],
          !options?.prospectionMode
        );
      }
      if (part === "info") {
        return contractCreationApi.saveDraftRemorque(draftId, target.index, request.remorques[target.index]);
      }
      return contractCreationApi.saveDraftRemorqueGaranties(draftId, target.index, targetGaranties(request.garanties, target));
    },
    onSuccess: async (draft, variables) => {
      await queryClient.invalidateQueries({ queryKey: ["contrat-draft", draftId] });
      const hydrated = hydrateDraft(draft);
      if (variables.part === "garanties") {
        setTargetAssistances(hydrated.targetAssistances);
      }
      if (variables.target.kind === "vehicule") {
        const saved = draft.vehicules?.[variables.target.index];
        if (saved?.vehiculeId != null) {
          setVehicules((current) => current.map((vehicule, index) => (
            index === variables.target.index ? { ...vehicule, vehiculeId: saved.vehiculeId } : vehicule
          )));
        }
      } else {
        const saved = draft.remorques?.[variables.target.index];
        if (saved?.remorqueId != null) {
          setRemorques((current) => current.map((remorque, index) => (
            index === variables.target.index ? { ...remorque, remorqueId: saved.remorqueId } : remorque
          )));
        }
      }
      const savedTargetGaranties = targetGaranties(hydrated.garanties, variables.target);
      setGaranties((current) => [
        ...current.filter((garantie) => !isTargetGarantie(garantie, variables.target)),
        ...savedTargetGaranties,
      ]);
      setPreview(hydrated.preview);
      setTargetPreview(hydrated.targetPreview);
    },
    onError: (error) => toast.error(error instanceof Error ? error.message : "Enregistrement impossible"),
  });

  const hasUnsavedTariffChanges = () => {
    const saved = draftQuery.data;
    if (!saved) return true;
    const hydrated = hydrateDraft(saved);
    return hasUnsavedFleetPricing({ vehicules, remorques, garanties }, hydrated)
      || dateEffet !== hydrated.dateEffet || dateEcheance !== hydrated.dateEcheance
      || compagnieAssuranceId !== hydrated.compagnieAssuranceId
      || crmPartage !== hydrated.crmPartage || crmPartageValeur !== hydrated.crmPartageValeur
      || tauxRc !== hydrated.tauxRc || reductionSaharienne !== hydrated.reductionSaharienne;
  };

  const tariffRecalculationPreviewQuery = useQuery({
    queryKey: ["contrat-draft", draftId, "tariff-recalculation-preview", pendingGrilleTarifaireId ?? grilleTarifaireId],
    queryFn: () => contractCreationApi.previewDraftTariffRecalculation(draftId ?? "", pendingGrilleTarifaireId ?? undefined),
    enabled: Boolean(
      draftId
      && canEditForm
      && typeContrat === "FLOTTE"
      && !saveDraftMutation.isPending
      && (pendingGrilleTarifaireId || (requiresDraftTariffGridPreview(draftQuery.data) && grilleTarifaireId
        && idString(draftQuery.data?.grilleTarifaireId) === grilleTarifaireId
        && (draftQuery.data?.garanties?.length ?? 0) > 0))
    ),
    retry: false,
  });

  const tariffRecalculationMutation = useMutation({
    mutationFn: async () => {
      if (!draftId) {
        throw new Error("Brouillon introuvable");
      }
      if (hasUnsavedTariffChanges() || saveTargetDraftMutation.isPending || saveDraftMutation.isPending) {
        throw new Error("Enregistrez les informations et garanties modifiées avant de recalculer les tarifs.");
      }
      const calculation = tariffRecalculationPreviewQuery.data;
      if (!calculation?.empreinte || tariffRecalculationPreviewQuery.isFetching
        || tariffRecalculationPreviewQuery.isError
        || calculation.grilleCibleId !== (pendingGrilleTarifaireId ?? grilleTarifaireId)) {
        throw new Error("Actualisez la prévisualisation avant de confirmer.");
      }
      return contractCreationApi.applyDraftTariffRecalculation(draftId, {
        grilleTarifaireId: pendingGrilleTarifaireId ?? undefined,
        empreinte: calculation.empreinte,
      });
    },
    onSuccess: async (draft) => {
      const hydrated = hydrateDraft(draft);
      setGrilleTarifaireId(hydrated.grilleTarifaireId);
      setPendingGrilleTarifaireId(null);
      setSavedSections((current) => ({ ...current, grille: true }));
      setGaranties(hydrated.garanties);
      setPreview(hydrated.preview);
      setTargetPreview(null);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["contrat-draft", draftId] }),
        queryClient.invalidateQueries({ queryKey: ["lignes-grille"] }),
        queryClient.invalidateQueries({ queryKey: ["formules-garantie-personne"] }),
        queryClient.invalidateQueries({ queryKey: ["referentiel", "tarifs-usage"] }),
      ]);
    },
    onError: (error) => {
      toast.error(error instanceof Error ? error.message : "Recalcul impossible");
      void tariffRecalculationPreviewQuery.refetch();
    },
  });

  const validateRequiredGuaranteePrimes = (errors: Record<string, string>) => {
    if (typeContrat !== "PARTICULIER" || !request.saisiePrimeNette) {
      return;
    }
    request.garanties.forEach((garantie, index) => {
      const reference = refs.garanties.data?.find((item) => item.id === garantie.garantieId);
      if (garantie.prime == null) {
        const label = reference?.code || reference?.libelle || `n° ${index + 1}`;
        errors[`garanties.${index}.prime`] = `Prime nette obligatoire pour la garantie ${label}.`;
      }
    });
  };

  const validate = () => {
    const nextErrors: Record<string, string> = {};
    const result = contratSchema.safeParse(options?.prospectionMode && typeContrat === "FLOTTE"
      ? { ...request, numeroPolice: request.numeroPolice || "DEVIS" }
      : request);
    if (!result.success) {
      setValidationErrors({});
      toast.error(result.error.issues[0]?.message ?? "Formulaire incomplet");
      return false;
    }
    if (reductionSaharienne) {
      const proprietaire = request.clients.find((client) => client.role === "PROPRIETAIRE");
      const ville = refs.villes.data?.find((item) => item.id === proprietaire?.client.villeId);
      if (!ville?.saharienne) {
        setValidationErrors({ reductionSaharienne: "Le propriétaire doit être domicilié dans une ville saharienne." });
        toast.error("Le propriétaire doit être domicilié dans une ville saharienne.");
        return false;
      }
      if (!justificatifSahara.trim()) {
        setValidationErrors({ justificatifSahara: "Justificatif Sahara obligatoire." });
        toast.error("Justificatif Sahara obligatoire.");
        return false;
      }
    }
    if (typeContrat === "CONVENTION" && !conventionId) {
      setValidationErrors({});
      toast.error("Une convention est obligatoire pour un contrat convention");
      return false;
    }
    if (typeContrat !== "PARTICULIER" && !grilleTarifaireId) {
      setValidationErrors({});
      toast.error("Une grille tarifaire est obligatoire pour convention/flotte");
      return false;
    }
    if (showContractEcheance && !effectiveEcheance) {
      setValidationErrors({ echeance: "Échéance obligatoire." });
      toast.error("Échéance obligatoire.");
      return false;
    }
    if (typeContrat === "CONVENTION" && modeReglement === "facture" && !numeroBonCommande.trim()) {
      setValidationErrors({ numeroBonCommande: "N° bon de commande obligatoire." });
      toast.error("N° bon de commande obligatoire.");
      return false;
    }
    if (typeContrat === "CONVENTION" && modeReglement === "facture" && !positiveNumberOrUndefined(montantBulletin)) {
      setValidationErrors({ montantBulletin: "Montant du bulletin obligatoire." });
      toast.error("Montant du bulletin obligatoire.");
      return false;
    }
    if (isFlotteLocationCategory && !positiveNumberOrUndefined(tauxRc)) {
      nextErrors.tauxRc = "Taux RC obligatoire.";
    }
    if (!isConventionInvoice && (typePayeurPrime === "MEMBRE_GROUPE" || typePayeurPrime === "TIERS_MANDATE") && !payeurPrimeClientId) {
      nextErrors.payeurPrimeClientId = "Payeur obligatoire.";
    }
    if (!isConventionInvoice && effectiveModeFacturation === "CONSOLIDEE_GROUPE" && !groupeFacturationId) {
      nextErrors.groupeFacturationId = "Groupe de facturation obligatoire.";
    }
    const today = dateOnly(new Date());
    request.clients.forEach((item, index) => {
      if (typeContrat === "FLOTTE" && item.role === "PROPRIETAIRE" && !item.client.categorieClientId) {
        nextErrors[`clients.${index}.client.categorieClientId`] = "Catégorie obligatoire.";
      }
      if (typeContrat === "PARTICULIER" && item.role === "SOUSCRIPTEUR" && !item.client.categorieClientId) {
        nextErrors[`clients.${index}.client.categorieClientId`] = "Catégorie obligatoire.";
      }
      if (item.role === "PROPRIETAIRE" && !hasTelephone(item.client.telephones)) {
        nextErrors[`clients.${index}.client.telephones`] = "Téléphone obligatoire.";
      }
      if (
        requireDriverPermitValidity && (
          item.role === "CONDUCTEUR"
          || (item.role === "PROPRIETAIRE"
            && item.client.typeClient !== "PERSONNE_MORALE"
            && item.client.conducteurHabituel !== false)
        )
        && !item.client.dateValiditePermis
      ) {
        nextErrors[`clients.${index}.client.dateValiditePermis`] = "Validité permis obligatoire.";
      }
      for (const [field, message] of Object.entries(clientIdentityErrors(item.client, today))) {
        nextErrors[`clients.${index}.client.${field}`] = message;
      }
      if (foreignResidence(item.client) && !item.client.paysResidence?.trim()) {
        nextErrors[`clients.${index}.client.paysResidence`] = "Pays de résidence obligatoire.";
      }
      if (requireDriverDetails && isBeforeToday(item.client.dateValiditePermis, today)) {
        nextErrors[`clients.${index}.client.dateValiditePermis`] = "La validité permis ne doit pas être expirée.";
      }
    });
    request.vehicules.forEach((vehicule, index) => {
      if (!vehicule.crm?.trim()) {
        nextErrors[`vehicules.${index}.crm`] = "CRM obligatoire.";
      }
      if (!vehicule.nombrePlaces?.trim()) {
        nextErrors[`vehicules.${index}.nombrePlaces`] = "Nombre de places obligatoire.";
      }
      if (!vehicule.dateExpirationCarteGrise) {
        nextErrors[`vehicules.${index}.dateExpirationCarteGrise`] = "Date validité CG obligatoire.";
      }
      if (isBeforeToday(vehicule.dateExpirationCarteGrise, today)) {
        nextErrors[`vehicules.${index}.dateExpirationCarteGrise`] = "La validité CG ne doit pas être expirée.";
      }
      const valeurVenaleError = validateValeurVenale(vehicule);
      if (valeurVenaleError) {
        nextErrors[`vehicules.${index}.valeurVenale`] = valeurVenaleError;
      }
    });
    validateRequiredGuaranteePrimes(nextErrors);
    setValidationErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) {
      toast.error(Object.values(nextErrors)[0] ?? "Corrigez les champs indiqués");
      return false;
    }
    return true;
  };

  const handlePreview = () => {
    if (validate()) {
      previewMutation.mutate(request);
    }
  };

  const handlePreviewTarget = (target: ContratTargetKey, nextGaranties?: GarantieInput[]) => {
    if (!validateTarget(target, "garanties")) {
      return;
    }
    const previewRequest = nextGaranties ? { ...request, garanties: nextGaranties } : request;
    targetPreviewMutation.mutate(scopedTargetRequest(previewRequest, target));
  };

  const handlePreviewImportedTarget = (
    importedVehicles: VehiculeInput[],
    target: ContratTargetKey,
    importedGuarantees: GarantieInput[]
  ) => {
    const previewRequest: CreateContratRequest = {
      ...request,
      vehicules: importedVehicles,
      garanties: importedGuarantees,
      nombreVehicules: importedVehicles.length,
    };
    targetPreviewMutation.mutate(scopedTargetRequest(previewRequest, target));
  };

  const handleCreate = () => {
    if (validate()) {
      createMutation.mutate(request);
    }
  };

  const validateSection = (section: ContratSectionKey) => {
    const nextErrors: Record<string, string> = {};
    const today = dateOnly(new Date());
    const requireField = (key: string, value: unknown, message: string) => {
      if (value == null || (typeof value === "string" && value.trim() === "")) {
        nextErrors[key] = message;
      }
    };
    const validateClient = (role: ClientInput["role"]) => {
      request.clients.forEach((item, index) => {
        if (item.role !== role) {
          return;
        }
        const client = item.client;
        requireField(`clients.${index}.client.typeClient`, client.typeClient, "Type obligatoire.");
        if (foreignResidence(client)) {
          requireField(`clients.${index}.client.paysResidence`, client.paysResidence, "Pays de résidence obligatoire.");
          requireField(`clients.${index}.client.villeEtrangere`, client.villeEtrangere, "Ville à l'étranger obligatoire.");
        } else {
          requireField(`clients.${index}.client.villeId`, client.villeId, "Ville obligatoire.");
        }
        requireField(`clients.${index}.client.adresse`, client.adresse, "Adresse obligatoire.");
        if (client.typeClient === "PERSONNE_MORALE") {
          requireField(`clients.${index}.client.rc`, client.rc, "RC obligatoire.");
          requireField(`clients.${index}.client.raisonSociale`, client.raisonSociale, "Raison sociale obligatoire.");
        } else {
          requireField(`clients.${index}.client.genre`, client.genre, "Genre obligatoire.");
          for (const [field, message] of Object.entries(clientIdentityErrors(client, today))) {
            nextErrors[`clients.${index}.client.${field}`] = message;
          }
          requireField(`clients.${index}.client.nom`, client.nom, "Nom obligatoire.");
          requireField(`clients.${index}.client.prenom`, client.prenom, "Prénom obligatoire.");
        }
        if (typeContrat === "FLOTTE" && role === "PROPRIETAIRE") {
          requireField(`clients.${index}.client.categorieClientId`, client.categorieClientId, "Catégorie obligatoire.");
        }
        if (role === "PROPRIETAIRE" && !hasTelephone(client.telephones)) {
          nextErrors[`clients.${index}.client.telephones`] = "Téléphone obligatoire.";
        }
        if (
          requireDriverPermitValidity
          &&
          role === "PROPRIETAIRE"
          && client.typeClient !== "PERSONNE_MORALE"
          && client.conducteurHabituel !== false
        ) {
          requireField(`clients.${index}.client.dateValiditePermis`, client.dateValiditePermis, "Validité permis obligatoire.");
        }
        if (requireDriverDetails && isBeforeToday(client.dateValiditePermis, today)) {
          nextErrors[`clients.${index}.client.dateValiditePermis`] = "La validité permis ne doit pas être expirée.";
        }
      });
    };

    if (section === "souscripteur") {
      validateClient("SOUSCRIPTEUR");
    }
    if (section === "proprietaire") {
      validateClient("PROPRIETAIRE");
      if (requireDriverDetails) {
        request.clients
          .map((item, index) => ({ item, index }))
          .filter(({ item }) => item.role === "CONDUCTEUR")
          .forEach(({ item, index }) => {
            const client = item.client;
            requireField(`clients.${index}.client.genre`, client.genre, "Genre du conducteur obligatoire.");
            for (const [field, message] of Object.entries(clientIdentityErrors(client, today))) {
              nextErrors[`clients.${index}.client.${field}`] = message;
            }
            requireField(`clients.${index}.client.nom`, client.nom, "Nom conducteur obligatoire.");
            requireField(`clients.${index}.client.prenom`, client.prenom, "Prénom conducteur obligatoire.");
            if (requireDriverPermitValidity) {
              requireField(`clients.${index}.client.dateValiditePermis`, client.dateValiditePermis, "Validité permis obligatoire.");
            }
            if (isBeforeToday(client.dateValiditePermis, today)) {
              nextErrors[`clients.${index}.client.dateValiditePermis`] = "La validité permis ne doit pas être expirée.";
            }
          });
      }
    }
    if (section === "contrat") {
      if (typeContrat === "PARTICULIER") {
        const souscripteurEntry = request.clients
          .map((item, index) => ({ item, index }))
          .find(({ item }) => item.role === "SOUSCRIPTEUR");
        if (souscripteurEntry) {
          requireField(
            `clients.${souscripteurEntry.index}.client.categorieClientId`,
            souscripteurEntry.item.client.categorieClientId,
            "Catégorie obligatoire."
          );
        }
        const monoUsage = refs.usages.data?.find((usage) => usage.id === usageId);
        if (monoUsage?.bySousClasse) {
          requireField(
            "vehicules.0.sousClasse",
            request.vehicules[0]?.sousClasse,
            "Sous-classe obligatoire."
          );
        }
      }
      requireField("compagnieAssuranceId", compagnieAssuranceId, "Compagnie obligatoire.");
      if (selectContractSettingsGrid) {
        requireField("grilleTarifaireId", grilleTarifaireId, "Grille tarifaire cible obligatoire.");
      }
      if (!options?.prospectionMode) {
        requireField("numeroPolice", numeroPolice, "N° police obligatoire.");
      }
      requireField("typeRenouvellement", typeRenouvellement, "Type de contrat obligatoire.");
      requireField("dateEffet", dateEffet, "Date effet obligatoire.");
      requireField("dateEcheance", dateEcheance, "Date échéance obligatoire.");
      if (showContractEcheance) {
        requireField("echeance", effectiveEcheance, "Échéance obligatoire.");
      }
      if (isFlotteLocationCategory && !positiveNumberOrUndefined(tauxRc)) {
        nextErrors.tauxRc = "Taux RC obligatoire.";
      }
      if (reductionSaharienne) {
        const proprietaire = request.clients.find((client) => client.role === "PROPRIETAIRE");
        const ville = refs.villes.data?.find((item) => item.id === proprietaire?.client.villeId);
        if (!ville?.saharienne) {
          nextErrors.reductionSaharienne = "Le propriétaire doit être domicilié dans une ville saharienne.";
        }
        requireField("justificatifSahara", justificatifSahara, "Justificatif Sahara obligatoire.");
      }
      if (!isConventionInvoice && (typePayeurPrime === "MEMBRE_GROUPE" || typePayeurPrime === "TIERS_MANDATE") && !payeurPrimeClientId) {
        nextErrors.payeurPrimeClientId = "Payeur obligatoire.";
      }
      if (!isConventionInvoice && effectiveModeFacturation === "CONSOLIDEE_GROUPE" && !groupeFacturationId) {
        nextErrors.groupeFacturationId = "Groupe de facturation obligatoire.";
      }
      if (typeContrat === "CONVENTION") {
        requireField("conventionId", conventionId, "Convention obligatoire.");
        requireField("modeReglement", modeReglement, "Mode de règlement obligatoire.");
        if (modeReglement === "facture") {
          requireField("numeroBonCommande", numeroBonCommande, "N° bon de commande obligatoire.");
        }
      }
    }
    if (section === "grille") {
      requireField("grilleTarifaireId", grilleTarifaireId, "Grille tarifaire obligatoire.");
    }
    if (section === "vehicule" || section === "flotteTargets") {
      request.vehicules.forEach((vehicule, index) => {
        const vehiculeUsageId = vehicule.usageId || contractUsageFallback;
        const vehiculeUsage = refs.usages.data?.find((usage) => usage.id === vehiculeUsageId);
        requireField(`vehicules.${index}.typeVehicule`, vehicule.typeVehicule, "Type véhicule obligatoire.");
        requireField(`vehicules.${index}.usageId`, vehiculeUsageId, "Usage véhicule obligatoire.");
        requireField(`vehicules.${index}.immatriculation`, vehicule.immatriculation, "Immatriculation obligatoire.");
        requireField(`vehicules.${index}.marqueId`, vehicule.marqueId || vehicule.marqueLibelle, "Marque obligatoire.");
        requireField(`vehicules.${index}.carrosserieId`, vehicule.carrosserieId || vehicule.carrosserieLibelle, "Carrosserie obligatoire.");
        if (vehiculeUsage?.byCarburant) {
          requireField(`vehicules.${index}.carburant`, vehicule.carburant, "Carburant obligatoire.");
        }
        if (vehiculeUsage?.byPuissanceFiscale) {
          requireField(`vehicules.${index}.puissanceFiscale`, vehicule.puissanceFiscale, "Puissance fiscale obligatoire.");
        }
        if (vehiculeUsage?.bySousClasse) {
          requireField(`vehicules.${index}.sousClasse`, vehicule.sousClasse, "Sous-classe obligatoire.");
          const sousClasse = refs.sousClasses.data?.find(
            (item) => (item.code ?? item.libelle) === vehicule.sousClasse
          );
          const cylindree = sousClasse?.champMoteur === "CYLINDREE";
          requireField(
            `vehicules.${index}.${cylindree ? "cylindree" : "puissanceFiscale"}`,
            cylindree ? vehicule.cylindree : vehicule.puissanceFiscale,
            cylindree ? "Cylindrée obligatoire." : "Puissance fiscale obligatoire."
          );
        }
        if (vehiculeUsage?.byPtc) {
          requireField(`vehicules.${index}.ptc`, vehicule.ptc, "PTC obligatoire.");
        }
        if (vehiculeUsage?.byCategorieTransport) {
          requireField(`vehicules.${index}.categorieTransportId`, vehicule.categorieTransportId, "Catégorie transport obligatoire.");
        }
        if (vehicule.remorque) {
          requireField(`vehicules.${index}.numeroRemorque`, vehicule.numeroRemorque, "N° remorque obligatoire.");
        }
        if (vehicule.organismeCredit) {
          requireField(`vehicules.${index}.nomOrganismeCredit`, vehicule.nomOrganismeCredit, "Nom de l'organisme obligatoire.");
          requireField(`vehicules.${index}.montantCredit`, vehicule.montantCredit, "Montant du crédit obligatoire.");
          requireField(`vehicules.${index}.dateFinCredit`, vehicule.dateFinCredit, "Date de fin du crédit obligatoire.");
          if (vehicule.montantCredit != null && vehicule.montantCredit <= 0) {
            nextErrors[`vehicules.${index}.montantCredit`] = "Le montant du crédit doit être supérieur à zéro.";
          }
        }
        requireField(`vehicules.${index}.crm`, vehicule.crm, "CRM obligatoire.");
        requireField(`vehicules.${index}.nombrePlaces`, vehicule.nombrePlaces, "Nombre de places obligatoire.");
        requireField(
          `vehicules.${index}.dateExpirationCarteGrise`,
          vehicule.dateExpirationCarteGrise,
          "Date validité CG obligatoire."
        );
        if (isBeforeToday(vehicule.dateExpirationCarteGrise, today)) {
          nextErrors[`vehicules.${index}.dateExpirationCarteGrise`] = "La validité CG ne doit pas être expirée.";
        }
        const valeurVenaleError = validateValeurVenale(vehicule);
        if (valeurVenaleError) {
          nextErrors[`vehicules.${index}.valeurVenale`] = valeurVenaleError;
        }
      });
    }
    if (section === "remorque") {
      request.remorques.forEach((remorque, index) => {
        requireField(`remorques.${index}.usageId`, remorque.usageId, "Usage remorque obligatoire.");
      });
    }
    if (section === "garanties" && request.garanties.length === 0) {
      nextErrors.garanties = "Au moins une garantie est obligatoire.";
    }
    if (section === "garanties") {
      validateRequiredGuaranteePrimes(nextErrors);
      if (typeContrat !== "FLOTTE" && assistanceDraft.enabled) {
        if (!assistanceDraft.compagnieAssistanceId) {
          nextErrors.garanties = "Compagnie assistance obligatoire.";
        } else if (!assistanceDraft.produitAssistanceId) {
          nextErrors.garanties = "Produit assistance obligatoire.";
        }
      }
    }
    setValidationErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) {
      toast.error(Object.values(nextErrors)[0] ?? "Section incomplète");
      return false;
    }
    return true;
  };

  const handleSaveSection = (section: SavableContratSectionKey, onSuccess?: () => void) => {
    const label = sectionLabel(section);
    if (!validateSection(section)) {
      return;
    }
    if (section === "contrat" && draftId && reviewDraftSettings && savedSettingsDraft) {
      if (saveTargetDraftMutation.isPending || saveDraftMutation.isPending
        || hasUnsavedFleetPricing({ vehicules, remorques, garanties }, hydrateDraft(savedSettingsDraft))) {
        toast.error("Enregistrez les modifications des véhicules et des garanties avant de modifier le contrat.");
        return;
      }
      const save = { id: draftId, payload: request, onSaved: onSuccess };
      setSettingsReview(save);
      applySettings.reset();
      previewSettings.mutate(save);
      return;
    }
    saveDraftMutation.mutate({
      payload: request,
      auditOperation: auditOperationForSection(section),
    }, {
      onSuccess: () => {
        setSavedSections((current) => ({ ...current, [section]: true }));
        onSuccess?.();
        toast.success(`${label} enregistré`);
      },
    });
  };

  const validateTarget = (target: ContratTargetKey, part: "info" | "garanties" = "info") => {
    const nextErrors: Record<string, string> = {};
    const today = dateOnly(new Date());
    const requireField = (key: string, value: unknown, message: string) => {
      if (value == null || (typeof value === "string" && value.trim() === "")) {
        nextErrors[key] = message;
      }
    };
    if (target.kind === "vehicule") {
      const vehicule = request.vehicules[target.index];
      if (!vehicule) {
        nextErrors[`vehicules.${target.index}.immatriculation`] = "Véhicule introuvable.";
      } else {
        const vehiculeUsageId = vehicule.usageId || contractUsageFallback;
        const vehiculeUsage = refs.usages.data?.find((usage) => usage.id === vehiculeUsageId);
        requireField(`vehicules.${target.index}.typeVehicule`, vehicule.typeVehicule, "Type véhicule obligatoire.");
        requireField(`vehicules.${target.index}.usageId`, vehiculeUsageId, "Usage véhicule obligatoire.");
        requireField(`vehicules.${target.index}.immatriculation`, vehicule.immatriculation, "Immatriculation obligatoire.");
        requireField(`vehicules.${target.index}.marqueId`, vehicule.marqueId || vehicule.marqueLibelle, "Marque obligatoire.");
        requireField(`vehicules.${target.index}.carrosserieId`, vehicule.carrosserieId || vehicule.carrosserieLibelle, "Carrosserie obligatoire.");
        if (vehiculeUsage?.byCarburant) {
          requireField(`vehicules.${target.index}.carburant`, vehicule.carburant, "Carburant obligatoire.");
        }
        if (vehiculeUsage?.byPuissanceFiscale) {
          requireField(`vehicules.${target.index}.puissanceFiscale`, vehicule.puissanceFiscale, "Puissance fiscale obligatoire.");
        }
        if (vehiculeUsage?.bySousClasse) {
          requireField(`vehicules.${target.index}.sousClasse`, vehicule.sousClasse, "Sous-classe obligatoire.");
          const sousClasse = refs.sousClasses.data?.find(
            (item) => (item.code ?? item.libelle) === vehicule.sousClasse
          );
          const cylindree = sousClasse?.champMoteur === "CYLINDREE";
          requireField(
            `vehicules.${target.index}.${cylindree ? "cylindree" : "puissanceFiscale"}`,
            cylindree ? vehicule.cylindree : vehicule.puissanceFiscale,
            cylindree ? "Cylindrée obligatoire." : "Puissance fiscale obligatoire."
          );
        }
        if (vehiculeUsage?.byPtc) {
          requireField(`vehicules.${target.index}.ptc`, vehicule.ptc, "PTC obligatoire.");
        }
        if (vehiculeUsage?.byCategorieTransport) {
          requireField(`vehicules.${target.index}.categorieTransportId`, vehicule.categorieTransportId, "Catégorie transport obligatoire.");
        }
        if (vehicule.remorque) {
          requireField(
            `vehicules.${target.index}.numeroRemorque`,
            vehicule.numeroRemorque,
            "N° remorque obligatoire."
          );
        }
        if (vehicule.organismeCredit) {
          requireField(
            `vehicules.${target.index}.nomOrganismeCredit`,
            vehicule.nomOrganismeCredit,
            "Nom de l'organisme obligatoire."
          );
          requireField(
            `vehicules.${target.index}.montantCredit`,
            vehicule.montantCredit,
            "Montant du crédit obligatoire."
          );
          requireField(
            `vehicules.${target.index}.dateFinCredit`,
            vehicule.dateFinCredit,
            "Date de fin du crédit obligatoire."
          );
          if (vehicule.montantCredit != null && vehicule.montantCredit <= 0) {
            nextErrors[`vehicules.${target.index}.montantCredit`] = "Le montant du crédit doit être supérieur à zéro.";
          }
        }
        requireField(`vehicules.${target.index}.crm`, vehicule.crm, "CRM obligatoire.");
        requireField(`vehicules.${target.index}.nombrePlaces`, vehicule.nombrePlaces, "Nombre de places obligatoire.");
        requireField(
          `vehicules.${target.index}.dateExpirationCarteGrise`,
          vehicule.dateExpirationCarteGrise,
          "Date validité CG obligatoire."
        );
        if (isBeforeToday(vehicule.dateExpirationCarteGrise, today)) {
          nextErrors[`vehicules.${target.index}.dateExpirationCarteGrise`] = "La validité CG ne doit pas être expirée.";
        }
        const valeurVenaleError = validateValeurVenale(vehicule);
        if (valeurVenaleError) {
          nextErrors[`vehicules.${target.index}.valeurVenale`] = valeurVenaleError;
        }
      }
    } else {
      const remorque = request.remorques[target.index];
      if (!remorque) {
        nextErrors[`remorques.${target.index}.usageId`] = "Remorque introuvable.";
      } else {
        requireField(`remorques.${target.index}.usageId`, remorque.usageId, "Usage remorque obligatoire.");
      }
    }
    if (part === "garanties" && targetGaranties(request.garanties, target).length === 0) {
      nextErrors.garanties = "Au moins une garantie est obligatoire.";
    }
    const assistance = targetAssistances[targetKey(target)];
    if (part === "garanties" && target.kind === "vehicule" && assistance?.enabled) {
      if (!assistance.compagnieAssistanceId) {
        nextErrors.garanties = "Compagnie assistance obligatoire.";
      } else if (!assistance.produitAssistanceId) {
        nextErrors.garanties = "Produit assistance obligatoire.";
      }
    }
    setValidationErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) {
      toast.error(Object.values(nextErrors)[0] ?? "Section incomplète");
      return false;
    }
    return true;
  };

  const handleSaveDraft = (label: string, onSuccess?: () => void) => {
    saveDraftMutation.mutate({ payload: request }, {
      onSuccess: () => {
        onSuccess?.();
        toast.success(`${label} enregistré`);
      },
    });
  };

  const handleSaveTargetDraft = (target: ContratTargetKey, part: "info" | "garanties", label: string, onSuccess?: () => void) => {
    if (!validateTarget(target, part)) {
      return false;
    }
    saveTargetDraftMutation.mutate(
      { target, part },
      {
        onSuccess: () => {
          onSuccess?.();
          toast.success(`${label} enregistré`);
        },
      }
    );
    return true;
  };

  const saveGrilleSelection = (value: string) => {
    if (value === grilleTarifaireId) return;
    const saved = draftQuery.data;
    if (draftId && typeContrat === "FLOTTE") {
      if (!value) {
        return;
      }
      if (requiresDraftTariffGridPreview(saved)) {
        if (hasUnsavedTariffChanges()) {
          toast.error("Enregistrez les informations et garanties modifiées avant de changer de grille.");
          return;
        }
        setPendingGrilleTarifaireId(value);
        return;
      }
      saveDraftMutation.mutate({ grilleTarifaireId: value }, {
        onSuccess: () => {
          setGrilleTarifaireId(value);
          setSavedSections((current) => ({ ...current, grille: true }));
          toast.success("Grille tarifaire enregistrée");
        },
      });
      return;
    }
    setGrilleTarifaireId(value);
    setSavedSections((current) => ({ ...current, grille: false }));
    if (!draftId) {
      return;
    }
    saveDraftMutation.mutate(
      {
        payload: {
          ...request,
          grilleTarifaireId: typeContrat === "PARTICULIER" ? undefined : emptyToUndefined(value),
        },
        auditOperation: "CONTRACT_TARIFF_GRID_SELECTED",
      },
      {
        onSuccess: () => {
          setSavedSections((current) => ({ ...current, grille: true }));
          toast.success("Grille tarifaire enregistrée");
        },
        onError: () => setGrilleTarifaireId(idString(draftQuery.data?.grilleTarifaireId)),
      }
    );
  };

  useEffect(() => {
    if (typeContrat === "FLOTTE") {
      return;
    }
    if (!canAutoPreview(typeContrat, request)) {
      setPreview(null);
      return;
    }
    const timeout = window.setTimeout(() => {
      runAutoPreview(request);
    }, 600);
    return () => window.clearTimeout(timeout);
  // `runAutoPreview` is an Effect Event and must not be an effect dependency.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [request, typeContrat]);

  const setCompagnieForContrat = (value: string) => {
    if (value === compagnieAssuranceId) {
      return;
    }
    setCompagnieAssuranceId(value);
    setConventionId("");
    if (reviewDraftSettings) {
      if (typeContrat !== "PARTICULIER") {
        setGrilleTarifaireId(value === idString(savedSettingsDraft?.compagnieAssuranceId)
          ? idString(savedSettingsDraft?.grilleTarifaireId) : "");
      }
      return;
    }
    setUsageId("");
    setVehicules((current) => current.map((vehicule) => ({ ...vehicule, usageId: "" })));
    setRemorques((current) => current.map((remorque) => ({ ...remorque, usageId: "" })));
  };

  const setConventionForContrat = (value: string) => {
    if (value !== conventionId && !hasSavedContractTargets(draftQuery.data)) {
      setUsageId("");
      setVehicules((current) => current.map((vehicule) => ({ ...vehicule, usageId: "" })));
      setRemorques((current) => current.map((remorque) => ({ ...remorque, usageId: "" })));
    }
    setConventionId(value);
    const convention = refs.conventions.data?.find((item) => item.id === value);
    const conventionFractionnement = convention?.fractionnement;
    if (isFractionnement(conventionFractionnement)) {
      setFractionnement(conventionFractionnement);
    }
    const conventionEcheance = typeof convention?.echeance === "string" ? convention.echeance : "";
    if (convention?.typeEcheance === "A_ECHEANCE" && conventionEcheance) {
      setEcheance(conventionEcheance);
    }
  };

  const applyConventionContext = (context: { compagnieAssuranceId?: string | null; conventionId?: string | null; usageId?: string | null }) => {
    const nextCompagnieId = context.compagnieAssuranceId ?? "";
    const nextConventionId = context.conventionId ?? "";
    const nextUsageId = context.usageId ?? "";
    if (nextCompagnieId) {
      setCompagnieAssuranceId(nextCompagnieId);
    }
    if (nextConventionId) {
      setConventionId(nextConventionId);
      const convention = refs.conventions.data?.find((item) => item.id === nextConventionId);
      const conventionFractionnement = convention?.fractionnement;
      if (isFractionnement(conventionFractionnement)) {
        setFractionnement(conventionFractionnement);
      }
      const conventionEcheance = typeof convention?.echeance === "string" ? convention.echeance : "";
      if (convention?.typeEcheance === "A_ECHEANCE" && conventionEcheance) {
        setEcheance(conventionEcheance);
      }
      const conventionGrilleId = typeof convention?.grilleTarifaireId === "string" ? convention.grilleTarifaireId : "";
      if (conventionGrilleId) {
        setGrilleTarifaireId(conventionGrilleId);
      }
    }
    if (nextUsageId) {
      setUsageId(nextUsageId);
      setVehicules((current) => current.map((vehicule) => ({ ...vehicule, usageId: nextUsageId })));
    }
  };

  const setUsageForContrat = (value: string) => {
    setUsageId(value);
    setVehicules((current) => current.map((vehicule) => ({
      ...vehicule,
      usageId: value,
      categorieTransportId: undefined,
      carburant: undefined,
      puissanceFiscale: undefined,
      cylindree: undefined,
      sousClasse: undefined,
      ptc: undefined,
    })));
  };

  useEffect(() => {
    if (!showContractEcheance || !dateEffet || !effectiveEcheance) {
      return;
    }
    const computed = computeDateEcheanceFromCode(dateEffet, effectiveEcheance);
    if (computed && computed !== dateEcheance) {
      setDateEcheance(computed);
    }
  }, [dateEffet, dateEcheance, effectiveEcheance, showContractEcheance]);

  useEffect(() => {
    if (!conventionUsesPeriodicite || hasCoveragePeriods || !dateEffet) {
      return;
    }
    const computed = computeDateEcheanceFromMonths(dateEffet, monthsFromFractionnement(fractionnement));
    if (computed && computed !== dateEcheance) {
      setDateEcheance(computed);
    }
  }, [conventionUsesPeriodicite, hasCoveragePeriods, dateEffet, dateEcheance, fractionnement]);

  useEffect(() => {
    if (typeContrat === "FLOTTE" || showContractEcheance || conventionUsesPeriodicite || hasCoveragePeriods || !dateEffet) {
      return;
    }
    const computed = computeDateEcheanceFromMonths(dateEffet, monthsFromFractionnement(fractionnement));
    if (computed && computed !== dateEcheance) {
      setDateEcheance(computed);
    }
  }, [conventionUsesPeriodicite, hasCoveragePeriods, dateEffet, dateEcheance, fractionnement, showContractEcheance, typeContrat]);

  useEffect(() => {
    if (!hasCoveragePeriods) return;
    const computed = coverageExpiration(dateEffet, effectivePeriodeCouverture);
    if (computed && computed !== dateEcheance) setDateEcheance(computed);
  }, [hasCoveragePeriods, dateEffet, dateEcheance, effectivePeriodeCouverture]);

  return {
    typeContrat,
    categorieClientId,
    groupeUsageAttestationCode,
    refs,
    groupesClients,
    lignesGrille,
    formulesPersonne,
    request,
    draftId,
    draftQuery,
    canEditForm,
    assistanceContext,
    initialLoading,
    preview,
    targetPreview,
    previewMutation,
    targetPreviewMutation,
    autoPreviewMutation,
    createMutation,
    creationSuccess,
    continueAfterCreation: () => {
      if (creationSuccess) {
        navigate(`/app/production/contrats/${creationSuccess.id}/pieces-jointes`);
      }
    },
    returnAfterCreation: () => navigate("/app/production/contrats"),
    saveDraftMutation,
    selectContractSettingsGrid,
    setContractSettingsGridId: setGrilleTarifaireId,
    contractSettingsReview: {
      open: Boolean(settingsReview),
      preview: previewSettings.data,
      loading: previewSettings.isPending,
      saving: applySettings.isPending,
      error: previewSettings.error ?? applySettings.error,
      cancel: () => setSettingsReview(undefined),
      retry: () => {
        if (settingsReview) {
          applySettings.reset();
          previewSettings.mutate(settingsReview);
        }
      },
      confirm: () => {
        if (settingsReview && previewSettings.data?.confirmationRequise && !applySettings.isPending) {
          applySettings.mutate({ save: settingsReview, preview: previewSettings.data });
        }
      },
    },
    saveTargetDraftMutation,
    tariffRecalculationPreviewQuery,
    pendingGrilleTarifaireId,
    cancelTariffGridChange: () => setPendingGrilleTarifaireId(null),
    tariffRecalculationMutation,
    handlePreview,
    handlePreviewTarget,
    handlePreviewImportedTarget,
    handleCreate,
    handleSaveSection,
    handleSaveDraft,
    handleSaveTargetDraft,
    validateSection,
    validateTarget,
    savedSections,
    availableUsages,
    selectedConvention,
    conventionUsageIds,
    numeroPolice,
    setNumeroPolice,
    libelleReleve,
    setLibelleReleve,
    numeroAttestation,
    setNumeroAttestation,
    numeroAttestationInitiale,
    compagnieAssuranceId,
    setCompagnieAssuranceId: setCompagnieForContrat,
    conventionId,
    setConventionId: setConventionForContrat,
    applyConventionContext,
    usageId,
    setUsageId: setUsageForContrat,
    grilleTarifaireId,
    setGrilleTarifaireId: saveGrilleSelection,
    dateEffet,
    setDateEffet,
    dateEcheance,
    setDateEcheance,
    typeRenouvellement: effectiveTypeRenouvellement,
    setTypeRenouvellement,
    fermeUniquement,
    periodesAutorisees,
    periodeCouverture: effectivePeriodeCouverture,
    setPeriodeCouverture,
    modeTermeRenouvellement,
    echeance,
    setEcheance,
    effectiveEcheance,
    showContractEcheance,
    lockDateEcheance,
    modeReglement,
    setModeReglement,
    numeroBonCommande,
    setNumeroBonCommande,
    montantBulletin,
    setMontantBulletin,
    typePayeurPrime,
    setTypePayeurPrime,
    payeurPrimeClientId,
    setPayeurPrimeClientId,
    groupeFacturationId,
    setGroupeFacturationId,
    modeFacturation,
    setModeFacturation,
    fractionnement,
    setFractionnement,
    crmPartage,
    setCrmPartage,
    crmPartageValeur,
    setCrmPartageValeur,
    tauxRc,
    setTauxRc,
    reductionSaharienne,
    setReductionSaharienne,
    justificatifSahara,
    setJustificatifSahara,
    isFlotteLocationCategory,
    assistanceEnabled,
    setAssistanceEnabled,
    assistanceDraft,
    setAssistanceDraft,
    targetAssistances,
    setTargetAssistances,
    modeSaisieGaranties,
    saisiePrimeNette,
    setSaisiePrimeNette,
    clients,
    setClients,
    vehicules,
    setVehicules,
    remorques,
    setRemorques,
    garanties,
    setGaranties,
    quittances,
    setQuittances,
    validationErrors,
    prospectionMode: Boolean(options?.prospectionMode),
    renewalMode: Boolean(options?.renewalMode),
    correctionMode,
    correctionBlocked,
  };
}

export type ContratCreationFormState = ReturnType<typeof useContratCreationForm>;

function useReference(path: string, params?: Record<string, string | undefined>) {
  return useQuery<ReferenceOption[]>({
    queryKey: params ? ["referentiel", path, params] : ["referentiel", path],
    queryFn: () => referenceApi.list(path, params),
    staleTime: 60_000,
  });
}

function emptyToUndefined(value: string) {
  return value.trim() ? value : undefined;
}

function referenceStringArray(option: ReferenceOption | null | undefined, key: string) {
  const value = option?.[key];
  return Array.isArray(value) ? value.filter((item): item is string => typeof item === "string") : [];
}

function principalTelephone(telephones?: { numero: string; principal?: boolean }[]) {
  const valid = (telephones ?? []).filter((telephone) => telephone.numero.trim());
  return valid.find((telephone) => telephone.principal)?.numero ?? valid[0]?.numero;
}

function hasTelephone(telephones?: { numero: string }[]) {
  return (telephones ?? []).some((telephone) => telephone.numero.trim());
}

function defaultQuittanceLines(): QuittanceInput[] {
  return [
    { categorie: "AUTOMOBILE", ordre: 10 },
    { categorie: "CORPOREL", ordre: 20 },
    { categorie: "EVCAT", ordre: 30 },
  ];
}

function totalLine(ligne: QuittanceInput) {
  return roundMoney(
    numberOrZero(ligne.primeNette)
      + numberOrZero(ligne.taxe)
      + numberOrZero(ligne.taxeParafiscale)
      + numberOrZero(ligne.accessoire)
      + numberOrZero(ligne.cnpac)
  );
}

function numberOrZero(value?: number) {
  return Number.isFinite(value) ? Number(value) : 0;
}

function positiveNumberOrUndefined(value: string) {
  const parsed = Number(value.trim().replace(/\s|\u00a0/g, "").replace(",", "."));
  return Number.isFinite(parsed) && parsed > 0 ? parsed : undefined;
}

function roundMoney(value: number) {
  return Math.round(value * 100) / 100;
}

function isFractionnement(value: unknown): value is CreateContratRequest["fractionnement"] {
  return value === "ANNUEL" || value === "SEMESTRIEL" || value === "TRIMESTRIEL" || value === "MENSUEL";
}

function periodiciteFromFractionnement(value: CreateContratRequest["fractionnement"]) {
  switch (value) {
    case "MENSUEL":
      return "1";
    case "TRIMESTRIEL":
      return "2";
    case "SEMESTRIEL":
      return "3";
    case "ANNUEL":
    default:
      return "4";
  }
}

function monthsFromFractionnement(value: CreateContratRequest["fractionnement"]) {
  switch (value) {
    case "MENSUEL":
      return 1;
    case "TRIMESTRIEL":
      return 3;
    case "SEMESTRIEL":
      return 6;
    case "ANNUEL":
    default:
      return 12;
  }
}

function dateOnly(date: Date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function isBeforeToday(value: string | undefined | null, today: string) {
  return Boolean(value && value < today);
}

function isValidationErrorResolved(key: string, request: CreateContratRequest, today: string) {
  const clientMatch = key.match(/^clients\.(\d+)\.client\.(.+)$/);
  if (clientMatch) {
    const client = request.clients[Number(clientMatch[1])]?.client;
    if (!client) {
      return false;
    }
    const field = clientMatch[2] as keyof ClientInput["client"] | "telephones";
    if (field === "telephones") {
      return hasTelephone(client.telephones);
    }
    if (field === "cinValidite" || field === "passportValidite" || field === "carteResidenceValidite" || field === "dateValiditePermis") {
      const value = client[field];
      return Boolean(value && !isBeforeToday(value, today));
    }
    const value = client[field as keyof ClientInput["client"]];
    return value != null && (typeof value !== "string" || value.trim() !== "");
  }

  const vehiculeMatch = key.match(/^vehicules\.(\d+)\.(.+)$/);
  if (vehiculeMatch) {
    const vehicule = request.vehicules[Number(vehiculeMatch[1])];
    if (!vehicule) {
      return false;
    }
    const field = vehiculeMatch[2] as keyof VehiculeInput;
    if (field === "dateExpirationCarteGrise") {
      const value = vehicule[field];
      return Boolean(value && !isBeforeToday(value, today));
    }
    if (field === "valeurVenale") {
      return !validateValeurVenale(vehicule);
    }
    const value = vehicule[field];
    return value != null && (typeof value !== "string" || value.trim() !== "");
  }

  if (key === "echeance") {
    return Boolean(request.echeance);
  }
  if (key === "numeroBonCommande") {
    return Boolean(request.numeroBonCommande?.trim());
  }
  if (key === "montantBulletin") {
    return typeof request.montantBulletin === "number" && request.montantBulletin > 0;
  }
  const value = request[key as keyof CreateContratRequest];
  return value != null && (typeof value !== "string" || value.trim() !== "");
}

function hasSavedContractTargets(draft?: ContratSummary) {
  return Boolean(draft?.vehicules?.some((item) => item.usageId || item.immatriculation?.trim())
    || draft?.remorques?.some((item) => item.usageId || item.immatriculation?.trim())
    || draft?.garanties?.length);
}

function canAutoPreview(typeContrat: TypeContrat, request: CreateContratRequest) {
  if (typeContrat === "PARTICULIER") {
    return false;
  }
  const hasContractReference = Boolean(request.prospection) || Boolean(request.numeroPolice);
  if (!hasContractReference || !request.grilleTarifaireId || !request.dateEffet || !request.dateEcheance) {
    return false;
  }
  if (typeContrat === "CONVENTION" && !request.conventionId) {
    return false;
  }
  if (!request.vehicules.length && !request.remorques.length) {
    return false;
  }
  return request.garanties.length > 0;
}

function scopedTargetRequest(request: CreateContratRequest, target: ContratTargetKey): CreateContratRequest {
  return {
    ...request,
    garanties: targetGaranties(request.garanties, target),
    assistances: request.assistances?.filter((assistance) => (
      target.kind === "vehicule" && assistance.vehiculeIndex === target.index
    )),
  };
}

function assistanceRequestInput(
  assistance: AssistanceDraft | undefined,
  vehiculeIndex: number,
  includeContractReference: boolean
) {
  if (!assistance?.enabled
      || !assistance.compagnieAssistanceId
      || !assistance.produitAssistanceId) {
    return [];
  }
  return [{
    vehiculeIndex,
    enabled: true,
    compagnieAssistanceId: assistance.compagnieAssistanceId,
    produitAssistanceId: assistance.produitAssistanceId,
    dateSouscription: emptyToUndefined(assistance.dateSouscription ?? ""),
    dateEffet: emptyToUndefined(assistance.dateEffet ?? ""),
    echeanceCode: emptyToUndefined(assistance.echeanceCode ?? ""),
    numeroContratOuQuittance: includeContractReference
      ? emptyToUndefined(assistance.numeroContratOuQuittance ?? "")
      : undefined,
    libelleReleve: emptyToUndefined(assistance.libelleReleve ?? ""),
    typeQuittance: "AN",
  }];
}

function targetKey(target: ContratTargetKey) {
  return `${target.kind}:${target.index}`;
}

function targetGaranties(garanties: GarantieInput[], target: ContratTargetKey) {
  return garanties.filter((garantie) => (
    target.kind === "vehicule"
      ? garantie.vehiculeIndex === target.index
      : garantie.remorqueIndex === target.index
  ));
}

async function syncDraftVehiculeAssistance(
  draftId: string,
  draft: ContratSummary,
  target: ContratTargetKey,
  assistance: AssistanceDraft | undefined,
  includeContractReference: boolean
) {
  const vehiculeId = draft.vehicules?.[target.index]?.vehiculeId;
  const existing = findDraftAssistanceForVehicule(draft, vehiculeId);
  if (!assistance?.enabled) {
    const assistanceId = assistance?.assistanceId ?? existing?.id;
    if (!assistanceId) {
      return draft;
    }
    await contractServiceApi.removeEditingAssistance(draftId, String(assistanceId));
    return contractCreationApi.getContratDraft(draftId);
  }
  if (!vehiculeId) {
    throw new Error("Enregistrez les informations véhicule avant l'assistance.");
  }
  if (!assistance.compagnieAssistanceId || !assistance.produitAssistanceId) {
    throw new Error("Compagnie et produit assistance obligatoires.");
  }
  await contractServiceApi.saveEditingAssistance(draftId, {
    vehiculeId: String(vehiculeId),
    compagnieAssistanceId: assistance.compagnieAssistanceId,
    produitAssistanceId: assistance.produitAssistanceId,
    dateSouscription: emptyToUndefined(assistance.dateSouscription ?? ""),
    dateEffet: emptyToUndefined(assistance.dateEffet ?? ""),
    echeanceCode: emptyToUndefined(assistance.echeanceCode ?? ""),
    numeroContratOuQuittance: includeContractReference
      ? emptyToUndefined(assistance.numeroContratOuQuittance ?? "")
      : undefined,
  });
  return contractCreationApi.getContratDraft(draftId);
}

function findDraftAssistanceForVehicule(draft: ContratSummary, vehiculeId?: string | number | null) {
  if (vehiculeId == null) {
    return undefined;
  }
  return (draft.assistances ?? []).find((assistance) => String(assistance.vehiculeId ?? "") === String(vehiculeId));
}

function isTargetGarantie(garantie: GarantieInput, target: ContratTargetKey) {
  return target.kind === "vehicule"
    ? garantie.vehiculeIndex === target.index
    : garantie.remorqueIndex === target.index;
}

function sectionLabel(section: SavableContratSectionKey) {
  switch (section) {
    case "souscripteur":
      return "Souscripteur";
    case "proprietaire":
      return "Propriétaire";
    case "contrat":
      return "Contrat";
    case "grille":
      return "Grille tarifaire";
    case "vehicule":
      return "Véhicule";
    case "garanties":
      return "Garanties";
  }
}

function auditOperationForSection(section: SavableContratSectionKey): ContractDraftAuditOperation {
  switch (section) {
    case "souscripteur":
      return "CONTRACT_SUBSCRIBER_SAVED";
    case "proprietaire":
      return "CONTRACT_OWNER_SAVED";
    case "contrat":
      return "CONTRACT_DETAILS_SAVED";
    case "grille":
      return "CONTRACT_TARIFF_GRID_SELECTED";
    case "vehicule":
      return "CONTRACT_VEHICLE_SAVED";
    case "garanties":
      return "CONTRACT_GUARANTEES_SAVED";
  }
}

function hydrateDraft(draft: ContratSummary) {
  const vehicleIdToIndex = new Map((draft.vehicules ?? []).map((vehicule, index) => [vehicule.vehiculeId, index]));
  const remorqueIdToIndex = new Map((draft.remorques ?? []).map((remorque, index) => [remorque.remorqueId, index]));
  let clients: ClientInput[] = (draft.clients ?? []).length > 0
    ? (draft.clients ?? []).map((link) => {
        const role = asRole(link.role);
        return {
          clientId: link.clientId,
          role,
          principalPourRole: Boolean(link.principalPourRole),
          groupeClientId: idString(link.client?.groupe?.id) || undefined,
          relationGroupe: link.client?.groupe?.typeRelation ?? undefined,
          client: {
            ...emptyClient(role).client,
            ...(link.client ?? {}),
            typeClient: link.client?.typeClient ?? emptyClient(role).client.typeClient,
            telephones: (link.client?.telephones ?? []).map((telephone) => ({
              numero: telephone.numero,
              principal: telephone.principal,
              whatsapp: telephone.whatsapp,
            })),
          },
        } satisfies ClientInput;
      })
    : [emptyClient("SOUSCRIPTEUR"), emptyClient("PROPRIETAIRE")];
  if (!clients.some((client) => client.role === "SOUSCRIPTEUR")) {
    clients.push(emptyClient("SOUSCRIPTEUR"));
  }
  if (!clients.some((client) => client.role === "PROPRIETAIRE")) {
    clients.push(emptyClient("PROPRIETAIRE"));
  }

  const souscripteur = clients.find((client) => client.role === "SOUSCRIPTEUR");
  const proprietaire = clients.find((client) => client.role === "PROPRIETAIRE");
  if (souscripteur?.clientId && proprietaire?.clientId && souscripteur.clientId === proprietaire.clientId) {
    clients = clients.map((client) =>
      client.role === "PROPRIETAIRE"
        ? { ...client, sameAsRole: "SOUSCRIPTEUR" }
        : client
    );
  }

  const vehicules = (draft.vehicules ?? []).length > 0
    ? (draft.vehicules ?? []).map((vehicule) => ({
        ...emptyVehicule(),
        vehiculeId: vehicule.vehiculeId,
        typeVehicule: asVehiculeType(vehicule.typeVehicule),
        usageId: nullToUndefined(vehicule.usageId),
        marqueId: nullToUndefined(vehicule.marqueId),
        marqueLibelle: nullToUndefined(vehicule.marque),
        carrosserieId: nullToUndefined(vehicule.carrosserieId),
        carrosserieLibelle: nullToUndefined(vehicule.carrosserie),
        categorieTransportId: nullToUndefined(vehicule.categorieTransportId),
        immatriculation: nullToUndefined(vehicule.immatriculation),
        carburant: nullToUndefined(vehicule.carburant),
        puissanceFiscale: nullToUndefined(vehicule.puissanceFiscale),
        cylindree: nullToUndefined(vehicule.cylindree),
        nombrePlaces: nullToUndefined(vehicule.nombrePlaces),
        sousClasse: nullToUndefined(vehicule.sousClasse),
        ptc: nullToUndefined(vehicule.ptc),
        datePremiereCirculation: nullToUndefined(vehicule.datePremiereCirculation),
        dateExpirationCarteGrise: nullToUndefined(vehicule.dateExpirationCarteGrise),
        dateEffet: nullToUndefined(vehicule.dateEffet),
        dateEcheance: nullToUndefined(vehicule.dateEcheance),
        crm: nullToUndefined(vehicule.crm),
        numeroAttestation: nullToUndefined(vehicule.numeroAttestation),
        numeroAttestationInitiale: nullToUndefined(vehicule.numeroAttestation),
        coefficientProrata: nullToUndefined(vehicule.coefficientProrata),
        remorque: Boolean(vehicule.remorque),
        numeroRemorque: nullToUndefined(vehicule.numeroRemorque),
        marqueRemorqueId: nullToUndefined(vehicule.marqueRemorqueId),
        marqueRemorqueLibelle: nullToUndefined(vehicule.marqueRemorque),
        valeurVenale: nullToUndefined(vehicule.valeurVenale),
        valeurNeuf: nullToUndefined(vehicule.valeurNeuf),
        valeurGlace: nullToUndefined(vehicule.valeurGlace),
        organismeCredit: Boolean(vehicule.organismeCredit),
        nomOrganismeCredit: nullToUndefined(vehicule.nomOrganismeCredit),
        montantCredit: nullToUndefined(vehicule.montantCredit),
        dateFinCredit: nullToUndefined(vehicule.dateFinCredit),
      } satisfies VehiculeInput))
    : draft.typeContrat === "FLOTTE" ? [] : [emptyVehicule()];

  const remorques = (draft.remorques ?? []).map((remorque) => ({
    remorqueId: remorque.remorqueId,
    usageId: nullToUndefined(remorque.usageId),
    marqueId: nullToUndefined(remorque.marqueId),
    marqueLibelle: nullToUndefined(remorque.marque),
    immatriculation: nullToUndefined(remorque.immatriculation),
    ptc: nullToUndefined(remorque.ptc),
    dateMiseEnCirculation: nullToUndefined(remorque.dateMiseEnCirculation),
    dateEffet: nullToUndefined(remorque.dateEffet),
    dateEcheance: nullToUndefined(remorque.dateEcheance),
    crm: nullToUndefined(remorque.crm),
    numeroAttestation: nullToUndefined(remorque.numeroAttestation),
    numeroAttestationInitiale: nullToUndefined(remorque.numeroAttestation),
    coefficientProrata: nullToUndefined(remorque.coefficientProrata),
    valeurAssuree: nullToUndefined(remorque.valeurAssuree),
  } satisfies RemorqueInput));

  const garanties = (draft.garanties ?? []).map((garantie) => ({
    garantieId: garantie.garantieId,
    ligneGrilleTarifaireId: nullToUndefined(garantie.ligneGrilleTarifaireId),
    clientId: nullToUndefined(garantie.clientId),
    vehiculeIndex: garantie.vehiculeId ? vehicleIdToIndex.get(garantie.vehiculeId) : undefined,
    remorqueIndex: garantie.remorqueId ? remorqueIdToIndex.get(garantie.remorqueId) : undefined,
    modeSelectionne: nullToUndefined(garantie.modeSelectionne),
    sourceValeurSelectionnee: nullToUndefined(garantie.sourceValeurSelectionnee),
    formuleGarantiePersonneId: nullToUndefined(garantie.formuleGarantiePersonneId),
    valeurVenale: nullToUndefined(garantie.valeurVenale),
    valeurNeuf: nullToUndefined(garantie.valeurNeuf),
    valeurGlace: nullToUndefined(garantie.valeurGlace),
    valeurAssuree: nullToUndefined(garantie.valeurAssuree),
    formule: nullToUndefined(garantie.formule),
    montantDeces: nullToUndefined(garantie.montantDeces),
    montantInvalidite: nullToUndefined(garantie.montantInvalidite),
    montantFraisMedicaux: nullToUndefined(garantie.montantFraisMedicaux),
    montantFraisHospitalisation: nullToUndefined(garantie.montantFraisHospitalisation),
    montantFraisFuneraires: nullToUndefined(garantie.montantFraisFuneraires),
    montantFraisChirurgie: nullToUndefined(garantie.montantFraisChirurgie),
    accessoire: nullToUndefined(garantie.accessoire),
    capital: nullToUndefined(garantie.capital),
    taux: nullToUndefined(garantie.taux),
    prime: nullToUndefined(garantie.prime),
    tauxFranchise: nullToUndefined(garantie.tauxFranchise),
    franchiseMinimale: nullToUndefined(garantie.franchiseMinimale),
  } satisfies GarantieInput));

  const targetAssistances: Record<string, AssistanceDraft> = {};
  for (const assistance of draft.assistances ?? []) {
    const vehiculeIndex = assistance.vehiculeId ? vehicleIdToIndex.get(assistance.vehiculeId) : undefined;
    if (vehiculeIndex == null) {
      continue;
    }
    targetAssistances[`vehicule:${vehiculeIndex}`] = {
      assistanceId: idString(assistance.id),
      enabled: true,
      compagnieAssistanceId: idString(assistance.compagnieAssistanceId),
      produitAssistanceId: idString(assistance.produitAssistanceId),
      dateEffet: nullToUndefined(assistance.dateEffet),
      dateSouscription: nullToUndefined(assistance.dateSouscription),
      echeanceCode: nullToUndefined(assistance.echeanceCode),
      dateEcheance: nullToUndefined(assistance.dateEcheance),
      numeroContratOuQuittance: nullToUndefined(assistance.numeroContratOuQuittance),
      libelleReleve: nullToUndefined(assistance.libelleReleve),
    };
  }
  const assistanceDraft = targetAssistances["vehicule:0"] ?? { enabled: false };

  return {
    numeroPolice: draft.numeroPolice ?? "",
    libelleReleve: draft.libelleReleve ?? "",
    numeroAttestation: draft.numeroAttestation ?? "",
    compagnieAssuranceId: idString(draft.compagnieAssuranceId),
    conventionId: idString(draft.conventionId),
    usageId: idString(draft.usageId),
    grilleTarifaireId: idString(draft.grilleTarifaireId),
    dateEffet: draft.dateEffet,
    dateEcheance: draft.dateEcheance,
    typeRenouvellement: draft.typeRenouvellement === "ferme" ? "ferme" as const : "renouvelable" as const,
    modeTermeRenouvellement: draft.modeTermeRenouvellement === "COMPAGNIE" ? "COMPAGNIE" as const : "CABINET" as const,
    echeance: draft.echeance ?? undefined,
    modeReglement: draft.modeReglement ?? "bureau",
    numeroBonCommande: draft.numeroBonCommande ?? "",
    montantBulletin: draft.montantBulletin == null ? "" : String(draft.montantBulletin),
    typePayeurPrime: draft.typePayeurPrime ?? "SOUSCRIPTEUR",
    payeurPrimeClientId: idString(draft.payeurPrimeClientId),
    groupeFacturationId: idString(draft.groupeFacturationId),
    modeFacturation: draft.modeFacturation ?? "DIRECTE",
    fractionnement: asFractionnement(draft.fractionnement),
    crmPartage: Boolean(draft.crmPartage),
    crmPartageValeur: draft.crmPartageValeur ?? "",
    tauxRc: draft.tauxRc == null ? "" : String(draft.tauxRc),
    reductionSaharienne: Boolean(draft.reductionSaharienne),
    justificatifSahara: draft.justificatifSahara ?? "",
    assistanceEnabled: Boolean(draft.assistance) || Object.values(targetAssistances).some((assistance) => assistance.enabled),
    assistanceDraft,
    saisiePrimeNette: Boolean(draft.saisiePrimeNette),
    clients,
    vehicules,
    remorques,
    garanties,
    quittances: quittanceLinesFromDraft(draft),
    targetAssistances,
    preview: quittanceGeneraleFromDraft(draft),
    targetPreview: targetQuittanceGeneraleFromDraft(draft),
  };
}

function initialClients(categorieClientId?: string): ClientInput[] {
  return withInitialCategorieClient(
    [emptyClient("SOUSCRIPTEUR"), emptyClient("PROPRIETAIRE")],
    categorieClientId
  );
}

function withInitialCategorieClient(clients: ClientInput[], categorieClientId?: string): ClientInput[] {
  if (!categorieClientId || clients.some(
    (client) => client.role === "SOUSCRIPTEUR" && client.client.categorieClientId === categorieClientId
  )) {
    return clients;
  }
  return clients.map((client) =>
    client.role === "SOUSCRIPTEUR"
      ? { ...client, client: { ...client.client, categorieClientId } }
      : client
  );
}

function quittanceGeneraleFromDraft(draft: ContratSummary): QuittancePreview | null {
  if (draft.quittanceGenerale) {
    return {
      ...draft.quittanceGenerale,
      assistances: draft.assistances ?? draft.quittanceGenerale.assistances,
    };
  }
  return null;
}

function quittanceLinesFromDraft(draft: ContratSummary): QuittanceInput[] {
  const persisted = new Map(
    (draft.quittanceGenerale?.lignes ?? [])
      .filter((line) => line.categorie === "AUTOMOBILE" || line.categorie === "CORPOREL" || line.categorie === "EVCAT")
      .map((line) => [line.categorie, line])
  );

  return defaultQuittanceLines().map((fallback) => ({
    ...fallback,
    ...persisted.get(fallback.categorie),
    categorie: fallback.categorie,
    ordre: fallback.ordre,
    globale: false,
  }));
}

function preservePreviewAssistances(
  next: QuittancePreview,
  current: QuittancePreview | null,
  assistanceEnabled: boolean
): QuittancePreview {
  if (!assistanceEnabled || next.assistances?.length || !current?.assistances?.length) {
    return next;
  }
  return { ...next, assistances: current.assistances };
}

function targetQuittanceGeneraleFromDraft(draft: ContratSummary): QuittancePreview | null {
  if (draft.quittanceGenerale) {
    return draft.quittanceGenerale;
  }
  if (!draft.targetSummaries?.length) {
    return null;
  }
  return {
    numeroContrat: draft.numeroContrat ?? draft.numeroPolice ?? draft.numeroDevis ?? undefined,
    type: draft.typeContrat,
    primeNette: 0,
    taxe: 0,
    taxeParafiscale: 0,
    accessoire: 0,
    cnpac: 0,
    primeTotale: 0,
    lignes: [],
    garanties: [],
    targetSummaries: draft.targetSummaries,
  };
}

function nullToUndefined<T>(value: T | null | undefined): T | undefined {
  return value == null ? undefined : value;
}

function shouldPersistClientInput(input: ClientInput) {
  if (input.clientId || input.sameAsRole) {
    return true;
  }
  const client = input.client;
  return [
    client.cin,
    client.passport,
    client.carteResidence,
    client.rc,
    client.nom,
    client.prenom,
    client.raisonSociale,
    client.telephone,
    client.email,
    client.adresse,
  ].some((value) => Boolean(value?.trim()))
    || Boolean(client.telephones?.some((telephone) => telephone.numero.trim()));
}

function idString(value: string | number | null | undefined) {
  return value == null ? "" : String(value);
}

function asRole(value: string): ClientInput["role"] {
  return value === "PROPRIETAIRE" || value === "CONDUCTEUR" || value === "BENEFICIAIRE" ? value : "SOUSCRIPTEUR";
}

function asVehiculeType(value: string): VehiculeInput["typeVehicule"] {
  return value === "CAMION" || value === "MOTO" || value === "BUS" || value === "TRACTEUR" || value === "AUTRE"
    ? value
    : "AUTOMOBILE";
}

function asFractionnement(value: string | null | undefined): CreateContratRequest["fractionnement"] {
  return isFractionnement(value) ? value : "ANNUEL";
}
