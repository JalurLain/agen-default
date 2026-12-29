// Unit test deterministik: form, spaces, reasoning, browser JS, tool
// loop anti-ngaco 21.0, pilihan ketuk + skill 22.0, plus v23 media/
// widget/people/tracking/katalog/heartbeat + REST server lokal sementara.
process.env.AGEN_IMPORT_ONLY = '1';
process.env.DATA_DIR = process.env.DATA_DIR || '/tmp/agen-default-unit-data';
const { extractForms, buildFormRequest, buildSpace, renderSpaceHtml,
  normalizeReasoning, buildModelBody, extractEmbeddedData, runInlineScripts,
  parseToolBlock, validateToolArgs, stripToolJson, summarizeToolResult,
  compactToolResult, deterministicRoute, listSkills, readSkill,
  generateLocalPng, generateLocalGif, buildWidget, connectorCatalog,
  buildPerson, buildGroup, buildTracking, fallbackProviders, fallbackStatus,
  buildSystemPrompt, runTool, mediaGenerate, parseMediaRequest,
  mediaStatus, listMediaJobs, providerChain, nvidiaStatus,
  searchStatus, parseYouResults, saveAvatar, effectiveNvidiaModel,
  providerTimeoutMs, modelTotalBudgetMs, friendlyProviderError,
  providerSickRemainingMs, callModel } =
  await import('./server.mjs');

let fail = 0;
const eq = (got, want, label) => {
  const ok = JSON.stringify(got) === JSON.stringify(want);
  console.log(`${ok ? 'OK' : 'GAGAL'}: ${label}${ok ? '' : ` got=${JSON.stringify(got)} want=${JSON.stringify(want)}`}`);
  if (!ok) fail++;
};

const html = `<form method="post" action="/kirim"><input name="nama" value="lama">
<input type="hidden" name="token" value="abc"><input type="submit" value="Kirim">
<input type="checkbox" name="setuju" value="ya"><textarea name="pesan">halo</textarea></form>
<form action="https://contoh.id/cari"><input name="q"></form>`;
const forms = extractForms(html, 'https://contoh.id/form');
eq(forms.length, 2, 'dua form terparse');
eq(forms[0].method, 'post', 'method post');
eq(forms[0].action, 'https://contoh.id/kirim', 'action absolut');
eq(forms[0].fields.map((f) => f.name), ['nama', 'token', 'setuju', 'pesan'], 'field names (submit tanpa name dilewati)');

const post = buildFormRequest(forms[0], { nama: 'pengguna' }, 'https://contoh.id/form');
eq(post.method, 'POST', 'request POST');
eq(post.body, 'nama=pengguna&token=abc&pesan=halo', 'body POST: override + hidden + textarea, checkbox tak dicentang dilewati');

const get = buildFormRequest(forms[1], { q: 'agen default' }, 'https://contoh.id/form');
eq(get.url, 'https://contoh.id/cari?q=agen+default', 'request GET query');

const doc = buildSpace({ title: 'Dok <b>', kind: 'doc', content: '# Hai\n\n- **tebal**' });
const docHtml = renderSpaceHtml(doc);
eq(docHtml.includes('<h1>Hai</h1>') && docHtml.includes('<strong>tebal</strong>')
  && docHtml.includes('Dok &lt;b&gt;'), true, 'doc render + escape judul');

const page = buildSpace({ title: 'P', kind: 'page', content: '<h1>X</h1>' });
eq(renderSpaceHtml(page).includes('<h1>X</h1>'), true, 'page fragment dibungkus html');

try { buildSpace({ title: 'X', kind: 'ngawur', content: '' }); eq('lolos', 'ditolak', 'kind ngawur ditolak'); }
catch { eq('ditolak', 'ditolak', 'kind ngawur ditolak'); }

// 9.0 reasoning effort
eq(normalizeReasoning('max'), 'max', 'reasoning max sah');
eq(normalizeReasoning('HIGH'), 'high', 'reasoning case-insensitive');
eq(normalizeReasoning(''), '', 'reasoning kosong = default provider');
eq(normalizeReasoning(undefined), '', 'reasoning undefined = default');
eq(normalizeReasoning('ultra'), null, 'reasoning ultra ditolak');
eq(buildModelBody({ model: 'm' }, [], 'max').reasoning_effort, 'max',
  'body model membawa reasoning_effort max');
eq('reasoning_effort' in buildModelBody({ model: 'm' }, [], ''), false,
  'tanpa effort, field tidak dikirim');

// 9.0 browser JS sederhana
const jsHtml = `<html><head><title>Uji</title>
<script id="__NEXT_DATA__" type="application/json">{"props":{"judul":"Berita Tertanam","isi":"Konten dari JSON"}}</script>
<script src="https://contoh.id/app.js"></script></head>
<body><div id="app"></div><script>
document.getElementById('app').textContent = 'Halo dari JavaScript';
document.write('<p>Tulisan document.write</p>');
window.addEventListener('load', function(){ document.querySelector('#app').innerHTML = '<b>Dimuat sesudah load</b>'; });
</script></body></html>`;
const emb = extractEmbeddedData(jsHtml);
eq(emb.includes('Berita Tertanam') && emb.includes('Konten dari JSON'), true,
  'data JSON tertanam terbaca');
const js = runInlineScripts(jsHtml, 'https://contoh.id/');
eq(js.scriptsRun, 1, 'satu script inline dijalankan');
eq(js.scriptsSkipped, 1, 'script eksternal dilewati');
eq(js.text.includes('Halo dari JavaScript'), true, 'textContent tertangkap');
eq(js.text.includes('Tulisan document.write'), true, 'document.write tertangkap');
eq(js.text.includes('Dimuat sesudah load'), true, 'listener load + innerHTML tertangkap');
// sandbox: tidak ada process/require, fetch diblokir, eval dimatikan
const evil = runInlineScripts(
  `<script>document.write(typeof process);</script>
   <script>try { eval('1+1'); document.write('eval-jalan'); } catch(e) { document.write('eval-diblokir'); }</script>`,
  'https://contoh.id/');
eq(evil.text.includes('undefined'), true, 'process tidak ada di sandbox');
eq(evil.text.includes('eval-diblokir'), true, 'eval dimatikan di sandbox');

// 21.0 parser tool toleran model lemah
eq(parseToolBlock('```tool\n{"name":"file_list","args":{"path":"."}}\n```')?.name,
  'file_list', 'parse fence tool');
eq(parseToolBlock('```json\n{"name":"file_list","args":{}}\n```')?.name,
  'file_list', 'parse fence json');
eq(parseToolBlock('{"function":"list_files","parameters":{"path":"."}}')?.name,
  'file_list', 'parse function/parameters + alias');
eq(parseToolBlock("{'name':'file_list','args':{'path':'.',},}")?.args?.path,
  '.', 'parse kutip tunggal + trailing comma');
eq(parseToolBlock('{"name":"file_list","arguments":"{\\"path\\":\\".\\"}"}')?.args?.path,
  '.', 'parse args string JSON');
eq(parseToolBlock('{"name":"file_list","path":"."}')?.args?.path,
  '.', 'parse args rata');
eq(parseToolBlock('<tool_call>{"name":"datetime","args":{}}</tool_call>')?.name,
  'datetime', 'parse tag tool_call');
eq(parseToolBlock('Baik.\n```tool\n{name: file_read, args: {path: "a.txt"}}\n```')?.args?.path,
  'a.txt', 'parse kunci tanpa kutip');
eq(parseToolBlock('{"name":"pengguna","kota":"Contohkota"}'), null,
  'JSON biasa bukan tool call');
eq(Boolean(parseToolBlock('```tool\n{name: file_list, args: }\n```')?.error), true,
  'tool rusak jadi error untuk retry');
eq(parseToolBlock('jawaban biasa tanpa tool'), null, 'jawaban biasa null');

// 21.0 validasi argumen
eq(validateToolArgs('file_list', {}).args?.path, '.', 'file_list default path');
eq(validateToolArgs('memory_search', { q: 'kopi' }).args?.query, 'kopi', 'alias q->query');
eq(validateToolArgs('email_list', { limit: '5' }).args?.limit, 5, 'limit string jadi angka');
eq(validateToolArgs('web_fetch', { url: 'contoh.id/x' }).args?.url,
  'https://contoh.id/x', 'url tanpa skema dilengkapi https');
