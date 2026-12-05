# 掲示板API契約ガイド

正本: [schema/game-recruitment/openapi.yaml](../../../schema/game-recruitment/openapi.yaml)。業務要件: [spec.md](../spec.md)。保存/状態: [data-model.md](../data-model.md)。全12操作を実装済み。検証結果は下記と[quickstart](../quickstart.md)に記録する。

## API一覧（/api配下）

| メソッド | URL | 認証 | 成功/用途 |
| --- | --- | --- | --- |
| GET | /games | 不要 | 200 固定3ゲーム |
| GET | /recruitments | 不要 | 200 受付のみ、game任意、page=1既定、20件 |
| POST | /recruitments | 必須＋CSRF | 201 作成、Location付き公開詳細 |
| GET | /recruitments/{recruitmentId} | 不要 | 200 公開詳細。合流情報を含めない |
| POST | /recruitments/{recruitmentId}/participations/me | 必須＋CSRF | 201 即時参加、更新後公開詳細 |
| POST | /recruitments/{recruitmentId}/participations/me/cancel | 必須＋CSRF | 200 本人キャンセル、更新後公開詳細 |
| POST | /recruitments/{recruitmentId}/close | 必須＋CSRF | 200 手動締め切り、更新後公開詳細 |
| POST | /recruitments/{recruitmentId}/reopen | 必須＋CSRF | 200 空きのある手動締め切りを再開 |
| POST | /recruitments/{recruitmentId}/cancel | 必須＋CSRF | 200 開催中止、更新後公開詳細 |
| GET | /recruitments/{recruitmentId}/meeting-info | 必須 | 200 許可された人だけ合流情報 |
| POST | /recruitments/{recruitmentId}/meeting-info | 必須＋CSRF | 200 募集者による登録/更新/未登録へ戻す |
| GET | /me/recruitments | 必須 | 200 kind/periodによる本人の各区分、20件 |

成功応答はcommit完了後。公開詳細は合流情報・認証情報を含めない。合流情報は`registered`と`text`を返し、未登録ではfalse/空文字。画面に「合流情報は未登録」と表示する。

2026-12-05: GET /gamesはgamesマスタから表示順・コード・表示名を取得する。3ゲームのコード・表示名・JSON形式は既存OpenAPIと互換とし、管理用APIは増やさない。募集のgameはマスタへの外部キーで保証する。
参加/キャンセル/管理の成功後は最新公開詳細を表示し、既に開いた別画面は再表示時に更新する。200/201の内容は当該処理の成立時点のsnapshotであり、後続操作による即時変化をpushしない。

## 認証とCSRF

[認証契約](../../../schema/auth/openapi.yaml)のauth_token、XSRF-TOKEN、X-XSRF-TOKENと、期限/失効/Originを再利用。
GET /auth/csrfはauth契約の操作であり、掲示板契約に重複定義しない。
全POSTは同一security requirement内のAuthCookie＋CsrfCookie＋CsrfHeader（AND）。公開GETはsecurity=[]、不正JWTでも公開情報を取得可能。
合流情報と本人一覧はAuthCookieのみ必須。401でログインへ、403で権限またはCSRFの理由を表示。CSRF_INVALIDの場合だけ再取得を行い、業務権限403ではCSRF失敗と混同しない。POSTの自動再送はしない。
全API応答no-store、秘密情報のJSON/ログ出力なし。セッション、refresh token、任意OriginのCORSは追加しない。

## エラー

形はauthと同じ`code/message/fields`。掲示板は独立したcode/項目enumを持つ。fieldsは項目名のみ。

