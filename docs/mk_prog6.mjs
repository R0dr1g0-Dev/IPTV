// mk_prog6.mjs — registra T38 (proxy streaming, mpegts fallback, hospedagem dupla) no checkpoint
import fs from 'fs';
const P = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/docs/progresso.md';
let s = fs.readFileSync(P, 'utf8');
const b = s;
s = s.replace(
  '> - [ ] Conferir D-Pad e o visual na TV de verdade; ajustar UI com o Rodrigo no aparelho',
  `> - [x] **T38 — proxy unificado + rede de segurança do stream ao vivo (11/12)** — (a) \`M3U.proxied()/proxyFixo()/ehProxy()\`: https (Vercel) → \`/api/proxy?u=\` (função \`webapp/api/proxy.js\` com Range + streaming); LAN (serve.py) → \`/proxy/<url>\`, agora **em streaming de 64 KB** (o mp2t vivo é infinito; antes o \`r.read()\` todo segurava a resposta) com guard de abort; \`window.__forcarProxy\` liga o caminho https em casa. (b) Diagnóstico: os segmentos \`.ts\` do soxcl.top intermitentemente dão 404 (manifest 200) — o \`video/mp2t\` cru nunca cai; então \`tocarMpegts()\` com **mpegts.js 1.7.3** (\`webapp/vendor/mpegts.min.js\`, 218 KB) como fallback do hls.js em erro fatal, e \`loaderProxy\` reescreve playlists/segmentos pro proxy (pegadinha clássica: \`this.stats\` dentro de callbacks soltos do fetch engolia a exceção e o hls esperava para sempre). (c) \`iniciar_lan.bat\` sobe o servidor + abre o navegador. Validado por CDP nos dois caminhos: com proxy forçado o canal toca via mpegts (t=27 s, buffer 27 s); sem proxy o canal toca via hls direto (t=20 s) e o filme mp4 toca nativo. \`_tmp/t38_player_ok.png\`.
> - [ ] Conferir D-Pad e o visual na TV de verdade; ajustar UI com o Rodrigo no aparelho`
);
fs.writeFileSync(P, s);
console.log('ok:', s !== b, '|', s.includes('T38 — proxy unificado'));