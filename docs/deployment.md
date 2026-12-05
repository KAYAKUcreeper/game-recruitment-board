# 公開手順：Render + Neon

公開日: 2026-12-05。公開URLは **https://game-recruitment-board.onrender.com/** 。ローカル開発は引き続き`./scripts/dev.sh`を使う。

## 公開した環境

| 項目 | 設定 |
| --- | --- |
| Render | Free / Docker / Ohio / `game-recruitment-board` |
| Neon | Free / PostgreSQL 18 / Ohio / `game-recruitment-boad` / production |
| ソース | GitHubの`8-deploy`ブランチ、公開時commit `702bad6` |
| ヘルスチェック | `/api/games` |
| 自動デプロイ | off。pushしただけでは更新しない |

今回はRender公式CLIで認証し、公式APIへ環境変数を渡して作成した。秘密値はコマンド引数や共有ログに出していない。`render.yaml`は同じ構成を再現するための設定で、作成済みサービスはBlueprintの自動同期には接続していない。

公開HTTPSで登録・ログイン・Secure/HttpOnly Cookie・募集作成・参加・合流情報の権限制御・参加キャンセル・開催中止・ログアウトを実ブラウザで確認済み。確認用アカウント2件と中止済み募集1件が残り、公開一覧に確認用の募集中投稿は残していない。

Renderの再起動後、新しいインスタンスの起動ログとHTTPS応答を確認し、アカウント2・募集1・参加0・失効トークン2・ゲーム3件およびFlyway V1〜V5が保持されたことを確認した。Neonの一時検証ブランチとローカル検証コンテナは後片付け済み。

## 構成と費用

```mermaid
flowchart LR
  Browser[利用者のブラウザ] -->|HTTPS / 画面とAPI| Render[Render / React + Spring Boot]
  Render -->|TLS / SQL| Neon[Neon / PostgreSQL]
```

Renderはアプリを動かす場所、Neonは永続データを保存する場所。Reactはbuild時に静的ファイルへ変換し、Javaのjarへ同梱する。同じURLで画面とAPIを提供するため、開発用Viteサーバーを公開環境で起動する必要はない。

まず両方ともFreeを選ぶ。Render Freeは15分アクセスがないと休止し、次のアクセスに起動待ちが発生する。無料の使用量・メモリには制限があり、常時稼働を保証する構成ではない。Renderの無料PostgreSQLは期限があるため、DBにはNeonを使う。有料への変更は別途判断する。

