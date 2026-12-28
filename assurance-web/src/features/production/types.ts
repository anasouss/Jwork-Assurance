export type ApiResponse<T> = {
  success: boolean;
  message?: string;
  data: T;
};

export type ReferenceOption = {
  id: string;
  code?: string | null;
  libelle: string;
  description?: string | null;
  actif?: boolean | null;
  compagnieAssuranceId?: string | null;
  compagnieAssuranceLibelle?: string | null;
  tarifsCompagnies?: TarifUsageCompagnie[];
  ajustementApplique?: Pick<TarifUsageAdjustment, "typeCalcul" | "sens" | "valeur" | "dateDebut" | "dateFin"> | null;
  critereSelectionTarif?: "TAUX_PRIME" | "TAUX_FRANCHISE" | null;
  champMoteur?: "CYLINDREE" | "PUISSANCE_FISCALE" | null;
  conducteurPermisRequis?: boolean | null;
  assistanceAutorisee?: boolean | null;
  byCarburant?: boolean | null;
  byPuissanceFiscale?: boolean | null;
  bySousClasse?: boolean | null;
  byPtc?: boolean | null;
  byPrime?: boolean | null;
  byCategorieTransport?: boolean | null;
  fermeUniquement?: boolean | null;
  periodesAutorisees?: import("./coverage-periods").PeriodeCouverture[];
  tauxExtensionRemorque?: number | null;
  [key: string]: unknown;
};

export type UpsertCompagnieAssistanceRequest = {
  codeIntermediaire?: string;
  nom: string;
  nomAbrege?: string;
  email?: string;
  telephone?: string;
  actif?: boolean;
};

export type UpsertProduitAssistanceRequest = {
  compagnieAssistanceId: string;
  categorieClientId?: string;
  libelle: string;
  type?: string;
  prestations?: string;
  usageIds?: string[];
  actif?: boolean;
};

export type UpsertCategorieClientRequest = {
  code: string;
  libelle: string;
  usageIds?: string[];
  groupeUsageAttestationId?: string;
  actif?: boolean;
};

export type UpsertTarifProduitAssistanceRequest = {
  dateDebut: string;
  dateFin?: string;
  ageMin?: number;
  ageMax?: number;
  dureeMois: number;
  montantHt: number;
  montantTtc: number;
  actif?: boolean;
};

export type UpsertCodePromoAssistanceRequest = {
  code: string;
  tauxReduction: number;
  dateDebut: string;
  dateFin?: string;
  actif?: boolean;
};

export type LivraisonAttestation = {
  id: string;
  agenceId?: string | null;
  compagnieAssuranceId: string;
  compagnieAssuranceNom: string;
  source: "COMMANDE" | "RECEPTION_DIRECTE";
  statut: "DEMANDEE" | "REFUSEE" | "RECEPTION_PARTIELLE" | "RECEPTION_COMPLETE" | "VALIDEE";
  dateDemande?: string | null;
  dateReception?: string | null;
  referenceCommande?: string | null;
  referenceBl?: string | null;
  quantiteDemandee: number;
  quantiteRecue: number;
  validee: boolean;
  lignes: LivraisonAttestationLigne[];
  lots: LivraisonAttestationLot[];
};

export type LivraisonAttestationLigne = {
  id: string;
  usageId?: string | null;
  usageCode?: string | null;
  groupeUsageAttestationId: string;
  groupeUsageAttestationCode: string;
  groupeUsageAttestationLibelle: string;
  quantiteDemandee: number;
  quantiteRecue: number;
};

export type LivraisonAttestationLot = {
  id: string;
  groupeUsageAttestationCode: string;
  prefixe: string;
  numeroDebut: string;
  numeroFin: string;
  quantite: number;
  actif: boolean;
};

export type AttestationStockStatus = "DISPONIBLE" | "RESERVEE" | "UTILISEE" | "ANNULEE" | "DESACTIVEE";

export type AttestationNumeroValidation = {
  controleStockActif: boolean;
  validationRequise: boolean;
  disponible: boolean;
  numeroNormalise?: string | null;
  prefixe?: string | null;
  codeUsageStock?: string | null;
  statut?: AttestationStockStatus | null;
  message?: string | null;
  suggestions?: string[];
};

export type AttestationStockDashboard = {
  controleStockActif: boolean;
  summary: {
    total: number;
    disponible: number;
    reservee: number;
    utilisee: number;
    annulee: number;
    desactivee: number;
  };
  stocksParCompagnieUsage: AttestationStockCompanyUsage[];
  seuils: SeuilStockAttestation[];
};

export type AttestationStockCompanyUsage = {
  compagnieAssuranceId: string;
  compagnieAssuranceNom: string;
  groupeUsageAttestationId: string;
  groupeUsageAttestationCode: string;
  groupeUsageAttestationLibelle: string;
  groupeUsageAttestationCouleur?: string | null;
  total: number;
  disponible: number;
  reservee: number;
  utilisee: number;
  annulee: number;
  desactivee: number;
  minimumStock?: number | null;
  stockFaible?: boolean | null;
};

export type AttestationStockItem = {
  id: string;
  compagnieAssuranceId: string;
  compagnieAssuranceNom: string;
  groupeUsageAttestationId: string;
  groupeUsageAttestationCode: string;
  groupeUsageAttestationLibelle: string;
  numero: string;
  serie?: string | null;
  statut: AttestationStockStatus;
  dateUtilisation?: string | null;
  dateAnnulation?: string | null;
  motifAnnulation?: string | null;
  assure?: string | null;
  numeroDossier?: string | null;
  numeroPolice?: string | null;
  dateEffet?: string | null;
  dateReception?: string | null;
  referenceLivraison?: string | null;
};

export type SeuilStockAttestation = {
  id: string;
  compagnieAssuranceId: string;
  compagnieAssuranceNom: string;
  groupeUsageAttestationId: string;
  groupeUsageAttestationCode: string;
  groupeUsageAttestationLibelle: string;
  minimumStock: number;
  stockDisponible: number;
  stockFaible: boolean;
  derniereEvaluation?: string | null;
};

export type UpsertSeuilStockAttestationRequest = {
  compagnieAssuranceId: string;
  groupeUsageAttestationId: string;
  minimumStock: number;
};

export type CreateLivraisonAttestationRequest = {
  compagnieAssuranceId: string;
  source: "COMMANDE" | "RECEPTION_DIRECTE";
  dateDemande?: string;
  dateReception?: string;
  referenceBl?: string;
  commentaireDecision?: string;
  lignes: {
    usageId?: string;
    groupeUsageAttestationId?: string;
    groupeUsageAttestationCode?: string;
    quantiteDemandee?: number;
    numeroDebut?: string;
    numeroFin?: string;
  }[];
};

export type AddLotAttestationRequest = {
  usageId?: string;
  groupeUsageAttestationId?: string;
  groupeUsageAttestationCode?: string;
  quantite?: number;
  numeroDebut: string;
  numeroFin: string;
};

export type AddLotsAttestationRequest = {
  lots: AddLotAttestationRequest[];
};

export type ElementFacturable = {
  id: string;
  contratId: string;
  numeroContrat?: string;
  mouvementContratId?: string | null;
  codeMouvement?: string | null;
  libelleMouvement?: string | null;
  compagnieAssuranceId?: string | null;
  fractionnement?: string | null;
  splitAllowed?: boolean | null;
  expectedSplitCount?: number | null;
  nature: string;
  statut: string;
  referenceSource?: string | null;
  libelle: string;
  dateDebut?: string | null;
  dateFin?: string | null;
  primeNette: number;
  taxe: number;
  taxeParafiscale: number;
  accessoire: number;
  cnpac: number;
  primeTotale: number;
  lignesQuittance?: QuittancePreview["lignes"];
  targetSummaries?: QuittancePreview["targetSummaries"];
};

