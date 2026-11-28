import { useState } from "react";
import { passwordHasLineBreak } from "../input";

interface Props {
  value: string;
  onChange: (value: string) => void;
  autoComplete: "new-password" | "current-password";
  invalid: boolean;
}

export default function PasswordField({ value, onChange, autoComplete, invalid }: Props) {
  const [message, setMessage] = useState("");
  return (
    <div>
      <label>
        パスワード
        <input
          type="password"
          value={value}
          onChange={(event) => {
            if (passwordHasLineBreak(event.target.value)) {
              setMessage("改行を含むパスワードは入力できません。");
              return;
            }
            setMessage("");
            onChange(event.target.value);
          }}
          onPaste={(event) => {
            if (passwordHasLineBreak(event.clipboardData.getData("text"))) {
              event.preventDefault();
              setMessage("改行を含むパスワードは貼り付けできません。");
            } else setMessage("");
          }}
          autoComplete={autoComplete}
          autoCapitalize="none"
          spellCheck={false}
          aria-invalid={invalid}
          aria-describedby="password-error password-help"
        />
      </label>
      <p id="password-help">
        15〜128文字。改行は使用できません。
      </p>
      {message && <p role="alert">{message}</p>}
    </div>
  );
}
