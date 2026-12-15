import { AlertCircle, ChevronRight, Info, LoaderCircle, RefreshCw, Save } from "lucide-react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { cn } from "@/lib/utils";
import type { QuittancePreview } from "../types";
import { moneyAmount, roundMoney } from "../utils/format";
import type { ContratCreationFormState } from "./useContratCreationForm";

const comparisonTable = "table-fixed [&_th:first-child]:w-[42%] [&_td]:whitespace-normal [&_td]:[overflow-wrap:anywhere]";
const proposedCell = "bg-emerald-50/60 font-medium dark:bg-emerald-950/25";

function amount(value?: number | null) {
  return value == null ? "–" : moneyAmount(value);
}

function ComparisonHeader({ label, numeric = false }: { label: string; numeric?: boolean }) {
  return (
    <TableHeader className="bg-muted/50 [&_th]:whitespace-normal [&_th]:text-muted-foreground">
      <TableRow className="hover:bg-transparent">
        <TableHead scope="col">{label}</TableHead>
        <TableHead scope="col" className={cn(numeric && "text-right")}>Avant</TableHead>
        <TableHead scope="col" className={cn(numeric && "text-right")}>Après</TableHead>
      </TableRow>
    </TableHeader>
  );
}

export function ContractSettingsReviewDialog({
  review,
}: {
  review: ContratCreationFormState["contractSettingsReview"];
}) {
  const { preview, loading, saving, error } = review;
  const before = preview?.avant;
  const after = preview?.apres;
  const difference = before?.primeTotale != null && after?.primeTotale != null
    ? roundMoney(after.primeTotale - before.primeTotale) : null;
  const targets = preview ? [
    ...preview.vehicules.map((label, index) => ({ label, index, kind: "vehiculeIndex" as const })),
    ...preview.remorques.map((label, index) => ({ label, index, kind: "remorqueIndex" as const })),
  ] : [];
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
                      <dt className="text-muted-foreground">Total actuel TTC</dt>
                      <dd className="text-lg font-semibold tabular-nums sm:mt-1">{amount(before?.primeTotale)}</dd>
                    </div>
                    <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1 bg-emerald-50/60 px-3 py-2.5 sm:block sm:px-4 sm:py-3 dark:bg-emerald-950/25">
                      <dt className="text-emerald-800 dark:text-emerald-300">Nouveau total TTC</dt>
                      <dd className="text-lg font-semibold tabular-nums text-emerald-900 sm:mt-1 dark:text-emerald-200">{amount(after?.primeTotale)}</dd>
                    </div>
                    <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1 px-3 py-2.5 sm:block sm:px-4 sm:py-3">
                      <dt className="text-muted-foreground">Écart TTC</dt>
                      <dd className={cn("text-lg font-semibold tabular-nums sm:mt-1",
                        difference != null && difference < 0 && "text-emerald-800 dark:text-emerald-300",
                        difference != null && difference > 0 && "text-amber-800 dark:text-amber-300")}>
                        {difference != null && difference > 0 ? "+" : ""}{amount(difference)}
                      </dd>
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
                            <TableCell className={proposedCell}>{apres ?? "–"}</TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  </div>
                </section>
              )}
              {targets.length > 0 && (
                <details className="group rounded-md border">
                  <summary className="flex cursor-pointer list-none items-center gap-2 rounded-md px-3 py-2.5 text-sm font-medium hover:bg-muted/40 focus-visible:outline focus-visible:outline-ring [&::-webkit-details-marker]:hidden">
                    <ChevronRight className="size-4 shrink-0 text-muted-foreground group-open:rotate-90" aria-hidden="true" />
                    <span>Détail par véhicule et remorque ({targets.length})</span>
                  </summary>
                  <div className="border-t">
                    <Table className={comparisonTable}>
                      <ComparisonHeader label="Total TTC (DH)" numeric />
                      <TableBody>
                        {targets.map(({ label, index, kind }) => {
                          const total = (quittance?: QuittancePreview | null) => quittance?.targetSummaries?.find(
                            (item) => item[kind] === index
                          )?.primeTotale;
                          return (
                            <TableRow key={`${kind}-${index}`}>
                              <TableCell>
                                <span className="block font-medium">{label}</span>
                                <span className="text-xs text-muted-foreground">{kind === "vehiculeIndex" ? "Véhicule" : "Remorque"}</span>
                              </TableCell>
                              <TableCell className="text-right tabular-nums text-muted-foreground">{amount(total(before))}</TableCell>
                              <TableCell className={cn(proposedCell, "text-right tabular-nums")}>{amount(total(after))}</TableCell>
                            </TableRow>
                          );
                        })}
                      </TableBody>
                    </Table>
                  </div>
                </details>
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
