import { request } from "../../../shared/api/client";
import { detail, page, gameList, meetingInfo, type Game } from "./validation";
export const listGames = () => request("/games", { method: "GET" }, gameList);
export const listRecruitments = (game: Game | "", currentPage: number) => {
  const query = new URLSearchParams({ page: String(currentPage) });
  if (game) query.set("game", game);
  return request(`/recruitments?${query}`, { method: "GET" }, page);
};
export const getRecruitment = (id: string) => request(`/recruitments/${encodeURIComponent(id)}`, { method: "GET" }, detail);
export const getMeetingInfo = (id: string) => request(`/recruitments/${encodeURIComponent(id)}/meeting-info`, {method:"GET"},meetingInfo);
export type MyKind="created"|"participating";
export type MyPeriod="upcoming"|"past";
export const listMyRecruitments=(kind:MyKind,period:MyPeriod,currentPage:number)=>request(`/me/recruitments?${new URLSearchParams({kind,period,page:String(currentPage)})}`,{method:"GET"},page);
