import { useState, type FormEvent } from "react";
import { api } from "../api";
import { Empty, ErrorNote, Field, Loading, useLoad } from "../components";
import { useApp } from "../context";
import { label, rupees } from "../format";
import type { City, Gym } from "../types";

export function OwnerDashboard() {
  const { cities } = useApp();
  const gyms = useLoad(() => api<Gym[]>("/api/owner/gyms"), []);
  const facilities = useLoad(() => api<string[]>("/api/facilities"), []);
  const [chosen, setChosen] = useState<string[]>([]);
  const [error, setError] = useState("");
  const [done, setDone] = useState("");
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = e.currentTarget;
    const f = Object.fromEntries(new FormData(form)) as Record<string, string>;
    setBusy(true); setError(""); setDone("");
    try {
      await api("/api/owner/gyms", { method: "POST", body: { ...f, latitude: Number(f.latitude), longitude: Number(f.longitude), hourlyPrice: f.hourlyPrice, capacity: Number(f.capacity), contactPhone: f.contactPhone || null, facilities: chosen } });
      form.reset(); setChosen([]); setDone("Submitted. An administrator will review it."); gyms.reload();
    } catch (err) { setError((err as Error).message); }
    finally { setBusy(false); }
  };

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <section className="space-y-3">
        <h1>My gyms</h1>
        {gyms.error ? <ErrorNote message={gyms.error} retry={gyms.reload} /> : !gyms.data ? <Loading /> : gyms.data.length === 0 ? <Empty>No gyms submitted yet.</Empty>
          : gyms.data.map((g) => (
            <article key={g.id} className="card">
              <div className="flex justify-between gap-2"><h2>{g.name}</h2><span className="tag">{label(g.status)}</span></div>
              <p className="text-mist">{g.city} {g.pin} · {rupees(g.hourlyPrice)}/h · capacity {g.capacity}</p>
              {g.rejectionReason && <p className="text-sm text-red-300">{g.rejectionReason}</p>}
            </article>
          ))}
      </section>
      <form onSubmit={submit} className="card space-y-3">
        <h2>Register a gym</h2>
        <label className="block"><span className="label">City</span><select className="field" name="citySlug" required>{cities.map((c) => <option key={c.slug} value={c.slug}>{c.nameEn} ({c.pins.join(", ")})</option>)}</select></label>
        <Field label="Gym name" name="name" required maxLength={120} />
        <label className="block"><span className="label">Description</span><textarea className="field" name="description" required maxLength={2000} /></label>
        <Field label="Address" name="addressLine" required maxLength={300} />
        <div className="grid grid-cols-3 gap-2">
          <Field label="PIN code" name="pin" required pattern="[1-9][0-9]{5}" />
          <Field label="Latitude" name="latitude" required type="number" step="any" />
          <Field label="Longitude" name="longitude" required type="number" step="any" />
          <Field label="₹ per hour" name="hourlyPrice" required type="number" min={1} step="0.01" />
          <Field label="Capacity" name="capacity" required type="number" min={1} max={500} />
          <Field label="Phone" name="contactPhone" pattern="\+?[0-9]{10,15}" />
          <Field label="Opens" name="openTime" required type="time" step={3600} defaultValue="06:00" />
          <Field label="Closes" name="closeTime" required type="time" step={3600} defaultValue="22:00" />
        </div>
        <fieldset className="flex flex-wrap gap-2"><legend className="label">Facilities</legend>
          {facilities.data?.map((f) => <button type="button" key={f} aria-pressed={chosen.includes(f)} className={`chip ${chosen.includes(f) ? "chip-on" : ""}`} onClick={() => setChosen(chosen.includes(f) ? chosen.filter((x) => x !== f) : [...chosen, f])}>{label(f)}</button>)}
        </fieldset>
        {error && <ErrorNote message={error} />}
        <p role="status" className="text-lime">{done}</p>
        <button className="btn" disabled={busy}>Submit for approval</button>
      </form>
    </div>
  );
}

