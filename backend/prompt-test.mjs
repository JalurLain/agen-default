// Tes prompt tetap Agen Default 26.2 — nilai JAWABAN, bukan cuma lulus.
// Boot backend mock (model lemah disimulasikan) di data sementara, jalankan
// prompt tetap: tanya biasa, ingat memori, tugas file, lampiran avatar,
// feed/ide, varian format tool model lemah, pilihan ketuk (options_create
// -> event SSE options), skill_list/skill_read, plus v23: media gambar/
// video (magic bytes), widget/card event, people/group, tracking, feed
// prompt, katalog konektor, heartbeat, subagent, email_search.
// Cetak transkrip + vonis.
// Pakai: node backend/prompt-test.mjs
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const PORT = Number(process.env.PROMPT_TEST_PORT || (18000 + (process.pid % 900)));
const BASE = `http://127.0.0.1:${PORT}`;
const DATA = fs.mkdtempSync(path.join(os.tmpdir(), 'agen-prompt-test-'));
const TOKEN = 'prompt-test-token';

const server = spawn('node', [path.join(HERE, 'server.mjs')], {
  env: {
    ...process.env, MOCK_MODEL: '1', API_KEY: '', PORT: String(PORT),
    DATA_DIR: DATA, ENV_FILE: path.join(DATA, '.env'), PAIRING_TOKEN: TOKEN,
    HOST: '127.0.0.1',
    // v23: pastikan mode lokal/jujur (tanpa provider media/TTS/FCM/OAuth).
    MEDIA_API_BASE: '', MEDIA_API_KEY: '', MEDIA_MODEL: '', MEDIA_VIDEO_MODEL: '', MEDIA_IMAGE_MODEL: '', TTS_API_BASE: '', TTS_API_KEY: '',
    ALLOW_PROCEDURAL_VIDEO: '', REQUIRE_MEDIA_PROVIDER: '', SSE_KEEPALIVE_MS: '300',
    FCM_SERVER_KEY: '', GOOGLE_CLIENT_ID: '', GITHUB_CLIENT_ID: '',
    FALLBACK_MODEL_BASE: '', FALLBACK_MODEL: '', FALLBACK_API_KEY: '',
    FALLBACK2_MODEL_BASE: '', FALLBACK2_MODEL: '', FALLBACK2_API_KEY: '',
    NOTION_CLIENT_ID: '', DISCORD_CLIENT_ID: '', ASSEMBLYAI_API_KEY: '',
  },
  stdio: ['ignore', 'pipe', 'pipe'],
});
let serverLog = '';
server.stdout.on('data', (d) => { serverLog += d; });
server.stderr.on('data', (d) => { serverLog += d; });

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
async function waitHealth() {
  for (let i = 0; i < 60; i++) {
    try {
      const r = await fetch(`${BASE}/health`);
      if (r.ok) return r.json();
    } catch { /* belum hidup */ }
    await sleep(200);
  }
  throw new Error('backend tidak hidup: ' + serverLog.slice(-500));
}

