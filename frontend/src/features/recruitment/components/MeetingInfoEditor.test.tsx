import { render, screen, fireEvent } from "@testing-library/react";
import { beforeEach, expect, it, vi } from "vitest";
import MeetingInfoEditor from "./MeetingInfoEditor";
const mock=vi.hoisted(()=>({save:vi.fn()}));
vi.mock("../api/commands",()=>({updateMeetingInfo:mock.save}));
beforeEach(()=>vi.clearAllMocks());
for(const text of ["","😀".repeat(1000),"　\n"]){
  it(`saves valid meeting information of length ${[...text].length}`,async()=>{
    mock.save.mockResolvedValue({registered:!!text.trim(),text:text.trim()?text:""});const updated=vi.fn();
    render(<MeetingInfoEditor id="id" onUpdated={updated}/>);
    fireEvent.change(screen.getByLabelText("合流情報を編集"),{target:{value:text}});
    fireEvent.click(screen.getByRole("button",{name:"合流情報を保存"}));
    await screen.findByRole("status");expect(mock.save).toHaveBeenCalledWith("id",text);expect(updated).toHaveBeenCalled();
  });
}
it("rejects 1001 code points",async()=>{
  render(<MeetingInfoEditor id="id" onUpdated={vi.fn()}/>);
  fireEvent.change(screen.getByLabelText("合流情報を編集"),{target:{value:"a".repeat(1001)}});
  fireEvent.click(screen.getByRole("button",{name:"合流情報を保存"}));
  expect(await screen.findByRole("alert")).toHaveTextContent("1,000");expect(mock.save).not.toHaveBeenCalled();
});
it("keeps input on failure",async()=>{
  mock.save.mockRejectedValue(new Error("offline"));render(<MeetingInfoEditor id="id" onUpdated={vi.fn()}/>);
  fireEvent.change(screen.getByLabelText("合流情報を編集"),{target:{value:"合流先"}});
  fireEvent.click(screen.getByRole("button",{name:"合流情報を保存"}));
  await screen.findByRole("alert");expect(screen.getByLabelText("合流情報を編集")).toHaveValue("合流先");expect(screen.queryByRole("status")).not.toBeInTheDocument();
});
