export const rupees = (amount: number) =>
  new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" }).format(amount);

export const when = (iso: string, timeZone = "Asia/Kolkata") =>
  new Intl.DateTimeFormat("en-IN", { timeZone, dateStyle: "medium", timeStyle: "short" }).format(new Date(iso));

/** Today's calendar date in the gym's time zone (not the browser's), as yyyy-mm-dd. */
export const todayIn = (timeZone = "Asia/Kolkata", now = new Date()) =>
  new Intl.DateTimeFormat("en-CA", { timeZone, year: "numeric", month: "2-digit", day: "2-digit" }).format(now);

export const label = (code: string) =>
  code.split("_").map((w) => w[0] + w.slice(1).toLowerCase()).join(" ").replace("Womens", "Women's");

/** Can `hours` consecutive slots starting at `index` all be booked? */
export function fits(slots: { startTime: string; remaining: number }[], index: number, hours: number): boolean {
  if (index < 0 || index + hours > slots.length) return false;
  const first = Number(slots[index].startTime.slice(0, 2));
  return slots.slice(index, index + hours).every((s, i) => s.remaining > 0 && Number(s.startTime.slice(0, 2)) === first + i);
}
