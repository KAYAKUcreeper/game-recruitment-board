import { useState, type FormEvent } from "react";
import { useAuth } from "../../account/AuthProvider";
import { ApiError } from "../../../shared/api/client";
import { createRecruitment } from "../api/commands";
import { games, type Game } from "../api/validation";
import { jstInput, validateCreate } from "../input";
export default function CreateRecruitmentPage() {
  const auth = useAuth();
  const [game, setGame] = useState<Game>("VALORANT");
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [start, setStart] = useState("");
  const [capacity, setCapacity] = useState("1");
  const [meetingInfo, setMeetingInfo] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [created, setCreated] = useState("");
  const labels: Record<string, string> = { title: "タイトル", description: "募集文", startsAt: "開始予定日時", capacity: "募集人数", meetingInfo: "合流情報", game: "ゲーム" };
  async function submit(event: FormEvent) {
    event.preventDefault(); setError("");
    const input = { game, title, description, startsAt: jstInput(start), capacity: Number(capacity), meetingInfo };
    const invalid = validateCreate(input);
    if (invalid.length) { setError(`${invalid.map(field => labels[field]).join("、")}の入力を確認してください。`); return; }
    setBusy(true);
    try { const result = await createRecruitment(input); setCreated(result.id); }
    catch (error) {
      setError(error instanceof ApiError ? `${error.body.message}${error.body.fields.map(field => labels[field] ?? field).join("、")}` : "募集を作成できませんでした。公開状況を確認してください。");
    } finally { setBusy(false); }
  }
  if (auth.loading) return <p>ログイン状態を確認中…</p>;
  if (!auth.state) return <p>募集作成には<a href="/login">ログイン</a>が必要です。</p>;
  if (created) return <p>募集を公開しました。<a href={`/recruitments/${created}`}>作成した募集を見る</a> ／ <a href="/mypage">マイページで確認する</a></p>;
  return <section><h2>仲間を募集する</h2><form className="recruitment-form" onSubmit={submit} noValidate>
    <label>ゲーム<select value={game} onChange={event => setGame(event.target.value as Game)}>{Object.entries(games).map(([code, name]) => <option key={code} value={code}>{name}</option>)}</select></label>
    <label>タイトル<textarea value={title} onChange={event => setTitle(event.target.value)} /></label>
    <label>募集文<textarea value={description} onChange={event => setDescription(event.target.value)} /></label>
    <label>開始予定日時（日本時間）<input type="datetime-local" step="60" value={start} onChange={event => setStart(event.target.value)} /></label>
    <label>募集人数（募集者を除く）<input type="number" min="1" max="9" step="1" value={capacity} onChange={event => setCapacity(event.target.value)} /></label>
    <label>合流情報（任意・参加者向け）<textarea value={meetingInfo} onChange={event => setMeetingInfo(event.target.value)} /></label>
    {error && <p role="alert">{error}</p>}
    <button disabled={busy} type="submit">募集を公開する</button>
  </form></section>;
}
