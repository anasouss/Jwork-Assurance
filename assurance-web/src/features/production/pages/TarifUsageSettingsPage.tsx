import { Fragment, useEffect, useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "@/lib/toast";
import { Check, ChevronDown, ChevronRight, ChevronsUpDown, Edit, History, Percent, Plus, RotateCcw, Trash2 } from "lucide-react";
import { ServerPagination } from "@/components/shared";
import { TableRowActions } from "@/components/shared/table-row-actions";
import { AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent, AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle } from "@/components/ui/alert-dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { PermissionButton } from "@/components/shared/permission-button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { Command, CommandEmpty, CommandGroup, CommandInput, CommandItem, CommandList } from "@/components/ui/command";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { DatePicker } from "@/components/ui/date-picker";
import { Input } from "@/components/ui/input";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { Textarea } from "@/components/ui/textarea";
import { pricingApi } from "../api/pricing";
import { referenceAdminApi } from "../api/reference-admin";
import { referenceApi } from "../api/references";
import { bulkTarifUsageSchema, tarifUsageSchema } from "../schemas";
import { Field } from "../components/Field";
import { MoneyInput } from "../components/MoneyInput";
import { toDateOnly } from "../date";
import { cn } from "@/lib/utils";
import { money, numberValue, range, text, toNumber } from "../utils/format";
import type { BulkUpdateTarifUsageRequest, ReferenceOption, TarifUsageAdjustment, UpsertTarifUsageCompagnie, UpsertTarifUsageRequest } from "../types";

type TarifRow = UpsertTarifUsageCompagnie & { id: string; scope: "all" | "companies" };
type TarifForm = Omit<UpsertTarifUsageRequest, "primeNette" | "primeParPlace" | "tarifsCompagnies"> & { rates: TarifRow[] };
type TarifSave = { id?: string; value: UpsertTarifUsageRequest };
type TariffOperationTarget = { tarifIds: string[]; usageIds?: string[] };
type TariffHistoryScope = { tarifId: string; label: string; compagnieAssuranceId?: string };

function hasTariffOperationTarget(target: TariffOperationTarget): boolean {
  return target.tarifIds.length > 0 || target.usageIds !== undefined;
}

export default function TarifUsageSettingsPage() {
  const queryClient = useQueryClient();
  const [filterCompanyId, setFilterCompanyId] = useState("");
  const [referenceDate, setReferenceDate] = useState<string>();
  const [expandedTarifId, setExpandedTarifId] = useState<string>();
  const tarifs = useQuery({
    queryKey: ["referentiel", "tarifs-usage", "catalogue", filterCompanyId, referenceDate],
    queryFn: () => referenceApi.list("tarifs-usage", {
      compagnieAssuranceId: filterCompanyId || undefined,
      dateReference: referenceDate,
    }),
  });
  const compagnies = useReference("compagnies-assurance");
  const usages = useReference("usages");
  const categoriesTransport = useReference("categories-transport");
  const carburants = useReference("carburants");
  const sousClasses = useReference("sous-classes");
  const [editing, setEditing] = useState<ReferenceOption | null>(null);
  const [payload, setPayload] = useState<TarifForm>(emptyTarifUsage);
  const [filterUsageId, setFilterUsageId] = useState("");
  const [tarifDialogOpen, setTarifDialogOpen] = useState(false);
  const [coverageConfirmation, setCoverageConfirmation] = useState<{ request: TarifSave; companies: ReferenceOption[] }>();
  const [bulkDialogOpen, setBulkDialogOpen] = useState(false);
  const [resetDialogOpen, setResetDialogOpen] = useState(false);
  const [operationTarget, setOperationTarget] = useState<TariffOperationTarget>({ tarifIds: [] });
  const [operationConfirmation, setOperationConfirmation] = useState<BulkUpdateTarifUsageRequest>();
  const [historyDialogOpen, setHistoryDialogOpen] = useState(false);
  const [historyScope, setHistoryScope] = useState<TariffHistoryScope>();
  const [trailerRatesDialogOpen, setTrailerRatesDialogOpen] = useState(false);
  const [trailerRates, setTrailerRates] = useState<Record<string, number>>({});
  const [historyPage, setHistoryPage] = useState(0);
  const [expandedHistoryId, setExpandedHistoryId] = useState<string>();
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [bulkPayload, setBulkPayload] = useState<BulkUpdateTarifUsageRequest>({
    typeOperation: "AJUSTEMENT",
    typeCalcul: "POURCENTAGE",
    sens: "HAUSSE",
    value: 0,
    dateDebut: toDateOnly(new Date())!,
  });
  const [resetPayload, setResetPayload] = useState<BulkUpdateTarifUsageRequest>({
    typeOperation: "REINITIALISATION",
    dateDebut: toDateOnly(new Date())!,
  });
  const selectedUsage = usages.data?.find((usage) => usage.id === payload.usageId);
  const activeCompanies = (compagnies.data ?? []).filter((company) => company.actif !== false);
  const targetedCompanies = new Set(payload.rates.flatMap((row) => row.compagnieIds));
  const hasSharedRate = payload.rates.some((row) => row.scope === "all");
  const missingCompanies = hasSharedRate ? [] : activeCompanies.filter((company) => !targetedCompanies.has(company.id));
  const rateConflicts = useMemo(() => findRateConflicts(payload.rates), [payload.rates]);
  const filteredTarifs = useMemo(
    () => (tarifs.data ?? []).filter((tarif) => !filterUsageId || tarif.usageId === filterUsageId),
    [filterUsageId, tarifs.data]
  );
  const history = useQuery({
    queryKey: ["referentiel", "tarifs-usage", "ajustements", historyScope?.tarifId, historyScope?.compagnieAssuranceId, historyPage],
    queryFn: () => pricingApi.usageRateAdjustmentHistory(historyPage, 20, historyScope),
    enabled: historyDialogOpen,
  });
  const openHistory = (tarif?: ReferenceOption) => {
    const company = compagnies.data?.find((option) => option.id === filterCompanyId);
    setHistoryScope(tarif ? {
      tarifId: tarif.id,
      compagnieAssuranceId: filterCompanyId || undefined,
      label: [tarif.usageLibelle ?? tarif.usageCode, tarif.carburantLibelle ?? tarif.carburant, company?.libelle]
        .filter(Boolean).join(" · "),
    } : undefined);
    setExpandedHistoryId(undefined);
    setHistoryPage(0);
    setHistoryDialogOpen(true);
  };
  const allFilteredSelected = filteredTarifs.length > 0
    && filteredTarifs.every((tarif) => selectedIds.includes(tarif.id));
  const someFilteredSelected = filteredTarifs.some((tarif) => selectedIds.includes(tarif.id));

  useEffect(() => {
    setPayload(editing ? tarifPayload(editing) : emptyTarifUsage());
  }, [editing]);

  useEffect(() => {
    setSelectedIds((current) => current.filter((id) => filteredTarifs.some((tarif) => tarif.id === id)));
  }, [filteredTarifs]);

  useEffect(() => {
    setTrailerRates(Object.fromEntries(
      (usages.data ?? []).map((usage) => [usage.id, Number(usage.tauxExtensionRemorque ?? 0)]),
    ));
  }, [usages.data]);

  const save = useMutation({
    mutationFn: ({ id, value }: TarifSave) =>
      id ? pricingApi.updateUsageRate(id, value) : pricingApi.createUsageRate(value),
    onSuccess: async () => {
      setEditing(null);
      setPayload(emptyTarifUsage());
      setTarifDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ["referentiel", "tarifs-usage"] });
      toast.success("Tarif usage enregistré");
    },
    onError: showError,
  });

  const remove = useMutation({
    mutationFn: pricingApi.deleteUsageRate,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["referentiel", "tarifs-usage"] });
      toast.success("Tarif usage supprimé");
    },
    onError: showError,
  });

  const bulk = useMutation({
    mutationFn: pricingApi.bulkUpdateUsageNetPremium,
    onSuccess: async (result) => {
      setSelectedIds([]);
      setBulkDialogOpen(false);
      setResetDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ["referentiel", "tarifs-usage"] });
      toast.success(`${result.updatedRows} tarif(s) traité(s)`);
    },
    onError: showError,
  });

  function openTariffOperation(reset: boolean) {
    setOperationTarget({
      tarifIds: selectedIds,
      usageIds: filterUsageId ? [filterUsageId] : undefined,
    });
    const compagnieIds = filterCompanyId ? [filterCompanyId] : undefined;
    if (reset) {
      setResetPayload((current) => ({ ...current, compagnieIds }));
      setResetDialogOpen(true);
    } else {
      setBulkPayload((current) => ({ ...current, compagnieIds }));
      setBulkDialogOpen(true);
    }
  }

  function requestTariffOperation(payload: BulkUpdateTarifUsageRequest) {
    submitTariffOperation(payload, operationTarget, (request) => {
      if (!request.tarifIds?.length && request.usageIds?.length === 0 && request.compagnieIds?.length === 0) {
        setOperationConfirmation(request);
      } else {
        bulk.mutate(request);
      }
    });
  }

  const saveTrailerRates = useMutation({
    mutationFn: async () => {
      const changedUsages = (usages.data ?? []).filter((usage) =>
        Number(usage.tauxExtensionRemorque ?? 0) !== Number(trailerRates[usage.id] ?? 0));
      if (changedUsages.length > 0) {
        await referenceAdminApi.updateUsageTrailerRates(changedUsages.map((usage) => ({
          usageId: usage.id,
          taux: trailerRates[usage.id] ?? 0,
        })));
      }
    },
    onSuccess: async () => {
      setTrailerRatesDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ["referentiel", "usages"] });
      toast.success("Majorations RC remorque enregistrées");
    },
    onError: showError,
  });

  const update = (patch: Partial<TarifForm>) => setPayload((current) => ({ ...current, ...patch }));

  function confirmCoverageChange(request: TarifSave) {
    const previousIds = new Set(editing?.tarifsCompagnies?.map((rate) => rate.compagnieAssuranceId));
    const wasShared = editing != null && toNumber(editing.primeNetteInitiale) !== undefined;
    const affected = missingCompanies.filter((company) => !editing || wasShared || previousIds.has(company.id));
    if (affected.length > 0) {
      setCoverageConfirmation({ request, companies: affected });
      return;
    }
    save.mutate(request);
  }

  return (
    <div className="grid gap-4">
      <div>
        <p className="text-sm font-semibold text-emerald-700 dark:text-emerald-400">Paramètres production</p>
        <h1 className="text-xl font-semibold tracking-tight">Tarifs par usage</h1>
      </div>

      <div className="flex flex-col gap-3 rounded-lg border bg-card p-4 xl:flex-row xl:items-center xl:justify-between">
        <div className="grid min-w-0 gap-3 sm:grid-cols-3 xl:max-w-3xl xl:flex-1">
        <Field label="Usage">
          <Select value={filterUsageId || "all"} onValueChange={(value) => setFilterUsageId(value === "all" ? "" : value)}>
            <SelectTrigger>
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="all">Tous les usages</SelectItem>
              {(usages.data ?? []).map((usage) => (
                <SelectItem key={usage.id} value={usage.id}>{usage.code ? `${usage.code} - ` : ""}{usage.libelle}</SelectItem>
              ))}
            </SelectContent>
          </Select>
        </Field>
        <Field label="Compagnie">
          <Select value={filterCompanyId || "all"} onValueChange={(value) => setFilterCompanyId(value === "all" ? "" : value)}>
            <SelectTrigger><SelectValue /></SelectTrigger>
            <SelectContent>
              <SelectItem value="all">Toutes les compagnies</SelectItem>
              {(compagnies.data ?? []).map((company) => <SelectItem key={company.id} value={company.id}>{company.libelle}</SelectItem>)}
            </SelectContent>
          </Select>
        </Field>
        <Field label="Tarif au">
          <div className="flex items-start gap-1">
            <div className="min-w-0 flex-1">
              <DatePicker
                date={referenceDate}
                placeholder="Aujourd’hui"
                preserveSelectionWhileTyping
                onSelect={(date) => setReferenceDate(toDateOnly(date) ?? undefined)}
              />
            </div>
            <Button
              type="button"
              variant="ghost"
              size="icon"
              aria-label="Revenir à aujourd’hui"
              title="Revenir à aujourd’hui"
              disabled={!referenceDate}
              onClick={() => setReferenceDate(undefined)}
            >
              <RotateCcw className="size-4" />
            </Button>
          </div>
        </Field>
        </div>
        <div className="flex flex-wrap gap-2">
          <PermissionButton permission="tarif-usage:view" variant="outline" onClick={() => openHistory()}>
            <History className="size-4" />
            Historique
          </PermissionButton>
          <PermissionButton permission="tarif-usage:create" variant="outline" onClick={() => {
            setEditing(null);
            setPayload(emptyTarifUsage());
            setTarifDialogOpen(true);
          }}>
            <Plus className="size-4" />
            Ajouter tarif usage
          </PermissionButton>
          <PermissionButton permission="tarif-usage:adjust" variant="outline" onClick={() => openTariffOperation(true)}>
            <RotateCcw className="size-4" />
            Réinitialiser
          </PermissionButton>
          <PermissionButton permission="tarif-usage:adjust" onClick={() => openTariffOperation(false)}>
            Ajuster les tarifs
          </PermissionButton>
        </div>
      </div>

      <div className="flex flex-col gap-3 rounded-lg border bg-card p-4 md:flex-row md:items-center md:justify-between">
        <div>
          <h2 className="font-semibold">Extension RC remorque</h2>
          <p className="text-sm text-muted-foreground">
            Majoration appliquée à la prime RC lorsqu'un véhicule est déclaré avec une remorque.
          </p>
        </div>
        <PermissionButton permission="usage:update" variant="outline" onClick={() => setTrailerRatesDialogOpen(true)}>
          <Percent className="size-4" />
          Paramétrer par usage
        </PermissionButton>
      </div>

      <Dialog open={trailerRatesDialogOpen} onOpenChange={setTrailerRatesDialogOpen}>
        <DialogContent className="sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>Majoration RC remorque par usage</DialogTitle>
            <DialogDescription>
              Saisissez le pourcentage ajouté à la prime RC du véhicule. Par exemple, 15 correspond à une majoration de 15 %.
            </DialogDescription>
          </DialogHeader>
          <div className="max-h-[60vh] overflow-y-auto rounded-md border">
            <Table>
              <TableHeader className="bg-emerald-700 [&_th]:text-white">
                <TableRow className="hover:bg-emerald-700">
                  <TableHead>Usage</TableHead>
                  <TableHead className="w-48">Majoration RC (%)</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {(usages.data ?? []).filter((usage) => usage.code !== "REMORQUE").map((usage) => (
                  <TableRow key={usage.id}>
                    <TableCell>
                      <span className="font-medium">{usage.code}</span>
                      <span className="ml-2 text-muted-foreground">{usage.libelle}</span>
                    </TableCell>
                    <TableCell>
                      <Input
                        type="number"
                        min={0}
                        max={100}
                        step="0.01"
                        value={trailerRates[usage.id] ?? 0}
                        onChange={(event) => setTrailerRates((current) => ({
                          ...current,
                          [usage.id]: Math.min(100, Math.max(0, Number(event.target.value))),
                        }))}
                        aria-label={`Majoration RC remorque ${usage.code ?? usage.libelle}`}
                      />
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTrailerRatesDialogOpen(false)}>Annuler</Button>
            <PermissionButton permission="usage:update" disabled={saveTrailerRates.isPending} onClick={() => saveTrailerRates.mutate()}>
              Enregistrer
            </PermissionButton>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={tarifDialogOpen} onOpenChange={(open) => { setTarifDialogOpen(open); if (!open) setEditing(null); }}>
        <DialogContent className="max-h-[90dvh] grid-rows-[auto_minmax(0,1fr)_auto] overflow-hidden sm:max-w-[min(80rem,calc(100%_-_2rem))]">
          <DialogHeader className="flex-row flex-wrap items-center justify-between gap-x-4 pr-8 text-left">
            <DialogTitle>{editing ? "Modifier le tarif par usage" : "Ajouter un tarif par usage"}</DialogTitle>
            <label className="inline-flex items-center gap-2 text-sm">
              <Checkbox checked={payload.actif !== false} onCheckedChange={(checked) => update({ actif: checked === true })} />
              Actif
            </label>
            <DialogDescription className="sr-only">Critères du véhicule et tarifs par compagnie.</DialogDescription>
          </DialogHeader>
          <div className="min-h-0 space-y-4 overflow-y-auto p-1">
          <div className="grid items-end gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Field label="Usage" required>
              <Select
                value={payload.usageId || "__none"}
                onValueChange={(value) => {
                  const usageId = value === "__none" ? "" : value;
                  update({
                    usageId,
                    categorieTransportId: undefined,
                    carburantIds: undefined,
                    puissanceFiscaleMin: undefined,
                    puissanceFiscaleMax: undefined,
                    nombrePlacesMin: undefined,
                    nombrePlacesMax: undefined,
                    ptcMin: undefined,
                    ptcMax: undefined,
                    sousClasseId: undefined,
                  });
                }}
              >
                <SelectTrigger><SelectValue placeholder="Choisir" /></SelectTrigger>
                <SelectContent>
                <SelectItem value="__none">Choisir</SelectItem>
                {(usages.data ?? []).map((usage) => (
                  <SelectItem key={usage.id} value={usage.id}>{usage.code ? `${usage.code} - ` : ""}{usage.libelle}</SelectItem>
                ))}
                </SelectContent>
              </Select>
            </Field>
            {selectedUsage?.byCategorieTransport ? (
              <Field label="Catégorie transport">
                <Select
                  value={payload.categorieTransportId || "__none"}
                  onValueChange={(value) => update({ categorieTransportId: value === "__none" ? undefined : value })}
                >
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                  <SelectItem value="__none">Aucune</SelectItem>
                  {(categoriesTransport.data ?? []).map((categorie) => (
                    <SelectItem key={categorie.id} value={categorie.id}>{categorie.libelle}</SelectItem>
                  ))}
                  </SelectContent>
                </Select>
              </Field>
            ) : null}
            {selectedUsage?.byCarburant ? (
              <Field label="Carburant" required>
                <FuelMultiSelect
                  carburants={carburants.data ?? []}
                  value={payload.carburantIds ?? []}
                  onChange={(value) => update({ carburantIds: value })}
                />
              </Field>
            ) : null}
            {selectedUsage?.byPuissanceFiscale ? (
              <>
                <NumberField label="PF min" value={payload.puissanceFiscaleMin} onChange={(value) => update({ puissanceFiscaleMin: value })} />
                <NumberField label="PF max" value={payload.puissanceFiscaleMax} onChange={(value) => update({ puissanceFiscaleMax: value })} />
              </>
            ) : null}
            {selectedUsage?.byPrime ? (
              <>
                <NumberField label="Places min" value={payload.nombrePlacesMin} onChange={(value) => update({ nombrePlacesMin: value })} />
                <NumberField label="Places max" value={payload.nombrePlacesMax} onChange={(value) => update({ nombrePlacesMax: value })} />
              </>
            ) : null}
            {selectedUsage?.byPtc ? (
              <>
                <NumberField label="PTC min" value={payload.ptcMin} onChange={(value) => update({ ptcMin: value })} />
                <NumberField label="PTC max" value={payload.ptcMax} onChange={(value) => update({ ptcMax: value })} />
              </>
            ) : null}
            {selectedUsage?.bySousClasse ? (
              <Field label="Sous-classe" required>
                <Select
                  value={payload.sousClasseId || "__none"}
                  onValueChange={(value) => update({ sousClasseId: value === "__none" ? undefined : value })}
                >
                  <SelectTrigger><SelectValue placeholder="Choisir" /></SelectTrigger>
                  <SelectContent>
                  <SelectItem value="__none">Choisir</SelectItem>
                  {(sousClasses.data ?? []).filter((sousClasse) => sousClasse.actif !== false).map((sousClasse) => (
                    <SelectItem key={sousClasse.id} value={sousClasse.id}>
                      {sousClasse.code ? `${sousClasse.code} - ` : ""}{sousClasse.libelle}
                    </SelectItem>
                  ))}
                  </SelectContent>
                </Select>
              </Field>
            ) : null}
          </div>
          <CompanyRatesEditor rates={payload.rates} companies={compagnies.data ?? []} missingCompanies={missingCompanies}
            activeCompanyCount={activeCompanies.length} conflicts={rateConflicts}
            onChange={(rates) => update({ rates })} />
          {compagnies.isError ? <p role="alert" className="text-sm text-destructive">Impossible de charger les compagnies.</p> : null}
          </div>
          <DialogFooter>
            <div className="flex items-end gap-2">
              <PermissionButton permission={editing ? "tarif-usage:update" : "tarif-usage:create"}
                disabled={save.isPending || !compagnies.isSuccess || rateConflicts.length > 0}
                onClick={() => saveTarif(
                  editing,
                  payload,
                  Boolean(selectedUsage?.bySousClasse),
                  Boolean(selectedUsage?.byCarburant),
                  confirmCoverageChange
                )}
              >
                <Plus className="size-4" />
                {editing ? "Modifier" : "Ajouter"}
              </PermissionButton>
              <Button variant="outline" onClick={() => setTarifDialogOpen(false)}>Annuler</Button>
            </div>
          </DialogFooter>
          <AlertDialog open={Boolean(coverageConfirmation)} onOpenChange={(open) => { if (!open) setCoverageConfirmation(undefined); }}>
            <AlertDialogContent>
              <AlertDialogHeader>
                <AlertDialogTitle>Enregistrer sans ces compagnies ?</AlertDialogTitle>
                <AlertDialogDescription>Ce tarif ne s’appliquera pas aux compagnies suivantes.</AlertDialogDescription>
              </AlertDialogHeader>
              <ul className="max-h-48 list-disc space-y-1 overflow-y-auto pl-5 text-sm">
                {coverageConfirmation?.companies.map((company) => <li key={company.id}>{company.libelle}</li>)}
              </ul>
              <AlertDialogFooter>
                <AlertDialogCancel>Revenir au tarif</AlertDialogCancel>
                <AlertDialogAction disabled={save.isPending} onClick={() => {
                  if (coverageConfirmation) save.mutate(coverageConfirmation.request);
                }}>
                  Enregistrer quand même
                </AlertDialogAction>
              </AlertDialogFooter>
            </AlertDialogContent>
          </AlertDialog>
        </DialogContent>
      </Dialog>

      <Dialog open={bulkDialogOpen} onOpenChange={setBulkDialogOpen}>
        <DialogContent className="sm:max-w-4xl">
          <DialogHeader>
            <DialogTitle>Ajuster les tarifs</DialogTitle>
            <DialogDescription>
              Le calcul part du tarif de la compagnie. Un ajustement propre à la compagnie prévaut sur un ajustement commun.
            </DialogDescription>
          </DialogHeader>
          <TariffTargetFields target={operationTarget} usages={usages.data ?? []} companies={compagnies.data ?? []}
            companyIds={bulkPayload.compagnieIds}
            onUsagesChange={(usageIds) => setOperationTarget((current) => ({ ...current, usageIds }))}
            onCompaniesChange={(compagnieIds) => setBulkPayload((current) => ({ ...current, compagnieIds }))} />
          <div className="grid gap-4 lg:grid-cols-3">
            <Field label="Mode de calcul" required>
              <Select
                value={bulkPayload.typeCalcul}
                onValueChange={(value) => setBulkPayload((current) => ({ ...current, typeCalcul: value as "POURCENTAGE" | "MONTANT_FIXE" }))}
              >
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="POURCENTAGE">Pourcentage (%)</SelectItem>
                  <SelectItem value="MONTANT_FIXE">Montant fixe (DH)</SelectItem>
                </SelectContent>
              </Select>
            </Field>
            <Field label="Sens" required>
              <Select
                value={bulkPayload.sens}
                onValueChange={(value) => setBulkPayload((current) => ({ ...current, sens: value as "HAUSSE" | "BAISSE" }))}
              >
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="HAUSSE">Augmentation</SelectItem>
                  <SelectItem value="BAISSE">Diminution</SelectItem>
                </SelectContent>
              </Select>
            </Field>
            <NumberField
              label={bulkPayload.typeCalcul === "POURCENTAGE" ? "Valeur (%)" : "Valeur (DH)"}
              value={bulkPayload.value}
              onChange={(value) => setBulkPayload((current) => ({ ...current, value: value ?? 0 }))}
              required
            />
            <DateField label="Date de début" value={bulkPayload.dateDebut} onChange={(dateDebut) => setBulkPayload((current) => ({ ...current, dateDebut }))} required />
            <DateField label="Date de fin" value={bulkPayload.dateFin} minDate={isoDate(bulkPayload.dateDebut)} onChange={(dateFin) => setBulkPayload((current) => ({ ...current, dateFin }))} />
            <div className="lg:col-span-3">
              <Field label="Motif">
                <Textarea value={bulkPayload.motif ?? ""} maxLength={500} onChange={(event) => setBulkPayload((current) => ({ ...current, motif: event.target.value }))} />
              </Field>
            </div>
          </div>
          <TargetNotice target={operationTarget} payload={bulkPayload} usages={usages.data ?? []} companies={compagnies.data ?? []} />
          <DialogFooter>
            <Button variant="outline" onClick={() => setBulkDialogOpen(false)}>Annuler</Button>
            <PermissionButton permission="tarif-usage:adjust"
              disabled={bulk.isPending || !hasTariffOperationTarget(operationTarget) || bulkPayload.compagnieIds === undefined}
              onClick={() => requestTariffOperation(bulkPayload)}
            >
              Enregistrer l'ajustement
            </PermissionButton>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={resetDialogOpen} onOpenChange={setResetDialogOpen}>
        <DialogContent className="sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>Réinitialiser les tarifs</DialogTitle>
            <DialogDescription>
              La réinitialisation rétablit le tarif initial pour la période choisie. « Toutes les compagnies » ne remplace pas les ajustements propres à une compagnie.
            </DialogDescription>
          </DialogHeader>
          <TariffTargetFields target={operationTarget} usages={usages.data ?? []} companies={compagnies.data ?? []}
            companyIds={resetPayload.compagnieIds}
            onUsagesChange={(usageIds) => setOperationTarget((current) => ({ ...current, usageIds }))}
            onCompaniesChange={(compagnieIds) => setResetPayload((current) => ({ ...current, compagnieIds }))} />
          <div className="grid gap-4 sm:grid-cols-2">
            <DateField label="Date de début" value={resetPayload.dateDebut} onChange={(dateDebut) => setResetPayload((current) => ({ ...current, dateDebut }))} required />
            <DateField label="Date de fin" value={resetPayload.dateFin} minDate={isoDate(resetPayload.dateDebut)} onChange={(dateFin) => setResetPayload((current) => ({ ...current, dateFin }))} />
            <div className="sm:col-span-2">
              <Field label="Motif">
                <Textarea value={resetPayload.motif ?? ""} maxLength={500} onChange={(event) => setResetPayload((current) => ({ ...current, motif: event.target.value }))} />
              </Field>
            </div>
          </div>
          <TargetNotice target={operationTarget} payload={resetPayload} usages={usages.data ?? []} companies={compagnies.data ?? []} />
          <DialogFooter>
            <Button variant="outline" onClick={() => setResetDialogOpen(false)}>Annuler</Button>
            <PermissionButton permission="tarif-usage:adjust"
              disabled={bulk.isPending || !hasTariffOperationTarget(operationTarget) || resetPayload.compagnieIds === undefined}
              onClick={() => requestTariffOperation(resetPayload)}
            >
              <RotateCcw className="size-4" />
              Confirmer la réinitialisation
            </PermissionButton>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <AlertDialog open={operationConfirmation !== undefined} onOpenChange={(open) => {
        if (!open) setOperationConfirmation(undefined);
      }}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Confirmer l’opération globale ?</AlertDialogTitle>
            <AlertDialogDescription>Tous les usages seront concernés par cette opération commune à toutes les compagnies.</AlertDialogDescription>
          </AlertDialogHeader>
          {operationConfirmation ? (
            <TargetNotice target={{ tarifIds: [], usageIds: [] }} payload={operationConfirmation} usages={[]} companies={[]} />
          ) : null}
          <AlertDialogFooter>
            <AlertDialogCancel>Revenir au périmètre</AlertDialogCancel>
            <AlertDialogAction disabled={bulk.isPending} onClick={() => {
              if (operationConfirmation) bulk.mutate(operationConfirmation);
            }}>Confirmer</AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>

      <HistoryDialog
        open={historyDialogOpen}
        onOpenChange={setHistoryDialogOpen}
        rows={history.data?.items ?? []}
        loading={history.isLoading}
        failed={history.isError}
        onRetry={() => void history.refetch()}
        scope={historyScope}
        page={history.data?.page.number ?? historyPage}
        totalPages={history.data?.page.totalPages ?? 0}
        totalElements={history.data?.page.totalElements ?? 0}
        expandedId={expandedHistoryId}
        onExpandedChange={setExpandedHistoryId}
        onPageChange={setHistoryPage}
      />

      <Card className="border-border/70 shadow-none">
        <CardHeader>
          <CardTitle className="text-base">Liste des tarifs</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto rounded-md border">
            <Table>
              <TableHeader className="bg-emerald-700 text-white [&_th]:text-white">
                <TableRow className="hover:bg-emerald-700">
                  <TableHead className="w-10">
                    <Checkbox
                      checked={allFilteredSelected ? true : someFilteredSelected ? "indeterminate" : false}
                      onCheckedChange={(checked) => setSelectedIds(checked ? filteredTarifs.map((tarif) => tarif.id) : [])}
                      aria-label="Sélectionner tous les tarifs filtrés"
                      className="border-white/80 data-[state=checked]:border-white data-[state=checked]:bg-white data-[state=checked]:text-emerald-700 data-[state=indeterminate]:border-white data-[state=indeterminate]:bg-white data-[state=indeterminate]:text-emerald-700"
                    />
                  </TableHead>
                  <TableHead>Usage</TableHead>
                  <TableHead>Catégorie</TableHead>
                  <TableHead>Carburant</TableHead>
                  <TableHead>PF</TableHead>
                  <TableHead>Places</TableHead>
                  <TableHead>PTC</TableHead>
                  <TableHead>Sous-classe</TableHead>
                  <TableHead>Compagnies</TableHead>
                  <TableHead>Prime par place</TableHead>
                  <TableHead className="text-right" title="Tarif initial hors prime par place">Tarif initial</TableHead>
                  <TableHead className="text-right">Ajustement</TableHead>
                  <TableHead className="text-right" title="Tarif ajusté hors prime par place">Tarif ajusté</TableHead>
                  <TableHead className="w-20 text-right">Actions</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {filteredTarifs.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={14} className="py-8 text-center text-muted-foreground">
                      {tarifs.isError ? "Impossible de charger les tarifs." : tarifs.isPending ? "Chargement..." : "Aucun tarif usage."}
                    </TableCell>
                  </TableRow>
                ) : filteredTarifs.map((tarif) => (
                  <Fragment key={tarif.id}>
                  <TableRow>
                    <TableCell>
                      <Checkbox
                        checked={selectedIds.includes(tarif.id)}
                        onCheckedChange={(checked) => {
                          setSelectedIds((current) => checked
                            ? [...new Set([...current, tarif.id])]
                            : current.filter((id) => id !== tarif.id));
                        }}
                      />
                    </TableCell>
                    <TableCell className="font-medium">{text(tarif.usageCode)}</TableCell>
                    <TableCell>{text(tarif.categorieTransportLibelle)}</TableCell>
                    <TableCell>{text(tarif.carburantLibelle ?? tarif.carburant)}</TableCell>
                    <TableCell>{range(tarif.puissanceFiscaleMin, tarif.puissanceFiscaleMax)}</TableCell>
                    <TableCell>{range(tarif.nombrePlacesMin, tarif.nombrePlacesMax)}</TableCell>
                    <TableCell>{range(tarif.ptcMin, tarif.ptcMax)}</TableCell>
                    <TableCell>{text(tarif.sousClasseCode ?? tarif.sousClasseLibelle)}</TableCell>
                    <TableCell>
                      <div className="flex flex-wrap items-center gap-1">
                        {toNumber(tarif.primeNetteInitiale) !== undefined ? <span>Toutes les compagnies</span> : null}
                        {tarif.tarifsCompagnies?.length ? (
                          <Button type="button" variant="ghost" size="sm" aria-expanded={expandedTarifId === tarif.id}
                            onClick={() => setExpandedTarifId(expandedTarifId === tarif.id ? undefined : tarif.id)}>
                            {expandedTarifId === tarif.id ? <ChevronDown className="size-4" /> : <ChevronRight className="size-4" />}
                            {new Set(tarif.tarifsCompagnies.map((rate) => rate.compagnieAssuranceId)).size} compagnie(s)
                          </Button>
                        ) : null}
                      </div>
                    </TableCell>
                    <TableCell>{money(tarif.primeParPlaceRetenue)}</TableCell>
                    <TableCell className="text-right">
                      {money(tarif.primeNetteRetenue)}
                      {tarif.tarifCompagnieApplique ? <Badge variant="outline" className="ml-2">Compagnie</Badge> : null}
                    </TableCell>
                    <TableCell className="text-right tabular-nums">
                      {tarif.ajustementApplique ? (
                        <span title={`Du ${formatIsoDate(tarif.ajustementApplique.dateDebut)}${tarif.ajustementApplique.dateFin ? ` au ${formatIsoDate(tarif.ajustementApplique.dateFin)}` : " sans date de fin"}`}>
                          {formatTariffAdjustment(tarif.ajustementApplique)}
                        </span>
                      ) : <span className="text-muted-foreground">-</span>}
                    </TableCell>
                    <TableCell className="text-right font-medium tabular-nums">{money(tarif.primeNette)}</TableCell>
                    <TableCell className="text-right">
                      <TableRowActions
                        label={`Actions tarif ${text(tarif.usageCode)}`}
                        actions={[
                          { permission: "tarif-usage:view",
                            label: "Voir l’historique",
                            icon: History,
                            onSelect: () => openHistory(tarif),
                          },
                          { permission: "tarif-usage:update",
                            label: "Modifier",
                            icon: Edit,
                            iconTone: "primary",
                            onSelect: () => { setEditing(tarif); setTarifDialogOpen(true); },
                          },
                          { permission: "tarif-usage:delete",
                            label: "Supprimer",
                            icon: Trash2,
                            destructive: true,
                            onSelect: () => remove.mutate(tarif.id),
                          },
                        ]}
                      />
                    </TableCell>
                  </TableRow>
                  {expandedTarifId === tarif.id && tarif.tarifsCompagnies?.length ? (
                    <TableRow>
                      <TableCell colSpan={14} className="whitespace-normal bg-muted/30 px-6 py-3">
                        <Table>
                          <TableHeader>
                            <TableRow>
                              <TableHead>Compagnie</TableHead>
                              <TableHead>Début</TableHead>
                              <TableHead>Fin</TableHead>
                              <TableHead className="text-right" title="Tarif initial hors prime par place">Tarif initial</TableHead>
                              <TableHead className="text-right">Prime par place</TableHead>
                            </TableRow>
                          </TableHeader>
                          <TableBody>
                            {tarif.tarifsCompagnies.map(rate => (
                              <TableRow key={`${rate.compagnieAssuranceId}-${rate.dateDebut}`}>
                                <TableCell>{rate.compagnieAssuranceNom}</TableCell>
                                <TableCell>{formatIsoDate(rate.dateDebut)}</TableCell>
                                <TableCell>{rate.dateFin ? formatIsoDate(rate.dateFin) : "Sans fin"}</TableCell>
                                <TableCell className="text-right">{money(rate.primeNette)}</TableCell>
                                <TableCell className="text-right">{money(rate.primeParPlace)}</TableCell>
                              </TableRow>
                            ))}
                          </TableBody>
                        </Table>
                      </TableCell>
                    </TableRow>
                  ) : null}
                  </Fragment>
                ))}
              </TableBody>
            </Table>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}

function DateField({
  label,
  value,
  onChange,
  required,
  minDate,
}: {
  label: string;
  value?: string;
  onChange: (value: string) => void;
  required?: boolean;
  minDate?: Date;
}) {
  return (
    <Field label={label} required={required}>
      <DatePicker date={value} minDate={minDate} onSelect={(date) => onChange(toDateOnly(date) ?? "")} />
    </Field>
  );
}

function TariffTargetFields({ target, usages, companies, companyIds, onUsagesChange, onCompaniesChange }: {
  target: TariffOperationTarget;
  usages: ReferenceOption[];
  companies: ReferenceOption[];
  companyIds?: string[];
  onUsagesChange: (ids: string[] | undefined) => void;
  onCompaniesChange: (ids: string[] | undefined) => void;
}) {
  const allUsages = target.usageIds?.length === 0;
  return (
    <div className="grid items-start gap-4 sm:grid-cols-2">
      {target.tarifIds.length > 0 ? (
        <Field label="Tarifs sélectionnés">
          <div className="flex min-h-9 items-center rounded-md border px-3">
            {target.tarifIds.length} {target.tarifIds.length === 1 ? "ligne cochée" : "lignes cochées"}
          </div>
        </Field>
      ) : (
        <Field label="Usages" required
          hint={!hasTariffOperationTarget(target) ? "Sélectionnez au moins un usage ou « Tous les usages »." : undefined}>
          <ReferenceMultiSelect
            options={usages.map((usage) => ({ ...usage, libelle: usage.code ? `${usage.code} · ${usage.libelle}` : usage.libelle }))}
            value={target.usageIds ?? []}
            onChange={(ids) => onUsagesChange(ids.length ? ids : undefined)}
            searchLabel="Rechercher un usage..."
            noResults="Aucun usage."
            selectedCountLabel="usages sélectionnés"
            allChoice={{ label: "Tous les usages", selected: allUsages, toggle: () => onUsagesChange(allUsages ? undefined : []) }}
          />
        </Field>
      )}
      <Field label="Compagnies" required
        hint={companyIds === undefined ? "Sélectionnez au moins une compagnie ou « Toutes les compagnies »." : undefined}>
        <CompanySelect companies={companies} value={companyIds} onChange={onCompaniesChange} />
      </Field>
    </div>
  );
}

function TargetNotice({ target, payload, usages, companies }: {
  target: TariffOperationTarget;
  payload: BulkUpdateTarifUsageRequest;
  usages: ReferenceOption[];
  companies: ReferenceOption[];
}) {
  const scope = target.tarifIds.length
    ? `${target.tarifIds.length} ${target.tarifIds.length === 1 ? "tarif coché" : "tarifs cochés"} uniquement`
    : target.usageIds?.length === 0
      ? "Tous les usages"
      : target.usageIds?.map((id) => {
        const usage = usages.find((option) => option.id === id);
        return usage?.code || usage?.libelle || id;
      }).join(", ");
  const insurers = payload.compagnieIds?.length === 0
    ? "Toutes les compagnies (ajustement commun)"
    : payload.compagnieIds?.map((id) => companies.find((option) => option.id === id)?.libelle ?? id).join(", ");
  const change = payload.typeOperation === "REINITIALISATION"
    ? "Réinitialisation"
    : payload.value
      ? `${payload.sens === "BAISSE" ? "-" : "+"}${money(payload.value)} ${payload.typeCalcul === "POURCENTAGE" ? "%" : "DH"}`
      : undefined;
  const period = payload.dateDebut
    ? `${formatIsoDate(payload.dateDebut)}${payload.dateFin ? ` au ${formatIsoDate(payload.dateFin)}` : " (sans date de fin)"}`
    : undefined;
  return (
    <div className="break-words rounded-md border bg-muted/30 px-3 py-2 text-sm" aria-live="polite">
      {[scope ?? "Usages à choisir", insurers ?? "Compagnies à choisir", change, period].filter(Boolean).join(" · ")}
    </div>
  );
}

function HistoryDialog({
  open,
  onOpenChange,
  rows,
  loading,
  failed,
  onRetry,
  scope,
  page,
  totalPages,
  totalElements,
  expandedId,
  onExpandedChange,
  onPageChange,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  rows: TarifUsageAdjustment[];
  loading: boolean;
  failed: boolean;
  onRetry: () => void;
  scope?: TariffHistoryScope;
  page: number;
  totalPages: number;
  totalElements: number;
  expandedId?: string;
  onExpandedChange: (id?: string) => void;
  onPageChange: (page: number) => void;
}) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[calc(100dvh-1rem)] max-w-[calc(100%-1rem)] grid-rows-[auto_minmax(0,1fr)_auto] gap-3 overflow-hidden p-3 sm:max-h-[calc(100dvh-2rem)] sm:max-w-[min(72rem,calc(100%_-_2rem))] sm:gap-4 sm:p-6">
        <DialogHeader className="min-w-0 pr-8 text-left">
          <DialogTitle>{scope ? "Historique du tarif" : "Historique des tarifs"}</DialogTitle>
          <DialogDescription>{scope?.label || "Chaque opération conserve le tarif initial et le tarif appliqué pour sa période."}</DialogDescription>
        </DialogHeader>
        <div
          key={page}
          role="region"
          aria-label="Tableau des ajustements tarifaires"
          tabIndex={0}
          className="min-h-0 min-w-0 overflow-auto overscroll-contain rounded-md border focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ring [&>[data-slot=table-container]]:overflow-visible"
        >
          <Table className="min-w-[900px]">
            <TableHeader className="sticky top-0 z-10 bg-emerald-700 [&_th]:text-white">
              <TableRow className="hover:bg-emerald-700">
                <TableHead className="w-10" />
                <TableHead>Opération</TableHead>
                <TableHead>Application</TableHead>
                <TableHead>Valeur</TableHead>
                <TableHead>Tarifs</TableHead>
                <TableHead>Motif</TableHead>
                <TableHead>Enregistré par</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                <TableRow><TableCell colSpan={7} className="h-28 text-center text-muted-foreground">Chargement...</TableCell></TableRow>
              ) : failed ? (
                <TableRow><TableCell colSpan={7} className="h-28 text-center text-muted-foreground">
                  Impossible de charger l’historique.
                  <Button type="button" className="ml-2" size="sm" variant="outline" onClick={onRetry}>Réessayer</Button>
                </TableCell></TableRow>
              ) : rows.length === 0 ? (
                <TableRow><TableCell colSpan={7} className="h-28 text-center text-muted-foreground">Aucun ajustement enregistré.</TableCell></TableRow>
              ) : rows.map((row) => (
                <TariffHistoryRows
                  key={row.id}
                  row={row}
                  expanded={expandedId === row.id}
                  onToggle={() => onExpandedChange(expandedId === row.id ? undefined : row.id)}
                />
              ))}
            </TableBody>
          </Table>
        </div>
        <ServerPagination
          page={page}
          totalPages={totalPages}
          totalElements={totalElements}
          loading={loading}
          onPageChange={onPageChange}
        />
      </DialogContent>
    </Dialog>
  );
}

