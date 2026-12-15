import type { QuittancePreview } from "../types";
import { moneyAmount } from "../utils/format";

export type TariffGuarantee = NonNullable<QuittancePreview["garanties"]>[number];

export function changedTariffFields(before: TariffGuarantee | undefined, after: TariffGuarantee) {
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
    changes.push(`${label} : ${(before == null ? "-" : moneyAmount(before))} → ${(after == null ? "-" : moneyAmount(after))}`);
  }
}

function pushPercentChange(changes: string[], label: string, before?: number, after?: number) {
  if (!sameNumber(before, after)) {
    const formatRate = (value?: number) => value == null ? "-" : `${value.toLocaleString("fr-FR", { maximumFractionDigits: 8 })} %`;
    changes.push(`${label} : ${formatRate(before)} → ${formatRate(after)}`);
  }
}

export function sameNumber(before?: number, after?: number) {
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
