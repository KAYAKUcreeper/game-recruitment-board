# ゲーム募集掲示板

公開URL: **https://game-recruitment-board.onrender.com/**

Render FreeとNeon Freeで公開。休止後の最初のアクセスは起動待ちが発生することがある。

Java/Spring Boot、React/TypeScript、PostgreSQLを使う学習用Webアプリ。
アカウント登録・ログイン・ログアウト、募集検索・作成・参加・参加キャンセル、
募集者による締め切り・再開・中止、合流情報の閲覧・更新、マイページを実装済み。
画面デザインの見直しと公開HTTPSでの主要操作確認を実施済み。手動の使いやすさ評価は今後実施する。

公開準備の構成・設定手順は[公開手順](docs/deployment.md)、開発工程を含む発表の下書きは[発表構成](docs/presentation.md)を参照。
WSLでログイン直後に認証が失敗する場合は[時計の調査・対処記録](docs/wsl-clock.md)を参照。

```mermaid
flowchart LR
    Browser[React画面 :5173] -->|/api| API[Spring Boot :8080]
    API --> DB[DockerのPostgreSQL :5432]
```

## ローカル起動

Linux/WSL x86_64、Node.js 22.12以上の22系、DockerとCompose、Python 3が必要。
Dockerを実行できるユーザーで、リポジトリルートから次を実行する。

設定済みの環境では、次の1コマンドでDB・バックエンド・Reactを起動できる。

```bash
./scripts/dev.sh
```

`起動しました`と表示されたら http://localhost:5173/ を開く。
同じターミナルで **Ctrl+C** を押すと、アプリと開発用DBをまとめて停止する。
DBデータは削除しない。Docker自体が起動している必要がある。
ログはGit管理対象外の`.tools/dev/backend.log`と`.tools/dev/frontend.log`に保存する。
この一括スクリプトと以下の個別起動は同時に実行しない。

初回準備・個別起動:

```bash
./scripts/install-local-jdk.sh
./scripts/init-local-env.sh
docker compose up -d --wait db
./scripts/run-backend.sh
```

別のターミナルで画面を起動する。

```bash
cd frontend
npm ci
npm run dev
```

http://localhost:5173/register で登録し、ログイン画面へ進む。
`.env`はローカルの秘密設定で、Gitには含めない。生成したJWTやパスワードもログへ記録しない。

DBの表は起動時にFlywayでV1〜V4を自動適用する。Dockerのnamed volumeにデータを保存するため、
停止後も募集・参加は残る。通常の停止には`docker compose stop db`を使う。

## 検証

Javaの業務ルール・同時実行・依存方向はJUnit/Testcontainers、画面部品はVitestで検証する。
OpenAPI Generatorが契約を検証してJavaのAPI型を生成する。
Schemathesisは実APIの契約適合、Hurlは利用者の操作順、Playwrightはブラウザ操作を確認する。

専用環境を起動する（開発サーバーとは別の8081番ポート）。

```bash
docker compose up -d --wait db
./scripts/create-contract-db.sh
./scripts/run-backend.sh contract
```

別ターミナルで、以下を**順番に**実行する。同じ専用DBを使うため並列実行しない。

```bash
./scripts/reset-contract-db.sh
uv run --project tests/contract pytest tests/contract/test_auth_contract.py tests/contract/test_recruitment_contract.py
./scripts/run-hurl-scenarios.sh
npm --prefix frontend run test:e2e
```

初期化スクリプトは`game_recruitment_contract`の4表だけを空にし、開発DBを変更しない。
固定ゲーム3種は残る。サーバーは実行中のターミナルでCtrl+C、DBは`docker compose stop db`で停止する。

仕様・設計・全テストの実行方法と結果は[掲示板ガイド](specs/002-game-recruitment/quickstart.md)と
[authガイド](specs/001-auth/quickstart.md)、Hurlのcapture/assertの説明は[シナリオガイド](tests/scenarios/README.md)を参照。
API契約は[auth](schema/auth/openapi.yaml)と[game-recruitment](schema/game-recruitment/openapi.yaml)で分離して管理する。
