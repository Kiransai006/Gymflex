// Navigation, landing page and discovery are translated. Telugu text needs review by a native speaker.
const en = {
  discover: "Find gyms", bookings: "My bookings", owner: "My gyms", admin: "Admin", login: "Log in", logout: "Log out",
  headline: "Your Workout. Your Time. Your Gym.",
  subhead: "Find and book gyms in {city} without monthly membership commitments.",
  search: "Search by gym name or area", searchButton: "Search", nearby: "Gyms near you",
  facilities: "Popular facilities", ownerTitle: "Own a gym?", ownerText: "List your gym, set your own hourly price and fill quiet hours.",
  ownerCta: "Register your gym", perHour: "per hour", demo: "Demo listing", location: "Location",
  noGyms: "No gyms match these filters yet.", loading: "Loading…",
};
export type MessageKey = keyof typeof en;
export type Lang = "en" | "te";

const te: Record<MessageKey, string> = {
  discover: "జిమ్‌లు వెతకండి", bookings: "నా బుకింగ్‌లు", owner: "నా జిమ్‌లు", admin: "అడ్మిన్", login: "లాగిన్", logout: "లాగౌట్",
  headline: "మీ వ్యాయామం. మీ సమయం. మీ జిమ్.",
  subhead: "నెలవారీ సభ్యత్వం లేకుండా {city}లో జిమ్‌లను కనుగొని బుక్ చేసుకోండి.",
  search: "జిమ్ పేరు లేదా ప్రాంతంతో వెతకండి", searchButton: "వెతకండి", nearby: "మీ దగ్గరి జిమ్‌లు",
  facilities: "ప్రముఖ సౌకర్యాలు", ownerTitle: "మీకు జిమ్ ఉందా?", ownerText: "మీ జిమ్‌ను నమోదు చేసి, గంటకు మీ ధరను నిర్ణయించండి.",
  ownerCta: "మీ జిమ్‌ను నమోదు చేయండి", perHour: "గంటకు", demo: "నమూనా జాబితా", location: "ప్రాంతం",
  noGyms: "ఈ ఫిల్టర్‌లకు సరిపోయే జిమ్‌లు లేవు.", loading: "లోడ్ అవుతోంది…",
};

export const messages = { en, te };
