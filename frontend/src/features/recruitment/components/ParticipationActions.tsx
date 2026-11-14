import { useState } from "react";
import { joinRecruitment } from "../api/commands";
import { ApiError } from "../../../shared/api/client";
import type { Detail } from "../api/validation";
export default function ParticipationActions({recruitment,accountId,onJoined}:{recruitment:Detail;accountId?:string;onJoined:(value:Detail)=>void}) {
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState("");
  const [success,setSuccess]=useState(false);
  if(!accountId)return <p>参加するには<a href="/login">ログイン</a>してください。</p>;
  const member=recruitment.participants.some(person=>person.id===accountId);
  const allowed=!member && recruitment.organizer.id!==accountId && recruitment.state==="OPEN" && Date.parse(recruitment.startsAt)>Date.now();
  async function join() {
    setBusy(true);setError("");setSuccess(false);
    try{const value=await joinRecruitment(recruitment.id);onJoined(value);setSuccess(true);}
    catch(error){setError(error instanceof ApiError?error.body.message:"参加結果を確認できませんでした。再表示して確認してください。");}
    finally{setBusy(false);}
  }
  return <div>{member && <p>参加中です。</p>}{success && <p role="status">参加が確定しました。</p>}
    {allowed && <button disabled={busy} onClick={join}>参加する</button>}
    {error && <p role="alert">{error}</p>}</div>;
}
