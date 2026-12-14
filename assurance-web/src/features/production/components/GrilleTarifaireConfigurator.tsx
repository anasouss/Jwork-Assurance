import { useEffect, useMemo, useState, type ReactNode } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, ChevronsUpDown, Plus, RefreshCw, Save, Trash2 } from "lucide-react";
import { toast } from "@/lib/toast";
import { useAuthStore } from "@/store/auth-store";
import { TableRowsSkeleton } from "@/components/shared";
import { AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent, AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle } from "@/components/ui/alert-dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { PermissionButton } from "@/components/shared/permission-button";
import { Checkbox } from "@/components/ui/checkbox";
import { Command, CommandEmpty, CommandGroup, CommandInput, CommandItem, CommandList } from "@/components/ui/command";
import { Input } from "@/components/ui/input";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { pricingApi } from "../api/pricing";
import { referenceApi } from "../api/references";
import { MoneyInput } from "./MoneyInput";
import { configuredGridUsageIds } from "../utils/configured-grid-usages";
import { numberValue, text, toNumber } from "../utils/format";
import type {
  ReferenceOption,
  UpsertFormuleGarantiePersonneRequest,
  UpsertGrilleUsageConfigurationRequest,
  UpsertLigneGrilleTarifaireRequest,
} from "../types";

type Props = {
  grille: ReferenceOption;
  garanties: ReferenceOption[];
  usages: ReferenceOption[];
  categoriesTransport: ReferenceOption[];
  allowedUsageIds?: string[];
  contextLabel?: string;
  queryScope?: string;
  onSaved?: () => void | Promise<void>;
};

type MatrixLine = UpsertLigneGrilleTarifaireRequest & {
  localKey: string;
  checked: boolean;
  baseRow: boolean;
};

type PersonneMatrixLine = UpsertFormuleGarantiePersonneRequest & {
  localKey: string;
  checked: boolean;
  baseRow: boolean;
};

type ConfiguratorSheetProps = Omit<Props, "grille"> & {
  grille: ReferenceOption | null | undefined;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  emptyMessage?: string;
};

export function GrilleTarifaireConfiguratorSheet({
  grille,
  open,
  onOpenChange,
  emptyMessage = "Aucune grille tarifaire assignée.",
  ...props
}: ConfiguratorSheetProps) {
  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent
        side="right"
        overlayClassName="bg-black/35 backdrop-blur-[2.5px]"
        className="inset-y-2 right-2 h-auto w-[min(calc(100%_-_1rem),1180px)] gap-0 overflow-hidden rounded-lg border shadow-xl sm:inset-y-3 sm:right-3 sm:w-[min(calc(100%_-_1.5rem),1180px)] sm:max-w-none"
      >
        {grille ? (
          <GrilleTarifaireConfigurator key={grille.id} grille={grille} {...props} />
        ) : (
          <>
            <ConfiguratorHeader contextLabel={props.contextLabel} />
            <div className="min-h-0 flex-1 overflow-y-auto p-4">
              <div className="rounded-md border border-dashed p-6 text-sm text-muted-foreground">{emptyMessage}</div>
            </div>
          </>
        )}
      </SheetContent>
    </Sheet>
  );
}

function ConfiguratorHeader({
  grille,
  contextLabel,
  usageCount,
}: {
  grille?: ReferenceOption;
  contextLabel?: string;
  usageCount?: number;
}) {
  const description = [contextLabel, grille?.libelle, grille?.compagnieAssuranceLibelle, grille?.description]
    .map((value) => value?.trim())
    .filter((value) => value && value !== "-")
    .join(" · ");
  return (
    <SheetHeader className="shrink-0 border-b pr-12">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
        <SheetTitle>Configurer la grille</SheetTitle>
        {usageCount !== undefined ? (
          <Badge variant="outline">{usageCount} usage{usageCount === 1 ? "" : "s"}</Badge>
        ) : null}
      </div>
      <SheetDescription className="[overflow-wrap:anywhere]">{description || "Grille tarifaire"}</SheetDescription>
    </SheetHeader>
  );
}

