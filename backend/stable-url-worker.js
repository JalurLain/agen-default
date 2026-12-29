// Agen Default — Worker proxy URL stabil (P1 tanpa domain sendiri).
// Deploy: agen-default.example.workers.dev (akun Cloudflare pengguna).
// Backend server mendaftarkan URL quick-tunnel terkini via POST /__register
// (Bearer REGISTER_SECRET, disimpan di KV). Semua request lain diteruskan
// apa adanya (termasuk SSE /chat dan header Authorization pairing) ke origin
// terdaftar. Pairing token tetap diperiksa backend, bukan Worker ini.
// Bindings: KV namespace ORIGIN_KV, secret REGISTER_SECRET.
export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname === '/__register' && request.method === 'POST') {
      const auth = request.headers.get('authorization') || '';
      if (!env.REGISTER_SECRET || auth !== `Bearer ${env.REGISTER_SECRET}`) {
        return Response.json({ ok: false, error: 'unauthorized' }, { status: 401 });
      }
      let body;
      try { body = await request.json(); } catch {
        return Response.json({ ok: false, error: 'body JSON tidak valid' }, { status: 400 });
      }
      let origin;
      try { origin = new URL(String(body.url || '')); } catch {
        return Response.json({ ok: false, error: 'url tidak valid' }, { status: 400 });
      }
      if (origin.protocol !== 'https:' || !origin.hostname.endsWith('.trycloudflare.com')) {
        return Response.json({ ok: false, error: 'origin harus https *.trycloudflare.com' }, { status: 400 });
      }
      await env.ORIGIN_KV.put('origin', origin.origin);
      return Response.json({ ok: true, origin: origin.origin });
    }
    if (url.pathname === '/__origin') {
      const origin = await env.ORIGIN_KV.get('origin');
      return Response.json({ ok: Boolean(origin), origin: origin || null });
    }
    const origin = await env.ORIGIN_KV.get('origin');
    if (!origin) {
      return Response.json(
        { ok: false, error: 'Backend belum terdaftar (tunnel server belum jalan / belum register)' },
        { status: 503 });
    }
    const target = new URL(url.pathname + url.search, origin);
    const headers = new Headers(request.headers);
    headers.delete('host');
    const init = { method: request.method, headers, redirect: 'manual' };
    if (!['GET', 'HEAD'].includes(request.method)) init.body = request.body;
    try {
      const res = await fetch(target, init);
      const out = new Headers(res.headers);
      out.set('x-agen-default-origin', origin);
      return new Response(res.body, { status: res.status, headers: out });
    } catch (e) {
      return Response.json(
        { ok: false, error: `Origin backend tidak terjangkau: ${e.message}`, origin },
        { status: 502 });
    }
  },
};
