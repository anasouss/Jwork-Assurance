import { z } from "zod";

const optionalNumber = z
  .union([z.number(), z.nan(), z.string()])
  .optional()
  .transform((value) => {
    if (value === undefined || value === "" || Number.isNaN(value)) return undefined;
    const parsed = Number(value);
    return Number.isFinite(parsed) ? parsed : undefined;
  });

export const contratSchema = z.object({
  typeContrat: z.enum(["PARTICULIER", "CONVENTION", "FLOTTE"]),
  numeroPolice: z.string().optional(),
  compagnieAssuranceId: z.string().optional(),
  usageId: z.string().optional(),
  grilleTarifaireId: z.string().optional(),
  dateEffet: z.string().optional(),
  dateEcheance: z.string().optional(),
  clients: z.array(z.any()).min(1, "Au moins un client est obligatoire"),
  vehicules: z.array(z.any()),
  remorques: z.array(z.any()),
  garanties: z.array(z.any()),
}).superRefine((value, ctx) => {
  if (!value.numeroPolice?.trim()) {
    ctx.addIssue({ code: "custom", path: ["numeroPolice"], message: "Numéro de police obligatoire" });
  }
});

export const transportCategorySchema = z.object({
  code: z.string().min(2, "Code obligatoire"),
  libelle: z.string().min(2, "Libelle obligatoire"),
  description: z.string().optional(),
  actif: z.boolean().optional(),
});

export const clientCategorySchema = z.object({
  code: z.string().min(2, "Code obligatoire"),
  libelle: z.string().min(2, "Libelle obligatoire"),
  usageIds: z.array(z.string()).optional(),
  groupeUsageAttestationId: z.string().optional(),
  actif: z.boolean().optional(),
});

export const grilleTarifaireSchema = z.object({
  compagnieAssuranceId: z.string().min(1, "Compagnie obligatoire"),
  libelle: z.string().min(2, "Libelle obligatoire"),
  description: z.string().optional(),
});

export const ligneGrilleTarifaireSchema = z.object({
  garantieId: z.string().min(1, "Garantie obligatoire"),
  usageId: z.string().optional(),
  categorieTransportId: z.string().optional(),
  puissanceFiscaleMin: z.number().optional(),
  puissanceFiscaleMax: z.number().optional(),
  nombrePlacesMin: z.number().optional(),
  nombrePlacesMax: z.number().optional(),
  ptcMin: z.number().optional(),
  ptcMax: z.number().optional(),
  sousClasseId: z.string().optional(),
  carburant: z.string().optional(),
  modeTarification: z.string().optional(),
  libelleOption: z.string().optional(),
  prime: z.number().optional(),
  capital: z.number().optional(),
  taux: z.number().optional(),
  tauxFranchise: z.number().optional(),
  franchiseMinimale: z.number().optional(),
  ordreAffichage: z.number().optional(),
});

export const formuleGarantiePersonneSchema = z.object({
  garantieId: z.string().min(1, "Garantie personne obligatoire"),
  usageId: z.string().optional(),
  formule: z.string().optional(),
  montantDeces: z.number().optional(),
  montantInvalidite: z.number().optional(),
  montantFraisMedicaux: z.number().optional(),
  montantFraisHospitalisation: z.number().optional(),
  montantFraisFuneraires: z.number().optional(),
  montantFraisChirurgie: z.number().optional(),
  primeNette: z.number().optional(),
  accessoire: z.number().optional(),
});

