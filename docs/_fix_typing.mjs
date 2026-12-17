// _fix_typing.mjs — limpa a flag .drael_typing depois de cada envio (avisa.sh + _tg_*.mjs).
import fs from 'node:fs';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';

// avisa.sh: rm da flag nos 2 ramos
{
  const p = proj + 'avisa.sh';
  let s = fs.readFileSync(p, 'utf8');
  if (!s.includes('.drael_typing')) {
    s = s.replace('  echo\n  exit 0\nfi', '  echo\n  rm -f "$(dirname "$0")/_tmp/.drael_typing"\n  exit 0\nfi');
    s = s.replace('curl -s "https://api.telegram.org/bot${TOKEN}/sendMessage" -d chat_id="${CHAT}" $EXTRA --data-urlencode "text@${TMP}"\necho\nrm -f "$TMP"',
      'curl -s "https://api.telegram.org/bot${TOKEN}/sendMessage" -d chat_id="${CHAT}" $EXTRA --data-urlencode "text@${TMP}"\necho\nrm -f "$(dirname "$0")/_tmp/.drael_typing"\nrm -f "$TMP"');
    fs.writeFileSync(p, s);
    console.log('avisa.sh:', (s.match(/\.drael_typing/g) || []).length, 'limpezas');
  } else console.log('avisa.sh ja tinha');
}

// _tg_foto/gif/video.mjs: rm da flag no fim
for (const f of ['_tg_foto.mjs', '_tg_gif.mjs', '_tg_video.mjs']) {
  const p = proj + 'docs/' + f;
  let s = fs.readFileSync(p, 'utf8');
  if (!s.includes('.drael_typing')) {
    s = s.replace("console.log(j.ok ? ", "if (j.ok) fs.rmSync('C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/_tmp/.drael_typing', { force: true });\nconsole.log(j.ok ? ");
    fs.writeFileSync(p, s);
    console.log(f, 'ok');
  } else console.log(f, 'ja tinha');
}