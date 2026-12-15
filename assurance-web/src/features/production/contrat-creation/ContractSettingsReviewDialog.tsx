import { Fragment, useState } from "react";
import { AlertCircle, ChevronRight, Info, LoaderCircle, RefreshCw, Save } from "lucide-react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Table, TableBody, TableCell, TableFooter, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { cn } from "@/lib/utils";
import type { QuittancePreview } from "../types";
import { moneyAmount } from "../utils/format";
import { changedTariffFields, sameNumber, type TariffGuarantee } from "./guarantee-comparison";
import type { ContratCreationFormState } from "./useContratCreationForm";

const comparisonTable = "table-fixed [&_th:first-child]:w-[42%] [&_td]:whitespace-normal [&_td]:[overflow-wrap:anywhere]";
const amountComparisonTable = cn(comparisonTable, "[&_th:first-child]:w-[32%] sm:[&_th:first-child]:w-[40%]");

function amount(value?: number | null) {
  return value == null ? "–" : moneyAmount(value);
}

function amountDifference(before?: number | null, after?: number | null) {
  return before == null || after == null ? null : (Math.round(after * 100) - Math.round(before * 100)) / 100;
}

function signedAmount(value: number | null) {
  return value != null && value > 0 ? "+" + amount(value) : amount(value);
}

function differenceTone(value: number | null) {
  if (value == null || value === 0) return "text-muted-foreground";
  return value < 0 ? "text-red-700 dark:text-red-300" : "text-foreground";
}

function ComparisonHeader({ label, numeric = false, onlyLabel = false }: { label: string; numeric?: boolean; onlyLabel?: boolean }) {
  return (
    <TableHeader className="bg-emerald-100/70 dark:bg-emerald-950/60 [&_th]:whitespace-normal [&_th]:font-semibold [&_th]:text-foreground">
      <TableRow className="hover:bg-transparent">
        <TableHead scope="col">
          {numeric ? (
            <>
              <span className="sr-only sm:not-sr-only">{label}</span>
              <span className="sm:hidden" aria-hidden="true">Immat.</span>
            </>
          ) : label}
        </TableHead>
        {!onlyLabel && (
          <>
            <TableHead scope="col" className={cn(numeric && "text-right")}>Avant</TableHead>
            <TableHead scope="col" className={cn(numeric && "text-right")}>Après</TableHead>
            {numeric && <TableHead scope="col" className="text-right">Écart</TableHead>}
          </>
        )}
      </TableRow>
    </TableHeader>
  );
}

type TargetComparison = {
  key: string;
  label: string;
  usageCode?: string | null;
  type: string;
  before?: number;
  after?: number;
  difference: number | null;
  rc?: { before?: number; after?: number };
  guaranteeChanges: GuaranteeChange[];
};

type GuaranteeChange = {
  key: string;
  label: string;
  before?: number;
  after?: number;
  fields: string[];
};

function guaranteesByTarget(quittance?: QuittancePreview | null) {
  const targets = new Map<string, Map<string, TariffGuarantee>>();
  for (const guarantee of quittance?.garanties ?? []) {
    const key = guarantee.vehiculeIndex != null ? `vehiculeIndex-${guarantee.vehiculeIndex}`
      : guarantee.remorqueIndex != null ? `remorqueIndex-${guarantee.remorqueIndex}` : null;
    const id = guarantee.garantieId ?? guarantee.code;
    if (!key || !id) continue;
    const group = targets.get(key) ?? new Map<string, TariffGuarantee>();
    group.set(id, guarantee);
    targets.set(key, group);
  }
  return targets;
}

function compareTargetGuarantees(before?: Map<string, TariffGuarantee>, after?: Map<string, TariffGuarantee>) {
  const changes: GuaranteeChange[] = [];
  for (const key of new Set([...(before?.keys() ?? []), ...(after?.keys() ?? [])])) {
    const previous = before?.get(key);
    const proposed = after?.get(key);
    const guarantee = proposed ?? previous;
    if (!guarantee) continue;
    const fields = proposed ? changedTariffFields(previous, proposed) : ["Garantie absente après modification"];
    if (fields.length || !sameNumber(previous?.primeNette, proposed?.primeNette)) {
      changes.push({
        key,
        label: [guarantee.code, guarantee.libelle].filter(Boolean).join(" · ") || "Garantie",
        before: previous?.primeNette,
        after: proposed?.primeNette,
        fields,
      });
    }
  }
  return changes;
}