function GrilleTarifaireConfigurator({
  grille,
  garanties,
  usages,
  allowedUsageIds,
  contextLabel,
  queryScope = "grille-config",
  onSaved,
}: Props) {
  const queryClient = useQueryClient();
  const canEdit = useAuthStore((state) => state.user?.permissions.includes("grille-tarifaire:update") ?? false);
  const [selectedUsageId, setSelectedUsageId] = useState("");
  const [nextUsageId, setNextUsageId] = useState<string | null>(null);
  const [hasUnsavedChanges, setHasUnsavedChanges] = useState(false);
  const [draftUsageId, setDraftUsageId] = useState("");
  const [drafts, setDrafts] = useState<MatrixLine[]>([]);
  const [personneDrafts, setPersonneDrafts] = useState<PersonneMatrixLine[]>([]);

  const lignes = useQuery({
    queryKey: ["lignes-grille", queryScope, grille.id],
    queryFn: () => referenceApi.pricingLines({ grilleId: grille.id }),
    enabled: Boolean(grille.id),
  });

  const formules = useQuery({
    queryKey: ["formules-garantie-personne", queryScope, grille.id],
    queryFn: () => referenceApi.personGuaranteeFormulas({ grilleId: grille.id }),
    enabled: Boolean(grille.id),
  });

  const allowedUsageSet = useMemo(
    () => (allowedUsageIds?.length ? new Set(allowedUsageIds) : null),
    [allowedUsageIds]
  );

  const eligibleUsages = useMemo(
    () => allowedUsageSet ? usages.filter((usage) => allowedUsageSet.has(usage.id)) : usages,
    [allowedUsageSet, usages],
  );
  const configuredUsageIds = useMemo(
    () => configuredGridUsageIds(lignes.data, formules.data),
    [lignes.data, formules.data],
  );
  const configuredUsages = eligibleUsages.filter((usage) => configuredUsageIds.has(usage.id));
  const activeUsage = eligibleUsages.find((usage) => usage.id === selectedUsageId)
    ?? configuredUsages[0]
    ?? (canEdit ? eligibleUsages[0] : undefined)
    ?? null;
  const activeUsageId = activeUsage?.id ?? "";
  const editingNewUsage = Boolean(activeUsage && !configuredUsageIds.has(activeUsage.id));
  const usageTabs = editingNewUsage && activeUsage ? [...configuredUsages, activeUsage] : configuredUsages;
  const availableUsages = eligibleUsages.filter((usage) => !configuredUsageIds.has(usage.id) && usage.id !== activeUsageId);
  const configurationLoading = lignes.isLoading || formules.isLoading;
  const configurationLoadFailed = lignes.isError || formules.isError;
  const vehicleGaranties = useMemo(
    () => garanties
      .filter(isConfigurableVehicleGarantie)
      .sort((left, right) => (toNumber(left.ordreAffichage) ?? 9999) - (toNumber(right.ordreAffichage) ?? 9999)),
    [garanties]
  );
  const personneGaranties = useMemo(
    () => garanties
      .filter((garantie) => text(garantie.typeGarantie) === "PERSONNE")
      .sort((left, right) => (toNumber(left.ordreAffichage) ?? 9999) - (toNumber(right.ordreAffichage) ?? 9999)),
    [garanties]
  );
  const garantieById = useMemo(
    () => new Map(garanties.map((garantie) => [garantie.id, garantie])),
    [garanties]
  );
  const draftGroups = useMemo(
    () => vehicleGaranties.map((garantie) => ({
      garantie,
      drafts: drafts.filter((draft) => draft.garantieId === garantie.id),
    })),
    [drafts, vehicleGaranties]
  );
  const personneDraftGroups = useMemo(
    () => personneGaranties.map((garantie) => ({
      garantie,
      drafts: personneDrafts.filter((draft) => draft.garantieId === garantie.id),
    })),
    [personneDrafts, personneGaranties]
  );

  useEffect(() => {
    if (hasUnsavedChanges) return;
    setDrafts(buildDrafts(
      vehicleGaranties,
      (lignes.data ?? []).filter((ligne) => String(ligne.usageId ?? "") === activeUsageId)
    ));
    setPersonneDrafts(buildPersonneDrafts(
      personneGaranties,
      (formules.data ?? []).filter((formule) => String(formule.usageId ?? "") === activeUsageId)
    ));
    setDraftUsageId(activeUsageId);
  }, [activeUsageId, formules.data, hasUnsavedChanges, lignes.data, personneGaranties, vehicleGaranties]);

  const saveConfiguration = useMutation({
    mutationFn: (payload: UpsertGrilleUsageConfigurationRequest) =>
      pricingApi.replaceUsageConfiguration(grille.id, activeUsageId, payload),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["lignes-grille"] });
      await queryClient.invalidateQueries({ queryKey: ["formules-garantie-personne"] });
      setHasUnsavedChanges(false);
      toast.success("Configuration de l'usage enregistrée");
      await onSaved?.();
    },
    onError: showError,
  });

  const selectUsage = (usageId: string) => {
    if (usageId === activeUsageId || saveConfiguration.isPending) return;
    if (hasUnsavedChanges) {
      setNextUsageId(usageId);
    } else {
      setSelectedUsageId(usageId);
    }
  };

  const updateDraft = (localKey: string, patch: Partial<MatrixLine>) => {
    const draft = drafts.find((item) => item.localKey === localKey);
    if (!draft || Object.entries(patch).every(([key, value]) => draft[key as keyof MatrixLine] === value)) return;
    setHasUnsavedChanges(true);
    setDrafts((current) => current.map((draft) => draft.localKey === localKey ? { ...draft, ...patch } : draft));
  };

  const updatePersonneDraft = (localKey: string, patch: Partial<PersonneMatrixLine>) => {
    const draft = personneDrafts.find((item) => item.localKey === localKey);
    if (!draft || Object.entries(patch).every(([key, value]) => draft[key as keyof PersonneMatrixLine] === value)) return;
    setHasUnsavedChanges(true);
    setPersonneDrafts((current) => current.map((draft) => draft.localKey === localKey ? { ...draft, ...patch } : draft));
  };

  const setPersonneGarantieEnabled = (garantie: ReferenceOption, checked: boolean) => {
    setHasUnsavedChanges(true);
    if (checked) {
      setPersonneDrafts((current) => current.map((draft) => draft.garantieId === garantie.id ? { ...draft, checked: true } : draft));
      return;
    }
    setPersonneDrafts((current) => [
      ...current.filter((draft) => draft.garantieId !== garantie.id),
      emptyPersonneDraft(garantie),
    ]);
  };

  const addDraft = (garantie: ReferenceOption, modeTarification?: string) => {
    setHasUnsavedChanges(true);
    setDrafts((current) => [
      ...current,
      {
        localKey: newLocalKey(),
        checked: true,
        baseRow: false,
        garantieId: garantie.id,
        usageId: activeUsageId,
        modeTarification: modeTarification || defaultMode(garantie),
        ordreAffichage: nextOrder(current, garantie.id),
      },
    ]);
  };

  const removeDraft = (draft: MatrixLine) => {
    if (draft.baseRow) {
      updateDraft(draft.localKey, { checked: false });
      return;
    }
    setHasUnsavedChanges(true);
    setDrafts((current) => current.filter((item) => item.localKey !== draft.localKey));
  };

  const setVehicleGarantieEnabled = (garantie: ReferenceOption, baseDraft: MatrixLine, checked: boolean) => {
    if (checked) {
      updateDraft(baseDraft.localKey, { checked: true });
      return;
    }
    setHasUnsavedChanges(true);
    setDrafts((current) => [
      ...current.filter((draft) => draft.garantieId !== garantie.id),
      emptyDraft(garantie),
    ]);
  };

  const addPersonneDraft = (garantie: ReferenceOption) => {
    setHasUnsavedChanges(true);
    setPersonneDrafts((current) => [
      ...current,
      {
        localKey: newLocalKey(),
        checked: true,
        baseRow: false,
        garantieId: garantie.id,
        usageId: activeUsageId,
        formule: nextFormuleLabel(current, garantie.id),
        ordreAffichage: nextPersonneOrder(current, garantie.id),
        actif: true,
      },
    ]);
  };

  const removePersonneDraft = (draft: PersonneMatrixLine) => {
    if (draft.baseRow) {
      updatePersonneDraft(draft.localKey, { checked: false });
      return;
    }
    setHasUnsavedChanges(true);
    setPersonneDrafts((current) => current.filter((item) => item.localKey !== draft.localKey));
  };

  const submitMatrix = () => {
    if (!activeUsageId) {
      toast.error("Usage obligatoire");
      return;
    }
    const selected = draftGroups.flatMap(({ garantie, drafts: groupDrafts }) => {
      const baseDraft = groupDrafts.find((draft) => draft.baseRow) ?? emptyDraft(garantie);
      if (!baseDraft.checked) {
        return [];
      }
      const mode = baseDraft.modeTarification || defaultMode(garantie);
      const extraDrafts = canAddMultipleRows(garantie, mode)
        ? groupDrafts.filter((draft) => !draft.baseRow && (draft.modeTarification || defaultMode(garantie)) === mode)
        : [];
      return [baseDraft, ...extraDrafts].filter((draft) => draft.checked);
    });
    const invalid = selected.find((draft) => !hasRequiredPricing(draft, garantieById.get(draft.garantieId)));
    if (invalid) {
      const garantie = garantieById.get(invalid.garantieId);
      toast.error(`Valeurs manquantes pour ${garantieLabel(garantie)}`);
      return;
    }
    const selectedFormulas = usageAllowsGarantiesPersonne(activeUsage)
      ? personneDrafts.filter((draft) => draft.checked)
      : undefined;
    if (editingNewUsage && selected.length === 0 && !selectedFormulas?.length) {
      toast.error("Ajoutez au moins un tarif ou une formule pour cet usage.");
      return;
    }
    saveConfiguration.mutate({
      lignes: selected.map((draft) => cleanDraft(draft, activeUsageId, garantieById.get(draft.garantieId))),
      formulesPersonne: selectedFormulas?.map((draft) => cleanPersonneDraft(draft, activeUsageId)),
    });
  };

  const editorDisabled = !canEdit || saveConfiguration.isPending;
  const matrix = (
    <div key={activeUsageId} className="grid min-w-0 grid-cols-[minmax(0,1fr)] gap-4">
      <div className="@container min-w-0 rounded-md border bg-white dark:bg-card">
        <div className="flex items-center justify-between border-b px-3 py-2">
          <div className="text-sm font-semibold text-blue-600">Garanties véhicule</div>
          {activeUsage ? <Badge variant="outline">{activeUsage.code ? `Usage ${activeUsage.code}` : activeUsage.libelle}</Badge> : null}
        </div>
        <table className="block w-full table-fixed border-collapse text-sm @min-[50rem]:table">
          <TableHeader className="hidden bg-muted/50 @min-[50rem]:table-header-group">
            <TableRow>
              <TableHead scope="col">Garantie</TableHead>
              <TableHead scope="col" className="w-28 text-left">Mode</TableHead>
              <TableHead scope="col" className="w-[11%] whitespace-normal py-2 text-center leading-tight">Taux de<br />valeur</TableHead>
              <TableHead scope="col" className="w-[11%] whitespace-normal py-2 text-center leading-tight">Taux<br />franchise</TableHead>
              <TableHead scope="col" className="w-[12%] whitespace-normal py-2 text-center leading-tight">Franchise<br />minimale</TableHead>
              <TableHead scope="col" className="w-[12%] text-center">Capital</TableHead>
              <TableHead scope="col" className="w-[11%] text-right">Prime</TableHead>
              <TableHead scope="col" aria-label="Actions" className="w-10" />
            </TableRow>
          </TableHeader>
          <TableBody className="block @min-[50rem]:table-row-group">
            {configurationLoading ? <TableRowsSkeleton rows={6} colSpan={8} cellClassName="block px-3 py-3 @min-[50rem]:table-cell" /> : null}
            {!configurationLoading ? draftGroups.map(({ garantie, drafts: groupDrafts }) => {
              const baseDraft = groupDrafts.find((draft) => draft.baseRow) ?? emptyDraft(garantie);
              const mode = baseDraft.modeTarification || defaultMode(garantie);
              const editable = baseDraft.checked && !editorDisabled;
              const multiEntry = canAddMultipleRows(garantie, mode);
              const extraDrafts = multiEntry
                ? groupDrafts.filter((draft) => !draft.baseRow && (draft.modeTarification || defaultMode(garantie)) === mode)
                : [];
              const allDrafts = [baseDraft, ...extraDrafts];
              return allDrafts.map((draft, index) => {
                const rowMode = draft.modeTarification || defaultMode(garantie);
                return (
                  <TableRow
                    key={draft.localKey}
                    className="grid grid-cols-1 gap-x-3 gap-y-2 px-3 py-3 @min-[24rem]:grid-cols-2 @min-[40rem]:grid-cols-3 @min-[50rem]:table-row"
                  >
                    {index === 0 ? (
                      <TableCell rowSpan={allDrafts.length} className="col-span-full min-w-0 whitespace-normal p-0 align-top @min-[50rem]:px-2 @min-[50rem]:py-4">
                        <label className="flex min-w-0 items-start gap-2 font-semibold">
                          <Checkbox
                            className="mt-0.5 shrink-0"
                            checked={baseDraft.checked}
                            disabled={editorDisabled}
                            onCheckedChange={(checked) => setVehicleGarantieEnabled(garantie, baseDraft, checked === true)}
                          />
                          <span className="[overflow-wrap:anywhere]">{garantieLabel(garantie)}</span>
                        </label>
                      </TableCell>
                    ) : null}
                    <PricingDraftField label="Mode" vehicle>
                      <ModeCell
                        garantie={garantie}
                        value={rowMode}
                        disabled={!editable || index > 0}
                        onChange={(value) => {
                          updateDraft(draft.localKey, normalizeModePatch(value));
                          if (draft.baseRow && !canAddMultipleRows(garantie, value)) {
                            setDrafts((current) => current.filter((item) => item.garantieId !== garantie.id || item.baseRow));
                          }
                        }}
                      />
                    </PricingDraftField>
                    <PricingDraftField label="Taux de valeur" vehicle>
                      <NumberCell
                        disabled={!editable || rowMode !== "TAUX"}
                        value={draft.taux}
                        onChange={(value) => updateDraft(draft.localKey, { taux: value })}
                      />
                    </PricingDraftField>
                    <PricingDraftField label="Taux franchise" vehicle>
                      <NumberCell
                        disabled={!editable || !hasFranchise(garantie)}
                        value={draft.tauxFranchise}
                        onChange={(value) => updateDraft(draft.localKey, { tauxFranchise: value })}
                      />
                    </PricingDraftField>
                    <PricingDraftField label="Franchise minimale" vehicle>
                      <MoneyCell
                        disabled={!editable || !hasFranchiseMinimale(garantie)}
                        value={draft.franchiseMinimale}
                        onChange={(value) => updateDraft(draft.localKey, { franchiseMinimale: value })}
                      />
                    </PricingDraftField>
                    <PricingDraftField label="Capital" vehicle>
                      <MoneyCell
                        disabled={!editable || rowMode !== "CAPITAL"}
                        value={draft.capital}
                        onChange={(value) => updateDraft(draft.localKey, { capital: value })}
                      />
                    </PricingDraftField>
                    <PricingDraftField label="Prime" vehicle>
                      <MoneyCell
                        disabled={!editable || (rowMode !== "CAPITAL" && rowMode !== "PRIME_FIXE")}
                        value={draft.prime}
                        onChange={(value) => updateDraft(draft.localKey, { prime: value })}
                      />
                    </PricingDraftField>
                    <TableCell className={`col-span-full p-0 text-right @min-[50rem]:table-cell @min-[50rem]:px-1 ${index === 0 && !multiEntry ? "hidden" : ""}`}>
                      {index === 0 && multiEntry ? (
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          className="size-8 text-emerald-600 hover:bg-emerald-50 hover:text-emerald-700 dark:text-emerald-400 dark:hover:bg-emerald-950/30 dark:hover:text-emerald-300"
                          aria-label="Ajouter une ligne tarifaire"
                          title="Ajouter une ligne"
                          disabled={!editable}
                          onClick={() => addDraft(garantie, rowMode)}
                        >
                          <Plus className="size-4" />
                        </Button>
                      ) : null}
                      {index > 0 ? (
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          className="size-8 text-destructive hover:bg-destructive/10 hover:text-destructive"
                          aria-label="Supprimer la ligne tarifaire"
                          title="Supprimer la ligne"
                          disabled={!editable}
                          onClick={() => removeDraft(draft)}
                        >
                          <Trash2 className="size-4" />
                        </Button>
                      ) : null}
                    </TableCell>
                  </TableRow>
                );
              });
            }) : null}
          </TableBody>
        </table>
      </div>

      {usageAllowsGarantiesPersonne(activeUsage) ? (
        <PersonnesLinesTable
          groups={personneDraftGroups}
          activeUsage={activeUsage}
          updateDraft={updatePersonneDraft}
          setGarantieEnabled={setPersonneGarantieEnabled}
          addDraft={addPersonneDraft}
          removeDraft={removePersonneDraft}
          loading={configurationLoading}
          disabled={editorDisabled}
        />
      ) : null}

      <div className="flex justify-end border-t pt-4">
        <PermissionButton permission="grille-tarifaire:update" type="button" disabled={!hasUnsavedChanges || saveConfiguration.isPending} onClick={submitMatrix}>
          <Save className="size-4" />
          Enregistrer l'usage
        </PermissionButton>
      </div>
    </div>
  );

  return (
    <>
      <ConfiguratorHeader
        grille={grille}
        contextLabel={contextLabel}
        usageCount={!configurationLoading && !configurationLoadFailed ? configuredUsages.length : undefined}
      />
      <div className="min-h-0 min-w-0 flex-1 overflow-y-auto overscroll-contain p-4">
        {configurationLoading ? (
          <p role="status" className="text-sm text-muted-foreground">Chargement des tarifs...</p>
        ) : configurationLoadFailed ? (
          <div className="flex flex-wrap items-center gap-3">
            <p role="alert" className="text-sm text-destructive">Impossible de charger les tarifs de cette grille.</p>
            <Button type="button" size="sm" variant="outline" onClick={() => {
              if (lignes.isError) void lignes.refetch();
              if (formules.isError) void formules.refetch();
            }}>
              <RefreshCw className="size-4" />
              Réessayer
            </Button>
          </div>
        ) : (
          <div className="grid min-w-0 grid-cols-[minmax(0,1fr)] gap-4">
            <div className="flex flex-wrap items-center gap-2">
              {usageTabs.length > 8 ? (
                <UsagePicker usages={usageTabs} activeId={activeUsageId} onSelect={selectUsage}>
                  <Button type="button" variant="outline" disabled={saveConfiguration.isPending}>
                    {activeUsage ? usageTabLabel(activeUsage) : "Choisir un usage"}
                    {editingNewUsage ? <Badge variant="secondary">Non enregistré</Badge> : null}
                    <ChevronsUpDown className="size-4" />
                  </Button>
                </UsagePicker>
              ) : usageTabs.map((usage) => {
                const active = usage.id === activeUsageId;
                return (
                  <Button
                    key={usage.id}
                    type="button"
                    variant={active ? "default" : "outline"}
                    className={active
                      ? "bg-amber-600 text-white hover:bg-amber-700"
                      : "bg-white hover:bg-slate-50 dark:bg-card dark:hover:bg-muted"}
                    aria-pressed={active}
                    disabled={saveConfiguration.isPending}
                    onClick={() => selectUsage(usage.id)}
                  >
                    {usageTabLabel(usage)}
                    {active && editingNewUsage ? <Badge variant="secondary">Non enregistré</Badge> : null}
                  </Button>
                );
              })}
              {canEdit && availableUsages.length > 0 ? (
                <UsagePicker usages={availableUsages} onSelect={selectUsage}>
                  <Button
                    type="button"
                    size={usageTabs.length ? "icon" : "default"}
                    variant="outline"
                    aria-label="Ajouter un usage"
                    title="Ajouter un usage"
                    disabled={saveConfiguration.isPending}
                  >
                    <Plus className="size-4" />
                    {!usageTabs.length ? "Ajouter un usage" : null}
                  </Button>
                </UsagePicker>
              ) : null}
            </div>
            {activeUsage ? (draftUsageId === activeUsageId ? matrix : (
              <p role="status" className="text-sm text-muted-foreground">Chargement de l’usage...</p>
            )) : (
              <p className="text-sm text-muted-foreground">
                {eligibleUsages.length ? "Aucun usage configuré." : "Aucun usage disponible pour cette grille."}
              </p>
            )}
          </div>
        )}
      </div>
      <AlertDialog open={nextUsageId !== null} onOpenChange={(open) => { if (!open) setNextUsageId(null); }}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Modifications non enregistrées</AlertDialogTitle>
            <AlertDialogDescription>Changer d’usage abandonnera les modifications en cours.</AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Continuer la modification</AlertDialogCancel>
            <AlertDialogAction onClick={() => {
              if (nextUsageId === null) return;
              setHasUnsavedChanges(false);
              setSelectedUsageId(nextUsageId);
              setNextUsageId(null);
            }}>
              Abandonner les modifications
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
}

