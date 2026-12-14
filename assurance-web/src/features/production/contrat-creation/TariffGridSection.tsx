import { useEffect, useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Edit, LoaderCircle, Plus, RefreshCw, Settings, TriangleAlert } from "lucide-react";
import { toast } from "@/lib/toast";
import { AutocompleteSelect } from "@/components/ui/autocomplete-select";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { TableRowsSkeleton } from "@/components/shared/table-rows-skeleton";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { pricingApi } from "../api/pricing";
import { referenceApi } from "../api/references";
import { Field } from "../components/Field";
import { GrilleTarifaireConfigurator } from "../components/GrilleTarifaireConfigurator";
import { GrilleTarifaireDialog } from "../components/GrilleTarifaireDialog";
import { SectionCard } from "../components/SectionCard";
import { grilleTarifaireSchema } from "../schemas";
import { money, moneyAmount, roundMoney, text } from "../utils/format";
import type {
  ContratSummary,
  DraftTariffRecalculation,
  QuittancePreview,
  ReferenceOption,
  UpsertGrilleTarifaireRequest,
} from "../types";
import type { ContratCreationFormState, ContratSectionKey } from "./useContratCreationForm";

export function TariffGridSection({
  form,
  openSection,
  onSectionOpenChange,
}: {
  form: ContratCreationFormState;
  openSection?: ContratSectionKey;
  onSectionOpenChange?: (section: ContratSectionKey, open: boolean) => void;
}) {
  const queryClient = useQueryClient();
  const [grilleDialogOpen, setGrilleDialogOpen] = useState(false);
  const [configuratorOpen, setConfiguratorOpen] = useState(false);
  const [editingGrille, setEditingGrille] = useState<ReferenceOption | null>(null);
  const [selectedUsageId, setSelectedUsageId] = useState("");
  const [recalculationDialogOpen, setRecalculationDialogOpen] = useState(false);

  const filteredGrilles = (form.refs.grilles.data ?? []).filter(
    (grille) => !form.compagnieAssuranceId || grille.compagnieAssuranceId === form.compagnieAssuranceId
  );
  const selectedGrille = filteredGrilles.find((grille) => grille.id === form.grilleTarifaireId) ?? null;
  const usageOptions = form.availableUsages;
  const allowedUsageIds = usageOptions.map((usage) => usage.id);
  const recalculationPreview = form.tariffRecalculationPreviewQuery.data;
  const showRecalculationAction = Boolean(
    recalculationPreview?.recalculNecessaire || recalculationPreview?.blocages.length
  );

  const lignes = useQuery({
    queryKey: ["lignes-grille", "contrat-summary", form.grilleTarifaireId],
    queryFn: () => referenceApi.pricingLines({ grilleId: form.grilleTarifaireId }),
    enabled: Boolean(form.grilleTarifaireId),
  });
  const formules = useQuery({
    queryKey: ["formules-garantie-personne", "contrat-summary", form.grilleTarifaireId],
    queryFn: () => referenceApi.personGuaranteeFormulas({ grilleId: form.grilleTarifaireId }),
    enabled: Boolean(form.grilleTarifaireId),
  });
  const savingSelection = form.saveDraftMutation.isPending
    && Boolean(form.saveDraftMutation.variables && "grilleTarifaireId" in form.saveDraftMutation.variables);
  const loadingTariffs = Boolean(form.grilleTarifaireId) && (
    lignes.isPending || formules.isPending
    || (lignes.isFetching && !lignes.data) || (formules.isFetching && !formules.data)
  );
  const tariffLoadFailed = Boolean(form.grilleTarifaireId) && (
    (lignes.isError && !lignes.data) || (formules.isError && !formules.data)
  );
  const showTariffSkeleton = savingSelection || loadingTariffs;

  const usageTabs = useMemo(() => {
    const usageIds = new Set<string>();
    for (const ligne of lignes.data ?? []) {
      if (ligne.usageId) usageIds.add(String(ligne.usageId));
    }
    for (const formule of formules.data ?? []) {
      if (formule.usageId) usageIds.add(String(formule.usageId));
    }
    const allowed = new Set(allowedUsageIds);
    return usageOptions.filter((usage) => usageIds.has(usage.id) && allowed.has(usage.id));
  }, [allowedUsageIds, formules.data, lignes.data, usageOptions]);

  const activeUsageId = selectedUsageId || usageTabs[0]?.id || "";
  const activeUsage = usageTabs.find((usage) => usage.id === activeUsageId) ?? null;
  const visibleLignes = (lignes.data ?? []).filter(
    (ligne) => !activeUsageId || !ligne.usageId || String(ligne.usageId) === activeUsageId
  );
  const tauxLignes = visibleLignes.filter(isTauxLine);
  const capitalLignes = visibleLignes.filter((ligne) => !isTauxLine(ligne));
  const visibleFormules = (formules.data ?? []).filter(
    (formule) => !activeUsageId || !formule.usageId || String(formule.usageId) === activeUsageId
  );

  useEffect(() => {
    if (selectedUsageId && usageTabs.some((usage) => usage.id === selectedUsageId)) {
      return;
    }
    setSelectedUsageId(usageTabs[0]?.id ?? "");
  }, [selectedUsageId, usageTabs]);

  const saveGrille = useMutation({
    mutationFn: ({ id, payload }: { id?: string; payload: UpsertGrilleTarifaireRequest }) =>
      id ? pricingApi.updateGrid(id, payload) : pricingApi.createGrid(payload),
    onSuccess: async (grille) => {
      form.setGrilleTarifaireId(grille.id);
      setGrilleDialogOpen(false);
      setEditingGrille(null);
      await queryClient.invalidateQueries({ queryKey: ["referentiel", "grilles-tarifaires"] });
      toast.success("Grille tarifaire enregistrée");
    },
    onError: showError,
  });

  const openConfigurator = () => {
    if (!selectedGrille) {
      toast.error("Sélectionnez une grille tarifaire");
      return;
    }
    setConfiguratorOpen(true);
  };

  return (
    <SectionCard
      title="Grille tarifaire"
      badge={form.savedSections.grille ? "Validé" : selectedGrille ? selectedGrille.libelle : "Obligatoire"}
      tone="production"
      open={openSection === "grille"}
      onOpenChange={(open) => onSectionOpenChange?.("grille", open)}
    >
      <div className="grid gap-4">
        <div className="grid gap-3 md:grid-cols-[minmax(260px,420px)_1fr]">
          <Field label="Grille tarifaire" required>
            <AutocompleteSelect
              value={form.grilleTarifaireId}
              disabled={form.saveDraftMutation.isPending || form.saveTargetDraftMutation.isPending || form.tariffRecalculationMutation.isPending}
              onValueChange={form.setGrilleTarifaireId}
              options={filteredGrilles.map((grille) => ({
                value: grille.id,
                label: grille.libelle,
                keywords: [grille.code, grille.compagnieAssuranceLibelle, grille.description].filter(Boolean).join(" "),
              }))}
              placeholder="Sélectionner une grille"
              emptyText="Aucune grille pour cette compagnie"
              invalidText="Sélectionnez une grille existante ou créez-en une."
            />
            {form.validationErrors.grilleTarifaireId ? <span className="text-xs text-red-600">{form.validationErrors.grilleTarifaireId}</span> : null}
          </Field>
          <div className="flex items-end text-sm text-muted-foreground">
            {savingSelection ? (
              <div role="status" className="flex items-center gap-2">
                <LoaderCircle className="size-4 shrink-0 animate-spin motion-reduce:animate-none" aria-hidden="true" />
                Enregistrement de la grille…
              </div>
            ) : selectedGrille ? (
              <div className="flex flex-wrap items-center gap-2">
                {selectedGrille.compagnieAssuranceLibelle ? <Badge variant="outline">{selectedGrille.compagnieAssuranceLibelle}</Badge> : null}
                {selectedGrille.description ? <span>{selectedGrille.description}</span> : <span>Modèle tarifaire sélectionné pour ce contrat flotte.</span>}
              </div>
            ) : (
              <span>Choisissez une grille existante ou créez une grille avant de renseigner les garanties.</span>
            )}
          </div>
        </div>
        <div className="flex flex-wrap justify-end gap-2 border-t pt-3">
          {showRecalculationAction ? (
            <Button
              type="button"
              size="sm"
              variant="outline"
              disabled={!selectedGrille || form.saveDraftMutation.isPending || form.tariffRecalculationPreviewQuery.isFetching}
              onClick={() => setRecalculationDialogOpen(true)}
            >
              {recalculationPreview?.blocages.length ? <TriangleAlert className="size-4" /> : <RefreshCw className="size-4" />}
              {recalculationPreview?.blocages.length ? "Vérifier les tarifs" : "Recalculer les tarifs"}
            </Button>
          ) : null}
          <Button
            type="button"
            size="sm"
            variant="outline"
            disabled={savingSelection}
            onClick={() => {
              if (!form.compagnieAssuranceId) {
                toast.error("Choisissez une compagnie dans la section contrat avant de créer une grille");
                return;
              }
              setEditingGrille(selectedGrille);
              setGrilleDialogOpen(true);
            }}
          >
            {selectedGrille ? <Edit className="size-4" /> : <Plus className="size-4" />}
            {selectedGrille ? "Modifier grille" : "Créer grille"}
          </Button>
          <Button type="button" size="sm" disabled={!selectedGrille || savingSelection} onClick={openConfigurator}>
            <Settings className="size-4" />
            Configurer
          </Button>
        </div>

        {form.grilleTarifaireId && !showTariffSkeleton && !tariffLoadFailed ? (
          <div className="flex flex-wrap items-center gap-2">
            {usageTabs.map((usage) => {
              const active = usage.id === activeUsageId;
              return (
                <Button
                  key={usage.id}
                  type="button"
                  variant={active ? "default" : "outline"}
                  className={active ? "bg-emerald-600 text-white hover:bg-emerald-700" : ""}
                  onClick={() => setSelectedUsageId(usage.id)}
                >
                  {usage.code ? `Usage ${usage.code}` : usage.libelle}
                </Button>
              );
            })}
            <Button type="button" size="icon" className="bg-emerald-600 text-white hover:bg-emerald-700" onClick={openConfigurator}>
              <Plus className="size-4" />
            </Button>
          </div>
        ) : null}

        <div className="rounded-md border">
          <div className="flex items-center justify-between border-b px-3 py-2">
            <div className="text-sm font-semibold text-blue-600">Garanties véhicule</div>
            {!showTariffSkeleton && activeUsage ? <Badge variant="outline">{activeUsage.code ? `Usage ${activeUsage.code}` : activeUsage.libelle}</Badge> : null}
          </div>
          {!savingSelection && loadingTariffs ? (
            <p role="status" className="px-3 pt-3 text-sm text-muted-foreground">Chargement des tarifs…</p>
          ) : null}
          {!showTariffSkeleton && tariffLoadFailed ? (
            <div className="flex flex-wrap items-center justify-between gap-2 p-3 text-sm">
              <p role="alert" className="text-destructive">Impossible de charger les tarifs de cette grille.</p>
              <Button type="button" size="sm" variant="outline" onClick={() => {
                if (lignes.isError) void lignes.refetch();
                if (formules.isError) void formules.refetch();
              }}>
                <RefreshCw className="size-4" />
                Réessayer
              </Button>
            </div>
          ) : <div aria-busy={showTariffSkeleton} className="grid gap-4 p-3 xl:grid-cols-[minmax(420px,1fr)_minmax(520px,1fr)]">
            <TauxLinesTable
              lines={tauxLignes}
              loading={showTariffSkeleton}
              emptyText={!form.grilleTarifaireId ? "Aucune grille sélectionnée." : "Aucune garantie par taux pour cet usage."}
            />
            <CapitalLinesTable
              lines={capitalLignes}
              loading={showTariffSkeleton}
              emptyText={!form.grilleTarifaireId ? "Aucune grille sélectionnée." : "Aucune garantie par capital ou prime pour cet usage."}
            />
          </div>}
        </div>

        {!showTariffSkeleton && !tariffLoadFailed && visibleFormules.length > 0 ? (
          <PersonnesLinesTable formules={visibleFormules} canConfigure={Boolean(selectedGrille)} onConfigure={openConfigurator} />
        ) : null}
      </div>

      <GrilleTarifaireDialog
        open={grilleDialogOpen}
        onOpenChange={setGrilleDialogOpen}
        grille={editingGrille}
        defaultCompagnieAssuranceId={form.compagnieAssuranceId}
        hideCompagnie
        compagnies={form.refs.compagnies.data ?? []}
        submitting={saveGrille.isPending}
        onSubmit={(payload) => {
          const parsed = grilleTarifaireSchema.safeParse(payload);
          if (!parsed.success) {
            toast.error(parsed.error.issues[0]?.message ?? "Formulaire incomplet");
            return;
          }
          saveGrille.mutate({ id: editingGrille?.id, payload });
        }}
      />

      <TariffRecalculationDialog
        open={recalculationDialogOpen || Boolean(form.pendingGrilleTarifaireId)}
        onOpenChange={(open) => {
          if (form.tariffRecalculationMutation.isPending) return;
          setRecalculationDialogOpen(open);
          if (!open) form.cancelTariffGridChange();
        }}
        switching={Boolean(form.pendingGrilleTarifaireId)}
        loading={form.tariffRecalculationPreviewQuery.isFetching}
        error={form.tariffRecalculationPreviewQuery.error}
        onRetry={() => void form.tariffRecalculationPreviewQuery.refetch()}
        preview={recalculationPreview}
        draft={form.draftQuery.data}
        applying={form.tariffRecalculationMutation.isPending}
        onApply={() => form.tariffRecalculationMutation.mutate(undefined, {
          onSuccess: () => {
            setRecalculationDialogOpen(false);
            toast.success("Grille et tarifs actualisés");
          },
        })}
      />

      <Sheet open={configuratorOpen} onOpenChange={setConfiguratorOpen}>
        <SheetContent
          side="right"
          className="inset-y-2 right-2 h-auto w-[min(calc(100%_-_1rem),1180px)] gap-0 overflow-hidden rounded-lg border shadow-xl sm:inset-y-3 sm:right-3 sm:w-[min(calc(100%_-_1.5rem),1180px)] sm:max-w-none"
        >
          <SheetHeader className="shrink-0 border-b pr-12">
            <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
              <SheetTitle>Configurer la grille</SheetTitle>
              {selectedGrille ? (
                <Badge variant="outline">{usageOptions.length} usage{usageOptions.length === 1 ? "" : "s"}</Badge>
              ) : null}
            </div>
            <SheetDescription className="[overflow-wrap:anywhere]">
              {[selectedGrille?.libelle, selectedGrille?.compagnieAssuranceLibelle, selectedGrille?.description]
                .map((value) => value?.trim())
                .filter((value) => value && value !== "-")
                .join(" · ") || "Grille tarifaire"}
            </SheetDescription>
          </SheetHeader>
          <div className="min-h-0 min-w-0 flex-1 overflow-y-auto overscroll-contain p-4">
            {selectedGrille ? (
              <GrilleTarifaireConfigurator
                grille={selectedGrille}
                garanties={form.refs.garanties.data ?? []}
                usages={usageOptions}
                categoriesTransport={form.refs.categoriesTransport.data ?? []}
                allowedUsageIds={allowedUsageIds}
                showSummary={false}
                queryScope={`flotte-${form.draftId ?? selectedGrille.id}`}
                onSaved={() => {
                  setConfiguratorOpen(false);
                  void form.tariffRecalculationPreviewQuery.refetch();
                }}
              />
            ) : null}
          </div>
        </SheetContent>
      </Sheet>
    </SectionCard>
  );
}

