import { useState,type FormEvent } from "react";
import { updateMeetingInfo } from "../api/commands";
import { ApiError } from "../../../shared/api/client";
export default function MeetingInfoEditor({id,initialText="",onUpdated}:{id:string;initialText?:string;onUpdated:()=>void}) {
  const [text,setText]=useState(initialText);
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState("");
  const [success,setSuccess]=useState(false);
  async function save(event:FormEvent) {
    event.preventDefault();setError("");setSuccess(false);
    if([...text].length>1000 || /[\uD800-\uDFFF]/u.test(text)){setError("合流情報は1,000文字以内の正しい文字で入力してください。");return;}
    setBusy(true);
    try {const result=await updateMeetingInfo(id,text);setText(result.text);setSuccess(true);onUpdated();}
    catch(error){setError(error instanceof ApiError?error.body.message:"保存結果を確認できませんでした。再表示してください。");}
    finally{setBusy(false);}
  }
  return <form className="recruitment-form recruitment-meeting-editor" onSubmit={save}><label>合流情報を編集<textarea rows={4} value={text} onChange={event=>setText(event.target.value)}/></label>
    <p>空欄で保存すると未登録に戻ります。</p><button disabled={busy}>合流情報を保存</button>
    {error && <p role="alert">{error}</p>}{success && <p role="status">合流情報を保存しました。</p>}
  </form>;
}
