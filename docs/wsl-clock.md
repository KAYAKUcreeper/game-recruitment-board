# WSLの時計逆行の調査（2026-12-05）

## 症状と切り分け

ログイン直後なのに募集作成が401になることがあり、Schemathesisの準備処理が断続的に失敗した。発行済みJWTのiatが直後の現在時刻より約1秒先になっていた。アプリ以外のJava時計計測でも45秒に1502ms・1621msの逆行を検出した。

対象はUbuntu 24.04.5 / WSL 2.4.13.0 / kernel 5.15.167.4、systemd有効。Docker Desktopのディストリビューションは停止していた。

- `systemd-timesyncd`は有効・稼働中。NTPは同期済み表示だったが、pollは32秒、offsetは約−1.86秒。
- systemd-resolvedのログでは約31秒ごとに時計変更を検出していた。
- カーネルのtickは10636µs（通常10000µs）になっていた。
- Windowsのストップウォッチで40.579秒の間、WSLの補正後monotonic時計は42.619秒進んだ。一方、補正前の`CLOCK_MONOTONIC_RAW`は40.566秒で、Windowsとほぼ一致した。

WSL側の時計が速く進み、NTPで戻される挙動と一致する。Windowsとの同期とUbuntu側のNTPが競合する事例は[Ubuntu公式資料](https://ubuntu.com/wsl/docs/stable/explanation/time-sync/)と[WSLの報告](https://github.com/microsoft/WSL/issues/42426)にも記載されている。外部の報告だけで断定せず、この環境でも一時停止前後で測定した。

## 対処

Ubuntu内の`systemd-timesyncd.service`を一時停止し、Windows/WSL標準の時刻同期を残して比較した。停止直後には速さの再調整があったが、逆行は0回になり、tickは10000µsへ戻った。

安定後の90秒計測が成功したため、Ubuntu内の自動起動も無効にした。実施した変更は`systemctl stop systemd-timesyncd.service`と`systemctl disable systemd-timesyncd.service`。この環境ではWindowsから`wsl.exe --distribution Ubuntu --user root --exec systemctl ...`を使って実行した。

この対処はWindows側で時刻同期しているWSL向け。Renderや通常のLinuxサーバーのNTPを無効にする手順ではない。JavaのClock、JWTの発行時刻検証、有効期限3600秒、期限の猶予0秒は変更していない。

## 再確認する方法

リポジトリルートで次を実行する。読み取り測定だけで、時計や設定は変更しない。

```bash
python3 scripts/check-clock.py --seconds 90
```

`stable: true`、`backward_steps: 0`、`wall_rate`と`monotonic_rate`が1付近なら、この測定区間では安定している。速さはLinuxの補正前時計との比率を見ている。UTCの絶対精度や、スリープ復帰後の状態を保証する検査ではない。

設定を戻す場合はWSL端末で次を実行する。

```bash
sudo systemctl enable --now systemd-timesyncd.service
```

WSL側でNTPが無効と表示されても、それだけでWindowsとの時刻同期まで無効になった意味ではない。Windows側の時刻設定は維持する。

## 最終結果

- 安定後90秒: raw 90.006633秒、wall 90.006706秒、monotonic 90.006708秒。逆行0回、速さの比率1.000001、診断成功。
- 自動起動無効化後、API検証と並行した追加90秒: raw 90.003747秒、wall/monotonic 90.003780秒。逆行0回、速さの比率1.000000、診断成功。
- Windowsとの再比較: 16サンプルの末尾ではWSLとの差が約1.5ms。計測開始時の通信・スケジューリング遅延を含むため、絶対精度の保証値としては扱わない。
- `systemd-timesyncd.service`の自動起動を無効化。Windowsの時刻サービスは実行中・自動起動を維持。
- 同じ設定のSchemathesis全22項目が331.17秒で成功（失敗0）。認証ルールを変更せず、対処前の準備処理の401も解消した。
- WSLを再起動しての確認は未実施。このセッションを終了させる再起動は行っていない。