| HTTP | code | 意味 |
| --- | --- | --- |
| 400 | VALIDATION_ERROR | JSON/文字数/ゲーム/整数/日時/UUID/queryが無効 |
| 401 | UNAUTHENTICATED | JWTなし、不正、期限切れ、失効、本人不在 |
| 403 | CSRF_INVALID | Cookie/header/Origin不一致 |
| 403 | NOT_OWNER | 募集者だけの操作を他人が要求 |
| 403 | MEETING_INFO_FORBIDDEN | 合流情報の閲覧権限なし |
| 404 | RECRUITMENT_NOT_FOUND | 有効UUIDだが募集が存在しない |
| 409 | OWN_RECRUITMENT / ALREADY_PARTICIPATING / NOT_PARTICIPATING | 本人関係の制約 |
| 409 | RECRUITMENT_FULL / RECRUITMENT_CLOSED / RECRUITMENT_CANCELLED / RECRUITMENT_STARTED | 状態/期限による不可 |
| 409 | NOT_MANUALLY_CLOSED | 再開対象が手動締め切りでない |
| 405 | METHOD_NOT_ALLOWED | 未対応のメソッド、Allow付き。本文編集/削除APIは設けない |
| 415 | UNSUPPORTED_MEDIA_TYPE | 本文ありの操作のContent-Type不適合 |
| 500 | INTERNAL_ERROR | 内部詳細なし |
| 503 | SERVICE_UNAVAILABLE | DB/transaction障害。処理成功を表示しない |

無効JSONを正常型へ暗黙変換しない。参加等のbody不要POSTはrequestBodyを定義しない。複数条件に違反する要求は、CSRF/Origin→認証→JSON/path/query→存在→本人の権限→現在状態の順で確認してよい。未存在のprivate要求でも認証を省略しない。

## HTTP/画面補完方針

- 重複参加・未参加のキャンセルは409。人数は変えない。開始後のキャンセルも409。
- closeは開始前・中止前なら既に手動締め切りでも200。中止の再要求は409、再開していない募集へのreopenも409。
- participantsはjoinedAt順（同時は本人ID）で表示名の重複を許容。UUIDで本人判定。
- マイページはkind=created/participating、period=upcoming/pastを明示。UIは4区分をタブで切り替え、選んだ区分の一覧だけを表示する。タブごとのページ位置を保持し、切り替え時にそのページを再取得する。カードのサイズは一覧と共通とする。
- 一覧/詳細のゲーム・タイトル・文章・表示名はプレーンテキストで表示。textareaで改行を保持し、改行が保存される境界/ブラウザテストを実施。
- タイトル・募集文・合流情報の入力欄は手動でサイズ変更できないようにする。募集作成と合流情報編集の両画面に適用する。
- 全ページ共通の見出し「ゲーム募集掲示板」は中央揃えで表示する。
- 上部ナビゲーションは各項目を等間隔に並べた小さめのボタンとして表示し、ホバー時とキーボードフォーカス時に枠を表示する。リンクによるページ移動とログアウトの動作は維持する。
- 募集一覧のゲーム選択欄は「ゲーム」というラベル文字を表示せず、読み上げ用の名前を付ける。一覧の再表示ボタンは置かず、最新情報の再取得はブラウザのページ更新で行う。
- マイページの4区分にも再表示ボタンは置かず、最新情報の再取得はブラウザのページ更新で行う。
- マイページの見出しは、作成・開始前を「募集中」、作成・過去を「過去の募集」、参加・開始前を「参加中」、参加・過去を「過去の参加」と表示する。日時・本人による区分の条件は維持する。
- 募集詳細にも「募集一覧へ戻る」「再表示」は置かず、一覧への移動は共通ナビゲーション、最新情報の再取得はブラウザのページ更新で行う。
- 募集一覧とマイページの募集は共通のカード形式で縦に並べる。ゲーム・状態、目立つタイトル、日本時間の開始日時、募集者、参加人数／募集人数を表示し、カードから詳細へ移動できるようにする。
- 募集詳細は一覧カードと色・角丸を揃え、上部のゲーム・状態・タイトル・基本情報、募集内容、参加者、参加操作、権限に応じた合流情報、募集者向け管理操作の順でまとめる。参加者名はタグ形式、管理操作は最下部に表示する。
- 存在しない募集は専用表示、空の一覧は空である説明。エラー時の人数や成功状態を推測して書き換えず、再表示する。
- 画面: `/`一覧、`/recruitments/new`作成、`/recruitments/:id`詳細、`/mypage`本人一覧。既存`/register`・`/login`を維持。history/popstateの最小ルーティングを使い、専用Router依存は必須にしない。
- ログアウト/401/期限到達・参加キャンセル時にprivate合流情報の画面stateを消す。公開情報は維持。保存コピーを消す機能はない。

## 生成・認証統合の注意

