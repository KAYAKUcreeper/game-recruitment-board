# 掲示板の起動・受け入れ検証計画

掲示板コード・V3/V4マイグレーション・自動テストを実装済み。以下に起動と検証手順を示す。
既存の環境/秘密設定/認証/停止手順は[auth quickstart](../001-auth/quickstart.md)を使う。

## 環境と契約

Java 25、Node.js 22系、既存npm lock、PostgreSQL 18.4、Docker Compose、Python契約環境を再利用。
契約: [OpenAPI](../../schema/game-recruitment/openapi.yaml)、保存/状態: [data-model](data-model.md)、HTTP/エラー: [契約ガイド](contracts/README.md)。

リポジトリルートから:

```bash
./scripts/init-local-env.sh
docker compose up -d --wait db
./scripts/run-backend.sh
```

設定済みなら`./scripts/dev.sh`の1コマンドでも起動できる。http://localhost:5173/ を開き、
終了時は同じターミナルでCtrl+Cを押す。DBのnamed volumeとデータは保持する。個別起動と同時実行しない。

別ターミナル:

```bash
npm --prefix frontend ci
npm --prefix frontend run dev
```

http://localhost:5173/ を開く。募集者と参加者は別ブラウザcontextで登録・ログインする。V3/V4はFlywayが実装後の起動時に適用する。

## 自動検証

```bash
export JAVA_HOME="$PWD/.tools/jdk-25.0.4.1+1"
export PATH="$JAVA_HOME/bin:$PATH"
export MAVEN_USER_HOME="$PWD/.tools/maven-user"
./backend/mvnw -f backend/pom.xml -Dmaven.repo.local="$PWD/.tools/m2" verify
npm --prefix frontend run typecheck
npm --prefix frontend run test -- --run
npm --prefix frontend run build
```

Java verifyは2契約の検証・DTO生成、domain/application、MockMvc、実DB競合、ArchUnit、auth回帰を含める。frontendは応答の実行時検証、エラー/空/期限・権限表示を含める。

専用DBのAPIで契約/ブラウザを検証する:

```bash
./scripts/create-contract-db.sh
./scripts/run-backend.sh contract
```

別ターミナルで、掲示板表を含むよう拡張済みの初期化SQLを使って:

```bash
./scripts/reset-contract-db.sh
uv sync --project tests/contract --locked
uv run --project tests/contract pytest tests/contract/test_auth_contract.py tests/contract/test_recruitment_contract.py
```

`test_recruitment_contract.py`はCSRF取得、複数の本人fixture、未来の募集、全12操作の正常/異常、5 checks、固定seedを含む。
同じIDで登録→募集→参加→初期化を2回検証する。Hurl・Playwrightと同時実行しない。

### Hurlのユーザーシナリオ

HurlはAPI契約の生成検査ではなく、利用者の操作を順番に実行する最終シナリオテストに使用する。公式npmパッケージ`@orangeopensource/hurl` 8.1.0を開発依存としてpackage-lockに固定し、Node.js 22環境から実行する。

実行スクリプトは、専用contract DBを初期化してから、衝突しないIDと未来のJST日時を変数として渡す。概念上の実行は次の形とする。

```bash
npm --prefix frontend exec hurl -- \
  --test --no-cookie-store \
  --variable base_url=http://127.0.0.1:8081/api \
  --variable organizer_id=<実行ごとのID> \
  --variable participant_id=<実行ごとのID> \
  --variable starts_at=<未来のJST日時> \
  tests/scenarios/*.hurl
```

実行は`./scripts/run-hurl-scenarios.sh`を使う。シナリオごとの専用DB初期化、ID・テスト用パスワード・未来JST日時の生成と直列実行を行う。
HurlファイルはCookie storeに依存せず、募集者・参加者それぞれのauth_tokenとCSRF値をcaptureして明示的に送る。JWT、パスワード、CSRF値をレポートへ保存しない。
記法と各シナリオは[Hurlガイド](../../tests/scenarios/README.md)を参照。

Hurlで確認するシナリオ:

