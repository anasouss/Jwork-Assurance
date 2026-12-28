package com.assurance.controller;

import com.assurance.dto.request.ResetUserPasswordRequest;
import com.assurance.dto.request.UpsertAgenceRequest;
import com.assurance.dto.request.UpsertPlatformAdminRequest;
import com.assurance.dto.request.UpsertRoleRequest;
import com.assurance.dto.request.UpsertUtilisateurRequest;
import com.assurance.dto.response.AdminAgenceResponse;
import com.assurance.dto.response.AdminPermissionResponse;
import com.assurance.dto.response.AdminRoleResponse;
import com.assurance.dto.response.AdminUtilisateurResponse;
import com.assurance.dto.response.ApiResponse;
import com.assurance.dto.response.SessionResponse;
import com.assurance.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.core.io.Resource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/platform-admins")
    @PreAuthorize("hasAuthority('PERM_config:manage')")
    public ResponseEntity<ApiResponse<List<AdminUtilisateurResponse>>> platformAdmins() {
        return ResponseEntity.ok(ApiResponse.success(adminService.listPlatformAdmins()));
    }

    @PostMapping("/platform-admins")
    @PreAuthorize("hasAuthority('PERM_config:manage')")
    public ResponseEntity<ApiResponse<AdminUtilisateurResponse>> createPlatformAdmin(
            @Valid @RequestBody UpsertPlatformAdminRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(adminService.createPlatformAdmin(request), "Administrateur plateforme cree"));
    }

    @PutMapping("/platform-admins/{id}")
    @PreAuthorize("hasAuthority('PERM_config:manage')")
    public ResponseEntity<ApiResponse<AdminUtilisateurResponse>> updatePlatformAdmin(
            @PathVariable Long id,
            @Valid @RequestBody UpsertPlatformAdminRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(adminService.updatePlatformAdmin(id, request), "Administrateur plateforme modifie"));
    }

    @DeleteMapping("/platform-admins/{id}")
    @PreAuthorize("hasAuthority('PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> deactivatePlatformAdmin(@PathVariable Long id) {
        adminService.deactivatePlatformAdmin(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Administrateur plateforme desactive"));
    }

    @PutMapping("/platform-admins/{id}/password")
    @PreAuthorize("hasAuthority('PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> resetPlatformAdminPassword(
            @PathVariable Long id,
            @Valid @RequestBody ResetUserPasswordRequest request
    ) {
        adminService.resetPlatformAdminPassword(id, request);
        return ResponseEntity.ok(ApiResponse.success(null, "Mot de passe modifie"));
    }

    @GetMapping("/platform-admins/{id}/sessions")
    @PreAuthorize("hasAuthority('PERM_config:manage')")
    public ResponseEntity<ApiResponse<List<SessionResponse>>> platformAdminSessions(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(adminService.listPlatformAdminSessions(id)));
    }

    @DeleteMapping("/platform-admins/{id}/sessions/{sessionId}")
    @PreAuthorize("hasAuthority('PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> revokePlatformAdminSession(
            @PathVariable Long id,
            @PathVariable Long sessionId
    ) {
        adminService.revokePlatformAdminSession(id, sessionId);
        return ResponseEntity.ok(ApiResponse.success(null, "Session revoquee"));
    }

    @DeleteMapping("/platform-admins/{id}/sessions")
    @PreAuthorize("hasAuthority('PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> revokeAllPlatformAdminSessions(@PathVariable Long id) {
        adminService.revokeAllPlatformAdminSessions(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Toutes les sessions ont ete revoquees"));
    }

    @GetMapping("/users")
    @PreAuthorize("hasAnyAuthority('PERM_user:view', 'PERM_config:view')")
    public ResponseEntity<ApiResponse<List<AdminUtilisateurResponse>>> users() {
        return ResponseEntity.ok(ApiResponse.success(adminService.listUsers()));
    }

    @PostMapping("/users")
    @PreAuthorize("hasAnyAuthority('PERM_user:create', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<AdminUtilisateurResponse>> createUser(@Valid @RequestBody UpsertUtilisateurRequest request) {
        return ResponseEntity.ok(ApiResponse.success(adminService.createUser(request), "Utilisateur cree"));
    }

    @PutMapping("/users/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_user:update', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<AdminUtilisateurResponse>> updateUser(@PathVariable Long id, @Valid @RequestBody UpsertUtilisateurRequest request) {
        return ResponseEntity.ok(ApiResponse.success(adminService.updateUser(id, request), "Utilisateur modifie"));
    }

    @PutMapping("/users/{id}/role")
    @PreAuthorize("hasAnyAuthority('PERM_user:assign-role', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<AdminUtilisateurResponse>> assignUserRole(
            @PathVariable Long id,
            @Valid @RequestBody com.assurance.dto.request.AssignUserRoleRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(adminService.assignUserRole(id, request.roleId()), "Role utilisateur modifie"));
    }

    @DeleteMapping("/users/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_user:deactivate', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> deactivateUser(@PathVariable Long id) {
        adminService.deactivateUser(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Utilisateur desactive"));
    }

    @PutMapping("/users/{id}/password")
    @PreAuthorize("hasAnyAuthority('PERM_user:reset-password', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> resetUserPassword(@PathVariable Long id, @Valid @RequestBody ResetUserPasswordRequest request) {
        adminService.resetPassword(id, request);
        return ResponseEntity.ok(ApiResponse.success(null, "Mot de passe modifie"));
    }

    @GetMapping("/users/{id}/sessions")
    @PreAuthorize("hasAnyAuthority('PERM_user:view', 'PERM_config:view')")
    public ResponseEntity<ApiResponse<List<SessionResponse>>> userSessions(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(adminService.listUserSessions(id)));
    }

    @DeleteMapping("/users/{id}/sessions/{sessionId}")
    @PreAuthorize("hasAnyAuthority('PERM_user:revoke-session', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> revokeUserSession(
            @PathVariable Long id,
            @PathVariable Long sessionId
    ) {
        adminService.revokeUserSession(id, sessionId);
        return ResponseEntity.ok(ApiResponse.success(null, "Session révoquée"));
    }

    @DeleteMapping("/users/{id}/sessions")
    @PreAuthorize("hasAnyAuthority('PERM_user:revoke-session', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> revokeAllUserSessions(@PathVariable Long id) {
        adminService.revokeAllUserSessions(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Toutes les sessions ont été révoquées"));
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('PERM_role:view', 'PERM_config:view')")
    public ResponseEntity<ApiResponse<List<AdminRoleResponse>>> roles() {
        return ResponseEntity.ok(ApiResponse.success(adminService.listRoles()));
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAnyAuthority('PERM_role:create', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<AdminRoleResponse>> createRole(@Valid @RequestBody UpsertRoleRequest request) {
        return ResponseEntity.ok(ApiResponse.success(adminService.createRole(request), "Role cree"));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_role:update', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<AdminRoleResponse>> updateRole(@PathVariable Long id, @Valid @RequestBody UpsertRoleRequest request) {
        return ResponseEntity.ok(ApiResponse.success(adminService.updateRole(id, request), "Role modifie"));
    }

    @DeleteMapping("/roles/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_role:delete', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<Void>> deleteRole(@PathVariable Long id) {
        adminService.deleteRole(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Role supprime"));
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAnyAuthority('PERM_role:view', 'PERM_config:view')")
    public ResponseEntity<ApiResponse<List<AdminPermissionResponse>>> permissions() {
        return ResponseEntity.ok(ApiResponse.success(adminService.listPermissions()));
    }

    @GetMapping("/agencies")
    @PreAuthorize("hasAnyAuthority('PERM_agence:view', 'PERM_config:view', 'PERM_agence:manage-self')")
    public ResponseEntity<ApiResponse<List<AdminAgenceResponse>>> agencies() {
        return ResponseEntity.ok(ApiResponse.success(adminService.listAgencies()));
    }

    @GetMapping("/agencies/company-options")
    @PreAuthorize("hasAnyAuthority('PERM_agence:create', 'PERM_agence:update', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<List<com.assurance.service.AgencyCompanyService.Option>>> companyOptions(
            @RequestParam(required = false) Long agencyId) {
        return ResponseEntity.ok(ApiResponse.success(adminService.companyOptions(agencyId)));
    }

    @PostMapping("/agencies")
    @PreAuthorize("hasAnyAuthority('PERM_agence:create', 'PERM_config:manage')")
    public ResponseEntity<ApiResponse<AdminAgenceResponse>> createAgency(@Valid @RequestBody UpsertAgenceRequest request) {
        return ResponseEntity.ok(ApiResponse.success(adminService.createAgency(request), "Agence creee"));
    }

    @PutMapping("/agencies/{id}")
    @PreAuthorize("hasAnyAuthority('PERM_agence:update', 'PERM_config:manage', 'PERM_agence:manage-self')")
    public ResponseEntity<ApiResponse<AdminAgenceResponse>> updateAgency(@PathVariable Long id, @Valid @RequestBody UpsertAgenceRequest request) {
        return ResponseEntity.ok(ApiResponse.success(adminService.updateAgency(id, request), "Agence modifiee"));
    }

    @PostMapping(value = "/agencies/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('PERM_agence:update', 'PERM_config:manage', 'PERM_agence:manage-self')")
    public ResponseEntity<ApiResponse<AdminAgenceResponse>> updateAgencyLogo(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(ApiResponse.success(adminService.updateAgencyLogo(id, file), "Logo agence modifié"));
    }

    @GetMapping("/agencies/{id}/logo")
    @PreAuthorize("hasAnyAuthority('PERM_agence:view', 'PERM_config:view', 'PERM_agence:manage-self')")
    public ResponseEntity<Resource> agencyLogo(@PathVariable Long id) {
        AdminService.AgencyLogo logo = adminService.getAgencyLogo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(logo.contentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(logo.filename()).build().toString()
                )
                .body(logo.resource());
    }

    @DeleteMapping("/agencies/{id}/logo")
    @PreAuthorize("hasAnyAuthority('PERM_agence:update', 'PERM_config:manage', 'PERM_agence:manage-self')")
    public ResponseEntity<ApiResponse<AdminAgenceResponse>> deleteAgencyLogo(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(adminService.deleteAgencyLogo(id), "Logo agence supprimé"));
    }

    @PostMapping(value = "/agencies/{id}/signature", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('PERM_agence:update', 'PERM_config:manage', 'PERM_agence:manage-self')")
    public ResponseEntity<ApiResponse<AdminAgenceResponse>> updateAgencySignature(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                adminService.updateAgencySignature(id, file),
                "Signature agence modifiée"
        ));
    }

    @GetMapping("/agencies/{id}/signature")
    @PreAuthorize("hasAnyAuthority('PERM_agence:view', 'PERM_config:view', 'PERM_agence:manage-self')")
    public ResponseEntity<Resource> agencySignature(@PathVariable Long id) {
        AdminService.AgencySignature signature = adminService.getAgencySignature(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(signature.contentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(signature.filename()).build().toString()
                )
                .body(signature.resource());
    }

    @DeleteMapping("/agencies/{id}/signature")
    @PreAuthorize("hasAnyAuthority('PERM_agence:update', 'PERM_config:manage', 'PERM_agence:manage-self')")
    public ResponseEntity<ApiResponse<AdminAgenceResponse>> deleteAgencySignature(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                adminService.deleteAgencySignature(id),
                "Signature agence supprimée"
        ));
    }
}