eq(Boolean(validateToolArgs('file_read', {}).error), true, 'file_read tanpa path ditolak + contoh');
eq(Boolean(validateToolArgs('list_filez', {}).error), true, 'tool tak dikenal ditolak');
eq(validateToolArgs('avatar_move', { gesture: 'wave' }).args?.gesture, 'lambai',
  'gesture Inggris dinormalisasi');
eq(validateToolArgs('file_list', { path: '.', ngawur: 1 }).args?.ngawur, undefined,
  'argumen tak dikenal dibuang');

// 21.0 strip + ringkasan output
eq(stripToolJson('Selesai {"name":"file_list","args":{"path":"."}} ya'), 'Selesai  ya',
  'strip JSON tool mentah');
eq(stripToolJson('{"name":"pengguna"}'), '{"name":"pengguna"}', 'strip mempertahankan JSON biasa');
eq(summarizeToolResult('file_list', '[file] a.txt (3 byte)\n[dir] sub').includes('2 item'),
  true, 'ringkasan file_list hitung item');
eq(summarizeToolResult('web_fetch', 'URL: https://x.id\n' + 'isi '.repeat(500)).length <= 320,
  true, 'ringkasan web_fetch pendek');
eq(compactToolResult('web_fetch', 'x'.repeat(20000)).length < 4500, true,
  'hasil tool untuk model diringkas');

// 21.0 router deterministik sempit
eq(deterministicRoute('Ingat: warna favorit pengguna biru tosca')?.name, 'memory_save',
  'router ingat -> memory_save');
eq(deterministicRoute('Apa yang kamu ingat tentang warna favorit?')?.name, 'memory_search',
  'router ingatan -> memory_search');
eq(deterministicRoute('daftar file')?.name, 'file_list', 'router daftar file');
eq(deterministicRoute('coba jadikan avatar', { dataBase64: 'x' })?.name, 'avatar_set',
  'router lampiran avatar');
eq(deterministicRoute('Buat kabar dan ide sekarang')?.name, '__feed_generate',
  'router kabar/ide');
eq(deterministicRoute('Buatkan ide bisnis kopi untukku'), null,
  'router tidak hijack permintaan kreatif');
eq(deterministicRoute('Halo, apa kabar?'), null, 'router obrolan biasa null');

// 22.0 pilihan ketuk options_create (+ alias create_options)
eq(parseToolBlock('{"name":"create_options","args":{"options":["Lanjut","Skip"]}}')?.name,
  'options_create', 'parse alias create_options');
eq(validateToolArgs('options_create',
  { options: [' Lanjut ', 'Skip', 'lanjut'], question: ' Pilih? ' }).args,
  { options: ['Lanjut', 'Skip'], question: 'Pilih?' },
  'options dibersihkan + dedupe + question trim');
eq(validateToolArgs('options_create', { choices: 'Lanjut, Skip' }).args?.options,
  ['Lanjut', 'Skip'], 'options string koma + alias choices');
eq(Boolean(validateToolArgs('options_create', { options: ['Sendiri'] }).error), true,
  'options 1 pilihan ditolak');
eq(Boolean(validateToolArgs('options_create',
  { options: ['a', 'b', 'c', 'd', 'e'] }).error), true, 'options 5 pilihan ditolak');
eq(Boolean(validateToolArgs('options_create', { options: [{ x: 1 }, 'Skip'] }).error), true,
  'options bukan string ditolak');
eq(Boolean(validateToolArgs('options_create', {}).error), true,
  'options_create tanpa options ditolak + contoh');
eq(summarizeToolResult('options_create',
  'Pilihan ketuk ditampilkan ke pengguna (2): Lanjut | Skip').includes('Pilihan ketuk'),
  true, 'ringkasan options_create');

// 22.0 skill playbook server + 23.0 katalog penuh 91
eq(listSkills().length, 91, 'skill_list katalog penuh 91 skill');
eq(['agent_app_rebuild', 'judged_bounty_entry', 'offer_eligibility_verification',
  'godot_gdscript', 'web_game_playtest', 'standar_video_10_aspek']
  .every((n) => listSkills().some((s) => s.name === n)), true,
  'skill inti + katalog assets ada (nama underscore)');
eq(readSkill('offer_eligibility_verification.md').text.includes('# Offer Eligibility Verification'),
  true, 'skill_read baca isi + akhiran .md ditoleransi');
eq(validateToolArgs('skill_read', { name: 'Judged Bounty Entry' }).args?.name,
  'judged_bounty_entry', 'nama skill dinormalisasi');
eq(Boolean(validateToolArgs('skill_read', { name: '../server' }).error), true,
  'skill_read traversal ditolak di validasi');
try { readSkill('../../server'); eq('lolos', 'ditolak', 'readSkill traversal ditolak'); }
catch { eq('ditolak', 'ditolak', 'readSkill traversal ditolak'); }
try { readSkill('skill_ngawur'); eq('lolos', 'ditolak', 'skill tak dikenal ditolak'); }
catch (e) {
  eq(/91 skill, contoh:/.test(e.message), true, 'skill tak dikenal ditolak + ringkasan tersedia');
}
eq(summarizeToolResult('skill_list',
  '91 skill tersedia (inti: agent_app_rebuild, judged_bounty_entry, offer_eligibility_verification). Lainnya: x'),
  '91 skill tersedia (inti: agent_app_rebuild, judged_bounty_entry, offer_eligibility_verification)',
  'ringkasan skill_list katalog penuh');
eq(compactToolResult('skill_read', 'x'.repeat(20000)).length < 12500, true,
  'hasil skill_read untuk model di-cap 12k');


// 23.0 media lokal valid (magic bytes + struktur)
const pngBuf = generateLocalPng('kucing oren di atap');
eq(pngBuf.subarray(0, 8).toString('hex'), '89504e470d0a1a0a', 'PNG lokal magic bytes');
eq(pngBuf.readUInt32BE(16), 512, 'PNG lokal lebar 512 (IHDR)');
eq(pngBuf.length > 1000, true, 'PNG lokal berisi data');
eq(generateLocalPng('kucing oren di atap').equals(pngBuf), true, 'PNG lokal deterministik dari prompt');
const gifBuf = generateLocalGif('ombak laut');
eq(gifBuf.subarray(0, 6).toString('ascii'), 'GIF89a', 'GIF lokal magic bytes');
eq(gifBuf[gifBuf.length - 1], 0x3B, 'GIF lokal trailer 0x3B');
eq(gifBuf.readUInt16LE(6), 256, 'GIF lokal lebar 256');
eq((gifBuf.toString('latin1').match(/\x21\xf9/g) || []).length, 12, 'GIF lokal 12 frame animasi');

// 23.0 widget sanitasi html -> teks+items
const widget = buildWidget({
  title: 'Belanja <script>alert(1)</script>', kind: 'checklist',
  html: '<ul><li>susu</li><li><b>telur</b></li></ul><script>jahat()</script>',
});
eq(widget.items, ['susu', 'telur'], 'widget items dari <li> tersanitasi');
eq(/script|alert|jahat/.test(widget.title + widget.body), false, 'widget script dibuang');
eq(buildWidget({ title: 'X', kind: 'ngawur' }).kind, 'card', 'widget kind ngawur -> card');

// 23.0 builders people/group/tracking
eq(buildPerson({ name: 'Budi', notes: 'teman' }).name, 'Budi', 'buildPerson nama');
eq(buildGroup({ name: 'Tim', members: 'Budi, Sari' }).members, ['Budi', 'Sari'],
  'buildGroup members string koma');
eq(buildTracking({ title: 'Paket' }).status, 'active', 'buildTracking default active');
try { buildTracking({ title: 'X', status: 'ngawur' }); eq('lolos', 'ditolak', 'tracking status ngawur ditolak'); }
catch { eq('ditolak', 'ditolak', 'tracking status ngawur ditolak'); }

// 23.0 katalog konektor
const catalog = connectorCatalog();
eq(catalog.map((c) => c.id),
  ['gmail', 'ical', 'webhook', 'github', 'notion', 'discord', 'telegram'],
  'katalog 7 preset persis');
