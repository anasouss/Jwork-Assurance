export type AdminUser = {
  id: string;
  agenceId?: string | null;
  agenceNom?: string | null;
  roleId?: string | null;
  roleCode?: string | null;
  roleNom?: string | null;
  email: string;
  prenom: string;
  nom: string;
  fullName: string;
  telephone?: string | null;
  actif: boolean;
  caisseIndividuelleActive: boolean;
  lastLogin?: string | null;
  permissions: string[];
};

export type AdminUserSession = {
  id: string;
  deviceName?: string | null;
  deviceType?: string | null;
  ipAddress?: string | null;
  current: boolean;
  lastActivityAt?: string | null;
  createdAt?: string | null;
};

export type AdminRole = {
  id: string;
  agenceId?: string | null;
  agenceNom?: string | null;
  code: string;
  nom: string;
  description?: string | null;
  systemRole: boolean;
  permissionIds: string[];
  permissionCodes: string[];
};

export type AdminPermission = {
  id: string;
  code: string;
  nom: string;
  module: string;
  description?: string | null;
  superAdminOnly: boolean;
  requiredPermissionCodes: string[];
  resource?: string;
  resourceLabel?: string | null;
  action?: string | null;
  actionLabel?: string | null;
  sensitive?: boolean;
  assignable?: boolean;
  details?: {
    page: string;
    allows: string;
    example: string;
    restrictions: string[];
  } | null;
};

export type AdminAuditEvent = {
  id: string;
  actorUserId?: string | null;
  actorName?: string | null;
  actorEmail?: string | null;
  actorType: "USER" | "SYSTEM" | "IMPORT";
  entityType: string;
  entityId?: string | null;
  action: "CREATED" | "UPDATED" | "DELETED";
  occurredAt: string;
  beforeData?: Record<string, unknown> | null;
  afterData?: Record<string, unknown> | null;
  requestId?: string | null;
  source?: string | null;
  operationCode?: string | null;
};

export type AdminAuditPage = {
  items: AdminAuditEvent[];
  page: {
    number: number;
    size: number;
    totalPages: number;
    totalElements: number;
    first: boolean;
    last: boolean;
  };
};

export type AdminAuditOperation = {
  key: string;
  events: AdminAuditEvent[];
};

export type AdminAuditOperationPage = {
  items: AdminAuditOperation[];
  page: AdminAuditPage["page"];
};

export type AdminAgency = {
  id: string;
  code: string;
  nom: string;
  adresse?: string | null;
  ville?: string | null;
  telephone?: string | null;
  fax?: string | null;
  email?: string | null;
  identifiantFiscal?: string | null;
  patente?: string | null;
  ice?: string | null;
  numeroAgrement?: string | null;
  dateAgrement?: string | null;
  banque?: string | null;
  rib?: string | null;
  logoDisponible: boolean;
  signatureDisponible: boolean;
  statut: "ACTIVE" | "SUSPENDED" | "ARCHIVED";
};

export type UpsertAdminUserRequest = {
  agenceId?: string;
  roleId: string;
  email: string;
  password?: string;
  prenom: string;
  nom: string;
  telephone?: string;
  actif: boolean;
  caisseIndividuelleActive?: boolean;
};

export type UpsertPlatformAdminRequest = {
  email: string;
  password?: string;
  prenom: string;
  nom: string;
  telephone?: string;
  actif: boolean;
};

export type UpsertAdminRoleRequest = {
  agenceId?: string;
  code: string;
  nom: string;
  description?: string;
  systemRole: boolean;
  permissionIds: string[];
};

export type AgencyCompanyAssignment = {
  compagnieId: string;
  assistance: boolean;
  actif: boolean;
  codeIntermediaire?: string | null;
};

export type AgencyCompanyOption = AgencyCompanyAssignment & {
  nom: string;
  disponible: boolean;
};

export type UpsertAdminAgencyRequest = {
  compagnies?: AgencyCompanyAssignment[];
  code: string;
  nom: string;
  adresse?: string;
  ville?: string;
  telephone?: string;
  fax?: string;
  email?: string;
  identifiantFiscal?: string;
  patente?: string;
  ice?: string;
  numeroAgrement?: string;
  dateAgrement?: string;
  banque?: string;
  rib?: string;
  statut: AdminAgency["statut"];
};
