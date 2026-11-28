# Hurlによるユーザーシナリオ

Hurl 8.1.0（公式npmパッケージ`@orangeopensource/hurl`、frontendのlockで固定）を使う。
先にDBと専用サーバーを起動する。

```bash
docker compose up -d --wait db
./scripts/create-contract-db.sh
./scripts/run-backend.sh contract
```

別ターミナルで、リポジトリルートから実行する。

```bash
./scripts/run-hurl-scenarios.sh
```

このスクリプトは`game_recruitment_contract`だけをシナリオごとに初期化する。
開発用DBのデータは保持する。SchemathesisやPlaywrightとは同時に実行しない。

| ファイル | 確認する操作 |
| --- | --- |
| recruitment-lifecycle.hurl | 2人の登録・ログイン、募集、検索、参加、合流情報、キャンセル、本人一覧、ログアウト |
| recruitment-management.hurl | 合流情報更新、満員から締め切り、空き後再開、中止と閲覧制限 |
| errors-and-access.hurl | 未ログイン、他人の管理、自分の募集への参加、重複、締切後参加、入力・未存在 |

`[Captures]`は応答から後で使う値を取り出す。例えば`recruitment_id: jsonpath "$.id"`で募集IDを記憶し、次のURLに`{{recruitment_id}}`として埋め込む。
`[Asserts]`は期待値を検査する。`jsonpath "$.participantCount" == 1`は参加後の人数を検査し、HTTP行はステータスを検査する。各応答の`Cache-Control: no-store`も検査する。

`--no-cookie-store`により、募集者と参加者のCookieを個別に明示する。
ログイン後にCSRFを再取得し、Cookieとheaderを組にして送る。
開始日時はスクリプトが翌日の日本時間・分単位で生成する。ログインIDとテスト用パスワードも実行ごとに生成し、捕捉したJWT・CSRF・パスワードをレポートや共有ログへ保存しない。
失敗時は秘密情報を含み得るHTTP詳細を非表示とし、シナリオ名と成否だけを出す。

Hurlは利用者の操作順を確認する。OpenAPIへの適合はSchemathesis、同時実行と時刻境界はJava/Testcontainers、画面操作はPlaywrightで確認する。
記法は[Hurl公式ドキュメント](https://hurl.dev/docs/capturing-response.html)を参照。