eq(catalog.every((c) => c.fields.length > 0), true, 'katalog semua preset punya field');
eq(catalog.filter((c) => c.oauth).every((c) => 'authUrl' in c.oauth
  && 'clientIdEnv' in c.oauth), true, 'katalog OAuth authUrl template + env clientId');

// 23.0 validasi + alias tool baru
eq(parseToolBlock('{"name":"generate_image","args":{"prompt":"kucing"}}')?.name,
  'media_generate', 'alias generate_image -> media_generate');
eq(validateToolArgs('media_generate', { kind: 'gambar', prompt: 'kucing' }).args?.kind,
  'image', 'media kind gambar -> image');
eq(Boolean(validateToolArgs('media_generate', { kind: 'audio', prompt: 'x' }).error), true,
  'media kind audio ditolak');
eq(validateToolArgs('card_create', { link: 'example.com', nama: 'Contoh' }).args,
  { url: 'https://example.com/', title: 'Contoh' }, 'card alias link+nama');
eq(validateToolArgs('people_save', { nama: 'Budi', catatan: 'teman' }).args,
  { name: 'Budi', notes: 'teman' }, 'people alias nama+catatan');
eq(validateToolArgs('group_save', { name: 'Tim', anggota: 'Budi, Sari' }).args?.members,
  ['Budi', 'Sari'], 'group alias anggota string koma');
eq(validateToolArgs('tracking_update', { id: 'x', status: 'selesai' }).args?.status,
  'done', 'tracking status selesai -> done');
eq(validateToolArgs('heartbeat_set', { checklist: 'cek a; cek b' }).args?.checklist,
  ['cek a', 'cek b'], 'heartbeat checklist string titik koma');
eq(validateToolArgs('email_search', { q: 'invoice' }).args?.query, 'invoice',
  'email_search alias q');
eq(Boolean(validateToolArgs('email_search', {}).error), true,
  'email_search tanpa query ditolak');
eq(summarizeToolResult('media_generate',
  'Gambar dibuat, mode lokal: media/x.png (123 byte).\nPrompt: kucing')
  .includes('media/x.png'), true, 'ringkasan media_generate');

// 23.0 router deterministik baru (sempit, tidak hijack kreatif)
eq(deterministicRoute('buat gambar kucing oren')?.name, 'media_generate',
  'router buat gambar');
eq(deterministicRoute('buat video ombak')?.args?.kind, 'video', 'router buat video');
eq(deterministicRoute('buat widget checklist belanja: susu, telur')?.args?.items,
  ['susu', 'telur'], 'router widget items');
eq(deterministicRoute('simpan orang Budi, teman lama')?.name, 'people_save',
  'router simpan orang');
eq(deterministicRoute('lacak: paketku')?.name, 'tracking_create', 'router lacak');
eq(deterministicRoute('atur prompt kabar: fokus bounty')?.name, 'feed_prompt_set',
  'router prompt kabar');
eq(deterministicRoute('katalog konektor')?.name, 'connector_catalog',
  'router katalog konektor');
eq(deterministicRoute('spawn subagent: riset x')?.name, 'subagent_spawn',
  'router spawn subagent');
eq(deterministicRoute('Buatkan cerita tentang kucing untukku'), null,
  'router tidak hijack cerita kreatif');
// 25.0 router video longgar + durasi/rasio + anti-hijack
eq(parseMediaRequest('tolong bikin video telur menari 8 detik rasio 9:16'),
  { kind: 'video', prompt: 'telur menari', seconds: 8, aspect_ratio: '9:16' },
  '25 router tolong bikin video + durasi + rasio');
eq(parseMediaRequest('buatin sebuah video ombak\nsaat senja format vertikal'),
  { kind: 'video', prompt: 'ombak saat senja', aspect_ratio: '9:16' },
  '25 router buatin multi-baris + vertikal');
eq(parseMediaRequest('generate video kucing 16:9')?.aspect_ratio, '16:9',
  '25 router generate + rasio 16:9');
eq(parseMediaRequest('buat video kotak kucing')?.aspect_ratio, '1:1',
  '25 router kotak = 1:1');
eq(parseMediaRequest('tolong jelaskan cara buat video yang bagus'), null,
  '25 router anti-hijack jelaskan cara');
eq(parseMediaRequest('aku mau buat video besok'), null,
  '25 router anti-hijack rencana');
eq(parseMediaRequest('buat video apa yang bagus?'), null,
  '25 router anti-hijack tanya saran');
eq(parseMediaRequest('bikin kopi susu'), null, '25 router anti-hijack kopi');
eq(deterministicRoute('tolong bikin video naga 6 detik')?.args?.seconds, 6,
  '25 deterministicRoute durasi terparse');

// 24.0 fallback provider config + rem baca file.
{
  const saved = {};
  for (const k of ['FALLBACK_MODEL_BASE','FALLBACK_MODEL','FALLBACK_API_KEY',
    'FALLBACK2_MODEL_BASE','FALLBACK2_MODEL','FALLBACK2_API_KEY']) {
    saved[k] = process.env[k];
  }
  delete process.env.FALLBACK_MODEL_BASE; delete process.env.FALLBACK_MODEL;
  delete process.env.FALLBACK_API_KEY;
  eq(fallbackStatus().configured, false, '24 fallback belum terkonfigurasi jujur');
  process.env.FALLBACK_MODEL_BASE = 'https://api.quotum.org/v1/';
  process.env.FALLBACK_MODEL = 'model-cadangan-uji';
  process.env.FALLBACK_API_KEY = 'kunci-rahasia-uji-jangan-bocor';
  const fb = fallbackProviders();
  eq(fb.length, 1, '24 fallback satu provider terkonfigurasi');
  eq(fb[0].endpoint, 'https://api.quotum.org/v1/chat/completions',
    '24 fallback endpoint dilengkapi /chat/completions');
  const st = fallbackStatus();
  eq(st.configured, true, '24 fallbackStatus configured true');
  eq(st.providers[0].host, 'api.quotum.org', '24 fallbackStatus host saja');
  eq(JSON.stringify(st).includes('kunci-rahasia-uji'), false,
    '24 fallbackStatus TIDAK membocorkan key');
  for (const [k,v] of Object.entries(saved)) {
    if (v === undefined) delete process.env[k]; else process.env[k] = v;
  }
  // Rem baca file di system prompt.
  const prompt = buildSystemPrompt({ agentMode: true, lastUserText: 'halo' });
  eq(prompt.includes('REM BACA FILE'), true, '24 system prompt memuat rem baca file');
  eq(prompt.includes('maks 200 baris'), true, '24 rem baca file maks 200 baris');
  eq(prompt.includes('file_search'), true, '24 system prompt menyebut file_search');
  eq(prompt.includes('tanpa tanya balik'), true, '24 rem: tentukan sendiri tanpa tanya balik');
  // Validasi clamp limit file_read.
  eq(validateToolArgs('file_read', { path: 'x.txt', limit: 9999, offset: 0 }).args,
    { path: 'x.txt', limit: 200, offset: 1 }, '24 file_read limit di-clamp 200, offset min 1');
  eq(validateToolArgs('file_search', { query: 'halo', limit: 999 }).args.limit, 50,
    '24 file_search limit di-clamp 50');
  // runTool file_read potongan + file_search nyata di workspace unit.
  const fs2 = await import('node:fs');
  const path2 = await import('node:path');
  const ws = path2.join(process.env.DATA_DIR, 'workspace');
  fs2.mkdirSync(ws, { recursive: true });
  fs2.writeFileSync(path2.join(ws, 'panjang.txt'),
    Array.from({ length: 500 }, (_, i) => `baris-${i + 1} isi`).join('\n'));
  fs2.writeFileSync(path2.join(ws, 'kecil.txt'), 'halo kataunik di sini\nbaris dua\n');
  const head = await runTool('file_read', { path: 'panjang.txt' });
  eq(head.includes('500 baris'), true, '24 file_read file panjang menyebut total baris');
  eq(head.includes('baris-200'), true, '24 file_read potongan sampai baris 200');
  eq(head.includes('baris-201'), false, '24 file_read TIDAK membaca lewat 200 baris');
  eq(head.includes('byte'), true, '24 file_read melaporkan ukuran byte');
  const mid = await runTool('file_read', { path: 'panjang.txt', offset: 401, limit: 50 });
  eq(mid.includes('baris-401') && mid.includes('baris-450') && !mid.includes('baris-451'),
    true, '24 file_read offset+limit potongan tengah persis');
  const small = await runTool('file_read', { path: 'kecil.txt' });
  eq(small.includes('kataunik') && small.includes('baris dua'), true,
    '24 file_read file kecil tetap utuh');
  const found = await runTool('file_search', { query: 'KATAUNIK' });
  eq(found.includes('kecil.txt:1'), true, '24 file_search ketemu file:baris');
  const miss = await runTool('file_search', { query: 'tidak-ada-kata-ini-xyz' });
  eq(miss.includes('Tidak ketemu'), true, '24 file_search tidak ketemu jujur');
}


