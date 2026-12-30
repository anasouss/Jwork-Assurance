import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { format } from "date-fns";
import { fr } from "date-fns/locale";
import {
  Building2,
  CalendarClock,
  CircleDollarSign,
  ArrowUpRight,
  FileText,
  LoaderCircle,
  ReceiptText,
  RefreshCw,
  Users,
} from "lucide-react";
import type { LucideIcon } from "lucide-react";
import { Link, useNavigate } from "react-router-dom";
import { Bar, BarChart, CartesianGrid, Line, LineChart, XAxis, YAxis } from "recharts";
import { toast } from "@/lib/toast";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  ChartContainer,
  ChartLegend,
  ChartLegendContent,
  ChartTooltip,
  ChartTooltipContent,
  type ChartConfig,
} from "@/components/ui/chart";
import { DatePicker } from "@/components/ui/date-picker";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { adminApi } from "@/features/admin/api";
import { moneyAmount } from "@/features/production/utils/format";
import { useDashboardDateRange, type DatePreset } from "@/hooks/use-dashboard-date-range";
import { useAuthStore } from "@/store/auth-store";
import { platformDashboardApi } from "../api";
import type { PlatformAgencyRow, PlatformProductionTrendPoint } from "../types";

const presets: Array<{ value: DatePreset; label: string }> = [
  { value: "7d", label: "7 jours" },
  { value: "30d", label: "30 jours" },
  { value: "thisMonth", label: "Ce mois" },
  { value: "3m", label: "3 mois" },
];

const productionChartConfig = {
  primeNette: { label: "Prime nette", color: "#2563eb" },
  primeTotale: { label: "Production TTC", color: "#059669" },
} satisfies ChartConfig;

const portfolioChartConfig = {
  activeContracts: { label: "Contrats actifs", color: "#059669" },
  draftContracts: { label: "Brouillons", color: "#d97706" },
  prospects: { label: "Prospections", color: "#7c3aed" },
} satisfies ChartConfig;

