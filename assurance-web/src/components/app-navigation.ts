import {
  Activity,
  BadgeCheck,
  Package,
  Boxes,
  Building2,
  Calculator,
  ClipboardList,
  FilePlus2,
  FileText,
  Files,
  Hourglass,
  LayoutDashboard,
  LifeBuoy,
  ReceiptText,
  ScrollText,
  Settings,
  ShieldCheck,
  Truck,
  Users,
  UserCog,
} from "lucide-react";
import type { LucideIcon } from "lucide-react";
import { MODULE_PERMISSION_PREFIXES, permissionRequirementForPath, satisfiesPermissionRequirement } from "@/lib/authorization";

export type AppModule = {
  title: string;
  url: string;
  icon: LucideIcon;
  exact?: boolean;
  disabled?: boolean;
  permission?: string;
  permissions?: readonly string[];
  permissionPrefixes?: readonly string[];
  requiresAgencyContext?: boolean;
  platformOnly?: boolean;
};

export type AppNavigationItem = AppModule & {
  module: "dashboard" | "production" | "sinistre" | "companies" | "crm" | "compta" | "admin" | "help";
};

export const appModules: AppModule[] = [
  { title: "Dashboard", url: "/app", icon: LayoutDashboard, exact: true, permissions: ["contrat:view", "quittance-affectation:view"] },
  { title: "Production", url: "/app/production", icon: BadgeCheck, permissionPrefixes: MODULE_PERMISSION_PREFIXES.production },
  { title: "Sinistre", url: "/app/sinistre", icon: LifeBuoy, permissionPrefixes: MODULE_PERMISSION_PREFIXES.sinistre },
  { title: "Compagnies", url: "/app/companies", icon: Building2, permissionPrefixes: MODULE_PERMISSION_PREFIXES.companies },
  { title: "CRM", url: "/app/crm", icon: Users, permissionPrefixes: MODULE_PERMISSION_PREFIXES.crm },
  {
    title: "Compta",
    url: "/app/compta",
    icon: Calculator,
    permissionPrefixes: MODULE_PERMISSION_PREFIXES.compta,
  },
  { title: "Administration", url: "/app/admin", icon: Settings, permissionPrefixes: MODULE_PERMISSION_PREFIXES.administration },
];

export const platformNavigation = [
  { label: "Pilotage", items: [
    { title: "Vue d’ensemble", url: "/app/platform", icon: LayoutDashboard },
    { title: "Agences", url: "/app/platform/admin/agences", icon: Building2 },
  ] },
  { label: "Référentiels communs", items: [
    { title: "Assureurs", url: "/app/companies/liste", icon: ShieldCheck },
    { title: "Assisteurs", url: "/app/companies/assistance", icon: LifeBuoy },
    { title: "Produits d’assistance", url: "/app/companies/assistance/produits", icon: Package },
    { title: "Grilles tarifaires", url: "/app/companies/grilles-tarifaires", icon: Calculator },
    { title: "Paramètres de production", url: "/app/production/parametres", icon: Settings },
  ] },
  { label: "Accès", items: [
    { title: "Utilisateurs des agences", url: "/app/platform/admin/utilisateurs", icon: Users },
    { title: "Rôles et permissions", url: "/app/platform/admin/roles", icon: UserCog },
    { title: "Administrateurs", url: "/app/platform/admin/administrateurs-plateforme", icon: ShieldCheck },
  ] },
  { label: "Suivi", items: [
    { title: "Activité métier", url: "/app/platform/admin/activite", icon: Activity },
    { title: "Audit technique", url: "/app/platform/admin/audit", icon: ClipboardList },
  ] },
];

export function platformSection(path: string) {
  return platformNavigation.find(group => group.items.some(item =>
    path === item.url || path.startsWith(item.url + "/")));
}

