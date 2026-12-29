#!/usr/bin/env bash
# Uji Agen Default Backend 6.0: tool loop + approval (mock), jadwal, goals,
# file manager + policy izin, feed/ideas, avatar, dan konektor tanpa key
# (cuaca Open-Meteo, RSS, browser_open — butuh internet; bila jaringan
# memblokir, bagian itu dilaporkan WARN, bukan lulus diam-diam).
# Pakai data sementara, server dimatikan sesudah uji.
set -euo pipefail
cd "$(dirname "$0")"

PORT="${TEST_PORT:-18787}"
DATA_DIR="$(mktemp -d)"
BASE="http://127.0.0.1:${PORT}"
OUT="$(mktemp)"
trap 'kill ${SERVER_PID:-} 2>/dev/null || true; rm -rf "$DATA_DIR" "$OUT"' EXIT

MOCK_MODEL=1 API_KEY= FALLBACK_MODEL_BASE= FALLBACK_MODEL= FALLBACK_API_KEY= FALLBACK2_MODEL_BASE= FALLBACK2_MODEL= FALLBACK2_API_KEY= MEDIA_API_BASE= MEDIA_API_KEY= MEDIA_MODEL= MEDIA_VIDEO_MODEL= MEDIA_IMAGE_MODEL= ALLOW_PROCEDURAL_VIDEO= REQUIRE_MEDIA_PROVIDER= TTS_API_BASE= TTS_API_KEY= FCM_SERVER_KEY= GOOGLE_CLIENT_ID= GITHUB_CLIENT_ID= NOTION_CLIENT_ID= DISCORD_CLIENT_ID= PORT="$PORT" DATA_DIR="$DATA_DIR" ENV_FILE="$DATA_DIR/.env" node server.mjs &
SERVER_PID=$!

for i in $(seq 1 50); do
  curl -fsS "$BASE/health" >/dev/null 2>&1 && break
  sleep 0.2
done

pass() { echo "OK: $*"; }
# req METHOD PATH [json-body] -> body di stdout, kode HTTP di $CODE
req() {
  local method="$1" path="$2" body="${3:-}"
  if [ -n "$body" ]; then
    CODE="$(curl -sS -o "$OUT.body" -w '%{http_code}' -X "$method" "$BASE$path" \
      -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d "$body")"
  else
    CODE="$(curl -sS -o "$OUT.body" -w '%{http_code}' -X "$method" "$BASE$path" \
      -H "Authorization: Bearer $TOKEN")"
  fi
  cat "$OUT.body"
}
expect_code() { [ "$CODE" = "$1" ] || { echo "GAGAL: $2 — HTTP $CODE, isi:"; cat "$OUT.body"; exit 1; }; }
expect_grep() { grep -q "$1" "$OUT.body" || { echo "GAGAL: $2 — pola '$1' tidak ada di:"; cat "$OUT.body"; exit 1; }; }
json_id() { sed -n 's/.*"id":"\([^"]*\)".*/\1/p' "$OUT.body" | head -n 1; }

echo "== /health =="
curl -fsS "$BASE/health"; echo
curl -fsS "$BASE/health" >"$OUT.body"
expect_grep '"version":"26.2"' "health version 26.2"
expect_grep '"instanceId":"inst-' "health instanceId 25.0"
expect_grep '"requireProvider":true' "health media requireProvider 25.0"
expect_grep '"browser_js"' "health tools browser_js"
expect_grep '"browser-js"' "health capabilities browser-js"
expect_grep '"reasoning-effort"' "health capabilities reasoning-effort"
expect_grep '"space_create"' "health tools space_create"
expect_grep '"browser_click"' "health tools browser_click"
expect_grep '"spaces-artifacts"' "health capabilities spaces"
expect_grep '"task_create"' "health tools task_create"
expect_grep '"background-tasks"' "health capabilities background-tasks"
expect_grep '"authorized":false' "health tanpa token authorized false"
expect_grep '"browser_open"' "health tools browser_open"
expect_grep '"schedules"' "health capabilities schedules"
expect_grep '"tunnel-https"' "health capabilities tunnel"
echo "== /avatar (fallback PNG valid, 18.0) =="
curl -fsS -D - "$BASE/avatar" -o /dev/null | head -n 3
curl -fsS "$BASE/avatar.svg" | grep -q '<svg' && pass "avatar.svg fallback"

TOKEN="$(cat "$DATA_DIR/token.txt")"

echo "== /chat tanpa token (harus 401) =="
code="$(curl -sS -o /dev/null -w '%{http_code}' -X POST "$BASE/chat" \
  -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"halo"}],"agentMode":true}')"
echo "HTTP $code"
[ "$code" = "401" ]
echo "== /auth/check token salah (401) + token benar (200) =="
code="$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/auth/check" -H 'Authorization: Bearer token-salah')"
[ "$code" = "401" ] && pass "auth/check menolak token salah"
code="$(curl -sS -o "$OUT.body" -w '%{http_code}' "$BASE/auth/check" -H "Authorization: Bearer $TOKEN")"
[ "$code" = "200" ] && expect_grep '"authorized":true' "auth/check token benar" && pass "auth/check menerima token benar"
curl -fsS "$BASE/health" -H "Authorization: Bearer $TOKEN" >"$OUT.body"
expect_grep '"authorized":true' "health token benar authorized true"
echo "== /schedules tanpa token (harus 401) =="
code="$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/schedules")"
[ "$code" = "401" ] && pass "REST wajib token"

echo "== /chat mock datetime (tool loop tanpa approval) =="
curl -fsS -N -X POST "$BASE/chat" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"jam berapa sekarang?"}],"agentMode":true}'

