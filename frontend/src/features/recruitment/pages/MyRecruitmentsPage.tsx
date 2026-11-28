import { useEffect,useState } from "react";
import { useAuth } from "../../account/AuthProvider";
import { listMyRecruitments,type MyKind,type MyPeriod } from "../api/recruitments";
import { games,states,type Page } from "../api/validation";
import { ApiError } from "../../../shared/api/client";
import { japanTime } from "./RecruitmentListPage";

function MySection({kind,period}:{kind:MyKind;period:MyPeriod}) {
  const [page,setPage]=useState(1);
  const [data,setData]=useState<Page>();
  const [error,setError]=useState("");
  const [unauthenticated,setUnauthenticated]=useState(false);
  const [retry,setRetry]=useState(0);
  const label=`${kind==="created"?"作成した募集":"参加した募集"}（${period==="upcoming"?"開始前":"過去"}）`;
  useEffect(()=>{
    let active=true;setData(undefined);setError("");setUnauthenticated(false);
    listMyRecruitments(kind,period,page).then(result=>{if(active)setData(result);})
      .catch(error=>{if(active){setError("募集を取得できませんでした。");setUnauthenticated(error instanceof ApiError && error.status===401);}});
    return ()=>{active=false;};
  },[kind,period,page,retry]);
  return <section aria-label={label}><h3>{label}</h3><button onClick={()=>setRetry(value=>value+1)}>再表示</button>
    {unauthenticated?<p><a href="/login">ログイン</a>してください。</p>:error?<p role="alert">{error}</p>:!data?<p>読み込み中…</p>:<>
      {data.items.length?<ul>{data.items.map(item=><li key={item.id}><a href={`/recruitments/${item.id}`}>{item.title}</a>
        <p>{games[item.game]} ／ {japanTime(item.startsAt)}（日本時間）</p><p>{states[item.state]} ／ {item.participantCount}／{item.capacity}人</p></li>)}</ul>:<p>該当する募集はありません。</p>}
      <p>{page}ページ</p><button disabled={page===1} onClick={()=>setPage(value=>value-1)}>前のページ</button><button disabled={!data.hasNext} onClick={()=>setPage(value=>value+1)}>次のページ</button>
    </>}
  </section>;
}
export default function MyRecruitmentsPage() {
  const auth=useAuth();
  if(auth.loading)return <p>ログイン状態を確認中…</p>;
  if(!auth.state)return <p>マイページには<a href="/login">ログイン</a>が必要です。</p>;
  return <section key={auth.state.account.id}><h2>マイページ</h2><a href="/recruitments/new">募集を作成</a>
    {(["created","participating"] as const).flatMap(kind=>(["upcoming","past"] as const).map(period=><MySection key={`${kind}-${period}`} kind={kind} period={period}/>))}
  </section>;
}
