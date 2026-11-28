import { render, screen, fireEvent } from "@testing-library/react";
import { it, expect, vi, beforeEach } from "vitest";
import { ApiError } from "../../../shared/api/client";
import CreateRecruitmentPage from "./CreateRecruitmentPage";
const mock = vi.hoisted(() => ({ create: vi.fn(), loggedIn: true }));
vi.mock("../../account/AuthProvider", () => ({ useAuth: () => ({ state: mock.loggedIn ? { account: {} } : null, loading: false }) }));
vi.mock("../api/commands", () => ({ createRecruitment: mock.create }));
beforeEach(() => { mock.create.mockReset(); mock.loggedIn = true; });
it("requires login", () => {
  mock.loggedIn = false; render(<CreateRecruitmentPage />);
  expect(screen.getByRole("link", { name: "ログイン" })).toHaveAttribute("href", "/login");
  expect(screen.queryByRole("button", { name: "募集を公開する" })).toBeNull();
});
it("offers three games and reports a field error without sending invalid input", async () => {
  render(<CreateRecruitmentPage />);
  expect(screen.getAllByRole("option")).toHaveLength(3);
  fireEvent.click(screen.getByRole("button", { name: "募集を公開する" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("タイトル");
  expect(mock.create).not.toHaveBeenCalled();
});
it("shows a server field error without claiming success or retrying the post", async () => {
  mock.create.mockRejectedValue(new ApiError(400, { code: "VALIDATION_ERROR", message: "入力を確認してください。", fields: ["title"] }));
  render(<CreateRecruitmentPage />);
  fireEvent.change(screen.getByLabelText("タイトル"), { target: { value: "募集" } });
  fireEvent.change(screen.getByLabelText("募集文"), { target: { value: "本文" } });
  fireEvent.change(screen.getByLabelText("開始予定日時（日本時間）"), { target: { value: "2099-01-02T12:30" } });
  fireEvent.click(screen.getByRole("button", { name: "募集を公開する" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("タイトル");
  expect(screen.queryByRole("link", { name: "作成した募集を見る" })).toBeNull();
  expect(mock.create).toHaveBeenCalledTimes(1);
});
it("submits JST minute input and multiline text, then links to the created detail", async () => {
  mock.create.mockResolvedValue({ id: "created-id" });
  render(<CreateRecruitmentPage />);
  fireEvent.change(screen.getByLabelText("タイトル"), { target: { value: "一緒に遊ぼう" } });
  fireEvent.change(screen.getByLabelText("募集文"), { target: { value: "本文\n二行目" } });
  fireEvent.change(screen.getByLabelText("開始予定日時（日本時間）"), { target: { value: "2099-01-02T12:30" } });
  fireEvent.click(screen.getByRole("button", { name: "募集を公開する" }));
  expect(await screen.findByRole("link", { name: "作成した募集を見る" })).toHaveAttribute("href", "/recruitments/created-id");
  expect(mock.create).toHaveBeenCalledWith(expect.objectContaining({ startsAt: "2099-01-02T12:30:00+09:00", description: "本文\n二行目", capacity: 1 }));
});
