import { describe, expect, it } from "vitest";
import { fits, label, rupees, todayIn, when } from "./format";

describe("formatting", () => {
  it("shows rupees with Indian grouping", () => expect(rupees(123456.5)).toBe("₹1,23,456.50"));
  it("shows UTC timestamps in Indian time", () => expect(when("2030-01-01T00:30:00Z")).toMatch(/6:00/));
  it("uses the gym's calendar date, not UTC", () =>
    expect(todayIn("Asia/Kolkata", new Date("2030-01-01T20:00:00Z"))).toBe("2030-01-02"));
  it("labels facility codes", () => expect(label("AIR_CONDITIONING")).toBe("Air Conditioning"));
});

describe("consecutive hours", () => {
  const slots = [
    { startTime: "06:00:00", remaining: 2 }, { startTime: "07:00:00", remaining: 1 },
    { startTime: "08:00:00", remaining: 0 }, { startTime: "10:00:00", remaining: 5 },
  ];
  it("accepts a free run", () => expect(fits(slots, 0, 2)).toBe(true));
  it("rejects a full hour in the run", () => expect(fits(slots, 1, 2)).toBe(false));
  it("rejects a gap between hours", () => expect(fits([slots[1], slots[3]], 0, 2)).toBe(false));
  it("rejects running past closing", () => expect(fits(slots, 3, 2)).toBe(false));
});
