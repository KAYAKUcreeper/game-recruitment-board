import type { Game } from "./api/validation";
export interface CreateInput { game: Game; title: string; description: string; startsAt: string; capacity: number; meetingInfo: string }
export function validateCreate(input: CreateInput): string[] {
  const errors: string[] = [];
  for (const [field, max] of [["title", 100], ["description", 2000], ["meetingInfo", 1000]] as const) {
    const value = input[field];
    if ([...value].length > max || /[\uD800-\uDFFF]/u.test(value) || (field !== "meetingInfo" && !/[^\p{White_Space}]/u.test(value))) errors.push(field);
  }
  if (!Number.isInteger(input.capacity) || input.capacity < 1 || input.capacity > 9) errors.push("capacity");
  if (!Number.isFinite(Date.parse(input.startsAt)) || Date.parse(input.startsAt) <= Date.now()) errors.push("startsAt");
  return errors;
}
export function jstInput(value: string): string { return `${value}:00+09:00`; }
