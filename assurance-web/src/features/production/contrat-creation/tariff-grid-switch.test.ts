import { describe, expect, it } from "vitest";
import { hasUnsavedFleetPricing, requiresDraftTariffGridPreview } from "./tariff-grid-switch";
import type { GarantieInput, RemorqueInput, VehiculeInput } from "../types";

function fleet() {
  return {
    vehicules: [{ vehiculeId: "10", typeVehicule: "CAMION", usageId: "3", ptc: "32" }] as VehiculeInput[],
    remorques: [{ remorqueId: "11", usageId: "4", valeurAssuree: 900000 }] as RemorqueInput[],
    garanties: [{ garantieId: "5", vehiculeIndex: 0, ligneGrilleTarifaireId: "21" }] as GarantieInput[],
  };
}

describe("fleet grid switch unsaved changes", () => {
  it("allows an unchanged fleet and normalizes numeric identifiers", () => {
    const saved = fleet();
    const current = fleet();
    current.vehicules[0].vehiculeId = 10;
    expect(hasUnsavedFleetPricing(current, saved)).toBe(false);
  });

  it("detects a changed usage or trailer insured value", () => {
    const current = fleet();
    current.vehicules[0].usageId = "8";
    expect(hasUnsavedFleetPricing(current, fleet())).toBe(true);
    const trailerChange = fleet();
    trailerChange.remorques[0].valeurAssuree = 500000;
    expect(hasUnsavedFleetPricing(trailerChange, fleet())).toBe(true);
  });

  it("preserves pending guarantee choices and person coverage amounts", () => {
    const current = fleet();
    current.garanties[0].montantDeces = 15000;
    expect(hasUnsavedFleetPricing(current, fleet())).toBe(true);
    expect(hasUnsavedFleetPricing({ ...fleet(), garanties: [] }, fleet())).toBe(true);
  });

  it("does not depend on guarantee ordering", () => {
    const saved = fleet();
    saved.garanties.push({ garantieId: "6", remorqueIndex: 0 });
    const current = { ...saved, garanties: [...saved.garanties].reverse() };
    expect(hasUnsavedFleetPricing(current, saved)).toBe(false);
  });
});

describe("fleet grid selection", () => {
  const vehicle = { vehiculeId: "10", typeVehicule: "AUTOMOBILE" };
  const guarantee = { contratGarantieId: "1", garantieId: "5", code: "RC", libelle: "RC" };

  it("allows first selection even if an incomplete target was already saved", () => {
    expect(requiresDraftTariffGridPreview({ vehicules: [vehicle], garanties: [guarantee] })).toBe(false);
  });

  it("does not treat a blank vehicle and an unpriced default guarantee as a priced fleet", () => {
    expect(requiresDraftTariffGridPreview({
      grilleTarifaireId: "21", vehicules: [{ ...vehicle, immatriculation: " " }], garanties: [guarantee],
    })).toBe(false);
  });

  it("requires preview for a real target or grid-linked guarantee on an existing grid", () => {
    expect(requiresDraftTariffGridPreview({
      grilleTarifaireId: "21", vehicules: [{ ...vehicle, usageId: "3" }],
    })).toBe(true);
    expect(requiresDraftTariffGridPreview({
      grilleTarifaireId: "21", garanties: [{ ...guarantee, ligneGrilleTarifaireId: "12" }],
    })).toBe(true);
  });
});
