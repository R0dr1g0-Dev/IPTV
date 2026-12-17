// _aguarda_tg.mjs — vigia as RESPOSTAS do Rodrigo no Telegram.
// Baseline: engole o backlog; depois imprime cada mensagem nova do chat como
// "TG> <texto>". MÍDIA (foto/vídeo/gif/doc): baixa p/ _tmp/ e imprime o caminho.
import fs from 'node:fs';
const TOKEN = '9245876974:AAHjgCG6I_wDps3vdUQth-9dB98GfxUKpEc';
const CHAT = '1063084889';
const api = (m) => `https://api.telegram.org/bot${TOKEN}/${m}`;
const TMPDIR = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/_tmp/';

let offset = 0;
let baseline = false;

async function poll() {
  try {
    const r = await fetch(`${api('getUpdates')}?offset=${offset}&timeout=25&allowed_updates=${encodeURIComponent('message')}`);
    const j = await r.json();
    for (const u of (j.result || [])) {
      offset = Math.max(offset, u.update_id + 1);
      const m = u.message;
      if (!m || m.chat.id != CHAT) continue;
      if (!baseline) continue; // backlog inicial: só marca posição
      const txt = (m.text || m.caption || '').replace(/\s+/g, ' ').trim();
      if (txt.startsWith('/')) continue; // /start e afins = ruído
      let midia = null;
      if (m.photo) midia = { kind: 'foto', id: m.photo[m.photo.length - 1].file_id, ext: 'jpg' };
      else if (m.video) midia = { kind: 'video', id: m.video.file_id, ext: 'mp4' };
      else if (m.animation) midia = { kind: 'gif', id: m.animation.file_id, ext: 'mp4' };
      else if (m.document) midia = { kind: 'doc', id: m.document.file_id, ext: (m.document.file_name || 'bin').split('.').pop() };
      if (midia) {
        try {
          const g = await (await fetch(`${api('getFile')}?file_id=${midia.id}`)).json();
          const fp = g.result.file_path;
          const buf = Buffer.from(await (await fetch(`https://api.telegram.org/file/bot${TOKEN}/${fp}`)).arrayBuffer());
          const out = `${TMPDIR}tg_${midia.kind}_${midia.id.slice(-10)}.${midia.ext}`;
          fs.writeFileSync(out, buf);
          console.log(`TG> [${midia.kind}] ${out}${txt ? ' · ' + txt : ''}`);
          continue;
        } catch { /* cai no texto abaixo */ }
      }
      console.log(`TG> ${txt || '[midia/sem texto]'}`);
    }
    if (!baseline && (j.result || []).length) { baseline = true; console.log(`TG-baseline: backlog engolido (offset=${offset})`); }
  } catch { /* rede fora — tenta de novo */ }
}

console.log('TG-watcher: ok');
while (true) await poll();