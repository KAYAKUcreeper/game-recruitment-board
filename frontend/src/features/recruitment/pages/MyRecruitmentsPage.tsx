import { useEffect,useRef,useState,type KeyboardEvent } from "react";
import { useAuth } from "../../account/AuthProvider";
import { listMyRecruitments,type MyKind,type MyPeriod } from "../api/recruitments";
import { type Page } from "../api/validation";
import { ApiError } from "../../../shared/api/client";
import RecruitmentCard from "../components/RecruitmentCard";

const sections = [
  { kind: "created", period: "upcoming", label: "募集中" },
  { kind: "participating", period: "upcoming", label: "参加中" },
  { kind: "created", period: "past", label: "過去の募集" },
  { kind: "participating", period: "past", label: "過去の参加" },
] as const;

function MySection({kind,period,label,active}:{kind:MyKind;period:MyPeriod;label:string;active:boolean}) {
  const [page,setPage]=useState(1);
  const [data,setData]=useState<Page>();
  const [error,setError]=useState("");
  const [unauthenticated,setUnauthenticated]=useState(false);
  useEffect(()=>{
    if(!active)return;
    let live=true;setData(undefined);setError("");setUnauthenticated(false);
    listMyRecruitments(kind,period,page).then(result=>{if(live)setData(result);})
      .catch(error=>{if(live){setError("募集を取得できませんでした。ページを更新してください。");setUnauthenticated(error instanceof ApiError && error.status===401);}});
    return ()=>{live=false;};
  },[kind,period,page,active]);
  return <section role="tabpanel" id={`mypage-panel-${kind}-${period}`} aria-labelledby={`mypage-tab-${kind}-${period}`} hidden={!active} tabIndex={0}><h3>{label}</h3>
    {unauthenticated?<p><a href="/login">ログイン</a>してください。</p>:error?<p role="alert">{error}</p>:!data?<p>読み込み中…</p>:<>
      {data.items.length?<ul className="recruitment-cards">{data.items.map(item=><li key={item.id}><RecruitmentCard recruitment={item}/></li>)}</ul>:<p>該当する募集はありません。</p>}
      <p>{page}ページ</p><button disabled={page===1} onClick={()=>setPage(value=>value-1)}>前のページ</button><button disabled={!data.hasNext} onClick={()=>setPage(value=>value+1)}>次のページ</button>
    </>}
  </section>;
}

function MyRecruitmentsContent() {
  const [active,setActive]=useState(0);
  const buttons=useRef<(HTMLButtonElement|null)[]>([]);
  function navigate(event:KeyboardEvent<HTMLButtonElement>,index:number) {
    let next:number;
    switch(event.key) {
      case "ArrowRight": next=(index+1)%sections.length;break;
      case "ArrowLeft": next=(index+sections.length-1)%sections.length;break;
      case "Home": next=0;break;
      case "End": next=sections.length-1;break;
      default:return;
    }
    event.preventDefault();setActive(next);buttons.current[next]?.focus();
  }
  return <section><h2>マイページ</h2><a href="/recruitments/new">募集を作成</a>
    <div className="mypage-tabs" role="tablist" aria-label="募集の区分">
      {sections.map((section,index)=><button key={`${section.kind}-${section.period}`} type="button" role="tab"
        id={`mypage-tab-${section.kind}-${section.period}`} aria-controls={`mypage-panel-${section.kind}-${section.period}`}
        aria-selected={active===index} tabIndex={active===index?0:-1} ref={button=>{buttons.current[index]=button;}}
        onClick={()=>setActive(index)} onKeyDown={event=>navigate(event,index)}>{section.label}</button>)}
    </div>
    {sections.map((section,index)=><MySection key={`${section.kind}-${section.period}`} {...section} active={active===index}/>)}
  </section>;
}
export default function MyRecruitmentsPage() {
  const auth=useAuth();
  if(auth.loading)return <p>ログイン状態を確認中…</p>;
  if(!auth.state)return <p>マイページには<a href="/login">ログイン</a>が必要です。</p>;
  return <MyRecruitmentsContent key={auth.state.account.id}/>;
}