function formatTariffAdjustment(adjustment: Pick<TarifUsageAdjustment, "sens" | "typeCalcul" | "valeur">) {
  return `${adjustment.sens === "BAISSE" ? "-" : "+"}${money(adjustment.valeur)}${adjustment.typeCalcul === "POURCENTAGE" ? " %" : " DH"}`;
}

function TariffHistoryRows({ row, expanded, onToggle }: { row: TarifUsageAdjustment; expanded: boolean; onToggle: () => void }) {
  const value = row.typeOperation === "REINITIALISATION"
    ? "Tarif initial"
    : formatTariffAdjustment(row);
  return (
    <>
      <TableRow>
        <TableCell>
          <Button type="button" variant="ghost" size="icon" onClick={onToggle} title="Voir les tarifs concernés">
            {expanded ? <ChevronDown className="size-4" /> : <ChevronRight className="size-4" />}
          </Button>
        </TableCell>
        <TableCell>
          <div className="flex flex-wrap items-center gap-1">
            <Badge variant={row.typeOperation === "REINITIALISATION" ? "secondary" : "outline"}>
              {row.typeOperation === "REINITIALISATION" ? "Réinitialisation" : "Ajustement"}
            </Badge>
            {row.statutApplication === "EN_VIGUEUR" ? (
              <Badge variant="outline" className="border-emerald-200 bg-emerald-50 text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/40 dark:text-emerald-300">En vigueur</Badge>
            ) : row.statutApplication === "PROGRAMME" ? (
              <Badge variant="outline" className="border-amber-200 bg-amber-50 text-amber-800 dark:border-amber-900 dark:bg-amber-950/40 dark:text-amber-300">Programmé</Badge>
            ) : null}
          </div>
          <div className="mt-1 text-xs text-muted-foreground">{row.compagnieAssuranceNom || "Toutes les compagnies"}</div>
        </TableCell>
        <TableCell className="whitespace-nowrap">
          {row.dateFin ? `${formatIsoDate(row.dateDebut)} au ${formatIsoDate(row.dateFin)}` : `À partir du ${formatIsoDate(row.dateDebut)}`}
        </TableCell>
        <TableCell>{value}</TableCell>
        <TableCell>{row.nombreTarifs}</TableCell>
        <TableCell className="max-w-64 truncate" title={row.motif}>{row.motif}</TableCell>
        <TableCell>
          <div>{row.createdByName || "Système"}</div>
          <div className="text-xs text-muted-foreground">{formatDateTime(row.createdAt)}</div>
        </TableCell>
      </TableRow>
      {expanded ? (
        <TableRow className="hover:bg-transparent">
          <TableCell colSpan={7} className="bg-muted/20 p-0">
            <table className="w-full text-sm">
              <thead><tr className="border-b"><th className="px-4 py-2 text-left">Usage</th><th className="px-4 py-2 text-left">Critères</th><th className="px-4 py-2 text-right">Initial</th><th className="px-4 py-2 text-right">Appliqué</th></tr></thead>
              <tbody>{row.lignes.map((line) => (
                <tr key={line.tarifUsageId} className="border-b last:border-0">
                  <td className="px-4 py-2 font-medium">{line.usageCode || "-"}</td>
                  <td className="px-4 py-2 text-muted-foreground">{line.description || "-"}</td>
                  <td className="px-4 py-2 text-right">{money(line.primeNetteInitiale)}</td>
                  <td className="px-4 py-2 text-right font-medium">{money(line.primeNetteAppliquee)}</td>
                </tr>
              ))}</tbody>
            </table>
          </TableCell>
        </TableRow>
      ) : null}
    </>
  );
}

