import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate, useSearchParams } from "react-router";
import { api } from "../api";
import { ErrorNote, Field } from "../components";
import { useApp } from "../context";

export function AuthPage({ mode }: { mode: "login" | "register" }) {
  const { login } = useApp();
  const navigate = useNavigate();
  const from = (useLocation().state as { from?: string } | null)?.from;
  const [params] = useSearchParams();
  const [role, setRole] = useState(params.get("role") === "OWNER" ? "OWNER" : "CUSTOMER");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>;
    setBusy(true); setError("");
    try {
      if (mode === "register") {
        await api("/api/auth/register", { method: "POST", body: { email: f.email, password: f.password, fullName: f.fullName, phone: f.phone || null, role } });
      }
      const user = await login(f.email, f.password);
      navigate(from ?? (user.role === "OWNER" ? "/owner" : user.role === "ADMIN" ? "/admin" : "/gyms"), { replace: true });
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="card mx-auto max-w-md space-y-4">
      <h1>{mode === "login" ? "Log in" : "Create your account"}</h1>
      {mode === "register" && <>
        <div className="flex gap-2" role="group" aria-label="Account type">
          {[["CUSTOMER", "I want to work out"], ["OWNER", "I own a gym"]].map(([v, text]) =>
            <button type="button" key={v} aria-pressed={role === v} className={`chip ${role === v ? "chip-on" : ""}`} onClick={() => setRole(v)}>{text}</button>)}
        </div>
        <Field label="Full name" name="fullName" required maxLength={120} autoComplete="name" />
        <Field label="Phone (optional)" name="phone" pattern="\+?[0-9]{10,15}" autoComplete="tel" />
      </>}
      <Field label="Email" name="email" type="email" required autoComplete="email" />
      <Field label={mode === "register" ? "Password (12 characters or more)" : "Password"} name="password" type="password" required
        minLength={mode === "register" ? 12 : 1} autoComplete={mode === "register" ? "new-password" : "current-password"} />
      {error && <ErrorNote message={error} />}
      <button className="btn w-full" disabled={busy}>{busy ? "Please wait…" : mode === "login" ? "Log in" : "Register"}</button>
      <p className="text-center text-sm text-mist">
        {mode === "login" ? <>New here? <Link className="text-lime" to="/register">Create an account</Link></> : <>Already registered? <Link className="text-lime" to="/login">Log in</Link></>}
      </p>
    </form>
  );
}
