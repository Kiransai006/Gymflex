import { useState, type FormEvent } from "react";
import { Link, useNavigate, useSearchParams } from "react-router";
import { api } from "../api";
import { Empty, ErrorNote, GymCard, GymMap, Loading, useLoad } from "../components";
import { useApp } from "../context";
import { label } from "../format";
import type { Listing } from "../types";

const POPULAR = ["WEIGHT_TRAINING", "CARDIO", "AIR_CONDITIONING", "PERSONAL_TRAINING", "SHOWERS", "PARKING", "WOMEN_ONLY_SESSIONS", "CROSSFIT"];

export function Landing() {
  const { t, city, cityName, citiesError } = useApp();
  const navigate = useNavigate();
  const [q, setQ] = useState("");
  const gyms = useLoad(() => (city ? api<Listing[]>(`/api/gyms?city=${city.slug}&sort=price`) : Promise.resolve([])), [city?.slug]);
  const search = (e: FormEvent) => { e.preventDefault(); navigate(`/gyms?q=${encodeURIComponent(q)}`); };
  return (
    <div className="space-y-12">
      <section className="rounded-3xl border border-line bg-[radial-gradient(circle_at_top_right,#33470f,#1a1d21_55%)] px-6 py-14 md:px-12">
        {city && <p className="mb-4 text-sm text-lime">📍 {cityName(city)}, {city.state}{city.pins[0] ? ` – ${city.pins[0]}` : ""}</p>}
        <h1 className="max-w-2xl text-4xl! leading-tight md:text-6xl!">{t("headline")}</h1>
        <p className="mt-4 max-w-xl text-lg text-mist">{t("subhead").replace("{city}", city ? cityName(city) : "…")}</p>
        <form onSubmit={search} className="mt-8 flex max-w-xl flex-col gap-3 sm:flex-row">
          <input className="field" aria-label={t("search")} placeholder={t("search")} value={q} onChange={(e) => setQ(e.target.value)} />
          <button className="btn">{t("searchButton")}</button>
        </form>
      </section>
      <section>
        <h2 className="mb-4">{t("facilities")}</h2>
        <div className="flex flex-wrap gap-2">{POPULAR.map((f) => <Link key={f} to={`/gyms?facility=${f}`} className="chip">{label(f)}</Link>)}</div>
      </section>
      <section>
        <h2 className="mb-4">{t("nearby")}</h2>
        {citiesError && <ErrorNote message={citiesError} />}
        {gyms.loading ? <Loading /> : gyms.error ? <ErrorNote message={gyms.error} retry={gyms.reload} />
          : gyms.data!.length === 0 ? <Empty>{t("noGyms")}</Empty>
          : <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{gyms.data!.slice(0, 6).map((g) => <GymCard key={g.id} gym={g} />)}</div>}
      </section>
      <section className="card flex flex-col items-start justify-between gap-4 md:flex-row md:items-center">
        <div><h2>{t("ownerTitle")}</h2><p className="text-mist">{t("ownerText")}</p></div>
        <Link to="/register?role=OWNER" className="btn">{t("ownerCta")}</Link>
      </section>
    </div>
  );
}

export function Discover() {
  const { t, city } = useApp();
  const [params, setParams] = useSearchParams();
  const [here, setHere] = useState<{ lat: number; lon: number } | null>(null);
  const [locationNote, setLocationNote] = useState("");
  const [showMap, setShowMap] = useState(false);
  const selected = params.getAll("facility");

  const query = new URLSearchParams(params);
  if (city) query.set("city", city.slug);
  if (here) { query.set("lat", String(here.lat)); query.set("lon", String(here.lon)); }
  const facilities = useLoad(() => api<string[]>("/api/facilities"), []);
  const gyms = useLoad(() => (city ? api<Listing[]>(`/api/gyms?${query}`) : Promise.resolve([])), [query.toString()]);

  const set = (name: string, value: string) => {
    const next = new URLSearchParams(params);
    value ? next.set(name, value) : next.delete(name);
    setParams(next, { replace: true });
  };
  const toggle = (f: string) => {
    const next = new URLSearchParams(params);
    next.delete("facility");
    (selected.includes(f) ? selected.filter((x) => x !== f) : [...selected, f]).forEach((x) => next.append("facility", x));
    setParams(next, { replace: true });
  };
  const locate = () => navigator.geolocation?.getCurrentPosition(
    (p) => { setHere({ lat: p.coords.latitude, lon: p.coords.longitude }); set("sort", "distance"); setLocationNote("Sorted by distance from you."); },
    () => setLocationNote("Location permission was not granted. You can still search by PIN code."),
  );

  return (
    <div className="space-y-5">
      <h1>{t("discover")}</h1>
      <div className="card grid gap-3 md:grid-cols-4">
        <input className="field" aria-label={t("search")} placeholder={t("search")} value={params.get("q") ?? ""} onChange={(e) => set("q", e.target.value)} />
        <input className="field" aria-label="PIN code" placeholder="PIN code" inputMode="numeric" maxLength={6} value={params.get("pin") ?? ""} onChange={(e) => set("pin", e.target.value)} />
        <input className="field" aria-label="Maximum price per hour" placeholder="Max ₹ per hour" type="number" min={1} value={params.get("maxPrice") ?? ""} onChange={(e) => set("maxPrice", e.target.value)} />
        <select className="field" aria-label="Sort by" value={params.get("sort") ?? ""} onChange={(e) => set("sort", e.target.value)}>
          <option value="">Name</option><option value="price">Price: low to high</option><option value="distance" disabled={!here}>Distance</option>
        </select>
      </div>
      <div className="flex flex-wrap gap-2">
        {facilities.data?.map((f) => <button key={f} aria-pressed={selected.includes(f)} className={`chip ${selected.includes(f) ? "chip-on" : ""}`} onClick={() => toggle(f)}>{label(f)}</button>)}
      </div>
      <div className="flex flex-wrap items-center gap-3">
        <button className="btn-ghost" onClick={locate}>Use my location</button>
        <button className="btn-ghost" onClick={() => setShowMap(!showMap)}>{showMap ? "List view" : "Map view"}</button>
        <span role="status" className="text-sm text-mist">{locationNote}</span>
      </div>
      {gyms.error ? <ErrorNote message={gyms.error} retry={gyms.reload} />
        : !gyms.data ? <Loading />
        : gyms.data.length === 0 ? <Empty>{t("noGyms")}</Empty>
        : showMap && city ? <GymMap gyms={gyms.data} center={[city.latitude, city.longitude]} />
        : <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{gyms.data.map((g) => <GymCard key={g.id} gym={g} />)}</div>}
    </div>
  );
}

const STATIC = {
  contact: ["Contact and support", "Support channels are not set up yet. Publish a support email and phone number here before launch."],
  privacy: ["Privacy policy", "Draft placeholder. A qualified adviser must write this policy, including obligations under India's Digital Personal Data Protection Act, before real users sign up."],
  terms: ["Terms and conditions", "Draft placeholder. Terms for bookings, cancellations, refunds and gym owner obligations need legal drafting before launch."],
} as const;

export function StaticPage({ page }: { page: keyof typeof STATIC }) {
  return <article className="card max-w-2xl space-y-3"><h1>{STATIC[page][0]}</h1><p className="text-mist">{STATIC[page][1]}</p></article>;
}