function submitTariffOperation(
  payload: BulkUpdateTarifUsageRequest,
  target: TariffOperationTarget,
  mutate: (payload: BulkUpdateTarifUsageRequest) => void
) {
  if (!hasTariffOperationTarget(target)) {
    toast.error("Choisissez les usages à traiter ou sélectionnez « Tous les usages ».");
    return;
  }
  if (payload.compagnieIds === undefined) {
    toast.error("Choisissez toutes les compagnies ou sélectionnez au moins une compagnie.");
    return;
  }
  const parsed = bulkTarifUsageSchema.safeParse({
    ...payload,
    dateFin: payload.dateFin || undefined,
    tarifIds: target.tarifIds.length ? target.tarifIds : undefined,
    usageIds: target.tarifIds.length ? undefined : target.usageIds,
  });
  if (!parsed.success) {
    toast.error(parsed.error.issues[0]?.message ?? "Opération incomplète");
    return;
  }
  mutate(parsed.data);
}

function formatIsoDate(value: string) {
  const match = value.match(/^(\d{4})-(\d{2})-(\d{2})$/);
  return match ? `${match[3]}/${match[2]}/${match[1]}` : value;
}

function isoDate(value?: string) {
  return value ? new Date(`${value}T00:00:00`) : undefined;
}

