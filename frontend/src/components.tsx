import L from "leaflet";
import { useEffect, useRef, useState, type ReactNode } from "react";
import { Link, Navigate, useLocation } from "react-router";
import { useApp } from "./context";
import { label, rupees } from "./format";
import type { Listing, Role } from "./types";

/** Loads data and exposes the three states every screen must handle. */
export function useLoad<T>(load: () => Promise<T>, deps: unknown[]) {
  const [state, setState] = useState<{ data?: T; error?: string; loading: boolean }>({ loading: true });
  const [tick, setTick] = useState(0);
  useEffect(() => {
    let live = true;
    setState((s) => ({ ...s, loading: true, error: undefined }));
    load().then((data) => live && setState({ data, loading: false }))
      .catch((e) => live && setState({ error: e.message, loading: false }));
    return () => { live = false; };
  }, [...deps, tick]);
  return { ...state, reload: () => setTick((n) => n + 1) };
}

export const Loading = () => <p role="status" className="animate-pulse py-10 text-center text-mist">{useApp().t("loading")}</p>;
export const Empty = ({ children }: { children: ReactNode }) => <div className="card text-center text-mist">{children}</div>;
export const ErrorNote = ({ message, retry }: { message: string; retry?: () => void }) => (
  <div role="alert" className="rounded-xl border border-red-500/50 bg-red-500/10 p-4 text-red-200">
    {message} {retry && <button className="btn-ghost ml-3" onClick={retry}>Try again</button>}
  </div>
);

export function Field({ label: text, ...props }: { label: string } & React.InputHTMLAttributes<HTMLInputElement>) {
  return <label className="block"><span className="label">{text}</span><input className="field" {...props} /></label>;
}

export function RequireRole({ role, children }: { role: Role; children: ReactNode }) {
  const { user, ready } = useApp();
  const location = useLocation();
  if (!ready) return <Loading />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  // Convenience only. The API enforces roles; the browser cannot be trusted to.
  if (user.role !== role) return <Empty>This page needs a {role.toLowerCase()} account.</Empty>;
  return <>{children}</>;
}

export function GymCard({ gym }: { gym: Listing }) {
  const { t } = useApp();
  const hue = [...gym.id].reduce((n, c) => n + c.charCodeAt(0), 0) % 60;
  return (
    <Link to={`/gyms/${gym.id}`} className="card group block overflow-hidden !p-0 transition hover:-translate-y-1 hover:border-lime hover:text-white">
      <div aria-hidden className="flex h-28 items-end p-4" style={{ background: `linear-gradient(135deg, hsl(${70 + hue} 70% 28%), #14171a)` }}>
        {gym.demo && <span className="rounded-full bg-ink/80 px-2 py-0.5 text-xs text-lime">{t("demo")}</span>}
      </div>
      <div className="space-y-2 p-4">
        <h3 className="font-semibold group-hover:text-lime">{gym.name}</h3>
        <p className="text-sm text-mist">{gym.addressLine} · {gym.pin}{gym.distanceKm != null && ` · ${gym.distanceKm} km`}</p>
        <p><span className="text-lg font-bold text-lime">{rupees(gym.hourlyPrice)}</span> <span className="text-sm text-mist">{t("perHour")}</span></p>
        <div className="flex flex-wrap gap-1">{gym.facilities.slice(0, 4).map((f) => <span key={f} className="tag">{label(f)}</span>)}</div>
      </div>
    </Link>
  );
}

export function GymMap({ gyms, center }: { gyms: Listing[]; center: [number, number] }) {
  const element = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const map = L.map(element.current!).setView(center, 13);
    L.tileLayer(import.meta.env.VITE_TILE_URL ?? "https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
      attribution: "&copy; OpenStreetMap contributors", maxZoom: 19,
    }).addTo(map);
    gyms.forEach((g) => {
      const popup = document.createElement("a");   // built with DOM APIs: owner-supplied names are never parsed as HTML
      popup.href = `/gyms/${g.id}`;
      popup.textContent = `${g.name} · ${rupees(g.hourlyPrice)}`;
      L.circleMarker([g.latitude, g.longitude], { radius: 9, color: "#101214", weight: 2, fillColor: "#b6f23a", fillOpacity: 1 })
        .bindPopup(popup).addTo(map);
    });
    return () => { map.remove(); };
  }, [gyms, center[0], center[1]]);
  return <div ref={element} aria-label="Map of gyms" className="h-[480px] w-full overflow-hidden rounded-2xl border border-line" />;
}
