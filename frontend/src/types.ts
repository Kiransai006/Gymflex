export type Role = "CUSTOMER" | "OWNER" | "ADMIN";
export interface User { id: string; email: string; fullName: string; role: Role }
export interface City {
  id: number; slug: string; nameEn: string; nameTe: string | null; district: string; state: string;
  latitude: number; longitude: number; enabled: boolean; defaultCity: boolean; pins: string[];
}
export interface Listing {
  id: string; name: string; addressLine: string; pin: string; latitude: number; longitude: number;
  hourlyPrice: number; facilities: string[]; demo: boolean; distanceKm: number | null;
}
export interface Gym {
  id: string; name: string; description: string; addressLine: string; city: string; district: string;
  state: string; pin: string; latitude: number; longitude: number; hourlyPrice: number; currency: string;
  capacity: number; openTime: string; closeTime: string; facilities: string[]; contactPhone: string | null;
  cancelCutoffHours: number; status: string; demo: boolean; rejectionReason: string | null; timeZone: string;
}
export interface Slot { startTime: string; startAt: string; capacity: number; remaining: number }
export interface Booking {
  id: string; gymId: string; gymName: string; timeZone: string; startAt: string; endAt: string; hours: number;
  amount: number; currency: string; status: "HELD" | "CONFIRMED" | "CANCELLED" | "EXPIRED";
  refundStatus: "NONE" | "PENDING" | "REFUNDED"; holdExpiresAt: string; cancelCutoffHours: number;
}