別Maven executionの出力は`backend/target/generated-sources/game-recruitment/`、packageは`com.gamerecruitment.recruitment.adapter.web.generated.api/model`。既存authの出力は維持。
interfaceOnly/skipDefaultInterface/useSpringBoot4/useJackson3をauthと同じにし、検証をスキップしない。生成DTOはweb adapter専用。
Unicode文字数とconst、未知JSON、整数の型、未来時刻、権限は生成annotationだけに依存せずdomain/HTTPテストで保証。

現在のauth生成Errorのenumへ新しい掲示板code/fieldsを渡さない。共有web envelopeと機能ごとの変換に分け、auth応答の互換性を回帰テストで維持。
CurrentAccountFilter/SecurityConfigurationに保護経路を追加し、公開GETの認証スキップと私有GETの保護を先にテストする。

## 検証状況

### 実装後の検証（2026-11-28）

- OpenAPI Generator 7.26.0: auth・掲示板の検証、別packageへの生成とJava 25でのコンパイルが成功。OpenAPI正本の変更はない。
- Java `verify` 253件、frontend型チェック・Vitest 65件・buildが成功。内向き依存、実DB競合・期限・rollback・初期化を含む。
- Schemathesis 4.30.1: 修正後の掲示板生成12項目とauth・明示シナリオ等10項目、計22項目が成功（分割実行）。5 checks、seed 20261010、max_examples 20。全12操作の正常系と400/401/403/404/409/415を照合した。
- 生成テストが検出した不正queryエンコードの500を400 VALIDATION_ERRORへ修正し、実HTTPの4入力で回帰確認。TRACEはTomcatがアプリ処理前に拒否するため、追加のno-store assertはauthと同じGET/POSTに適用する。
- Hurl 8.1.0の3シナリオ（61 HTTP操作）が成功。本人UUID、人数・状態・合流情報権限、公開情報の非漏えい、no-storeを確認。
- ブラウザ実行と手動目標の状況・コマンドは[quickstart](../quickstart.md)を参照。JWT・CSRF・パスワードは結果に記録しない。

設計時の静的検証結果をここへ追記する。Generatorのvalidate/生成成功は業務動作や実APIの合格を意味しない。
実装後は[quickstart](../quickstart.md)に従い、Schemathesisの契約検証、Hurlのユーザーシナリオ、独立した業務ルールテストを実行する。

Hurlでは認証APIのCSRF取得・登録・ログインも含め、掲示板APIの操作を連結する。作成した募集ID、認証Cookie、CSRF値をcaptureして後続要求へ渡す。公開詳細に合流情報がないこと、参加後の人数、キャンセル後の権限、締切・再開・中止後の状態をassertする。


### 設計時の静的検証結果（2026-10-10）

- OpenAPI Generator CLI 7.26.0: `validate`成功、`No validation issues detected.`。
- Schemathesis 4.30.1: 文書を読み込み、全12操作を確認。実APIには接続していない。
- JSON Schema Draft 2020-12: 12 component schema、23件のexample、Unicode/文字数/ゲーム/定員/日時の形式境界、securityのANDと公開DTOの分離を確認。
- authと同じ設定でSpring API interface 5個＋model 12個を`/tmp`へ一時生成し成功。
- 生成した17 JavaファイルをJava 25と既存auth jarの依存classpathでコンパイルし成功。deprecated APIの注記のみ。新しいMaven executionへの統合・手書きcontrollerのコンパイルは実装段階で検証する。
- 掲示板APIの実応答・業務ロジック・競合・ブラウザ/手動受け入れは未実施。生成物はリポジトリへ追加しない。
- 検証した契約のSHA-256: `57cab3d3f60fdd0811733af1d53c22d34632803cd9d96b594d6254030af9a7bf`。

再検証（リポジトリルートから）:

```bash
docker run --rm --network none \
  --mount type=bind,src="$PWD/schema/game-recruitment",dst=/schema,readonly \
  openapitools/openapi-generator-cli:v7.26.0 validate -i /schema/openapi.yaml
```

JSONの型は明示的に検証し、生成DTO/Jackson既定の小数→整数や数値→文字列のcoercionへ依存しない。認証の既存応答と入力を保つ設定範囲を実装時に検証する。
private GETの行ロックはreadOnly=falseのtransactionで実行する。