echo "== /chat mock shell (tool + approval) =="
curl -fsS -N -X POST "$BASE/chat" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"uji shell approval"}],"agentMode":true}' >"$OUT" &
CURL_PID=$!
APPROVAL_ID=""
for i in $(seq 1 100); do
  APPROVAL_ID="$(sed -n 's/.*"type":"approval","id":"\([^"]*\)".*/\1/p' "$OUT" | head -n 1)"
  [ -n "$APPROVAL_ID" ] && break
  sleep 0.2
done
[ -n "$APPROVAL_ID" ] || { echo "GAGAL: event approval tidak muncul"; cat "$OUT"; exit 1; }
curl -fsS -X POST "$BASE/approve" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"id\":\"$APPROVAL_ID\",\"approved\":true}"; echo
wait "$CURL_PID"
cat "$OUT"
grep -q '"type":"tool","name":"shell"' "$OUT"
grep -q 'halo-dari-shell-mock' "$OUT"
grep -q '"type":"done","model":"mock"' "$OUT"
pass "tool loop + approval shell"

echo "== Izin granular /permissions =="
req GET /permissions >/dev/null; expect_code 200 "GET permissions"
expect_grep '"shell":"ask"' "default shell=ask"
expect_grep '"file_write":"ask"' "default file_write=ask"
req PUT /permissions '{"permissions":{"datetime":"deny"}}' >/dev/null; expect_code 200 "PUT deny datetime"
curl -fsS -N -X POST "$BASE/chat" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"tool:datetime {}"}],"agentMode":true}' >"$OUT"
grep -q 'Ditolak policy izin' "$OUT" || { echo "GAGAL: deny tidak ditegakkan"; cat "$OUT"; exit 1; }
pass "policy deny ditegakkan di tool loop"
req PUT /permissions '{"permissions":{"datetime":"allow"}}' >/dev/null; expect_code 200 "restore datetime allow"
req PUT /permissions '{"permissions":{"tool_ngawur":"allow"}}' >/dev/null; expect_code 400 "tool tak dikenal ditolak"
[ -f "$DATA_DIR/permissions.json" ] && pass "permissions.json persisten"

echo "== Jadwal /schedules CRUD + due =="
DUE="$(date -u -d '+30 minutes' +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date -u -v+30M +%Y-%m-%dT%H:%M:%SZ)"
req POST /schedules "{\"title\":\"Uji reminder\",\"dueAt\":\"$DUE\",\"note\":\"catatan\",\"repeat\":\"daily\"}" >/dev/null
expect_code 201 "POST schedule"; expect_grep 'Uji reminder' "schedule title"
SCHED_ID="$(json_id)"
req GET /schedules >/dev/null; expect_grep 'Uji reminder' "list schedule"
req GET "/schedules/due?withinMinutes=60" >/dev/null; expect_grep 'Uji reminder' "schedule due 60m"
req PUT "/schedules/$SCHED_ID" '{"title":"Uji reminder diubah"}' >/dev/null
expect_code 200 "PUT schedule"; expect_grep 'diubah' "schedule updated"
req POST "/schedules/$SCHED_ID/done" '{}' >/dev/null; expect_grep '"status":"done"' "schedule done"
req POST /api/schedules '{"title":"dari APK","detail":"besok pagi","done":false}' >/dev/null; expect_code 201 "schedule APK /api tanpa dueAt default besok"
req DELETE "/schedules/$SCHED_ID" >/dev/null; expect_code 200 "DELETE schedule"
req GET "/schedules/$SCHED_ID" >/dev/null; expect_code 404 "schedule sudah hilang"
pass "schedules CRUD"

echo "== Goals /goals CRUD + log/progress =="
req POST /goals '{"title":"Uji goal","description":"deskripsi","kind":"tracking"}' >/dev/null
expect_code 201 "POST goal"; GOAL_ID="$(json_id)"
req POST "/goals/$GOAL_ID/log" '{"text":"progres pertama","progress":40}' >/dev/null
expect_code 200 "goal log"; expect_grep '"progress":40' "goal progress 40"
expect_grep 'progres pertama' "goal log tersimpan"
req POST "/goals/$GOAL_ID/progress" '{"progress":100}' >/dev/null
expect_grep '"status":"done"' "goal 100% jadi done"
req GET "/goals?status=done" >/dev/null; expect_grep 'Uji goal' "list goal done"
req DELETE "/goals/$GOAL_ID" >/dev/null; expect_code 200 "DELETE goal"
pass "goals CRUD + log"

echo "== Tool loop schedule_create + goal_create (mock) =="
curl -fsS -N -X POST "$BASE/chat" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"messages\":[{\"role\":\"user\",\"content\":\"tool:schedule_create {\\\"title\\\":\\\"Dari tool\\\",\\\"dueAt\\\":\\\"$DUE\\\"}\"}],\"agentMode\":true}" >"$OUT"
grep -q 'Jadwal dibuat: Dari tool' "$OUT" || { echo "GAGAL schedule_create tool"; cat "$OUT"; exit 1; }
curl -fsS -N -X POST "$BASE/chat" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"tool:goal_create {\"title\":\"Goal dari tool\"}"}],"agentMode":true}' >"$OUT"
grep -q 'Goal dibuat: Goal dari tool' "$OUT" || { echo "GAGAL goal_create tool"; cat "$OUT"; exit 1; }
pass "tool schedule_create + goal_create"

