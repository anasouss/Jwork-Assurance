import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAdminAccess } from "./admin-access";

export default function PlatformAdminLayout() {
  const { pathname } = useLocation();
  const { sections, basePath, isPlatformMode, defaultPath } = useAdminAccess();
  const section = sections.find(item => pathname === `${basePath}/${item.key}` || pathname.startsWith(`${basePath}/${item.key}/`));
  if (!isPlatformMode) return <Navigate to="/app" replace />;
  if (!section) return <Navigate to={defaultPath} replace />;
  return (
    <div className="grid min-w-0 grid-cols-1 gap-4">
      <header>
        <h1 className="font-semibold">{section.title}</h1>
        {pathname === `${basePath}/agences` && (
          <p className="mt-1 text-sm text-muted-foreground">Identité, statut et compagnies autorisées par agence.</p>
        )}
      </header>
      <Outlet />
    </div>
  );
}