function rcPremium(guarantees?: Map<string, TariffGuarantee>) {
  return guarantees && [...guarantees.values()].find((guarantee) => guarantee.code?.trim().toUpperCase() === "RC")?.primeNette;
}

function NetPremiumComparison({ before, after }: { before?: number; after?: number }) {
  return (
    <span className="inline-flex flex-wrap items-baseline gap-x-1.5 tabular-nums">
      <span className="text-muted-foreground"><span className="sr-only">Avant : </span>{amount(before)}</span>
      <span aria-hidden="true" className="text-muted-foreground">→</span>
      <span className="font-medium"><span className="sr-only">Après : </span>{amount(after)}</span>
    </span>
  );
}

type QuittanceLine = QuittancePreview["lignes"][number];
const quittanceColumns = [
  ["primeNette", "Prime nette"],
  ["taxe", "Taxes"],
  ["taxeParafiscale", "TPF"],
  ["accessoire", "Accessoires"],
  ["cnpac", "CNPAC"],
  ["primeTotale", "Montant TTC"],
] as const;
const quittanceCategoryLabels: Record<string, string> = {
  AUTOMOBILE: "Automobile",
  CORPOREL: "Corporel",
  ASSISTANCE: "Assistance",
  TOTAL: "Total",
};

function QuittanceComparison({ before, after }: { before?: QuittancePreview | null; after?: QuittancePreview | null }) {
  const rows = new Map<string, { line: QuittanceLine; before?: QuittanceLine; after?: QuittanceLine }>();
  for (const [side, quittance] of [["before", before], ["after", after]] as const) {
    for (const line of quittance?.lignes ?? []) {
      const key = `${line.categorie}-${line.ordre}`;
      rows.set(key, { ...rows.get(key), line, [side]: line });
    }
  }
  if (!rows.size) return null;

  const orderedRows = [...rows.entries()].sort(([, a], [, b]) =>
    Number(a.line.globale) - Number(b.line.globale) || a.line.ordre - b.line.ordre);
  return (
    <details className="group border-t pt-2">
      <summary className="flex cursor-pointer list-none items-center gap-2 rounded-md py-2 text-sm font-medium hover:bg-muted/40 focus-visible:outline focus-visible:outline-ring [&::-webkit-details-marker]:hidden">
        <ChevronRight className="size-4 shrink-0 text-muted-foreground group-open:rotate-90" aria-hidden="true" />
        Détail de la quittance
      </summary>
      <div className="mt-1 rounded-md border" role="region" aria-label="Comparaison des lignes de quittance en dirhams" tabIndex={0}>
        <Table className="min-w-[42rem]">
          <TableHeader className="bg-emerald-100/70 dark:bg-emerald-950/60">
            <TableRow className="hover:bg-transparent">
              <TableHead scope="col" className="font-semibold">Catégorie</TableHead>
              {quittanceColumns.map(([key, label]) => (
                <TableHead key={key} scope="col" className="text-right font-semibold">{label}</TableHead>
              ))}
            </TableRow>
          </TableHeader>
          <TableBody>
            {orderedRows.map(([key, { line, before: beforeLine, after: afterLine }]) => (
                <TableRow key={key} className={cn("align-top", line.globale && "bg-muted/45 font-semibold")}>
                  <th scope="row" className="p-2 text-left font-semibold">{quittanceCategoryLabels[line.categorie] ?? line.categorie}</th>
                  {quittanceColumns.map(([column]) => (
                    <TableCell key={column} className="space-y-0.5 text-right align-top tabular-nums">
                      <div className="text-xs text-muted-foreground">Avant : {amount(beforeLine?.[column])}</div>
                      <div><span className="text-xs text-emerald-800 dark:text-emerald-300">Après :</span> {amount(afterLine?.[column])}</div>
                    </TableCell>
                  ))}
                </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>
    </details>
  );
}

function TargetComparisonTable({
  targets,
  reconciliation,
  showAmounts = true,
}: {
  targets: TargetComparison[];
  reconciliation?: { before: number | null; after: number | null };
  showAmounts?: boolean;
}) {
  const mixedTargets = targets.some((target) => target.type !== targets[0]?.type);
  const [expandedKey, setExpandedKey] = useState<string>();
  return (
    <div className="overflow-hidden rounded-md border">
      <Table className={showAmounts ? amountComparisonTable : undefined}>
        <ComparisonHeader label="Immatriculation" numeric={showAmounts} onlyLabel={!showAmounts} />
        <TableBody>
          {targets.map(({ key, label, usageCode, type, before, after, difference, rc, guaranteeChanges }) => (
            <Fragment key={key}>
            <TableRow>
              <TableCell>
                <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
                  <span className="min-w-0 font-medium">{label}</span>
                  {usageCode && <Badge variant="outline" aria-label={`Usage ${usageCode}`}>{usageCode}</Badge>}
                </div>
                {mixedTargets && <span className="text-xs text-muted-foreground">{type}</span>}
                {rc && (
                  <div className="mt-1 flex flex-wrap items-baseline gap-x-2 gap-y-0.5 text-xs">
                    <span className="text-muted-foreground">RC nette (DH)</span>
                    <NetPremiumComparison before={rc.before} after={rc.after} />
                  </div>
                )}
                {guaranteeChanges.length > 0 && (
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="mt-1 h-auto min-h-7 justify-start whitespace-normal px-1 text-left text-xs"
                    aria-label={`Garanties modifiées (${guaranteeChanges.length}) · ${label}`}
                    aria-expanded={expandedKey === key}
                    onClick={() => setExpandedKey((current) => current === key ? undefined : key)}
                  >
                    <ChevronRight className={cn("size-3.5", expandedKey === key && "rotate-90")} aria-hidden="true" />
                    Garanties modifiées ({guaranteeChanges.length})
                  </Button>
                )}
              </TableCell>
              {showAmounts && (
                <>
                  <TableCell className="text-right tabular-nums text-muted-foreground">{amount(before)}</TableCell>
                  <TableCell className="text-right font-medium tabular-nums">{amount(after)}</TableCell>
                  <TableCell className={cn("text-right font-medium tabular-nums", differenceTone(difference))}>{signedAmount(difference)}</TableCell>
                </>
              )}
            </TableRow>
            {expandedKey === key && guaranteeChanges.length > 0 && (
              <TableRow className="bg-muted/25 hover:bg-muted/25">
                <TableCell colSpan={showAmounts ? 4 : 1} className="whitespace-normal px-3 py-2">
                  <div className="mb-1 text-xs font-medium text-muted-foreground">Primes nettes (DH)</div>
                  <ul className="divide-y text-sm">
                    {guaranteeChanges.map((change) => (
                      <li key={change.key} className="flex flex-wrap justify-between gap-x-4 gap-y-1 py-2">
                        <div className="min-w-0">
                          <span className="font-medium">{change.label}</span>
                          {change.fields.map((field) => <p key={field} className="text-xs text-muted-foreground">{field}</p>)}
                        </div>
                        <NetPremiumComparison before={change.before} after={change.after} />
                      </li>
                    ))}
                  </ul>
                </TableCell>
              </TableRow>
            )}
            </Fragment>
          ))}
        </TableBody>
        {showAmounts && reconciliation && (
          <TableFooter className="bg-muted/45 text-xs text-muted-foreground">
            <TableRow className="hover:bg-transparent">
              <th scope="row" className="p-2 text-left font-medium">Écart avec la quittance</th>
              <TableCell className="text-right tabular-nums">{signedAmount(reconciliation.before)}</TableCell>
              <TableCell className="text-right tabular-nums">{signedAmount(reconciliation.after)}</TableCell>
              <TableCell />
            </TableRow>
          </TableFooter>
        )}
      </Table>
    </div>
  );
}

function detailDifference(total: number | undefined, values: (number | undefined)[]) {
  if (total == null || !values.length || values.some((value) => value == null)) return null;
  const detailInCents = values.reduce<number>((sum, value) => sum + Math.round((value ?? 0) * 100), 0);
  return (Math.round(total * 100) - detailInCents) / 100;
}

export function ContractSettingsReviewDialog({
  review,
  automaticQuittance,
}: {
  review: ContratCreationFormState["contractSettingsReview"];
  automaticQuittance: boolean;
}) {
  const { preview, loading, saving, error } = review;
  const before = preview?.avant;
  const after = preview?.apres;
  const difference = amountDifference(before?.primeTotale, after?.primeTotale);
  const previewTargets = preview?.cibles ?? [
    ...(preview?.vehicules ?? []).map((immatriculation, index) => ({ immatriculation, index, remorque: false, usageCode: null })),
    ...(preview?.remorques ?? []).map((immatriculation, index) => ({ immatriculation, index, remorque: true, usageCode: null })),
  ];
  const beforeGuarantees = guaranteesByTarget(before);
  const afterGuarantees = guaranteesByTarget(after);
  const showGuaranteeAmounts = automaticQuittance && !preview?.primesManuelles;
  const targets: TargetComparison[] = previewTargets.map(({ immatriculation, index, remorque, usageCode }) => {
    const kind = remorque ? "remorqueIndex" : "vehiculeIndex";
    const key = `${kind}-${index}`;
    const total = (quittance?: QuittancePreview | null) => quittance?.targetSummaries?.find(
      (item) => item[kind] === index
    )?.primeTotale;
    const previous = total(before);
    const proposed = total(after);
    const previousGuarantees = beforeGuarantees.get(key);
    const proposedGuarantees = afterGuarantees.get(key);
    const rcBefore = rcPremium(previousGuarantees);
    const rcAfter = rcPremium(proposedGuarantees);
    return {
      key, label: immatriculation, usageCode, type: remorque ? "Remorque" : "Véhicule",
      before: previous, after: proposed, difference: amountDifference(previous, proposed),
      rc: showGuaranteeAmounts && (rcBefore != null || rcAfter != null) ? { before: rcBefore, after: rcAfter } : undefined,
      guaranteeChanges: showGuaranteeAmounts ? compareTargetGuarantees(previousGuarantees, proposedGuarantees) : [],
    };
  });
  const changedTargets = targets.filter((target) => target.difference !== 0 || target.guaranteeChanges.length > 0);
  const unchangedTargets = targets.filter((target) => target.difference === 0 && !target.guaranteeChanges.length);
  const detailBefore = detailDifference(before?.primeTotale, targets.map((target) => target.before));
  const detailAfter = detailDifference(after?.primeTotale, targets.map((target) => target.after));
  const hasDetailDifference = Boolean(detailBefore || detailAfter);
  const targetHeading = !preview?.remorques.length ? "Détail par véhicule"
    : !preview.vehicules.length ? "Détail par remorque" : "Détail par véhicule et remorque";
  const notes = [
    !automaticQuittance && "La quittance manuelle n’est pas modifiée.",
    preview?.primesManuelles && "Les primes saisies manuellement sont conservées.",
    preview?.assistanceInchangee && "Les dates et les primes d’assistance restent inchangées.",
    preview?.modifications.some((change) => change.champ === "CRM partagé" && change.apres === "Non")
      && "Chaque véhicule conserve son dernier CRM enregistré.",
  ].filter(Boolean);
  const busy = loading || saving;

  return (
    <Dialog open={review.open} onOpenChange={(open) => {
      if (!open && !busy) review.cancel();
    }}>
      <DialogContent showCloseButton={!busy} className="max-h-[calc(100dvh-1rem)] grid-rows-[auto_minmax(0,1fr)_auto] gap-0 overflow-hidden p-0 sm:max-h-[90dvh] sm:max-w-4xl">
        <DialogHeader className="border-b px-4 py-4 pr-12 text-left sm:px-6 sm:pr-12">
          <DialogTitle>Confirmer les modifications du contrat</DialogTitle>
          <DialogDescription>Garanties et quittance d’assurance</DialogDescription>
        </DialogHeader>

        <div className="min-h-0 min-w-0 space-y-5 overflow-auto overscroll-contain px-4 py-4 sm:px-6" aria-busy={busy}>
          {loading && (
            <p className="flex items-center gap-2 py-4 text-sm font-medium" role="status">
              <LoaderCircle className="size-5 shrink-0 animate-spin text-emerald-600 motion-reduce:animate-none" aria-hidden="true" />
              Vérification des modifications et calcul des primes…
            </p>
          )}
          {error && !loading && (
            <Alert variant="destructive" role="alert">
              <AlertCircle aria-hidden="true" />
              <AlertTitle>{preview ? "Enregistrement impossible" : "Prévisualisation indisponible"}</AlertTitle>
              <AlertDescription>{error.message}</AlertDescription>
            </Alert>
          )}
          {preview && !loading && !error && (
            <>
              {automaticQuittance && (before || after) && (
                <section aria-labelledby="contract-settings-premium">
                  <h3 id="contract-settings-premium" className="mb-2 text-sm font-semibold">Impact sur la quittance d’assurance (DH)</h3>
                  <dl className="grid grid-cols-1 divide-y overflow-hidden rounded-md border bg-muted/25 text-sm sm:grid-cols-3 sm:divide-x sm:divide-y-0">
                    <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1 px-3 py-2.5 sm:block sm:px-4 sm:py-3">
                      <dt className="text-muted-foreground">Avant TTC</dt>
                      <dd className="text-lg font-semibold tabular-nums sm:mt-1">{amount(before?.primeTotale)}</dd>
                    </div>
                    <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1 bg-emerald-50/60 px-3 py-2.5 sm:block sm:px-4 sm:py-3 dark:bg-emerald-950/25">
                      <dt className="text-emerald-800 dark:text-emerald-300">Après TTC</dt>
                      <dd className="text-lg font-semibold tabular-nums text-emerald-900 sm:mt-1 dark:text-emerald-200">{amount(after?.primeTotale)}</dd>
                    </div>
                    <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1 px-3 py-2.5 sm:block sm:px-4 sm:py-3">
                      <dt className="text-muted-foreground">Écart TTC</dt>
                      <dd className={cn("text-lg font-semibold tabular-nums sm:mt-1", differenceTone(difference))}>{signedAmount(difference)}</dd>
                    </div>
                  </dl>
                  <div className="mt-2 flex flex-wrap items-baseline gap-x-3 gap-y-1 px-1 text-sm">
                    <span className="font-medium">Prime nette</span>
                    <span className="tabular-nums text-muted-foreground"><span className="sr-only">Avant : </span>{amount(before?.primeNette)}</span>
                    <span aria-hidden="true" className="text-muted-foreground">→</span>
                    <span className="font-semibold tabular-nums"><span className="sr-only">Après : </span>{amount(after?.primeNette)}</span>
                  </div>
                </section>
              )}
              {preview.modifications.length > 0 && (
                <section aria-labelledby="contract-settings-changes">
                  <h3 id="contract-settings-changes" className="mb-2 text-sm font-semibold">Modifications du contrat</h3>
                  <div className="overflow-hidden rounded-md border">
                    <Table className={comparisonTable}>
                      <ComparisonHeader label="Champ" />
                      <TableBody>
                        {preview.modifications.map(({ champ, avant, apres }) => (
                          <TableRow key={champ}>
                            <TableCell className="font-medium">{champ}</TableCell>
                            <TableCell className="text-muted-foreground">{avant ?? "–"}</TableCell>
                            <TableCell className="font-medium">{apres ?? "–"}</TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  </div>
                </section>
              )}
              {targets.length > 0 && (
                <section aria-labelledby="contract-settings-targets" className="space-y-2">
                  <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1">
                    <h3 id="contract-settings-targets" className="text-sm font-semibold">{targetHeading} ({targets.length})</h3>
                    {automaticQuittance && <span className="text-xs text-muted-foreground">Montants TTC en DH</span>}
                  </div>
                  <TargetComparisonTable
                    targets={automaticQuittance && changedTargets.length ? changedTargets : targets}
                    reconciliation={hasDetailDifference ? { before: detailBefore, after: detailAfter } : undefined}
                    showAmounts={automaticQuittance}
                  />
                  {automaticQuittance && changedTargets.length > 0 && unchangedTargets.length > 0 && (
                    <details className="group">
                      <summary className="flex cursor-pointer list-none items-center gap-2 rounded-md py-2 text-sm font-medium focus-visible:outline focus-visible:outline-ring [&::-webkit-details-marker]:hidden">
                        <ChevronRight className="size-4 shrink-0 text-muted-foreground group-open:rotate-90" aria-hidden="true" />
                        Total TTC inchangé ({unchangedTargets.length})
                      </summary>
                      <TargetComparisonTable targets={unchangedTargets} />
                    </details>
                  )}
                </section>
              )}
              {notes.length > 0 && (
                <div className="flex items-start gap-2 rounded-md bg-muted/40 px-3 py-2.5 text-sm text-muted-foreground">
                  <Info className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
                  <ul className="space-y-1">{notes.map((note) => <li key={String(note)}>{note}</li>)}</ul>
                </div>
              )}
              {automaticQuittance && <QuittanceComparison before={before} after={after} />}
            </>
          )}
        </div>

        <DialogFooter className="border-t bg-background px-4 py-3 sm:px-6">
          <Button type="button" variant="outline" disabled={busy} onClick={review.cancel}>Annuler</Button>
          {error ? (
            <Button type="button" disabled={busy} onClick={review.retry}>
              <RefreshCw className="size-4" /> Actualiser la prévisualisation
            </Button>
          ) : preview?.confirmationRequise ? (
            <Button type="button" disabled={busy} onClick={review.confirm}>
              {saving ? <LoaderCircle className="size-4 animate-spin motion-reduce:animate-none" /> : <Save className="size-4" />}
              {saving ? "Enregistrement…" : "Appliquer les modifications"}
            </Button>
          ) : null}
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