export type MouvementDisponible = {
  code: string;
  libelle: string;
  categorie?: string | null;
  typeImpact?: string | null;
  modifieGaranties?: boolean | null;
  garantiesEditables?: boolean | null;
  modifieVehicule?: boolean | null;
  modifieRemorque?: boolean | null;
  cnpacSeul?: boolean | null;
  genereQuittance?: boolean | null;
  autoriseAssistance?: boolean | null;
  autoriseCarteVerte?: boolean | null;
  consommeAttestation?: boolean | null;
  clotureContrat?: boolean | null;
  renouvelleContrat?: boolean | null;
};

export type ContratActions = {
  contratId: string;
  renouvelable: boolean;
  avenantsAutorises: boolean;
  carteVerteAutorisee: boolean;
  assistanceAutorisee: boolean;
  mouvementsDisponibles: MouvementDisponible[];
};

export type MouvementContratRequest = {
  codeTypeMouvement: string;
  libelleReleve?: string;
  numeroMouvement?: string;
  dateEffet?: string;
  dateEcheance?: string;
  notes?: string;
};

export type AvenantRequest = {
  codeTypeMouvement: string;
  modeReglement?: "bureau" | "facture";
  libelleReleve?: string;
  saisiePrimeNette?: boolean;
  quittances?: QuittanceInput[];
  numeroMouvement?: string;
  dateEffet?: string;
  dateEcheance?: string;
  notes?: string;
  vehiculeIds?: string[];
  remorqueIds?: string[];
  precisions?: {
    vehiculeId?: string;
    remorqueId?: string;
    immatriculation?: string;
    immatriculationProvisoire?: string;
    numeroAttestation?: string;
  }[];
  attestations?: {
    vehiculeId?: string;
    remorqueId?: string;
    numeroAttestation?: string;
  }[];
  vehicules?: VehiculeInput[];
  remorques?: RemorqueInput[];
  garanties?: GarantieInput[];
  assistances?: {
    assistanceId?: string;
    vehiculeIndex: number;
    enabled?: boolean;
    compagnieAssistanceId?: string;
    produitAssistanceId?: string;
    dateSouscription?: string;
    dateEffet?: string;
    echeanceCode?: string;
    numeroContratOuQuittance?: string;
    typeQuittance?: string;
  }[];
};

export type AvenantDraft = {
  id: string;
  contratId: string;
  codeTypeMouvement: string;
  updatedAt?: string | null;
  request: AvenantRequest;
};

export type AvenantDraftSummary = {
  id: string;
  contratId: string;
  codeTypeMouvement: string;
  libelleTypeMouvement?: string | null;
  dateEffet?: string | null;
  dateEcheance?: string | null;
  updatedAt?: string | null;
};

export type AvenantContext = {
  contrat: ContratSummary;
  mouvementsDisponibles: MouvementDisponible[];
};

export type AvenantMovement = {
  id: string;
  code?: string | null;
  libelle?: string | null;
  categorie?: string | null;
  statut?: string | null;
  numeroMouvement?: string | null;
  dateEffet?: string | null;
  dateEcheance?: string | null;
  primeNette?: number | null;
  taxe?: number | null;
  taxeParafiscale?: number | null;
  accessoire?: number | null;
  cnpac?: number | null;
  primeTotale?: number | null;
};

export type AvenantDetail = {
  contratId: string;
  mouvement: AvenantMovement;
  donneesEnregistrees: AvenantRequest;
  impactFinancier?: QuittancePreview | null;
};

export type Quittance = QuittancePreview & {
  id?: string;
  contratId?: string;
  mouvementContratId?: string | null;
  codeMouvement?: string | null;
  typeImpactMouvement?: string | null;
  elementFacturableId?: string | null;
  numeroQuittance?: string | null;
  categorie?: string | null;
  globale?: boolean | null;
  dateDebut?: string | null;
  dateFin?: string | null;
};

export type TypeContrat = "PARTICULIER" | "CONVENTION" | "FLOTTE";
export type ModeSaisieGaranties = "MANUELLE" | "MANUELLE_AVEC_PRIME_NETTE" | "AUTOMATIQUE_GRILLE";
export type TypeClient = "PERSONNE_PHYSIQUE" | "PERSONNE_MORALE";
export type GenreClient = "HOMME" | "FEMME";
export type RoleClientContrat = "SOUSCRIPTEUR" | "PROPRIETAIRE" | "CONDUCTEUR" | "BENEFICIAIRE";
export type RelationGroupeClient = "TETE_GROUPE" | "FILIALE" | "SOCIETE_LIEE";
export type TypePayeurPrime = "SOUSCRIPTEUR" | "TRESORERIE_GROUPE" | "MEMBRE_GROUPE" | "TIERS_MANDATE";
export type ModeFacturationContrat = "DIRECTE" | "CONSOLIDEE_GROUPE";
export type TypeOrigineCommerciale =
  | "PASSAGE_AGENCE"
  | "COLLABORATEUR"
  | "CLIENT"
  | "PARTENAIRE"
  | "CAMPAGNE"
  | "SITE_WEB"
  | "RESEAUX_SOCIAUX"
  | "AUTRE";

export type OrigineCommerciale = {
  id: string;
  code: string;
  libelle: string;
  type: TypeOrigineCommerciale;
  actif: boolean;
  ordre: number;
};

export type AcquisitionClient = {
  id?: string;
  origineCommercialeId: string;
  origineCode?: string | null;
  origineLibelle?: string | null;
  origineType?: TypeOrigineCommerciale | null;
  recommandeParUtilisateurId?: string | null;
  recommandeParUtilisateurNom?: string | null;
  recommandeParClientId?: string | null;
  recommandeParClientNom?: string | null;
  dateAcquisition?: string | null;
  notes?: string | null;
  saisiParId?: string | null;
  saisiParNom?: string | null;
  modifieParId?: string | null;
  modifieParNom?: string | null;
};

export type AcquisitionOptions = {
  origines: OrigineCommerciale[];
  collaborateurs: { id: string; nom: string; actif: boolean }[];
};

export type ClientInput = {
  clientId?: string;
  sameAsRole?: RoleClientContrat;
  role: RoleClientContrat;
  principalPourRole: boolean;
  groupeClientId?: string;
  relationGroupe?: RelationGroupeClient;
  retirerGroupesActifs?: boolean;
  client: {
    typeClient: TypeClient;
    clientParentId?: string | null;
    genre?: GenreClient;
    prenom?: string;
    nom?: string;
    raisonSociale?: string;
    cin?: string;
    typePieceIdentite?: "CIN" | "PASSEPORT" | "CARTE_RESIDENCE";
    clientEtranger?: boolean;
    paysResidence?: string;
    villeEtrangere?: string;
    cinValidite?: string;
    passport?: string;
    passportValidite?: string;
    carteResidence?: string;
    carteResidenceValidite?: string;
    nationalite?: string;
    rc?: string;
    ice?: string;
    iff?: string;
    patente?: string;
    cnss?: string;
    numeroPermis?: string;
    dateDelivrancePermis?: string;
    dateValiditePermis?: string;
    dateNaissance?: string;
    adresse?: string;
    villeId?: string;
    categorieClientId?: string;
    telephone?: string;
    email?: string;
    conducteurHabituel?: boolean;
    telephones?: { numero: string; principal?: boolean; whatsapp?: boolean }[];
    acquisition?: AcquisitionClient;
  };
};

