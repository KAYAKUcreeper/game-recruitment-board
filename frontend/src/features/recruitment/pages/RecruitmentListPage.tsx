import { useEffect, useState } from "react";
import { listGames, listRecruitments } from "../api/recruitments";
import { games, type Game, type Page } from "../api/validation";
import RecruitmentCard from "../components/RecruitmentCard";
export default function RecruitmentListPage() {
  const [game, setGame] = useState<Game | "">("");
  const [choices, setChoices] = useState<Game[]>([]);
  const [currentPage, setCurrentPage] = useState(1);
  const [data, setData] = useState<Page>();
  const [error, setError] = useState("");
  useEffect(() => {
    let active = true;
    setData(undefined); setError("");
    Promise.all([listGames(), listRecruitments(game, currentPage)]).then(([available, result]) => {
      if (active) { setChoices(available); setData(result); }
    }).catch(() => { if (active) setError("募集を取得できませんでした。ページを更新してください。"); });
    return () => { active = false; };
  }, [game, currentPage]);
  return <section>
    <h2>募集を探す</h2>
    <select aria-label="ゲーム" value={game} onChange={event => { setGame(event.target.value as Game | ""); setCurrentPage(1); }}>
      <option value="">すべてのゲーム</option>{choices.map(code => <option key={code} value={code}>{games[code]}</option>)}
    </select>
    {error ? <p role="alert">{error}</p> : !data ? <p role="status">読み込み中…</p> : <>
      {data.items.length === 0 ? <p>該当する募集はありません。</p> : <ul className="recruitment-cards">{data.items.map(item => <li key={item.id}>
        <RecruitmentCard recruitment={item} />
      </li>)}</ul>}
      <p>{currentPage}ページ</p>
      <button disabled={currentPage === 1} onClick={() => setCurrentPage(value => value - 1)}>前のページ</button>
      <button disabled={!data.hasNext} onClick={() => setCurrentPage(value => value + 1)}>次のページ</button>
    </>}
  </section>;
}
