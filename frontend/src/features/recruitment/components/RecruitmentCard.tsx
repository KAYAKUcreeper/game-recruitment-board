import { games, states, type Summary } from "../api/validation";
import { japanTime } from "../date";

export default function RecruitmentCard({ recruitment }: { recruitment: Summary }) {
  return <a className="recruitment-card" href={`/recruitments/${recruitment.id}`} aria-label={recruitment.title}>
    <div className="recruitment-card-top">
      <span className="recruitment-card-game">{games[recruitment.game]}</span>
      <span className="recruitment-card-state" data-state={recruitment.state}>{states[recruitment.state]}</span>
    </div>
    <span className="recruitment-card-title">{recruitment.title}</span>
    <div className="recruitment-card-start">
      <span>開始日時</span>
      <time dateTime={recruitment.startsAt}>{japanTime(recruitment.startsAt)}（日本時間）</time>
    </div>
    <div className="recruitment-card-footer">
      <span className="recruitment-card-organizer">募集者：{recruitment.organizer.displayName}</span>
      <span className="recruitment-card-count">参加人数 <strong>{recruitment.participantCount}</strong> / {recruitment.capacity}人</span>
    </div>
  </a>;
}
