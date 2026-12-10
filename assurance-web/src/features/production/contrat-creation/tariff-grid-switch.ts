import type { ContratSummary, GarantieInput, RemorqueInput, VehiculeInput } from "../types";

export function requiresDraftTariffGridPreview(
  draft?: Pick<ContratSummary, "grilleTarifaireId" | "vehicules" | "remorques" | "garanties">,
) {
  return Boolean(draft?.grilleTarifaireId && (
    draft.vehicules?.some(vehicle => vehicle.usageId || vehicle.immatriculation?.trim())
    || draft.remorques?.some(trailer => trailer.usageId || trailer.immatriculation?.trim())
    || draft.garanties?.some(guarantee => guarantee.ligneGrilleTarifaireId || guarantee.formuleGarantiePersonneId)
  ));
}

type FleetPricing = {
  vehicules: VehiculeInput[];
  remorques: RemorqueInput[];
  garanties: GarantieInput[];
};

function values<T extends object>(item: T, fields: readonly (keyof T)[]) {
  return fields.map((field) => item[field] == null || item[field] === "" ? null : String(item[field]));
}

function signature(fleet: FleetPricing) {
  return JSON.stringify({
    vehicules: fleet.vehicules.map((item) => values(item, [
      "vehiculeId", "usageId", "categorieTransportId", "sousClasse", "puissanceFiscale", "cylindree",
      "nombrePlaces", "ptc", "carburant", "crm", "valeurVenale", "valeurNeuf", "valeurGlace",
      "remorque", "dateEffet", "dateEcheance",
    ])),
    remorques: fleet.remorques.map((item) => values(item, [
      "remorqueId", "usageId", "ptc", "crm", "valeurAssuree", "dateEffet", "dateEcheance",
    ])),
    garanties: fleet.garanties.map((item) => values(item, [
      "garantieId", "vehiculeIndex", "remorqueIndex", "clientId", "ligneGrilleTarifaireId",
      "formuleGarantiePersonneId", "modeSelectionne", "sourceValeurSelectionnee", "capital",
      "valeurAssuree", "valeurVenale", "valeurNeuf", "valeurGlace", "taux", "prime",
      "tauxFranchise", "franchiseMinimale", "formule", "montantDeces", "montantInvalidite",
      "montantFraisMedicaux", "montantFraisHospitalisation", "montantFraisFuneraires", "montantFraisChirurgie", "accessoire",
    ])).map((item) => JSON.stringify(item)).sort(),
  });
}

export function hasUnsavedFleetPricing(current: FleetPricing, saved: FleetPricing) {
  return signature(current) !== signature(saved);
}
