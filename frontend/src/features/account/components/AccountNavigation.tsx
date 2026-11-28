import { useState } from "react";
import { useAuth } from "../AuthProvider";

export default function AccountNavigation() {
  const { state, loading, logout } = useAuth();
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");

  async function exit() {
    setBusy(true);
    setMessage("");
    try {
      await logout();
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "ログアウトできませんでした。");
    } finally {
      setBusy(false);
    }
  }

  if (loading) return null;
  if (!state) return <>
    <a href="/register">アカウント登録</a>
    <a href="/login">ログイン</a>
  </>;

  return <>
    <button disabled={busy} onClick={() => void exit()}>{busy ? "処理中…" : "ログアウト"}</button>
    {message && <p role="alert">{message}</p>}
  </>;
}