function formatDateTime(value: string) {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString("fr-FR");
}

function NumberField({ label, value, onChange, required }: { label: string; value?: number; onChange: (value?: number) => void; required?: boolean }) {
  return (
    <Field label={label} required={required}>
      <Input type="number" value={value ?? ""} onChange={(event) => onChange(numberValue(event.target.value))} />
    </Field>
  );
}

function MoneyField({ label, value, onChange, required }: { label: string; value?: number; onChange: (value?: number) => void; required?: boolean }) {
  return (
    <Field label={label} required={required}>
      <MoneyInput value={value} onValueChange={onChange} />
    </Field>
  );
}

function useReference(path: string) {
  return useQuery({
    queryKey: ["referentiel", path],
    queryFn: () => referenceApi.list(path),
    staleTime: 60_000,
  });
}

const tariffColumns = "min-[70rem]:grid-cols-[minmax(14rem,2fr)_minmax(7rem,1fr)_minmax(8rem,1fr)_minmax(9.25rem,1fr)_minmax(9.25rem,1fr)]";

type RateConflict = { first: number; second: number; companyIds: string[] };

function findRateConflicts(rates: TarifRow[]): RateConflict[] {
  const conflicts: RateConflict[] = [];
  const validPeriod = (rate: TarifRow) => rate.scope === "companies" && rate.dateDebut
    && (!rate.dateFin || rate.dateFin >= rate.dateDebut);

  for (const [second, current] of rates.entries()) {
    if (!validPeriod(current)) continue;
    for (let first = 0; first < second; first++) {
      const previous = rates[first];
      if (!validPeriod(previous)
        || (previous.dateFin && previous.dateFin < current.dateDebut)
        || (current.dateFin && current.dateFin < previous.dateDebut)) continue;

      const companyIds = current.compagnieIds.filter((id) => previous.compagnieIds.includes(id));
      if (companyIds.length > 0) conflicts.push({ first, second, companyIds });
    }
  }

  return conflicts;
}

