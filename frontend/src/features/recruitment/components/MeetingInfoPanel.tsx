import { useEffect,useState } from "react";
import { getMeetingInfo } from "../api/recruitments";
import { ApiError } from "../../../shared/api/client";
import type { Detail,MeetingInfo } from "../api/validation";
import MeetingInfoEditor from "./MeetingInfoEditor";
export default function MeetingInfoPanel({recruitment,accountId}:{recruitment:Detail;accountId?:string}) {
  const [now,setNow]=useState(Date.now);
  const [data,setData]=useState<{id:string;accountId:string;value:MeetingInfo}>();
  const [error,setError]=useState("");
  const [retry,setRetry]=useState(0);
  const owner=accountId===recruitment.organizer.id;
  const allowed=!!accountId && (owner || (recruitment.participants.some(p=>p.id===accountId) && recruitment.state!=="CANCELLED" && Date.parse(recruitment.startsAt)>Math.max(now,Date.now())));
  useEffect(()=>{
    const delay=Date.parse(recruitment.startsAt)-Date.now();
    if(delay<=0)return;
    const timer=setTimeout(()=>setNow(Date.now()),Math.min(delay,2147483647));
    return ()=>clearTimeout(timer);
  },[recruitment.startsAt,now]);
  useEffect(()=>{
    let active=true;setData(undefined);setError("");
    if(allowed && accountId) getMeetingInfo(recruitment.id).then(value=>{if(active)setData({id:recruitment.id,accountId,value});})
      .catch(error=>{if(active)setError(error instanceof ApiError?error.body.message:"合流情報を取得できませんでした。");});
    return ()=>{active=false;};
  },[allowed,accountId,recruitment.id,retry]);
  if(!allowed)return null;
  return <section className="recruitment-panel recruitment-meeting" aria-labelledby="meeting-info-title">
    <div className="recruitment-panel-heading"><h3 id="meeting-info-title">合流情報</h3><button className="button-subtle" onClick={()=>setRetry(value=>value+1)}>合流情報を再表示</button></div>
    {error?<p role="alert">{error}</p>:data?.id===recruitment.id && data.accountId===accountId?<>
      <p className="recruitment-text recruitment-meeting-text">{data.value.registered?data.value.text:"合流情報は未登録"}</p>
      {owner && recruitment.state!=="CANCELLED" && Date.parse(recruitment.startsAt)>Math.max(now,Date.now()) && <MeetingInfoEditor key={`${recruitment.id}:${accountId}:${retry}`} id={recruitment.id} initialText={data.value.text} onUpdated={()=>setRetry(value=>value+1)}/>}
    </>:<p>読み込み中…</p>}</section>;
}
