# Agen Default Backend 6.0

Mesin agen untuk APK Agen Default. Server Node.js **nol dependensi** (hanya stdlib,
butuh Node ≥ 18 untuk global `fetch`). Jalan di server `server-agen-01` di
`/root/agen-default-backend`, port env `PORT` (default `8787`), bind `0.0.0.0`.
Akses publik HTTPS lewat Cloudflare Tunnel (`start-tunnel.sh`, lihat bawah) —
tidak perlu membuka port 8787 ke internet.

Model dipanggil via API OpenAI-compatible (default Vaaya). Bila `API_KEY` kosong,
fallback anonim berurutan: (1) LLM7 `gpt-oss:20b`, (2) Pollinations `openai-fast`.
Fallback anonim bisa gagal (kuota IP / model ditolak) — error upstream diteruskan
jujur sebagai event `error` berisi status + pesan, server tidak pura-pura menjawab.

Semua data persisten di `data/` (JSON ditulis atomic-ish: file sementara + rename):
`token.txt`, `memory.txt`, `workspace/`, `schedules.json`, `goals.json`,
`feed.json`, `ideas.json`, `permissions.json`, `avatar.*` + `avatar.json`,
`tunnel-url.txt`, `cloudflared.log`.

## API

Publik tanpa token: `GET /health`, `GET /avatar`, `GET /avatar.svg`.
Semua route lain wajib header `Authorization: Bearer <pairing token>`.

| Route | Keterangan |
|---|---|
| `GET /health` | `{ok, name, version:"6.0", model, providerConfigured, fallbacks, tools:[...], capabilities:[...], permissions:{...}, tunnelUrl, mock}` |
| `GET /avatar` / `GET /avatar.svg` | Avatar tersimpan (PNG/JPEG/SVG hasil upload) atau SVG bawaan |
| `POST /avatar` | Body `{contentType:"image/png\|image/jpeg\|image/svg+xml", dataBase64:"..."}` atau `{image:"data:image/png;base64,..."}`. Maks 2 MB, magic bytes diverifikasi |
| `DELETE /avatar` | Hapus avatar upload, kembali ke SVG bawaan |
| `POST /chat` | Body `{messages:[{role,content}], system?, agentMode:true}`. Balasan SSE `text/event-stream`, tiap event `data: {json}` dengan `type`: `token` `{text}`, `tool` `{name,detail}`, `tool_result` `{name,detail}`, `approval` `{id,title,detail}`, `done` `{model}`, `error` `{message}` |
| `POST /approve` | Body `{id, approved:bool}`. Menjawab event `approval` chat, **atau** menjalankan aksi REST tertunda (file write/delete policy `ask`) dan membalas `{ok, approved, executed, result}`. Timeout 120 detik = tolak/kedaluwarsa |
| `GET /permissions` | `{permissions:{tool:"allow\|ask\|deny"}, defaults:{...}}` |
| `PUT /permissions` | Body `{permissions:{shell:"deny",...}}` atau `{tool:"shell", policy:"deny"}`. Persisten di `data/permissions.json`, ditegakkan di tool loop chat dan file manager REST |
| `GET/POST /schedules` | Jadwal/reminder. POST `{title, dueAt (ISO), note?, repeat?: none\|daily\|weekly\|monthly}`. GET filter `?status=pending\|done\|cancelled`, `?overdue=1`, `?dueBefore=<ISO>` |
| `GET /schedules/due?withinMinutes=60` | Jadwal pending yang jatuh tempo dalam rentang itu (termasuk lewat) |
| `GET/PUT/PATCH/DELETE /schedules/:id`, `POST /schedules/:id/done` | CRUD per jadwal |
| `GET/POST /goals` | Goals/tracking. POST `{title, description?, kind?: goal\|tracking, progress?}`. GET filter `?status=`, `?kind=` |
| `GET/PUT/PATCH/DELETE /goals/:id` | CRUD per goal (status: active/paused/done/archived; progress 100 → done) |
| `POST /goals/:id/log` | Body `{text, progress?}` — tambah log progres |
| `POST /goals/:id/progress` | Body `{progress:0-100}` |
| `GET/POST /feed`, `GET/PUT/PATCH/DELETE /feed/:id` | Feed sederhana `{title, body?, source?, tags?[]}` (terbaru dulu) |
| `GET/POST /ideas`, `GET/PUT/PATCH/DELETE /ideas/:id` | Ide `{title, body?, status?: new\|accepted\|done\|archived}`; GET filter `?status=` |
| `GET /files?path=.` | Daftar isi `data/workspace` (`{name,path,type,size,modifiedAt}`) |
| `GET /files/content?path=nama.txt` | Baca file workspace (maks 1 MB). Traversal `../` ditolak 400 |
| `POST/PUT /files` | Tulis file `{path, content}` (maks 256 KB) mengikuti policy `file_write`: `allow` langsung, `ask` → `202 {approvalRequired:true, id}` lalu `POST /approve`, `deny` → 403 |
| `DELETE /files?path=nama.txt` / `POST /files/delete {path}` | Hapus file mengikuti policy `file_delete` (sama seperti write) |
| `GET /weather?city=Jakarta` atau `?lat=&lon=` | Cuaca Open-Meteo (tanpa API key): kondisi sekarang + prakiraan 3 hari |
| `GET /rss?url=...` / `POST /rss {url, limit?}` | Baca RSS/Atom: `{title, items:[{title,link,publishedAt,summary}]}` |
| `POST /browser/open {url}` | Buka halaman https: `{url, title, text, links:[{text,url}]}` (host privat ditolak) |

