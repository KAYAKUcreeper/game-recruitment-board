import { render, screen, fireEvent } from "@testing-library/react";
import { expect, it, vi } from "vitest";
import ParticipationActions from "./ParticipationActions";
import { ApiError } from "../../../shared/api/client";
import type { Detail } from "../api/validation";
const mock=vi.hoisted(()=>({join:vi.fn(),cancel:vi.fn()}));
vi.mock("../api/commands",()=>({joinRecruitment:mock.join,cancelParticipation:mock.cancel}));
const value:Detail={id:"id",game:"VALORANT",title:"title",description:"body",startsAt:"2099-01-01T00:00:00Z",capacity:1,participantCount:0,state:"OPEN",organizer:{id:"owner",displayName:"主催"},participants:[]};
it("cancels membership using the returned detail",async()=>{
  mock.cancel.mockResolvedValue(value);const update=vi.fn();
  render(<ParticipationActions recruitment={{...value,state:"FULL",participantCount:1,participants:[{id:"player",displayName:"参加者"}]}} accountId="player" onJoined={update}/>);
  fireEvent.click(screen.getByRole("button",{name:"参加をキャンセルする"}));
  await screen.findByText("参加をキャンセルしました。");expect(update).toHaveBeenCalledWith(value);
});
for(const status of [409,503])it(`does not claim cancellation on ${status}`,async()=>{
  mock.cancel.mockRejectedValue(new ApiError(status,{code:"SERVICE_UNAVAILABLE",message:"取消不可",fields:[]}));const update=vi.fn();
  render(<ParticipationActions recruitment={{...value,participantCount:1,participants:[{id:"player",displayName:"参加者"}]}} accountId="player" onJoined={update}/>);
  fireEvent.click(screen.getByRole("button",{name:"参加をキャンセルする"}));
  await screen.findByRole("alert");expect(update).not.toHaveBeenCalled();expect(screen.queryByRole("status")).not.toBeInTheDocument();
});
it("passes the successful result to the detail page",async()=>{
  const joined={...value,participantCount:1,state:"FULL",participants:[{id:"player",displayName:"参加者"}]};
  mock.join.mockResolvedValue(joined);const update=vi.fn();
  render(<ParticipationActions recruitment={value} accountId="player" onJoined={update}/>);
  fireEvent.click(screen.getByRole("button",{name:"参加する"}));
  await screen.findByText("参加が確定しました。");expect(update).toHaveBeenCalledWith(joined);
});
for(const code of ["OWN_RECRUITMENT","ALREADY_PARTICIPATING","RECRUITMENT_FULL","RECRUITMENT_CLOSED","RECRUITMENT_CANCELLED","RECRUITMENT_STARTED","UNAUTHENTICATED","SERVICE_UNAVAILABLE"]){
  it(`does not claim success for ${code}`,async()=>{
    mock.join.mockRejectedValue(new ApiError(code==="SERVICE_UNAVAILABLE"?503:code==="UNAUTHENTICATED"?401:409,{code,message:"操作できません。",fields:[]}));
    const update=vi.fn();render(<ParticipationActions recruitment={value} accountId="player" onJoined={update}/>);
    fireEvent.click(screen.getByRole("button",{name:"参加する"}));
    expect(await screen.findByRole("alert")).toHaveTextContent("操作できません。");expect(update).not.toHaveBeenCalled();
  });
}
