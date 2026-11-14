import { post } from "../../../shared/api/client";
import { detail } from "./validation";
import type { CreateInput } from "../input";
export const createRecruitment = (input: CreateInput) => post("/recruitments", input, detail);
export const joinRecruitment = (id: string) => post(`/recruitments/${encodeURIComponent(id)}/participations/me`,undefined,detail);