// 24.1 media provider Agnes via mock HTTP (tanpa key nyata).
{
  const http = await import('node:http');
  const fs3 = await import('node:fs');
  const path3 = await import('node:path');
  const mp4 = Buffer.concat([Buffer.from([0,0,0,24]), Buffer.from('ftypisom'),
    Buffer.alloc(64, 7)]);
  let submitHits = 0; let pollHits = 0; let imageHits = 0;
  let lastSubmit = null; let lastImageModel = null; let lastImageBody = null; let scenario = 'sukses'; let lambatMulai = 0;
  const mock = http.createServer((req, res) => {
    const u = new URL(req.url, 'http://127.0.0.1');
    const json = (code, obj) => { res.writeHead(code, {'Content-Type':'application/json'});
      res.end(JSON.stringify(obj)); };
    if (req.method === 'POST' && u.pathname === '/v1/videos') {
      let body=''; req.on('data',(d)=>{body+=d;}); req.on('end',()=>{
        submitHits++; lastSubmit = JSON.parse(body || '{}');
        if (scenario === 'antre' && submitHits === 1) {
          return json(503, { error: { code: 'video_queue_full', message: 'queue full' } });
        }
        json(200, { id: 'task-uji', task_id: 'task-uji', video_id: 'vid-uji',
          object: 'video', model: lastSubmit.model, status: 'queued', progress: 0 });
      });
      return;
    }
    if (req.method === 'GET' && u.pathname === '/agnesapi') {
      pollHits++;
      eq(u.searchParams.get('video_id'), 'vid-uji', '24.1 poll video_id persis');
      eq(u.searchParams.get('model_name'), 'agnes-video-2.5-flash', '24.1 poll model_name persis');
      if (scenario === 'gagal') {
        return json(200, { id: 'task-uji', status: 'failed', progress: 0,
          error: { code: 'uji_gagal', message: 'model menolak prompt uji' } });
      }
      if (scenario === 'lambat' && Date.now() - lambatMulai < 2200) {
        return json(200, { id: 'task-uji', status: 'processing', progress: 40 });
      }
      if (pollHits === 1) return json(200, { id: 'task-uji', status: 'queued', progress: 10 });
      return json(200, { id: 'task-uji', status: 'completed', progress: 100,
        seconds: '5', size: '720P',
        url: `http://127.0.0.1:${mock.address().port}/hasil.mp4` });
    }
    if (req.method === 'GET' && u.pathname === '/hasil.mp4') {
      res.writeHead(200, {'Content-Type':'video/mp4'}); return res.end(mp4);
    }
    if (req.method === 'POST' && u.pathname === '/v1/images/generations') {
      let body=''; req.on('data',(d)=>{body+=d;}); req.on('end',()=>{
        imageHits++; lastImageBody = JSON.parse(body || '{}');
        lastImageModel = lastImageBody.model;
        json(200, { data: [{ b64_json: generateLocalPng('gambar provider uji').toString('base64') }] });
      });
      return;
    }
    json(404, { error: 'tidak dikenal' });
  });
  await new Promise((r) => mock.listen(0, '127.0.0.1', r));
  const savedEnv = {};
  for (const k of ['MEDIA_API_BASE','MEDIA_API_KEY','MEDIA_MODEL','MEDIA_VIDEO_MODEL',
    'MEDIA_IMAGE_MODEL','MEDIA_VIDEO_POLL_MS','MEDIA_VIDEO_QUEUE_DELAY_MS',
    'MEDIA_VIDEO_TIMEOUT_MS','REQUIRE_MEDIA_PROVIDER','ALLOW_PROCEDURAL_VIDEO'])
    savedEnv[k] = process.env[k];
  delete process.env.REQUIRE_MEDIA_PROVIDER;
  delete process.env.ALLOW_PROCEDURAL_VIDEO;
  process.env.MEDIA_API_BASE = `http://127.0.0.1:${mock.address().port}/v1`;
  process.env.MEDIA_API_KEY = 'kunci-media-uji';
  process.env.MEDIA_MODEL = 'agnes-video-2.5-flash';
  delete process.env.MEDIA_VIDEO_MODEL; delete process.env.MEDIA_IMAGE_MODEL;
  process.env.MEDIA_VIDEO_POLL_MS = '100';
  process.env.MEDIA_VIDEO_QUEUE_DELAY_MS = '100';
  process.env.MEDIA_VIDEO_TIMEOUT_MS = '8000';
  try {
    // 1) sukses: submit -> poll queued -> completed -> MP4 tersimpan.
    scenario = 'sukses'; submitHits = 0; pollHits = 0;
    const events = [];
    const out = await mediaGenerate(
      { kind: 'video', prompt: 'naga di atas kastil senja', seconds: 5, aspect_ratio: '16:9' },
      { onEvent: (e) => events.push(e), onProgress: (e) => events.push(e) });
    const event = events.find((e) => e.type === 'media');
    const progBefore = events.slice(0, events.findIndex((e) => e.type === 'media'))
      .filter((e) => e.type === 'progress');
    eq(progBefore.length >= 2, true,
      '25 event progress/keepalive terkirim SEBELUM hasil media');
    eq(progBefore.some((e) => /queued|Menunggu|Mengirim/.test(e.status + e.message)), true,
      '25 progress berisi status antrean/poll');
    eq(event?.badge, 'MP4 Agnes agnes-video-2.5-flash', '25 badge MP4 Agnes model');
    eq(listMediaJobs(5).some((j) => j.id === event?.jobId && j.status === 'done'
      && j.path === event.path), true, '25 job media persisten done + path');
    eq(lastSubmit, { model: 'agnes-video-2.5-flash', prompt: 'naga di atas kastil senja',
      mode: 'text', seconds: '5', size: '720P', aspect_ratio: '16:9', n: 1 },
      '24.1 submit Agnes field persis dokumentasi');
    eq(submitHits, 1, '24.1 submit tepat sekali');
    eq(pollHits >= 2, true, '24.1 poll queued lalu completed');
    eq(out.includes('Video MP4 dibuat') && out.includes('mode provider')
      && out.includes('agnes-video-2.5-flash') && out.includes('5 detik 720P 16:9'),
      true, '24.1 hasil MP4 berlabel provider/model/durasi jujur');
    eq(event?.mode, 'provider', '24.1 event media mode provider');
    eq(event?.path?.endsWith('.mp4'), true, '24.1 event path .mp4');
    const saved = fs3.readFileSync(path3.join(process.env.DATA_DIR, 'workspace', event.path));
    eq(saved.subarray(4, 8).toString('ascii'), 'ftyp', '24.1 MP4 tersimpan box ftyp');
    eq(out.includes('kunci-media-uji'), false, '24.1 key media tidak bocor ke hasil');
    // 1b) 25.0 mock Agnes tertunda ~2,2 dtk: progress harus mengalir
    // selama poll dan tiba SEBELUM hasil media (keepalive anti-putus).
    scenario = 'lambat'; lambatMulai = Date.now(); submitHits = 0; pollHits = 0;
    process.env.MEDIA_VIDEO_POLL_MS = '400';
    const evLambat = [];
    const t0 = Date.now();
    await mediaGenerate({ kind: 'video', prompt: 'video lambat uji' },
      { onEvent: (e) => evLambat.push({ ...e, at: Date.now() - t0 }),
        onProgress: (e) => evLambat.push({ ...e, at: Date.now() - t0 }) });
    process.env.MEDIA_VIDEO_POLL_MS = '100';
    const mediaAt = evLambat.find((e) => e.type === 'media')?.at ?? 0;
    const progLambat = evLambat.filter((e) => e.type === 'progress' && e.at < mediaAt);
    eq(mediaAt >= 2000, true, '25 mock lambat hasil memang tertunda >=2 dtk');
    eq(progLambat.length >= 3, true,
      '25 progress mengalir selama poll tertunda (>=3 sebelum hasil)');
    eq(progLambat[progLambat.length - 1].at - progLambat[0].at >= 1000, true,
      '25 progress tersebar sepanjang penundaan, bukan sekali di awal');
    // 2) 503 queue_full lalu sukses, tanpa task ganda.
    scenario = 'antre'; submitHits = 0; pollHits = 0;
    const ev2 = [];
    const out2 = await mediaGenerate({ kind: 'video', prompt: 'ombak antre uji' },
      { onProgress: (e) => ev2.push(e) });
    eq(ev2.some((e) => /Antrean provider penuh/.test(e.message)), true,
      '25 progress antrean 503 tidak diam');
    eq(submitHits, 2, '24.1 503 queue dicoba ulang sekali sebelum task tercipta');
    eq(out2.includes('antrean penuh dicoba ulang 1x'), true,
      '24.1 retry antrean dilaporkan jujur');
    // 3) failed jujur, bukan GIF pengganti.
    scenario = 'gagal'; submitHits = 0; pollHits = 0;
    let errMsg = '';
    try { await mediaGenerate({ kind: 'video', prompt: 'prompt gagal uji' }); }
    catch (e) { errMsg = e.message; }
    eq(/task gagal/.test(errMsg) && errMsg.includes('uji_gagal'), true,
      '24.1 task failed = error jujur berisi kode provider');
    eq(submitHits, 1, '24.1 task failed tidak disubmit ulang');
    // 4) gambar: MEDIA_MODEL video TIDAK dikirim ke endpoint gambar.
    scenario = 'sukses'; imageHits = 0;
    const imgLocal = await mediaGenerate({ kind: 'image', prompt: 'kucing model video uji' });
    eq(imageHits, 0, '24.1 model video tidak dikirim ke /images/generations');
    eq(imgLocal.includes('mode lokal prosedural') && imgLocal.includes('MEDIA_IMAGE_MODEL'),
      true, '24.1 gambar tanpa model gambar = lokal berlabel jujur');
    // 5) gambar dengan MEDIA_IMAGE_MODEL memakai model gambar terpisah.
    process.env.MEDIA_IMAGE_MODEL = 'agnes-image-2.5-flash';
    const imgProv = await mediaGenerate({ kind: 'image', prompt: 'kucing provider uji' });
    eq(imageHits, 1, '24.1 endpoint gambar dipanggil sekali');
    eq(lastImageModel, 'agnes-image-2.5-flash', '25 model gambar Agnes resmi yang dikirim');
    eq(lastImageBody?.extra_body?.response_format, 'b64_json',
      '25 Agnes response_format di extra_body (bukan top-level)');
    eq('response_format' in (lastImageBody || {}), false,
      '25 Agnes tanpa response_format top-level');
    eq(lastImageBody?.size, '1K', '25 Agnes size tier 1K');
    eq(imgProv.includes('mode provider') && imgProv.includes('agnes-image-2.5-flash'), true,
      '25 gambar provider berlabel model gambar');
    delete process.env.MEDIA_IMAGE_MODEL;
    // Validasi durasi/rasio.
    eq(validateToolArgs('media_generate',
      { kind: 'video', prompt: 'x', durasi: 99, rasio: '9:16' }).args,
      { kind: 'video', prompt: 'x', seconds: 12, aspect_ratio: '9:16' },
      '24.1 validasi durasi clamp 12 + alias rasio');
    // 25.0 REQUIRE_MEDIA_PROVIDER default ON: tanpa provider = error jujur.
    const keepBase = process.env.MEDIA_API_BASE;
    const keepKey = process.env.MEDIA_API_KEY;
    process.env.MEDIA_API_BASE = ''; process.env.MEDIA_API_KEY = '';
    delete process.env.ALLOW_PROCEDURAL_VIDEO;
    eq(mediaStatus().requireProvider, true, '25 REQUIRE_MEDIA_PROVIDER default ON');
    eq(mediaStatus().configured, false, '25 mediaStatus tidak terkonfigurasi jujur');
    let reqErr = '';
    try { await mediaGenerate({ kind: 'video', prompt: 'telur uji require' }); }
    catch (e) { reqErr = e.message; }
    eq(/TIDAK terkonfigurasi/.test(reqErr) && /REQUIRE_MEDIA_PROVIDER/.test(reqErr)
      && /BUKAN|TIDAK dibuat sebagai GIF/.test(reqErr), true,
      '25 video tanpa provider = error jujur, bukan GIF');
    eq(listMediaJobs(5).some((j) => j.status === 'failed'
      && /TIDAK terkonfigurasi/.test(j.error || '')), true,
      '25 job gagal tercatat persisten');
    // GIF hanya bila ALLOW eksplisit, berlabel besar.
    process.env.ALLOW_PROCEDURAL_VIDEO = '1';
    const evGif = [];
    const gifOut = await mediaGenerate({ kind: 'video', prompt: 'telur gif uji' },
      { onEvent: (e) => evGif.push(e) });
    eq(/GIF PROSEDURAL LOKAL — BUKAN AI/.test(gifOut), true,
      '25 GIF prosedural hanya ALLOW=1 + label besar');
    eq(evGif.find((e) => e.type === 'media')?.badge,
      'GIF PROSEDURAL LOKAL — BUKAN AI, BUKAN MP4', '25 badge GIF prosedural');
    delete process.env.ALLOW_PROCEDURAL_VIDEO;
    process.env.MEDIA_API_BASE = keepBase; process.env.MEDIA_API_KEY = keepKey;
  } finally {
    for (const [k, v] of Object.entries(savedEnv)) {
      if (v === undefined) delete process.env[k]; else process.env[k] = v;
    }
    mock.close();
  }
}

