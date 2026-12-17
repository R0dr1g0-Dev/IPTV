// mk_cmp_seg.mjs — compara o primeiro segmento direto (node) × via serve.py (T38)
const B = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/docs/_tmp/';
const ws0 = null;
(async () => {
  const r = await fetch('http://soxcl.top/n24db55/rdqatu8/2071.m3u8');
  const txt = await r.text();
  const linhas = txt.split(/\r?\n/).filter((l) => l && l[0] !== '#');
  const seg = linhas[0];
  console.log('seg =', seg.slice(0, 90));
  const abs = new URL(seg, 'http://soxcl.top/n24db55/rdqatu8/2071.m3u8').href;
  const d = await fetch(abs);
  const db = Buffer.from(await d.arrayBuffer());
  const p = await fetch('http://127.0.0.1:8080/proxy/' + encodeURIComponent(abs));
  const pb = Buffer.from(await p.arrayBuffer());
  console.log('direto:', db.length, 'bytes, head =', db.slice(0, 4).toString('hex'), '| ctype =', d.headers.get('content-type'));
  console.log('proxy :', pb.length, 'bytes, head =', pb.slice(0, 4).toString('hex'), '| ctype =', p.headers.get('content-type'));
  console.log('iguais =', Buffer.compare(db, pb) === 0);
})().catch((e) => { console.log('ERR', e.message); process.exit(1); });