公式資料（2026-12-05確認）: [Render無料枠](https://render.com/docs/free)、[Neon料金](https://neon.com/pricing)。申し込み時にも最新の料金表示を確認する。

## 1. アカウントとDBを用意する

1. [Render](https://dashboard.render.com/)と[Neon](https://console.neon.tech/)に登録する。
2. NeonでFreeのプロジェクトを作成する。選択可能ならRenderのSingaporeに近いリージョンを選ぶ。
3. PostgreSQLは既存検証環境と同じ18を優先する。選べない場合は、提供されるバージョンで互換性を確認してから公開する。
4. Connect画面でJava/JDBC用の接続情報を確認する。この構成では少数接続とFlywayのため、まず直接接続を使う。

今回の既存プロジェクトは`game-recruitment-boad`（名前は作成時のまま）、Free・PostgreSQL 18・AWS Ohio。これを再利用し、RenderもOhioに合わせる。[Renderのリージョン](https://render.com/docs/regions)。公開前に一時DBブランチで同じmigrationとブラウザシナリオを確認し、確認後にproductionへ適用する。

2026-12-05: 一時ブランチでV1〜V5と公開用イメージのブラウザ4シナリオを確認した後、productionに全migrationを適用済み。productionはgamesの3件のみ、アカウント・募集・参加・失効トークンは0件。接続情報は権限600の`.tools/neon/production.json`へ保存し、Git・Docker buildの対象外とした。通常開発の`.env`は変更していない。

DBパスワードや接続情報をチャットやGitへ貼らない。Neonの[接続ガイド](https://neon.com/docs/connect/connect-from-any-app)を参照する。

## 2. コードをGitHubへ保存する

公開用ブランチのレビュー・テスト後にコミット・プッシュする。Renderへこのリポジトリのアクセス権を付与する。リポジトリを公開設定に変える必要はない。

## 3. Renderで作成する

1. New → Blueprintでリポジトリと公開用ブランチを選ぶ。
2. ルートの`render.yaml`を読み込む。Web Serviceのplanが`free`であることを確認する。
3. 次の環境変数を入力する。

| 名前 | 入力する内容 |
| --- | --- |
| DB_URL | `jdbc:postgresql://<Neonのホスト>/<DB名>?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory`。ユーザー名とパスワードはURLに含めない |
| DB_USERNAME | Neonに表示されたDBユーザー名 |
| DB_PASSWORD | Neonに表示されたDBパスワード |
| APP_JWT_SECRET_BASE64 | Blueprintでは自動生成。今回はランダムな256bit鍵を生成し、API経由で設定済み |

`sslmode=verify-full`でTLSと接続先を検証し、`DefaultJavaSSLFactory`でJREの信頼済みCAを使う。[pgJDBC公式](https://jdbc.postgresql.org/documentation/publicapi/org/postgresql/ssl/DefaultJavaSSLFactory.html)。NeonのJava接続例に追加パラメーターがあれば併せて確認する。HTTPSのOriginはRenderの`RENDER_EXTERNAL_URL`から取得する。独自ドメインへ変更するときだけ`APP_ALLOWED_ORIGIN=https://実際のホスト名`を設定する（末尾スラッシュなし）。

4. 作成を実行する。Docker buildの後、Flywayが公開DBへV1〜V5を適用する。
5. `/api/games`のhealth checkが成功し、Liveになるのを待つ。

`render.yaml`では自動デプロイをoffにしている。更新はテスト・コミット・プッシュ後、RenderのManual Deployから行う。

作成済みサービスを更新するときは、Render Dashboardで`game-recruitment-board`を開き、Manual DeployからDeploy latest commitを選ぶ。新しいBlueprintを作る操作ではなく、既存サービスを更新する。リージョン・環境変数などの設定変更はDashboardかCLI/APIで行う。

公式資料: [Docker](https://render.com/docs/docker)、[Blueprint](https://render.com/docs/blueprint-spec)、[環境変数](https://render.com/docs/environment-variables)。

## 4. 公開URLで確認する

- `/`で募集一覧、`/login`・`/register`・`/mypage`の直接アクセスと再読込で画面が出る。
- テスト用の募集者・参加者を別アカウントで登録・ログインする。
- 募集作成 → 参加 → 合流情報閲覧 → 参加キャンセルを確認する。
- 未ログイン・未参加者に合流情報が返らない。ログアウト後の保護APIは401になる。
- Renderを再起動しても、登録したアカウント・募集が残る。
- 公開URL・確認日・結果を記録する。失敗項目を残したまま公開完了としない。

公開環境で`reset-contract-db.sh`を実行しない。Schemathesis・Hurlの通常コマンドは専用ローカルDBを対象とする。公開DBへ負荷・初期化テストを向けない。

## Dockerの流れ

`docker build -t game-recruitment-board:public-check .`はソースから実行用イメージを作る。イメージを起動したものがコンテナ。コンテナを作り直してもNeonのデータは残る。`.env`はイメージに含めず、接続情報を起動時に渡す。

公開イメージは`production` profile、非root UID 10001で動く。Secure Cookieが有効なため、公開確認にはHTTPSを使う。メモリ上限512MBでのローカル起動結果は`specs/002-game-recruitment/quickstart.md`へ記録する。

専用のローカルDBで公開イメージを確認するときは、設定済みの`.env`があるリポジトリルートで次を実行する。

```bash
docker compose up -d db
./scripts/create-contract-db.sh
docker build -t game-recruitment-board:public-check .
docker run -d --rm --name grb-public-check --memory=512m \
  --network game-recruitment-board_default \
  -p 127.0.0.1:18080:8080 --env-file .env \
  -e DB_URL=jdbc:postgresql://db:5432/game_recruitment_contract \
  -e APP_ALLOWED_ORIGIN=http://localhost:18080 \
  game-recruitment-board:public-check
```

`http://localhost:18080/`を開く。これはローカル確認用のHTTP例外であり、公開先にはHTTPSを使う。ChromiumはlocalhostでSecure Cookieを扱えるが、他のホスト名へ置き換えない。[Cookieの仕様](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Set-Cookie)。

`npm --prefix frontend run test:e2e:production`でViteなしのブラウザ4シナリオを実行できる（PlaywrightのブラウザとOS依存ライブラリの準備が必要）。最初に`/api/games`が200になるまで最大60秒待ち、migration中の接続リセットを避ける。SchemathesisやHurlのresetと同時実行しない。終了時は`docker stop grb-public-check`で検証用コンテナだけを停止する。DBのvolumeは削除しない。

## トラブル時

| 症状 | 確認すること |
| --- | --- |
| build失敗 | Renderログの失敗工程。依存ライブラリ取得とJava/Nodeのバージョン |
| 起動・health check失敗 | DB_URLのJDBC形式、DB資格情報、TLS、Flywayエラー、メモリ上限 |
| 操作で「画面を更新」 | ブラウザのURLと許可Originの一致、Cookie、HTTPS |
| ローカルでログイン直後に401 | [WSLの時計](wsl-clock.md)を確認する。JWTの検証条件を緩めて回避しない |
| しばらく使わないと遅い | Freeの休止からの起動を待つ |

ログ共有時はCookie・JWT・パスワード・DB接続情報を除く。データを保護するため、失敗時にDBの削除やFlyway履歴の手動変更をしない。