// 23.0 REST terkait: boot server lokal data sementara, uji endpoint baru.
{
  const { spawn } = await import('node:child_process');
  const fs = await import('node:fs');
  const os = await import('node:os');
  const path = await import('node:path');
  const { fileURLToPath } = await import('node:url');
  const here = path.dirname(fileURLToPath(import.meta.url));
  const data = fs.mkdtempSync(path.join(os.tmpdir(), 'agen-unit-rest-'));
  const port = 19000 + (process.pid % 900);
  const base = `http://127.0.0.1:${port}`;
  const token = 'unit-rest-token';
  const srv = spawn('node', [path.join(here, 'server.mjs')], {
    env: { ...process.env, AGEN_IMPORT_ONLY: '', MOCK_MODEL: '1', API_KEY: '', PORT: String(port),
      DATA_DIR: data, ENV_FILE: path.join(data, '.env'), PAIRING_TOKEN: token,
      HOST: '127.0.0.1', MEDIA_API_BASE: '', MEDIA_API_KEY: '',
      ALLOW_PROCEDURAL_VIDEO: '', REQUIRE_MEDIA_PROVIDER: '',
      TTS_API_BASE: '', TTS_API_KEY: '', FCM_SERVER_KEY: '',
      GOOGLE_CLIENT_ID: '', GITHUB_CLIENT_ID: '', NOTION_CLIENT_ID: '',
      DISCORD_CLIENT_ID: '' },
    stdio: ['ignore', 'pipe', 'pipe'],
  });
  let log = '';
  srv.stdout.on('data', (d) => { log += d; });
  srv.stderr.on('data', (d) => { log += d; });
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
  const api = async (method, p, body, auth = true) => {
    const res = await fetch(base + p, {
      method,
      headers: { 'Content-Type': 'application/json',
        ...(auth ? { Authorization: `Bearer ${token}` } : {}) },
      body: body ? JSON.stringify(body) : undefined,
    });
    return { status: res.status, json: await res.json().catch(() => ({})) };
  };
  try {
    let health = null;
    for (let i = 0; i < 60 && !health; i++) {
      try { const r = await fetch(`${base}/health`); if (r.ok) health = await r.json(); }
      catch { /* belum hidup */ }
      if (!health) await sleep(200);
    }
    eq(health?.version, '26.5', 'REST health version 26.1');
    eq(/^inst-/.test(health?.instanceId || ''), true, 'REST health instanceId');
    eq(Boolean(health?.startedAt), true, 'REST health startedAt');
    eq(health?.media?.requireProvider, true, 'REST health media requireProvider');
    eq(health?.media?.configured, false, 'REST health media belum terkonfigurasi');
    eq(health?.tools?.length, 69, 'REST health 69 tools');
    eq(health?.tools?.includes('file_search'), true, 'REST health ada file_search');
    eq(typeof health?.fallback?.configured, 'boolean', 'REST health fallback.configured boolean jujur');
    eq(health?.counts?.skills, 91, 'REST health counts.skills 91');
    eq(health?.fcmConfigured, false, 'REST health fcmConfigured jujur false');
    eq((await api('GET', '/api/people', null, false)).status, 401,
      'REST people tanpa token 401');
    const person = await api('POST', '/api/people',
      { name: 'Budi REST', notes: 'uji', relation: 'teman' });
    eq(person.status, 201, 'REST POST people 201');
    eq((await api('GET', '/api/people')).json.items
      ?.some((i) => i.name === 'Budi REST'), true, 'REST GET people berisi');
    eq((await api('POST', '/api/groups',
      { name: 'Tim REST', members: ['Budi REST'] })).status, 201,
      'REST POST groups 201');
    eq((await api('GET', '/api/groups')).json.items
      ?.some((i) => i.name === 'Tim REST'), true, 'REST GET groups berisi');
    const tracking = await api('POST', '/api/tracking',
      { title: 'Paket REST', note: 'cek' });
    eq(tracking.status, 201, 'REST POST tracking 201');
    const patched = await api('PATCH', `/api/tracking/${tracking.json.item.id}`,
      { status: 'done', note: 'sampai' });
    eq(patched.json.item?.status, 'done', 'REST PATCH tracking done');
    eq((await api('GET', '/api/tracking?status=done')).json.items?.length >= 1,
      true, 'REST GET tracking filter status');
    eq((await api('POST', '/api/feed/prompt', { prompt: 'fokus uji REST' }))
      .json.prompt, 'fokus uji REST', 'REST POST feed/prompt');
    eq((await api('GET', '/api/feed/prompt')).json.prompt, 'fokus uji REST',
      'REST GET feed/prompt');
    const cat = await api('GET', '/api/connectors/catalog');
    eq(cat.json.items?.length, 7, 'REST katalog 7 preset');
    eq(cat.json.items?.find((i) => i.id === 'github')?.oauth?.authUrl, null,
      'REST katalog OAuth null tanpa clientId');
    eq((await api('POST', '/api/heartbeat',
      { checklist: ['cek satu', 'cek dua'] })).json.checklist?.length, 2,
      'REST POST heartbeat');
    eq((await api('GET', '/api/heartbeat')).json.checklist,
      ['cek satu', 'cek dua'], 'REST GET heartbeat');
    // OTA: update.json + update.apk di data dir server uji.
    fs.writeFileSync(path.join(data, 'update.json'), JSON.stringify({
      versionCode: 99, versionName: '99.0', apkUrl: '/api/update/apk',
      notes: 'uji OTA' }));
    fs.writeFileSync(path.join(data, 'update.apk'), Buffer.from('PK\x03\x04uji-apk'));
    const upd = await api('GET', '/api/update/check?versionCode=26');
    eq(upd.json.updateAvailable, true, 'REST update/check tersedia');
    eq(upd.json.latest?.versionName, '99.0', 'REST update/check versionName');
    eq((await api('GET', '/api/update/check?versionCode=99'))
      .json.updateAvailable, false, 'REST update/check sudah terbaru');
    const apkRes = await fetch(`${base}/api/update/apk`,
      { headers: { Authorization: `Bearer ${token}` } });
    eq(apkRes.status, 200, 'REST update/apk 200');
    eq(Buffer.from(await apkRes.arrayBuffer()).subarray(0, 2).toString(), 'PK',
      'REST update/apk byte APK');
    const updRoot = await api('GET', '/api/update?versionCode=26');
    eq(updRoot.json.updateAvailable, true, 'REST /api/update info OTA');
    const updJson = await fetch(`${base}/api/update/update.json`,
      { headers: { Authorization: `Bearer ${token}` } });
    eq((await updJson.json())?.versionName, '99.0', 'REST /api/update/update.json mentah');
    const rangeRes = await fetch(`${base}/api/update/apk`,
      { headers: { Authorization: `Bearer ${token}`, Range: 'bytes=2-5' } });
    eq(rangeRes.status, 206, 'REST download Range 206');
    eq(rangeRes.headers.get('content-range')?.startsWith('bytes 2-5/'), true,
      'REST Content-Range benar');
    eq((await rangeRes.arrayBuffer()).byteLength, 4, 'REST Range byte persis 4');
    const badRange = await fetch(`${base}/api/update/apk`,
      { headers: { Authorization: `Bearer ${token}`, Range: 'bytes=9999-' } });
    eq(badRange.status, 416, 'REST Range tidak valid 416');
    // Chat video tanpa provider: error jujur + job failed bisa dicek.
    const chatRes = await fetch(`${base}/chat`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ messages: [{ role: 'user',
        content: 'tolong bikin video telur menari 8 detik rasio 9:16' }], agentMode: true }),
    });
    const chatText = await chatRes.text();
    eq(/TIDAK terkonfigurasi/.test(chatText) && !/"type":"media"/.test(chatText), true,
      'REST chat video tanpa provider error jujur tanpa event media GIF');
    const jobs = await api('GET', '/api/media/jobs');
    eq(jobs.json.items?.some((j) => j.status === 'failed' && j.kind === 'video'), true,
      'REST /api/media/jobs berisi job gagal');
    const jobId = jobs.json.items?.[0]?.id;
    eq((await api('GET', `/api/media/jobs/${jobId}`)).json.item?.id, jobId,
      'REST /api/media/jobs/:id status');
    // Voice note simpan + daftar + unduh; TTS tanpa key 501 jujur.
    const voice = await api('POST', '/api/voice/note', {
      name: 'catatan suara', mime: 'audio/mp4', durationSec: 3,
      dataBase64: Buffer.from('fake-audio-bytes').toString('base64') });
    eq(voice.status, 201, 'REST POST voice/note 201');
    eq(/^voice\/.+\.m4a$/.test(voice.json.item?.path || ''), true,
      'REST voice/note path voice/*.m4a');
    eq((await api('GET', '/api/voice/notes')).json.items?.length, 1,
      'REST GET voice/notes 1 item');
    const dl = await fetch(base + voice.json.item.url,
      { headers: { Authorization: `Bearer ${token}` } });
    eq(Buffer.from(await dl.arrayBuffer()).toString(), 'fake-audio-bytes',
      'REST files/download byte voice persis');
    const tts = await api('POST', '/api/voice/tts', { text: 'halo' });
    eq(tts.status, 501, 'REST voice/tts tanpa key 501');
    eq(tts.json.fallback, 'android-tts', 'REST voice/tts fallback Android jujur');
    const push = await api('POST', '/api/push/register',
      { token: 'token-uji-123', platform: 'android' });
    eq(push.json.registered, true, 'REST push/register terdaftar');
    eq(push.json.fcmConfigured, false,
      'REST push/register fcmConfigured false tanpa server key');
    const health2 = await (await fetch(`${base}/health`)).json();
    eq(health2.counts?.people, 1, 'REST health counts.people 1');
    eq(health2.counts?.pushTokens, 1, 'REST health counts.pushTokens 1');
    eq(health2.counts?.voiceNotes, 1, 'REST health counts.voiceNotes 1');
  } catch (e) {
    console.log('GAGAL: REST v24 exception', e.message, log.slice(-500));
    fail++;
  } finally {
    srv.kill('SIGTERM');
    await sleep(300);
    try { srv.kill('SIGKILL'); } catch { /* sudah mati */ }
    fs.rmSync(data, { recursive: true, force: true });
  }
}


