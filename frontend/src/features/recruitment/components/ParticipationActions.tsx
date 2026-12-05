import { useState } from "react";
import { joinRecruitment, cancelParticipation } from "../api/commands";
import { ApiError } from "../../../shared/api/client";
import type { Detail } from "../api/validation";
export default function ParticipationActions({recruitment,accountId,onJoined}:{recruitment:Detail;accountId?:string;onJoined:(value:Detail)=>void}) {
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState("");
  const [success,setSuccess]=useState("");
  if(!accountId)return <p className="recruitment-participation-guest">参加するには<a href="/login">ログイン</a>してください。</p>;
  const member=recruitment.participants.some(person=>person.id===accountId);
  const allowed=!member && recruitment.organizer.id!==accountId && recruitment.state==="OPEN" && Date.parse(recruitment.startsAt)>Date.now();
  async function change(cancel=false) {
    setBusy(true);setError("");setSuccess("");
    try{const value=await (cancel?cancelParticipation:joinRecruitment)(recruitment.id);onJoined(value);setSuccess(cancel?"参加をキャンセルしました。":"参加が確定しました。");}
    catch(error){setError(error instanceof ApiError?error.body.message:"参加結果を確認できませんでした。再表示して確認してください。");}
    finally{setBusy(false);}
  }
  return <div className="recruitment-participation">{member && <p>参加中です。</p>}{success && <p role="status">{success}</p>}
    {allowed && <button disabled={busy} onClick={()=>void change()}>参加する</button>}
    {member && Date.parse(recruitment.startsAt)>Date.now() && <button className="button-secondary" disabled={busy} onClick={()=>void change(true)}>参加をキャンセルする</button>}
    {error && <p role="alert">{error}</p>}</div>;
}