export const appNavigation: AppNavigationItem[] = [
  { module: "dashboard", title: "Vue plateforme", url: "/app/platform", icon: LayoutDashboard, platformOnly: true },
  { module: "dashboard", title: "Vue générale", url: "/app", icon: LayoutDashboard, exact: true, permissions: ["contrat:view", "quittance-affectation:view"], requiresAgencyContext: true },
  { module: "production", title: "Tableau de bord", url: "/app/production", icon: ShieldCheck, exact: true },
  { module: "production", title: "Ajouter dossier", url: "/app/production/ajouter-dossier", icon: FilePlus2 },
  { module: "production", title: "Contrats", url: "/app/production/contrats", icon: Files },
  { module: "production", title: "Stock attestations", url: "/app/production/attestations-stock", icon: Boxes },
  { module: "production", title: "Commandes attestations", url: "/app/production/attestations-stock/commandes", icon: ClipboardList },
  { module: "production", title: "Réceptions attestations", url: "/app/production/attestations-stock/receptions", icon: Truck },
  { module: "production", title: "Paramètres", url: "/app/production/parametres", icon: Settings },
  { module: "sinistre", title: "Module sinistres", url: "/app/sinistre", icon: LayoutDashboard, exact: true },
  { module: "sinistre", title: "Consultation et suivi", url: "/app/sinistre/dossiers", icon: Files },
  { module: "sinistre", title: "Nouvelle ouverture", url: "/app/sinistre/declarer", icon: FilePlus2 },
  { module: "sinistre", title: "Registre des sinistres", url: "/app/sinistre/registre", icon: ScrollText },
  { module: "sinistre", title: "Statistiques", url: "/app/sinistre/statistiques", icon: ClipboardList },
  { module: "sinistre", title: "Prestataires", url: "/app/sinistre/prestataires", icon: Users },
  { module: "companies", title: "Module compagnies", url: "/app/companies", icon: Building2, exact: true },
  { module: "companies", title: "Liste des compagnies", url: "/app/companies/liste", icon: Building2 },
  { module: "companies", title: "Compagnies d’assistance", url: "/app/companies/assistance", icon: LifeBuoy, platformOnly: true },
  { module: "companies", title: "Conventions", url: "/app/companies/conventions", icon: Files },
  { module: "companies", title: "Grilles tarifaires", url: "/app/companies/grilles-tarifaires", icon: Calculator },
  { module: "companies", title: "Contacts", url: "/app/companies/contacts", icon: Users },
  { module: "crm", title: "Clients", url: "/app/crm", icon: Users, exact: true },
  { module: "crm", title: "Paramètres", url: "/app/crm/parametres", icon: Settings },
  { module: "compta", title: "Tableau de bord", url: "/app/compta", icon: LayoutDashboard, exact: true },
  { module: "compta", title: "Affectation des quittances", url: "/app/compta/quittances", icon: Calculator },
  { module: "compta", title: "Relevés et factures", url: "/app/compta/releves-factures", icon: FileText },
  { module: "compta", title: "Département conventions", url: "/app/compta/conventions", icon: ReceiptText },
  { module: "compta", title: "Encaissements en attente", url: "/app/compta/tresorerie/encaissements-en-attente", icon: Hourglass },
  { module: "compta", title: "Bordereaux bancaires", url: "/app/compta/tresorerie/bordereaux-remise", icon: ScrollText },
  { module: "compta", title: "Bordereaux compagnies", url: "/app/compta/bordereaux-compagnies", icon: Building2 },
  { module: "compta", title: "Paramètres", url: "/app/compta/parametres", icon: Settings },
  { module: "admin", title: "Utilisateurs", url: "/app/admin/utilisateurs", icon: Users },
  { module: "admin", title: "Rôles & permissions", url: "/app/admin/roles", icon: UserCog },
  { module: "admin", title: "Audit", url: "/app/admin/audit", icon: ClipboardList },
  { module: "admin", title: "Mon agence", url: "/app/admin/agence", icon: Building2, requiresAgencyContext: true },
];

