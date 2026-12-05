import { useEffect, useState } from "react";
import { ApiError } from "../../../shared/api/client";
import { getRecruitment } from "../api/recruitments";
import { games, states, type Detail } from "../api/validation";
import { japanTime } from "../date";
import { useAuth } from "../../account/AuthProvider";
import ParticipationActions from "../components/ParticipationActions";
import MeetingInfoPanel from "../components/MeetingInfoPanel";
import RecruitmentManagement from "../components/RecruitmentManagement";
export default function RecruitmentDetailPage({ id }: { id: string }) {
  const auth=useAuth();
  const [data, setData] = useState<Detail>();
  const [error, setError] = useState("");
  useEffect(() => {
    let active = true;
    setData(undefined); setError("");
    getRecruitment(id).then(result => { if (active) setData(result); }).catch(error => {
      if (active) setError(error instanceof ApiError && error.status === 404 ? "募集が見つかりません。" : "募集を取得できませんでした。ページを更新してください。");
    });
    return () => { active = false; };
  }, [id]);
  return <section className="recruitment-detail">
    {error ? <p role="alert">{error}</p> : !data ? <p role="status">読み込み中…</p> : <>
      <header className="recruitment-panel recruitment-detail-header">
        <div className="recruitment-card-top">
          <span className="recruitment-card-game">{games[data.game]}</span>
          <span className="recruitment-card-state" data-state={data.state}>{states[data.state]}</span>
        </div>
        <h2>{data.title}</h2>
        <dl className="recruitment-detail-facts">
          <div className="recruitment-fact-wide"><dt>開始日時</dt><dd><time dateTime={data.startsAt}>{japanTime(data.startsAt)}（日本時間）</time></dd></div>
          <div><dt>募集者</dt><dd>{data.organizer.displayName}</dd></div>
          <div><dt>参加人数</dt><dd><strong>{data.participantCount}</strong> / {data.capacity}人</dd></div>
        </dl>
      </header>
      <section className="recruitment-panel" aria-labelledby="recruitment-description-title">
        <h3 id="recruitment-description-title">募集内容</h3>
        <p className="recruitment-text recruitment-description">{data.description}</p>
      </section>
      <section className="recruitment-panel" aria-labelledby="recruitment-participants-title">
        <div className="recruitment-panel-heading">
          <h3 id="recruitment-participants-title">参加者</h3>
          <span className="recruitment-participant-count">{data.participantCount}／{data.capacity}人</span>
        </div>
        {data.participants.length ? <ul className="recruitment-participant-tags">{data.participants.map(person => <li key={person.id}>{person.displayName}</li>)}</ul> : <p className="recruitment-empty-participants">参加者はまだいません。</p>}
      </section>
      <ParticipationActions key={`participation:${auth.state?.account.id ?? "guest"}`} recruitment={data} accountId={auth.state?.account.id} onJoined={setData}/>
      <MeetingInfoPanel recruitment={data} accountId={auth.state?.account.id}/>
      <RecruitmentManagement key={`management:${auth.state?.account.id ?? "guest"}`} recruitment={data} accountId={auth.state?.account.id} onUpdated={setData}/>
    </>}
  </section>;
}