function TariffRecalculationDialog({
  open,
  onOpenChange,
  preview,
  draft,
  applying,
  onApply,
  switching,
  loading,
  error,
  onRetry,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  preview?: DraftTariffRecalculation;
  draft?: ContratSummary;
  applying: boolean;
  onApply: () => void;
  switching: boolean;
  loading: boolean;
  error: Error | null;
  onRetry: () => void;
}) {
  const difference = amountDifference(preview?.avant?.primeTotale, preview?.apres?.primeTotale);
  const guaranteeChanges = tariffGuaranteeChanges(preview, draft);
  const changed = guaranteeChanges.filter((change) => change.changed);
  const unchanged = guaranteeChanges.filter((change) => !change.changed);
  const waiting = loading || (!preview && !error);
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="flex h-[min(820px,90dvh)] max-h-[90dvh] flex-col gap-0 overflow-hidden p-0 sm:max-w-6xl" showCloseButton={!applying}>
        <DialogHeader className="shrink-0 border-b px-6 py-5 pr-12 text-left">
          <DialogTitle>{switching ? "Changer de grille tarifaire" : "Recalculer les tarifs"}</DialogTitle>
          <DialogDescription>
            Le parc, les usages, les garanties sélectionnées et les assistances sont conservés.
          </DialogDescription>
        </DialogHeader>

        <div className="min-h-0 flex-1 overflow-auto p-4 sm:p-6" aria-busy={waiting}>
        {waiting ? (
          <div className="grid gap-6">
            <div role="status" className="flex items-center gap-3 text-sm font-medium">
              <LoaderCircle className="size-5 shrink-0 animate-spin text-emerald-600 motion-reduce:animate-none" aria-hidden="true" />
              Vérification des usages et calcul des tarifs...
            </div>
            <div aria-hidden="true" className="grid grid-cols-3 gap-3 motion-safe:animate-pulse">
              {[0, 1, 2].map((item) => <div key={item} className="h-20 rounded-md bg-muted" />)}
            </div>
            <div aria-hidden="true" className="grid gap-3 motion-safe:animate-pulse">
              {[0, 1, 2, 3, 4].map((item) => <div key={item} className="h-12 rounded bg-muted/60" />)}
            </div>
          </div>
        ) : error ? (
          <Alert variant="destructive">
            <AlertTitle>Prévisualisation indisponible</AlertTitle>
            <AlertDescription>{error.message}</AlertDescription>
            <Button type="button" variant="outline" size="sm" className="mt-3" onClick={onRetry}><RefreshCw className="size-4" />Réessayer</Button>
          </Alert>
        ) : null}
        {!waiting && !error && switching && preview ? (
          <p className="mb-4 break-words text-sm font-medium">{preview.grilleActuelle || "Sans grille"} → {preview.grilleCible}</p>
        ) : null}
        {!waiting && !error && preview?.blocages.length ? (
          <Alert variant="destructive">
            <TriangleAlert />
            <AlertTitle>Changement impossible · {preview.blocagesGroupes?.length || preview.blocages.length} problème(s)</AlertTitle>
            <AlertDescription>
              {preview.blocagesGroupes?.length ? (
                <div className="grid w-full gap-3">
                  {preview.blocagesGroupes.map((blocker) => (
                    <div key={`${blocker.garantieId}:${blocker.usageId}:${blocker.message}`} className="border-t pt-3 first:border-t-0 first:pt-0">
                      <p className="font-medium">{blocker.garantie}{blocker.usage ? ` · Usage ${blocker.usage}` : ""}</p>
                      <p>{blocker.message}</p>
                      <details className="mt-1 text-foreground">
                        <summary className="cursor-pointer text-sm">{blocker.cibles.length} cible(s) concernée(s)</summary>
                        <ul className="mt-2 grid gap-1 pl-4 text-xs text-muted-foreground">
                          {blocker.cibles.map((target, index) => <li key={`${target}:${index}`}>{target}</li>)}
                        </ul>
                      </details>
                    </div>
                  ))}
                </div>
              ) : preview.blocages.map((blocker) => <p key={blocker}>{blocker}</p>)}
            </AlertDescription>
          </Alert>
        ) : !waiting && !error && preview ? (
          <div className="mb-5 grid grid-cols-1 divide-y border-y bg-muted/30 text-sm sm:grid-cols-3 sm:divide-x sm:divide-y-0 [&>div]:p-4">
            <TariffAmount label="Total actuel TTC" value={preview.avant?.primeTotale} />
            <TariffAmount label="Nouveau total TTC" value={preview.apres?.primeTotale} emphasized />
            <TariffAmount label="Écart TTC" value={difference} emphasized={difference != null && difference !== 0} />
          </div>
        ) : null}

        {!waiting && !error && preview?.applicable && !preview.recalculNecessaire ? (
          <p className="text-sm text-muted-foreground">Les tarifs enregistrés sont déjà à jour.</p>
        ) : null}
        {!waiting && !error && preview?.applicable ? (
          <div className="grid gap-4">
            <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
              <span className="font-medium">{changed.length} garantie(s) modifiée(s) · {unchanged.length} inchangée(s)</span>
              <span className="text-xs text-muted-foreground">Primes nettes en MAD</span>
            </div>
            {changed.length > 0 ? <TariffComparisonTable changes={changed} /> : <p className="text-sm text-muted-foreground">Aucun changement de prime ni de conditions de garantie.</p>}
            {unchanged.length > 0 ? (
              <details className="border-t pt-4">
                <summary className="cursor-pointer text-sm font-medium">Garanties inchangées ({unchanged.length})</summary>
                <div className="mt-3"><TariffComparisonTable changes={unchanged} /></div>
              </details>
            ) : null}
          </div>
        ) : null}
        </div>
        <DialogFooter className="shrink-0 border-t bg-background px-6 py-4">
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)} disabled={applying}>
            Annuler
          </Button>
          <Button
            type="button"
            onClick={onApply}
            disabled={!preview?.applicable || !preview.recalculNecessaire || applying || waiting || Boolean(error)}
          >
            <RefreshCw className={applying ? "size-4 animate-spin" : "size-4"} />
            {switching ? "Appliquer et recalculer" : "Appliquer le recalcul"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

type TariffGuarantee = NonNullable<QuittancePreview["garanties"]>[number];

function tariffGuaranteeChanges(preview?: DraftTariffRecalculation, draft?: ContratSummary) {
  const before = new Map((preview?.avant?.garanties ?? []).map((item) => [tariffGuaranteeKey(item), item]));
  return (preview?.apres?.garanties ?? []).map((after) => {
    const key = tariffGuaranteeKey(after);
    const current = before.get(key);
    const fields = changedTariffFields(current, after);
    const previousPremium = current?.primeNette;
    const nextPremium = after.primeNette;
    return {
      key,
      targetKey: `${after.vehiculeIndex == null ? "" : `v${after.vehiculeIndex}`}:${after.remorqueIndex == null ? "" : `r${after.remorqueIndex}`}`,
      target: tariffTargetLabel(after, draft),
      guarantee: [after.code, after.libelle].filter(Boolean).join(" - ") || "Garantie",
      fields,
      previousPremium,
      nextPremium,
      difference: amountDifference(previousPremium, nextPremium),
      premiumChanged: !sameNumber(previousPremium, nextPremium),
      changed: !current || fields.length > 0 || !sameNumber(previousPremium, nextPremium),
    };
  });
}

function amountDifference(before?: number | null, after?: number | null) {
  return before == null || after == null ? undefined : roundMoney(after - before);
}

function tariffMoney(value?: number | null) {
  return value == null ? "-" : moneyAmount(value);
}

function TariffComparisonTable({ changes }: { changes: ReturnType<typeof tariffGuaranteeChanges> }) {
  const groups = new Map<string, { target: string; changes: typeof changes }>();
  for (const change of changes) {
    const group = groups.get(change.targetKey) ?? { target: change.target, changes: [] };
    group.changes.push(change);
    groups.set(change.targetKey, group);
  }
  return (
    <div className="[&>[data-slot=table-container]]:overflow-visible">
      <Table className="min-w-[660px]">
        <TableHeader className="sticky top-0 z-10 bg-muted shadow-sm">
          <TableRow className="hover:bg-transparent">
            <TableHead className="w-[48%]">Garantie</TableHead>
            <TableHead className="text-right">Prime actuelle</TableHead>
            <TableHead className="text-right">Nouvelle prime</TableHead>
            <TableHead className="text-right">Écart</TableHead>
          </TableRow>
        </TableHeader>
        {[...groups.entries()]
          .sort(([left], [right]) => Number(left.startsWith(":r")) - Number(right.startsWith(":r")))
          .map(([key, group]) => (
          <TableBody key={key}>
            <TableRow className="bg-emerald-50 hover:bg-emerald-50 dark:bg-emerald-950/30 dark:hover:bg-emerald-950/30">
              <TableCell colSpan={4} className="whitespace-normal font-semibold">{group.target}</TableCell>
            </TableRow>
            {[...group.changes].sort((a, b) => Number(b.premiumChanged) - Number(a.premiumChanged)).map((change) => (
              <TableRow key={change.key}>
                <TableCell className="whitespace-normal align-top">
                  <div className="font-medium">{change.guarantee}</div>
                  {!change.premiumChanged ? <div className="mt-1 text-xs text-muted-foreground">Prime inchangée</div> : null}
                  {change.fields.length > 0 ? <div className="mt-1 grid gap-1 text-xs text-muted-foreground">{change.fields.map((field) => <div key={field}>{field}</div>)}</div> : null}
                </TableCell>
                <TableCell className="text-right align-top tabular-nums">{tariffMoney(change.previousPremium)}</TableCell>
                <TableCell className="text-right align-top font-semibold tabular-nums">{tariffMoney(change.nextPremium)}</TableCell>
                <TableCell className="text-right align-top tabular-nums">{change.difference != null && change.difference > 0 ? "+" : ""}{tariffMoney(change.difference)}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        ))}
      </Table>
    </div>
  );
}

function tariffGuaranteeKey(guarantee: TariffGuarantee) {
  return [
    guarantee.vehiculeIndex == null ? "" : `v${guarantee.vehiculeIndex}`,
    guarantee.remorqueIndex == null ? "" : `r${guarantee.remorqueIndex}`,
    guarantee.garantieId ?? guarantee.code ?? "",
  ].join(":");
}

function tariffTargetLabel(guarantee: TariffGuarantee, draft?: ContratSummary) {
  if (guarantee.vehiculeIndex != null) {
    const vehicle = draft?.vehicules?.[guarantee.vehiculeIndex];
    const registration = vehicle?.immatriculation || `Véhicule ${guarantee.vehiculeIndex + 1}`;
    return vehicle?.usageCode ? `${vehicle.usageCode} · ${registration}` : registration;
  }
  if (guarantee.remorqueIndex != null) {
    const trailer = draft?.remorques?.[guarantee.remorqueIndex];
    const registration = trailer?.immatriculation || `Remorque ${guarantee.remorqueIndex + 1}`;
    return trailer?.usageCode ? `${trailer.usageCode} · ${registration}` : registration;
  }
  return "Contrat";
}

function changedTariffFields(before: TariffGuarantee | undefined, after: TariffGuarantee) {
  if (!before) {
    return ["Nouvelle tarification appliquée"];
  }
  const changes: string[] = [];
  pushTextChange(changes, "Mode", before.modeSelectionne, after.modeSelectionne);
  pushTextChange(changes, "Base", sourceLabel(before.sourceValeurSelectionnee), sourceLabel(after.sourceValeurSelectionnee));
  pushTextChange(changes, "Formule", before.formule, after.formule);
  pushAmountChange(changes, "Décès", before.montantDeces, after.montantDeces);
  pushAmountChange(changes, "Invalidité", before.montantInvalidite, after.montantInvalidite);
  pushAmountChange(changes, "Frais médicaux", before.montantFraisMedicaux, after.montantFraisMedicaux);
  pushAmountChange(changes, "Hospitalisation", before.montantFraisHospitalisation, after.montantFraisHospitalisation);
  pushAmountChange(changes, "Frais funéraires", before.montantFraisFuneraires, after.montantFraisFuneraires);
  pushAmountChange(changes, "Chirurgie", before.montantFraisChirurgie, after.montantFraisChirurgie);
  pushAmountChange(changes, "Accessoire", before.accessoire, after.accessoire);
  pushAmountChange(changes, "Valeur vénale", before.valeurVenale, after.valeurVenale);
  pushAmountChange(changes, "Valeur à neuf", before.valeurNeuf, after.valeurNeuf);
  pushAmountChange(changes, "Valeur glace", before.valeurGlace, after.valeurGlace);
  pushAmountChange(changes, "Capital", before.capital, after.capital);
  pushPercentChange(changes, "Taux", before.taux, after.taux);
  pushPercentChange(changes, "Franchise", before.tauxFranchise, after.tauxFranchise);
  pushAmountChange(changes, "Franchise minimale", before.franchiseMinimale, after.franchiseMinimale);
  return changes;
}

function pushTextChange(changes: string[], label: string, before?: string, after?: string) {
  if ((before ?? "") !== (after ?? "")) {
    changes.push(`${label} : ${before || "-"} → ${after || "-"}`);
  }
}

function pushAmountChange(changes: string[], label: string, before?: number, after?: number) {
  if (!sameNumber(before, after)) {
    changes.push(`${label} : ${tariffMoney(before)} → ${tariffMoney(after)}`);
  }
}

function pushPercentChange(changes: string[], label: string, before?: number, after?: number) {
  if (!sameNumber(before, after)) {
    const formatRate = (value?: number) => value == null ? "-" : `${value.toLocaleString("fr-FR", { maximumFractionDigits: 8 })} %`;
    changes.push(`${label} : ${formatRate(before)} → ${formatRate(after)}`);
  }
}

function sameNumber(before?: number, after?: number) {
  if (before == null || after == null) {
    return before == null && after == null;
  }
  return Math.abs(before - after) < 0.000001;
}

function sourceLabel(source?: string) {
  if (source === "VENALE") return "Valeur vénale";
  if (source === "NEUF") return "Valeur à neuf";
  if (source === "GLACE") return "Valeur glace";
  if (source === "MANUEL" || source === "MANUELLE") return "Saisie manuelle";
  if (source === "AUCUNE") return "Aucune";
  return source ?? "";
}

function TariffAmount({ label, value, emphasized = false }: { label: string; value?: number | null; emphasized?: boolean }) {
  return (
    <div className="min-w-0">
      <div className="text-xs text-muted-foreground">{label}</div>
      <div className={emphasized ? "font-semibold tabular-nums" : "tabular-nums"}>{tariffMoney(value)} MAD</div>
    </div>
  );
}

function TauxLinesTable({
  lines,
  loading,
  emptyText,
}: {
  lines: ReferenceOption[];
  loading: boolean;
  emptyText: string;
}) {
  const groups = groupLinesByGarantie(lines);
  return (
    <div className="overflow-x-auto rounded-md border">
      <Table>
        <TableHeader>
          <TableRow className="bg-emerald-50 hover:bg-emerald-50 dark:bg-emerald-950/30 dark:hover:bg-emerald-950/30">
            <TableHead>Garantie</TableHead>
            <TableHead className="text-right">Taux de valeur</TableHead>
            <TableHead className="text-right">Franchise taux</TableHead>
            <TableHead className="text-right">Franchise minimum</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {loading ? <TableRowsSkeleton rows={2} colSpan={4} cellClassName="px-3 py-1.5" /> : lines.length === 0 ? (
            <TableRow>
              <TableCell colSpan={4} className="py-8 text-center text-muted-foreground">
                {emptyText}
              </TableCell>
            </TableRow>
          ) : (
            groups.map((group) =>
              group.lines.map((ligne, index) => (
                <TableRow key={ligne.id}>
                  {index === 0 ? (
                    <TableCell rowSpan={group.lines.length} className="align-middle font-semibold">
                      {lineLabel(ligne)}
                    </TableCell>
                  ) : null}
                  <TableCell className="text-right">{percentValue(ligne.taux)}</TableCell>
                  <TableCell className="text-right">{percentValue(ligne.tauxFranchise)}</TableCell>
                  <TableCell className="text-right">{money(ligne.franchiseMinimale)}</TableCell>
                </TableRow>
              ))
            )
          )}
        </TableBody>
      </Table>
    </div>
  );
}

function CapitalLinesTable({
  lines,
  loading,
  emptyText,
}: {
  lines: ReferenceOption[];
  loading: boolean;
  emptyText: string;
}) {
  const groups = groupLinesByGarantie(lines);
  return (
    <div className="overflow-x-auto rounded-md border">
      <Table>
        <TableHeader>
          <TableRow className="bg-emerald-50 hover:bg-emerald-50 dark:bg-emerald-950/30 dark:hover:bg-emerald-950/30">
            <TableHead>Garantie</TableHead>
            <TableHead className="text-right">Capital</TableHead>
            <TableHead className="text-right">Prime</TableHead>
            <TableHead className="text-right">Franchise taux</TableHead>
            <TableHead className="text-right">Franchise minimum</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {loading ? <TableRowsSkeleton rows={2} colSpan={5} cellClassName="px-3 py-1.5" /> : lines.length === 0 ? (
            <TableRow>
              <TableCell colSpan={5} className="py-8 text-center text-muted-foreground">
                {emptyText}
              </TableCell>
            </TableRow>
          ) : (
            groups.map((group) =>
              group.lines.map((ligne, index) => (
                <TableRow key={ligne.id}>
                  {index === 0 ? (
                    <TableCell rowSpan={group.lines.length} className="align-middle font-semibold">
                      {lineLabel(ligne)}
                    </TableCell>
                  ) : null}
                  <TableCell className="text-right">{money(ligne.capital)}</TableCell>
                  <TableCell className="text-right">{money(ligne.prime)}</TableCell>
                  <TableCell className="text-right">{percentValue(ligne.tauxFranchise)}</TableCell>
                  <TableCell className="text-right">{money(ligne.franchiseMinimale)}</TableCell>
                </TableRow>
              ))
            )
          )}
        </TableBody>
      </Table>
    </div>
  );
}

function PersonnesLinesTable({
  formules,
  canConfigure,
  onConfigure,
}: {
  formules: ReferenceOption[];
  canConfigure: boolean;
  onConfigure: () => void;
}) {
  return (
    <div className="overflow-x-auto rounded-md border">
      <div className="flex items-center justify-between gap-3 border-b px-3 py-2">
        <div className="text-sm font-semibold text-blue-600">Garanties personnes</div>
        <Button type="button" size="sm" variant="outline" disabled={!canConfigure} onClick={onConfigure}>
          <Settings className="size-4" />
          Configurer formules
        </Button>
      </div>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Garantie</TableHead>
            <TableHead>Formule</TableHead>
            <TableHead className="text-right">Décès</TableHead>
            <TableHead className="text-right">Invalidité</TableHead>
            <TableHead className="text-right">Frais médicaux</TableHead>
            <TableHead className="text-right">Frais hospitalisation</TableHead>
            <TableHead className="text-right">Frais funéraires</TableHead>
            <TableHead className="text-right">Frais chirurgie</TableHead>
            <TableHead className="text-right">Prime</TableHead>
            <TableHead className="text-right">Accessoire</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {formules.map((formule) => (
            <TableRow key={formule.id}>
              <TableCell className="font-semibold">{text(formule.garantieCode)}</TableCell>
              <TableCell>{formule.libelle}</TableCell>
              <TableCell className="text-right">{money(formule.montantDeces)}</TableCell>
              <TableCell className="text-right">{money(formule.montantInvalidite)}</TableCell>
              <TableCell className="text-right">{money(formule.montantFraisMedicaux)}</TableCell>
              <TableCell className="text-right">{money(formule.montantFraisHospitalisation)}</TableCell>
              <TableCell className="text-right">{money(formule.montantFraisFuneraires)}</TableCell>
              <TableCell className="text-right">{money(formule.montantFraisChirurgie)}</TableCell>
              <TableCell className="text-right">{money(formule.primeNette)}</TableCell>
              <TableCell className="text-right">{money(formule.accessoire)}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  );
}

function isTauxLine(ligne: ReferenceOption) {
  const mode = text(ligne.modeTarification);
  return mode === "TAUX" || (mode === "-" && text(ligne.taux) !== "-");
}

function lineLabel(ligne: ReferenceOption) {
  const code = text(ligne.garantieCode);
  if (code !== "-") {
    return code;
  }
  return text(ligne.libelle);
}

function groupLinesByGarantie(lines: ReferenceOption[]) {
  const groups: { key: string; lines: ReferenceOption[] }[] = [];
  for (const ligne of lines) {
    const key = String(ligne.garantieId ?? ligne.garantieCode ?? ligne.id);
    const previous = groups.at(-1);
    if (previous?.key === key) {
      previous.lines.push(ligne);
    } else {
      groups.push({ key, lines: [ligne] });
    }
  }
  return groups;
}

function percentValue(value: unknown) {
  const rendered = money(value);
  return rendered === "-" ? "-" : rendered;
}

function showError(error: unknown) {
  toast.error(error instanceof Error ? error.message : "Opération impossible");
}
