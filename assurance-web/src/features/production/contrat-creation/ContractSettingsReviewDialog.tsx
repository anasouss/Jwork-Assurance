import { AlertCircle, ChevronRight, Info, LoaderCircle, RefreshCw, Save } from "lucide-react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Table, TableBody, TableCell, TableFooter, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { cn } from "@/lib/utils";
import type { QuittancePreview } from "../types";
import { moneyAmount } from "../utils/format";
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

function ComparisonHeader({ label, numeric = false }: { label: string; numeric?: boolean }) {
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
        <TableHead scope="col" className={cn(numeric && "text-right")}>Avant</TableHead>
        <TableHead scope="col" className={cn(numeric && "text-right")}>Après</TableHead>
        {numeric && <TableHead scope="col" className="text-right">Écart</TableHead>}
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
};

function TargetComparisonTable({
  targets,
  reconciliation,
}: {
  targets: TargetComparison[];
  reconciliation?: { before: number | null; after: number | null };
}) {
  const mixedTargets = targets.some((target) => target.type !== targets[0]?.type);
  return (
    <div className="overflow-hidden rounded-md border">
      <Table className={amountComparisonTable}>
        <ComparisonHeader label="Immatriculation" numeric />
        <TableBody>
          {targets.map(({ key, label, usageCode, type, before, after, difference }) => (
            <TableRow key={key}>
              <TableCell>
                <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
                  <span className="min-w-0 font-medium">{label}</span>
                  {usageCode && <Badge variant="outline" aria-label={`Usage ${usageCode}`}>{usageCode}</Badge>}
                </div>
                {mixedTargets && <span className="text-xs text-muted-foreground">{type}</span>}
              </TableCell>
              <TableCell className="text-right tabular-nums text-muted-foreground">{amount(before)}</TableCell>
              <TableCell className="text-right font-medium tabular-nums">{amount(after)}</TableCell>
              <TableCell className={cn("text-right font-medium tabular-nums", differenceTone(difference))}>{signedAmount(difference)}</TableCell>
            </TableRow>
          ))}
        </TableBody>
        {reconciliation && (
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
}: {
  review: ContratCreationFormState["contractSettingsReview"];
}) {
  const { preview, loading, saving, error } = review;
  const before = preview?.avant;
  const after = preview?.apres;
  const difference = amountDifference(before?.primeTotale, after?.primeTotale);
  const previewTargets = preview?.cibles ?? [
    ...(preview?.vehicules ?? []).map((immatriculation, index) => ({ immatriculation, index, remorque: false, usageCode: null })),
    ...(preview?.remorques ?? []).map((immatriculation, index) => ({ immatriculation, index, remorque: true, usageCode: null })),
  ];
  const targets: TargetComparison[] = previewTargets.map(({ immatriculation, index, remorque, usageCode }) => {
    const kind = remorque ? "remorqueIndex" : "vehiculeIndex";
    const total = (quittance?: QuittancePreview | null) => quittance?.targetSummaries?.find(
      (item) => item[kind] === index
    )?.primeTotale;
    const previous = total(before);
    const proposed = total(after);
    return {
      key: `${kind}-${index}`, label: immatriculation, usageCode, type: remorque ? "Remorque" : "Véhicule",
      before: previous, after: proposed, difference: amountDifference(previous, proposed),
    };
  });
  const changedTargets = targets.filter((target) => target.difference !== 0);
  const unchangedTargets = targets.filter((target) => target.difference === 0);
  const detailBefore = detailDifference(before?.primeTotale, targets.map((target) => target.before));
  const detailAfter = detailDifference(after?.primeTotale, targets.map((target) => target.after));
  const hasDetailDifference = Boolean(detailBefore || detailAfter);
  const targetHeading = !preview?.remorques.length ? "Détail par véhicule"
    : !preview.vehicules.length ? "Détail par remorque" : "Détail par véhicule et remorque";
  const notes = [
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
              {(before || after) && (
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
                    <span className="text-xs text-muted-foreground">Montants TTC en DH</span>
                  </div>
                  <TargetComparisonTable
                    targets={changedTargets.length ? changedTargets : targets}
                    reconciliation={hasDetailDifference ? { before: detailBefore, after: detailAfter } : undefined}
                  />
                  {changedTargets.length > 0 && unchangedTargets.length > 0 && (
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