Tool server (maks 8 langkah, protokol blok ` ```tool {"name":...,"args":{...}} ``` `):
`datetime`, `memory_save`, `memory_search`,
`file_list`, `file_read`, `file_write`, `file_delete` (di `data/workspace`,
traversal ditolak), `shell` (blocklist `rm -rf /`, `mkfs`, `dd`, `shutdown`,
`curl|sh`, timeout 20 detik), `web_fetch`, `web_search` (DuckDuckGo),
`browser_open` (judul/teks/link), `weather` (Open-Meteo), `rss_fetch`,
`schedule_create`, `schedule_list`, `schedule_done`,
`goal_create`, `goal_update`, `goal_list`,
`feed_create`, `feed_list`, `idea_create`, `idea_list`.

Izin per-tool default: `shell`, `file_write`, `file_delete` = `ask`
(perlu persetujuan pengguna di aplikasi); sisanya `allow`. Ubah lewat
`PUT /permissions` — `deny` berarti tool tidak dijalankan sama sekali.

## Tunnel HTTPS publik (Cloudflare)

```bash
./start-tunnel.sh
```

- Mengunduh `cloudflared` resmi (rilis GitHub `cloudflare/cloudflared`, sesuai
  arsitektur) ke `bin/cloudflared` bila belum ada di PATH.
- **Quick tunnel** (default, tanpa akun): URL acak
  `https://<acak>.trycloudflare.com` → `http://127.0.0.1:8787`, ditulis ke
  `data/tunnel-url.txt` dan tampil juga di `GET /health` sebagai `tunnelUrl`.
  URL berubah setiap cloudflared restart — isi ulang alamat di APK bila berubah.
- **Named tunnel** (stabil, disarankan untuk pemakaian tetap): buat tunnel di
  dashboard Cloudflare Zero Trust > Networks > Tunnels, atur Public Hostname
  ke `http://127.0.0.1:8787`, isi `.env`:
  `CLOUDFLARE_TUNNEL_TOKEN=...` dan `CLOUDFLARE_TUNNEL_HOSTNAME=agen.domainmu.com`.
  Script menjalankan tunnel bernama itu; token tidak pernah dicetak.
  Alternatif config file lokal: lihat `cloudflared-config.example.yml`.
- Restart-safe: tidak menduplikasi tunnel yang sudah jalan; bila cloudflared
  mati, di-restart otomatis dengan backoff 5–60 detik dan URL diperbarui.
- Jaringan yang memblokir UDP/QUIC: `CLOUDFLARED_PROTOCOL=http2 ./start-tunnel.sh`.

Sebagai service: `agen-default-tunnel.service` (jalan sesudah backend).

## Deploy di server