export type AssistanceVoyagePersonRequest = {
  clientId?: string;
  documentValidite?: string;
  client?: ClientInput["client"];
};

export type AssistanceDraftResponse = {
  contratId: string;
  numeroDossier?: string | null;
  sectionEnregistree: string;
  clientIds: string[];
};

export type CreateAssistanceVoyageRequest = {
  compagnieAssistanceId: string;
  produitAssistanceId: string;
  dateEffet: string;
  dureeMois: number;
  numeroContrat: string;
  codePromo?: string;
  libelleReleve?: string;
  souscripteur: AssistanceVoyagePersonRequest;
  assures: AssistanceVoyagePersonRequest[];
  assureIdentiqueSouscripteur?: boolean;
  typePayeurPrime?: "SOUSCRIPTEUR" | "TIERS_MANDATE";
  payeurPrimeClientId?: string;
  /** @deprecated Compatibility with the original assistance-voyage API. */
  payeurIndex?: number;
};

export type AssistanceVoyageCreationResponse = {
  contratId: string;
  assistanceId: string;
  codeClient?: string | null;
  numeroDossier: string;
  numeroContrat: string;
  dateEffet: string;
  dateEcheance: string;
  primeNette: number;
  primeTotale: number;
  montantReduction: number;
};

export type AssistanceVoyageQuote = {
  dateEcheance: string;
  primeNette: number;
  primeTotale: number;
  montantReduction: number;
  lignes: Array<{
    assureIndex: number;
    age: number;
    tarifId: string;
    primeNette: number;
    primeTotale: number;
    montantReduction: number;
  }>;
};

export type AssistanceAutomobileVehicleRequest = {
  typeVehicule: VehiculeInput["typeVehicule"];
  usageId: string;
  marqueId?: string;
  marqueLibelle?: string;
  carrosserieId?: string;
  carrosserieLibelle?: string;
  categorieTransportId?: string;
  immatriculation: string;
  datePremiereCirculation?: string;
  dateExpirationCarteGrise: string;
  nombrePlaces?: string;
};

export type CreateAssistanceAutomobileRequest = {
  compagnieAssistanceId: string;
  produitAssistanceId: string;
  categorieClientId: string;
  dateSouscription: string;
  dateEffet: string;
  echeanceCode: string;
  dureeMois: number;
  numeroContrat: string;
  codePromo?: string;
  libelleReleve?: string;
  souscripteur: AssistanceVoyagePersonRequest;
  assure?: AssistanceVoyagePersonRequest;
  assureIdentiqueSouscripteur?: boolean;
  typePayeurPrime: "SOUSCRIPTEUR" | "TIERS_MANDATE";
  payeurPrimeClientId?: string;
  vehicule: AssistanceAutomobileVehicleRequest;
};

export type AssistanceAutomobileCreationResponse = AssistanceVoyageCreationResponse;

export type AssistanceAutomobileQuote = {
  tarifId: string;
  dateEcheance: string;
  primeNette: number;
  primeTotale: number;
  montantReduction: number;
};

export type ClientResponse = ClientInput["client"] & {
  id: string;
  agenceId?: string | null;
  clientParentId?: string | null;
  codeClient?: string | null;
  nomAffichage?: string | null;
  ville?: string | null;
  villeSaharienne?: boolean | null;
  categorieClientCode?: string | null;
  categorieClientLibelle?: string | null;
  actif?: boolean | null;
  telephones?: { id?: string; numero: string; principal?: boolean; whatsapp?: boolean }[];
  groupe?: {
    id: string;
    code: string;
    libelle: string;
    typeRelation: RelationGroupeClient;
    clientTresorerieId?: string | null;
    clientTresorerieNom?: string | null;
    facturationConsolideeDefaut?: boolean | null;
  } | null;
};

export type GroupeClient = {
  id: string;
  code: string;
  libelle: string;
  clientTeteId?: string | null;
  clientTeteNom?: string | null;
  clientTresorerieId?: string | null;
  clientTresorerieNom?: string | null;
  facturationConsolideeDefaut: boolean;
  actif: boolean;
  membres: {
    membershipId: string;
    clientId: string;
    clientCode?: string | null;
    clientNom: string;
    typeRelation: RelationGroupeClient;
    dateDebut?: string | null;
    dateFin?: string | null;
    principal: boolean;
  }[];
};

export type ClientPage = {
  items: ClientResponse[];
  page: {
    number: number;
    size: number;
    totalPages: number;
    totalElements: number;
    first: boolean;
    last: boolean;
  };
};

export type PageMetadata = {
  number: number;
  size: number;
  totalPages: number;
  totalElements: number;
  first: boolean;
  last: boolean;
};

export type PagedResponse<T> = {
  items: T[];
  page: PageMetadata;
};

export type ProductionRegisterRow = {
  mouvementId: string;
  contratId: string;
  numeroDossier?: string | null;
  numeroPolice?: string | null;
  numeroMouvement?: string | null;
  mouvementCode?: string | null;
  mouvementLibelle: string;
  categorie: "AFFAIRE_NOUVELLE" | "AVENANT" | "RENOUVELLEMENT" | "DOCUMENT" | "SERVICE";
  statut: "VALIDE" | "ANNULE";
  typeContrat: TypeContrat;
  dateEffet?: string | null;
  dateValidation?: string | null;
  souscripteur?: string | null;
  assure?: string | null;
  branche?: string | null;
  compagnie?: string | null;
  primeNette: number;
  taxesEtFrais: number;
  primeTotale: number;
  assistanceTtc: number;
};

export type ProductionRegisterResponse = {
  items: ProductionRegisterRow[];
  page: PageMetadata;
  totaux: {
    mouvements: number;
    annules: number;
    affairesNouvelles: number;
    avenants: number;
    renouvellements: number;
    primeNette: number;
    taxesEtFrais: number;
    primeTotale: number;
    assistanceTtc: number;
  };
};

export type ClientCrm = {
  client: ClientResponse;
  acquisition?: AcquisitionClient | null;
  groupes: GroupeClient[];
  contrats: {
    id: string;
    numeroDossier?: string | null;
    numeroPolice?: string | null;
    typeContrat?: string | null;
    statut?: string | null;
    brancheAssuranceId?: string | null;
    brancheAssuranceCode?: string | null;
    brancheAssuranceLibelle?: string | null;
    dateSouscription?: string | null;
    dateEffet?: string | null;
    dateEcheance?: string | null;
    compagnie?: string | null;
    assureNom?: string | null;
    roleClient?: string | null;
    typePayeurPrime?: string | null;
    payeurPrimeNom?: string | null;
    modeFacturation?: string | null;
    primeTotale: number;
    mouvements: {
      id: string;
      numeroMouvement?: string | null;
      code?: string | null;
      libelle?: string | null;
      categorie?: string | null;
      statut?: string | null;
      dateEffet?: string | null;
      dateEcheance?: string | null;
      primeTotale: number;
    }[];
  }[];
  totalQuittances: number;
  totalImpayes: number;
};

export type ClientPaymentCondition = {
  id: string;
  payeurType: "CLIENT" | "GROUPE";
  payeurId: string;
  delaiJours: 30 | 60 | 90 | 120 | 180;
  typeJustification: "POLITIQUE_AGENCE" | "ACCORD_CONTRACTUEL" | "DEROGATION_SECTORIELLE";
  dateDebut: string;
  dateFin?: string | null;
  statut: "ACTIVE" | "EXPIREE" | "A_VENIR";
  justificatifPresent: boolean;
  nomFichier?: string | null;
  commentaire?: string | null;
  createdAt: string;
};

