#!/usr/bin/env bash
set -euo pipefail
TASK_ROOT=$(cd -- "$(dirname -- "$0")/.." && pwd)
cd "$TASK_ROOT"
# Always target the dedicated contract server; never reset the development database.
base_url=http://127.0.0.1:8081/api
if ! curl --silent --fail "$base_url/games" >/dev/null; then
  echo '先に ./scripts/run-backend.sh contract を起動してください。' >&2
  exit 1
fi
scenario_time=$(python3 -c 'from datetime import datetime,timedelta,timezone; print((datetime.now(timezone(timedelta(hours=9)))+timedelta(days=1)).replace(second=0,microsecond=0).isoformat())')
for scenario in recruitment-lifecycle recruitment-management errors-and-access; do
  ./scripts/reset-contract-db.sh >/dev/null
  suffix=$(python3 -c 'import uuid;print(uuid.uuid4().hex[:16])')
  scenario_password=$(python3 -c 'import secrets;print(secrets.token_hex(20))')
  # Keep captures and any failure response in memory, never in reports or shared logs.
  if output=$(frontend/node_modules/.bin/hurl --test --no-cookie-store \
      --variable "base_url=$base_url" --variable "organizer_id=ho_$suffix" \
      --variable "participant_id=hp_$suffix" --variable "password=$scenario_password" \
      --variable "starts_at=$scenario_time" "tests/scenarios/$scenario.hurl" 2>&1); then
    echo "$scenario: PASS"
  else
    echo "$scenario: FAIL（秘密情報の出力を避けるため、応答詳細は非表示）" >&2
    exit 1
  fi
  unset output scenario_password
done
