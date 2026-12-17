import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { api, ApiError } from "../api";
import { Empty, ErrorNote, Loading, useLoad } from "../components";
import { useApp } from "../context";
import { fits, label, rupees, todayIn, when } from "../format";
import type { Booking, Gym, Slot } from "../types";

export function GymDetails() {
  const { id } = useParams();
  const { user } = useApp();
  const gym = useLoad(() => api<Gym>(`/api/gyms/${id}`), [id, user?.id]);
  if (gym.error) return <ErrorNote message={gym.error} retry={gym.reload} />;
  if (!gym.data) return <Loading />;
  const g = gym.data;
  return (
    <div className="grid gap-6 lg:grid-cols-5">
      <section className="space-y-4 lg:col-span-2">
        {g.demo && <span className="tag text-lime!">Demo listing: fictional gym</span>}
        <h1>{g.name}</h1>
        <p className="text-mist">{g.description}</p>
        <dl className="card grid grid-cols-[auto_1fr] gap-x-4 gap-y-2 text-sm">
          <dt className="text-mist">Address</dt><dd>{g.addressLine}, {g.city}, {g.district}, {g.state} {g.pin}</dd>
          <dt className="text-mist">Hours</dt><dd>{g.openTime.slice(0, 5)} – {g.closeTime.slice(0, 5)}</dd>
          <dt className="text-mist">Capacity</dt><dd>{g.capacity} per hour</dd>
          <dt className="text-mist">Contact</dt><dd>{g.contactPhone ?? (user ? "Not provided" : "Log in to view")}</dd>
          <dt className="text-mist">Cancellation</dt><dd>Free up to {g.cancelCutoffHours} hours before start</dd>
          <dt className="text-mist">Verification</dt><dd>{g.demo ? "Demonstration data, not verified" : "Approved by GymFlex"}</dd>
          <dt className="text-mist">Rating</dt><dd>No reviews yet</dd>
        </dl>
        <div className="flex flex-wrap gap-1">{g.facilities.map((f) => <span key={f} className="tag">{label(f)}</span>)}</div>
      </section>
      <section className="lg:col-span-3"><BookingCalendar gym={g} /></section>
    </div>
  );
}