1. 2アカウントを登録してそれぞれログインする。
2. 募集者が募集を作成し、募集IDをcaptureする。
3. 未ログインで一覧・公開詳細を閲覧し、合流情報が含まれないことを確認する。
4. 参加者が参加し、人数・参加者・マイページ・合流情報を確認する。
5. 参加者がキャンセルし、人数減少と合流情報の403を確認する。
6. 募集者が締切・再開・合流情報更新・中止を行い、各状態と権限を確認する。
7. ログアウト後の認証必須操作が401になることを確認する。

ブラウザ（既存ローカル配置を使う場合）:

```bash
PLAYWRIGHT_BROWSERS_PATH="$PWD/.tools/playwright" \
LD_LIBRARY_PATH="$PWD/.tools/browser-libs/usr/lib/x86_64-linux-gnu" \
npm --prefix frontend run test:e2e
```

通常環境のブラウザ導入はauthのガイドに従う。Chrome/Firefoxの対象と実行したbrowserを結果に明示する。

## 受け入れシナリオ

1. **公開検索（US1）**: 未ログイン・不正Cookieでも一覧/詳細が開く。3ゲームの絞り込み、受付のみ、開始時刻/作成時刻/UUID順、21件以上の次ページ、空表示を確認。公開JSONにmeetingInfo/loginId/password/JWTを含めない。
2. **作成（US2）**: 募集者を除く1/9人、タイトル1/100、本文1/2000、改行/Unicode、JST分単位の未来時刻で作成。直後0人、マイページ掲載。0/10/小数/文字列・空白・過去/現在/不実在日時・未知ゲーム/JSON項目は拒否。本文編集・募集削除は不可。
3. **参加（US3）**: 別本人が承認なし参加し人数/参加者/マイページが変わる。本人の募集・重複・未ログイン・各受付不可状態を拒否。最後1枠へ10人同時要求し成功1件、DB人数/公開count/participant配列が一致。
4. **キャンセル（US4）**: 開始前の本人がfull/manual/cancelledから取り消せる。fullだけ自動受付、manual/cancelledは維持。再参加はOPENだけ。合流情報と本人一覧から消える。二重キャンセルで二重減算なし、他人の操作不可。
5. **管理/合流情報（US5）**: 募集者がFULLからmanual close、空きあり再開、中止。中止は不可逆・参加履歴維持。満員/manual中の合流情報更新、空/空白の未登録化、1000/1001境界。仕様の権限表全ケース、cancel後・開始後は参加者403、募集者は閲覧可だが編集不可。
6. **マイページ（US6）**: 自分の作成/参加を開始前/過去に区分、順序/次ページ/空を確認。満員/manual/cancelledも残る。キャンセル済み参加だけ消える。再読み込み・再ログイン・DB再接続で同じ結果。
7. **初期化（US7）**: contract DBへアカウント・募集・参加を作り、拡張SQLで初期化。同じIDで全工程を2回行う。ゲーム一覧は残る。開発DB名のガード拒否を専用fixtureで検証し、開発DBを実際に削除しない。

## 競合と時刻の専用テスト

- MutableClockでstartsAt直前/ちょうど/直後。中止を優先する状態、期限後すべての変更拒否、募集者private閲覧例外。
- ロックを保持して別要求を待機させ、Clockを開始時刻へ進めてから解除する。受信時点が開始前でも待機後の参加/キャンセル/管理は拒否。
- 最終検証前にClockを進め、作成の未来性が失われた場合はrollback、commit失敗503で親/参加を残さない。
- 参加対参加、同一本人対同一本人、キャンセル対キャンセル、キャンセル対close、reopen対join、cancel対meeting更新を実DBで確認。
- 公開detailの人数/配列一致、private読取対キャンセル/中止の順序、古い画面からの操作拒否。
- JWT失効/期限/CSRF/Origin/DB503、公開GETの不正JWT許容、機能ごとErrorのcode/fields、POST自動再送なしを回帰検証。

## 手動検証と記録

SC-001検索1分、SC-002登録〜公開5分、SC-003参加〜合流情報30秒、SC-006初見5人中4人は実測する。
未実施は未実施として記録。自動テスト時間や設計完成を達成結果に置き換えない。
SC-004/005/007は上の実DB・境界・初期化結果を記録する。
契約の構文/生成、実APIの契約、業務動作、手動受け入れを区別する。部分的な実装検証結果は以下に記録する。

