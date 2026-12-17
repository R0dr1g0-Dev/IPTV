// _patch_ui4.mjs — spec de transição com ContentTransform (sem togetherWith)
// e cor da navbar com lerp + animateFloatAsState (sem animateColorAsState).
import fs from 'node:fs';
const jt = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/';
const rd = (p) => { const r = fs.readFileSync(jt + p, 'utf8'); return [r, r.includes('\r\n')]; };
const wr = (p, s, crlf) => fs.writeFileSync(jt + p, crlf ? s.split('\n').join('\r\n') : s);

{
  const [s0, crlf] = rd('MainActivity.kt');
  let s = s0.split('\r\n').join('\n');
  const a = `(fadeIn(tween(220)) + slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() }) togetherWith (fadeOut(tween(150)) + slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() })`;
  const b = `ContentTransform(
                        targetContentEnter = fadeIn(tween(220)) + slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() },
                        initialContentExit = fadeOut(tween(150)) + slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() }
                    )`;
  const n = s.split(a).length - 1;
  s = s.split(a).join(b);
  if (!s.includes('import androidx.compose.animation.ContentTransform'))
    s = s.replace(/(^import [^\n]+\n)/m, '$1import androidx.compose.animation.ContentTransform\n');
  wr('MainActivity.kt', s, crlf);
  console.log('ContentTransform x' + n);
}
{
  const [s0, crlf] = rd('TelasDescobrirCelular.kt');
  let s = s0.split('\r\n').join('\n');
  const a = `val corBg = animateColorAsState(if (ativo) AmbarPrimario else Color.Transparent, tween(240), label = "navBg")`;
  const b = `val corBg = animateFloatAsState(if (ativo) 1f else 0f, tween(240), label = "navBg")`;
  const n1 = s.split(a).length - 1;
  s = s.split(a).join(b);
  const a2 = `.background(corBg.value)`;
  const b2 = `.background(lerp(Color.Transparent, AmbarPrimario, corBg.value))`;
  const n2 = s.split(a2).length - 1;
  s = s.split(a2).join(b2);
  for (const im of ['androidx.compose.ui.graphics.lerp'])
    if (!s.includes('import ' + im)) s = s.replace(/(^import [^\n]+\n)/m, '$1' + 'import ' + im + '\n');
  s = s.split('import androidx.compose.animation.core.animateColorAsState\n').join('');
  wr('TelasDescobrirCelular.kt', s, crlf);
  console.log('lerp nav: ' + n1 + '/' + n2);
}