function usageTabLabel(usage: ReferenceOption) {
  return usage.code ? `Usage ${usage.code}` : usage.libelle;
}

function usageSearchText(value: string) {
  return value.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim();
}

function matchUsage(_value: string, search: string, keywords: string[] = []) {
  const query = usageSearchText(search);
  if (!query) return 1;
  const code = usageSearchText(keywords[0] ?? "");
  if (code === query) return 1;
  if (code.startsWith(query)) return 0.9;
  const label = usageSearchText(keywords[1] ?? "");
  return query.split(/\s+/).every((token) => code.includes(token) || label.includes(token)) ? 0.5 : 0;
}

function UsagePicker({ usages, activeId, onSelect, children }: {
  usages: ReferenceOption[];
  activeId?: string;
  onSelect: (usageId: string) => void;
  children: ReactNode;
}) {
  const [open, setOpen] = useState(false);
  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger asChild>{children}</PopoverTrigger>
      <PopoverContent align="start" className="z-[60] w-80 max-w-[calc(100vw_-_2rem)] p-0">
        <Command filter={matchUsage}>
          <CommandInput aria-label="Rechercher un usage" placeholder="Code ou nom de l’usage" />
          <CommandList>
            <CommandEmpty>Aucun usage trouvé.</CommandEmpty>
            <CommandGroup>
              {usages.map((usage) => (
                <CommandItem
                  key={usage.id}
                  value={usage.id}
                  keywords={[usage.code ?? "", usage.libelle]}
                  onSelect={() => {
                    setOpen(false);
                    onSelect(usage.id);
                  }}
                >
                  {usage.code ? <span className="shrink-0 font-medium">{usage.code}</span> : null}
                  <span className="min-w-0 flex-1 [overflow-wrap:anywhere]">{usage.libelle}</span>
                  {usage.id === activeId ? <Check className="size-4" /> : null}
                </CommandItem>
              ))}
            </CommandGroup>
          </CommandList>
        </Command>
      </PopoverContent>
    </Popover>
  );
}

