import { useMemo, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { useMutation, useQuery } from "@tanstack/react-query";
import { ArrowRight, Building2, Car, FilePlus2, Plane, Users } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { contractCreationApi } from "../api/contract-creation";
import { referenceApi } from "../api/references";
import { Field } from "../components/Field";
import { useContratCreationForm } from "../contrat-creation/useContratCreationForm";
import type { TypeContrat } from "../types";

export default function ContratCreationPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const prospectionMode = location.pathname.includes("/prospection");
  const [assurance, setAssurance] = useState(prospectionMode ? "automobile" : "");
  const [assistanceType, setAssistanceType] = useState("");
  const [compagnieAssistanceId, setCompagnieAssistanceId] = useState("");
  const [produitAssistanceId, setProduitAssistanceId] = useState("");
  const [typeContrat, setTypeContrat] = useState<TypeContrat | "">(prospectionMode ? "FLOTTE" : "");
  const [categorieClientId, setCategorieClientId] = useState("");
  const form = useContratCreationForm((typeContrat || "PARTICULIER") as TypeContrat, undefined, { prospectionMode });
  const assistanceCompanies = useQuery({
    queryKey: ["referentiel", "compagnies-assistance/production", "entry"],
    queryFn: () => referenceApi.list("compagnies-assistance/production"),
    staleTime: 60_000,
  });
  const assistanceProducts = useQuery({
    queryKey: ["referentiel", "produits-assistance", "entry", compagnieAssistanceId, assistanceType],
    queryFn: () => referenceApi.list("produits-assistance", {
      compagnieAssistanceId,
      type: assistanceType,
    }),
    enabled: Boolean(
      compagnieAssistanceId
      && assistanceType === "Assistance Voyage"
    ),
    staleTime: 60_000,
  });
  const categoriesClient = form.refs.categoriesClient.data ?? [];
  const categoriesClientBlocked = typeContrat === "PARTICULIER" && !form.refs.categoriesClient.isLoading && !form.refs.categoriesClient.isError && categoriesClient.length === 0;

  const filteredConventions = useMemo(
    () => (form.refs.conventions.data ?? []).filter(
      (convention) => !form.compagnieAssuranceId || convention.compagnieAssuranceId === form.compagnieAssuranceId
    ),
    [form.compagnieAssuranceId, form.refs.conventions.data]
  );
  const selectedConvention = useMemo(
    () => filteredConventions.find((convention) => convention.id === form.conventionId) ?? null,
    [filteredConventions, form.conventionId]
  );
  const selectedUsage = useMemo(
    () => form.availableUsages.find((usage) => usage.id === form.usageId) ?? null,
    [form.availableUsages, form.usageId]
  );
  const selectedSousClasse = form.vehicules[0]?.sousClasse ?? "";
  const usageTarifs = useQuery({
    queryKey: ["referentiel", "tarifs-usage", "entry", form.usageId, form.compagnieAssuranceId, form.dateEffet],
    queryFn: () => referenceApi.list("tarifs-usage", {
      usageId: form.usageId,
      compagnieAssuranceId: form.compagnieAssuranceId || undefined,
      dateReference: form.dateEffet,
    }),
    enabled: Boolean(form.usageId && selectedUsage?.bySousClasse),
    staleTime: 60_000,
  });
  const assignedGrilleId = typeof selectedConvention?.grilleTarifaireId === "string" ? selectedConvention.grilleTarifaireId : "";
  const shouldCheckConventionGrille = typeContrat === "CONVENTION" && Boolean(assignedGrilleId && form.usageId);
  const conventionGrilleLines = useQuery({
    queryKey: ["entry-convention-grille-lines", assignedGrilleId, form.usageId],
    queryFn: () => referenceApi.pricingLines({ grilleId: assignedGrilleId, usageId: form.usageId }),
    enabled: shouldCheckConventionGrille,
    staleTime: 60_000,
  });
  const conventionPersonneFormules = useQuery({
    queryKey: ["entry-convention-personne-formules", assignedGrilleId, form.usageId],
    queryFn: () => referenceApi.personGuaranteeFormulas({ grilleId: assignedGrilleId, usageId: form.usageId }),
    enabled: shouldCheckConventionGrille,
    staleTime: 60_000,
  });
  const conventionGrilleChecking = shouldCheckConventionGrille && (conventionGrilleLines.isLoading || conventionPersonneFormules.isLoading);
  const conventionGrilleConfigured = shouldCheckConventionGrille
    && !conventionGrilleChecking
    && ((conventionGrilleLines.data?.length ?? 0) > 0 || (conventionPersonneFormules.data?.length ?? 0) > 0);
  const availableSousClasses = useMemo(() => {
    if (!selectedUsage?.bySousClasse) {
      return [];
    }
    const configuredIds = new Set(
      (usageTarifs.data ?? [])
        .map((tarif) => String(tarif.sousClasseId ?? ""))
        .filter(Boolean),
    );
    return (form.refs.sousClasses.data ?? []).filter(
      (item) => item.actif !== false && configuredIds.has(item.id),
    );
  }, [form.refs.sousClasses.data, selectedUsage?.bySousClasse, usageTarifs.data]);
  const conventionStartBlockedReason = conventionStartBlockReason({
    typeContrat,
    conventionSelected: Boolean(form.conventionId),
    usageSelected: Boolean(form.usageId),
    assignedGrilleId,
    checking: conventionGrilleChecking,
    configured: conventionGrilleConfigured,
  });

  const canStart = assurance === "assistance"
    ? Boolean(
        assistanceType
        && compagnieAssistanceId
        && (assistanceType === "Assistance Automobile" || produitAssistanceId)
      )
    : assurance === "automobile"
      && Boolean(typeContrat)
      && (typeContrat !== "PARTICULIER" || Boolean(categorieClientId))
      && (typeContrat !== "CONVENTION" || Boolean(
        form.compagnieAssuranceId
        && form.conventionId
        && form.usageId
        && (!selectedUsage?.bySousClasse || selectedSousClasse)
        && !conventionStartBlockedReason
      ));

  const createDraftMutation = useMutation({
    mutationFn: contractCreationApi.createContratDraft,
    onSuccess: (draft) => {
      if (prospectionMode) {
        navigate(`/app/production/prospection/devis/flotte/${draft.id}`);
        return;
      }
      if (typeContrat === "PARTICULIER") {
        navigate(`/app/production/ajouter-dossier/particulier/${draft.id}?categorieClientId=${encodeURIComponent(categorieClientId)}`);
        return;
      }
      if (typeContrat === "FLOTTE") {
        navigate(`/app/production/ajouter-dossier/flotte/${draft.id}`);
        return;
      }
      if (typeContrat === "CONVENTION") {
        navigate(`/app/production/ajouter-dossier/convention/${draft.id}`);
      }
    },
  });

  const handleStart = () => {
    if (assurance === "assistance" && assistanceType === "Assistance Voyage") {
      navigate(`/app/production/ajouter-dossier/assistance-voyage?compagnieId=${encodeURIComponent(compagnieAssistanceId)}&produitId=${encodeURIComponent(produitAssistanceId)}`);
      return;
    }
    if (assurance === "assistance" && assistanceType === "Assistance Automobile") {
      navigate(`/app/production/ajouter-dossier/assistance-automobile?compagnieId=${encodeURIComponent(compagnieAssistanceId)}`);
      return;
    }
    if (!typeContrat) {
      return;
    }
    createDraftMutation.mutate({
      ...form.request,
      prospection: prospectionMode,
      typeContrat,
      compagnieAssuranceId: form.compagnieAssuranceId || undefined,
      conventionId: typeContrat === "CONVENTION" ? form.conventionId || undefined : undefined,
      usageId: typeContrat === "FLOTTE" ? undefined : form.usageId || undefined,
      grilleTarifaireId: typeContrat === "CONVENTION" ? assignedGrilleId || undefined : form.grilleTarifaireId || undefined,
      clients: typeContrat === "PARTICULIER"
        ? form.request.clients.map((client) =>
            client.role === "SOUSCRIPTEUR"
              ? { ...client, client: { ...client.client, categorieClientId } }
              : client
          )
        : form.request.clients,
    });
  };

  return (
    <div className="mx-auto grid w-full max-w-5xl gap-6">
      <div>
        <div className="text-sm font-medium text-emerald-700">Production</div>
        <h1 className="mt-1 text-xl font-semibold tracking-tight">{prospectionMode ? "Ajouter devis" : "Ajouter un dossier"}</h1>
      </div>

      <Card className="overflow-hidden border-border/70 shadow-none">
        <CardHeader className="bg-emerald-600 text-white">
          <CardTitle className="flex items-center justify-center gap-2 text-base uppercase">
            <FilePlus2 className="size-4" />
            {prospectionMode ? "Ajouter devis" : "Ajouter un dossier"}
          </CardTitle>
        </CardHeader>
        <CardContent className="grid gap-5 p-6">
          <div className="grid gap-4 md:grid-cols-2">
            <Field label="Assurance">
              <Select disabled={prospectionMode} value={assurance} onValueChange={(value) => {
                setAssurance(value);
                setTypeContrat("");
                setAssistanceType("");
                setCompagnieAssistanceId("");
                setProduitAssistanceId("");
              }}>
                <SelectTrigger><SelectValue placeholder="Choisir une option" /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="automobile">Automobile</SelectItem>
                  <SelectItem value="assistance">Assistance</SelectItem>
                  <SelectItem value="risques-divers" disabled>Risques divers</SelectItem>
                </SelectContent>
              </Select>
            </Field>

            {assurance === "automobile" ? (
              <Field label="Type du dossier">
                <Select disabled={prospectionMode} value={typeContrat} onValueChange={(value) => {
                  setTypeContrat(value as TypeContrat);
                  setCategorieClientId("");
                  form.setCompagnieAssuranceId("");
                  form.setConventionId("");
                  form.setUsageId("");
                }}>
                  <SelectTrigger><SelectValue placeholder="Choisir une option" /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="FLOTTE">
                      <span className="inline-flex items-center gap-2"><Users className="size-4" /> Flotte entreprise</span>
                    </SelectItem>
                    {!prospectionMode ? (
                      <>
                        <SelectItem value="PARTICULIER">
                          <span className="inline-flex items-center gap-2"><Car className="size-4" /> Particulier</span>
                        </SelectItem>
                        <SelectItem value="CONVENTION">
                          <span className="inline-flex items-center gap-2"><Building2 className="size-4" /> Convention</span>
                        </SelectItem>
                      </>
                    ) : null}
                  </SelectContent>
                </Select>
              </Field>
            ) : null}

            {assurance === "assistance" ? (
              <Field label="Type d’assistance">
                <Select value={assistanceType} onValueChange={(value) => {
                  setAssistanceType(value);
                  setCompagnieAssistanceId("");
                  setProduitAssistanceId("");
                }}>
                  <SelectTrigger><SelectValue placeholder="Choisir une option" /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="Assistance Voyage">
                      <span className="inline-flex items-center gap-2"><Plane className="size-4" /> Assistance voyage</span>
                    </SelectItem>
                    <SelectItem value="Assistance Automobile">
                      <span className="inline-flex items-center gap-2"><Car className="size-4" /> Assistance automobile</span>
                    </SelectItem>
                  </SelectContent>
                </Select>
              </Field>
            ) : null}

            {assurance === "assistance" && assistanceType ? (
              <>
                <Field label="Compagnie d’assistance">
                  <Select value={compagnieAssistanceId} onValueChange={(value) => {
                    setCompagnieAssistanceId(value);
                    setProduitAssistanceId("");
                  }}>
                    <SelectTrigger><SelectValue placeholder="Choisir une compagnie" /></SelectTrigger>
                    <SelectContent>
                      {(assistanceCompanies.data ?? []).map((company) => (
                        <SelectItem key={company.id} value={company.id}>{company.libelle}</SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </Field>
                {assistanceType === "Assistance Voyage" ? (
                  <Field label="Produit">
                    <Select
                      value={produitAssistanceId}
                      onValueChange={setProduitAssistanceId}
                      disabled={!compagnieAssistanceId || assistanceProducts.isLoading}
                    >
                      <SelectTrigger><SelectValue placeholder="Choisir un produit" /></SelectTrigger>
                      <SelectContent>
                        {(assistanceProducts.data ?? []).map((product) => (
                          <SelectItem key={product.id} value={product.id}>{product.libelle}</SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </Field>
                ) : null}
              </>
            ) : null}
          </div>

          {typeContrat === "PARTICULIER" ? (
            <div className="grid gap-4 md:grid-cols-2">
              <Field label="Catégorie">
                <Select
                  value={categorieClientId}
                  onValueChange={setCategorieClientId}
                  disabled={form.refs.categoriesClient.isLoading || form.refs.categoriesClient.isError || categoriesClientBlocked}
                >
                  <SelectTrigger><SelectValue placeholder="Choisir une option" /></SelectTrigger>
                  <SelectContent>
                    {form.refs.categoriesClient.isLoading ? (
                      <SelectItem value="loading" disabled>Chargement des catégories...</SelectItem>
                    ) : null}
                    {categoriesClientBlocked ? (
                      <SelectItem value="empty" disabled>Aucune catégorie configurée</SelectItem>
                    ) : null}
                    {categoriesClient.map((categorie) => (
                      <SelectItem key={categorie.id} value={categorie.id}>{categorie.libelle}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                {form.refs.categoriesClient.isError ? (
                  <p className="mt-1 text-xs text-red-600">Impossible de charger les catégories client.</p>
                ) : null}
              </Field>
            </div>
          ) : null}

          {typeContrat === "CONVENTION" ? (
            <div className="grid gap-4 md:grid-cols-2">
              <Field label="Compagnie">
                <Select value={form.compagnieAssuranceId} onValueChange={(value) => {
                  form.setCompagnieAssuranceId(value);
                  form.setConventionId("");
                  form.setUsageId("");
                }}>
                  <SelectTrigger><SelectValue placeholder="Choisir une option" /></SelectTrigger>
                  <SelectContent>
                    {form.refs.compagnies.data?.map((compagnie) => (
                      <SelectItem key={compagnie.id} value={compagnie.id}>{compagnie.libelle}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
              <Field label="Convention">
                <Select value={form.conventionId} onValueChange={form.setConventionId} disabled={!form.compagnieAssuranceId}>
                  <SelectTrigger><SelectValue placeholder="Choisir une option" /></SelectTrigger>
                  <SelectContent>
                    {filteredConventions.map((convention) => (
                      <SelectItem key={convention.id} value={convention.id}>{convention.code ? `${convention.code} - ` : ""}{convention.libelle}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </Field>
              <Field label="Usage">
                <Select
                  value={form.usageId}
                  onValueChange={(value) => {
                    form.setUsageId(value);
                    form.setVehicules(form.vehicules.map((vehicule, index) => (
                      index === 0
                        ? { ...vehicule, usageId: value, sousClasse: undefined, cylindree: undefined }
                        : vehicule
                    )));
                  }}
                  disabled={!form.conventionId || form.availableUsages.length === 0}
                >
                  <SelectTrigger><SelectValue placeholder="Choisir une option" /></SelectTrigger>
                  <SelectContent>
                    {form.availableUsages.map((usage) => (
                      <SelectItem key={usage.id} value={usage.id}>{usage.code ? `${usage.code} - ` : ""}{usage.libelle}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                {conventionStartBlockedReason ? (
                  <p className="mt-1 text-xs text-red-600">{conventionStartBlockedReason}</p>
                ) : null}
              </Field>
              {selectedUsage?.bySousClasse ? (
                <Field label="Sous-classe" required>
                  <Select
                    value={selectedSousClasse}
                    onValueChange={(value) => form.setVehicules(form.vehicules.map((vehicule, index) => (
                      index === 0 ? { ...vehicule, usageId: form.usageId, sousClasse: value } : vehicule
                    )))}
                    disabled={usageTarifs.isLoading || availableSousClasses.length === 0}
                  >
                    <SelectTrigger><SelectValue placeholder="Choisir une sous-classe" /></SelectTrigger>
                    <SelectContent>
                      {availableSousClasses.map((sousClasse) => (
                        <SelectItem key={sousClasse.id} value={sousClasse.code ?? sousClasse.libelle}>
                          {sousClasse.code ? `${sousClasse.code} - ` : ""}{sousClasse.libelle}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  {!usageTarifs.isLoading && availableSousClasses.length === 0 ? (
                    <p className="mt-1 text-xs text-red-600">Aucune sous-classe active n’est tarifée pour cet usage.</p>
                  ) : null}
                </Field>
              ) : null}
            </div>
          ) : null}

          <div>
            <Button
              type="button"
              onClick={handleStart}
              disabled={!canStart || createDraftMutation.isPending}
              className="bg-emerald-600 text-white hover:bg-emerald-700 disabled:bg-muted disabled:text-muted-foreground"
            >
              {createDraftMutation.isPending ? "Création..." : "Ajouter"}
              <ArrowRight className="size-4" />
            </Button>
            {createDraftMutation.isError ? (
              <p className="mt-2 text-xs text-red-600">
                {createDraftMutation.error instanceof Error ? createDraftMutation.error.message : "Création du brouillon impossible"}
              </p>
            ) : null}
          </div>
        </CardContent>
      </Card>
    </div>
  );
}

function conventionStartBlockReason({
  typeContrat,
  conventionSelected,
  usageSelected,
  assignedGrilleId,
  checking,
  configured,
}: {
  typeContrat: TypeContrat | "";
  conventionSelected: boolean;
  usageSelected: boolean;
  assignedGrilleId: string;
  checking: boolean;
  configured: boolean;
}) {
  if (typeContrat !== "CONVENTION" || !conventionSelected) {
    return "";
  }
  if (!assignedGrilleId) {
    return "Cette convention n'a pas de grille tarifaire affectée.";
  }
  if (!usageSelected) {
    return "";
  }
  if (checking) {
    return "Vérification de la grille tarifaire...";
  }
  if (!configured) {
    return "La grille affectée à cette convention ne contient aucun tarif/formule pour cet usage.";
  }
  return "";
}
