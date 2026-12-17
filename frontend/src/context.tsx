import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { api, refreshSession, setAccessToken, setSessionLostHandler } from "./api";
import { messages, type Lang, type MessageKey } from "./i18n";
import type { City, User } from "./types";

interface AppState {
  user: User | null; ready: boolean;
  login: (email: string, password: string) => Promise<User>;
  logout: () => Promise<void>;
  cities: City[]; city: City | null; setCitySlug: (slug: string) => void; citiesError: string | null;
  lang: Lang; setLang: (l: Lang) => void; t: (key: MessageKey) => string;
  cityName: (c: City) => string;
}

const Context = createContext<AppState | null>(null);
export const useApp = () => useContext(Context)!;

const remember = (key: string, value: string) => { try { localStorage.setItem(key, value); } catch { /* optional */ } };
const recall = (key: string) => { try { return localStorage.getItem(key); } catch { return null; } };

export function AppProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);
  const [cities, setCities] = useState<City[]>([]);
  const [citiesError, setCitiesError] = useState<string | null>(null);
  const [slug, setSlug] = useState<string | null>(recall("city"));
  const [lang, setLangState] = useState<Lang>(recall("lang") === "te" ? "te" : "en");

  useEffect(() => {
    setSessionLostHandler(() => setUser(null));
    refreshSession().then(setUser).finally(() => setReady(true));
    api<City[]>("/api/locations/cities").then(setCities).catch((e) => setCitiesError(e.message));
  }, []);
  useEffect(() => { document.documentElement.lang = lang; }, [lang]);

  // The default city comes from the database; nothing here knows it is Bhimavaram.
  const city = cities.find((c) => c.slug === slug) ?? cities.find((c) => c.defaultCity) ?? cities[0] ?? null;

  const value: AppState = {
    user, ready, cities, city, citiesError, lang,
    login: async (email, password) => {
      const body = await api<{ accessToken: string; user: User }>("/api/auth/login", { method: "POST", body: { email, password } });
      setAccessToken(body.accessToken);
      setUser(body.user);
      return body.user;
    },
    logout: async () => {
      await api("/api/auth/logout", { method: "POST" }).catch(() => {});
      setAccessToken(null);
      setUser(null);
    },
    setCitySlug: (s) => { remember("city", s); setSlug(s); },
    setLang: (l) => { remember("lang", l); setLangState(l); },
    t: (key) => messages[lang][key],
    cityName: (c) => (lang === "te" && c.nameTe ? c.nameTe : c.nameEn),
  };
  return <Context.Provider value={value}>{children}</Context.Provider>;
}
