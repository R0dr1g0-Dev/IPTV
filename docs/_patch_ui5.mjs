// _patch_ui5.mjs — fecha as 3 últimas correções da auditoria.
import fs from 'node:fs';
const jt = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/';
const rd = (p) => { const r = fs.readFileSync(jt + p, 'utf8'); return [r, r.includes('\r\n')]; };
const wr = (p, s, crlf) => fs.writeFileSync(jt + p, crlf ? s.split('\n').join('\r\n') : s);
const log = [];

// 8) "✔" texto → ícone Material (grade de ícones do app)
{
  const [s0, crlf] = rd('TelaDetalhesMidia.kt');
  let s = s0.split('\r\n').join('\n');
  const re = /Text\("[^"]{1,3}", color = Color\.Green, fontSize = 20\.sp\)/;
  const n = s.search(re);
  s = s.replace(re, 'Icon(Icons.Filled.Check, contentDescription = "Assistido", tint = Color(0xFF66BB6A), modifier = Modifier.size(20.dp))');
  if (n >= 0 && !s.includes('import androidx.compose.material.icons.Icons') && !s.includes('import androidx.compose.material.icons.filled.Check'))
    s = s.replace(/(^import [^\n]+\n)/m, '$1import androidx.compose.material.icons.Icons\nimport androidx.compose.material.icons.filled.Check\n');
  wr('TelaDetalhesMidia.kt', s, crlf);
  log.push('check icon: ' + (n >= 0));
}
// 9) dots/bordas brancas fracas → legíveis
{
  const [s0, crlf] = rd('TelaHomeFeed.kt');
  let s = s0.split('\r\n').join('\n');
  const a = `Color.White.copy(alpha = 0.4f)`;
  const n = s.split(a).length - 1;
  s = s.split(a).join(`Color.White.copy(alpha = 0.55f)`);
  // 10) sombra de texto no número gigante: fora (hierarquia = tamanho/cor)
  const b = `shadow = Shadow(color = Color.Black.copy(alpha = 0.5f), blurRadius = 8f, offset = Offset(2f, 3f))`;
  const n2 = s.split(b).length - 1;
  s = s.split(b).join(`shadow = Shadow.None`);
  wr('TelaHomeFeed.kt', s, crlf);
  log.push('home dot/sombra: ' + n + '/' + n2);
}
{
  const [s0, crlf] = rd('TelasListasBusca.kt');
  let s = s0.split('\r\n').join('\n');
  const a = `Color.White.copy(alpha = 0.3f)`;
  const n = s.split(a).length - 1;
  s = s.split(a).join(`Color.White.copy(alpha = 0.45f)`);
  wr('TelasListasBusca.kt', s, crlf);
  log.push('lista borda: ' + n);
}
console.log(log.join('\n'));