import { expect, test, type Page } from "@playwright/test";

const city = { id: 1, slug: "bhimavaram", nameEn: "Bhimavaram", nameTe: "భీమవరం", district: "West Godavari", state: "Andhra Pradesh", latitude: 16.5449, longitude: 81.5212, enabled: true, defaultCity: true, pins: ["534201", "534202"] };
const listing = (n: number, name: string, price: number) => ({ id: `g${n}`, name, addressLine: `Demo address ${n} (not a real location)`, pin: "534201", latitude: 16.545 + n / 500, longitude: 81.52 + n / 500, hourlyPrice: price, facilities: ["CARDIO", "SHOWERS", "PARKING"], demo: true, distanceKm: null });
const gyms = [listing(1, "Demo Budget Barbell", 49), listing(2, "Demo Cardio Hub", 69), listing(3, "Demo Iron Yard", 79)];
const gym = { ...gyms[2], description: "Demonstration listing with fictional details.", city: "Bhimavaram", district: "West Godavari", state: "Andhra Pradesh", currency: "INR", capacity: 20, openTime: "05:00:00", closeTime: "22:00:00", contactPhone: null, cancelCutoffHours: 2, status: "APPROVED", rejectionReason: null, timeZone: "Asia/Kolkata" };
const user = { id: "c1", email: "customer@demo.gymflex.test", fullName: "Demo Customer", role: "CUSTOMER" };

async function stubApi(page: Page) {
  const keys: string[] = [];
  let loggedIn = false;
  const booking = { id: "b1", gymId: "g3", gymName: gym.name, timeZone: "Asia/Kolkata", startAt: "2030-01-01T00:30:00Z", endAt: "2030-01-01T02:30:00Z", hours: 2, amount: 158, currency: "INR", status: "HELD", refundStatus: "NONE", holdExpiresAt: new Date(Date.now() + 600_000).toISOString(), cancelCutoffHours: 2 };
  await page.route("**/tile.openstreetmap.org/**", (r) => r.abort());
  await page.route("**/api/**", async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const send = (body: unknown, status = 200) => route.fulfill({ status, json: body });
    if (path === "/api/locations/cities") return send([city]);
    if (path === "/api/auth/refresh") return loggedIn ? send({ accessToken: "t", user }) : send({}, 401);
    if (path === "/api/auth/login") { loggedIn = true; return send({ accessToken: "t", user }); }
    if (path === "/api/facilities") return send(["CARDIO", "SHOWERS", "PARKING", "AIR_CONDITIONING"]);
    if (path === "/api/gyms") return send(gyms);
    if (path === "/api/gyms/g3") return send(gym);
    if (path === "/api/availability") return send([6, 7, 8, 9].map((h) => ({ startTime: `0${h}:00:00`, startAt: `2030-01-01T0${h - 6}:30:00Z`, capacity: 20, remaining: h === 8 ? 0 : 12 })));
    if (path === "/api/bookings" && request.method() === "POST") return send(booking, 201);
    if (path === "/api/bookings/b1") return send(booking);
    if (path === "/api/bookings/b1/pay") {
      keys.push(request.headers()["idempotency-key"]);
      return request.postDataJSON().simulate === "FAILURE"
        ? send({ code: "PAYMENT_FAILED", detail: "Payment failed. Your slot stays held until the timer ends." }, 402)
        : send({ ...booking, status: "CONFIRMED" });
    }
    return send({}, 404);
  });
  return keys;
}

test("landing page shows the default city from the API", async ({ page }) => {
  await stubApi(page);
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Your Workout. Your Time. Your Gym." })).toBeVisible();
  await expect(page.getByText("Find and book gyms in Bhimavaram without monthly membership commitments.")).toBeVisible();
  await expect(page.getByText("Demo listing")).toHaveCount(3);
  await page.screenshot({ path: "test-results/landing.png", fullPage: true });
  await page.getByRole("button", { name: "తెలుగు" }).click();
  await expect(page.getByRole("heading", { name: "మీ వ్యాయామం. మీ సమయం. మీ జిమ్." })).toBeVisible();
});

test("log in, book two hours, survive a declined payment, then confirm", async ({ page }) => {
  const keys = await stubApi(page);
  await page.goto("/gyms/g3");
  await page.getByRole("button", { name: /07:00/ }).click();
  await page.getByRole("button", { name: "Log in to book" }).click();
  await page.getByLabel("Email").fill(user.email);
  await page.getByLabel("Password").fill("any-test-password");
  await page.locator("form").getByRole("button", { name: "Log in" }).click();
  await page.getByLabel("Duration").selectOption("2");
  await expect(page.getByRole("button", { name: /07:00/ })).toBeDisabled(); // 08:00 is full
  await page.getByRole("button", { name: /06:00/ }).click();
  await page.screenshot({ path: "test-results/calendar.png", fullPage: true });
  await page.getByRole("button", { name: "Hold slot" }).click();
  await expect(page.getByRole("timer")).toContainText("Slot held for");
  await page.getByLabel("Simulate a failed payment").check();
  await page.getByRole("button", { name: /Pay/ }).click();
  await expect(page.getByRole("alert")).toContainText("Payment failed");
  await page.getByLabel("Simulate a failed payment").uncheck();
  await page.getByRole("button", { name: /Pay/ }).click();
  await expect(page.getByRole("heading", { name: "Booking confirmed" })).toBeVisible();
  expect(new Set(keys).size).toBe(2);
});

test("mobile layout has no horizontal scroll and the map renders", async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 800 });
  await stubApi(page);
  await page.goto("/gyms");
  await expect(page.getByRole("heading", { name: "Demo Iron Yard" })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375);
  await page.screenshot({ path: "test-results/mobile.png" });
  await page.getByRole("button", { name: "Map view" }).click();
  await expect(page.locator("path.leaflet-interactive")).toHaveCount(3);
});
