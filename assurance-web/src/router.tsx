import type { ComponentType } from "react";
import { Navigate, createBrowserRouter } from "react-router-dom";

const lazyRoute = (load: () => Promise<{ default: ComponentType }>) => async () => {
  const module = await load();
  return { Component: module.default };
};

export const router = createBrowserRouter([
  {
    path: "/login",
    lazy: lazyRoute(() => import("@/pages/public/LoginPage")),
  },
  {
    path: "/",
    element: <Navigate to="/app" replace />,
  },
  {
    path: "/app",
    lazy: lazyRoute(() => import("@/layouts/AppLayout")),
    children: [
      { index: true, lazy: lazyRoute(() => import("@/pages/app/AppIndexPage")) },
      { path: "aide", lazy: lazyRoute(() => import("@/features/help/pages/HelpPage")) },
      { path: "platform", lazy: lazyRoute(() => import("@/features/dashboard/pages/PlatformDashboardPage")) },
      { path: "profile", lazy: lazyRoute(() => import("@/pages/app/ProfilePage")) },
      {
        path: "production",
        lazy: lazyRoute(() => import("@/features/production/pages/ProductionDashboardPage")),
      },
      {
        path: "sinistre",
        lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreDashboardPage")),
      },
      {
        path: "sinistre/dossiers",
        lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreListPage")),
      },
      {
        path: "sinistre/registre",
        lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreRegistrePage")),
      },
      {
        path: "sinistre/statistiques",
        lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreStatisticsPage")),
      },
      {
        path: "sinistre/declarer",
        lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreDeclarationPage")),
      },
      {
        path: "sinistre/dossiers/:sinistreId",
        lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreDetailPage")),
      },
      {
        path: "sinistre/dossiers/:sinistreId/modifier",
        lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreEditPage")),
      },
      {
        path: "sinistre/referentiels",
        element: <Navigate to="/app/sinistre/prestataires" replace />,
      },
      {
        path: "sinistre/experts",
        element: <Navigate to="/app/sinistre/prestataires?type=EXPERT" replace />,
      },
      {
        path: "sinistre/garages",
        element: <Navigate to="/app/sinistre/prestataires?type=GARAGE" replace />,
      },
      { path: "sinistre/prestataires", lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistrePrestatairesPage")) },
      { path: "sinistre/prestataires/specialites", lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreSpecialitesPage")) },
      { path: "sinistre/prestataires/domaines", lazy: lazyRoute(() => import("@/features/sinistre/pages/SinistreDomainesPage")) },
      {
        path: "production/ajouter-dossier",
        lazy: lazyRoute(() => import("@/features/production/pages/ContratCreationPage")),
      },
      {
        path: "production/ajouter-dossier/assistance-voyage",
        lazy: lazyRoute(() => import("@/features/production/pages/AssistanceVoyageCreationPage")),
      },
      {
        path: "production/ajouter-dossier/assistance-automobile",
        lazy: lazyRoute(() => import("@/features/production/pages/AssistanceAutomobileCreationPage")),
      },
      {
        path: "production/contrats/:contratId/assistance-voyage/modifier",
        lazy: lazyRoute(() => import("@/features/production/pages/AssistanceVoyageCreationPage")),
      },
      {
        path: "production/contrats/:contratId/assistance-automobile/modifier",
        lazy: lazyRoute(() => import("@/features/production/pages/AssistanceAutomobileCreationPage")),
      },
      {
        path: "production/prospection",
        lazy: lazyRoute(() => import("@/features/production/pages/ProspectionPage")),
      },
      {
        path: "production/prospection/ajouter-devis",
        lazy: lazyRoute(() => import("@/features/production/pages/ContratCreationPage")),
      },
      {
        path: "production/prospection/devis/flotte/:draftId",
        lazy: lazyRoute(() => import("@/features/production/pages/FlotteContratCreationPage")),
      },
      {
        path: "production/ajouter-dossier/particulier",
        lazy: lazyRoute(() => import("@/features/production/pages/ParticulierContratCreationPage")),
      },
      {
        path: "production/ajouter-dossier/particulier/:draftId",
        lazy: lazyRoute(() => import("@/features/production/pages/ParticulierContratCreationPage")),
      },
      {
        path: "production/ajouter-dossier/flotte",
        lazy: lazyRoute(() => import("@/features/production/pages/FlotteContratCreationPage")),
      },
      {
        path: "production/ajouter-dossier/flotte/:draftId",
        lazy: lazyRoute(() => import("@/features/production/pages/FlotteContratCreationPage")),
      },
      {
        path: "production/ajouter-dossier/convention",
        lazy: lazyRoute(() => import("@/features/production/pages/ConventionContratCreationPage")),
      },
      {
        path: "production/ajouter-dossier/convention/:draftId",
        lazy: lazyRoute(() => import("@/features/production/pages/ConventionContratCreationPage")),
      },
      {
        path: "production/renouvellements/particulier/:draftId",
        lazy: lazyRoute(() => import("@/features/production/pages/ParticulierContratCreationPage")),
      },
      {
        path: "production/renouvellements/convention/:draftId",
        lazy: lazyRoute(() => import("@/features/production/pages/ConventionContratCreationPage")),
      },
      {
        path: "production/renouvellements/flotte/:draftId",
        lazy: lazyRoute(() => import("@/features/production/pages/FlotteContratCreationPage")),
      },
      {
        path: "production/contrats",
        lazy: lazyRoute(() => import("@/features/production/pages/ContratsPage")),
      },
      {
        path: "production/registre",
        lazy: lazyRoute(() => import("@/features/production/pages/ProductionRegisterPage")),
      },
      {
        path: "production/contrats/:contratId",
        lazy: lazyRoute(() => import("@/features/production/pages/ContratShowPage")),
      },
      {
        path: "production/contrats/:contratId/pdf",
        lazy: lazyRoute(() => import("@/features/production/pages/ContratPdfPage")),
      },
      {
        path: "production/portefeuille-clients",
        element: <Navigate to="/app/production" replace />,
      },
      {
        path: "production/portefeuille-clients/:clientId",
        lazy: lazyRoute(() => import("@/features/production/pages/ClientPortfolioPage")),
      },
      {
        path: "production/contrats/:contratId/avenants/:code",
        lazy: lazyRoute(() => import("@/features/production/pages/AvenantContratPage")),
      },
      {
        path: "production/echeances",
        lazy: lazyRoute(() => import("@/features/production/pages/EcheancesPage")),
      },
      {
        path: "production/contrats/:contratId/pieces-jointes",
        lazy: lazyRoute(() => import("@/features/production/pages/ContratPiecesJointesPage")),
      },
      {
        path: "production/contrats/:contratId/assistance",
        lazy: lazyRoute(() => import("@/features/production/pages/ContratAssistancePage")),
      },
      {
        path: "production/contrats/:contratId/cartes-vertes",
        lazy: lazyRoute(() => import("@/features/production/pages/ContratCartesVertesPage")),
      },
      {
        path: "production/attestations-stock",
        lazy: lazyRoute(() => import("@/features/production/pages/AttestationStockPage")),
      },
      {
        path: "production/attestations-stock/commandes",
        lazy: lazyRoute(() => import("@/features/production/pages/AttestationStockPage")),
      },
      {
        path: "production/attestations-stock/receptions",
        lazy: lazyRoute(() => import("@/features/production/pages/AttestationStockPage")),
      },
      {
        path: "compta",
        lazy: lazyRoute(() => import("@/features/compta/pages/ComptaDashboardPage")),
      },
      {
        path: "compta/parametres",
        lazy: lazyRoute(() => import("@/features/compta/pages/ComptaSettingsPage")),
      },
      {
        path: "compta/parametres/banques",
        lazy: lazyRoute(() => import("@/features/compta/pages/BanksSettingsPage")),
      },
      {
        path: "compta/parametres/reglements-clients",
        lazy: lazyRoute(() => import("@/features/compta/pages/ClientPaymentSettingsPage")),
      },
      {
        path: "compta/quittances",
        lazy: lazyRoute(() => import("@/features/compta/pages/QuittanceAffectationPage")),
      },
      {
        path: "compta/releves-factures",
        lazy: lazyRoute(() => import("@/features/compta/pages/RelevesFacturesPage")),
      },
      {
        path: "compta/facturation-conventions",
        element: <Navigate to="/app/compta/conventions/factures" replace />,
      },
      {
        path: "compta/conventions",
        lazy: lazyRoute(() => import("@/features/compta/pages/ConventionDepartmentPage")),
      },
      {
        path: "compta/conventions/factures",
        lazy: lazyRoute(() => import("@/features/compta/pages/FacturationConventionsPage")),
      },
      {
        path: "compta/conventions/encaissements",
        lazy: lazyRoute(() => import("@/features/compta/pages/ConventionCollectionsPage")),
      },
      {
        path: "compta/conventions/encaissements/nouveau",
        lazy: lazyRoute(() => import("@/features/compta/pages/NouveauReglementClientPage")),
      },
      {
        path: "compta/conventions/encaissements/historique",
        element: <Navigate to="/app/compta/conventions/encaissements" replace />,
      },
      {
        path: "compta/conventions/reglements",
        lazy: lazyRoute(() => import("@/features/compta/pages/ConventionSettlementsPage")),
      },
      {
        path: "compta/conventions/reglements/nouveau",
        lazy: lazyRoute(() => import("@/features/compta/pages/ConventionCollectionsPage")),
      },
      {
        path: "compta/conventions/reglements/enregistrer",
        lazy: lazyRoute(() => import("@/features/compta/pages/NouveauReglementClientPage")),
      },
      {
        path: "compta/conventions/production",
        lazy: lazyRoute(() => import("@/features/compta/pages/ConventionProductionPage")),
      },
      {
        path: "compta/reglements",
        lazy: lazyRoute(() => import("@/features/compta/pages/ReglementsClientsPage")),
      },
      {
        path: "compta/reglements/nouveau",
        lazy: lazyRoute(() => import("@/features/compta/pages/NouveauReglementClientPage")),
      },
      {
        path: "compta/reglements/versement-multi-clients",
        lazy: lazyRoute(() => import("@/features/compta/pages/ReglementsClientsPage")),
      },
      {
        path: "compta/reglements/historique",
        lazy: lazyRoute(() => import("@/features/compta/pages/ReglementsEnregistresPage")),
      },
      {
        path: "compta/reglements/validation",
        element: <Navigate to="/app/compta/reglements" replace />,
      },
      {
        path: "compta/reglements/etat-encaissements",
        element: <Navigate to="/app/compta/reglements" replace />,
      },
      {
        path: "compta/reglements/:reglementId",
        lazy: lazyRoute(() => import("@/features/compta/pages/ReglementClientDetailPage")),
      },
      {
        path: "compta/bordereaux-compagnies",
        lazy: lazyRoute(() => import("@/features/compta/pages/BordereauxCompagniesPage")),
      },
      {
        path: "compta/bordereaux-compagnies/nouveau",
        lazy: lazyRoute(() => import("@/features/compta/pages/BordereauCompagnieFormPage")),
      },
      {
        path: "compta/bordereaux-compagnies/reglement",
        lazy: lazyRoute(() => import("@/features/compta/pages/NouveauReglementCompagniePage")),
      },
      {
        path: "compta/bordereaux-compagnies/:bordereauId/modifier",
        lazy: lazyRoute(() => import("@/features/compta/pages/BordereauCompagnieFormPage")),
      },
      {
        path: "compta/bordereaux-compagnies/:bordereauId",
        lazy: lazyRoute(() => import("@/features/compta/pages/BordereauCompagnieDetailPage")),
      },
      {
        path: "compta/tresorerie",
        element: <Navigate to="/app/compta/tresorerie/comptes" replace />,
      },
      {
        path: "compta/tresorerie/comptes",
        lazy: lazyRoute(() => import("@/features/compta/pages/TresorerieComptesPage")),
      },
      {
        path: "compta/tresorerie/comptes/:accountId",
        lazy: lazyRoute(() => import("@/features/compta/pages/TresorerieCompteDetailPage")),
      },
      {
        path: "compta/tresorerie/instruments",
        element: <Navigate to="/app/compta/tresorerie/encaissements-en-attente" replace />,
      },
      {
        path: "compta/tresorerie/encaissements-en-attente",
        lazy: lazyRoute(() => import("@/features/compta/pages/EncaissementsEnAttentePage")),
      },
      {
        path: "compta/tresorerie/impayes-clients",
        lazy: lazyRoute(() => import("@/features/compta/pages/ImpayesClientsPage")),
      },
      {
        path: "compta/tresorerie/bordereaux-remise",
        lazy: lazyRoute(() => import("@/features/compta/pages/InstrumentsTresoreriePage")),
      },
      {
        path: "compta/tresorerie/bordereaux-remise/nouveau",
        lazy: lazyRoute(() => import("@/features/compta/pages/NouveauBordereauRemisePage")),
      },
      {
        path: "compta/tresorerie/bordereaux-remise/:bordereauId",
        lazy: lazyRoute(() => import("@/features/compta/pages/BordereauRemiseDetailPage")),
      },
      {
        path: "compta/tresorerie/journal",
        lazy: lazyRoute(() => import("@/features/compta/pages/JournalTresoreriePage")),
      },
      {
        path: "compta/tresorerie/rapprochement-bancaire",
        lazy: lazyRoute(() => import("@/features/compta/pages/RapprochementBancairePage")),
      },
      {
        path: "compta/tresorerie/operations",
        lazy: lazyRoute(() => import("@/features/compta/pages/OperationsTresoreriePage")),
      },
      {
        path: "compta/tresorerie/sessions-caisse",
        element: <Navigate to="/app/compta/tresorerie/comptes" replace />,
      },
      {
        path: "crm",
        lazy: lazyRoute(() => import("@/features/crm/pages/ClientCrmPage")),
      },
      {
        path: "crm/clients/:clientId/portail",
        lazy: lazyRoute(() => import("@/features/crm/pages/ClientPortalPage")),
      },
      {
        path: "crm/parametres",
        lazy: lazyRoute(() => import("@/features/crm/pages/CrmSettingsPage")),
      },
      {
        path: "crm/parametres/origines-commerciales",
        lazy: lazyRoute(() => import("@/features/crm/pages/CommercialOriginsSettingsPage")),
      },
      {
        path: "companies",
        lazy: lazyRoute(() => import("@/features/production/pages/CompaniesDashboardPage")),
      },
      {
        path: "companies/liste",
        lazy: lazyRoute(() => import("@/features/production/pages/CompaniesPage")),
      },
      {
        path: "companies/conventions",
        lazy: lazyRoute(() => import("@/features/production/pages/CompaniesConventionsPage")),
      },
      {
        path: "companies/grilles-tarifaires",
        lazy: lazyRoute(() => import("@/features/production/pages/CompaniesPricingGridsPage")),
      },
      {
        path: "companies/contacts",
        lazy: lazyRoute(() => import("@/features/production/pages/CompanyContactsPage")),
      },
      {
        path: "companies/assistance",
        lazy: lazyRoute(() => import("@/features/production/pages/AssistanceSettingsPage")),
      },
      {
        path: "companies/assistance/produits",
        lazy: lazyRoute(() => import("@/features/production/pages/AssistanceProductsSettingsPage")),
      },
      {
        path: "platform/admin",
        lazy: lazyRoute(() => import("@/features/admin/pages/PlatformAdminLayout")),
        children: [
          { index: true, lazy: lazyRoute(() => import("@/features/admin/pages/AdminIndexPage")) },
          { path: "utilisateurs", lazy: lazyRoute(() => import("@/features/admin/pages/AdminUsersPage")) },
          { path: "roles", lazy: lazyRoute(() => import("@/features/admin/pages/AdminRolesPage")) },
          { path: "roles/:roleId", lazy: lazyRoute(() => import("@/features/admin/pages/AdminRolesPage")) },
          { path: "audit", lazy: lazyRoute(() => import("@/features/admin/pages/AdminAuditPage")) },
          { path: "activite", lazy: lazyRoute(() => import("@/features/admin/pages/AdminActivityPage")) },
          { path: "agences", lazy: lazyRoute(() => import("@/features/admin/pages/AdminAgenciesPage")) },
          { path: "administrateurs-plateforme", lazy: lazyRoute(() => import("@/features/admin/pages/PlatformAdminsPage")) },
        ],
      },
      {
        path: "admin",
        lazy: lazyRoute(() => import("@/features/admin/pages/AdminLayout")),
        children: [
          { index: true, lazy: lazyRoute(() => import("@/features/admin/pages/AdminIndexPage")) },
          { path: "utilisateurs", lazy: lazyRoute(() => import("@/features/admin/pages/AdminUsersPage")) },
          { path: "roles", lazy: lazyRoute(() => import("@/features/admin/pages/AdminRolesPage")) },
          { path: "roles/:roleId", lazy: lazyRoute(() => import("@/features/admin/pages/AdminRolesPage")) },
          { path: "audit", lazy: lazyRoute(() => import("@/features/admin/pages/AdminAuditPage")) },
          { path: "activite", lazy: lazyRoute(() => import("@/features/admin/pages/AdminActivityPage")) },
          { path: "agence", lazy: lazyRoute(() => import("@/features/admin/pages/AdminAgenciesPage")) },
          { path: "agences", element: <Navigate to="/app/admin/agence" replace /> },
          { path: "administrateurs-plateforme", element: <Navigate to="/app/admin" replace /> },
        ],
      },
      {
        path: "production/parametres",
        lazy: lazyRoute(() => import("@/features/production/pages/ProductionSettingsPage")),
      },
      {
        path: "production/parametres/tarifs-usage",
        lazy: lazyRoute(() => import("@/features/production/pages/TarifUsageSettingsPage")),
      },
      {
        path: "production/parametres/usages",
        lazy: lazyRoute(() => import("@/features/production/pages/UsagesSettingsPage")),
      },
      {
        path: "production/parametres/groupes-stock-attestations",
        lazy: lazyRoute(() => import("@/features/production/pages/GroupesUsageAttestationSettingsPage")),
      },
      {
        path: "production/parametres/categories-client",
        lazy: lazyRoute(() => import("@/features/production/pages/CategoriesClientSettingsPage")),
      },
      {
        path: "production/parametres/garanties",
        lazy: lazyRoute(() => import("@/features/production/pages/GarantiesSettingsPage")),
      },
      {
        path: "production/parametres/marques",
        lazy: lazyRoute(() => import("@/features/production/pages/MarquesSettingsPage")),
      },
      {
        path: "production/parametres/carrosseries",
        lazy: lazyRoute(() => import("@/features/production/pages/CarrosseriesSettingsPage")),
      },
      {
        path: "production/parametres/carburants",
        lazy: lazyRoute(() => import("@/features/production/pages/CarburantsSettingsPage")),
      },
      {
        path: "production/parametres/sous-classes",
        lazy: lazyRoute(() => import("@/features/production/pages/SousClassesSettingsPage")),
      },
      {
        path: "production/parametres/categories-transport",
        lazy: lazyRoute(() => import("@/features/production/pages/CategoriesTransportSettingsPage")),
      },
      {
        path: "production/parametres/pieces-jointes",
        lazy: lazyRoute(() => import("@/features/production/pages/PiecesJointesSettingsPage")),
      },
      {
        path: "production/parametres/regles-fiscales",
        lazy: lazyRoute(() => import("@/features/production/pages/FiscalRulesSettingsPage")),
      },
      { path: "*", lazy: lazyRoute(() => import("@/pages/app/AppNotFound")) },
    ],
  },
  { path: "*", lazy: lazyRoute(() => import("@/pages/NotFound")) },
]);