export type VehiculeInput = {
  vehiculeId?: string | number;
  typeVehicule: "AUTOMOBILE" | "CAMION" | "MOTO" | "BUS" | "TRACTEUR" | "AUTRE";
  usageId?: string;
  marqueId?: string;
  marqueLibelle?: string;
  carrosserieId?: string;
  carrosserieLibelle?: string;
  categorieTransportId?: string;
  immatriculation?: string;
  immatriculationProvisoire?: string;
  carburant?: string;
  puissanceFiscale?: string;
  cylindree?: string;
  nombrePlaces?: string;
  sousClasse?: string;
  ptc?: string;
  datePremiereCirculation?: string;
  dateExpirationCarteGrise?: string;
  dateEffet?: string;
  dateEcheance?: string;
  crm?: string;
  numeroAttestation?: string;
  numeroAttestationInitiale?: string;
  coefficientProrata?: number;
  remorque?: boolean;
  numeroRemorque?: string;
  marqueRemorqueId?: string;
  marqueRemorqueLibelle?: string;
  valeurVenale?: number;
  valeurNeuf?: number;
  valeurGlace?: number;
  organismeCredit?: boolean;
  nomOrganismeCredit?: string;
  montantCredit?: number;
  dateFinCredit?: string;
};

export type VehiculeResponse = VehiculeInput & {
  vehiculeId?: string | number;
  usageCode?: string | null;
  usageLibelle?: string | null;
  groupeUsageAttestationCode?: string | null;
  consommeAttestation?: boolean | null;
  marque?: string | null;
  marqueRemorque?: string | null;
  carrosserie?: string | null;
  categorieTransportCode?: string | null;
  categorieTransportLibelle?: string | null;
};

export type VehicleImportPreview = {
  importGarantiesActive?: boolean;
  totalLignes: number;
  lignesValides: number;
  lignesEnErreur: number;
  lignes: VehicleImportPreviewRow[];
  totalLignesGaranties: number;
  lignesGarantiesValides: number;
  lignesGarantiesEnErreur: number;
  garanties: GarantieInput[];
  lignesGaranties: VehicleGuaranteeImportPreviewRow[];
};

export type VehicleImportPreviewRow = {
  numeroLigne: number;
  immatriculation: string;
  numeroAttestation?: string;
  usage: string;
  marque: string;
  vehicule?: VehiculeInput | null;
  erreurs: string[];
  avertissements: string[];
};

export type VehicleGuaranteeImportPreviewRow = {
  numeroLigne: number;
  immatriculation: string;
  nombreGaranties: number;
  codesGaranties: string[];
  erreurs: string[];
  avertissements: string[];
};

export type RemorqueInput = {
  remorqueId?: string | number;
  usageId?: string;
  marqueId?: string;
  marqueLibelle?: string;
  immatriculation?: string;
  ptc?: string;
  dateMiseEnCirculation?: string;
  dateEffet?: string;
  dateEcheance?: string;
  crm?: string;
  numeroAttestation?: string;
  numeroAttestationInitiale?: string;
  coefficientProrata?: number;
  valeurAssuree?: number;
};

export type GarantieInput = {
  garantieId: string;
  ligneGrilleTarifaireId?: string;
  clientId?: string;
  vehiculeIndex?: number;
  remorqueIndex?: number;
  modeSelectionne?: string;
  sourceValeurSelectionnee?: string;
  formuleGarantiePersonneId?: string;
  valeurVenale?: number;
  valeurNeuf?: number;
  valeurGlace?: number;
  valeurAssuree?: number;
  formule?: string;
  montantDeces?: number;
  montantInvalidite?: number;
  montantFraisMedicaux?: number;
  montantFraisHospitalisation?: number;
  montantFraisFuneraires?: number;
  montantFraisChirurgie?: number;
  accessoire?: number;
  capital?: number;
  taux?: number;
  prime?: number;
  tauxFranchise?: number;
  franchiseMinimale?: number;
};

export type QuittanceInput = {
  categorie: "AUTOMOBILE" | "CORPOREL" | "EVCAT" | "ASSISTANCE" | "TOTAL";
  ordre?: number;
  globale?: boolean;
  primeNette?: number;
  taxe?: number;
  taxeParafiscale?: number;
  accessoire?: number;
  cnpac?: number;
  primeTotale?: number;
};

export type AssistanceDraft = {
  assistanceId?: string;
  enabled: boolean;
  modified?: boolean;
  compagnieAssistanceId?: string;
  produitAssistanceId?: string;
  dateEffet?: string;
  dateSouscription?: string;
  echeanceCode?: string;
  dateEcheance?: string;
  numeroContratOuQuittance?: string;
  libelleReleve?: string;
};

export type AssistanceInput = Omit<AssistanceDraft, "assistanceId" | "modified" | "dateEcheance"> & {
  vehiculeIndex: number;
  typeQuittance?: string;
};

export type AssistanceContrat = {
  brancheAssuranceId?: string | null;
  brancheAssuranceCode?: string | null;
  brancheAssuranceLibelle?: string | null;
  typeAssistance?: string | null;
  id: string;
  contratId: string;
  assistanceOrigineId?: string | null;
  mouvementContratId?: string | null;
  vehiculeId?: string | null;
  vehiculeImmatriculation?: string | null;
  compagnieAssistanceId?: string | null;
  compagnieAssistanceLibelle?: string | null;
  produitAssistanceId?: string | null;
  tarifProduitAssistanceId?: string | null;
  produit?: string | null;
  libelleReleve?: string | null;
  dateSouscription?: string | null;
  dateEffet?: string | null;
  dateEcheance?: string | null;
  echeanceCode?: string | null;
  numeroContratOuQuittance?: string | null;
  duree?: number | null;
  unite?: string | null;
  codePromo?: string | null;
  montantReduction?: number | null;
  trimestres?: number | null;
  prorataRatio?: number | null;
  primeNette?: number | null;
  primeTotale?: number | null;
  elementFacturableId?: string | null;
  lignesTarification?: Array<{
    assureId: string;
    assureNom: string;
    age: number;
    dureeTarifMois: number;
    ageMin?: number | null;
    ageMax?: number | null;
    primeNette: number;
    primeTotale: number;
    montantReduction: number;
  }>;
};

export type AssistanceContratContext = {
  contratId: string;
  numeroDossier?: string | null;
  numeroPolice?: string | null;
  typeContrat: TypeContrat;
  dateEffet?: string | null;
  dateEcheance?: string | null;
  echeanceCode?: string | null;
  mouvementContratId?: string | null;
  mouvementCode?: string | null;
  mouvementLibelle?: string | null;
  categorieClientId?: string | null;
  vehiculesEligibles: {
    id: string;
    immatriculation?: string | null;
    usageId?: string | null;
    usageCode?: string | null;
    usageLibelle?: string | null;
    dateEffet?: string | null;
    dateEcheance?: string | null;
  }[];
  assistances: AssistanceContrat[];
  compagnies: {
    id: string;
    code?: string | null;
    libelle: string;
  }[];
  produits: {
    id: string;
    libelle: string;
    type?: string | null;
    compagnieAssistanceId?: string | null;
    categorieClientId?: string | null;
    usageIds?: string[];
    prestations?: string | null;
    tarifProduitAssistanceId?: string | null;
    dateDebutTarif?: string | null;
    dateFinTarif?: string | null;
    montantHt?: number | null;
    montantTtc?: number | null;
    tarifs?: Array<{
      id: string;
      dateDebut: string;
      dateFin?: string | null;
      montantHt: number;
      montantTtc: number;
    }>;
  }[];
};