export const usageSchema = z.object({
  code: z.string().min(1, "Code obligatoire"),
  libelle: z.string().min(2, "Libelle obligatoire"),
  criteria: z.string().optional(),
  fermeUniquement: z.boolean().optional(),
  periodesAutorisees: z.array(z.enum(["J5", "J10", "M1", "M3", "M6", "M12"])).optional(),
  groupeUsageAttestationId: z.string().optional(),
  consommeAttestation: z.boolean().optional(),
  byCarburant: z.boolean().optional(),
  byPuissanceFiscale: z.boolean().optional(),
  bySousClasse: z.boolean().optional(),
  byPtc: z.boolean().optional(),
  byPrime: z.boolean().optional(),
  byCategorieTransport: z.boolean().optional(),
  garantiesPersonne: z.boolean().optional(),
  tauxExtensionRemorque: z.number().min(0).max(100).optional(),
  actif: z.boolean().optional(),
});

export const usageSettingsSchema = usageSchema.extend({
  modePeriodes: z.enum(["STANDARD", "CUSTOM"]),
}).superRefine((value, context) => {
  if (value.modePeriodes === "CUSTOM" && !value.periodesAutorisees?.length) {
    context.addIssue({
      code: "custom",
      path: ["periodesAutorisees"],
      message: "Sélectionnez au moins une période de couverture.",
    });
  }
}).transform(({ modePeriodes, ...request }) => ({
  ...request,
  periodesAutorisees: modePeriodes === "STANDARD" ? [] : request.periodesAutorisees,
}));

export const groupeUsageAttestationSchema = z.object({
  code: z.string().min(1, "Code obligatoire"),
  libelle: z.string().min(2, "Libelle obligatoire"),
  couleur: z.string().regex(/^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/, "Couleur invalide").optional().or(z.literal("")),
  compagnieRestrictionIds: z.array(z.string()).optional(),
  visibleStock: z.boolean().optional(),
  actif: z.boolean().optional(),
});

