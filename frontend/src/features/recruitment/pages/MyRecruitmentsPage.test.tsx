import { render, screen, fireEvent, within } from "@testing-library/react";
import { expect,it,vi } from "vitest";
import MyRecruitmentsPage from "./MyRecruitmentsPage";
import { ApiError } from "../../../shared/api/client";
const mock=vi.hoisted(()=>({list:vi.fn(),auth:{loading:false,state:{account:{id:"owner"}} as unknown}}));
vi.mock("../../account/AuthProvider",()=>({useAuth:()=>mock.auth}));
vi.mock("../api/recruitments",()=>({listMyRecruitments:mock.list}));
it("switches tabs, preserves each page and displays Japan time",async()=>{
  mock.list.mockImplementation(async(kind:string,period:string,page:number)=>({items:[{id:`${kind}-${period}-${page}`,game:"VALORANT",title:`${kind}-${period}-${page}`,startsAt:"2099-01-01T18:00:00Z",capacity:1,participantCount:0,state:"CANCELLED",organizer:{id:"owner",displayName:"主催"}}],page,pageSize:20,hasNext:page===1}));
  render(<MyRecruitmentsPage/>);
  await screen.findByText("created-upcoming-1");expect(screen.queryByText("participating-past-1")).not.toBeInTheDocument();
  expect(screen.getAllByText(/2099\/01\/02 03:00/)).toHaveLength(1);
  const section=screen.getByRole("tabpanel",{name:"募集中"});
  fireEvent.click(within(section).getByRole("button",{name:"次のページ"}));
  await screen.findByText("created-upcoming-2");
  for(const [label,title] of [["参加中","participating-upcoming-1"],["過去の募集","created-past-1"],["過去の参加","participating-past-1"]]){
    fireEvent.click(screen.getByRole("tab",{name:label}));
    expect(await within(screen.getByRole("tabpanel",{name:label})).findByText(title)).toBeVisible();
    expect(screen.getByText("created-upcoming-2")).not.toBeVisible();
  }
  fireEvent.click(screen.getByRole("tab",{name:"募集中"}));
  expect(await within(screen.getByRole("tabpanel",{name:"募集中"})).findByText("created-upcoming-2")).toBeVisible();
  expect(mock.list).toHaveBeenLastCalledWith("created","upcoming",2);
  fireEvent.keyDown(screen.getByRole("tab",{name:"募集中"}),{key:"ArrowRight"});
  expect(screen.getByRole("tab",{name:"参加中"})).toHaveFocus();
  expect(screen.getByRole("tab",{name:"参加中"})).toHaveAttribute("aria-selected","true");
});
it("supports empty sections",async()=>{
  mock.list.mockResolvedValue({items:[],page:1,pageSize:20,hasNext:false});render(<MyRecruitmentsPage/>);
  expect(await screen.findAllByText("該当する募集はありません。")).toHaveLength(1);
});
it("provides login guidance on 401",async()=>{
  mock.list.mockRejectedValue(new ApiError(401,{code:"UNAUTHENTICATED",message:"ログインが必要です",fields:[]}));render(<MyRecruitmentsPage/>);
  expect(await screen.findAllByRole("link",{name:"ログイン"})).toHaveLength(1);
});
