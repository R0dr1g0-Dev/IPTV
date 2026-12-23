// _aguarda_tg.mjs — vigia as RESPOSTAS do Rodrigo no Telegram.
// Baseline: engole o backlog; depois imprime cada mensagem nova do chat como
// "TG> <texto>". MÍDIA (foto/vídeo/gif/doc): baixa p/ _tmp/ e imprime o caminho.
// Log COMPARTILHADO: tudo que sai também vai p/ _tmp/tg_watcher.log — qualquer
// terminal/sessão lê de lá. Offset persistido: reiniciar não repete backlog.
import fs from 'node:fs';
const TOKEN = '9245876974:AAHjgCG6I_wDps3vdUQth-9dB98GfxUKpEc';
const CHAT = '1063084889';
const api = (m) => `https://api.telegram.org/bot${TOKEN}/${m}`;
const TMPDIR = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/_tmp/';

// P1 — trava de instância única: 2 watchers no getUpdates = 409 e offset perdido.
const LOCKF = TMPDIR + '.tg_watcher.lock';
try {
  if (fs.existsSync(LOCKF)) {
    const pidLock = parseInt(fs.readFileSync(LOCKF, 'utf8').trim(), 10);
    let vivo = false;
    try { process.kill(pidLock, 0); vivo = pidLock !== process.pid; } catch {}
    if (vivo) { console.log('TG-watcher: ja ha uma instancia viva, saindo'); process.exit(0); }
  }
} catch {}
fs.writeFileSync(LOCKF, String(process.pid));
setInterval(() => { try { fs.writeFileSync(LOCKF, String(process.pid)); } catch {} }, 20_000);
process.on('exit', () => { try { fs.rmSync(LOCKF, { force: true }); } catch {} });

let offset = 0;
let baseline = false;
const FLAG = TMPDIR + '.drael_typing';
const LOGF = TMPDIR + 'tg_watcher.log';
const OFFF = TMPDIR + '.tg_offset.json';
const out = (s) => { console.log(s); try { fs.appendFileSync(LOGF, s + '\n'); } catch {} };
try { offset = JSON.parse(fs.readFileSync(OFFF, 'utf8')).offset || 0; } catch {}
const saveOffset = () => { try { fs.writeFileSync(OFFF, JSON.stringify({ offset })); } catch {} };

// "está digitando…": flag + heartbeat a cada 4 s enquanto o Drael trabalha.
// A flag é criada quando chega msg nova e apagada quando o Drael responde (avisa.sh).
async function typing() {
  try { await fetch(`${api('sendChatAction')}?chat_id=${CHAT}&action=typing`); } catch {}
}
// Flag expira: se o Drael nao respondeu em 90 s (ex.: aguardando o terminal),
// o "digitando" some sozinho em vez de ficar eternamente ligado.
// Par terminal<->TG: flag ligada = "Pensando | Executando" aqui; apagada = "Pronto".
let flagLigada = false;
setInterval(() => {
  let on = false;
  try { on = fs.existsSync(FLAG); } catch {}
  if (on && !flagLigada) out('Pensando | Executando');
  if (!on && flagLigada) out('Pronto | Aguardando TG');
  flagLigada = on;
  if (!on) return;
  try {
    const age = Date.now() - fs.statSync(FLAG).mtimeMs;
    if (age > 90_000) { fs.rmSync(FLAG, { force: true }); return; }
    typing();
  } catch {}
}, 2000);

async function poll() {
  try {
    // P4 — abort em 30 s: rede caída não pode travar o loop de 25 s.
    const ctl = new AbortController();
    const tm = setTimeout(() => ctl.abort(), 30_000);
    const r = await fetch(`${api('getUpdates')}?offset=${offset}&timeout=25&allowed_updates=${encodeURIComponent('message')}`, { signal: ctl.signal });
    clearTimeout(tm);
    const j = await r.json();
    for (const u of (j.result || [])) {
      offset = Math.max(offset, u.update_id + 1);
      saveOffset();
      const m = u.message;
      if (!m || m.chat.id != CHAT) continue;
      const txt = (m.text || m.caption || '').replace(/\s+/g, ' ').trim();
      if (txt.startsWith('/')) continue; // /start e afins = ruído
      fs.writeFileSync(FLAG, String(Date.now())); // liga o "digitando…"
      typing();
      let midia = null;
      if (m.photo) midia = { kind: 'foto', id: m.photo[m.photo.length - 1].file_id, ext: 'jpg' };
      else if (m.video) midia = { kind: 'video', id: m.video.file_id, ext: 'mp4' };
      else if (m.video_note) midia = { kind: 'video_note', id: m.video_note.file_id, ext: 'mp4' };
      else if (m.animation) midia = { kind: 'gif', id: m.animation.file_id, ext: 'mp4' };
      else if (m.sticker) midia = { kind: 'sticker', id: m.sticker.file_id, ext: 'webp' };
      else if (m.voice || m.audio || m.voice_note) midia = { kind: 'audio', id: (m.voice || m.audio || m.voice_note).file_id, ext: 'ogg' };
      else if (m.document) midia = { kind: 'doc', id: m.document.file_id, ext: (m.document.file_name || 'bin').split('.').pop() };
      if (midia) {
        try {
          const g = await (await fetch(`${api('getFile')}?file_id=${midia.id}`)).json();
          if (!g.ok) throw new Error(g.description || 'getFile falhou');
          const fp = g.result.file_path;
          const buf = Buffer.from(await (await fetch(`https://api.telegram.org/file/bot${TOKEN}/${fp}`)).arrayBuffer());
          const dest = `${TMPDIR}tg_${midia.kind}_${midia.id.slice(-10)}.${midia.ext}`;
          fs.writeFileSync(dest, buf);
          out(`TG> [${midia.kind}] ${dest}${txt ? ' · ' + txt : ''}`);
          continue;
        } catch (e) { out(`TG> [midia-ERRO ${e.message}] ${txt}`); }
      }
      out(`TG> ${txt || '[midia/sem texto]'}`);
    }
    if (!baseline && (j.result || []).length) { baseline = true; out(`TG-baseline: pronto (offset=${offset})`); }
  } catch { /* rede fora / abort — backoff e tenta de novo */ await new Promise(r => setTimeout(r, 2000)); }
}

out('TG-watcher: ok');
while (true) await poll();