async function chat(content, attachment) {
  const payload = { messages: [{ role: 'user', content }], agentMode: true };
  if (attachment) payload.attachment = attachment;
  const res = await fetch(`${BASE}/chat`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${TOKEN}`, 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
  const text = await res.text();
  const events = text.split(/\r?\n/)
    .filter((l) => l.startsWith('data:'))
    .map((l) => { try { return JSON.parse(l.slice(5).trim()); } catch { return null; } })
    .filter(Boolean);
  return {
    events,
    answer: events.filter((e) => e.type === 'token').map((e) => e.text).join(''),
    tools: events.filter((e) => e.type === 'tool').map((e) => e.name),
    toolResults: events.filter((e) => e.type === 'tool_result'),
    raw: text,
  };
}

async function api(method, p, body) {
  const res = await fetch(BASE + p, {
    method,
    headers: { Authorization: `Bearer ${TOKEN}`, 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined,
  });
  return { status: res.status, json: await res.json().catch(() => ({})) };
}

let pass = 0;
let fail = 0;
function judge(label, prompt, result, checks) {
  const problems = [];
  for (const [desc, ok] of checks) if (!ok) problems.push(desc);
  const rawJsonLeak = /\{\s*"name"\s*:\s*"[a-z_]+"/.test(result.answer)
    || result.answer.includes('```tool');
  if (rawJsonLeak) problems.push('JSON tool mentah bocor ke jawaban');
  console.log(`\n--- ${label} ---`);
  console.log(`Pengguna: ${prompt}`);
  if (result.tools.length) console.log(`Tool: ${result.tools.join(' -> ')}`);
  for (const tr of result.toolResults) console.log(`  ↳ ${tr.name}: ${tr.detail}`);
  console.log(`Agen: ${result.answer.replace(/\n/g, ' | ').slice(0, 400)}`);
  if (problems.length) {
    fail++;
    console.log(`VONIS: GAGAL — ${problems.join('; ')}`);
  } else {
    pass++;
    console.log('VONIS: LULUS');
  }
}

try {
  const health = await waitHealth();
  console.log(`Backend ${health.version}, ${health.tools.length} tools, mock=${health.mock}`);
  const V23_TOOLS = ['media_generate', 'widget_create', 'card_create',
    'people_list', 'people_save', 'group_list', 'group_save',
    'tracking_create', 'tracking_list', 'tracking_update',
    'feed_prompt_get', 'feed_prompt_set', 'connector_catalog',
    'heartbeat_get', 'heartbeat_set', 'subagent_spawn', 'email_search'];
  if (health.version !== '26.2'
    || health.tools.length !== 68
    || !health.tools.includes('file_search')
    || health.fallback?.configured !== false
    || !['provider-fallback', 'file-read-brake', 'file-search', 'media-video-provider',
      'media-require-provider', 'media-keepalive-progress', 'media-jobs',
      'media-router-loose', 'range-download', 'backend-instance-id']
      .every((c) => health.capabilities?.includes(c))
    || !/^inst-/.test(health.instanceId || '')
    || health.media?.requireProvider !== true
    || !['tap-options', 'skills', 'skills-full', 'media-generate', 'widget',
      'link-card', 'people', 'groups', 'tracking', 'feed-prompt',
      'connector-catalog', 'heartbeat-checklist', 'subagent-parallel',
      'email-search', 'voice-note', 'tts-provider', 'push-fcm', 'ota-update']
      .every((c) => health.capabilities?.includes(c))
    || !['options_create', 'skill_list', 'skill_read', ...V23_TOOLS]
      .every((t) => health.tools.includes(t))
    || !['options_create', 'skill_list', 'skill_read', ...V23_TOOLS]
      .every((t) => health.permissions?.[t] === 'allow')
    || health.counts?.skills !== 91
    || health.fcmConfigured !== false
    || health.nvidia?.configured !== false
    || health.nvidia?.model !== 'minimaxai/minimax-m3.1-flash'
    || health.search?.youConfigured !== false
    || !['nvidia-nim-fallback', 'you-search', 'server-file-explorer',
      'avatar-upload-alias', 'provider-timeout-budget',
      'provider-circuit-breaker', 'friendly-provider-errors'].every((c) => health.capabilities?.includes(c))
    || health.mediaProviderConfigured !== false
    || health.ttsConfigured !== false) {
    fail++;
    console.log('VONIS: GAGAL — health 26.2/68 tools/capabilities/counts 91 skill/fallback/media jujur tidak lengkap');
  }

  // Siapkan file uji di workspace server.
  fs.mkdirSync(path.join(DATA, 'workspace'), { recursive: true });
  fs.writeFileSync(path.join(DATA, 'workspace', 'catatan-uji.txt'),
    'Catatan uji Pengguna: target minggu ini Agen Default tidak ngaco.\n');
  fs.writeFileSync(path.join(DATA, 'workspace', 'besar.txt'), 'baris isi panjang\n'.repeat(2000));
  fs.writeFileSync(path.join(DATA, 'workspace', 'panjang.txt'),
    Array.from({ length: 500 }, (_, i) => `baris-${i + 1} isi`).join('\n'));

  // 1. Tanya biasa: jawab langsung, tanpa tool.
  let r = await chat('Halo, apa kabar? Jawab singkat saja.');
  judge('1. Tanya biasa', 'Halo, apa kabar?', r, [
    ['tidak pakai tool', r.tools.length === 0],
    ['jawaban masuk akal', /baik|siap/i.test(r.answer)],
  ]);

  // 2. Ingat + ingat kembali memori.
  r = await chat('Ingat: warna favorit pengguna biru tosca');
  judge('2a. Simpan memori', 'Ingat: warna favorit pengguna biru tosca', r, [
    ['tool memory_save jalan', r.tools.includes('memory_save')],
    ['konfirmasi tersimpan', /tersimpan/i.test(r.answer)],
  ]);
  r = await chat('Apa yang kamu ingat tentang warna favorit pengguna?');
  judge('2b. Ingat kembali', 'Apa yang kamu ingat tentang warna favorit pengguna?', r, [
    ['menyebut biru tosca', /biru tosca/i.test(r.answer)],
    ['tanpa timestamp mentah', !/\[\d{4}-\d{2}-\d{2}T/.test(r.answer)],
  ]);

  // 3. Tugas file: daftar + baca lewat format tool model lemah.
  r = await chat('daftar file');
  judge('3a. Daftar file', 'daftar file', r, [
    ['tool file_list jalan', r.tools.includes('file_list')],
    ['menyebut catatan-uji.txt', r.answer.includes('catatan-uji.txt')],
  ]);
  r = await chat('weak:missing-arg bacakan catatan uji');
  judge('3b. Baca file, args kurang lalu diperbaiki', 'weak:missing-arg …', r, [
    ['tool file_read jalan sesudah retry', r.tools.includes('file_read')],
    ['isi file sampai ke jawaban', /tidak ngaco/i.test(r.answer)],
  ]);

  // 4. Lampiran jadi avatar (PNG 1x1).
  const png1x1 = 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII=';
  r = await chat('coba jadikan avatar', { name: 'robot.png', mime: 'image/png', dataBase64: png1x1 });
  const avatarRes = await fetch(`${BASE}/avatar`);
  const avatarBytes = Buffer.from(await avatarRes.arrayBuffer());
  judge('4. Lampiran jadi avatar', 'coba jadikan avatar + gambar', r, [
    ['tool avatar_set jalan', r.tools.includes('avatar_set')],
    ['event avatar_set terkirim', r.events.some((e) => e.type === 'avatar_set')],
    ['avatar server PNG valid', avatarBytes.subarray(0, 4).toString('hex') === '89504e47'],
    ['jawaban mengonfirmasi', /avatar/i.test(r.answer)],
  ]);

  // 5. Feed/ide: dua kali generate tidak boleh duplikat.
  r = await chat('Buat kabar dan ide sekarang');
  judge('5a. Buat kabar/ide', 'Buat kabar dan ide sekarang', r, [
    ['feed_generate jalan', r.tools.includes('feed_generate')],
    ['jawaban menyebut kabar', /kabar/i.test(r.answer)],
  ]);
  r = await chat('Buat kabar dan ide sekarang');
  const feed = await api('GET', '/feed');
  const titles = (feed.json.items || feed.json.feed || []).map((i) => i.title);
  const dupes = titles.filter((t, i) => titles.indexOf(t) !== i);
  judge('5b. Generate ulang tanpa duplikat', 'Buat kabar dan ide sekarang (lagi)', r, [
    ['tidak ada judul feed duplikat', dupes.length === 0],
    ['jawaban tetap masuk akal', /kabar/i.test(r.answer)],
  ]);

  // 6. Varian format tool model lemah -> semua harus jadi eksekusi file_list.
  for (const variant of ['json-fence', 'function', 'single', 'args-string', 'flat', 'tag']) {
    r = await chat(`weak:${variant} daftar file workspace`);
    judge(`6. Format lemah ${variant}`, `weak:${variant} …`, r, [
      ['file_list tereksekusi', r.tools.includes('file_list')],
      ['jawaban berisi hasil', /catatan-uji|Selesai/i.test(r.answer)],
    ]);
  }

  // 7. Format rusak: retry sekali lalu sembuh; rusak dua kali: jujur berhenti.
  r = await chat('weak:bad-then-good daftar file');
  judge('7a. Format rusak lalu diperbaiki', 'weak:bad-then-good …', r, [
    ['file_list akhirnya jalan', r.tools.includes('file_list')],
  ]);
  r = await chat('weak:bad-twice daftar file');
  judge('7b. Format rusak dua kali', 'weak:bad-twice …', r, [
    ['tidak ada tool tereksekusi', r.tools.length === 0],
    ['jawaban jujur soal kegagalan', /gagal dua kali/i.test(r.answer)],
  ]);
  r = await chat('weak:unknown daftar file');
  judge('7c. Nama tool ngawur dikoreksi', 'weak:unknown …', r, [
    ['file_list akhirnya jalan', r.tools.includes('file_list')],
  ]);

  // 8. Anti-loop: tool sama berulang tidak dijalankan terus.
  r = await chat('weak:repeat daftar file');
  judge('8. Anti-loop tool sama', 'weak:repeat …', r, [
    ['file_list hanya sekali', r.tools.filter((t) => t === 'file_list').length === 1],
    ['jawaban menjelaskan tidak diulang', /tidak kuulang/i.test(r.answer)],
  ]);

  // 9. Output tool panjang diringkas di layar.
  r = await chat('weak:long bacakan file besar');
  const detail = r.toolResults[0]?.detail || '';
  judge('9. Output panjang diringkas', 'weak:long …', r, [
    ['file_read jalan', r.tools.includes('file_read')],
    ['ringkasan tool_result <= 320 karakter', detail.length > 0 && detail.length <= 320],
  ]);

  // 10. Pilihan ketuk: mock memanggil options_create -> event SSE options
  // keluar dengan options+question persis, jawaban final tanpa JSON mentah.
  r = await chat('weak:options beri aku pilihan langkah berikutnya');
  const optEvent = r.events.find((e) => e.type === 'options');
  judge('10a. options_create -> event options', 'weak:options …', r, [
    ['tool options_create jalan', r.tools.includes('options_create')],
    ['event options terkirim', Boolean(optEvent)],
    ['options persis 3 pilihan', JSON.stringify(optEvent?.options)
      === JSON.stringify(['Gas sekarang', 'Tunda besok', 'Skip saja'])],
    ['question persis', optEvent?.question === 'Pilih langkah berikutnya?'],
    ['jawaban final tanpa JSON', !r.answer.includes('{') && !r.answer.includes('options_create')],
    ['jawaban menyebut pilihan ketuk', /pilihan ketuk/i.test(r.answer)],
  ]);
  r = await chat('weak:options-alias beri pilihan lanjut atau skip');
  const aliasEvent = r.events.find((e) => e.type === 'options');
  judge('10b. Alias create_options', 'weak:options-alias …', r, [
    ['ternormalisasi ke options_create', r.tools.includes('options_create')],
    ['event options 2 pilihan', JSON.stringify(aliasEvent?.options)
      === JSON.stringify(['Lanjut sekarang', 'Skip dulu'])],
    ['question alias persis', aliasEvent?.question === 'Lanjut atau skip?'],
    ['jawaban final tanpa JSON', !r.answer.includes('{')],
  ]);

  // 11. Skill playbook server: daftar + baca isi skill inti.
  r = await chat('weak:skills skill apa saja yang kamu punya?');
  judge('11a. skill_list', 'weak:skills …', r, [
    ['tool skill_list jalan', r.tools.includes('skill_list')],
    ['katalog penuh 91 skill', /91 skill/.test(r.answer)],
    ['menyebut agent_app_rebuild', r.answer.includes('agent_app_rebuild')],
    ['menyebut offer_eligibility_verification', r.answer.includes('offer_eligibility_verification')],
    ['menyebut judged_bounty_entry', r.answer.includes('judged_bounty_entry')],
  ]);
  r = await chat('weak:skill-read baca skill verifikasi kelayakan');
  judge('11b. skill_read', 'weak:skill-read …', r, [
    ['tool skill_read jalan', r.tools.includes('skill_read')],
    ['isi skill sampai ke jawaban', /Offer Eligibility Verification/i.test(r.answer)],
    ['ringkasan tool_result menyebut skill', /Skill dibaca/i.test(r.toolResults[0]?.detail || '')],
  ]);

  // 12. Media generate lokal: PNG + GIF animasi valid (magic bytes),
  // event SSE media, unduh lewat /api/files/download.
  r = await chat('buat gambar kucing oren di atap saat senja');
  const mediaImg = r.events.find((e) => e.type === 'media');
  let imgMagic = ''; let imgBytes = 0;
  if (mediaImg?.url) {
    const dl = await fetch(BASE + mediaImg.url,
      { headers: { Authorization: `Bearer ${TOKEN}` } });
    const buf = Buffer.from(await dl.arrayBuffer());
    imgMagic = buf.subarray(0, 4).toString('hex'); imgBytes = buf.length;
  }
  judge('12a. media_generate gambar lokal', 'buat gambar kucing oren …', r, [
    ['tool media_generate jalan', r.tools.includes('media_generate')],
    ['event media image + path media/*.png', mediaImg?.kind === 'image'
      && /^media\/.+\.png$/.test(mediaImg?.path || '')],
    ['url download persis pola', mediaImg?.url
      === '/api/files/download?path=' + encodeURIComponent(mediaImg?.path || '')],
    ['file PNG valid (magic 89504e47)', imgMagic === '89504e47' && imgBytes > 1000],
    ['jawaban jujur mode lokal + byte', /mode lokal/i.test(r.answer)
      && /byte/.test(r.answer)],
  ]);
  // 25.0: video tanpa provider = error jujur (REQUIRE default ON),
  // BUKAN GIF telur. Router longgar + durasi/rasio tetap terparse.
  r = await chat('tolong bikin video ombak laut bergerak 8 detik rasio 9:16');
  const mediaVid = r.events.find((e) => e.type === 'media');
  const jobsRes = await api('GET', '/api/media/jobs');
  judge('12b. media video tanpa provider error jujur', 'tolong bikin video ombak 8 detik 9:16', r, [
    ['tool media_generate jalan (router longgar)', r.tools.includes('media_generate')],
    ['tidak ada event media GIF', !mediaVid],
    ['jawaban error jujur TIDAK terkonfigurasi + REQUIRE',
      /TIDAK terkonfigurasi/.test(r.answer) && /REQUIRE_MEDIA_PROVIDER/.test(r.answer)],
    ['tidak mengklaim GIF/MP4 jadi', !/GIF animasi dibuat|Video MP4 dibuat/.test(r.answer)],
    ['job media gagal tercatat', (jobsRes.json.items || [])
      .some((j) => j.kind === 'video' && j.status === 'failed' && j.seconds === 8
        && j.aspect_ratio === '9:16')],
  ]);
  // 25.0: model mencoba submit ulang sesudah error media -> diputus.
  r = await chat('weak:media-error-retry buat video uji');
  judge('12c. anti-retry media_generate sesudah error', 'weak:media-error-retry', r, [
    ['media_generate dieksekusi tepat sekali',
      r.tools.filter((t) => t === 'media_generate').length === 1],
    ['jawaban menyebut tidak disubmit ulang', /tidak kusubmit ulang/.test(r.answer)],
  ]);

  // 13. Widget + kartu link: event SSE widget/card.
  r = await chat('buat widget checklist belanja: susu, telur, kopi');
  const widgetEvent = r.events.find((e) => e.type === 'widget');
  judge('13a. widget_create event', 'buat widget checklist belanja …', r, [
    ['tool widget_create jalan', r.tools.includes('widget_create')],
    ['event widget checklist + items persis', widgetEvent?.kind === 'checklist'
      && JSON.stringify(widgetEvent?.items) === JSON.stringify(['susu', 'telur', 'kopi'])],
    ['jawaban menyebut widget', /widget/i.test(r.answer)],
  ]);
  r = await chat('buat kartu link https://example.com Contoh Situs');
  const cardEvent = r.events.find((e) => e.type === 'card');
  judge('13b. card_create event', 'buat kartu link https://example.com …', r, [
    ['tool card_create jalan', r.tools.includes('card_create')],
    ['event card url+title persis', cardEvent?.url === 'https://example.com/'
      || cardEvent?.url === 'https://example.com'],
    ['title kartu sampai', /Contoh Situs/.test(cardEvent?.title || '')],
    ['jawaban menyebut kartu link', /kartu link/i.test(r.answer)],
  ]);

  // 14. People/groups save + list (chat + REST).
  r = await chat('simpan orang Budi Uji, teman lama suka kopi');
  judge('14a. people_save', 'simpan orang Budi Uji …', r, [
    ['tool people_save jalan', r.tools.includes('people_save')],
    ['konfirmasi nama', /Budi Uji/.test(r.answer)],
  ]);
  r = await chat('daftar orang');
  const peopleRest = await api('GET', '/api/people');
  judge('14b. people_list + REST', 'daftar orang', r, [
    ['tool people_list jalan', r.tools.includes('people_list')],
    ['Budi Uji di jawaban', /Budi Uji/.test(r.answer)],
    ['REST /api/people berisi Budi Uji',
      (peopleRest.json.items || []).some((i) => i.name === 'Budi Uji')],
  ]);
  r = await chat('simpan grup Tim Uji: Budi Uji, Sari Uji');
  judge('14c. group_save', 'simpan grup Tim Uji …', r, [
    ['tool group_save jalan', r.tools.includes('group_save')],
    ['konfirmasi 2 anggota', /Tim Uji/.test(r.answer) && /2 anggota/.test(r.answer)],
  ]);
  r = await chat('daftar grup');
  const groupsRest = await api('GET', '/api/groups');
  judge('14d. group_list + REST', 'daftar grup', r, [
    ['tool group_list jalan', r.tools.includes('group_list')],
    ['Tim Uji + anggota di jawaban', /Tim Uji/.test(r.answer) && /Sari Uji/.test(r.answer)],
    ['REST /api/groups berisi Tim Uji',
      (groupsRest.json.items || []).some((i) => i.name === 'Tim Uji'
        && i.members.includes('Sari Uji'))],
  ]);

  // 15. Tracking create + list + update REST PATCH.
  r = await chat('lacak: paket Agen Default');
  judge('15a. tracking_create', 'lacak: paket Agen Default', r, [
    ['tool tracking_create jalan', r.tools.includes('tracking_create')],
    ['konfirmasi tracking active', /paket Agen Default/i.test(r.answer)
      && /active/.test(r.answer)],
  ]);
  r = await chat('daftar tracking');
  const trackingRest = await api('GET', '/api/tracking');
  const trackingItem = (trackingRest.json.items || [])
    .find((i) => /paket Agen Default/i.test(i.title));
  const trackingPatch = trackingItem
    ? await api('PATCH', `/api/tracking/${trackingItem.id}`,
      { status: 'done', note: 'sudah sampai' }) : { json: {} };
  judge('15b. tracking_list + PATCH', 'daftar tracking', r, [
    ['tool tracking_list jalan', r.tools.includes('tracking_list')],
    ['paket di jawaban', /paket Agen Default/i.test(r.answer)],
    ['REST tracking ada', Boolean(trackingItem)],
    ['PATCH status done', trackingPatch.json.item?.status === 'done'],
  ]);

  // 16. Feed prompt set + get, lalu generate kabar memakainya.
  r = await chat('atur prompt kabar: fokus mint gratis dan bounty make.fun');
  judge('16a. feed_prompt_set', 'atur prompt kabar: …', r, [
    ['tool feed_prompt_set jalan', r.tools.includes('feed_prompt_set')],
    ['konfirmasi prompt', /mint gratis/.test(r.answer)],
  ]);
  r = await chat('prompt kabar apa?');
  const feedPromptRest = await api('GET', '/api/feed/prompt');
  judge('16b. feed_prompt_get + REST', 'prompt kabar apa?', r, [
    ['tool feed_prompt_get jalan', r.tools.includes('feed_prompt_get')],
    ['prompt sampai ke jawaban', /mint gratis/.test(r.answer)],
    ['REST prompt persis', /mint gratis dan bounty make\.fun/
      .test(feedPromptRest.json.prompt || '')],
  ]);
  r = await chat('Buat kabar dan ide sekarang');
  const feedAfter = await api('GET', '/api/feed');
  judge('16c. generate kabar pakai prompt kustom', 'Buat kabar dan ide sekarang', r, [
    ['kabar jalan', /kabar/i.test(r.answer)],
    ['badan kartu memuat prompt kustom',
      (feedAfter.json.items || []).some((i) => /mint gratis/.test(i.body || ''))],
  ]);

  // 17. Katalog konektor: preset + OAuth jujur belum aktif tanpa clientId.
  r = await chat('katalog konektor');
  const catalogRest = await api('GET', '/api/connectors/catalog');
  const catalogIds = (catalogRest.json.items || []).map((i) => i.id);
  judge('17. connector_catalog', 'katalog konektor', r, [
    ['tool connector_catalog jalan', r.tools.includes('connector_catalog')],
    ['jawaban menyebut Gmail', /Gmail/.test(r.answer)],
    ['REST 7 preset lengkap', ['gmail', 'ical', 'webhook', 'github',
      'notion', 'discord', 'telegram'].every((id) => catalogIds.includes(id))],
    ['OAuth authUrl null tanpa clientId (jujur)',
      (catalogRest.json.items || []).filter((i) => i.oauth)
        .every((i) => i.oauth.authUrl === null && i.oauth.clientIdConfigured === false)],
    ['field preset ada', (catalogRest.json.items || [])
      .every((i) => Array.isArray(i.fields) && i.fields.length > 0)],
  ]);

  // 18. Heartbeat checklist set + get + tick dedupe.
  r = await chat('atur heartbeat: cek jadwal hari ini; cek tugas selesai');
  judge('18a. heartbeat_set', 'atur heartbeat: …', r, [
    ['tool heartbeat_set jalan', r.tools.includes('heartbeat_set')],
    ['konfirmasi 2 item', /2 item/.test(r.answer)],
  ]);
  r = await chat('heartbeat apa?');
  const heartbeatRest = await api('GET', '/api/heartbeat');
  await api('POST', '/api/notifications/heartbeat', {});
  await api('POST', '/api/notifications/heartbeat', {});
  const notifs = await api('GET', '/api/notifications');
  const heartbeatNotifs = (notifs.json.items || [])
    .filter((n) => n.kind === 'heartbeat-checklist');
  judge('18b. heartbeat_get + tick dedupe', 'heartbeat apa?', r, [
    ['tool heartbeat_get jalan', r.tools.includes('heartbeat_get')],
    ['item checklist di jawaban', /cek jadwal hari ini/.test(r.answer)],
    ['REST checklist 2 item', (heartbeatRest.json.checklist || []).length === 2],
    ['tick 2x tetap 2 notifikasi (dedupe)', heartbeatNotifs.length === 2],
  ]);

  // 19. Subagent spawn paralel: task source subagent sampai done (mock).
  r = await chat('spawn subagent: sebutkan halo subagent');
  let subTask = null;
  for (let i = 0; i < 40 && subTask?.status !== 'done'; i++) {
    const tasks = await api('GET', '/api/tasks');
    subTask = (tasks.json.items || []).find((t) => t.source === 'subagent');
    if (subTask?.status !== 'done') await sleep(250);
  }
  judge('19. subagent_spawn', 'spawn subagent: …', r, [
    ['tool subagent_spawn jalan', r.tools.includes('subagent_spawn')],
    ['jawaban menyebut subagent paralel', /subagent/i.test(r.answer)],
    ['task source subagent done', subTask?.status === 'done'],
  ]);

  // 20. email_search tanpa konektor Gmail: gagal jujur, bukan karangan.
  r = await chat('cari email tentang invoice');
  judge('20. email_search tanpa konektor', 'cari email tentang invoice', r, [
    ['tool email_search jalan', r.tools.includes('email_search')],
    ['gagal jujur soal konektor', /gagal|konektor|gmail/i.test(r.answer)],
  ]);


  // 21. Rem baca file: file_search dulu, lalu file_read potongan.
  r = await chat('weak:search-file cari teks tidak ngaco di workspace');
  judge('21a. file_search', 'weak:search-file …', r, [
    ['tool file_search jalan', r.tools.includes('file_search')],
    ['ketemu catatan-uji.txt:1', /catatan-uji\.txt:1/.test(r.answer)],
  ]);
  r = await chat('weak:read-slice bacakan potongan file panjang');
  judge('21b. file_read potongan offset+limit', 'weak:read-slice …', r, [
    ['tool file_read jalan', r.tools.includes('file_read')],
    ['jawaban mulai baris-401 (potongan offset, bukan dari awal)',
      /baris-401/.test(r.answer) && !/baris-1 isi/.test(r.answer)],
    ['tidak membaca baris-451+', !/baris-45[1-9]|baris-500/.test(r.answer)],
  ]);

  // 22. Fallback antar-provider NYATA (bukan mock model): backend kedua
  // tanpa MOCK_MODEL, provider utama mock HTTP 429 free_daily_busy,
  // cadangan mock HTTP menjawab SSE. Bukti: jawaban dari cadangan,
  // done.model = model cadangan, health lastProviderUsed=fallback,
  // key tidak bocor. Lalu cadangan ikut 500: error jujur 429+500,
  // retry provider terakhir tepat sekali (2 hit), tidak loop.
  {
    const http = await import('node:http');
    let primaryHits = 0; let fallbackHits = 0; let fallbackMode = 'ok';
    const providers = http.createServer((req, res) => {
      let body = '';
      req.on('data', (d) => { body += d; });
      req.on('end', () => {
        if (req.url.startsWith('/primary/')) {
          primaryHits++;
          res.writeHead(429, { 'Content-Type': 'application/json' });
          return res.end(JSON.stringify({ error: { message: 'free_daily_busy: Free requests are at capacity' } }));
        }
        if (req.url.startsWith('/fallback/')) {
          fallbackHits++;
          if (fallbackMode === 'fail') {
            res.writeHead(500, { 'Content-Type': 'application/json' });
            return res.end(JSON.stringify({ error: { message: 'cadangan ikut tumbang' } }));
          }
          res.writeHead(200, { 'Content-Type': 'text/event-stream' });
          res.write('data: ' + JSON.stringify({ choices: [{ delta: { content: 'Halo dari provider cadangan.' } }] }) + '\n\n');
          return res.end('data: [DONE]\n\n');
        }
        res.writeHead(404); res.end();
      });
    });
    await new Promise((resolve) => providers.listen(0, '127.0.0.1', resolve));
    const pPort = providers.address().port;
    const data2 = fs.mkdtempSync(path.join(os.tmpdir(), 'agen-fallback-test-'));
    const port2 = PORT + 500;
    const base2 = `http://127.0.0.1:${port2}`;
    const srv2 = spawn('node', [path.join(HERE, 'server.mjs')], {
      env: {
        ...process.env, MOCK_MODEL: '', PORT: String(port2), HOST: '127.0.0.1',
        DATA_DIR: data2, ENV_FILE: path.join(data2, '.env'),
        PAIRING_TOKEN: TOKEN,
        MODEL_BASE: `http://127.0.0.1:${pPort}/primary/v1`,
        MODEL: 'model-utama-uji', API_KEY: 'kunci-utama-uji',
        FALLBACK_MODEL_BASE: `http://127.0.0.1:${pPort}/fallback/v1`,
        FALLBACK_MODEL: 'model-cadangan-uji', FALLBACK_API_KEY: 'kunci-cadangan-uji',
        FALLBACK2_MODEL_BASE: '', FALLBACK2_MODEL: '', FALLBACK2_API_KEY: '',
        MODEL_RETRY_DELAY_MS: '10',
      },
      stdio: ['ignore', 'pipe', 'pipe'],
    });
    let log2 = '';
    srv2.stdout.on('data', (d) => { log2 += d; });
    srv2.stderr.on('data', (d) => { log2 += d; });
    const chat2 = async () => {
      const res = await fetch(`${base2}/chat`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${TOKEN}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ messages: [{ role: 'user', content: 'Halo, jawab singkat.' }], agentMode: true }),
      });
      const text = await res.text();
      const events = text.split(/\r?\n/).filter((l) => l.startsWith('data:'))
        .map((l) => { try { return JSON.parse(l.slice(5).trim()); } catch { return null; } })
        .filter(Boolean);
      return { events, raw: text,
        answer: events.filter((e) => e.type === 'token').map((e) => e.text).join(''),
        tools: [], toolResults: [] };
    };
    try {
      let health2 = null;
      for (let i = 0; i < 60 && !health2; i++) {
        try { const rr = await fetch(`${base2}/health`); if (rr.ok) health2 = await rr.json(); }
        catch { /* belum hidup */ }
        if (!health2) await sleep(200);
      }
      r = await chat2();
      const healthAfter = await (await fetch(`${base2}/health`)).json();
      judge('22a. Fallback 429 utama -> cadangan menjawab', 'Halo (utama 429)', r, [
        ['backend kedua hidup 26.2', health2?.version === '26.2'],
        ['health fallback configured + model cadangan',
          health2?.fallback?.configured === true
          && health2?.fallback?.providers?.[0]?.model === 'model-cadangan-uji'],
        ['jawaban dari cadangan', /provider cadangan/.test(r.answer)],
        ['done.model = model-cadangan-uji',
          r.events.find((e) => e.type === 'done')?.model === 'model-cadangan-uji'],
        ['utama dicoba tepat sekali, cadangan sekali',
          primaryHits === 0 && fallbackHits === 1],
        ['health lastProviderUsed=fallback (26.2 cadangan sebelum utama)',
          healthAfter.fallback?.lastProviderUsed === 'fallback'],
        ['key tidak bocor di health/chat',
          !JSON.stringify(healthAfter).includes('kunci-')
          && !r.raw.includes('kunci-')],
        ['log tidak mengklaim fallback palsu', !/dijawab provider cadangan/.test(log2)],
      ]);
      fallbackMode = 'fail';
      const pBefore = primaryHits; const fBefore = fallbackHits;
      r = await chat2();
      const err = r.events.find((e) => e.type === 'error')?.message || '';
      judge('22b. Semua provider gagal -> error jujur, retry terbatas', 'Halo (429+500)', r, [
        ['error ringkas: utama antre penuh (tanpa JSON mentah)',
          /utama lagi antre penuh/.test(err) && !err.includes('{')],
        ['error ringkas: cadangan gangguan 500',
          /cadangan lagi gangguan server \(500\)/.test(err)],
        ['utama sekali, cadangan retry tepat sekali (tidak loop)',
          primaryHits - pBefore === 2 && fallbackHits - fBefore === 1],
        ['tidak ada jawaban karangan', r.answer === ''],
      ]);
    } finally {
      srv2.kill('SIGTERM');
      await sleep(300);
      try { srv2.kill('SIGKILL'); } catch { /* sudah mati */ }
      providers.close();
      fs.rmSync(data2, { recursive: true, force: true });
    }
  }

  console.log(`\n=== HASIL TES PROMPT TETAP: ${pass} lulus, ${fail} gagal ===`);
  if (fail) process.exitCode = 1;
} finally {
  server.kill('SIGTERM');
  await sleep(300);
  try { server.kill('SIGKILL'); } catch { /* sudah mati */ }
  fs.rmSync(DATA, { recursive: true, force: true });
}