```bash
# 1. Salin folder backend/ ke server (folder data/ dan bin/ dibuat runtime,
#    jangan ikut disalin)
scp -r backend root@<alamat-server>:/root/agen-default-backend

# 2. Di server: buat .env dan isi API_KEY Vaaya langsung di server.
#    JANGAN kirim API_KEY / token tunnel lewat chat.
cd /root/agen-default-backend
cp .env.example .env
chmod 600 .env
nano .env        # isi API_KEY=... (MODEL_BASE/MODEL boleh tetap default)

# 3. Jalankan manual untuk cek
node server.mjs
# Start pertama: pairing token dibuat di data/token.txt (mode 600)
# dan dicetak sekali di terminal. Catat untuk dimasukkan ke APK.
# Token yang sudah ada bisa dilihat lagi dengan: cat data/token.txt

# 4. Tunnel HTTPS publik (terminal lain / service)
./start-tunnel.sh
cat data/tunnel-url.txt   # alamat https untuk APK

# 5. Atau sebagai service (cek path node dulu: which node)
cp agen-default-backend.service agen-default-tunnel.service /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now agen-default-backend agen-default-tunnel
journalctl -u agen-default-backend -f   # lihat token saat start pertama
journalctl -u agen-default-tunnel -f    # lihat URL publik
```

## Cara APK terhubung

Di pengaturan APK Agen Default isi:

- **Alamat backend**: URL dari `data/tunnel-url.txt`
  (`https://<acak>.trycloudflare.com` atau hostname named tunnel).
  Tanpa tunnel: `http://<alamat-server>:8787` hanya bila port dibuka —
  tidak disarankan, token lewat tanpa enkripsi.
- **Pairing token**: isi `data/token.txt` di server (atau `PAIRING_TOKEN` di `.env`)

Cek dari HP/browser: buka `<alamat>/health` — harus balas JSON
`version:"6.0"` dan `providerConfigured:true` bila `API_KEY` sudah terisi.

> **Keamanan:** tunnel Cloudflare memberi HTTPS sah ke HP, tapi pairing token
> tetap kunci penuh ke `/chat` termasuk tool shell (tetap mengikuti policy
> izin + approval di APK). Jangan bagikan token/URL tunnel ke orang lain.
> Quick tunnel tanpa akun tidak punya jaminan uptime dari Cloudflare;
> untuk alamat tetap pakai named tunnel.

## Konfigurasi (.env)

| Env | Default | Keterangan |
|---|---|---|
| `PORT` | `8787` | Port listen, bind `0.0.0.0` (`HOST` bisa diubah) |
| `MODEL_BASE` | `https://vaaya.ai/api/llm/v1` | Base URL OpenAI-compatible; endpoint = `MODEL_BASE + /chat/completions` |
| `MODEL` | `vaaya/free` | Nama model provider utama |
| `API_KEY` | *(kosong)* | Kosong = fallback anonim LLM7 → Pollinations |
| `PAIRING_TOKEN` | *(kosong)* | Kosong = otomatis di `data/token.txt` (mode 600, dicetak sekali saat dibuat) |
| `MOCK_MODEL` | `0` | `1` = model palsu untuk uji lokal saja; `/health` berlabel `mock:true`. **Jangan aktifkan di produksi** |
| `DATA_DIR` | `./data` | Lokasi token, memori, workspace, JSON komponen, tunnel-url |
| `CLOUDFLARE_TUNNEL_TOKEN` | *(kosong)* | Kosong = quick tunnel; isi = named tunnel (start-tunnel.sh) |
| `CLOUDFLARE_TUNNEL_HOSTNAME` | *(kosong)* | Hostname publik named tunnel untuk `data/tunnel-url.txt` |
| `CLOUDFLARED_BIN` | *(otomatis)* | Path cloudflared; bila belum ada file-nya, diunduh ke path itu |
| `CLOUDFLARED_PROTOCOL` | *(default cloudflared)* | `http2` untuk jaringan yang memblokir UDP/QUIC |

Loader `.env` bawaan membaca `.env` di samping `server.mjs` dan tidak menimpa
env asli dari shell/systemd. `start-tunnel.sh` membaca key tunnel dari `.env` yang sama.

## Uji

