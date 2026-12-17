// _aguarda_tg.mjs — vigia as RESPOSTAS do Rodrigo no Telegram.
// Baseline: engole o backlog (update_ids antigos) e depois imprime cada
// mensagem nova do chat 1063084889 como "TG> <texto>" (uma linha por msg).
// O Drael lê isso e EXECUTA com base no que foi digitado.
const TOKEN = '9245876974:AAHjgCG6I_wDps3vdUQth-9dB98GfxUKpEc';
const CHAT = '1063084889';
const api = (m) => `https://api.telegram.org/bot${TOKEN}/${m}`;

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
      const txt = (m.text || m.caption || '[mídia/sem texto]').replace(/\s+/g, ' ').trim();
      if (txt.startsWith('/')) continue; // /start e afins = ruído
      console.log(`TG> ${txt}`);
    }
    if (!baseline && (j.result || []).length) { baseline = true; console.log(`TG-baseline: backlog engolido (offset=${offset})`); }
  } catch { /* rede fora — tenta de novo */ }
}

console.log('TG-watcher: ok');
while (true) await poll();