export type UpsertAssistanceContratRequest = {
  mouvementContratId?: string | null;
  vehiculeId: string;
  compagnieAssistanceId: string;
  produitAssistanceId: string;
  dateSouscription?: string;
  dateEffet?: string;
  echeanceCode?: string;
  numeroContratOuQuittance?: string;
  typeQuittance?: string;
  libelleReleve?: string;
};

export type CarteVerte = {
  id: string;
  contratId: string;
  mouvementContratId?: string | null;
  vehiculeId?: string | null;
  vehiculeImmatriculation?: string | null;
  numero?: string | null;
  dateEffet?: string | null;
  dateEcheance?: string | null;
  numeroPoliceContrat?: string | null;
  numeroDossier?: string | null;
  montant?: number | null;
  elementFacturableId?: string | null;
};

export type CarteVerteContext = {
  contratId: string;
  numeroDossier?: string | null;
  numeroPolice?: string | null;
  typeContrat: TypeContrat;
  dateEffet?: string | null;
  dateEcheance?: string | null;
  mouvementContratId?: string | null;
  mouvementCode?: string | null;
  mouvementLibelle?: string | null;
  prefixeCarteVerte?: string | null;
  montant?: number | null;
  vehiculesEligibles: {
    id: string;
    immatriculation?: string | null;
    usageCode?: string | null;
    usageLibelle?: string | null;
    dateEffet?: string | null;
    dateEcheance?: string | null;
  }[];
  cartesVertes: CarteVerte[];
};

export type UpsertCarteVerteRequest = {
  mouvementContratId?: string | null;
  vehiculeId: string;
  numero: string;
  dateEffet?: string;
};

export type CreateContratRequest = {
  compagnieAssuranceId?: string;
  conventionId?: string;
  usageId?: string;
  grilleTarifaireId?: string;
  typeContrat: TypeContrat;
  numeroContrat?: string;
  numeroDevis?: string;
  numeroPolice?: string;
  numeroAttestation?: string;
  dateEffet?: string;
  dateEcheance?: string;
  echeance?: string;
  typeRenouvellement?: "renouvelable" | "ferme";
  modeTermeRenouvellement?: "CABINET" | "COMPAGNIE";
  periodicite?: string;
  modeReglement?: string;
  numeroBonCommande?: string;
  montantBulletin?: number;
  typePayeurPrime?: TypePayeurPrime;
  payeurPrimeClientId?: string;
  groupeFacturationId?: string;
  modeFacturation?: ModeFacturationContrat;
  fractionnement?: "ANNUEL" | "SEMESTRIEL" | "TRIMESTRIEL" | "MENSUEL";
  tauxRc?: number;
  reductionSaharienne?: boolean;
  justificatifSahara?: string;
  modeSaisieGaranties?: ModeSaisieGaranties;
  saisiePrimeNette?: boolean;
  nombreVehicules?: number;
  nombreRemorques?: number;
  prospection?: boolean;
  assistance?: boolean;
  crmPartage?: boolean;
  crmPartageValeur?: string;
  libelleReleve?: string;
  clients: ClientInput[];
  vehicules: VehiculeInput[];
  remorques: RemorqueInput[];
  garanties: GarantieInput[];
  assistances?: AssistanceInput[];
  quittances?: QuittanceInput[];
};

export type QuittancePreview = {
  typeImpactMouvement?: string | null;
  requiresConventionPayment?: boolean;
  contratId?: string | null;
  mouvementContratId?: string | null;
  numeroMouvement?: string | null;
  numeroContrat?: string;
  type?: string;
  primeNette: number;
  taxe: number;
  taxeParafiscale: number;
  accessoire: number;
  cnpac: number;
  primeTotale: number;
  lignes: {
    categorie: string;
    ordre: number;
    globale: boolean;
    primeNette: number;
    taxe: number;
    taxeParafiscale: number;
    accessoire: number;
    cnpac: number;
    primeTotale: number;
  }[];
  garanties?: {
    garantieId?: string;
    code?: string;
    libelle?: string;
    typeGarantie?: string;
    vehiculeIndex?: number;
    remorqueIndex?: number;
    ligneGrilleTarifaireId?: string;
    modeSelectionne?: string;
    sourceValeurSelectionnee?: string;
    formuleGarantiePersonneId?: string;
    formule?: string;
    montantDeces?: number;
    montantInvalidite?: number;
    montantFraisMedicaux?: number;
    montantFraisHospitalisation?: number;
    montantFraisFuneraires?: number;
    montantFraisChirurgie?: number;
    accessoire?: number;
    capital?: number;
    valeurVenale?: number;
    valeurNeuf?: number;
    valeurGlace?: number;
    taux?: number;
    primeAnnuelle?: number;
    primeNette?: number;
    tauxFranchise?: number;
    franchiseMinimale?: number;
  }[];
  assistances?: AssistanceContrat[];
  targetSummaries?: {
    kind?: string;
    vehiculeIndex?: number;
    remorqueIndex?: number;
    primeNette?: number;
    primeNetteHorsEvcat?: number;
    automobilePrimeNette?: number;
    corporelPrimeNette?: number;
    evcatPrimeNette?: number;
    taxe?: number;
    taxeParafiscale?: number;
    accessoire?: number;
    cnpac?: number;
    primeTotale?: number;
  }[];
};

export type DraftContractSettingsPreview = {
  empreinte: string;
  confirmationRequise: boolean;
  modifications: { champ: string; avant: string | null; apres: string | null }[];
  avant?: QuittancePreview | null;
  apres?: QuittancePreview | null;
  vehicules: string[];
  remorques: string[];
  cibles?: { index: number; remorque: boolean; immatriculation: string; usageCode?: string | null }[];
  primesManuelles: boolean;
  assistanceInchangee: boolean;
};

export type DraftTariffRecalculation = {
  contratId: string;
  grilleActuelleId?: string | null;
  grilleActuelle?: string | null;
  grilleCibleId?: string;
  grilleCible?: string;
  changementGrille?: boolean;
  empreinte?: string;
  applicable: boolean;
  recalculNecessaire: boolean;
  nombreGarantiesModifiees: number;
  blocages: string[];
  blocagesGroupes?: {
    garantieId: string | null;
    garantie: string;
    usageId?: string | null;
    usage?: string | null;
    message: string;
    cibles: string[];
  }[];
  avant?: QuittancePreview | null;
  apres?: QuittancePreview | null;
};

export type EcheanceAutomobileRow = {
  contratId: string;
  dossier?: string | null;
  client?: string | null;
  codeClient?: string | null;
  police?: string | null;
  marque?: string | null;
  matricule?: string | null;
  dateEcheance?: string | null;
  typeContrat: TypeContrat;
  typeContratLabel?: string | null;
  compagnieId?: string | null;
  compagnie?: string | null;
  telephone?: string | null;
  observation?: string | null;
  observationNiveau?: "AUCUNE" | "AVERTISSEMENT" | "BLOQUANT" | null;
  preTermeDraftId?: string | null;
  renouvellementTermeCompagnieEligible: boolean;
};