## 初版の実装・検証（2026-11-28）

### ゲームマスタ導入（2026-12-05）

V5でgamesの3行を初期登録し、既存のrecruitments.gameへ外部キーを追加する。V1〜V4は変更しない。開発環境は通常起動時のFlywayで移行し、データ初期化は不要。契約テストのresetは引き続き4表だけを対象とし、gamesを保持する。
`GameMasterMigrationTest`がV4の募集・参加・合流情報の保持、不明コードの23503、参照中削除の23001を確認する。`GameMasterQueryTest`はDBの表示順と表示名の読取をrollback付きで確認する。
Java verify全258件、frontend全73テスト・型チェック・buildが成功。実API・Hurl・ブラウザの最終結果は完了後に追記する。

### 公開準備と最終検証（2026-12-05 / `8-deploy`）

- production追加後のJava verify全262件が成功（失敗・エラー・スキップ0）。productionの画面公開、既知ルートのSPA forward、API保護、Secure Cookie、異なるOriginの拒否を4件追加した。
- frontend全73件・型チェックが成功。React buildは公開用DockerのNode stageでも成功。
- 公開用Dockerのbuild成功。Node/JDK/JREの公式イメージをdigest固定し、秘密ファイル・ローカル依存物をcontextから除外した。
- ローカル公開用コンテナは非root UID/GID 10001、512MiB上限で起動した。待機時メモリ約228.6MiB。画面、静的JS、詳細URLの直接アクセスが200、保護APIの未ログインアクセスが401。大規模な負荷検証は未実施。
- コンテナ再起動後も専用DBのアカウント12件・募集3件・参加2件・ゲーム3件が保持された。中止済み募集は公開一覧へ出ないため、データ保持はDB件数でも確認した。
- `render.yaml`をRender公式JSON Schemaで検証し、エラー0件。これはクラウド上の作成成功や公開完了を意味しない。
- Hurl 3シナリオ（61 HTTP操作）が成功。通常のChromium 4シナリオ、Viteを使わない公開用コンテナのChromium 4シナリオも成功。Secure Cookieを含む登録・ログイン・ログアウト、募集・参加・キャンセルを確認した。
- 時刻対処前のSchemathesis全体実行は16成功・6失敗。失敗は生成リクエスト前の準備用募集作成が401になるもので、発行直後のJWTのiatが現在時刻より約1秒先になっていた。別のJava時計計測でも45秒間に1502ms/1621msの逆行を2回検出した。WSLのNTPは有効・同期済みの表示だったが、この時点ではT059を未完了とした。
- **時計対処後はSchemathesis全22項目が成功**（331.17秒、失敗0）。Ubuntu内のsystemd-timesyncdを停止・自動起動無効にし、Windows/WSL標準同期を維持した。安定後の90秒測定2回で逆行0回、進む速さも正常だった。Windowsと比較した測定、原因、変更・復旧手順は[調査記録](../../docs/wsl-clock.md)へ保存。T059を完了した。WSLを再起動しての確認は未実施。
- 一時的な診断コードは除去した。認証の発行時刻検証・3600秒の期限・猶予0秒は変更していない。成功するまでの再試行やsleepを契約テストへ追加していない。
- NeonのFree/PG18/Ohioに接続し、一時ブランチでV1〜V5と公開用イメージのChromium 4シナリオが成功。初回の起動途中の接続リセットを受け、production用Playwrightに最大60秒のAPI起動待ちを追加した。その後productionにもV1〜V5を適用し、games3件と業務4表が0件であることを確認した。JDBC verify-full接続と別の外部TLS証明書/ホスト名検証（TLSv1.3）も成功した。
- Render Free/Docker/Ohioへcommit `702bad6`を公開。https://game-recruitment-board.onrender.com/ でHTTPSの登録・ログイン・Secure/HttpOnly Cookie・募集作成・参加・合流情報・参加取消・開催中止・ログアウトが成功した。合流情報は未ログイン401/未参加403、ログアウト後は保護API401を確認。トップ・登録・ログイン・マイページの直接GETとゲーム一覧APIも200。
- Renderを再起動し、異なるインスタンスでの新しい起動ログと公開HTTPS応答を確認。Neonのアカウント2件・中止済み募集1件・参加0件・失効トークン2件・ゲーム3件とmigration履歴V1〜V5が保持された。検証用のNeon子ブランチとローカルコンテナは削除・停止済み。ローカル.envは変更せず、.neonはproductionに関連付けてGit/Docker対象外にした。
- T061を完了。初見評価・手動所要時間・Firefoxは引き続き未実施。公開設定・更新方法はdocs/deployment.mdへ記録した。Renderの自動デプロイはoffで、後続の資料だけのコミットを公開コードへ自動反映しない。

