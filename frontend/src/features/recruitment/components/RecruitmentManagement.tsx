import { useState } from "react";
import { manageRecruitment, type ManagementAction } from "../api/commands";
import { ApiError } from "../../../shared/api/client";
import type { Detail } from "../api/validation";
export default function RecruitmentManagement({recruitment,accountId,onUpdated}:{recruitment:Detail;accountId?:string;onUpdated:(value:Detail)=>void}) {
  const [confirm,setConfirm]=useState<ManagementAction>();
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState("");
  const [success,setSuccess]=useState("");
  if(accountId!==recruitment.organizer.id || recruitment.state==="CANCELLED" || Date.parse(recruitment.startsAt)<=Date.now())return null;
  const labels:Record<ManagementAction,string>={close:"募集を締め切る",reopen:"募集を再開する",cancel:"開催を中止する"};
  async function execute() {
    if(!confirm)return;
    setBusy(true);setError("");setSuccess("");
    try {onUpdated(await manageRecruitment(recruitment.id,confirm));setConfirm(undefined);setSuccess("募集を更新しました。");}
    catch(error){setError(error instanceof ApiError?error.body.message:"結果を確認できませんでした。再表示してください。");}
    finally {setBusy(false);}
  }
  return <section><h3>募集の管理</h3>
    {recruitment.state!=="MANUALLY_CLOSED" && <button disabled={busy} onClick={()=>setConfirm("close")}>{labels.close}</button>}
    {recruitment.state==="MANUALLY_CLOSED" && recruitment.participantCount<recruitment.capacity && <button disabled={busy} onClick={()=>setConfirm("reopen")}>{labels.reopen}</button>}
    <button disabled={busy} onClick={()=>setConfirm("cancel")}>{labels.cancel}</button>
    {confirm && <div role="group" aria-label="操作の確認"><p>{labels[confirm]}。よろしいですか？{confirm==="cancel" && "中止した募集は再開できません。"}</p>
      <button disabled={busy} onClick={()=>void execute()}>実行する</button><button disabled={busy} onClick={()=>setConfirm(undefined)}>戻る</button></div>}
    {error && <p role="alert">{error}</p>}{success && <p role="status">{success}</p>}
  </section>;
}