export type EcheanceAutomobileResponse = {
  dateDu: string;
  dateAu: string;
  compagnieId?: string | null;
  typeContrat?: TypeContrat | null;
  search?: string | null;
  summary: {
    contratCount: number;
    compagnieCount: number;
  };
  page: {
    number: number;
    size: number;
    totalElements: number;
    totalPages: number;
    first: boolean;
    last: boolean;
  };
  rows: EcheanceAutomobileRow[];
};

export type EcheanceAssistanceRow = {
  assistanceId: string;
  contratId: string;
  dossier?: string | null;
  client?: string | null;
  codeClient?: string | null;
  numeroContrat?: string | null;
  typeAssistance?: string | null;
  produit?: string | null;
  compagnieId?: string | null;
  compagnie?: string | null;
  immatriculation?: string | null;
  dateEffet?: string | null;
  dateEcheance?: string | null;
  telephone?: string | null;
  observation?: string | null;
  observationNiveau?: "AUCUNE" | "AVERTISSEMENT" | "BLOQUANT" | null;
  assistanceLiee: boolean;
  typeContrat: TypeContrat;
  preTermeDraftId?: string | null;
};

export type EcheanceAssistanceResponse = {
  dateDu: string;
  dateAu: string;
  compagnieId?: string | null;
  produitId?: string | null;
  typeAssistance?: string | null;
  search?: string | null;
  summary: {
    contratCount: number;
    compagnieCount: number;
  };
  page: {
    number: number;
    size: number;
    totalElements: number;
    totalPages: number;
    first: boolean;
    last: boolean;
  };
  rows: EcheanceAssistanceRow[];
};

export type UpsertGrilleTarifaireRequest = {
  compagnieAssuranceId: string;
  libelle: string;
  description?: string;
  actif?: boolean;
};

export type GrilleTarifaireCatalogueReference = {
  id: string;
  code?: string | null;
  libelle: string;
};

export type GrilleTarifaireCatalogueItem = {
  commune: boolean;
  id: string;
  libelle: string;
  description?: string | null;
  actif: boolean;
  compagnieAssuranceId: string;
  compagnieAssuranceCode?: string | null;
  compagnieAssuranceLibelle: string;
  conventions: GrilleTarifaireCatalogueReference[];
  usages: GrilleTarifaireCatalogueReference[];
  nombreLignes: number;
  nombreFormulesPersonne: number;
  updatedAt: string;
};

export type UpsertLigneGrilleTarifaireRequest = {
  id?: string;
  garantieId: string;
  usageId?: string;
  categorieTransportId?: string;
  puissanceFiscaleMin?: number;
  puissanceFiscaleMax?: number;
  nombrePlacesMin?: number;
  nombrePlacesMax?: number;
  ptcMin?: number;
  ptcMax?: number;
  sousClasseId?: string;
  carburant?: string;
  modeTarification?: string;
  libelleOption?: string;
  prime?: number;
  capital?: number;
  taux?: number;
  tauxFranchise?: number;
  franchiseMinimale?: number;
  ordreAffichage?: number;
  actif?: boolean;
};

export type UpsertFormuleGarantiePersonneRequest = {
  id?: string;
  garantieId: string;
  usageId?: string;
  formule?: string;
  montantDeces?: number;
  montantInvalidite?: number;
  montantFraisMedicaux?: number;
  montantFraisHospitalisation?: number;
  montantFraisFuneraires?: number;
  montantFraisChirurgie?: number;
  primeNette?: number;
  accessoire?: number;
  ordreAffichage?: number;
  actif?: boolean;
};

export type UpsertGrilleUsageConfigurationRequest = {
  lignes?: UpsertLigneGrilleTarifaireRequest[];
  formulesPersonne?: UpsertFormuleGarantiePersonneRequest[];
};

export type UpsertUsageRequest = {
  code: string;
  libelle: string;
  criteria?: string;
  fermeUniquement?: boolean;
  periodesAutorisees?: import("./coverage-periods").PeriodeCouverture[];
  groupeUsageAttestationId?: string;
  consommeAttestation?: boolean;
  byCarburant?: boolean;
  byPuissanceFiscale?: boolean;
  bySousClasse?: boolean;
  byPtc?: boolean;
  byPrime?: boolean;
  byCategorieTransport?: boolean;
  garantiesPersonne?: boolean;
  tauxExtensionRemorque?: number;
  actif?: boolean;
};

export type UpsertGroupeUsageAttestationRequest = {
  code: string;
  libelle: string;
  couleur?: string;
  compagnieRestrictionIds?: string[];
  visibleStock?: boolean;
  actif?: boolean;
};

export type UpsertGroupeExclusionGarantieRequest = {
  code: string;
  libelle: string;
  typeGarantie?: string;
  actif?: boolean;
};

export type TarifUsageCompagnie = {
  compagnieAssuranceId: string;
  compagnieAssuranceNom: string;
  dateDebut: string;
  dateFin?: string | null;
  primeNette: number;
  primeParPlace?: number | null;
};

export type UpsertTarifUsageCompagnie = {
  compagnieIds: string[];
  dateDebut: string;
  dateFin?: string;
  primeNette?: number;
  primeParPlace?: number;
};

export type UpsertTarifUsageRequest = {
  usageId: string;
  categorieTransportId?: string;
  puissanceFiscaleMin?: number;
  puissanceFiscaleMax?: number;
  nombrePlacesMin?: number;
  nombrePlacesMax?: number;
  ptcMin?: number;
  ptcMax?: number;
  sousClasseId?: string;
  carburantIds?: string[];
  primeNette?: number;
  primeParPlace?: number;
  tarifsCompagnies?: UpsertTarifUsageCompagnie[];
  actif?: boolean;
};

export type UpsertGarantieRequest = {
  code: string;
  libelle: string;
  description?: string;
  brancheAssuranceId: string;
  groupeExclusionId?: string;
  typeGarantie?: string;
  obligatoire?: boolean;
  responsabiliteCivile?: boolean;
  defenseRecours?: boolean;
  requiertValeurVenale?: boolean;
  requiertValeurNeuf?: boolean;
  requiertValeurGlace?: boolean;
  avecFranchise?: boolean;
  avecFranchiseMinimale?: boolean;
  avecCapital?: boolean;
  tarificationMultiple?: boolean;
  modesTarificationMultiple?: string[];
  modesAutorises?: string[];
  modeParDefaut?: string;
  critereSelectionTarif?: "TAUX_PRIME" | "TAUX_FRANCHISE";
  sourcesValeurAutorisees?: string[];
  sourceValeurParDefaut?: string;
  garantieReferencePrimeId?: string;
  saisieManuelleAutorisee?: boolean;
  verrouillee?: boolean;
  compagniesSansProrataIds?: string[];
  ordreAffichage?: number;
  actif?: boolean;
};

export type BulkUpdateTarifUsageRequest = {
  tarifIds?: string[];
  usageIds?: string[];
  compagnieIds?: string[];
  typeOperation: "AJUSTEMENT" | "REINITIALISATION";
  typeCalcul?: "POURCENTAGE" | "MONTANT_FIXE";
  sens?: "HAUSSE" | "BAISSE";
  value?: number;
  dateDebut: string;
  dateFin?: string;
  motif?: string;
};

export type TarifUsageAdjustment = {
  id: string;
  compagnieAssuranceId?: string | null;
  compagnieAssuranceNom?: string | null;
  typeOperation: "AJUSTEMENT" | "REINITIALISATION";
  typeCalcul?: "POURCENTAGE" | "MONTANT_FIXE" | null;
  sens?: "HAUSSE" | "BAISSE" | null;
  valeur?: number | null;
  dateDebut: string;
  dateFin?: string | null;
  statutApplication?: "EN_VIGUEUR" | "PROGRAMME" | null;
  motif: string;
  createdByUserId?: string | null;
  createdByName?: string | null;
  createdAt: string;
  nombreTarifs: number;
  lignes: Array<{
    tarifUsageId: string;
    usageCode?: string | null;
    description?: string | null;
    primeNetteInitiale: number | null;
    primeNetteAppliquee: number | null;
  }>;
};