const PERSONNE_AMOUNT_COLUMNS = [
  { key: "montantDeces", label: "Décès" },
  { key: "montantInvalidite", label: "Invalidité" },
  { key: "montantFraisMedicaux", label: "Frais médicaux", secondLine: "médicaux" },
  { key: "montantFraisHospitalisation", label: "Frais hospitalisation", secondLine: "hospitalisation", wide: true },
  { key: "montantFraisFuneraires", label: "Frais funéraires", secondLine: "funéraires" },
  { key: "montantFraisChirurgie", label: "Frais chirurgie", secondLine: "chirurgie" },
  { key: "primeNette", label: "Prime", financial: true },
  { key: "accessoire", label: "Accessoire", financial: true },
] as const;

function PersonnesLinesTable({
  groups,
  activeUsage,
  updateDraft,
  setGarantieEnabled,
  addDraft,
  removeDraft,
  loading,
  disabled,
}: {
  groups: { garantie: ReferenceOption; drafts: PersonneMatrixLine[] }[];
  activeUsage: ReferenceOption | null;
  updateDraft: (localKey: string, patch: Partial<PersonneMatrixLine>) => void;
  setGarantieEnabled: (garantie: ReferenceOption, checked: boolean) => void;
  addDraft: (garantie: ReferenceOption) => void;
  removeDraft: (draft: PersonneMatrixLine) => void;
  loading: boolean;
  disabled: boolean;
}) {
  return (
    <div className="@container min-w-0 rounded-md border bg-white dark:bg-card">
      <div className="flex items-center justify-between gap-3 border-b px-3 py-2">
        <div className="text-sm font-semibold text-blue-600">Garanties personnes</div>
        {activeUsage ? <Badge variant="outline">{activeUsage.code ? `Usage ${activeUsage.code}` : activeUsage.libelle}</Badge> : null}
      </div>
      <table className="block w-full table-fixed border-collapse text-sm @min-[65rem]:table">
        <TableHeader className="hidden bg-muted/50 @min-[65rem]:table-header-group">
          <TableRow>
            <TableHead scope="col" className="w-20">Garantie</TableHead>
            <TableHead scope="col" className="w-[13%]">Formule</TableHead>
            {PERSONNE_AMOUNT_COLUMNS.map((column) => (
              <TableHead
                key={column.key}
                scope="col"
                className={`whitespace-normal py-2 leading-tight ${"wide" in column ? "w-28" : ""} ${"financial" in column ? "text-right" : "text-center"}`}
              >
                {"secondLine" in column ? <>Frais<br />{column.secondLine}</> : column.label}
              </TableHead>
            ))}
            <TableHead scope="col" aria-label="Actions" className="w-10" />
          </TableRow>
        </TableHeader>
        <TableBody className="block @min-[65rem]:table-row-group">
          {loading || groups.length === 0 ? (
            <>
              {loading ? (
                <TableRowsSkeleton rows={4} colSpan={11} cellClassName="block px-3 py-3 @min-[65rem]:table-cell" />
              ) : (
                <TableRow className="block @min-[65rem]:table-row">
                  <TableCell colSpan={11} className="block whitespace-normal py-8 text-center text-muted-foreground @min-[65rem]:table-cell">
                    Aucune garantie personne disponible.
                  </TableCell>
                </TableRow>
              )}
            </>
          ) : (
            groups.map(({ garantie, drafts: groupDrafts }) => {
              const baseDraft = groupDrafts.find((draft) => draft.baseRow) ?? emptyPersonneDraft(garantie);
              const extraDrafts = groupDrafts.filter((draft) => !draft.baseRow);
              const editable = baseDraft.checked && !disabled;
              const allDrafts = [baseDraft, ...extraDrafts];
              const canAddFormula = canAddMultipleRows(garantie);
              return allDrafts.map((draft, index) => (
                <TableRow
                  key={draft.localKey}
                  className="grid grid-cols-1 gap-x-3 gap-y-2 px-3 py-3 @min-[24rem]:grid-cols-2 @min-[40rem]:grid-cols-3 @min-[65rem]:table-row"
                >
                  {index === 0 ? (
                    <TableCell rowSpan={allDrafts.length} className="col-span-full min-w-0 whitespace-normal p-0 @min-[65rem]:p-2">
                      <label className="flex items-center gap-2 font-semibold">
                        <Checkbox
                          checked={baseDraft.checked}
                          disabled={disabled}
                          className="shrink-0"
                          onCheckedChange={(value) => setGarantieEnabled(garantie, value === true)}
                        />
                        <span>{garantie.code || garantie.libelle}</span>
                      </label>
                    </TableCell>
                  ) : null}
                  <PricingDraftField label="Formule">
                      <Input
                        className="h-9 min-w-0 px-2"
                        disabled={!editable}
                        value={draft.formule ?? ""}
                        onChange={(event) => updateDraft(draft.localKey, { formule: event.target.value })}
                      />
                  </PricingDraftField>
                  {PERSONNE_AMOUNT_COLUMNS.map(({ key, label }) => (
                    <PricingDraftField key={key} label={label}>
                      <MoneyInput
                        className="h-9 min-w-0 px-2 text-right tabular-nums"
                        disabled={!editable}
                        value={draft[key]}
                        onValueChange={(value) => updateDraft(draft.localKey, { [key]: value })}
                      />
                    </PricingDraftField>
                  ))}
                  <TableCell className={`col-span-full p-0 text-right @min-[65rem]:table-cell @min-[65rem]:px-1 ${index === 0 && !canAddFormula ? "hidden" : ""}`}>
                    {index === 0 && canAddFormula ? (
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          className="size-8 text-emerald-600 hover:bg-emerald-50 hover:text-emerald-700 dark:text-emerald-400 dark:hover:bg-emerald-950/30 dark:hover:text-emerald-300"
                          aria-label="Ajouter une formule"
                          title="Ajouter une formule"
                          disabled={!editable}
                          onClick={() => addDraft(garantie)}
                        >
                          <Plus className="size-4" />
                        </Button>
                    ) : null}
                    {index > 0 ? (
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon"
                          className="size-8 text-destructive hover:bg-destructive/10 hover:text-destructive"
                          aria-label="Supprimer la formule"
                          title="Supprimer la formule"
                          disabled={!editable}
                          onClick={() => removeDraft(draft)}
                        >
                          <Trash2 className="size-4" />
                        </Button>
                    ) : null}
                  </TableCell>
                </TableRow>
              ));
            })
          )}
        </TableBody>
      </table>
    </div>
  );
}