// 25.0 SSE keepalive HTTP nyata: mock Agnes tertunda, progress/ping harus
// tiba sebelum hasil; koneksi putus di tengah -> job tetap selesai +
// notifikasi long-poll (hasil tidak hilang).
{
  const http = await import('node:http');
  const { spawn } = await import('node:child_process');
  const fs = await import('node:fs');
  const os = await import('node:os');
  const path = await import('node:path');
  const { fileURLToPath } = await import('node:url');
  const here = path.dirname(fileURLToPath(import.meta.url));
  const mp4 = Buffer.concat([Buffer.from([0,0,0,24]), Buffer.from('ftypisom'),
    Buffer.alloc(64, 9)]);
  let submitAt = 0;
  const mock = http.createServer((req, res) => {
    const u = new URL(req.url, 'http://127.0.0.1');
    const json = (code, obj) => { res.writeHead(code, {'Content-Type':'application/json'});
      res.end(JSON.stringify(obj)); };
    if (req.method === 'POST' && u.pathname === '/v1/videos') {
      let body=''; req.on('data',(d)=>{body+=d;}); req.on('end',()=>{
        submitAt = Date.now();
        json(200, { video_id: 'vid-lambat', status: 'queued', progress: 0 });
      });
      return;
    }
    if (req.method === 'GET' && u.pathname === '/agnesapi') {
      if (Date.now() - submitAt < 2500) {
        return json(200, { status: 'processing', progress: 40 });
      }
      return json(200, { status: 'completed', progress: 100, seconds: '5',
        url: `http://127.0.0.1:${mock.address().port}/hasil.mp4` });
    }
    if (req.method === 'GET' && u.pathname === '/hasil.mp4') {
      res.writeHead(200, {'Content-Type':'video/mp4'}); return res.end(mp4);
    }
    json(404, { error: 'tidak dikenal' });
  });
  await new Promise((r) => mock.listen(0, '127.0.0.1', r));
  const data = fs.mkdtempSync(path.join(os.tmpdir(), 'agen-unit-sse-'));
  const port = 19500 + (process.pid % 400);
  const base = `http://127.0.0.1:${port}`;
  const token = 'unit-sse-token';
  const srv = spawn('node', [path.join(here, 'server.mjs')], {
    env: { ...process.env, AGEN_IMPORT_ONLY: '', MOCK_MODEL: '1', API_KEY: '',
      PORT: String(port), DATA_DIR: data, ENV_FILE: path.join(data, '.env'),
      PAIRING_TOKEN: token, HOST: '127.0.0.1',
      MEDIA_API_BASE: `http://127.0.0.1:${mock.address().port}/v1`,
      MEDIA_API_KEY: 'kunci-sse-uji', MEDIA_MODEL: 'agnes-video-2.5-flash',
      MEDIA_VIDEO_MODEL: 'agnes-video-2.5-flash', MEDIA_IMAGE_MODEL: '',
      MEDIA_VIDEO_POLL_MS: '400', MEDIA_VIDEO_QUEUE_DELAY_MS: '200',
      MEDIA_VIDEO_TIMEOUT_MS: '20000', SSE_KEEPALIVE_MS: '300',
      ALLOW_PROCEDURAL_VIDEO: '', REQUIRE_MEDIA_PROVIDER: '' },
    stdio: ['ignore', 'pipe', 'pipe'],
  });
  let log = '';
  srv.stdout.on('data', (d) => { log += d; });
  srv.stderr.on('data', (d) => { log += d; });
  const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
  try {
    let health = null;
    for (let i = 0; i < 60 && !health; i++) {
      try { const r = await fetch(`${base}/health`); if (r.ok) health = await r.json(); }
      catch { /* belum hidup */ }
      if (!health) await sleep(200);
    }
    eq(health?.media?.provider, 'Agnes', '25 SSE health media Agnes');
    eq(health?.media?.videoModel, 'agnes-video-2.5-flash', '25 SSE health model video');
    // 1) Koneksi utuh: progress/ping sebelum media.
    const t0 = Date.now();
    const res = await fetch(`${base}/chat`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ messages: [{ role: 'user',
        content: 'tolong bikin video naga lambat 5 detik' }], agentMode: true }),
    });
    const text = await res.text();
    const elapsed = Date.now() - t0;
    const events = text.split(/\r?\n/).filter((l) => l.startsWith('data:'))
      .map((l) => { try { return JSON.parse(l.slice(5).trim()); } catch { return null; } })
      .filter(Boolean);
    const mediaIdx = events.findIndex((e) => e.type === 'media');
    const progBefore = events.slice(0, mediaIdx).filter((e) => e.type === 'progress');
    eq(elapsed >= 2000, true, '25 SSE hasil memang tertunda >=2 dtk');
    eq(mediaIdx > 0, true, '25 SSE event media tiba sesudah progres');
    eq(progBefore.length >= 3, true,
      '25 SSE progress/ping keepalive >=3 sebelum hasil (tidak diam)');
    eq(progBefore.some((e) => e.ping === true), true, '25 SSE ada ping keepalive');
    eq(events[mediaIdx]?.badge, 'MP4 Agnes agnes-video-2.5-flash',
      '25 SSE badge MP4 Agnes');
    // 2) Koneksi putus di tengah poll: job tetap selesai + notifikasi.
    const ctl = new AbortController();
    const p2 = fetch(`${base}/chat`, {
      method: 'POST', signal: ctl.signal,
      headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ messages: [{ role: 'user',
        content: 'bikin video putus koneksi uji' }], agentMode: true }),
    }).then((r) => r.text()).catch(() => '');
    await sleep(700);
    ctl.abort();
    await p2;
    let doneJob = null;
    for (let i = 0; i < 50 && !doneJob; i++) {
      const r = await fetch(`${base}/api/media/jobs`,
        { headers: { Authorization: `Bearer ${token}` } });
      const j = await r.json().catch(() => ({}));
      doneJob = (j.items || []).find((x) => x.prompt.includes('putus koneksi')
        && x.status === 'done');
      if (!doneJob) await sleep(300);
    }
    eq(Boolean(doneJob?.path?.endsWith('.mp4')), true,
      '25 job media tetap selesai walau chat putus');
    const notif = await (await fetch(`${base}/api/notifications`,
      { headers: { Authorization: `Bearer ${token}` } })).json();
    eq((notif.items || []).some((n) => n.kind === 'media-done'), true,
      '25 notifikasi long-poll saat media selesai sesudah putus');
  } catch (e) {
    console.log('GAGAL: SSE 25 exception', e.message, log.slice(-500));
    fail++;
  } finally {
    srv.kill('SIGTERM');
    await sleep(300);
    try { srv.kill('SIGKILL'); } catch { /* sudah mati */ }
    mock.close();
    fs.rmSync(data, { recursive: true, force: true });
  }
}