### 初版時点の記録

- US4〜US7を実装し、US2で残っていた作成後のマイページ導線も接続した。全12 API操作を利用できる。
- Java `verify` 253件成功（失敗・エラー・スキップ0）。authと掲示板のOpenAPI検証・Java生成・コンパイル、ArchUnit、実PostgreSQLによる競合・期限・rollback・初期化を含む。
- 権限表180ケースを純粋なJavaテストで確認。開始直前・ちょうど・直後、募集者・参加者・未参加者、OPEN/FULL/manual/cancelledのclose/reopen/cancel/update/viewを網羅した。
- 実DBで同時二重取消、取消とclose、reopenとjoin、中止と合流情報更新、親ロック待機後の期限到達を確認。操作途中のDELETE/合流情報UPDATE後に開始時刻へ到達した場合と、管理操作のcommit失敗でもrollbackした。
- 初期化は専用DBの4表だけを空にし、同じIDで2回繰り返せる。別DB名のguard拒否、通常APIに退会・初期化・募集DELETEがないこと、固定3ゲームの提供を確認した。開発DBは初期化していない。
- frontend typecheck・Vitest全65件・build成功。参加キャンセル、管理の確認表示、合流情報編集、マイページ4区分/個別ページ/401/空/再表示、業務上の403でCSRFを再取得しないことを含む。
- 契約生成テストで、不正なqueryエンコード（`%`/`%GG`/不正UTF-8）が500になる問題を検出し、400 VALIDATION_ERRORへ修正。実HTTPの4入力で400とno-storeを再検証した。TRACEはTomcatがアプリ前で拒否するため、追加のno-store検査は契約のGET/POSTを対象とし、5 checksは維持する。
- Schemathesis 4.30.1: 掲示板の生成12項目と、auth・正常系・不正query・2回初期化の10項目、計22項目が成功（修正後に分割実行）。固定seed 20261010、max_examples 20、既存の5 checksを使用。拒否応答だけでなく全12操作の正常な応答も照合した。
- Hurl 8.1.0: 3ファイル、計61 HTTP操作が成功。役割別CookieとCSRFをcaptureし、人数・状態・本人一覧・合流情報・エラー・no-storeをassertした。
- Playwright: Chromiumで募集1・既存auth3の計4シナリオ成功。改行とJST表示、未参加者への非表示、参加→合流情報→取消による即時消去、更新→締切→再開→中止、本人一覧を実際のReact画面で確認した。
- Firefoxでのブラウザ実行、SC-001/002/003の手動所要時間、SC-006の初見5人評価は未実施。自動テスト成功をこれらの達成結果に置き換えない。画面デザインの見直しは別作業。

再実行は上のJava/frontend、専用環境のSchemathesis、`./scripts/run-hurl-scenarios.sh`、Playwrightの順で行う。DBを共有するHTTPテストは直列実行する。

## 過去の実装中の検証結果（2026-11-07）

### US3検証（2026-11-14）

- `JoinAndMeetingInfoContractTest` 3件成功。参加201と人数・状態の更新、重複/募集者/満員/締切/中止/開始済みの409、401/403/404、合流情報の未登録と権限別取得、公開JSONへの秘密情報非漏えいを確認。
- `ConcurrentParticipationTest` 3件成功。実PostgreSQLで残り1枠への10人同時参加は成功1件、同一本人の10要求も参加行1件。親行ロック待機中に開始時刻へ達した参加は拒否し、参加行を残さない。
- 作成契約5件、募集の認証・CSRF契約4件、依存方向1件も再検証し、今回のJava計16件が成功。
- frontend typecheck、Vitest全45件、build成功。参加成功/409/401/503、合流情報の未登録/403、ログアウト・開始時刻到達での表示消去、ログアウト後の遅延応答破棄を確認。
- マイページはUS6で実装予定。Hurl・ブラウザE2E・手動時間目標は未実施であり、掲示板全体の完成確認は未完了。