function PricingDraftField({ label, children, vehicle = false }: {
  label: string;
  children: ReactNode;
  vehicle?: boolean;
}) {
  const tablePadding = vehicle ? "@min-[50rem]:px-1.5 @min-[50rem]:py-2" : "@min-[65rem]:px-1.5 @min-[65rem]:py-2";
  const hideLabel = vehicle ? "@min-[50rem]:sr-only" : "@min-[65rem]:sr-only";
  return (
    <TableCell className={`min-w-0 whitespace-normal p-0 ${tablePadding}`}>
      <label className="grid min-w-0 gap-1">
        <span className={`text-xs font-medium ${hideLabel}`}>{label}</span>
        {children}
      </label>
    </TableCell>
  );
}

function ModeCell({
  garantie,
  value,
  disabled,
  onChange,
}: {
  garantie?: ReferenceOption;
  value: string;
  disabled: boolean;
  onChange: (value: string) => void;
}) {
  const modes = allowedModes(garantie);
  if (modes.length <= 1) {
    return <Badge variant="outline" className="justify-self-start">{modeLabel(value)}</Badge>;
  }
  return (
    <Select value={value} disabled={disabled} onValueChange={onChange}>
      <SelectTrigger className="h-9 min-w-0 gap-1 px-2 [&>div]:shrink-0"><SelectValue placeholder="Mode" /></SelectTrigger>
      <SelectContent>
        {modes.map((mode) => (
          <SelectItem key={mode} value={mode}>{modeLabel(mode)}</SelectItem>
        ))}
      </SelectContent>
    </Select>
  );
}

