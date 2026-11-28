import { render, screen, fireEvent, within, waitFor } from "@testing-library/react";
import { expect,it,vi } from "vitest";
import MyRecruitmentsPage from "./MyRecruitmentsPage";
import { ApiError } from "../../../shared/api/client";
const mock=vi.hoisted(()=>({list:vi.fn(),auth:{loading:false,state:{account:{id:"owner"}} as unknown}}));
vi.mock("../../account/AuthProvider",()=>({useAuth:()=>mock.auth}));
vi.mock("../api/recruitments",()=>({listMyRecruitments:mock.list}));
it("shows four independently paged sections and Japan time",async()=>{
  mock.list.mockImplementation(async(kind:string,period:string,page:number)=>({items:[{id:`${kind}-${period}-${page}`,game:"VALORANT",title:`${kind}-${period}-${page}`,startsAt:"2099-01-01T18:00:00Z",capacity:1,participantCount:0,state:"CANCELLED",organizer:{id:"owner",displayName:"主催"}}],page,pageSize:20,hasNext:page===1}));
  render(<MyRecruitmentsPage/>);
  await screen.findByText("created-upcoming-1");expect(await screen.findByText("participating-past-1")).toBeInTheDocument();
  expect(screen.getAllByText(/2099\/01\/02 03:00/)).toHaveLength(4);
  const section=screen.getByRole("region",{name:"作成した募集（開始前）"});
  fireEvent.click(within(section).getByRole("button",{name:"次のページ"}));
  await screen.findByText("created-upcoming-2");expect(screen.getByText("participating-upcoming-1")).toBeInTheDocument();
});
it("supports empty sections and refreshing",async()=>{
  mock.list.mockResolvedValue({items:[],page:1,pageSize:20,hasNext:false});render(<MyRecruitmentsPage/>);
  expect(await screen.findAllByText("該当する募集はありません。")).toHaveLength(4);
  fireEvent.click(screen.getAllByRole("button",{name:"再表示"})[0]);await waitFor(()=>expect(screen.getAllByText("該当する募集はありません。")).toHaveLength(4));
});
it("provides login guidance on 401",async()=>{
  mock.list.mockRejectedValue(new ApiError(401,{code:"UNAUTHENTICATED",message:"ログインが必要です",fields:[]}));render(<MyRecruitmentsPage/>);
  expect(await screen.findAllByRole("link",{name:"ログイン"})).toHaveLength(4);
});