export type TarifUsageAdjustmentPage = {
  items: TarifUsageAdjustment[];
  page: {
    number: number;
    size: number;
    totalPages: number;
    totalElements: number;
    first: boolean;
    last: boolean;
  };
};

export type UpsertCompagnieAssuranceRequest = {
  nom: string;
  nomAbrege?: string;
  codeIntermediaire?: string;
  adresse?: string;
  ville?: string;
  email?: string;
  telephone?: string;
  rc?: string;
  ice?: string;
  prefixeAttestation?: string;
  prefixeCarteVerte?: string;
  prefixeDossier?: string;
  ordreAffichage?: number;
  actif?: boolean;
};

export type UpsertConventionRequest = {
  compagnieAssuranceId: string;
  code: string;
  intitule: string;
  description?: string;
  organismeConventionne?: string;
  adresse?: string;
  villeId?: string;
  dateEffet?: string;
  dateEcheance?: string;
  typeEcheance: "A_ECHEANCE" | "DATE_A_DATE";
  echeance?: string;
  fractionnement?: "MENSUEL" | "TRIMESTRIEL" | "SEMESTRIEL" | "ANNUEL";
  categorieClientId: string;
  grilleTarifaireId: string;
  usageIds: string[];
  actif?: boolean;
};

export type UpsertReferenceRequest = {
  libelle: string;
  actif?: boolean;
};

export type UpsertCodeReferenceRequest = {
  code: string;
  libelle: string;
  actif?: boolean;
};

export type UpsertSousClasseRequest = UpsertCodeReferenceRequest & {
  champMoteur: "CYLINDREE" | "PUISSANCE_FISCALE";
  conducteurPermisRequis?: boolean;
  assistanceAutorisee?: boolean;
};

export type TypePieceJointe = {
  id: string;
  documentOwner?: DocumentOwner;
  documentExpiry?: DocumentExpiry;
  documentValiditySource?: DocumentValiditySource;
  libelle: string;
  naturePieceJointeId?: string | null;
  naturePieceJointeLibelle?: string | null;
  brancheAssuranceId?: string | null;
  brancheAssuranceCode?: string | null;
  brancheAssuranceLibelle?: string | null;
  typeAssistance?: "VOYAGE" | "AUTOMOBILE" | null;
  typeContrat?: TypeContrat | null;
  typeClient?: TypeClient | null;
  typeMouvementId?: string | null;
  typeMouvementCode?: string | null;
  typeMouvementLibelle?: string | null;
  obligatoire?: boolean | null;
  actif?: boolean | null;
  ordreAffichage?: number | null;
  systeme?: boolean | null;
};

export type UpsertTypePieceJointeRequest = {
  libelle: string;
  naturePieceJointeId?: string | null;
  brancheAssuranceId?: string | null;
  typeAssistance?: "VOYAGE" | "AUTOMOBILE" | null;
  typeContrat?: TypeContrat | null;
  typeClient?: TypeClient | null;
  typeMouvementId?: string | null;
  obligatoire?: boolean;
  actif?: boolean;
  ordreAffichage?: number | null;
};

export type DocumentOwner = "CLIENT" | "VEHICULE" | "CONTRAT" | "MOUVEMENT";
export type DocumentExpiry = "NONE" | "OPTIONAL" | "REQUIRED";
export type DocumentValiditySource = "MANUAL" | "CLIENT_CIN" | "CLIENT_PASSPORT" | "CLIENT_PERMIS" | "VEHICULE_CARTE_GRISE";
export type DocumentOwnerOption = {
  id: string;
  libelle: string;
  typeClient?: TypeClient;
  cinValidite?: string | null;
  passportValidite?: string | null;
  dateValiditePermis?: string | null;
  dateExpirationCarteGrise?: string | null;
};

export type PieceJointe = {
  id: string;
  contratId: string | null;
  clientId?: string | null;
  vehiculeId?: string | null;
  ownerName?: string | null;
  naturePieceJointeId?: string | null;
  previousVersionId?: string | null;
  documentOwner?: DocumentOwner;
  expiresOn?: string | null;
  archived?: boolean;
  status?: "VALID" | "EXPIRED" | "ARCHIVED";
  changeReason?: string | null;
  createdBy?: string | null;
  canDelete?: boolean;
  canUnlink?: boolean;
  expectedOwner?: DocumentOwner;
  archivedBy?: string | null;
  archivedAt?: string | null;
  mouvementContratId?: string | null;
  typePieceJointeId?: string | null;
  typePieceJointeLibelle?: string | null;
  obligatoire?: boolean | null;
  nomFichier: string;
  contentType?: string | null;
  tailleOctets?: number | null;
  createdAt?: string | null;
};

export type PiecesJointesContrat = {
  contratId: string;
  numeroDossier?: string | null;
  numeroPolice?: string | null;
  typeContrat: TypeContrat;
  brancheAssuranceCode?: string | null;
  typeAssistance?: string | null;
  typeClient?: TypeClient | null;
  mouvementContratId?: string | null;
  mouvementCode?: string | null;
  mouvementLibelle?: string | null;
  types: TypePieceJointe[];
  pieces: PieceJointe[];
  availableDocuments?: PieceJointe[];
  documentClients?: DocumentOwnerOption[];
  documentVehicles?: DocumentOwnerOption[];
};

