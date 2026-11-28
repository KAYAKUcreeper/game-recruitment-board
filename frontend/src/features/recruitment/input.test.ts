import { it, expect } from "vitest";
import { jstInput, validateCreate, type CreateInput } from "./input";
const input: CreateInput = { game: "VALORANT", title: "募集", description: "本文", startsAt: "2099-01-01T12:00:00+09:00", capacity: 1, meetingInfo: "" };
it("accepts code point boundaries without trimming or flattening lines", () => {
  for (const capacity of [1, 9])
    expect(validateCreate({ ...input, title: "😀".repeat(100), description: "文".repeat(2000), capacity, meetingInfo: "a".repeat(1000) })).toEqual([]);
  expect(validateCreate({ ...input, description: "本文\n二行目" })).toEqual([]);
  expect(jstInput("2099-01-01T12:00")).toBe("2099-01-01T12:00:00+09:00");
});
it("rejects blank, malformed and out of range values", () => {
  for (const title of ["", "\u3000", "😀".repeat(101), "\ud800"])
    expect(validateCreate({ ...input, title })).toContain("title");
  for (const capacity of [0, 10, 1.5]) expect(validateCreate({ ...input, capacity })).toContain("capacity");
  expect(validateCreate({ ...input, description: "a".repeat(2001), meetingInfo: "a".repeat(1001), startsAt: "2000-01-01T00:00:00Z" })).toEqual(["description", "meetingInfo", "startsAt"]);
});