function CompanyRatesEditor({ rates, companies, missingCompanies, activeCompanyCount, conflicts, onChange }: {
  rates: TarifRow[];
  companies: ReferenceOption[];
  missingCompanies: ReferenceOption[];
  activeCompanyCount: number;
  conflicts: RateConflict[];
  onChange: (rates: TarifRow[]) => void;
}) {
  const sharedRate = rates.find((rate) => rate.scope === "all");
  const conflictingRows = new Set(conflicts.flatMap(({ first, second }) => [first, second]));
  const companyNames = new Map(companies.map((company) => [company.id, company.libelle]));

  function updateRate(id: string, patch: Partial<TarifRow>) {
    onChange(rates.map((rate) => rate.id === id ? { ...rate, ...patch } : rate));
  }

  function addRemainingCompanies() {
    const compagnieIds = missingCompanies.map((company) => company.id);
    const emptyRow = rates.find((rate) => rate.scope === "companies" && rate.compagnieIds.length === 0
      && rate.primeNette == null && rate.primeParPlace == null);
    if (emptyRow) {
      updateRate(emptyRow.id, { compagnieIds });
      return;
    }
    onChange([...rates, newTarifRow("companies", { compagnieIds })]);
  }

  return (
    <section className="space-y-3 border-t pt-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-sm font-semibold">Tarifs</h3>
        <Button type="button" variant="outline" size="sm"
          onClick={() => onChange([...rates, newTarifRow("companies")])}>
          <Plus className="size-4" /> Ajouter un tarif
        </Button>
      </div>
      {rates.length > 0 ? (
        <div aria-hidden="true" className={cn("mr-11 hidden gap-3 text-sm font-medium min-[70rem]:grid", tariffColumns)}>
          <span>Compagnies <span className="text-red-500">*</span></span>
          <span>Prime nette <span className="text-red-500">*</span></span>
          <span>Prime par place</span>
          <span>Début</span>
          <span>Fin</span>
        </div>
      ) : null}
      {rates.map((rate, index) => (
        <div key={rate.id} className={cn("flex items-start gap-2 border-b pb-3 min-[70rem]:items-end",
          conflictingRows.has(index) && "border-destructive/60")}>
          <div className={cn("grid min-w-0 flex-1 items-end gap-3 sm:max-md:grid-cols-2 md:max-[70rem]:grid-cols-3",
            "min-[70rem]:[&>div>label>span:first-child]:sr-only", tariffColumns)}>
            <div className="min-w-0">
              <Field label="Compagnies" required>
                <CompanySelect companies={companies}
                  value={rate.scope === "all" ? [] : rate.compagnieIds.length ? rate.compagnieIds : undefined}
                  allDisabled={Boolean(sharedRate && sharedRate.id !== rate.id)}
                  onChange={(ids) => updateRate(rate.id, {
                    scope: ids?.length === 0 ? "all" : "companies",
                    compagnieIds: ids ?? [],
                  })} />
              </Field>
            </div>
            <div className="min-w-0">
              <MoneyField label="Prime nette" required value={rate.primeNette} onChange={(primeNette) => updateRate(rate.id, { primeNette })} />
            </div>
            <div className="min-w-0">
              <MoneyField label="Prime par place" value={rate.primeParPlace} onChange={(primeParPlace) => updateRate(rate.id, { primeParPlace })} />
            </div>
            {rate.scope === "companies" && rate.compagnieIds.length > 0 ? (
              <>
                <div className="min-w-0">
                  <DateField label="Début" required value={rate.dateDebut} onChange={(dateDebut) => updateRate(rate.id, { dateDebut })} />
                </div>
                <div className="min-w-0">
                  <DateField label="Fin" value={rate.dateFin} minDate={isoDate(rate.dateDebut)} onChange={(dateFin) => updateRate(rate.id, { dateFin })} />
                </div>
              </>
            ) : (
              <>
                <span aria-hidden="true" className="hidden h-9 items-center text-muted-foreground min-[70rem]:flex">-</span>
                <span aria-hidden="true" className="hidden h-9 items-center text-muted-foreground min-[70rem]:flex">-</span>
              </>
            )}
          </div>
          <Button type="button" variant="ghost" size="icon" className="shrink-0 max-[70rem]:mt-6" aria-label="Retirer ce tarif" title="Retirer ce tarif"
            onClick={() => onChange(rates.filter(({ id }) => id !== rate.id))}>
            <Trash2 className="size-4" />
          </Button>
        </div>
      ))}
      {conflicts.length > 0 ? (
        <ul role="status" className="list-disc space-y-1 pl-5 text-sm text-destructive">
          {conflicts.map(({ first, second, companyIds }) => (
            <li key={`${first}-${second}`}>
              Tarifs {first + 1} et {second + 1} : périodes qui se chevauchent pour{" "}
              {companyIds.map((id) => companyNames.get(id) ?? id).join(", ")}.
            </li>
          ))}
        </ul>
      ) : null}
      {!sharedRate && missingCompanies.length > 0 ? (
        <div className="flex flex-wrap items-start justify-between gap-2">
          <details className="min-w-0 text-sm">
            <summary className="cursor-pointer py-1.5 text-amber-700 dark:text-amber-400">
              {activeCompanyCount - missingCompanies.length} sur {activeCompanyCount} compagnies actives sélectionnées
              {" · "}
              {missingCompanies.length === 1 ? "1 compagnie sans tarif" : `${missingCompanies.length} compagnies sans tarif`}
            </summary>
            <ul className="list-disc space-y-1 py-1 pl-5 text-muted-foreground">
              {missingCompanies.map((company) => <li key={company.id}>{company.libelle}</li>)}
            </ul>
          </details>
          <Button type="button" variant="outline" size="sm" onClick={addRemainingCompanies}>
            <Plus className="size-4" /> Ajouter les compagnies restantes
          </Button>
        </div>
      ) : null}
    </section>
  );
}

