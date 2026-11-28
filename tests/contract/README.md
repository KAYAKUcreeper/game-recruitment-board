# auth・掲示板API契約テスト

テスト用DBへ接続した`contract`プロファイルのAPIに対して実行する。既定URLは
`http://127.0.0.1:8081/api`。開発DBへ向けないこと。

```bash
uv sync --project tests/contract --locked
uv run --project tests/contract pytest tests/contract/test_auth_contract.py tests/contract/test_recruitment_contract.py
```

正常な5操作のシナリオと異常系を明示的に確認し、さらにSchemathesisが生成した入力で
応答を検証する。生成テストのseedは20261010、max_examplesは20。
Cookie/CSRFはfixtureで準備し、ケースごとに別のアカウントを使用する。

掲示板は全12操作の正常な流れと400/401/403/404/409/415を明示検証し、生成入力でも同じ5 checksを適用する。
専用DBのリセット後、同じIDで登録・募集・参加できることを2回検証する。
DBのリセットを行うため、Hurl・Playwrightとは同時に実行しない。