export function AdminDashboard() {
  const pending = useLoad(() => api<Gym[]>("/api/admin/gyms?status=PENDING"), []);
  const cities = useLoad(() => api<City[]>("/api/admin/locations/cities"), []);
  const commission = useLoad(() => api<{ ratePercent: number }>("/api/admin/commission"), []);
  const [rate, setRate] = useState("");
  const [error, setError] = useState("");
  const run = async (action: () => Promise<unknown>, after: () => void) => {
    setError("");
    try { await action(); after(); } catch (e) { setError((e as Error).message); }
  };

  return (
    <div className="space-y-6">
      <h1>Administration</h1>
      {error && <ErrorNote message={error} />}
      <section className="space-y-3">
        <h2>Gyms awaiting approval</h2>
        {pending.error ? <ErrorNote message={pending.error} retry={pending.reload} /> : !pending.data ? <Loading /> : pending.data.length === 0 ? <Empty>The queue is empty.</Empty>
          : pending.data.map((g) => (
            <article key={g.id} className="card flex flex-wrap items-center justify-between gap-3">
              <div><h2>{g.name}</h2><p className="text-mist">{g.addressLine}, {g.city} {g.pin} · {rupees(g.hourlyPrice)}/h</p><p className="text-sm text-mist">{g.description}</p></div>
              <div className="flex gap-2">
                <button className="btn" onClick={() => run(() => api(`/api/admin/gyms/${g.id}/decision`, { method: "POST", body: { approve: true } }), pending.reload)}>Approve</button>
                <button className="btn-ghost" onClick={() => { const reason = window.prompt("Reason for rejection"); if (reason) run(() => api(`/api/admin/gyms/${g.id}/decision`, { method: "POST", body: { approve: false, reason } }), pending.reload); }}>Reject</button>
              </div>
            </article>
          ))}
      </section>
      <section className="card space-y-3">
        <h2>Serviceable cities</h2>
        {cities.error && <ErrorNote message={cities.error} retry={cities.reload} />}
        <ul className="divide-y divide-line">
          {cities.data?.map((c) => (
            <li key={c.id} className="flex items-center justify-between py-2">
              <span>{c.nameEn} <span className="text-sm text-mist">{c.state} · {c.pins.join(", ") || "no PIN codes"}</span></span>
              <button className="btn-ghost ml-auto mr-2" onClick={() => { const pin = window.prompt(`PIN code to add to ${c.nameEn}`)?.trim(); if (pin) run(() => api(`/api/admin/locations/cities/${c.id}/pins`, { method: "POST", body: { pins: [pin] } }), cities.reload); }}>Add PIN</button>
              <button className={`chip ${c.enabled ? "chip-on" : ""}`} aria-pressed={c.enabled} onClick={() => run(() => api(`/api/admin/locations/cities/${c.id}`, { method: "PATCH", body: { enabled: !c.enabled } }), cities.reload)}>{c.enabled ? "Enabled" : "Disabled"}</button>
            </li>
          ))}
        </ul>
        <p className="text-sm text-mist">A city needs at least one PIN code before owners can register a gym there. Add new cities through the API (see docs/api).</p>
      </section>
      <form className="card flex flex-wrap items-end gap-3" onSubmit={(e) => { e.preventDefault(); run(() => api("/api/admin/commission", { method: "POST", body: { ratePercent: rate } }), () => { setRate(""); commission.reload(); }); }}>
        <div className="grow"><h2>Platform commission</h2><p className="text-mist">Current rate: {commission.data ? `${commission.data.ratePercent}%` : "…"}. Applies to new payments only.</p></div>
        <input className="field max-w-32" aria-label="New commission percent" type="number" min={0} max={50} step="0.01" required value={rate} onChange={(e) => setRate(e.target.value)} />
        <button className="btn">Update</button>
      </form>
    </div>
  );
}