export const garantieSchema = z.object({
  code: z.string().min(1, "Code obligatoire"),
  libelle: z.string().min(2, "Libelle obligatoire"),
  description: z.string().optional(),
  brancheAssuranceId: z.string().min(1, "Branche obligatoire"),
  groupeExclusionId: z.string().optional(),
  typeGarantie: z.enum(["VEHICULE", "PERSONNE"]),
  obligatoire: z.boolean().optional(),
  responsabiliteCivile: z.boolean().optional(),
  defenseRecours: z.boolean().optional(),
  requiertValeurVenale: z.boolean().optional(),
  requiertValeurNeuf: z.boolean().optional(),
  requiertValeurGlace: z.boolean().optional(),
  avecFranchise: z.boolean().optional(),
  avecFranchiseMinimale: z.boolean().optional(),
  avecCapital: z.boolean().optional(),
  tarificationMultiple: z.boolean().optional(),
  modesTarificationMultiple: z.array(z.enum(["TAUX", "CAPITAL", "PROTECTION", "PRIME_FIXE"])).optional(),
  modesAutorises: z.array(z.enum(["TAUX", "CAPITAL", "PROTECTION", "PRIME_FIXE"])).min(1, "Au moins un mode est obligatoire"),
  modeParDefaut: z.enum(["TAUX", "CAPITAL", "PROTECTION", "PRIME_FIXE"]),
  critereSelectionTarif: z.enum(["TAUX_PRIME", "TAUX_FRANCHISE"]),
  sourcesValeurAutorisees: z.array(z.enum(["VENALE", "NEUF", "GLACE", "MANUEL"])).optional(),
  sourceValeurParDefaut: z.enum(["AUCUNE", "VENALE", "NEUF", "GLACE", "MANUEL"]),
  garantieReferencePrimeId: z.string().optional(),
  saisieManuelleAutorisee: z.boolean().optional(),
  verrouillee: z.boolean().optional(),
  compagniesSansProrataIds: z.array(z.string()).optional(),
  ordreAffichage: z.number().int().min(0).optional(),
  actif: z.boolean().optional(),
}).superRefine((value, context) => {
  if (!value.modesAutorises.includes(value.modeParDefaut)) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["modeParDefaut"], message: "Le mode par défaut doit être autorisé" });
  }
  if (value.typeGarantie === "PERSONNE" && (value.modeParDefaut !== "PROTECTION" || !value.modesAutorises.includes("PROTECTION"))) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["modeParDefaut"], message: "Une garantie personne doit utiliser le mode PROTECTION" });
  }
  if (value.typeGarantie === "VEHICULE" && (value.modeParDefaut === "PROTECTION" || value.modesAutorises.includes("PROTECTION"))) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["modeParDefaut"], message: "Le mode PROTECTION est réservé aux garanties personne" });
  }
  if (value.responsabiliteCivile && value.defenseRecours) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["responsabiliteCivile"], message: "Une garantie ne peut pas être à la fois RC et défense et recours" });
  }
  if (value.typeGarantie === "PERSONNE" && (value.responsabiliteCivile || value.defenseRecours || value.avecFranchise || value.avecFranchiseMinimale || value.saisieManuelleAutorisee)) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["typeGarantie"], message: "Ces options sont réservées aux garanties véhicule" });
  }
  if (value.avecFranchise && !value.modesAutorises.includes("TAUX")) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["avecFranchise"], message: "Le taux de franchise nécessite le mode TAUX" });
  }
  if (value.avecFranchiseMinimale && !value.avecFranchise) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["avecFranchiseMinimale"], message: "La franchise minimale nécessite un taux de franchise" });
  }
  if (value.saisieManuelleAutorisee && !value.avecCapital) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["saisieManuelleAutorisee"], message: "La saisie manuelle nécessite une valeur assurée" });
  }
  if (value.critereSelectionTarif === "TAUX_FRANCHISE" && (value.typeGarantie !== "VEHICULE" || !value.avecFranchise || !value.modesAutorises.includes("TAUX") || !(value.modesTarificationMultiple ?? []).includes("TAUX"))) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["critereSelectionTarif"], message: "Ce critère nécessite un sélecteur multi-formules tarifé au taux avec franchise" });
  }
  const invalidMultipleMode = (value.modesTarificationMultiple ?? []).find((mode) => !value.modesAutorises.includes(mode));
  if (invalidMultipleMode) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["modesTarificationMultiple"], message: "Les modes multiples doivent faire partie des modes autorisés" });
  }
  if ((value.modesTarificationMultiple ?? []).length > 1) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["modesTarificationMultiple"], message: "Un seul mode multiple est autorisé" });
  }
  if (value.sourceValeurParDefaut !== "AUCUNE" && !(value.sourcesValeurAutorisees ?? []).includes(value.sourceValeurParDefaut)) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["sourceValeurParDefaut"], message: "La source par défaut doit être autorisée" });
  }
  if (value.garantieReferencePrimeId && (value.typeGarantie !== "VEHICULE" || !value.modesAutorises.includes("TAUX") || value.responsabiliteCivile)) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["garantieReferencePrimeId"], message: "Une prime de référence nécessite une garantie véhicule standard tarifée au taux" });
  }
  if (value.garantieReferencePrimeId && (!value.avecCapital || !value.saisieManuelleAutorisee)) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ["garantieReferencePrimeId"], message: "Cette base tarifaire exige la saisie du capital propre à la garantie" });
  }
});

export const groupeExclusionGarantieSchema = z.object({
  code: z.string().min(1, "Code obligatoire"),
  libelle: z.string().min(2, "Libellé obligatoire"),
  typeGarantie: z.enum(["VEHICULE", "PERSONNE"]).optional(),
  actif: z.boolean().optional(),
});