// 26.1 NVIDIA fallback ketiga + You.com parse + avatar alias APK lama
{
  const saved = { ...process.env };
  process.env.API_KEY = 'k-utama-uji';
  process.env.FALLBACK_MODEL_BASE = 'https://api.quotum.org/v1';
  process.env.FALLBACK_MODEL = 'quotum-model';
  process.env.FALLBACK_API_KEY = 'k-quotum-uji';
  process.env.NVIDIA_API_KEY = 'k-nvidia-uji';
  delete process.env.NVIDIA_MODEL; delete process.env.NVIDIA_BASE_URL;
  delete process.env.FALLBACK2_MODEL_BASE; delete process.env.FALLBACK3_MODEL_BASE;
  const chain = providerChain();
  eq(chain.map((x) => x.name), ['nvidia', 'fallback', 'primary'],
    '26 rantai Inferaft->Quotum->NVIDIA (ketiga)');
  eq(chain[0].endpoint, 'https://integrate.api.nvidia.com/v1/chat/completions',
    '26 endpoint NVIDIA NIM');
  eq(chain[0].model, 'minimaxai/minimax-m3.1-flash', '26.1 model NVIDIA default Minimax Flash');
  process.env.NVIDIA_MODEL = 'z-ai/glm-5.3-flash';
  eq(providerChain()[0].model, 'z-ai/glm-5.3-flash', '26 model NVIDIA pilihan GLM');
  eq(JSON.stringify(nvidiaStatus()).includes('k-nvidia-uji'), false,
    '26 status NVIDIA tidak membocorkan key');
  eq(nvidiaStatus().models.length, 3, '26 tiga model NVIDIA');
  delete process.env.NVIDIA_API_KEY;
  eq(providerChain().map((x) => x.name), ['fallback', 'primary'],
    '26 tanpa key NVIDIA tidak masuk rantai');
  process.env.YOU_API_KEY = 'k-you-uji';
  eq(searchStatus().youConfigured, true, '26 You.com terkonfigurasi dari env');
  eq(JSON.stringify(searchStatus()).includes('k-you-uji'), false,
    '26 status search tidak membocorkan key');
  const lines = parseYouResults({ results: { web: [
    { title: 'Judul', url: 'https://contoh.id', description: 'isi' }] } });
  eq(lines[0].includes('Judul') && lines[0].includes('https://contoh.id'), true,
    '26 parse hasil You.com');
  // Avatar: payload APK lama {mime,base64,dataUrl} harus diterima (akar 400).
  const jpeg = Buffer.from([0xff,0xd8,0xff,0xe0,0,0x10,0x4a,0x46,0x49,0x46,0,1,0xff,0xd9]);
  const meta = saveAvatar({ mime: 'image/jpeg',
    base64: jpeg.toString('base64'),
    dataUrl: 'data:image/jpeg;base64,' + jpeg.toString('base64') });
  eq(meta.contentType, 'image/jpeg', '26 avatar alias APK lama diterima');
  const meta2 = saveAvatar({ contentType: 'image/png',
    dataBase64: jpeg.toString('base64') });
  eq(meta2.contentType, 'image/jpeg',
    '26 avatar label tipe bohong dikoreksi magic bytes, bukan 400');
  for (const k of Object.keys(process.env)) if (!(k in saved)) delete process.env[k];
  Object.assign(process.env, saved);
}

