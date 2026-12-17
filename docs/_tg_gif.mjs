// _tg_gif.mjs — manda GIF/vídeo com legenda (sendAnimation; UTF-8 via node).
// Uso: node docs/_tg_gif.mjs <arquivo.gif|mp4> <legenda.txt> [--html]
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
const [midia, capFile] = process.argv.slice(2);
const html = process.argv.includes('--html');
const cap = fs.readFileSync(capFile, 'utf8').trim();
const args = ['-s', 'https://api.telegram.org/bot9245876974:AAHjgCG6I_wDps3vdUQth-9dB98GfxUKpEc/sendAnimation',
  '-F', 'chat_id=1063084889', '-F', 'animation=@' + midia];
if (html) args.push('-F', 'parse_mode=HTML');
args.push('--form-string', 'caption=' + cap);
const out = execFileSync('curl', args, { encoding: 'utf8' });
const j = JSON.parse(out);
if (j.ok) fs.rmSync('C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/_tmp/.drael_typing', { force: true });
console.log(j.ok ? 'gif ok, msg ' + j.result.message_id : 'ERRO: ' + j.description);