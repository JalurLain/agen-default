# Agen Default

Agen AI pribadi yang bisa dimiliki dan dikendalikan sendiri oleh penggunanya:
aplikasi Android native + backend Node.js yang berjalan di server milik
pengguna sendiri. Tanpa PC — cukup HP dan server kecil.

## Isi repo

- `backend/` — mesin agen (Node.js, tanpa dependensi eksternal): chat
  streaming, native function calling, 69 tool (file, shell, browser Chrome
  asli via CDP + screenshot, memori, jadwal, tugas latar, suara), izin
  per-tool (allow/ask/deny), fallback antar-provider model.
- `src/`, `res/`, `AndroidManifest.xml` — aplikasi Android native
  (`id.agendefault.app`), tanpa WebView.
- `test/` — tes unit inti agen.
- `build-server.sh` — build APK di server Linux sendiri.

## Menjalankan backend

Butuh Node.js ≥ 22 (WebSocket bawaan untuk Chrome CDP).

```bash
cd backend
cp .env.example .env   # isi API key provider modelmu, chmod 600 .env
node server.mjs
```

Pairing token dibuat otomatis di `data/token.txt` (mode 600) dan dicetak
sekali saat start pertama. Masukkan URL backend + token itu di aplikasi
Android pada Pengaturan → Backend.

Browser asli: pasang Chromium di server (`apt install chromium` atau
setara), atau set `CHROME_BIN` di `.env`. Tanpa Chrome, tool browser
jatuh ke fetch HTML dan melabeli hasilnya dengan jujur.

URL stabil opsional: `backend/stable-url-worker.js` adalah Cloudflare
Worker proxy; backend mendaftarkan hostname tunnel terkininya sendiri
tiap restart memakai `REGISTER_SECRET` (lihat `.env.example`).

## Prinsip

- Agen pribadi pengguna: aturan dan data milik pengguna, berjalan di
  server pengguna.
- Kerja nyata dengan bukti: tool dipanggil untuk tugas, hasil diverifikasi,
  tidak mengarang.
- Izin jelas per tool; aksi keluar (email, webhook, hapus) minta
  persetujuan.
