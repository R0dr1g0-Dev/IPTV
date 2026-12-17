import fs from 'node:fs';
const p = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/avisa.sh';
let s = fs.readFileSync(p, 'utf8');
if (s.includes('AVISA_FOTO')) { console.log('ja tinha'); process.exit(0); }
const old = 'TMP="$(dirname "$0")/.avisa_msg.tmp"';
const neu = [
  'TMP="$(dirname "$0")/.avisa_msg.tmp"',
  '# AVISA_FOTO=caminho.png → manda a FOTO; a mensagem (1º arg) vira legenda',
  'if [ -n "$AVISA_FOTO" ] && [ -f "$AVISA_FOTO" ]; then',
  '  curl -s "https://api.telegram.org/bot${TOKEN}/sendPhoto" -F chat_id="${CHAT}" -F photo="@${AVISA_FOTO}" -F caption="$MSG"',
  '  echo',
  '  exit 0',
  'fi',
].join('\n');
if (!s.includes(old)) { console.log('ancora nao achou'); process.exit(1); }
s = s.replace(old, neu);
fs.writeFileSync(p, s);
console.log('avisa.sh: AVISA_FOTO ok');