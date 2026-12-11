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

type TarifAmounts = Pick<UpsertTarifUsageCompagnie, "primeNette" | "primeParPlace">;
type TarifRow = TarifAmounts & { id: string; compagnieIds: string[] };
type TarifPeriod = Pick<UpsertTarifUsageCompagnie, "dateDebut" | "dateFin"> & { id: string; rows: TarifRow[] };
type TarifSchedule = { sharedRate?: TarifAmounts; periods: TarifPeriod[] };
type TarifForm = Omit<UpsertTarifUsageRequest, "primeNette" | "primeParPlace" | "tarifsCompagnies"> & TarifSchedule;
type TarifSave = { id?: string; value: UpsertTarifUsageRequest };

export default function TarifUsageSettingsPage() {
  const queryClient = useQueryClient();
  const [filterCompanyId, setFilterCompanyId] = useState("");
  const [referenceDate, setReferenceDate] = useState(() => toDateOnly(new Date())!);
  const [expandedTarifId, setExpandedTarifId] = useState<string>();
  const tarifs = useQuery({
    queryKey: ["referentiel", "tarifs-usage", "catalogue", filterCompanyId, referenceDate],
    queryFn: () => referenceApi.list("tarifs-usage", {
      compagnieAssuranceId: filterCompanyId || undefined,
      dateReference: referenceDate || undefined,
    }),
  });
  const compagnies = useReference("compagnies-assurance");
  const usages = useReference("usages");
  const categoriesTransport = useReference("categories-transport");
  const carburants = useReference("carburants");
  const sousClasses = useReference("sous-classes");
  const [editing, setEditing] = useState<ReferenceOption | null>(null);
  const [payload, setPayload] = useState<TarifForm>(emptyTarifUsage);
  const [activePeriodId, setActivePeriodId] = useState<string>();
  const [filterUsageId, setFilterUsageId] = useState("");
  const [tarifDialogOpen, setTarifDialogOpen] = useState(false);
  const [coverageConfirmation, setCoverageConfirmation] = useState<{ request: TarifSave; companies: ReferenceOption[] }>();
  const [bulkDialogOpen, setBulkDialogOpen] = useState(false);
  const [resetDialogOpen, setResetDialogOpen] = useState(false);
  const [historyDialogOpen, setHistoryDialogOpen] = useState(false);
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
  const activePeriod = payload.periods.find((period) => period.id === activePeriodId) ?? payload.periods[0];
  const activeCompanies = (compagnies.data ?? []).filter((company) => company.actif !== false);
  const companyRates = useMemo(() => datedTariffRows(payload.periods), [payload.periods]);
  const targetedCompanies = new Set(companyRates.flatMap((row) => row.compagnieIds));
  const missingCompanies = payload.sharedRate ? [] : activeCompanies.filter((company) => !targetedCompanies.has(company.id));
  const rateConflicts = useMemo(() => findRateConflicts(companyRates), [companyRates]);
  const filteredTarifs = useMemo(
    () => (tarifs.data ?? []).filter((tarif) => !filterUsageId || tarif.usageId === filterUsageId),
    [filterUsageId, tarifs.data]
  );
  const history = useQuery({
    queryKey: ["referentiel", "tarifs-usage", "ajustements", historyPage],
    queryFn: () => pricingApi.usageRateAdjustmentHistory(historyPage),
    enabled: historyDialogOpen,
  });
  const allFilteredSelected = filteredTarifs.length > 0
    && filteredTarifs.every((tarif) => selectedIds.includes(tarif.id));
  const someFilteredSelected = filteredTarifs.some((tarif) => selectedIds.includes(tarif.id));

  useEffect(() => {
    setPayload(editing ? tarifPayload(editing) : emptyTarifUsage());
    setActivePeriodId(undefined);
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

      <div className="flex flex-col gap-3 rounded-lg border bg-card p-4 md:flex-row md:items-center md:justify-between">
        <div className="grid gap-3 sm:grid-cols-3">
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
        <DateField label="Tarif au" value={referenceDate} onChange={setReferenceDate} />
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={() => { setHistoryPage(0); setHistoryDialogOpen(true); }}>
            <History className="size-4" />
            Historique
          </Button>
          <PermissionButton permission="tarif-usage:create" variant="outline" onClick={() => {
            setEditing(null);
            setPayload(emptyTarifUsage());
            setTarifDialogOpen(true);
          }}>
            <Plus className="size-4" />
            Ajouter tarif usage
          </PermissionButton>
          <PermissionButton permission="tarif-usage:adjust" variant="outline" onClick={() => {
            setResetPayload(current => ({ ...current, compagnieIds: filterCompanyId ? [filterCompanyId] : undefined }));
            setResetDialogOpen(true);
          }}>
            <RotateCcw className="size-4" />
            Réinitialiser
          </PermissionButton>
          <PermissionButton permission="tarif-usage:adjust" onClick={() => {
            setBulkPayload(current => ({ ...current, compagnieIds: filterCompanyId ? [filterCompanyId] : undefined }));
            setBulkDialogOpen(true);
          }}>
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
          <div className={cn("grid items-end gap-3 sm:grid-cols-2",
            activePeriod ? "min-[56rem]:grid-cols-3 min-[70rem]:grid-cols-6" : "lg:grid-cols-4")}>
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
            {activePeriod ? (
              <Fragment key={activePeriod.id}>
                <DateField label="Début" required value={activePeriod.dateDebut}
                  onChange={(dateDebut) => update({ periods: payload.periods.map((period) =>
                    period.id === activePeriod.id ? { ...period, dateDebut } : period) })} />
                <DateField label="Fin" value={activePeriod.dateFin} minDate={isoDate(activePeriod.dateDebut)}
                  onChange={(dateFin) => update({ periods: payload.periods.map((period) =>
                    period.id === activePeriod.id ? { ...period, dateFin } : period) })} />
              </Fragment>
            ) : null}
          </div>
          <CompanyRatesEditor schedule={payload} companies={compagnies.data ?? []} missingCompanies={missingCompanies}
            activeCompanyCount={activeCompanies.length} conflicts={rateConflicts}
            activePeriod={activePeriod} onPeriodSelect={setActivePeriodId} onChange={update} />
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
                  confirmCoverageChange,
                  setActivePeriodId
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
            <Field label="Compagnies" required>
              <CompanySelect companies={compagnies.data ?? []} value={bulkPayload.compagnieIds}
                onChange={(compagnieIds) => setBulkPayload(current => ({ ...current, compagnieIds }))} />
            </Field>
            <div className="lg:col-span-3">
              <Field label="Motif">
                <Textarea value={bulkPayload.motif ?? ""} maxLength={500} onChange={(event) => setBulkPayload((current) => ({ ...current, motif: event.target.value }))} />
              </Field>
            </div>
            <TargetNotice selectedCount={selectedIds.length} usageFiltered={Boolean(filterUsageId)} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setBulkDialogOpen(false)}>Annuler</Button>
            <PermissionButton permission="tarif-usage:adjust"
              disabled={bulk.isPending}
              onClick={() => submitTariffOperation(bulkPayload, selectedIds, filterUsageId, bulk.mutate)}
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
          <div className="grid gap-4 sm:grid-cols-2">
            <DateField label="Date de début" value={resetPayload.dateDebut} onChange={(dateDebut) => setResetPayload((current) => ({ ...current, dateDebut }))} required />
            <DateField label="Date de fin" value={resetPayload.dateFin} minDate={isoDate(resetPayload.dateDebut)} onChange={(dateFin) => setResetPayload((current) => ({ ...current, dateFin }))} />
            <div className="sm:col-span-2">
              <Field label="Compagnies" required>
                <CompanySelect companies={compagnies.data ?? []} value={resetPayload.compagnieIds}
                  onChange={(compagnieIds) => setResetPayload(current => ({ ...current, compagnieIds }))} />
              </Field>
            </div>
            <div className="sm:col-span-2">
              <Field label="Motif">
                <Textarea value={resetPayload.motif ?? ""} maxLength={500} onChange={(event) => setResetPayload((current) => ({ ...current, motif: event.target.value }))} />
              </Field>
            </div>
            <TargetNotice selectedCount={selectedIds.length} usageFiltered={Boolean(filterUsageId)} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setResetDialogOpen(false)}>Annuler</Button>
            <PermissionButton permission="tarif-usage:adjust"
              disabled={bulk.isPending}
              onClick={() => submitTariffOperation(resetPayload, selectedIds, filterUsageId, bulk.mutate)}
            >
              <RotateCcw className="size-4" />
              Confirmer la réinitialisation
            </PermissionButton>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <HistoryDialog
        open={historyDialogOpen}
        onOpenChange={setHistoryDialogOpen}
        rows={history.data?.items ?? []}
        loading={history.isLoading}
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
                  <TableHead>Prime place</TableHead>
                  <TableHead className="text-right">Tarif initial</TableHead>
                  <TableHead className="text-right">Tarif applicable</TableHead>
                  <TableHead className="w-20 text-right">Actions</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {filteredTarifs.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={13} className="py-8 text-center text-muted-foreground">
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
                    <TableCell className="text-right font-medium">
                      {money(tarif.primeNette)}
                      {toNumber(tarif.primeNette) !== toNumber(tarif.primeNetteRetenue) ? (
                        <Badge variant="secondary" className="ml-2">Ajusté</Badge>
                      ) : null}
                    </TableCell>
                    <TableCell className="text-right">
                      <TableRowActions
                        label={`Actions tarif ${text(tarif.usageCode)}`}
                        actions={[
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
                      <TableCell colSpan={13} className="whitespace-normal bg-muted/30 px-6 py-3">
                        <Table>
                          <TableHeader>
                            <TableRow>
                              <TableHead>Compagnie</TableHead>
                              <TableHead>Début</TableHead>
                              <TableHead>Fin</TableHead>
                              <TableHead className="text-right">Tarif initial</TableHead>
                              <TableHead className="text-right">Prime place</TableHead>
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

function TargetNotice({ selectedCount, usageFiltered }: { selectedCount: number; usageFiltered: boolean }) {
  return (
    <div className="rounded-md border bg-muted/30 px-3 py-2 text-sm sm:col-span-2 lg:col-span-3">
      {selectedCount
        ? `${selectedCount} tarif(s) sélectionné(s).`
        : usageFiltered
          ? "Tous les tarifs actifs de l'usage filtré seront concernés."
          : "Tous les tarifs actifs de tous les usages seront concernés."}
    </div>
  );
}

function HistoryDialog({
  open,
  onOpenChange,
  rows,
  loading,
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
  page: number;
  totalPages: number;
  totalElements: number;
  expandedId?: string;
  onExpandedChange: (id?: string) => void;
  onPageChange: (page: number) => void;
}) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-6xl">
        <DialogHeader>
          <DialogTitle>Historique des tarifs</DialogTitle>
          <DialogDescription>Chaque opération conserve le tarif initial et le tarif appliqué pour sa période.</DialogDescription>
        </DialogHeader>
        <div className="overflow-x-auto rounded-md border">
          <Table className="min-w-[900px]">
            <TableHeader className="bg-emerald-700 [&_th]:text-white">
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

function TariffHistoryRows({ row, expanded, onToggle }: { row: TarifUsageAdjustment; expanded: boolean; onToggle: () => void }) {
  const value = row.typeOperation === "REINITIALISATION"
    ? "Tarif initial"
    : `${row.sens === "BAISSE" ? "-" : "+"}${money(row.valeur)}${row.typeCalcul === "POURCENTAGE" ? " %" : " DH"}`;
  return (
    <>
      <TableRow>
        <TableCell>
          <Button type="button" variant="ghost" size="icon" onClick={onToggle} title="Voir les tarifs concernés">
            {expanded ? <ChevronDown className="size-4" /> : <ChevronRight className="size-4" />}
          </Button>
        </TableCell>
        <TableCell>
          <Badge variant={row.typeOperation === "REINITIALISATION" ? "secondary" : "outline"}>
            {row.typeOperation === "REINITIALISATION" ? "Réinitialisation" : "Ajustement"}
          </Badge>
          <div className="mt-1 text-xs text-muted-foreground">{row.compagnieAssuranceNom || "Toutes les compagnies"}</div>
        </TableCell>
        <TableCell className="whitespace-nowrap">{formatIsoDate(row.dateDebut)} au {row.dateFin ? formatIsoDate(row.dateFin) : "sans fin"}</TableCell>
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
  selectedIds: string[],
  filterUsageId: string,
  mutate: (payload: BulkUpdateTarifUsageRequest) => void
) {
  if (payload.compagnieIds === undefined) {
    toast.error("Choisissez toutes les compagnies ou sélectionnez au moins une compagnie.");
    return;
  }
  const parsed = bulkTarifUsageSchema.safeParse({
    ...payload,
    dateFin: payload.dateFin || undefined,
    tarifIds: selectedIds.length ? selectedIds : undefined,
    usageIds: selectedIds.length ? undefined : filterUsageId ? [filterUsageId] : undefined,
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

type DatedTariffRow = TarifRow & Pick<TarifPeriod, "dateDebut" | "dateFin"> & { period: number };
type RateConflict = { first: DatedTariffRow; second: DatedTariffRow; companyIds: string[] };

function datedTariffRows(periods: TarifPeriod[]): DatedTariffRow[] {
  return periods.flatMap(({ rows, dateDebut, dateFin }, index) =>
    rows.map((row) => ({ ...row, dateDebut, dateFin, period: index + 1 })));
}

function findRateConflicts(rates: DatedTariffRow[]): RateConflict[] {
  const conflicts: RateConflict[] = [];
  const validPeriod = (rate: DatedTariffRow) => rate.dateDebut
    && (!rate.dateFin || rate.dateFin >= rate.dateDebut);

  for (const [second, current] of rates.entries()) {
    if (!validPeriod(current)) continue;
    for (let first = 0; first < second; first++) {
      const previous = rates[first];
      if (!validPeriod(previous)
        || (previous.dateFin && previous.dateFin < current.dateDebut)
        || (current.dateFin && current.dateFin < previous.dateDebut)) continue;

      const companyIds = current.compagnieIds.filter((id) => previous.compagnieIds.includes(id));
      if (companyIds.length > 0) conflicts.push({ first: previous, second: current, companyIds });
    }
  }

  return conflicts;
}

function CompanyRatesEditor({ schedule, companies, missingCompanies, activeCompanyCount, conflicts, activePeriod, onPeriodSelect, onChange }: {
  schedule: TarifSchedule;
  companies: ReferenceOption[];
  missingCompanies: ReferenceOption[];
  activeCompanyCount: number;
  conflicts: RateConflict[];
  activePeriod?: TarifPeriod;
  onPeriodSelect: (id: string | undefined) => void;
  onChange: (patch: Partial<TarifSchedule>) => void;
}) {
  const { sharedRate, periods } = schedule;
  const conflictingRows = new Set(conflicts.flatMap(({ first, second }) => [first.id, second.id]));
  const companyNames = new Map(companies.map((company) => [company.id, company.libelle]));

  function updatePeriod(id: string, patch: Partial<TarifPeriod>) {
    onChange({ periods: periods.map((period) => period.id === id ? { ...period, ...patch } : period) });
  }

  function addPeriod(rows?: TarifRow[]) {
    const period = newTarifPeriod(rows);
    onChange({ periods: [...periods, period] });
    onPeriodSelect(period.id);
  }

  function removePeriod(id: string) {
    const index = periods.findIndex((period) => period.id === id);
    const remaining = periods.filter((period) => period.id !== id);
    onChange({ periods: remaining });
    onPeriodSelect(remaining[Math.min(index, remaining.length - 1)]?.id);
  }

  function addRemainingCompanies(period?: TarifPeriod) {
    const compagnieIds = missingCompanies.map((company) => company.id);
    if (!period) {
      addPeriod([newTarifRow({ compagnieIds })]);
      return;
    }
    const emptyRow = period.rows.find((row) => row.compagnieIds.length === 0
      && row.primeNette == null && row.primeParPlace == null);
    updatePeriod(period.id, { rows: emptyRow
      ? period.rows.map((row) => row.id === emptyRow.id ? { ...row, compagnieIds } : row)
      : [...period.rows, newTarifRow({ compagnieIds })] });
  }

  function addSharedRate() {
    const first = periods[0];
    const row = first?.rows[0];
    const isEmptyStarter = periods.length === 1 && first.rows.length === 1 && row
      && first.dateDebut === toDateOnly(new Date()) && !first.dateFin
      && row.compagnieIds.length === 0 && row.primeNette == null && row.primeParPlace == null;
    onChange({ sharedRate: {}, periods: isEmptyStarter ? [] : periods });
  }

  return (
    <section className="space-y-3 border-t pt-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-sm font-semibold">Tarifs</h3>
        <div className="flex flex-wrap gap-2">
          {!sharedRate ? (
            <Button type="button" variant="outline" size="sm" onClick={addSharedRate}>
              <Plus className="size-4" /> Tarif toutes compagnies
            </Button>
          ) : null}
          <Button type="button" variant="outline" size="sm" onClick={() => addPeriod()}>
            <Plus className="size-4" /> Ajouter une période
          </Button>
        </div>
      </div>
      {sharedRate ? (
        <div className="flex items-end gap-2 border-b pb-3">
          <div className="grid min-w-0 flex-1 items-end gap-3 sm:grid-cols-3">
            <h4 className="self-center text-sm font-semibold">Toutes les compagnies</h4>
            <MoneyField label="Prime nette" required value={sharedRate.primeNette}
              onChange={(primeNette) => onChange({ sharedRate: { ...sharedRate, primeNette } })} />
            <MoneyField label="Prime par place" value={sharedRate.primeParPlace}
              onChange={(primeParPlace) => onChange({ sharedRate: { ...sharedRate, primeParPlace } })} />
          </div>
          <Button type="button" variant="ghost" size="icon" className="shrink-0" aria-label="Retirer le tarif toutes compagnies"
            title="Retirer le tarif toutes compagnies" onClick={() => onChange({ sharedRate: undefined })}>
            <Trash2 className="size-4" />
          </Button>
        </div>
      ) : null}
      {activePeriod ? (
        <section className="space-y-3 border-b pb-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            {periods.length > 1 ? (
              <Select value={activePeriod.id} onValueChange={onPeriodSelect}>
                <SelectTrigger className="w-auto min-w-0 max-w-full" aria-label="Période affichée">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {periods.map((period, index) => (
                    <SelectItem key={period.id} value={period.id}>
                      Période {index + 1}{period.dateDebut ? ` · ${formatIsoDate(period.dateDebut)}` : ""}
                      {period.dateFin ? ` au ${formatIsoDate(period.dateFin)}` : ""}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            ) : <h4 className="text-sm font-semibold">Tarifs par compagnie</h4>}
            <Button type="button" variant="ghost" size="icon" aria-label="Retirer la période affichée"
              title="Retirer la période affichée" onClick={() => removePeriod(activePeriod.id)}>
              <Trash2 className="size-4" />
            </Button>
          </div>
          {activePeriod.rows.length > 0 ? (
            <div aria-hidden="true" className="mr-11 hidden grid-cols-[minmax(0,2fr)_minmax(0,1fr)_minmax(0,1fr)] gap-3 text-sm font-medium md:grid">
              <span>Compagnies <span className="text-red-500">*</span></span>
              <span>Prime nette <span className="text-red-500">*</span></span>
              <span>Prime par place</span>
            </div>
          ) : null}
          {activePeriod.rows.map((row) => {
            const updateRow = (patch: Partial<TarifRow>) =>
              updatePeriod(activePeriod.id, { rows: activePeriod.rows.map((current) => current.id === row.id ? { ...current, ...patch } : current) });
            return (
              <div key={row.id} className={cn("flex items-start gap-2 md:items-end",
                conflictingRows.has(row.id) && "rounded-sm outline outline-1 outline-destructive/60")}>
                <div className="grid min-w-0 flex-1 items-end gap-3 md:grid-cols-[minmax(0,2fr)_minmax(0,1fr)_minmax(0,1fr)] md:[&>label>span:first-child]:sr-only">
                  <Field label="Compagnies" required>
                    <CompanySelect companies={companies} value={row.compagnieIds.length ? row.compagnieIds : undefined}
                      allowAll={false} onChange={(ids) => updateRow({ compagnieIds: ids ?? [] })} />
                  </Field>
                  <MoneyField label="Prime nette" required value={row.primeNette} onChange={(primeNette) => updateRow({ primeNette })} />
                  <MoneyField label="Prime par place" value={row.primeParPlace} onChange={(primeParPlace) => updateRow({ primeParPlace })} />
                </div>
                <Button type="button" variant="ghost" size="icon" className="shrink-0 max-md:mt-6"
                  aria-label="Retirer ce tarif" title="Retirer ce tarif"
                  onClick={() => {
                    const rows = activePeriod.rows.filter(({ id }) => id !== row.id);
                    if (rows.length) updatePeriod(activePeriod.id, { rows });
                    else removePeriod(activePeriod.id);
                  }}>
                  <Trash2 className="size-4" />
                </Button>
              </div>
            );
          })}
          <div className="flex flex-wrap gap-2">
            <Button type="button" variant="outline" size="sm"
              onClick={() => updatePeriod(activePeriod.id, { rows: [...activePeriod.rows, newTarifRow()] })}>
              <Plus className="size-4" /> Ajouter un tarif
            </Button>
          </div>
        </section>
      ) : null}
      {conflicts.length > 0 ? (
        <ul role="status" className="list-disc space-y-1 pl-5 text-sm text-destructive">
          {conflicts.map(({ first, second, companyIds }) => (
            <li key={`${first.id}-${second.id}`}>
              {first.period === second.period
                ? `Période ${first.period} : plusieurs tarifs pour `
                : `Périodes ${first.period} et ${second.period} : chevauchement pour `}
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
          <Button type="button" variant="outline" size="sm" onClick={() => addRemainingCompanies(activePeriod)}>
            <Plus className="size-4" /> Ajouter les compagnies restantes
          </Button>
        </div>
      ) : null}
    </section>
  );
}

function CompanySelect({ companies, value, onChange, allowAll = true }: {
  companies: ReferenceOption[];
  value?: string[];
  onChange: (value: string[] | undefined) => void;
  allowAll?: boolean;
}) {
  const allSelected = value?.length === 0;
  return <ReferenceMultiSelect options={companies} value={value ?? []}
    onChange={(ids) => onChange(ids.length > 0 ? ids : undefined)}
    searchLabel="Rechercher une compagnie..." noResults="Aucune compagnie."
    selectedCountLabel="compagnies sélectionnées"
    allChoice={allowAll ? { label: "Toutes les compagnies", selected: allSelected,
      toggle: () => onChange(allSelected ? undefined : []) } : undefined} />;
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
  allChoice?: { label: string; selected: boolean; toggle: () => void };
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
              {allChoice ? <CommandItem value={allChoice.label} onSelect={allChoice.toggle}>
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
  mutate: (variables: TarifSave) => void,
  selectPeriod: (id: string) => void
) {
  if (sousClasseRequired && !payload.sousClasseId) {
    toast.error("La sous-classe est obligatoire pour cet usage");
    return;
  }
  if (carburantRequired && !payload.carburantIds?.length) {
    toast.error("Au moins un carburant est obligatoire pour cet usage");
    return;
  }
  const rows = datedTariffRows(payload.periods);
  if (!payload.sharedRate && rows.length === 0) {
    toast.error("Ajoutez au moins un tarif.");
    return;
  }
  const missingCompany = rows.find((rate) => rate.compagnieIds.length === 0);
  if (missingCompany) {
    selectPeriod(payload.periods[missingCompany.period - 1].id);
    toast.error("Choisissez les compagnies de chaque tarif.");
    return;
  }
  const missingAmount = rows.find((rate) => rate.primeNette == null);
  if ((payload.sharedRate && payload.sharedRate.primeNette == null) || missingAmount) {
    if (missingAmount) selectPeriod(payload.periods[missingAmount.period - 1].id);
    toast.error("Renseignez la prime nette de chaque tarif.");
    return;
  }
  const parsed = tarifUsageSchema.safeParse(tarifRequest(payload));
  if (!parsed.success) {
    const issue = parsed.error.issues[0];
    if (issue?.path[0] === "tarifsCompagnies" && typeof issue.path[1] === "number") {
      const row = rows[issue.path[1]];
      if (row) selectPeriod(payload.periods[row.period - 1].id);
    }
    toast.error(issue?.message ?? "Formulaire incomplet");
    return;
  }
  mutate({ id: editing?.id, value: parsed.data });
}

function newTarifRow(values?: Partial<Omit<TarifRow, "id">>): TarifRow {
  return { id: crypto.randomUUID(), compagnieIds: [], ...values };
}

function newTarifPeriod(rows = [newTarifRow()]): TarifPeriod {
  return { id: crypto.randomUUID(), dateDebut: toDateOnly(new Date())!, rows };
}

function emptyTarifUsage(): TarifForm {
  return { usageId: "", actif: true, periods: [newTarifPeriod()] };
}

function tarifPayload(tarif: ReferenceOption): TarifForm {
  const grouped = new Map<string, { period: TarifPeriod; rowsByAmounts: Map<string, TarifRow> }>();
  for (const rate of tarif.tarifsCompagnies ?? []) {
    const periodKey = JSON.stringify([rate.dateDebut, rate.dateFin ?? null]);
    let entry = grouped.get(periodKey);
    if (!entry) {
      entry = {
        period: { ...newTarifPeriod([]), dateDebut: rate.dateDebut, dateFin: rate.dateFin ?? undefined },
        rowsByAmounts: new Map(),
      };
      grouped.set(periodKey, entry);
    }
    const amountKey = JSON.stringify([rate.primeNette, rate.primeParPlace ?? null]);
    let row = entry.rowsByAmounts.get(amountKey);
    if (!row) {
      row = newTarifRow({ primeNette: rate.primeNette, primeParPlace: rate.primeParPlace ?? undefined });
      entry.rowsByAmounts.set(amountKey, row);
      entry.period.rows.push(row);
    }
    row.compagnieIds.push(rate.compagnieAssuranceId);
  }
  const primeNette = toNumber(tarif.primeNetteInitiale);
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
    sharedRate: primeNette === undefined ? undefined : { primeNette, primeParPlace: toNumber(tarif.primeParPlace) },
    periods: Array.from(grouped.values(), ({ period }) => period),
    actif: tarif.actif !== false,
  };
}

function tarifRequest({ periods, sharedRate, ...payload }: TarifForm): UpsertTarifUsageRequest {
  return {
    ...payload,
    categorieTransportId: payload.categorieTransportId || undefined,
    carburantIds: payload.carburantIds?.length ? payload.carburantIds : undefined,
    sousClasseId: payload.sousClasseId || undefined,
    primeNette: sharedRate?.primeNette,
    primeParPlace: sharedRate?.primeParPlace,
    tarifsCompagnies: datedTariffRows(periods).map(
      ({ compagnieIds, dateDebut, dateFin, primeNette, primeParPlace }) => ({
        compagnieIds, dateDebut, dateFin: dateFin || undefined, primeNette, primeParPlace,
      }),
    ),
  };
}

function showError(error: unknown) {
  toast.error(error instanceof Error ? error.message : "Opération impossible");
}