function formatDecimalDraft(value?: number) {
  return value === undefined || value === null ? "" : String(value);
}

function isDecimalDraft(value: string) {
  const compactValue = value.replace(/\s/g, "");
  return compactValue === "" || /^\d*(?:[,.]\d*)?$/.test(compactValue);
}

function NumberCell({
  value,
  disabled,
  onChange,
}: {
  value?: number;
  disabled: boolean;
  onChange: (value?: number) => void;
}) {
  const [focused, setFocused] = useState(false);
  const [draftValue, setDraftValue] = useState(formatDecimalDraft(value));

  useEffect(() => {
    if (!focused) {
      setDraftValue(formatDecimalDraft(value));
    }
  }, [focused, value]);

  const handleChange = (nextValue: string) => {
    if (!isDecimalDraft(nextValue)) {
      return;
    }
    setDraftValue(nextValue);
    onChange(numberValue(nextValue));
  };

  return (
    <Input
      type="text"
      inputMode="decimal"
      className="h-9 min-w-0 px-2 text-right tabular-nums"
      disabled={disabled}
      value={draftValue}
      onFocus={() => setFocused(true)}
      onBlur={() => {
        const parsedValue = numberValue(draftValue);
        setFocused(false);
        setDraftValue(formatDecimalDraft(parsedValue));
        onChange(parsedValue);
      }}
      onChange={(event) => handleChange(event.target.value)}
    />
  );
}