// 26.1 timeout/budget + Minimax default + circuit-breaker + error ramah
{
  const http = await import('node:http');
  const saved = { ...process.env };
  // Migrasi Kimi lama -> Minimax; pilihan eksplisit dihormati.
  process.env.NVIDIA_MODEL = 'moonshotai/kimi-k3.1-pro';
  delete process.env.NVIDIA_MODEL_EXPLICIT;
  eq(effectiveNvidiaModel(), 'minimaxai/minimax-m3.1-flash',
    '26.1 Kimi .env lama bermigrasi ke Minimax');
  process.env.NVIDIA_MODEL_EXPLICIT = '1';
  eq(effectiveNvidiaModel(), 'moonshotai/kimi-k3.1-pro',
    '26.1 Kimi pilihan eksplisit dihormati');
  delete process.env.NVIDIA_MODEL; delete process.env.NVIDIA_MODEL_EXPLICIT;
  eq(providerTimeoutMs({ name: 'primary' }), 20_000, '26.1 timeout utama 20 dtk');
  eq(providerTimeoutMs({ name: 'fallback' }), 15_000, '26.1 timeout cadangan 15 dtk');
  eq(providerTimeoutMs({ name: 'nvidia' }), 60_000, '26.1 timeout NVIDIA 25 dtk');
  eq(modelTotalBudgetMs(), 150_000, '26.1 budget total 75 dtk');
  eq(friendlyProviderError({ name: 'primary' }, 403,
    '{"error":{"code":"invalid_origin","message":"x"}}'),
    'utama ditolak provider (403)', '26.1 error invalid_origin ringkas tanpa JSON');
  eq(friendlyProviderError({ name: 'nvidia' }, 0, 'timeout upstream'),
    'NVIDIA tidak menjawab (timeout)', '26.1 error timeout NVIDIA ringkas');

  // Integrasi mock: cadangan 403 invalid_origin -> NVIDIA hang sekali
  // (timeout pendek) -> retry NVIDIA menjawab. Panggilan kedua: cadangan
  // yang sakit DILEWATI (hit tidak bertambah), NVIDIA langsung menjawab.
  let fbHits = 0; let nvHits = 0;
  const sse = (res, text) => {
    res.writeHead(200, { 'Content-Type': 'text/event-stream' });
    res.end(`data: ${JSON.stringify({ choices: [{ delta: { content: text } }] })}\n\ndata: [DONE]\n\n`);
  };
  const mock = http.createServer((req, res) => {
    let body = ''; req.on('data', (d) => { body += d; });
    req.on('end', () => {
      if (req.url.startsWith('/fb/')) {
        fbHits++;
        res.writeHead(403, { 'Content-Type': 'application/json' });
        return res.end(JSON.stringify({ error: { code: 'invalid_origin',
          message: 'This action must originate from the application.' } }));
      }
      nvHits++;
      if (nvHits === 1) return; // hang: tidak pernah menjawab -> timeout
      return sse(res, 'Halo dari Minimax');
    });
  });
  await new Promise((r) => mock.listen(0, '127.0.0.1', r));
  const port = mock.address().port;
  try {
    delete process.env.API_KEY;
    process.env.FALLBACK_MODEL_BASE = `http://127.0.0.1:${port}/fb/v1`;
    process.env.FALLBACK_MODEL = 'model-cadangan';
    process.env.FALLBACK_API_KEY = 'k-fb';
    delete process.env.FALLBACK2_MODEL_BASE; delete process.env.FALLBACK3_MODEL_BASE;
    process.env.NVIDIA_API_KEY = 'k-nv';
    process.env.NVIDIA_BASE_URL = `http://127.0.0.1:${port}/nv/v1`;
    delete process.env.NVIDIA_MODEL;
    process.env.NVIDIA_TIMEOUT_MS = '600';
    process.env.MODEL_RETRY_DELAY_MS = '10';
    const t0 = Date.now();
    const r1 = await callModel([{ role: 'user', content: 'halo' }], () => {}, null);
    eq(r1.text, 'Halo dari Minimax', '26.1 retry NVIDIA sesudah timeout menjawab');
    eq(r1.provider, 'nvidia', '26.1 provider penjawab NVIDIA');
    eq([fbHits, nvHits], [0, 2], '26.2 NVIDIA pertama dua kali (retry GLM), cadangan tidak disentuh');
    eq(Date.now() - t0 < 5_000, true, '26.1 tidak menggantung (timeout pendek)');
    eq(providerSickRemainingMs(providerChain().find((x) => x.name === 'fallback')), 0,
      '26.2 cadangan belum dicoba, belum sakit');
    const r2 = await callModel([{ role: 'user', content: 'halo lagi' }], () => {}, null);
    eq(r2.text, 'Halo dari Minimax', '26.1 panggilan kedua tetap dijawab');
    eq(fbHits, 0, '26.2 NVIDIA menjawab, cadangan tetap tidak disentuh');
    // Semua gagal -> error akhir ringkas, tanpa JSON mentah.
    process.env.NVIDIA_TIMEOUT_MS = '300';
    nvHits = 0;
    // paksa NVIDIA gagal terus: tutup mock sesudah ini tidak bisa; pakai
    // base ke port mati untuk NVIDIA + cadangan sakit dilewati.
    process.env.NVIDIA_BASE_URL = 'http://127.0.0.1:1/v1';
    let errMsg = '';
    try { await callModel([{ role: 'user', content: 'halo' }], () => {}, null); }
    catch (e) { errMsg = e.message; }
    eq(errMsg.includes('{'), false, '26.1 error akhir tanpa JSON mentah');
    eq(/cadangan ditolak provider \(403\)/.test(errMsg) && /NVIDIA tidak terhubung/.test(errMsg), true,
      '26.1 error akhir Bahasa Indonesia ringkas');
  } finally {
    mock.closeAllConnections?.();
    await new Promise((r) => mock.close(r));
    for (const k of Object.keys(process.env)) if (!(k in saved)) delete process.env[k];
    Object.assign(process.env, saved);
  }
}

if (fail) { console.error(`${fail} unit test GAGAL`); process.exit(1); }
console.log('SEMUA UNIT TEST 26.2 LULUS');