export function canSeeNavigationItem(
  item: AppModule,
  userPermissions: readonly string[],
  context?: { platformAdmin: boolean; hasAgencyContext: boolean }
) {
  if (context) {
    if (item.url === "/app" && item.exact && context.platformAdmin && !context.hasAgencyContext) {
      return true;
    }
    const agencyRequired = item.requiresAgencyContext || routeRequiresAgencyContext(item.url);
    if (agencyRequired && !context.hasAgencyContext) {
      return false;
    }
    if (item.platformOnly && (!context.platformAdmin || context.hasAgencyContext)) {
      return false;
    }
  }
  if (item.permissionPrefixes?.length) {
    return item.permissionPrefixes.some(prefix =>
      userPermissions.some(permission => permission.startsWith(`${prefix}:`)));
  }
  const requirement = permissionRequirementForPath(item.url);
  if (requirement) return satisfiesPermissionRequirement(userPermissions, requirement);
  if (item.permissions?.length) {
    return item.permissions.some((permission) => userPermissions.includes(permission));
  }
  return !item.permission || userPermissions.includes(item.permission);
}

export function moduleLandingPath(
  module: AppNavigationItem["module"],
  userPermissions: readonly string[],
  context: { platformAdmin: boolean; hasAgencyContext: boolean }
) {
  return appNavigation.find((item) =>
    item.module === module && canSeeNavigationItem(item, userPermissions, context)
  )?.url ?? appModules.find((item) => moduleForPath(item.url) === module)?.url ?? "/app";
}

export function firstAccessibleAgencyPath(
  userPermissions: readonly string[],
  context: { platformAdmin: boolean; hasAgencyContext: boolean }
) {
  return appNavigation.find((item) =>
    item.module !== "dashboard" && canSeeNavigationItem(item, userPermissions, context)
  )?.url ?? "/app/profile";
}

export function routeRequiresAgencyContext(pathname: string) {
  if (platformNavigation.some(group => group.items.some(item => item.url === pathname))
      || (/^\/app\/production\/parametres\/[^/]+$/.test(pathname)
        && !pathname.endsWith("/pieces-jointes") && permissionRequirementForPath(pathname)?.anyOf?.length)) {
    return false;
  }
  return ["/app/production", "/app/sinistre", "/app/companies", "/app/crm", "/app/compta"]
    .some((prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`));
}

export function moduleForPath(pathname: string): AppNavigationItem["module"] {
  if (pathname.startsWith("/app/aide")) {
    return "help";
  }
  if (pathname.startsWith("/app/compta")) {
    return "compta";
  }
  if (pathname.startsWith("/app/production")) {
    return "production";
  }
  if (pathname.startsWith("/app/admin")) {
    return "admin";
  }
  if (pathname.startsWith("/app/sinistre")) {
    return "sinistre";
  }
  if (pathname.startsWith("/app/companies")) {
    return "companies";
  }
  if (pathname.startsWith("/app/crm")) {
    return "crm";
  }
  return "dashboard";
}

export function moduleTitle(module: AppNavigationItem["module"]) {
  if (module === "help") return "Aide";
  return appModules.find((item) => moduleForPath(item.url) === module)?.title ?? "Module";
}

export function moduleActiveClass(module: AppNavigationItem["module"]) {
  switch (module) {
    case "dashboard":
      return "bg-blue-600 text-white";
    case "production":
      return "bg-emerald-600 text-white";
    case "sinistre":
      return "bg-sky-700 text-white";
    case "companies":
      return "bg-amber-600 text-white";
    case "crm":
      return "bg-blue-600 text-white";
    case "compta":
      return "bg-orange-600 text-white";
    case "admin":
      return "bg-fuchsia-700 text-white";
    case "help":
      return "bg-teal-700 text-white";
    default:
      return "bg-blue-600 text-white";
  }
}
