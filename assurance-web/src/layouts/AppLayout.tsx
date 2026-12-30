import { useEffect } from "react";
import { Navigate, Outlet, useLocation, useNavigate } from "react-router-dom";
import { AppHeader } from "@/components/app-header";
import { moduleForPath, routeRequiresAgencyContext } from "@/components/app-navigation";
import { AppSidebar } from "@/components/app-sidebar";
import { AccessDenied, LoadingPage } from "@/components/shared";
import { DeveloperCredit } from "@/components/shared/developer-credit";
import { SidebarInset, SidebarProvider } from "@/components/ui/sidebar";
import { permissionRequirementForPath, satisfiesPermissionRequirement } from "@/lib/authorization";
import { useAuthStore } from "@/store/auth-store";
import { hasAgencyContext, isPlatformAdmin, isPlatformMode } from "@/lib/platform-context";

export default function AppLayout() {
  const navigate = useNavigate();
  const location = useLocation();
  const { hydrate, isAuthenticated, isHydrated, user } = useAuthStore();
  const activeModule = moduleForPath(location.pathname);

  useEffect(() => {
    void hydrate();
  }, [hydrate]);

  useEffect(() => {
    if (isHydrated && !isAuthenticated) {
      navigate("/login", { replace: true });
    }
  }, [isAuthenticated, isHydrated, navigate]);

  if (!isHydrated) {
    return <LoadingPage message="Chargement de la session" />;
  }

  if (!isAuthenticated || !user) {
    return null;
  }

  const platform = isPlatformMode(user);
  if (platform && (location.pathname === "/app/admin" || location.pathname.startsWith("/app/admin/"))) {
    const path = location.pathname.replace("/app/admin", "/app/platform/admin").replace(/\/agence$/, "/agences");
    return <Navigate replace to={path + location.search + location.hash} />;
  }
  const permissionRequirement = permissionRequirementForPath(location.pathname);
  const canAccessRoute =
    !permissionRequirement ||
    satisfiesPermissionRequirement(user.permissions ?? [], permissionRequirement);
  const agencyContextMissing = routeRequiresAgencyContext(location.pathname) && !hasAgencyContext(user);
  const platformPage = platform && location.pathname.startsWith("/app/platform");
  const platformRouteDenied = location.pathname.startsWith("/app/platform")
    && (!isPlatformAdmin(user) || hasAgencyContext(user));

  return (
    <SidebarProvider key={platform ? "platform" : "agency"} defaultOpen={platform}
      data-platform={platformPage || undefined} data-active-module={platformPage ? "platform" : activeModule}>
      <AppSidebar variant="floating" />
      <SidebarInset className="min-w-0 overflow-x-hidden lg:has-[[data-sticky-vehicle-sidebar]]:overflow-x-clip">
        <AppHeader />
        <main className={platformPage
          ? "mx-auto flex w-full min-w-0 max-w-[1600px] flex-1 flex-col gap-4 px-4 py-5 lg:px-7 lg:py-6"
          : "flex min-w-0 flex-1 flex-col gap-4 overflow-x-hidden px-4 py-4 lg:has-[[data-sticky-vehicle-sidebar]]:overflow-x-clip"}>
          {agencyContextMissing ? (
            <Navigate to="/app/platform" replace />
          ) : platformRouteDenied ? (
            <Navigate to="/app" replace />
          ) : canAccessRoute ? (
            <Outlet />
          ) : (
            <AccessDenied />
          )}
        </main>
        <footer className="shrink-0 px-4 pb-3 text-right">
          <DeveloperCredit />
        </footer>
      </SidebarInset>
    </SidebarProvider>
  );
}