function CompanySelect({ companies, value, onChange, allDisabled }: {
  companies: ReferenceOption[];
  value?: string[];
  onChange: (value: string[] | undefined) => void;
  allDisabled?: boolean;
}) {
  const allSelected = value?.length === 0;
  return <ReferenceMultiSelect options={companies} value={value ?? []}
    onChange={(ids) => onChange(ids.length > 0 ? ids : undefined)}
    searchLabel="Rechercher une compagnie..." noResults="Aucune compagnie."
    selectedCountLabel="compagnies sélectionnées"
    allChoice={{ label: "Toutes les compagnies", selected: allSelected, disabled: allDisabled,
      toggle: () => onChange(allSelected ? undefined : []) }} />;
}

function FuelMultiSelect({ carburants, value, onChange }: {
  carburants: ReferenceOption[];
  value: string[];
  onChange: (value: string[]) => void;
}) {
  return <ReferenceMultiSelect options={carburants} value={value} onChange={onChange}
    searchLabel="Rechercher un carburant..." noResults="Aucun carburant." />;
}

function ReferenceMultiSelect({
  options,
  value,
  onChange,
  searchLabel,
  noResults,
  allChoice,
  selectedCountLabel,
}: {
  options: ReferenceOption[];
  value: string[];
  onChange: (value: string[]) => void;
  searchLabel: string;
  noResults: string;
  allChoice?: { label: string; selected: boolean; disabled?: boolean; toggle: () => void };
  selectedCountLabel?: string;
}) {
  const available = options.filter((option) => option.actif !== false || value.includes(option.id));
  const selected = available.filter((option) => value.includes(option.id));
  const label = allChoice?.selected ? allChoice.label
    : value.length === 0 ? "Choisir"
    : value.length === selected.length ? selected.map((option) => option.libelle).join(", ")
    : `${value.length} sélectionné(s)`;
  const displayLabel = selectedCountLabel && value.length > 1 ? `${value.length} ${selectedCountLabel}` : label;

  function toggle(optionId: string) {
    const next = new Set(value);
    if (next.has(optionId)) {
      next.delete(optionId);
    } else {
      next.add(optionId);
    }
    onChange(Array.from(next));
  }

  return (
    <Popover>
      <PopoverTrigger asChild>
        <Button type="button" variant="outline" title={label} className="h-9 w-full min-w-0 justify-between px-3 font-normal">
          <span className={cn("truncate", value.length === 0 && !allChoice?.selected && "text-muted-foreground")}>{displayLabel}</span>
          <ChevronsUpDown className="size-4 shrink-0 opacity-50" />
        </Button>
      </PopoverTrigger>
      <PopoverContent align="start" className="w-[var(--radix-popover-trigger-width)] p-0">
        <Command>
          <CommandInput placeholder={searchLabel} />
          <CommandList className="max-h-64">
            <CommandEmpty>{noResults}</CommandEmpty>
            <CommandGroup>
              {allChoice ? <CommandItem value={allChoice.label} disabled={allChoice.disabled} onSelect={allChoice.toggle}>
                <Check className={cn("size-4", allChoice.selected ? "opacity-100" : "opacity-0")} />
                {allChoice.label}
              </CommandItem> : null}
              {available.map((option) => {
                const checked = value.includes(option.id);
                return (
                  <CommandItem
                    key={option.id}
                    value={`option-${option.id}`}
                    keywords={[option.libelle, option.code ?? ""]}
                    className="cursor-pointer"
                    onSelect={() => toggle(option.id)}
                  >
                    <Check className={cn("size-4", checked ? "opacity-100" : "opacity-0")} />
                    <span className="truncate">{option.libelle}</span>
                  </CommandItem>
                );
              })}
            </CommandGroup>
          </CommandList>
        </Command>
      </PopoverContent>
    </Popover>
  );
}

