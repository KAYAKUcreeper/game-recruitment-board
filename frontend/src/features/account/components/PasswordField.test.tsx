import { render, screen, fireEvent } from "@testing-library/react";
import { it, expect, vi } from "vitest";
import PasswordField from "./PasswordField";

it("uses a single-line password input without relying on CSS masking", () => {
  render(<PasswordField value="" onChange={() => {}} autoComplete="new-password" invalid={false} />);
  expect(screen.getByLabelText("パスワード")).toHaveAttribute("type","password");
  expect(screen.getByLabelText("パスワード")).toBeEnabled();
});
for(const newline of ["\n","\r","\r\n","\v","\f","\u0085","\u2028","\u2029"]){
  it(`rejects pasted line break ${JSON.stringify(newline)} without changing the password`,()=>{
    const change=vi.fn();render(<PasswordField value="existing-password" onChange={change} autoComplete="new-password" invalid={false}/>);
    const accepted=fireEvent.paste(screen.getByLabelText("パスワード"),{clipboardData:{getData:()=>"valid-password"+newline+"12345"}});
    expect(accepted).toBe(false);expect(change).not.toHaveBeenCalled();expect(screen.getByLabelText("パスワード")).toHaveValue("existing-password");
    expect(screen.getByRole("alert")).toHaveTextContent("改行");
  });
}