echo "== File manager /files + policy write/delete =="
# Default file_write=ask -> 202 approval dua langkah
req POST /files '{"path":"catatan/uji.txt","content":"halo file"}' >/dev/null
expect_code 202 "file write ask -> 202"; expect_grep 'approvalRequired' "approvalRequired"
FID="$(json_id)"
req POST /approve "{\"id\":\"$FID\",\"approved\":true}" >/dev/null
expect_code 200 "approve file write"; expect_grep '"executed":true' "file write dieksekusi"
req GET "/files?path=catatan" >/dev/null; expect_grep 'uji.txt' "list files"
req GET "/files/content?path=catatan/uji.txt" >/dev/null; expect_grep 'halo file' "read file"
# Traversal ditolak
req POST /files '{"path":"../kabur.txt","content":"x"}' >/dev/null; expect_code 400 "traversal write ditolak"
req GET "/files/content?path=..%2Ftoken.txt" >/dev/null
[ "$CODE" != "200" ] || { echo "GAGAL: traversal read lolos"; cat "$OUT.body"; exit 1; }
pass "traversal ditolak (HTTP $CODE)"
# Policy allow -> tulis langsung; deny -> 403
req PUT /permissions '{"permissions":{"file_write":"allow","file_delete":"allow"}}' >/dev/null
req POST /files '{"path":"langsung.txt","content":"tanpa approval"}' >/dev/null
expect_code 200 "file write allow langsung"
req PUT /permissions '{"permissions":{"file_write":"deny"}}' >/dev/null
req POST /files '{"path":"ditolak.txt","content":"x"}' >/dev/null; expect_code 403 "file write deny -> 403"
req PUT /permissions '{"permissions":{"file_write":"ask"}}' >/dev/null
req DELETE "/files?path=langsung.txt" >/dev/null; expect_code 200 "file delete allow"
req PUT /permissions '{"permissions":{"file_delete":"ask"}}' >/dev/null
req DELETE "/files?path=catatan/uji.txt" >/dev/null; expect_code 202 "file delete ask -> 202"
FID="$(json_id)"
req POST /approve "{\"id\":\"$FID\",\"approved\":false}" >/dev/null
expect_grep '"executed":false' "delete dibatalkan approval"
req GET "/files/content?path=catatan/uji.txt" >/dev/null; expect_code 200 "file masih ada sesudah cancel"
pass "file manager + policy"

echo "== Feed + ideas CRUD =="
req POST /feed '{"title":"Feed uji","body":"isi feed","tags":["uji"]}' >/dev/null
expect_code 201 "POST feed"; FEED_ID="$(json_id)"
req GET /feed >/dev/null; expect_grep 'Feed uji' "list feed"
req PUT "/feed/$FEED_ID" '{"title":"Feed uji v2"}' >/dev/null; expect_grep 'Feed uji v2' "update feed"
req DELETE "/feed/$FEED_ID" >/dev/null; expect_code 200 "DELETE feed"
req POST /ideas '{"title":"Ide uji","body":"detail ide"}' >/dev/null
expect_code 201 "POST idea"; IDEA_ID="$(json_id)"
req PUT "/ideas/$IDEA_ID" '{"status":"accepted"}' >/dev/null; expect_grep '"status":"accepted"' "update idea"
req GET "/ideas?status=accepted" >/dev/null; expect_grep 'Ide uji' "list ideas accepted"
req DELETE "/ideas/$IDEA_ID" >/dev/null; expect_code 200 "DELETE idea"
pass "feed + ideas CRUD"

echo "== Avatar ganti (PNG) + reset =="
PNG_B64='iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII='
req POST /avatar "{\"contentType\":\"image/png\",\"dataBase64\":\"$PNG_B64\"}" >/dev/null
expect_code 200 "POST avatar png"
ctype="$(curl -sS -o /dev/null -w '%{content_type}' "$BASE/avatar")"
[ "$ctype" = "image/png" ] || { echo "GAGAL: GET /avatar content-type $ctype"; exit 1; }
pass "GET /avatar menyajikan PNG tersimpan"
req POST /avatar '{"contentType":"image/png","dataBase64":"aGVsbG8="}' >/dev/null
expect_code 400 "avatar magic bytes salah ditolak"
req DELETE /avatar >/dev/null; expect_code 200 "DELETE avatar"
ctype="$(curl -sS -o /dev/null -w '%{content_type}' "$BASE/avatar")"
[ "$ctype" = "image/png" ] || { echo "GAGAL fallback avatar: $ctype"; exit 1; }
pass "avatar fallback PNG sesudah reset"

echo "== Konektor tanpa key (internet): weather / rss / browser_open =="
if [ "${TEST_NETWORK:-1}" = "1" ]; then
  req GET "/weather?city=Jakarta" >/dev/null
  if [ "$CODE" = "200" ]; then
    expect_grep 'Open-Meteo' "weather source"; expect_grep 'temperature_2m' "weather current"
    pass "weather Open-Meteo nyata: $(head -c 220 "$OUT.body")"
  else echo "WARN: weather gagal (jaringan?): HTTP $CODE $(cat "$OUT.body")"; fi

  req POST /rss '{"url":"https://hnrss.org/frontpage","limit":3}' >/dev/null
  if [ "$CODE" = "200" ]; then
    expect_grep '"items"' "rss items"; pass "rss_fetch nyata: $(head -c 220 "$OUT.body")"
  else echo "WARN: rss gagal (jaringan?): HTTP $CODE $(cat "$OUT.body")"; fi

  req POST /browser/open '{"url":"https://example.com/"}' >/dev/null
  if [ "$CODE" = "200" ]; then
    expect_grep 'Example Domain' "browser_open judul/teks"; expect_grep '"links"' "browser_open links"
    pass "browser_open nyata: $(head -c 220 "$OUT.body")"
  else echo "WARN: browser_open gagal (jaringan?): HTTP $CODE $(cat "$OUT.body")"; fi

  curl -fsS -N -X POST "$BASE/chat" \
    -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
    -d '{"messages":[{"role":"user","content":"tool:weather {\"city\":\"Jakarta\"}"}],"agentMode":true}' >"$OUT"
  if grep -q 'Cuaca .*Open-Meteo' "$OUT"; then pass "tool weather di loop";
  else echo "WARN: tool weather tidak menghasilkan cuaca (jaringan?):"; grep -o 'Error:[^"]*' "$OUT" | head -n 1 || true; fi
else
  echo "SKIP jaringan (TEST_NETWORK=0)"
fi

echo "== Persistensi file data =="
for f in schedules.json goals.json feed.json ideas.json permissions.json; do
  [ -f "$DATA_DIR/$f" ] || { echo "GAGAL: $f tidak ada"; exit 1; }