function saveTarif(
  editing: ReferenceOption | null,
  payload: TarifForm,
  sousClasseRequired: boolean,
  carburantRequired: boolean,
  mutate: (variables: { id?: string; value: UpsertTarifUsageRequest }) => void
) {
  if (sousClasseRequired && !payload.sousClasseId) {
    toast.error("La sous-classe est obligatoire pour cet usage");
    return;
  }
  if (carburantRequired && !payload.carburantIds?.length) {
    toast.error("Au moins un carburant est obligatoire pour cet usage");
    return;
  }
  if (!payload.rates.length) {
    toast.error("Ajoutez au moins un tarif.");
    return;
  }
  if (payload.rates.some((rate) => rate.scope === "companies" && rate.compagnieIds.length === 0)) {
    toast.error("Choisissez les compagnies de chaque tarif.");
    return;
  }
  if (payload.rates.some((rate) => rate.primeNette == null)) {
    toast.error("Renseignez la prime nette de chaque tarif.");
    return;
  }
  const parsed = tarifUsageSchema.safeParse(tarifRequest(payload));
  if (!parsed.success) {
    toast.error(parsed.error.issues[0]?.message ?? "Formulaire incomplet");
    return;
  }
  mutate({ id: editing?.id, value: parsed.data });
}

function newTarifRow(scope: TarifRow["scope"], values?: Partial<UpsertTarifUsageCompagnie>): TarifRow {
  return { id: crypto.randomUUID(), scope, compagnieIds: [], dateDebut: toDateOnly(new Date())!, ...values };
}