Uji semua komponen tanpa API key (mock + konektor nyata Open-Meteo/RSS/browser,
data sementara, server mati sendiri). Bagian jaringan butuh internet;
`TEST_NETWORK=0 bash test.sh` untuk melewatinya (dilaporkan sebagai SKIP/WARN,
bukan lulus diam-diam):

```bash
bash test.sh
```

Mock: pesan biasa memicu tool `datetime`; pesan mengandung kata `shell`/`approval`
memicu tool `shell`; pesan `tool:<nama> {json}` memicu tool apa pun
(mis. `tool:schedule_create {"title":"...","dueAt":"..."}`) sehingga policy
izin dan tool baru bisa diuji.

Uji tunnel nyata (butuh egress internet langsung ke Cloudflare):

```bash
PORT=18788 node server.mjs &
PORT=18788 ./start-tunnel.sh &
sleep 10; cat data/tunnel-url.txt
curl -s "$(cat data/tunnel-url.txt)/health"
```

## 6.0 — stabil, pairing sekali, notifikasi

- Jalankan `./run.sh` (watchdog backend+tunnel, restart otomatis).
  Alternatif systemd: unit backend sudah memakai run.sh; unit tunnel
  terpisah aman (start-tunnel.sh menolak duplikasi).
- Pairing APK sekali: `./print-pairing.sh` -> ketuk/tempel link
  `agen-default://pair?...` di APK. Jangan bagikan link ini.
- Model: isi API key dari APK Pengaturan (POST /config/model, probe
  otomatis) atau manual di .env. Fallback anonim tidak andal.
- Notifikasi: heartbeat 60 dtk membuat notifikasi jadwal jatuh tempo
  (dedupe); APK polling 15 menit GET /notifications?since=...
  POST /notifications untuk item manual, POST /notifications/:id/ack.
- Tunnel persisten: named tunnel via CLOUDFLARE_TUNNEL_TOKEN +
  CLOUDFLARE_TUNNEL_HOSTNAME di .env (hostname tetap).

## 25.0 — media jujur, keepalive, OTA, Range

- Video WAJIB provider: `REQUIRE_MEDIA_PROVIDER` default ON. Provider
  (`MEDIA_API_BASE`+`MEDIA_API_KEY`) tidak terkonfigurasi = error jelas,
  BUKAN GIF prosedural. GIF hanya bila `ALLOW_PROCEDURAL_VIDEO=1`
  eksplisit, berlabel besar "GIF PROSEDURAL LOKAL — BUKAN AI".
  Gambar prosedural tetap berlabel; model gambar Agnes resmi
  `MEDIA_IMAGE_MODEL=agnes-image-2.5-flash` (dokumentasi
  agnes-ai.com/en/docs/agnes-image-25-flash; `response_format` di
  `extra_body`, size tier `1K` + `ratio`).
- SSE `/chat`: event `progress` (termasuk ping keepalive tiap
  `SSE_KEEPALIVE_MS`, default 12000) selama tool/model lama, berisi
  status antrean/poll provider + detik berlalu.
- Job media persisten `data/media-jobs.json`; status
  `GET /api/media/jobs` dan `GET /api/media/jobs/:id` (alias
  `/api/media/status`). Chat putus di tengah: job tetap selesai,
  notifikasi long-poll `media-done`/`media-failed` dibuat.
- Router video longgar: `tolong/bikin/buatin/generate/buat(kan)
  (sebuah) video ...`, multi-baris, parse durasi `X detik` dan rasio
  `9:16/16:9/1:1` (+vertikal/landscape/kotak), anti-hijack obrolan.
- Sesudah `media_generate` error provider, tool loop TIDAK submit ulang.
- `/health` + `/auth/check`: `instanceId`, `startedAt`,
  `media{configured,provider,videoModel,imageModel,requireProvider,...}`
  (tanpa key) — bedakan backend lama yang masih melayani.
- OTA: `GET /api/update`, `/api/update/check`,
  `/api/update/update.json`, `/api/update/apk` menyajikan
  `data/update.json`+`data/update.apk`. Rilis saat deploy:
  `./release-ota.sh <AgenDefault-25.0.apk> 29 25.0 "catatan"`.
- Download `/api/files/download` dan `/api/update/apk` mendukung
  `Range` (206/416, `Accept-Ranges: bytes`) untuk putar MP4 inline.