function MoneyCell({
  value,
  disabled,
  onChange,
}: {
  value?: number;
  disabled: boolean;
  onChange: (value?: number) => void;
}) {
  return (
    <MoneyInput
      className="h-9 min-w-0 px-2 text-right tabular-nums"
      disabled={disabled}
      value={value}
      onValueChange={onChange}
    />
  );
}

function buildPersonneDrafts(garanties: ReferenceOption[], formules: ReferenceOption[]): PersonneMatrixLine[] {
  const result: PersonneMatrixLine[] = [];
  const byGarantie = new Map<string, ReferenceOption[]>();
  for (const formule of formules) {
    const garantieId = String(formule.garantieId ?? "");
    if (garantieId) {
      byGarantie.set(garantieId, [...(byGarantie.get(garantieId) ?? []), formule]);
    }
  }
  for (const garantie of garanties) {
    const existing = byGarantie.get(garantie.id) ?? [];
    if (!existing.length) {
      result.push(emptyPersonneDraft(garantie));
      continue;
    }
    existing.forEach((formule, index) => {
      result.push({
        localKey: newLocalKey(),
        checked: true,
        baseRow: index === 0,
        id: formule.id,
        garantieId: garantie.id,
        usageId: String(formule.usageId ?? ""),
        formule: stringValue(formule.libelle) || defaultFormuleLabel(index),
        montantDeces: toNumber(formule.montantDeces),
        montantInvalidite: toNumber(formule.montantInvalidite),
        montantFraisMedicaux: toNumber(formule.montantFraisMedicaux),
        montantFraisHospitalisation: toNumber(formule.montantFraisHospitalisation),
        montantFraisFuneraires: toNumber(formule.montantFraisFuneraires),
        montantFraisChirurgie: toNumber(formule.montantFraisChirurgie),
        primeNette: toNumber(formule.primeNette),
        accessoire: toNumber(formule.accessoire),
        ordreAffichage: toNumber(formule.ordreAffichage) ?? toNumber(garantie.ordreAffichage),
        actif: true,
      });
    });
  }
  return result;
}

function emptyPersonneDraft(garantie: ReferenceOption): PersonneMatrixLine {
  return {
    localKey: newLocalKey(),
    checked: false,
    baseRow: true,
    garantieId: garantie.id,
    formule: defaultFormuleLabel(0),
    ordreAffichage: toNumber(garantie.ordreAffichage),
    actif: true,
  };
}

function buildDrafts(garanties: ReferenceOption[], lignes: ReferenceOption[]): MatrixLine[] {
  const result: MatrixLine[] = [];
  const byGarantie = new Map<string, ReferenceOption[]>();
  for (const ligne of lignes) {
    const garantieId = String(ligne.garantieId ?? "");
    if (!garantieId) continue;
    byGarantie.set(garantieId, [...(byGarantie.get(garantieId) ?? []), ligne]);
  }
  for (const garantie of garanties) {
    const existing = byGarantie.get(garantie.id) ?? [];
    if (!existing.length) {
      result.push(emptyDraft(garantie));
      continue;
    }
    for (const ligne of existing) {
      const index = existing.indexOf(ligne);
      result.push({
        localKey: newLocalKey(),
        checked: true,
        baseRow: index === 0,
        id: ligne.id,
        garantieId: garantie.id,
        usageId: String(ligne.usageId ?? ""),
        categorieTransportId: stringValue(ligne.categorieTransportId),
        puissanceFiscaleMin: toNumber(ligne.puissanceFiscaleMin),
        puissanceFiscaleMax: toNumber(ligne.puissanceFiscaleMax),
        nombrePlacesMin: toNumber(ligne.nombrePlacesMin),
        nombrePlacesMax: toNumber(ligne.nombrePlacesMax),
        ptcMin: toNumber(ligne.ptcMin),
        ptcMax: toNumber(ligne.ptcMax),
        carburant: stringValue(ligne.carburant),
        modeTarification: stringValue(ligne.modeTarification) || defaultMode(garantie),
        libelleOption: stringValue(ligne.libelleOption),
        prime: toNumber(ligne.prime),
        capital: toNumber(ligne.capital),
        taux: toNumber(ligne.taux),
        tauxFranchise: toNumber(ligne.tauxFranchise),
        franchiseMinimale: toNumber(ligne.franchiseMinimale),
        ordreAffichage: toNumber(ligne.ordreAffichage),
      });
    }
  }
  return result;
}

function emptyDraft(garantie: ReferenceOption): MatrixLine {
  return {
    localKey: newLocalKey(),
    checked: false,
    baseRow: true,
    garantieId: garantie.id,
    modeTarification: defaultMode(garantie),
    ordreAffichage: toNumber(garantie.ordreAffichage),
  };
}