done
pass "data JSON persisten: schedules/goals/feed/ideas/permissions"

echo "== 6.0 config model + probe mock =="
req POST /config/model '{"apiKey":"kunci-uji-123","test":true}' >/dev/null
expect_code 200 "config model"; expect_grep '"providerConfigured":true' "provider configured"
expect_grep '"ok":true' "probe mock ok"
req GET /config/model >/dev/null; expect_grep '"model":"vaaya/free"' "config get"
pass "config model sekali isi + probe"

echo "== 6.0 notifikasi + heartbeat jadwal due =="
req POST /schedules '{"title":"Uji due","dueAt":"2020-01-01T00:00:00.000Z"}' >/dev/null
expect_code 201 "jadwal due dibuat"
req POST /notifications/heartbeat >/dev/null; expect_code 200 "heartbeat"
req GET /notifications >/dev/null; expect_grep 'Pengingat: Uji due' "notifikasi jadwal due"
req POST /notifications/heartbeat >/dev/null
req GET /notifications >/dev/null
COUNT=$(grep -o 'Pengingat: Uji due' "$OUT.body" | wc -l)
[ "$COUNT" = "1" ] || { echo "GAGAL dedupe notifikasi count=$COUNT"; exit 1; }
pass "notifikasi heartbeat dedupe"

echo "== 7.0 tugas latar belakang + workflow =="
req POST /tasks '{"title":"Uji tugas","prompt":"tool:datetime {}"}' >/dev/null
expect_code 201 "tugas dibuat"; TID=$(json_id)
for i in $(seq 1 50); do req GET "/tasks/$TID" >/dev/null; grep -q '"status":"done"' "$OUT.body" && break; sleep 0.2; done
expect_grep '"status":"done"' "tugas selesai"; expect_grep 'Selesai. Sekarang' "hasil tugas dari tool"
req GET /notifications >/dev/null; expect_grep 'Tugas selesai: Uji tugas' "notifikasi tugas selesai"
req POST /tasks '{"title":"Uji workflow","steps":["tool:datetime {}","tool:memory_search {\"query\":\"uji\"}"]}' >/dev/null
expect_code 201 "workflow dibuat"; WID=$(json_id)
for i in $(seq 1 50); do req GET "/tasks/$WID" >/dev/null; grep -q '"status":"done"' "$OUT.body" && break; sleep 0.2; done
expect_grep '"stepIndex":2' "workflow 2 langkah selesai"
req POST /tasks '{"prompt":""}' >/dev/null; expect_code 400 "tugas kosong ditolak"
# delegasi dari chat (tool task_create) + cegah loop dari latar belakang
curl -fsS -N -X POST "$BASE/chat" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"tool:task_create {\"title\":\"Dari chat\",\"prompt\":\"tool:datetime {}\"}"}],"agentMode":true}' >"$OUT"
grep -q 'Tugas latar belakang dibuat' "$OUT" || { echo "GAGAL delegasi chat"; cat "$OUT"; exit 1; }
req POST /tasks '{"title":"Loop","prompt":"tool:task_create {\"title\":\"anak\",\"prompt\":\"x\"}"}' >/dev/null
LID=$(json_id)
for i in $(seq 1 50); do req GET "/tasks/$LID" >/dev/null; grep -q '"status":"done"' "$OUT.body" && break; sleep 0.2; done
expect_grep 'cegah loop' "tugas latar belakang tidak bisa delegasi lagi"
req GET /tasks >/dev/null; expect_grep '"counts"' "daftar tugas + counts"
pass "tugas latar belakang + workflow + delegasi + anti-loop"

echo "== 8.0 Spaces/artefak =="
req POST /spaces '{"title":"Space Uji","kind":"page","content":"<h1>Halo Space</h1><script>document.title=1</script>"}' >/dev/null
expect_code 201 "space dibuat"; expect_grep 'viewPath' "space viewPath"
SPACE_ID=$(json_id)
VIEW_PATH=$(sed -n 's/.*"viewPath":"\([^"]*\)".*/\1/p' "$OUT.body" | head -n 1)
[ -n "$VIEW_PATH" ] || { echo "GAGAL viewPath kosong"; exit 1; }
# view publik bertoken + CSP sandbox
curl -fsS -D "$OUT.hdr" "$BASE$VIEW_PATH" >"$OUT.body"
expect_grep 'Halo Space' "space view isi"
grep -qi 'content-security-policy: sandbox' "$OUT.hdr" || { echo "GAGAL CSP sandbox"; cat "$OUT.hdr"; exit 1; }
pass "space view bertoken + CSP sandbox"
code="$(curl -sS -o /dev/null -w '%{http_code}' "$BASE/spaces/$SPACE_ID/view?k=salah")"
[ "$code" = "404" ] && pass "space view token salah 404"
req GET /spaces >/dev/null; expect_grep 'Space Uji' "list spaces"
grep -q 'Halo Space' "$OUT.body" && { echo "GAGAL list spaces membocorkan content"; exit 1; } || pass "list spaces tanpa content"
req PUT "/spaces/$SPACE_ID" '{"content":"<h1>Space v2</h1>"}' >/dev/null; expect_code 200 "update space"
curl -fsS "$BASE$VIEW_PATH" >"$OUT.body"; expect_grep 'Space v2' "space view sesudah update"
# doc markdown
req POST /spaces '{"title":"Dok Uji","kind":"doc","content":"# Judul\n\n- satu\n- dua **tebal**"}' >/dev/null
expect_code 201 "doc space dibuat"
DOC_VIEW=$(sed -n 's/.*"viewPath":"\([^"]*\)".*/\1/p' "$OUT.body" | head -n 1)
curl -fsS "$BASE$DOC_VIEW" >"$OUT.body"
expect_grep '<h1>Judul</h1>' "doc markdown heading"; expect_grep '<strong>tebal</strong>' "doc markdown bold"
# rotate link: link lama mati
req POST "/spaces/$SPACE_ID/rotate-link" '{}' >/dev/null; expect_code 200 "rotate link"
code="$(curl -sS -o /dev/null -w '%{http_code}' "$BASE$VIEW_PATH")"
[ "$code" = "404" ] && pass "link lama mati sesudah rotate"
# tool space_create dari chat
curl -fsS -N -X POST "$BASE/chat" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"tool:space_create {\"title\":\"Dari Tool\",\"kind\":\"doc\",\"content\":\"# Hai\"}"}],"agentMode":true}' >"$OUT"
grep -q 'Space dibuat: Dari Tool' "$OUT" || { echo "GAGAL tool space_create"; cat "$OUT"; exit 1; }
pass "tool space_create"
req DELETE "/spaces/$SPACE_ID" >/dev/null; expect_code 200 "delete space"
[ -f "$DATA_DIR/spaces.json" ] && pass "spaces.json persisten"

