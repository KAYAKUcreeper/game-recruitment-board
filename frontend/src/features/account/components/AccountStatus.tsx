import { useAuth } from "../AuthProvider";
export default function AccountStatus() {
  const { state, loading, error } = useAuth();
  return (
    <section aria-label="ログイン状態">
      {loading ? (
        <p>状態を確認しています…</p>
      ) : state ? (
        <>
          <p>{state.account.displayName}さんでログイン中</p>
          <p>
            有効期限：
            <time dateTime={state.expiresAt}>
              {new Date(state.expiresAt).toLocaleString("ja-JP")}
            </time>
          </p>
        </>
      ) : (
        <p>ログインしていません。</p>
      )}
      {error && <p role="alert">{error}</p>}
    </section>
  );
}
