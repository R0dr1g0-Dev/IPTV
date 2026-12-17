// _tg_foto.mjs — manda FOTO com legenda (UTF-8 garantido via node, sem camada bash).
// Uso: node docs/_tg_foto.mjs <foto.png> <legenda.txt> [--html]
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
const [foto, capFile] = process.argv.slice(2);
const html = process.argv.includes('--html');
const cap = fs.readFileSync(capFile, 'utf8').trim();
const args = ['-s', 'https://api.telegram.org/bot9245876974:AAHjgCG6I_wDps3vdUQth-9dB98GfxUKpEc/sendPhoto',
  '-F', 'chat_id=1063084889', '-F', 'photo=@' + foto];
if (html) args.push('-F', 'parse_mode=HTML');
args.push('--form-string', 'caption=' + cap);
const out = execFileSync('curl', args, { encoding: 'utf8' });
const j = JSON.parse(out);
if (j.ok) fs.rmSync('C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/_tmp/.drael_typing', { force: true });
console.log(j.ok ? 'foto ok, msg ' + j.result.message_id : 'ERRO: ' + j.description);