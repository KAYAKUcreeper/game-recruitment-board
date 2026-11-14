#!/usr/bin/env bash
# Start the local app in one terminal; Ctrl+C stops the app and its database.
set -euo pipefail
TASK_ROOT=$(cd -- "$(dirname -- "$0")/.." && pwd)
cd "$TASK_ROOT"

for command in docker npm setsid curl; do
  if ! command -v "$command" >/dev/null; then
    echo "必要なコマンドがありません: $command" >&2
    exit 1
  fi
done
if [ ! -f .env ]; then
  echo '先に ./scripts/init-local-env.sh を実行してください。' >&2
  exit 1
fi
if [ ! -d frontend/node_modules ]; then
  echo '先に npm --prefix frontend ci を実行してください。' >&2
  exit 1
fi

backend_pid=''
frontend_pid=''
db_started=false
cleanup() {
  local result=$?
  trap - EXIT INT TERM
  echo
  echo '開発サーバーを停止しています…'
  # Each group was created by this invocation using setsid. Never target a
  # process group selected by name or an inherited shell's process group.
  for app_pid in "$frontend_pid" "$backend_pid"; do
    if [ -n "$app_pid" ]; then
      kill -TERM -- "-$app_pid" 2>/dev/null || true
    fi
  done
  if [ "$db_started" = true ]; then
    docker compose stop db || result=1
  fi
  echo '停止しました。DBデータは保持されています。'
  exit "$result"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

mkdir -p .tools/dev
echo '開発用DBを起動しています…'
# Also clean up if compose starts the container but its health check fails.
db_started=true
docker compose up -d --wait db

echo 'バックエンドとReactを起動しています…'
setsid ./scripts/run-backend.sh > .tools/dev/backend.log 2>&1 &
backend_pid=$!
setsid npm --prefix frontend run dev > .tools/dev/frontend.log 2>&1 &
frontend_pid=$!

ready=false
for ((attempt=0; attempt<300; attempt++)); do
  if ! kill -0 "$backend_pid" 2>/dev/null || ! kill -0 "$frontend_pid" 2>/dev/null; then
    echo '起動に失敗しました。.tools/dev/backend.log と frontend.log を確認してください。' >&2
    exit 1
  fi
  if curl --silent --fail --max-time 2 http://127.0.0.1:8080/api/games >/dev/null \
    && curl --silent --fail --max-time 2 http://127.0.0.1:5173/api/games >/dev/null; then
    ready=true
    break
  fi
  sleep 1
done
if [ "$ready" != true ]; then
  echo '起動待ちがタイムアウトしました。.tools/dev/ 内のログを確認してください。' >&2
  exit 1
fi

echo
echo '起動しました: http://localhost:5173/'
echo 'このターミナルを開いたまま操作してください。終了は Ctrl+C です。'
echo 'ログ: .tools/dev/backend.log / .tools/dev/frontend.log'
# If either server exits, shut down the other one and the database as well.
if wait -n "$backend_pid" "$frontend_pid"; then
  echo '開発サーバーが終了したため、全体を停止します。'
else
  echo '開発サーバーが異常終了しました。ログを確認してください。' >&2
  exit 1
fi
