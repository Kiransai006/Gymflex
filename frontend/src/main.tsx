import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter, Link, Route, Routes } from "react-router";
import { Empty, RequireRole } from "./components";
import { AppProvider, useApp } from "./context";
import "./index.css";
import { AuthPage } from "./pages/Auth";
import { Checkout, GymDetails, MyBookings } from "./pages/Booking";
import { AdminDashboard, OwnerDashboard } from "./pages/Business";
import { Discover, Landing, StaticPage } from "./pages/Public";

function Header() {
  const { t, user, logout, cities, city, setCitySlug, lang, setLang, cityName } = useApp();
  return (
    <header className="border-b border-line">
      <nav className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-5 gap-y-2 px-4 py-4">
        <Link to="/" className="text-xl font-black">Gym<span className="text-lime">Flex</span></Link>
        <select aria-label={t("location")} className="rounded-full border border-line bg-panel px-3 py-1 text-sm" value={city?.slug ?? ""} onChange={(e) => setCitySlug(e.target.value)}>
          {cities.map((c) => <option key={c.slug} value={c.slug}>{cityName(c)}, {c.state}{c.pins[0] ? ` – ${c.pins[0]}` : ""}</option>)}
        </select>
        <div className="ml-auto flex flex-wrap items-center gap-4 text-sm">
          <Link to="/gyms">{t("discover")}</Link>
          {user?.role === "CUSTOMER" && <Link to="/bookings">{t("bookings")}</Link>}
          {user?.role === "OWNER" && <Link to="/owner">{t("owner")}</Link>}
          {user?.role === "ADMIN" && <Link to="/admin">{t("admin")}</Link>}
          <button className="cursor-pointer" onClick={() => setLang(lang === "en" ? "te" : "en")}>{lang === "en" ? "తెలుగు" : "English"}</button>
          {user ? <button className="btn-ghost" onClick={logout}>{t("logout")}</button> : <Link to="/login" className="btn-ghost">{t("login")}</Link>}
        </div>
      </nav>
    </header>
  );
}

function App() {
  return (
    <>
      <Header />
      <main className="mx-auto max-w-6xl px-4 py-8">
        <Routes>
          <Route path="/" element={<Landing />} />
          <Route path="/gyms" element={<Discover />} />
          <Route path="/gyms/:id" element={<GymDetails />} />
          <Route path="/login" element={<AuthPage key="login" mode="login" />} />
          <Route path="/register" element={<AuthPage key="register" mode="register" />} />
          <Route path="/checkout/:id" element={<RequireRole role="CUSTOMER"><Checkout /></RequireRole>} />
          <Route path="/bookings" element={<RequireRole role="CUSTOMER"><MyBookings /></RequireRole>} />
          <Route path="/owner" element={<RequireRole role="OWNER"><OwnerDashboard /></RequireRole>} />
          <Route path="/admin" element={<RequireRole role="ADMIN"><AdminDashboard /></RequireRole>} />
          <Route path="/contact" element={<StaticPage page="contact" />} />
          <Route path="/privacy" element={<StaticPage page="privacy" />} />
          <Route path="/terms" element={<StaticPage page="terms" />} />
          <Route path="*" element={<Empty>Page not found. <Link className="text-lime" to="/">Go home</Link>.</Empty>} />
        </Routes>
      </main>
      <footer className="mx-auto flex max-w-6xl gap-5 border-t border-line px-4 py-6 text-sm text-mist">
        <Link to="/contact">Contact</Link><Link to="/privacy">Privacy</Link><Link to="/terms">Terms</Link>
      </footer>
    </>
  );
}

createRoot(document.getElementById("root")!).render(
  <StrictMode><BrowserRouter><AppProvider><App /></AppProvider></BrowserRouter></StrictMode>,
);
