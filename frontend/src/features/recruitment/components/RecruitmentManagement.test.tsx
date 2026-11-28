import { render, screen, fireEvent } from "@testing-library/react";
import { beforeEach, expect, it, vi } from "vitest";
import RecruitmentManagement from "./RecruitmentManagement";
import { ApiError } from "../../../shared/api/client";
import type { Detail } from "../api/validation";
const mock=vi.hoisted(()=>({manage:vi.fn()}));
vi.mock("../api/commands",()=>({manageRecruitment:mock.manage}));
beforeEach(()=>vi.clearAllMocks());
const value:Detail={id:"id",game:"VALORANT",title:"title",description:"body",startsAt:"2099-01-01T00:00:00Z",capacity:1,participantCount:0,state:"OPEN",organizer:{id:"owner",displayName:"主催"},participants:[]};
it("only offers management to the organizer",()=>{
  render(<RecruitmentManagement recruitment={value} accountId="other" onUpdated={vi.fn()}/>);
  expect(screen.queryByRole("button")).not.toBeInTheDocument();
});
it("confirms and applies the successful result",async()=>{
  mock.manage.mockResolvedValue({...value,state:"MANUALLY_CLOSED"});const update=vi.fn();
  render(<RecruitmentManagement recruitment={value} accountId="owner" onUpdated={update}/>);
  fireEvent.click(screen.getByRole("button",{name:"募集を締め切る"}));
  expect(mock.manage).not.toHaveBeenCalled();
  fireEvent.click(screen.getByRole("button",{name:"実行する"}));
  await screen.findByRole("status");expect(update).toHaveBeenCalledWith(expect.objectContaining({state:"MANUALLY_CLOSED"}));
});
for(const code of ["NOT_OWNER","RECRUITMENT_FULL","RECRUITMENT_CANCELLED","RECRUITMENT_STARTED","NOT_MANUALLY_CLOSED","SERVICE_UNAVAILABLE"]){
  it(`does not update on ${code}`,async()=>{
    mock.manage.mockRejectedValue(new ApiError(409,{code,message:"操作不可",fields:[]}));const update=vi.fn();
    render(<RecruitmentManagement recruitment={value} accountId="owner" onUpdated={update}/>);
    fireEvent.click(screen.getByRole("button",{name:"開催を中止する"}));fireEvent.click(screen.getByRole("button",{name:"実行する"}));
    expect(await screen.findByRole("alert")).toHaveTextContent("操作不可");expect(update).not.toHaveBeenCalled();
  });
}