export type ContratSummary = {
  id: string;
  numeroContrat?: string | null;
  numeroDevis?: string | null;
  numeroDossier?: string | null;
  numeroPolice?: string | null;
  createdAt?: string | null;
  typeContrat: TypeContrat;
  statut: string;
  agenceId?: string;
  brancheAssuranceId?: string | null;
  brancheAssuranceCode?: string | null;
  brancheAssuranceLibelle?: string | null;
  compagnieAssuranceId?: string;
  compagnieAssuranceNom?: string | null;
  conventionId?: string | null;
  conventionIntitule?: string | null;
  categorieClientId?: string | null;
  categorieClientCode?: string | null;
  categorieClientLibelle?: string | null;
  contratOrigineId?: string | null;
  contratOrigineReference?: string | null;
  renouvele?: boolean;
  modeTermeRenouvellement?: "CABINET" | "COMPAGNIE" | null;
  renouvellementTermeCompagnieEligible?: boolean | null;
  usageId?: string;
  usageCode?: string;
  usageLibelle?: string;
  groupeUsageAttestationCode?: string | null;
  groupeUsageAttestationLibelle?: string | null;
  consommeAttestation?: boolean | null;
  grilleTarifaireId?: string | null;
  grilleTarifaireLibelle?: string | null;
  dateEffet?: string;
  dateEcheance?: string;
  numeroAttestation?: string;
  echeance?: string | null;
  typeRenouvellement?: string | null;
  modePaiement?: string | null;
  modeReglement?: string | null;
  numeroBonCommande?: string | null;
  montantBulletin?: number | null;
  typePayeurPrime?: TypePayeurPrime | null;
  payeurPrimeClientId?: string | null;
  payeurPrimeNom?: string | null;
  groupeFacturationId?: string | null;
  groupeFacturationNom?: string | null;
  modeFacturation?: ModeFacturationContrat | null;
  periodicite?: string | null;
  fractionnement?: string | null;
  tauxRc?: number | null;
  reductionSaharienne?: boolean | null;
  justificatifSahara?: string | null;
  coefficientSahara?: number | null;
  modeSaisieGaranties?: ModeSaisieGaranties | null;
  saisiePrimeNette?: boolean | null;
  nombreVehicules?: number | null;
  nombreRemorques?: number | null;
  brouillon?: boolean | null;
  prospection?: boolean | null;
  assistance?: boolean | null;
  crmPartage?: boolean | null;
  crmPartageValeur?: string | null;
  libelleReleve?: string | null;
  notes?: string | null;
  primeTotale?: number;
  clients?: { clientId: string; nomAffichage: string; role: string; principalPourRole: boolean; client?: ClientResponse }[];
  vehicules?: {
    vehiculeId: string;
    typeVehicule: string;
    usageId?: string | null;
    usageCode?: string | null;
    usageLibelle?: string | null;
    groupeUsageAttestationCode?: string | null;
    consommeAttestation?: boolean | null;
    immatriculation?: string | null;
    numeroAttestation?: string | null;
    remorque?: boolean | null;
    numeroRemorque?: string | null;
    marqueRemorqueId?: string | null;
    marqueRemorque?: string | null;
    marqueId?: string | null;
    marque?: string | null;
    carrosserieId?: string | null;
    carrosserie?: string | null;
    categorieTransportId?: string | null;
    categorieTransportCode?: string | null;
    categorieTransportLibelle?: string | null;
    carburant?: string | null;
    puissanceFiscale?: string | null;
    cylindree?: string | null;
    nombrePlaces?: string | null;
    sousClasse?: string | null;
    ptc?: string | null;
    datePremiereCirculation?: string | null;
    dateExpirationCarteGrise?: string | null;
    dateEffet?: string | null;
    dateEcheance?: string | null;
    crm?: string | null;
    coefficientProrata?: number | null;
    valeurVenale?: number | null;
    valeurNeuf?: number | null;
    valeurGlace?: number | null;
    organismeCredit?: boolean | null;
    nomOrganismeCredit?: string | null;
    montantCredit?: number | null;
    dateFinCredit?: string | null;
  }[];
  remorques?: {
    remorqueId: string;
    usageId?: string | null;
    usageCode?: string | null;
    usageLibelle?: string | null;
    groupeUsageAttestationCode?: string | null;
    consommeAttestation?: boolean | null;
    immatriculation?: string | null;
    numeroAttestation?: string | null;
    marqueId?: string | null;
    marque?: string | null;
    ptc?: string | null;
    dateMiseEnCirculation?: string | null;
    dateEffet?: string | null;
    dateEcheance?: string | null;
    crm?: string | null;
    coefficientProrata?: number | null;
    valeurAssuree?: number | null;
  }[];
  garanties?: {
    contratGarantieId: string;
    garantieId: string;
    code?: string | null;
    libelle: string;
    typeGarantie?: string | null;
    vehiculeId?: string | null;
    remorqueId?: string | null;
    clientId?: string | null;
    ligneGrilleTarifaireId?: string | null;
    modeSelectionne?: string | null;
    sourceValeurSelectionnee?: string | null;
    formuleGarantiePersonneId?: string | null;
    valeurVenale?: number | null;
    valeurNeuf?: number | null;
    valeurGlace?: number | null;
    valeurAssuree?: number | null;
    formule?: string | null;
    montantDeces?: number | null;
    montantInvalidite?: number | null;
    montantFraisMedicaux?: number | null;
    montantFraisHospitalisation?: number | null;
    montantFraisFuneraires?: number | null;
    montantFraisChirurgie?: number | null;
    accessoire?: number | null;
    prime?: number | null;
    capital?: number | null;
    taux?: number | null;
    tauxFranchise?: number | null;
    franchiseMinimale?: number | null;
  }[];
  assistances?: AssistanceContrat[];
  mouvements?: {
    id: string;
    code?: string | null;
    libelle?: string | null;
    categorie?: string | null;
    statut?: string | null;
    numeroMouvement?: string | null;
    dateEffet?: string | null;
    dateEcheance?: string | null;
    autoriseAssistance?: boolean | null;
    autoriseCarteVerte?: boolean | null;
    primeTotale?: number | null;
  }[];
  avenantDrafts?: AvenantDraftSummary[];
  elementsFacturables?: ElementFacturable[];
  targetSummaries?: QuittancePreview["targetSummaries"];
  quittanceGenerale?: QuittancePreview | null;
};

export type ContratListItem = {
  id: string;
  numeroContrat?: string | null;
  numeroDevis?: string | null;
  numeroDossier?: string | null;
  numeroPolice?: string | null;
  createdAt?: string | null;
  typeContrat: TypeContrat;
  statut: string;
  brancheAssuranceId?: string | null;
  brancheAssuranceCode?: string | null;
  brancheAssuranceLibelle?: string | null;
  compagnieAssuranceId?: string | null;
  compagnieCode?: string | null;
  compagnieLibelle?: string | null;
  compagnieAssistanceId?: string | null;
  compagnieAssistanceCode?: string | null;
  compagnieAssistanceLibelle?: string | null;
  produitAssistanceLibelle?: string | null;
  typeAssistance?: string | null;
  assistanceLiee?: boolean | null;
  conventionId?: string | null;
  conventionCode?: string | null;
  conventionLibelle?: string | null;
  contratOrigineId?: string | null;
  contratOrigineNumeroDossier?: string | null;
  renouvele?: boolean | null;
  modeTermeRenouvellement?: "CABINET" | "COMPAGNIE" | null;
  renouvellementTermeCompagnieEligible?: boolean | null;
  dateEffet?: string | null;
  dateEcheance?: string | null;
  typeRenouvellement?: string | null;
  modeSaisieGaranties?: ModeSaisieGaranties | null;
  brouillon?: boolean | null;
  progressionBrouillon?: string | null;
  prospection?: boolean | null;
  premierTypeVehicule?: string | null;
  modificationDirecteAutorisee?: boolean | null;
  motifBlocageModificationDirecte?:
    | "MOUVEMENT_ULTERIEUR"
    | "REGLEMENT_EXISTANT"
    | "DOCUMENT_CLIENT_EMIS"
    | "CONTRAT_RENOUVELE"
    | "CONTRAT_CLOS"
    | null;
  clients?: {
    clientId: string;
    codeClient?: string | null;
    nomAffichage?: string | null;
    role: string;
    principalPourRole: boolean;
  }[];
  mouvements?: NonNullable<ContratSummary["mouvements"]>;
  avenantDrafts?: AvenantDraftSummary[];
};

export type ContratListGroup = {
  key: string;
  contrats: ContratListItem[];
};

export type FinancialHistoryAmounts = {
  primeNette: number;
  taxe: number;
  taxeParafiscale: number;
  accessoire: number;
  cnpac: number;
  primeTotale: number;
};

export type FinancialHistoryRecalculation = {
  contratId: string;
  numeroDossier?: string | null;
  applicable: boolean;
  applique: boolean;
  blocages: string[];
  mouvements: Array<{
    mouvementId: string;
    numeroMouvement?: string | null;
    code: string;
    libelle: string;
    dateEffet: string;
    anciensMontants: FinancialHistoryAmounts;
    nouveauxMontants: FinancialHistoryAmounts;
    modifie: boolean;
  }>;
  ancienTotal: number;
  nouveauTotal: number;
  ecartTotal: number;
};