export const tarifUsageSchema = z.object({
  usageId: z.string().min(1, "Usage obligatoire"),
  categorieTransportId: z.string().optional(),
  puissanceFiscaleMin: z.number().optional(),
  puissanceFiscaleMax: z.number().optional(),
  nombrePlacesMin: z.number().optional(),
  nombrePlacesMax: z.number().optional(),
  ptcMin: z.number().optional(),
  ptcMax: z.number().optional(),
  sousClasseId: z.string().optional(),
  carburantIds: z.array(z.string()).optional(),
  primeNette: z.number().nonnegative().optional(),
  primeParPlace: z.number().nonnegative().optional(),
  tarifsCompagnies: z.array(z.object({
    compagnieIds: z.array(z.string()).min(1, "Sélectionnez au moins une compagnie"),
    dateDebut: z.string().min(1, "Date de début obligatoire"),
    dateFin: z.string().optional(),
    primeNette: z.number().nonnegative().optional(),
    primeParPlace: z.number().nonnegative().optional(),
  }).superRefine((rate, context) => {
    if (rate.primeNette == null) {
      context.addIssue({ code: "custom", path: ["primeNette"], message: "Prime nette compagnie obligatoire" });
    }
    if (rate.dateFin && rate.dateFin < rate.dateDebut) {
      context.addIssue({ code: "custom", path: ["dateFin"], message: "La date de fin doit suivre la date de début" });
    }
  })).optional(),
  actif: z.boolean().optional(),
}).superRefine((tarif, context) => {
  if (tarif.primeNette == null && !tarif.tarifsCompagnies?.length) {
    context.addIssue({ code: "custom", message: "Saisissez un tarif pour toutes les compagnies ou pour une compagnie" });
  }
});

export const bulkTarifUsageSchema = z.object({
  tarifIds: z.array(z.string()).optional(),
  usageIds: z.array(z.string()).optional(),
  compagnieIds: z.array(z.string()).optional(),
  typeOperation: z.enum(["AJUSTEMENT", "REINITIALISATION"]),
  typeCalcul: z.enum(["POURCENTAGE", "MONTANT_FIXE"]).optional(),
  sens: z.enum(["HAUSSE", "BAISSE"]).optional(),
  value: z.number().positive("Valeur obligatoire").optional(),
  dateDebut: z.string().min(1, "Date de début obligatoire"),
  dateFin: z.string().optional(),
  motif: z.string().max(500, "Le motif ne peut pas dépasser 500 caractères").optional(),
}).superRefine((value, context) => {
  if (value.typeOperation === "AJUSTEMENT" && (!value.typeCalcul || !value.sens || !value.value)) {
    context.addIssue({ code: "custom", message: "Type, sens et valeur obligatoires" });
  }
  if (value.dateFin && value.dateFin < value.dateDebut) {
    context.addIssue({ code: "custom", path: ["dateFin"], message: "La date de fin doit suivre la date de début" });
  }
});

export const compagnieAssuranceSchema = z.object({
  nom: z.string().min(2, "Nom obligatoire"),
  nomAbrege: z.string().max(80, "Le nom abrégé est limité à 80 caractères").optional(),
  codeIntermediaire: z.string().max(80, "Le code intermédiaire est limité à 80 caractères").optional(),
  adresse: z.string().optional(),
  ville: z.string().optional(),
  email: z.string().optional(),
  telephone: z.string().optional(),
  rc: z.string().optional(),
  ice: z.string().optional(),
  prefixeAttestation: z.string().optional(),
  prefixeCarteVerte: z.string().optional(),
  prefixeDossier: z.string()
    .regex(/^[A-Za-z0-9]{1,10}$/, "Le préfixe dossier doit contenir entre 1 et 10 lettres ou chiffres")
    .optional(),
  ordreAffichage: z.number().int().min(0).optional(),
  actif: z.boolean().optional(),
});

export const referenceSchema = z.object({
  libelle: z.string().min(2, "Libelle obligatoire"),
  actif: z.boolean().optional(),
});

export const codeReferenceSchema = z.object({
  code: z.string().min(1, "Code obligatoire"),
  libelle: z.string().min(1, "Libelle obligatoire"),
  actif: z.boolean().optional(),
});

export function cleanNumber(value: string): number | undefined {
  return optionalNumber.parse(value);
}
