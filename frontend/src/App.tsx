import { AuthProvider } from "./features/account/AuthProvider";
import RegisterPage from "./features/account/pages/RegisterPage";
import LoginPage from "./features/account/pages/LoginPage";
import AccountStatus from "./features/account/components/AccountStatus";
import AccountNavigation from "./features/account/components/AccountNavigation";
import RecruitmentListPage from "./features/recruitment/pages/RecruitmentListPage";
import RecruitmentDetailPage from "./features/recruitment/pages/RecruitmentDetailPage";
import CreateRecruitmentPage from "./features/recruitment/pages/CreateRecruitmentPage";
import MyRecruitmentsPage from "./features/recruitment/pages/MyRecruitmentsPage";
export default function App() {
  return (
    <AuthProvider>
      <main>
        <AccountStatus />
        <h1>ゲーム募集掲示板</h1>
        <nav>
          <a href="/">募集一覧</a>
          <a href="/recruitments/new">募集を作成</a>
          <a href="/mypage">マイページ</a>
          <AccountNavigation />
        </nav>
        {window.location.pathname === "/register" ? (
          <RegisterPage />
        ) : window.location.pathname === "/login" ? (
          <LoginPage />
        ) : window.location.pathname === "/" ? <RecruitmentListPage />
          : window.location.pathname === "/recruitments/new" ? <CreateRecruitmentPage />
          : window.location.pathname === "/mypage" ? <MyRecruitmentsPage />
          : /^\/recruitments\/[^/]+$/.test(window.location.pathname)
            ? <RecruitmentDetailPage id={window.location.pathname.split("/")[2]} />
            : <p role="alert">ページが見つかりません。</p>}
      </main>
    </AuthProvider>
  );
}
