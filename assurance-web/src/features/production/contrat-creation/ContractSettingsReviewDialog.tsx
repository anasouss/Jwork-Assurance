import { AlertCircle, Loader2, Save } from "lucide-react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { money } from "../utils/format";
import type { ContratCreationFormState } from "./useContratCreationForm";

export function ContractSettingsReviewDialog({
  review,
}: {
  review: ContratCreationFormState["contractSettingsReview"];
}) {
  const { preview, loading, saving, error } = review;
  const targets = preview ? [
    ...preview.vehicules.map((label, index) => ({ label, index, vehicle: true })),
    ...preview.remorques.map((label, index) => ({ label, index, vehicle: false })),
  ] : [];
  const busy = loading || saving;
  return (
    <Dialog open={review.open} onOpenChange={(open) => {
      if (!open && !busy) review.cancel();
    }}>
      <DialogContent showCloseButton={!busy} className="max-h-[calc(100dvh-2rem)] grid-rows-[auto_minmax(0,1fr)_auto] overflow-hidden p-4 sm:max-w-3xl sm:p-6">
        <DialogHeader className="pr-7 text-left">
          <DialogTitle>Confirmer les modifications du contrat</DialogTitle>
          <DialogDescription>Contrat, garanties et quittance d’assurance</DialogDescription>
        </DialogHeader>
        <div className="min-h-0 min-w-0 space-y-4 overflow-auto overscroll-contain">
          {busy && !preview ? (
            <p className="flex items-center gap-2 text-sm text-muted-foreground" role="status">
              <Loader2 className="size-4 animate-spin" /> Prévisualisation en cours…
            </p>
          ) : null}
          {error ? (
            <Alert variant="destructive" role="alert">
              <AlertCircle className="size-4" />
              <AlertDescription>{error.message}</AlertDescription>
            </Alert>
          ) : null}
          {preview ? (
            <>
              {preview.modifications.length ? (
                <Table className="[&_td]:whitespace-normal [&_td]:[overflow-wrap:anywhere]">
                  <TableHeader>
                    <TableRow><TableHead>Champ</TableHead><TableHead>Avant</TableHead><TableHead>Après</TableHead></TableRow>
                  </TableHeader>
                  <TableBody>
                    {preview.modifications.map(({ champ, avant, apres }) => (
                      <TableRow key={champ}>
                        <TableCell className="font-medium">{champ}</TableCell>
                        <TableCell>{avant ?? "-"}</TableCell>
                        <TableCell>{apres ?? "-"}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              ) : null}
              {preview.avant || preview.apres ? (
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>Assurance (DH)</TableHead>
                      <TableHead className="text-right">Avant</TableHead>
                      <TableHead className="text-right">Après</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    <TableRow>
                      <TableCell>Prime nette</TableCell>
                      <TableCell className="text-right tabular-nums">{money(preview.avant?.primeNette) || "-"}</TableCell>
                      <TableCell className="text-right tabular-nums">{money(preview.apres?.primeNette) || "-"}</TableCell>
                    </TableRow>
                    <TableRow className="font-semibold">
                      <TableCell>Total TTC</TableCell>
                      <TableCell className="text-right tabular-nums">{money(preview.avant?.primeTotale) || "-"}</TableCell>
                      <TableCell className="text-right tabular-nums">{money(preview.apres?.primeTotale) || "-"}</TableCell>
                    </TableRow>
                  </TableBody>
                </Table>
              ) : null}
              {targets.length ? (
                <details className="border-y py-2 text-sm">
                  <summary className="cursor-pointer font-medium">Détail par véhicule et remorque ({targets.length})</summary>
                  <ul className="mt-2 divide-y">
                    {targets.map(({ label, index, vehicle }) => {
                      const total = (quittance: typeof preview.avant) => quittance?.targetSummaries?.find(
                        (item) => (vehicle ? item.vehiculeIndex : item.remorqueIndex) === index
                      )?.primeTotale;
                      return (
                        <li key={`${vehicle}-${index}`} className="flex flex-wrap justify-between gap-2 py-2">
                          <span>{vehicle ? "Véhicule" : "Remorque"} · {label}</span>
                          <span className="tabular-nums">{money(total(preview.avant)) || "-"} → {money(total(preview.apres)) || "-"}</span>
                        </li>
                      );
                    })}
                  </ul>
                </details>
              ) : null}
              {preview.primesManuelles ? <p className="text-sm text-muted-foreground">Les primes saisies manuellement sont conservées.</p> : null}
              {preview.assistanceInchangee ? <p className="text-sm text-muted-foreground">Les dates et les primes des assistances restent inchangées.</p> : null}
              {preview.modifications.some((change) => change.champ === "CRM partagé" && change.apres === "Non") ? (
                <p className="text-sm text-muted-foreground">Chaque véhicule conserve son dernier CRM enregistré. Il peut ensuite être modifié individuellement.</p>
              ) : null}
            </>
          ) : null}
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" disabled={busy} onClick={review.cancel}>Annuler</Button>
          {error && preview ? (
            <Button type="button" disabled={busy} onClick={review.retry}>Actualiser la prévisualisation</Button>
          ) : preview?.confirmationRequise ? (
            <Button type="button" disabled={busy || Boolean(error)} onClick={review.confirm}>
              {saving ? <Loader2 className="size-4 animate-spin" /> : <Save className="size-4" />}
              Appliquer les modifications
            </Button>
          ) : null}
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
