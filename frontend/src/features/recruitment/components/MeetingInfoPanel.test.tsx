import { render, screen, act } from "@testing-library/react";
import { expect,it,vi,afterEach } from "vitest";
import MeetingInfoPanel from "./MeetingInfoPanel";
import type { Detail } from "../api/validation";
import { ApiError } from "../../../shared/api/client";
const mock=vi.hoisted(()=>({get:vi.fn()}));
vi.mock("../api/recruitments",()=>({getMeetingInfo:mock.get}));
const value:Detail={id:"id",game:"VALORANT",title:"title",description:"body",startsAt:"2099-01-01T00:00:00Z",capacity:1,participantCount:1,state:"FULL",organizer:{id:"owner",displayName:"主催"},participants:[{id:"player",displayName:"参加者"}]};
afterEach(()=>vi.useRealTimers());
it("removes a participant's private information exactly at the start",async()=>{
  vi.useFakeTimers();vi.setSystemTime(new Date("2026-11-14T00:00:00Z"));
  mock.get.mockResolvedValue({registered:true,text:"秘密の合流先"});
  render(<MeetingInfoPanel recruitment={{...value,startsAt:"2026-11-14T00:00:01Z"}} accountId="player"/>);
  await act(async()=>{});
  expect(screen.getByText("秘密の合流先")).toBeInTheDocument();
  await act(async()=>vi.advanceTimersByTime(1000));
  expect(screen.queryByText("秘密の合流先")).toBeNull();
});
it("does not display a late response after logout",async()=>{
  let finish!:(value:{registered:boolean;text:string})=>void;
  mock.get.mockImplementation(()=>new Promise(resolve=>{finish=resolve;}));
  const view=render(<MeetingInfoPanel recruitment={value} accountId="player"/>);
  view.rerender(<MeetingInfoPanel recruitment={value}/>);
  await act(async()=>finish({registered:true,text:"秘密の合流先"}));
  expect(screen.queryByText("秘密の合流先")).toBeNull();
});
it("clears private text on logout",async()=>{
  mock.get.mockResolvedValue({registered:true,text:"秘密の合流先"});
  const view=render(<MeetingInfoPanel recruitment={value} accountId="player"/>);
  expect(await screen.findByText("秘密の合流先")).toBeInTheDocument();
  view.rerender(<MeetingInfoPanel recruitment={value}/>);
  expect(screen.queryByText("秘密の合流先")).toBeNull();
});
it("shows the unregistered message",async()=>{
  mock.get.mockResolvedValue({registered:false,text:""});render(<MeetingInfoPanel recruitment={value} accountId="player"/>);
  expect(await screen.findByText("合流情報は未登録")).toBeInTheDocument();
});
for(const status of [401,403,503])it(`hides private text on ${status}`,async()=>{
  mock.get.mockRejectedValue(new ApiError(status,{code:status===401?"UNAUTHENTICATED":status===403?"MEETING_INFO_FORBIDDEN":"SERVICE_UNAVAILABLE",message:"取得できません。",fields:[]}));
  render(<MeetingInfoPanel recruitment={value} accountId="player"/>);
  expect(await screen.findByRole("alert")).toHaveTextContent("取得できません。");expect(screen.queryByText("秘密の合流先")).toBeNull();
});
