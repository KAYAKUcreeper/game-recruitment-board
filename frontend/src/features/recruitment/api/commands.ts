import { post } from "../../../shared/api/client";
import { detail, meetingInfo } from "./validation";
import type { CreateInput } from "../input";
export const createRecruitment = (input: CreateInput) => post("/recruitments", input, detail);
export const joinRecruitment = (id: string) => post(`/recruitments/${encodeURIComponent(id)}/participations/me`,undefined,detail);
export const cancelParticipation = (id: string) => post(`/recruitments/${encodeURIComponent(id)}/participations/me/cancel`,undefined,detail);
export type ManagementAction = "close" | "reopen" | "cancel";
export const manageRecruitment = (id: string, action: ManagementAction) => post(`/recruitments/${encodeURIComponent(id)}/${action}`,undefined,detail);
export const updateMeetingInfo = (id: string,text: string) => post(`/recruitments/${encodeURIComponent(id)}/meeting-info`,{text},meetingInfo);