echo "== 8.0 browser klik/form (internet) =="
if [ "${TEST_NETWORK:-1}" = "1" ]; then
  req POST /browser/click '{"url":"https://www.iana.org/","linkIndex":1}' >/dev/null
  if [ "$CODE" = "200" ]; then
    expect_grep '"clicked"' "browser_click clicked"; pass "browser_click nyata: $(head -c 200 "$OUT.body")"
  else echo "WARN: browser_click gagal (jaringan?): HTTP $CODE $(cat "$OUT.body")"; fi
  req POST /browser/submit '{"url":"https://httpbin.org/forms/post","formIndex":1,"fields":{"custname":"pengguna Uji","custtel":"123"}}' >/dev/null
  if [ "$CODE" = "200" ]; then
    expect_grep '"submittedForm":1' "browser_submit form"; pass "browser_submit nyata: $(head -c 200 "$OUT.body")"
  else echo "WARN: browser_submit gagal (jaringan/captcha?): HTTP $CODE $(cat "$OUT.body")"; fi
else
  echo "SKIP jaringan (TEST_NETWORK=0)"
fi

echo "== 9.0 reasoning effort config + chat =="
req POST /config/model '{"reasoningEffort":"max"}' >/dev/null
expect_code 200 "set reasoning max"; expect_grep '"reasoningEffort":"max"' "config balas max"
req GET /config/model >/dev/null; expect_grep '"reasoningEffort":"max"' "config GET max persisten"
grep -q '^REASONING_EFFORT=max' "$DATA_DIR/.env" && pass "REASONING_EFFORT tersimpan di .env"
req POST /config/model '{"reasoningEffort":"ultra"}' >/dev/null
expect_code 400 "reasoning ultra ditolak 400"
curl -fsS -N -X POST "$BASE/chat" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"halo"}],"agentMode":false,"reasoningEffort":"high"}' >"$OUT"
grep -q '"reasoningEffort":"high"' "$OUT" || { echo "GAGAL done event reasoningEffort"; cat "$OUT"; exit 1; }
pass "chat per-request reasoningEffort high di done event"
code="$(curl -sS -o /dev/null -w '%{http_code}' -X POST "$BASE/chat" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"halo"}],"reasoningEffort":"ultra"}')"
[ "$code" = "400" ] && pass "chat reasoning ultra 400"
req POST /tasks '{"title":"Effort","prompt":"tool:datetime {}","reasoningEffort":"low"}' >/dev/null
expect_code 201 "tugas reasoning low dibuat"; expect_grep '"reasoningEffort":"low"' "tugas simpan effort"
req POST /config/model '{"reasoningEffort":""}' >/dev/null
expect_grep '"reasoningEffort":null' "reasoning dikosongkan lagi"

echo "== 9.0 reasoning diteruskan ke upstream + retry 400 =="
FAKE_PORT=$((PORT+7)); UP_PORT=$((PORT+8)); REC="$DATA_DIR/upstream-bodies.log"; : >"$REC"
cat >"$DATA_DIR/fake-provider.mjs" <<'FAKEEOF'
import http from 'node:http'; import fs from 'node:fs';
let n = 0;
http.createServer((req, res) => {
  let b = ''; req.on('data', (c) => b += c); req.on('end', () => {
    fs.appendFileSync(process.env.REC, b + '\n'); n++;
    if (n === 1 && b.includes('reasoning_effort')) {
      res.writeHead(400, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ error: { message: 'reasoning_effort not supported' } }));
    }
    res.writeHead(200, { 'Content-Type': 'text/event-stream' });
    res.end('data: {"choices":[{"delta":{"content":"HIDUP-UPSTREAM"}}]}\n\ndata: [DONE]\n\n');
  });
}).listen(Number(process.env.FAKE_PORT), '127.0.0.1');
FAKEEOF
REC="$REC" FAKE_PORT="$FAKE_PORT" node "$DATA_DIR/fake-provider.mjs" & FAKE_PID=$!
mkdir -p "$DATA_DIR/up"
API_KEY=uji-key MODEL=uji-model MODEL_BASE="http://127.0.0.1:$FAKE_PORT/v1" REASONING_EFFORT=max \
  PORT="$UP_PORT" DATA_DIR="$DATA_DIR/up" ENV_FILE="$DATA_DIR/up/.env" node server.mjs & UP_PID=$!
for i in $(seq 1 50); do curl -fsS "http://127.0.0.1:$UP_PORT/health" >/dev/null 2>&1 && break; sleep 0.2; done
UP_TOKEN="$(cat "$DATA_DIR/up/token.txt")"
curl -fsS -N -X POST "http://127.0.0.1:$UP_PORT/chat" -H "Authorization: Bearer $UP_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"halo"}],"agentMode":false}' >"$OUT"
grep -q 'HIDUP-UPSTREAM' "$OUT" || { echo "GAGAL chat upstream sesudah retry"; cat "$OUT"; exit 1; }
grep -q '"reasoning_effort":"max"' "$REC" || { echo "GAGAL reasoning_effort tidak diteruskan"; cat "$REC"; exit 1; }
[ "$(wc -l <"$REC")" = "2" ] && pass "upstream: effort max diteruskan, 400 reasoning -> retry tanpa effort, chat hidup"
kill $FAKE_PID $UP_PID 2>/dev/null || true