function cleanDraft(draft: MatrixLine, usageId: string, garantie?: ReferenceOption): UpsertLigneGrilleTarifaireRequest {
  const mode = draft.modeTarification || "TAUX";
  const franchise = hasFranchise(garantie);
  const franchiseMinimale = hasFranchiseMinimale(garantie);
  return {
    id: draft.id,
    garantieId: draft.garantieId,
    usageId,
    categorieTransportId: draft.categorieTransportId || undefined,
    puissanceFiscaleMin: draft.puissanceFiscaleMin,
    puissanceFiscaleMax: draft.puissanceFiscaleMax,
    nombrePlacesMin: draft.nombrePlacesMin,
    nombrePlacesMax: draft.nombrePlacesMax,
    ptcMin: draft.ptcMin,
    ptcMax: draft.ptcMax,
    sousClasseId: undefined,
    carburant: draft.carburant || undefined,
    modeTarification: mode,
    libelleOption: draft.libelleOption || undefined,
    taux: mode === "TAUX" ? draft.taux : undefined,
    tauxFranchise: franchise ? draft.tauxFranchise : undefined,
    franchiseMinimale: franchiseMinimale ? draft.franchiseMinimale : undefined,
    capital: mode === "CAPITAL" ? draft.capital : undefined,
    prime: mode === "CAPITAL" || mode === "PRIME_FIXE" ? draft.prime : undefined,
    ordreAffichage: draft.ordreAffichage,
    actif: true,
  };
}

function cleanPersonneDraft(draft: PersonneMatrixLine, usageId: string): UpsertFormuleGarantiePersonneRequest {
  return {
    id: draft.id,
    garantieId: draft.garantieId,
    usageId,
    formule: draft.formule || undefined,
    montantDeces: draft.montantDeces,
    montantInvalidite: draft.montantInvalidite,
    montantFraisMedicaux: draft.montantFraisMedicaux,
    montantFraisHospitalisation: draft.montantFraisHospitalisation,
    montantFraisFuneraires: draft.montantFraisFuneraires,
    montantFraisChirurgie: draft.montantFraisChirurgie,
    primeNette: draft.primeNette,
    accessoire: draft.accessoire,
    ordreAffichage: draft.ordreAffichage,
    actif: true,
  };
}

function normalizeModePatch(mode: string): Partial<MatrixLine> {
  return {
    modeTarification: mode,
    taux: undefined,
    capital: undefined,
    prime: undefined,
  };
}

function hasRequiredPricing(draft: MatrixLine, garantie?: ReferenceOption) {
  const mode = draft.modeTarification || defaultMode(garantie);
  if (mode === "TAUX") return draft.taux !== undefined;
  if (mode === "CAPITAL") return draft.capital !== undefined && draft.prime !== undefined;
  if (mode === "PRIME_FIXE") return draft.prime !== undefined;
  return true;
}

function isConfigurableVehicleGarantie(garantie: ReferenceOption) {
  return text(garantie.typeGarantie) !== "PERSONNE"
    && !garantie.responsabiliteCivile;
}

function canAddMultipleRows(garantie?: ReferenceOption, mode?: string) {
  const configuredModes = Array.isArray(garantie?.modesTarificationMultiple)
    ? garantie.modesTarificationMultiple.map((item) => String(item))
    : [];
  if (!mode) {
    return configuredModes.length > 0 || Boolean(garantie?.tarificationMultiple);
  }
  return configuredModes.includes(mode);
}

function allowedModes(garantie?: ReferenceOption) {
  const raw = Array.isArray(garantie?.modesAutorises) && garantie?.modesAutorises.length
    ? garantie.modesAutorises
    : [garantie?.modeParDefaut ?? "TAUX"];
  return [...new Set(raw.map((mode) => String(mode)).filter((mode) => mode !== "PROTECTION"))];
}

function defaultMode(garantie?: ReferenceOption) {
  const configured = stringValue(garantie?.modeParDefaut);
  if (configured && configured !== "PROTECTION") return configured;
  return allowedModes(garantie)[0] ?? "TAUX";
}

function hasFranchise(garantie?: ReferenceOption) {
  return Boolean(garantie?.avecFranchise);
}

function hasFranchiseMinimale(garantie?: ReferenceOption) {
  return Boolean(garantie?.avecFranchiseMinimale);
}

function usageAllowsGarantiesPersonne(usage?: ReferenceOption | null) {
  return Boolean(usage?.garantiesPersonne);
}

function modeLabel(mode: string) {
  const labels: Record<string, string> = {
    TAUX: "Taux",
    CAPITAL: "Capital",
    PRIME_FIXE: "Prime fixe",
  };
  return labels[mode] ?? mode;
}

function garantieLabel(garantie?: ReferenceOption) {
  if (!garantie) return "Garantie";
  return garantie.code ? `${garantie.code} - ${garantie.libelle}` : garantie.libelle;
}

function stringValue(value: unknown) {
  return value === undefined || value === null ? undefined : String(value);
}

function nextOrder(drafts: MatrixLine[], garantieId: string) {
  const existing = drafts.filter((draft) => draft.garantieId === garantieId);
  const max = Math.max(0, ...existing.map((draft) => draft.ordreAffichage ?? 0));
  return max + 1;
}

function nextPersonneOrder(drafts: PersonneMatrixLine[], garantieId: string) {
  const existing = drafts.filter((draft) => draft.garantieId === garantieId);
  const max = Math.max(0, ...existing.map((draft) => draft.ordreAffichage ?? 0));
  return max + 1;
}

function nextFormuleLabel(drafts: PersonneMatrixLine[], garantieId: string) {
  const count = drafts.filter((draft) => draft.garantieId === garantieId).length;
  return defaultFormuleLabel(count);
}

function defaultFormuleLabel(index: number) {
  return `Formule ${index + 1}`;
}

function newLocalKey() {
  return Math.random().toString(36).slice(2);
}

function showError(error: unknown) {
  toast.error(error instanceof Error ? error.message : "Opération impossible");
}