function BookingCalendar({ gym }: { gym: Gym }) {
  const { user } = useApp();
  const navigate = useNavigate();
  const today = todayIn(gym.timeZone);
  const [date, setDate] = useState(today);
  const [hours, setHours] = useState(1);
  const [start, setStart] = useState<string | null>(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const slots = useLoad(() => api<Slot[]>(`/api/availability?gymId=${gym.id}&date=${date}`), [gym.id, date]);
  // One key per distinct selection: double clicks and retries cannot create a second booking.
  const key = useMemo(() => crypto.randomUUID(), [date, hours, start]);

  useEffect(() => {
    const timer = setInterval(slots.reload, 20_000);   // polling keeps availability fresh in the MVP
    return () => clearInterval(timer);
  }, [date]);

  const index = slots.data?.findIndex((s) => s.startTime === start) ?? -1;
  const valid = !!slots.data && fits(slots.data, index, hours);

  const book = async () => {
    if (!user) return navigate("/login", { state: { from: `/gyms/${gym.id}` } });
    setBusy(true); setError("");
    try {
      const b = await api<Booking>("/api/bookings", { method: "POST", key, body: { gymId: gym.id, date, startTime: start, hours } });
      navigate(`/checkout/${b.id}`);
    } catch (e) {
      setError((e as Error).message);
      slots.reload();
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="card space-y-4">
      <h2>Book your hours</h2>
      <div className="grid grid-cols-2 gap-3">
        <label><span className="label">Date</span><input className="field" type="date" min={today} value={date} onChange={(e) => { setDate(e.target.value || today); setStart(null); }} /></label>
        <label><span className="label">Duration</span><select className="field" value={hours} onChange={(e) => setHours(Number(e.target.value))}>{[1, 2, 3, 4].map((h) => <option key={h} value={h}>{h} hour{h > 1 && "s"}</option>)}</select></label>
      </div>
      {slots.error ? <ErrorNote message={slots.error} retry={slots.reload} />
        : !slots.data ? <Loading />
        : slots.data.length === 0 ? <Empty>No slots left on this date. Try another day.</Empty>
        : <div className="grid grid-cols-3 gap-2 sm:grid-cols-4">
            {slots.data.map((s, i) => (
              <button key={s.startAt} disabled={!fits(slots.data!, i, hours)} aria-pressed={start === s.startTime}
                onClick={() => setStart(s.startTime)}
                className={`cursor-pointer rounded-xl border p-2 text-center disabled:cursor-not-allowed disabled:opacity-30 ${start === s.startTime ? "border-lime bg-lime text-ink" : "border-line hover:border-lime"}`}>
                <span className="block font-semibold">{s.startTime.slice(0, 5)}</span>
                <span className="text-xs">{s.remaining > 0 ? `${s.remaining} left` : "Full"}</span>
              </button>
            ))}
          </div>}
      {error && <ErrorNote message={error} />}
      <div className="flex items-center justify-between">
        <p className="text-lg">Total <strong className="text-lime">{rupees(gym.hourlyPrice * hours)}</strong></p>
        <button className="btn" disabled={!valid || busy || (!!user && user.role !== "CUSTOMER")} onClick={book}>
          {busy ? "Holding…" : user ? "Hold slot" : "Log in to book"}
        </button>
      </div>
      {user && user.role !== "CUSTOMER" && <p className="text-sm text-mist">Only customer accounts can book.</p>}
    </div>
  );
}

const METHODS = ["UPI", "DEBIT_CARD", "CREDIT_CARD", "NET_BANKING", "WALLET"];

export function Checkout() {
  const { id } = useParams();
  const loaded = useLoad(() => api<Booking>(`/api/bookings/${id}`), [id]);
  const [paid, setPaid] = useState<Booking | null>(null);
  const [method, setMethod] = useState("UPI");
  const [fail, setFail] = useState(false);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [now, setNow] = useState(Date.now());
  const [attempt, setAttempt] = useState(0);
  const key = useMemo(() => crypto.randomUUID(), [id, method, fail, attempt]);
  useEffect(() => { const t = setInterval(() => setNow(Date.now()), 1000); return () => clearInterval(t); }, []);

  if (loaded.error) return <ErrorNote message={loaded.error} retry={loaded.reload} />;
  const b = paid ?? loaded.data;
  if (!b) return <Loading />;

  if (b.status === "CONFIRMED") return (
    <div className="card mx-auto max-w-lg space-y-3 text-center">
      <p className="text-5xl text-lime" aria-hidden>✓</p>
      <h1>Booking confirmed</h1>
      <p>{b.gymName}<br />{when(b.startAt, b.timeZone)} · {b.hours} hour{b.hours > 1 && "s"} · {rupees(b.amount)}</p>
      <p className="text-sm break-all text-mist">Reference {b.id}</p>
      <p className="text-sm text-mist">Simulated payment: no money moved. QR check-in arrives in Phase 2.</p>
      <Link to="/bookings" className="btn">View my bookings</Link>
    </div>
  );

  const left = Math.max(0, Math.floor((Date.parse(b.holdExpiresAt) - now) / 1000));
  if (b.status !== "HELD" || left === 0) return <Empty>This hold has ended. <Link className="text-lime" to={`/gyms/${b.gymId}`}>Pick a slot again</Link>.</Empty>;

  const pay = async () => {
    setBusy(true); setError("");
    try {
      setPaid(await api<Booking>(`/api/bookings/${b.id}/pay`, { method: "POST", key, body: { method, simulate: fail ? "FAILURE" : "SUCCESS" } }));
    } catch (e) {
      setError((e as Error).message);
      // A definite decline needs a fresh key. An unknown outcome keeps the key so a retry cannot double charge.
      if (e instanceof ApiError && e.code === "PAYMENT_FAILED") setAttempt((n) => n + 1);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="card mx-auto max-w-lg space-y-4">
      <h1>Checkout</h1>
      <p>{b.gymName}<br />{when(b.startAt, b.timeZone)} · {b.hours} hour{b.hours > 1 && "s"}</p>
      <p className="text-2xl font-bold text-lime">{rupees(b.amount)}</p>
      <p role="timer" className="text-sm text-mist">Slot held for {Math.floor(left / 60)}:{String(left % 60).padStart(2, "0")}</p>
      <label><span className="label">Payment method</span><select className="field" value={method} onChange={(e) => setMethod(e.target.value)}>{METHODS.map((m) => <option key={m} value={m}>{label(m)}</option>)}</select></label>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={fail} onChange={(e) => setFail(e.target.checked)} /> Simulate a failed payment</label>
      <p className="rounded-xl border border-amber-400/40 bg-amber-400/10 p-3 text-sm text-amber-200">Test mode. Never enter real card or UPI details.</p>
      {error && <ErrorNote message={error} />}
      <button className="btn w-full" disabled={busy} onClick={pay}>{busy ? "Processing…" : `Pay ${rupees(b.amount)} (simulated)`}</button>
    </div>
  );
}

export function MyBookings() {
  const list = useLoad(() => api<Booking[]>("/api/bookings"), []);
  const [error, setError] = useState("");
  const cancel = async (b: Booking) => {
    if (!window.confirm(`Cancel your booking at ${b.gymName}?`)) return;
    setError("");
    try { await api(`/api/bookings/${b.id}/cancel`, { method: "POST" }); list.reload(); }
    catch (e) { setError((e as Error).message); }
  };
  if (list.error) return <ErrorNote message={list.error} retry={list.reload} />;
  if (!list.data) return <Loading />;
  return (
    <div className="space-y-4">
      <h1>My bookings</h1>
      {error && <ErrorNote message={error} />}
      {list.data.length === 0 && <Empty>No bookings yet. <Link className="text-lime" to="/gyms">Find a gym</Link>.</Empty>}
      {list.data.map((b) => (
        <article key={b.id} className="card flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2>{b.gymName}</h2>
            <p className="text-mist">{when(b.startAt, b.timeZone)} · {b.hours} h · {rupees(b.amount)}</p>
          </div>
          <div className="flex items-center gap-2">
            <span className="tag">{label(b.status)}{b.refundStatus !== "NONE" && ` · refund ${b.refundStatus.toLowerCase()}`}</span>
            {b.status === "HELD" && <Link className="btn" to={`/checkout/${b.id}`}>Pay</Link>}
            {(b.status === "HELD" || b.status === "CONFIRMED") && <button className="btn-ghost" onClick={() => cancel(b)}>Cancel</button>}
          </div>
        </article>
      ))}
    </div>
  );
}