node unit-test.mjs
echo "== 10.0 peer antar-agen =="
# peer ke diri sendiri: token inbox dari data/peer-token.txt dibuat saat request pertama
curl -sS -o /dev/null -X POST "$BASE/peer/inbox" -H 'Authorization: Bearer pemicu' -H 'Content-Type: application/json' -d '{"from":"x","message":"y"}' || true
PEER_TOK="$(cat "$DATA_DIR/peer-token.txt")"
req POST /peers "{\"name\":\"DiriSendiri\",\"url\":\"$BASE\",\"token\":\"$PEER_TOK\"}"
expect_code 201 "tambah peer"
req GET /peers
expect_grep 'DiriSendiri' "daftar peer"
if grep -q "$PEER_TOK" "$OUT.body"; then echo "GAGAL token peer bocor di GET /peers"; exit 1; fi
pass "token peer tidak bocor"
req POST /peers/DiriSendiri/send '{"message":"halo peer uji"}'
expect_code 200 "kirim pesan peer"
req GET /peer/inbox
expect_grep 'halo peer uji' "inbox peer berisi pesan"
CODE="$(curl -sS -o /dev/null -w '%{http_code}' -X POST "$BASE/peer/inbox" -H 'Authorization: Bearer salah' -H 'Content-Type: application/json' -d '{"from":"x","message":"y"}')"
[ "$CODE" = "401" ] && pass "inbox token salah 401" || { echo "GAGAL inbox token salah kode $CODE"; exit 1; }
node unit-test.mjs
echo "== 11.0 browser penuh =="
req GET /browser/status
expect_code 200 "browser status"
expect_grep '"profileDir"' "browser profil persisten dilaporkan"
curl -fsS "$BASE/health" >"$OUT.body"
expect_grep '"browser_status"' "health tools browser_status"
expect_grep '"browser-full-chromium"' "capabilities browser penuh"
expect_grep '"browser-persistent-login"' "capabilities login persisten"
echo "SEMUA UJI 11.0 LULUS"

echo "== 12.0 konektor + push long-poll =="
sed -i 's/"version":"11.0"/"version":"24.0"/' /dev/null 2>/dev/null || true
# fake IMAP+SMTP+iCal lokal
cat >"$DATA_DIR/fake-mail.mjs" <<'FAKEEOF'
import net from 'node:net'; import http from 'node:http';
net.createServer((s)=>{ s.write('* OK fake imap\r\n'); let buf='';
 s.on('data',(d)=>{ buf+=d; let i; while((i=buf.indexOf('\r\n'))>=0){ const line=buf.slice(0,i); buf=buf.slice(i+2);
  const tag=line.split(' ')[0];
  if(/LOGIN/.test(line)) s.write(`${tag} OK logged in\r\n`);
  else if(/EXAMINE/.test(line)) s.write(`* 1 EXISTS\r\n${tag} OK examine\r\n`);
  else if(/FETCH.*HEADER/.test(line)) s.write(`* 1 FETCH (BODY[HEADER.FIELDS (FROM SUBJECT DATE)] {60}\r\nFrom: Tes <tes@example.com>\r\nSubject: Halo\r\nDate: Sat, 26 Dec 2026 20:00:00 +0700\r\n\r\n)\r\n${tag} OK fetch\r\n`);
  else if(/FETCH.*TEXT/.test(line)) s.write(`* 1 FETCH (BODY[TEXT] {20}\r\nIsi email uji 12.0\r\n)\r\n${tag} OK fetch\r\n`);
  else if(/LOGOUT/.test(line)) { s.write(`* BYE\r\n${tag} OK logout\r\n`); s.end(); }
  else s.write(`${tag} OK\r\n`); }}); }).listen(Number(process.env.IMAP_PORT),'127.0.0.1');
net.createServer((s)=>{ s.write('220 fake smtp\r\n'); let stage=0, buf='';
 s.on('data',(d)=>{ buf+=d; let i; while((i=buf.indexOf('\r\n'))>=0){ const line=buf.slice(0,i); buf=buf.slice(i+2);
  if(stage===3){ if(line==='.') { s.write('250 queued\r\n'); stage=4; } continue; }
  if(/^EHLO/.test(line)) s.write('250 hello\r\n');
  else if(/^AUTH LOGIN/.test(line)){ s.write('334 VXNlcm5hbWU6\r\n'); stage=1; }
  else if(stage===1){ s.write('334 UGFzc3dvcmQ6\r\n'); stage=2; }
  else if(stage===2){ s.write('235 ok\r\n'); stage=0; }
  else if(/^(MAIL|RCPT)/.test(line)) s.write('250 ok\r\n');
  else if(/^DATA/.test(line)){ s.write('354 go\r\n'); stage=3; }
  else if(/^QUIT/.test(line)){ s.write('221 bye\r\n'); s.end(); }
  else s.write('250 ok\r\n'); }}); }).listen(Number(process.env.SMTP_PORT),'127.0.0.1');