function emptyTarifUsage(): TarifForm {
  return { usageId: "", actif: true, rates: [newTarifRow("companies")] };
}

function tarifPayload(tarif: ReferenceOption): TarifForm {
  const grouped = new Map<string, UpsertTarifUsageCompagnie>();
  for (const rate of tarif.tarifsCompagnies ?? []) {
    const key = JSON.stringify([rate.dateDebut, rate.dateFin ?? null, rate.primeNette, rate.primeParPlace ?? null]);
    let group = grouped.get(key);
    if (!group) {
      group = { compagnieIds: [], dateDebut: rate.dateDebut, dateFin: rate.dateFin ?? undefined,
        primeNette: rate.primeNette, primeParPlace: rate.primeParPlace ?? undefined };
      grouped.set(key, group);
    }
    group.compagnieIds.push(rate.compagnieAssuranceId);
  }
  const rates = Array.from(grouped.values(), (rate) => newTarifRow("companies", rate));
  const primeNette = toNumber(tarif.primeNetteInitiale);
  if (primeNette !== undefined) {
    rates.unshift(newTarifRow("all", { primeNette, primeParPlace: toNumber(tarif.primeParPlace) }));
  }
  return {
    usageId: String(tarif.usageId ?? ""),
    categorieTransportId: String(tarif.categorieTransportId ?? ""),
    puissanceFiscaleMin: toNumber(tarif.puissanceFiscaleMin),
    puissanceFiscaleMax: toNumber(tarif.puissanceFiscaleMax),
    nombrePlacesMin: toNumber(tarif.nombrePlacesMin),
    nombrePlacesMax: toNumber(tarif.nombrePlacesMax),
    ptcMin: toNumber(tarif.ptcMin),
    ptcMax: toNumber(tarif.ptcMax),
    sousClasseId: String(tarif.sousClasseId ?? ""),
    carburantIds: Array.isArray(tarif.carburantIds) ? tarif.carburantIds.map(String) : [],
    rates,
    actif: tarif.actif !== false,
  };
}

function tarifRequest({ rates, ...payload }: TarifForm): UpsertTarifUsageRequest {
  const sharedRate = rates.find((rate) => rate.scope === "all");
  return {
    ...payload,
    categorieTransportId: payload.categorieTransportId || undefined,
    carburantIds: payload.carburantIds?.length ? payload.carburantIds : undefined,
    sousClasseId: payload.sousClasseId || undefined,
    primeNette: sharedRate?.primeNette,
    primeParPlace: sharedRate?.primeParPlace,
    tarifsCompagnies: rates.filter((rate) => rate.scope === "companies").map(
      ({ compagnieIds, dateDebut, dateFin, primeNette, primeParPlace }) => ({
        compagnieIds, dateDebut, dateFin: dateFin || undefined, primeNette, primeParPlace,
      }),
    ),
  };
}

function showError(error: unknown) {
  toast.error(error instanceof Error ? error.message : "Opération impossible");
}