### US2再検証（2026-11-14）

- Ubuntu Docker Engine 29.8.1からTestcontainers PostgreSQL 18.4へ接続して検証成功。
- `CreateRecruitmentContractTest` 5件成功: 201/Location/0人、公開detail、入力境界、未知JSON・型変換拒否・日時検証、401/403/415/503、PUT/PATCH/DELETE 405。
- `CreateRecruitmentTransactionTest` 2件、`RecruitmentDeadlineTest` 2件成功: commit失敗503/rollback、別接続と再ログイン後の保持、重複表示名でもUUIDで本人判定、期限到達rollback。
- 既存`AuthenticationContractTest` 2件、`RecruitmentSecurityContractTest` 4件成功。
- frontend typecheck、Vitest全29件、build成功。作成画面のログイン必須、3ゲーム、項目エラー、改行/JST入力、成功詳細導線を確認。マイページ導線はUS6完成時に接続する。
- 以下は2026-11-07時点の履歴。Docker停止により未検証だった作成APIは今回の再検証で確認済み。Hurl・ブラウザE2E・手動目標は引き続き未実施。

- TestcontainersのPostgreSQL 18.4へFlyway V1〜V4を適用して成功。開発DBは使用しない。
- `RecruitmentSecurityContractTest` 4件と`AuthenticationContractTest` 2件が成功。公開GETの不正Cookie許容、private GET/POSTの401、CSRF/Originの403、失効DB障害の503を確認。
- 存在しない募集の例外が認証側の汎用処理に捕捉され500になる不具合を検出し、掲示板の例外処理を優先して404へ修正。
- `RecruitmentTransactionTest` 2件が成功。作成・参加・締め切り・キャンセルの保存、キャンセル後の合流情報拒否、例外による作成ロールバックを確認。
- 掲示板全体の受け入れ、並列参加、Hurl、画面検証は未完了。
- US2実装中: POST作成のtransaction接続、JWT本人UUID、201/Locationと公開詳細、JSON型・RFC3339検証、React作成画面を追加。JavaコンパイルとDB不要6テスト、frontend型チェック・全24テスト・build、追加の入力境界2テストが成功。作成契約の2テストはDockerデーモン停止により起動前エラーとなり未検証。T021〜T025/T027は残りのテスト・結合確認まで未完了とする。
- 追加検証: `RecruitmentDeadlineTest` 2件、`RecruitmentCommitTest` 1件、`DependencyTest` 1件、`PublicRecruitmentQueryTest` 2件が成功。処理途中の期限到達でのrollback、commit失敗の伝播、内向き依存、公開検索の絞り込み・ページング・人数整合性を確認。
- 不正game/page/UUIDの型変換例外が500になっていたため、400 VALIDATION_ERRORへ変換する処理を追加。
- `PublicRecruitmentContractTest` 3件が成功。ゲーム一覧、空一覧、不正query/UUID、404、公開JSONの秘密情報除外、21件のページングを確認。
- US1公開検索: Reactの一覧・詳細画面、絞り込み・ページ移動・再表示・空/404表示、JST表示、プレーンテキスト表示とAPI応答の実行時検証を追加。frontend typecheck、Vitest全23件、本番buildが成功。
- `PublicRecruitmentQueryTest`を4件へ拡張し成功。同じ開始日時のcreated_at/id順、全3ゲームの絞り込み、参加の同時更新中も公開詳細のcountと配列長が一致することを確認。ブラウザE2Eと手動時間目標は未実施。


## 設計時の検証結果（2026-10-10）

OpenAPI Generator validate、Schemathesis読込（12操作）、Draft 2020-12の23 examplesと境界/認証条件、API interface 5個＋model 12個の一時生成・Java 25コンパイルが成功。
生成物は/tmpのみ。Maven統合・実API・全体の業務動作はまだ検証していない。
新FKに合わせるApiTestSupportの初期化とprivate行ロックtransactionのreadOnly=falseも実装対象。