http.createServer((req,res)=>{ res.writeHead(200,{'Content-Type':'text/calendar'});
 res.end('BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nSUMMARY:Uji Kalender 12\r\nDTSTART:20270101T090000Z\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n');
}).listen(Number(process.env.ICAL_PORT),'127.0.0.1');
FAKEEOF
IMAP_PORT=$((PORT+11)); SMTP_PORT=$((PORT+12)); ICAL_PORT=$((PORT+13))
IMAP_PORT=$IMAP_PORT SMTP_PORT=$SMTP_PORT ICAL_PORT=$ICAL_PORT node "$DATA_DIR/fake-mail.mjs" & MAIL_PID=$!
sleep 0.5
req POST /connectors "{\"type\":\"gmail\",\"name\":\"GmailUji\",\"email\":\"pengguna@example.com\",\"appPassword\":\"rahasia-uji-12\",\"imapHost\":\"127.0.0.1\",\"imapPort\":$IMAP_PORT,\"imapSecure\":false,\"smtpHost\":\"127.0.0.1\",\"smtpPort\":$SMTP_PORT,\"smtpSecure\":false}"
expect_code 201 "tambah konektor gmail"
req GET /connectors
expect_grep 'GmailUji' "daftar konektor"
if grep -q 'rahasia-uji-12' "$OUT.body"; then echo "GAGAL appPassword bocor di GET /connectors"; exit 1; fi
pass "secret konektor tidak bocor"
if grep -q 'rahasia-uji-12' "$DATA_DIR/connectors.enc"; then echo "GAGAL secret plaintext di disk"; exit 1; fi
[ "$(stat -c %a "$DATA_DIR/connectors.enc")" = "600" ] && pass "connectors.enc terenkripsi mode 600"
CONN_ID="$(json_id)"
req POST "/connectors/$CONN_ID/test" '{}'
expect_grep 'IMAP OK' "tes konektor IMAP"
req POST /connectors "{\"type\":\"ical\",\"name\":\"KalUji\",\"url\":\"http://127.0.0.1:$ICAL_PORT/cal.ics\"}"
expect_code 201 "tambah konektor ical"
# tools via chat mock? pakai REST test + unit langsung lewat node import tidak bisa; uji tool lewat /chat mock tidak deterministik.
# Uji email/kalender lewat endpoint test + webhook connector:
req POST /connectors "{\"type\":\"webhook\",\"name\":\"HookUji\",\"url\":\"http://127.0.0.1:$ICAL_PORT/hook\",\"secret\":\"s3cret\"}"
expect_code 201 "tambah konektor webhook"
# tool email/kalender lewat chat mock (tool:nama {json})
chat_tool() { python3 -c 'import json,sys; print(json.dumps({"messages":[{"role":"user","content":sys.argv[1]}],"agentMode":True}))' "$1" >"$OUT.json"; curl -fsS -N -X POST "$BASE/chat" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d @"$OUT.json" >"$OUT.body"; }
chat_tool 'tool:email_list'
expect_grep 'Halo' "tool email_list IMAP"
chat_tool 'tool:email_read {"id":1}'
expect_grep 'Isi email uji' "tool email_read IMAP"
chat_tool 'tool:calendar_list {"limit":5}'
expect_grep 'Uji Kalender 12' "tool calendar_list iCal"
chat_tool 'tool:connector_list {}'
expect_grep 'GmailUji' "tool connector_list"
# email_send izin ask: set allow sementara untuk uji SMTP
req PUT /permissions '{"permissions":{"email_send":"allow"}}' >/dev/null || req POST /permissions '{"permissions":{"email_send":"allow"}}' >/dev/null || true
chat_tool 'tool:email_send {"to":"tujuan@example.com","subject":"Uji 12","body":"halo"}'
expect_grep 'Email terkirim' "tool email_send SMTP"
# push long-poll: mulai stream, lalu buat notifikasi, stream harus balas berisi item
curl -sS "$BASE/notifications/stream?since=2999-01-01&wait=1000" -H "Authorization: Bearer $TOKEN" >"$OUT.body"
expect_grep '"push":"longpoll"' "long-poll timeout balas"
SINCE_NOW="$(date -u +%Y-%m-%dT%H:%M:%S.000Z)"
( sleep 0.3; curl -sS -X POST "$BASE/notifications" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"title":"PushUji12","body":"halo"}' >/dev/null ) &
curl -sS "$BASE/notifications/stream?since=$SINCE_NOW&wait=5000" -H "Authorization: Bearer $TOKEN" >"$OUT.body"
expect_grep 'PushUji12' "long-poll bangun saat notifikasi baru"
kill $MAIL_PID 2>/dev/null || true
curl -fsS "$BASE/health" >"$OUT.body"
expect_grep '"version":"26.2"' "health version 26.2"
expect_grep '"instanceId":"inst-' "health instanceId 25.0"
expect_grep '"requireProvider":true' "health media requireProvider 25.0"
expect_grep '"email_send"' "health tools email_send"
expect_grep '"connectors-encrypted"' "capabilities konektor"
echo "== 21.0 tool anti-ngaco: prompt tetap + format model lemah =="
node prompt-test.mjs >"$OUT.body" 2>&1 || { cat "$OUT.body"; echo "GAGAL: prompt-test"; exit 1; }
cat "$OUT.body"
expect_grep 'HASIL TES PROMPT TETAP: 46 lulus, 0 gagal' "prompt tetap 46/46 (termasuk fallback, rem file, media jujur, anti-retry)"
curl -fsS "$BASE/health" >"$OUT.body"
expect_grep '"tool-loop-robust"' "capabilities tool anti-ngaco"
echo "== 23.0 media/widget/people/tracking/katalog/heartbeat/OTA/voice/push + 24.0 fallback/rem =="
curl -fsS "$BASE/health" >"$OUT.body"
expect_grep '"media_generate"' "health tools media_generate"
expect_grep '"subagent_spawn"' "health tools subagent_spawn"
expect_grep '"email_search"' "health tools email_search"
expect_grep '"media-generate"' "capabilities media-generate"
expect_grep '"media-video-provider"' "capabilities media-video-provider 24.1"
expect_grep '"connector-catalog"' "capabilities connector-catalog"
expect_grep '"ota-update"' "capabilities ota-update"
expect_grep '"skills":91' "health counts skills 91"
expect_grep '"fcmConfigured":false' "health fcmConfigured jujur false"
expect_grep '"file_search"' "health tools file_search 24.0"
expect_grep '"provider-fallback"' "capabilities provider-fallback 24.0"
expect_grep '"file-read-brake"' "capabilities file-read-brake 24.0"
expect_grep '"fallback":{"configured":false' "health fallback belum terkonfigurasi jujur"
chat_tool 'buat gambar kucing uji testsh'
expect_grep '"type":"media"' "chat event media gambar"
expect_grep 'mode lokal' "media gambar jujur mode lokal"
MEDIA_PATH="$(sed -n 's/.*"path":"\(media\/[^"]*\.png\)".*/\1/p' "$OUT.body" | head -n 1)"
[ -n "$MEDIA_PATH" ] && [ -f "$DATA_DIR/workspace/$MEDIA_PATH" ] && pass "file PNG media ada di workspace" || { echo "GAGAL file media $MEDIA_PATH"; exit 1; }
[ "$(head -c 4 "$DATA_DIR/workspace/$MEDIA_PATH" | od -An -tx1 | tr -d ' \n')" = "89504e47" ] && pass "PNG media magic bytes" || { echo "GAGAL magic PNG"; exit 1; }
curl -fsS "$BASE/api/files/download?path=$(python3 -c 'import urllib.parse,sys; print(urllib.parse.quote(sys.argv[1]))' "$MEDIA_PATH")" -H "Authorization: Bearer $TOKEN" -o "$OUT.media"
cmp -s "$OUT.media" "$DATA_DIR/workspace/$MEDIA_PATH" && pass "files/download byte media persis" || { echo "GAGAL download media"; exit 1; }
chat_tool 'tolong bikin video ombak uji testsh 8 detik rasio 9:16'
expect_grep 'TIDAK terkonfigurasi' "25 video tanpa provider error jujur"
expect_grep 'REQUIRE_MEDIA_PROVIDER' "25 error menyebut REQUIRE_MEDIA_PROVIDER"
if grep -q '"type":"media"' "$OUT.body"; then echo "GAGAL: event media GIF muncul tanpa provider"; exit 1; fi
pass "25 tidak ada event media GIF tanpa provider"
req GET '/api/media/jobs'
expect_grep '"status":"failed"' "25 job media gagal tercatat"
# Range download media PNG yang barusan dibuat
code="$(curl -sS -o "$OUT.range" -w '%{http_code}' "$BASE/api/files/download?path=$(python3 -c 'import urllib.parse,sys; print(urllib.parse.quote(sys.argv[1]))' "$MEDIA_PATH")" -H "Authorization: Bearer $TOKEN" -H 'Range: bytes=0-3')"
[ "$code" = "206" ] && [ "$(head -c 4 "$OUT.range" | od -An -tx1 | tr -d ' \n')" = "89504e47" ] && pass "25 files/download Range 206 byte persis" || { echo "GAGAL Range download code=$code"; exit 1; }
chat_tool 'buat widget checklist belanja: susu, telur'
expect_grep '"type":"widget"' "chat event widget"
chat_tool 'buat kartu link https://example.com Contoh'
expect_grep '"type":"card"' "chat event card"
req POST /api/people '{"name":"Budi Testsh","notes":"uji","relation":"teman"}'
expect_code 201 "POST people"
req GET /api/people
expect_grep 'Budi Testsh' "GET people"
req POST /api/groups '{"name":"Tim Testsh","members":["Budi Testsh"]}'
expect_code 201 "POST groups"
req GET /api/groups
expect_grep 'Tim Testsh' "GET groups"
req POST /api/tracking '{"title":"Paket Testsh","note":"cek"}'
expect_code 201 "POST tracking"
TRACK_ID="$(json_id)"
req PATCH "/api/tracking/$TRACK_ID" '{"status":"done","note":"sampai"}'
expect_grep '"status":"done"' "PATCH tracking done"
req GET '/api/tracking?status=done'
expect_grep 'Paket Testsh' "GET tracking filter done"
req POST /api/feed/prompt '{"prompt":"fokus uji testsh"}'
expect_grep 'fokus uji testsh' "POST feed/prompt"
req GET /api/feed/prompt
expect_grep 'fokus uji testsh' "GET feed/prompt"
req GET /api/connectors/catalog
expect_grep '"id":"telegram"' "katalog preset telegram"
expect_grep '"authUrl":null' "katalog OAuth null tanpa clientId"
req POST /api/heartbeat '{"checklist":["cek testsh satu","cek testsh dua"]}'
expect_grep 'cek testsh satu' "POST heartbeat checklist"
req GET /api/heartbeat
expect_grep 'cek testsh dua' "GET heartbeat checklist"
printf '{"versionCode":99,"versionName":"99.0","apkUrl":"/api/update/apk","notes":"uji"}' >"$DATA_DIR/update.json"
printf 'PK\003\004uji-apk' >"$DATA_DIR/update.apk"
req GET '/api/update/check?versionCode=26'
expect_grep '"updateAvailable":true' "update/check tersedia"
curl -fsS "$BASE/api/update/apk" -H "Authorization: Bearer $TOKEN" -o "$OUT.apk"
[ "$(head -c 2 "$OUT.apk")" = "PK" ] && pass "update/apk byte APK" || { echo "GAGAL update/apk"; exit 1; }
req GET '/api/update?versionCode=26'
expect_grep '"updateAvailable":true' "25 /api/update info OTA"
req GET '/api/update/update.json'
expect_grep '"versionName":"99.0"' "25 /api/update/update.json mentah"
req POST /api/voice/note '{"name":"suara uji","mime":"audio/mp4","durationSec":2,"dataBase64":"ZmFrZS1hdWRpbw=="}'
expect_code 201 "POST voice/note"
req GET /api/voice/notes
expect_grep 'voice/' "GET voice/notes"
req POST /api/voice/tts '{"text":"halo"}'
expect_code 501 "voice/tts tanpa key 501 jujur"
expect_grep 'android-tts' "voice/tts fallback Android"
req POST /api/push/register '{"token":"token-testsh","platform":"android"}'
expect_grep '"registered":true' "push/register terdaftar"
expect_grep '"fcmConfigured":false' "push/register fcm jujur false"
echo "SEMUA UJI 26.2 LULUS"