export default function PlatformDashboardPage() {
  const navigate = useNavigate();
  const range = useDashboardDateRange("30d");
  const [agencyId, setAgencyId] = useState("ALL");
  const enterAgencyContext = useAuthStore((state) => state.enterAgencyContext);
  const switching = useAuthStore((state) => state.isSwitchingContext);
  const agencies = useQuery({
    queryKey: ["admin", "agencies"],
    queryFn: adminApi.agencies,
    staleTime: 5 * 60_000,
  });
  const dashboard = useQuery({
    queryKey: ["platform-dashboard", range.fromStr, range.toStr, agencyId],
    queryFn: () => platformDashboardApi.get({
      dateDu: range.fromStr,
      dateAu: range.toStr,
      agenceId: agencyId === "ALL" ? undefined : agencyId,
    }),
    staleTime: 60_000,
  });

  async function openAgency(row: PlatformAgencyRow) {
    if (row.statut !== "ACTIVE") {
      toast.error("Seule une agence active peut être ouverte");
      return;
    }
    try {
      await enterAgencyContext(row.id);
      navigate("/app", { replace: true });
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Agence impossible à ouvrir");
    }
  }

  return (
    <div className="grid min-w-0 grid-cols-1 gap-5">
      <header className="grid grid-cols-1 gap-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h1 className="font-semibold">Vue d’ensemble</h1>
          <Button asChild variant="outline"><Link to="/app/platform/admin/agences">
            <Building2 />Gérer les agences
          </Link></Button>
        </div>
        <div className="grid items-end gap-3 border-y py-3 sm:grid-cols-2 xl:grid-cols-[minmax(0,1fr)_180px_180px_auto]">
          <label className="grid gap-1.5 text-sm">
            <span className="font-medium">Agence</span>
            <Select value={agencyId} onValueChange={setAgencyId}>
              <SelectTrigger className="w-full min-w-0"><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">Toutes les agences</SelectItem>
                {(agencies.data ?? []).map((agency) => (
                  <SelectItem key={agency.id} value={agency.id}>{agency.code} · {agency.nom}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </label>
          <label className="grid gap-1.5 text-sm">
            <span className="font-medium">Date du</span>
            <DatePicker
              date={range.fromStr}
              maxDate={dateOnly(range.toStr)}
              onSelect={(date) => {
                if (date) range.setCustomRange(date, range.to);
              }}
            />
          </label>
          <label className="grid gap-1.5 text-sm">
            <span className="font-medium">Date au</span>
            <DatePicker
              date={range.toStr}
              minDate={dateOnly(range.fromStr)}
              onSelect={(date) => {
                if (date) range.setCustomRange(range.from, date);
              }}
            />
          </label>
          <div className="grid min-w-0 gap-1.5 text-sm sm:col-span-2 xl:col-span-1">
            <span className="font-medium">Période rapide</span>
            <div className="flex h-9 items-center gap-1 rounded-md border bg-muted/30 p-1">
              {presets.map((preset) => (
                <Button
                  key={preset.value}
                  type="button"
                  size="sm"
                  variant={range.activePreset === preset.value ? "default" : "ghost"}
                  className="h-7 min-w-0 flex-1 px-1 text-xs sm:px-3 sm:text-sm"
                  onClick={() => range.setPreset(preset.value)}
                >
                  {preset.label}
                </Button>
              ))}
            </div>
          </div>
        </div>
      </header>

      {agencies.isError && <Button variant="outline" className="justify-self-start" onClick={() => agencies.refetch()}>
        <RefreshCw /> Recharger les agences
      </Button>}
      {dashboard.isLoading ? (
        <div className="grid min-h-80 place-items-center text-sm text-muted-foreground">
          <LoaderCircle className="mb-2 size-6 animate-spin" />
          Chargement des indicateurs
        </div>
      ) : dashboard.isError || !dashboard.data ? (
        <div className="grid min-h-80 place-items-center text-center">
          <div>
            <p className="font-medium">Indicateurs indisponibles</p>
            <p className="mt-1 text-sm text-muted-foreground">
              {dashboard.error instanceof Error ? dashboard.error.message : "La vue plateforme n'a pas pu être chargée."}
            </p>
            <Button className="mt-3" variant="outline" onClick={() => dashboard.refetch()}>
              <RefreshCw className="size-4" /> Réessayer
            </Button>
          </div>
        </div>
      ) : (
        <>
          <section aria-label="Situation actuelle" className="grid grid-cols-2 gap-px overflow-hidden rounded-md border bg-border lg:grid-cols-4">
            <Metric icon={Building2} label="Agences actives" value={String(dashboard.data.summary.activeAgencies)} detail={`sur ${dashboard.data.summary.totalAgencies}`} />
            <Metric icon={Users} label="Utilisateurs actifs" value={String(dashboard.data.summary.activeUsers)} detail={`sur ${dashboard.data.summary.totalUsers}`} />
            <Metric icon={FileText} label="Contrats actifs" value={String(dashboard.data.summary.activeContracts)} />
            <Metric icon={CalendarClock} label="Échéances sous 30 j" value={String(dashboard.data.summary.upcomingExpiries)} />
          </section>
          <section className="min-w-0">
            <div className="flex items-center justify-between pb-3">
              <div>
                <h2 className="font-semibold">Agences</h2>
                <p className="text-sm text-muted-foreground">Portefeuille actuel et production de la période en DH.</p>
              </div>
              <Badge variant="info">{dashboard.data.summary.displayedAgencies} agence(s)</Badge>
            </div>
            <div className="overflow-hidden rounded-md border"><Table>
              <TableHeader className="bg-muted/40">
                <TableRow>
                  <TableHead>Agence</TableHead>
                  <TableHead>Statut</TableHead>
                  <TableHead className="text-right">Utilisateurs</TableHead>
                  <TableHead className="text-right">Portefeuille</TableHead>
                  <TableHead className="text-right">Échéances 30 j</TableHead>
                  <TableHead className="text-right">Quittances</TableHead>
                  <TableHead className="text-right">Prime nette</TableHead>
                  <TableHead className="text-right">Taxes et frais</TableHead>
                  <TableHead className="text-right">TTC</TableHead>
                  <TableHead className="w-28 text-right">Action</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {dashboard.data.agencies.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={10} className="h-28 text-center text-muted-foreground">
                      Aucune agence ne correspond à la sélection.
                    </TableCell>
                  </TableRow>
                ) : dashboard.data.agencies.map((row) => (
                  <TableRow key={row.id}>
                    <TableCell>
                      <div className="font-medium">{row.nom}</div>
                      <div className="text-xs text-muted-foreground">{row.code}{row.ville ? ` · ${row.ville}` : ""}</div>
                    </TableCell>
                    <TableCell><AgencyStatus status={row.statut} /></TableCell>
                    <TableCell className="text-right tabular-nums">
                      <div className="font-medium">{row.activeUsers} actifs</div>
                      <div className="text-xs text-muted-foreground">{row.totalUsers} au total</div>
                    </TableCell>
                    <TableCell className="text-right tabular-nums">
                      <div className="font-medium">{row.activeContracts} actifs</div>
                      <div className="text-xs text-muted-foreground">{row.draftContracts} brouillon(s) · {row.prospects} prospection(s)</div>
                    </TableCell>
                    <TableCell className="text-right font-medium tabular-nums">{row.upcomingExpiries}</TableCell>
                    <TableCell className="text-right tabular-nums">{row.quittances}</TableCell>
                    <TableCell className="text-right tabular-nums">{moneyAmount(row.primeNette)}</TableCell>
                    <TableCell className="text-right tabular-nums">{moneyAmount(row.taxes)}</TableCell>
                    <TableCell className="text-right font-semibold tabular-nums">{moneyAmount(row.primeTotale)}</TableCell>
                    <TableCell className="text-right">
                      <Button size="sm" variant="outline" disabled={switching || row.statut !== "ACTIVE"} onClick={() => void openAgency(row)}>
                        Ouvrir <ArrowUpRight />
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table></div>
          </section>
          <section className="grid gap-3">
            <h2 className="font-semibold">Production de la période (DH)</h2>
            <div className="grid grid-cols-2 gap-px overflow-hidden rounded-md border bg-border lg:grid-cols-4">
              <Metric icon={ReceiptText} label="Quittances" value={String(dashboard.data.summary.quittances)} />
              <Metric icon={CircleDollarSign} label="Prime nette" value={moneyAmount(dashboard.data.summary.primeNette)} />
              <Metric icon={CircleDollarSign} label="Taxes et frais" value={moneyAmount(dashboard.data.summary.taxes)} />
              <Metric icon={CircleDollarSign} label="Total TTC" value={moneyAmount(dashboard.data.summary.primeTotale)} />
            </div>
          </section>
          <section className={dashboard.data.agencies.length > 1 ? "grid min-w-0 grid-cols-1 gap-5 xl:grid-cols-2" : "grid min-w-0 grid-cols-1"}>
            <DashboardPanel
              title="Évolution de la production"
              description="Prime nette et montant TTC dans le temps sur la période sélectionnée."
            >
              <ProductionTrendChart rows={dashboard.data.productionTrend} />
            </DashboardPanel>
            {dashboard.data.agencies.length > 1 && <DashboardPanel
              title="Portefeuille par agence · Top 10 par contrats actifs"
              description="Contrats actifs, brouillons et prospections actuellement enregistrés."
            >
              <AgencyPortfolioChart rows={dashboard.data.agencies} />
            </DashboardPanel>}
          </section>
        </>
      )}
    </div>
  );
}

function Metric({ icon: Icon, label, value, detail }: { icon: LucideIcon; label: string; value: string; detail?: string }) {
  return (
    <div className="min-w-0 bg-card px-4 py-3">
      <div className="flex items-center gap-2 text-sm text-muted-foreground"><Icon className="size-4 shrink-0 text-primary" />{label}</div>
      <div className="mt-1 text-xl font-semibold tabular-nums [overflow-wrap:anywhere]">{value}
        {detail && <span className="ml-2 text-sm font-normal text-muted-foreground">{detail}</span>}
      </div>
    </div>
  );
}

function AgencyStatus({ status }: { status: PlatformAgencyRow["statut"] }) {
  if (status === "ACTIVE") return <Badge variant="success">Active</Badge>;
  if (status === "SUSPENDED") return <Badge variant="warning">Suspendue</Badge>;
  return <Badge variant="gray">Archivée</Badge>;
}

function DashboardPanel({
  title,
  description,
  children,
}: {
  title: string;
  description: string;
  children: React.ReactNode;
}) {
  return (
    <section className="min-w-0 rounded-md border bg-card">
      <div className="border-b px-5 py-4">
        <h2 className="font-semibold">{title}</h2>
        <p className="mt-1 text-xs text-muted-foreground">{description}</p>
      </div>
      <div className="p-4 sm:p-5">{children}</div>
    </section>
  );
}

function ProductionTrendChart({ rows }: { rows: PlatformProductionTrendPoint[] }) {
  const hasProduction = rows.some((row) => row.primeTotale !== 0 || row.primeNette !== 0);
  if (!rows.length || !hasProduction) return <EmptyChart message="Aucune production sur cette période." />;
  const monthly = rows[0]?.granularite === "MONTH";
  const chartRows = rows.map((row) => ({
    ...row,
    label: format(dateOnly(row.date), monthly ? "MMM yy" : "dd MMM", { locale: fr }),
  }));

  return (
    <ChartContainer config={productionChartConfig} className="h-[300px] w-full aspect-auto">
      <LineChart data={chartRows} margin={{ left: 4, right: 12, top: 12, bottom: 0 }}>
        <CartesianGrid vertical={false} />
        <XAxis dataKey="label" tickLine={false} axisLine={false} minTickGap={28} />
        <YAxis tickLine={false} axisLine={false} width={72} tickFormatter={(value) => compactMoney(Number(value))} />
        <ChartTooltip
          cursor={false}
          content={<ChartTooltipContent formatter={(value: unknown) => moneyAmount(Number(value))} />}
        />
        <ChartLegend content={<ChartLegendContent />} />
        <Line dataKey="primeTotale" type="linear" stroke="var(--color-primeTotale)" strokeWidth={2.5} dot={rows.length === 1} activeDot={{ r: 4 }} />
        <Line dataKey="primeNette" type="linear" stroke="var(--color-primeNette)" strokeDasharray="5 4" strokeWidth={2} dot={rows.length === 1} activeDot={{ r: 4 }} />
      </LineChart>
    </ChartContainer>
  );
}

function AgencyPortfolioChart({ rows }: { rows: PlatformAgencyRow[] }) {
  const chartRows = [...rows]
    .filter((row) => row.activeContracts + row.draftContracts + row.prospects > 0)
    .sort((left, right) => right.activeContracts - left.activeContracts)
    .slice(0, 10);
  if (!chartRows.length) return <EmptyChart message="Aucun dossier enregistré." />;

  return (
    <ChartContainer config={portfolioChartConfig} className="h-[300px] w-full aspect-auto">
      <BarChart data={chartRows} layout="vertical" margin={{ left: 8, right: 14 }}>
        <CartesianGrid horizontal={false} />
        <XAxis type="number" allowDecimals={false} tickLine={false} axisLine={false} />
        <YAxis type="category" dataKey="code" tickLine={false} axisLine={false} width={92} />
        <ChartTooltip
          cursor={{ fill: "rgba(148, 163, 184, 0.10)" }}
          content={<ChartTooltipContent formatter={(value: unknown) => `${Number(value).toLocaleString("fr-FR")} dossier(s)`} />}
        />
        <ChartLegend content={<ChartLegendContent />} />
        <Bar dataKey="activeContracts" stackId="portfolio" fill="var(--color-activeContracts)" radius={[3, 0, 0, 3]} />
        <Bar dataKey="draftContracts" stackId="portfolio" fill="var(--color-draftContracts)" />
        <Bar dataKey="prospects" stackId="portfolio" fill="var(--color-prospects)" radius={[0, 3, 3, 0]} />
      </BarChart>
    </ChartContainer>
  );
}

function EmptyChart({ message }: { message: string }) {
  return <div className="grid min-h-[300px] place-items-center text-sm text-muted-foreground">{message}</div>;
}

function compactMoney(value: number) {
  if (Math.abs(value) >= 1_000_000) return `${moneyAmount(value / 1_000_000)} M`;
  if (Math.abs(value) >= 1_000) return `${moneyAmount(value / 1_000)} k`;
  return moneyAmount(value);
}

function dateOnly(value: string) {
  return new Date(`${value}T00:00:00`);
}
