// _patch_ui3.mjs — corrige imports/assinaturas da auditoria (lote 2).
import fs from 'node:fs';
const jt = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/';
const rd = (p) => { const r = fs.readFileSync(jt + p, 'utf8'); return [r, r.includes('\r\n')]; };
const wr = (p, s, crlf) => fs.writeFileSync(jt + p, crlf ? s.split('\n').join('\r\n') : s);

// 1) graphicsLayer: pacote certo
{
  const [s0, crlf] = rd('TelasDescobrirCelular.kt');
  let s = s0.split('\r\n').join('\n');
  s = s.split('import androidx.compose.ui.draw.graphicsLayer').join('import androidx.compose.ui.graphics.graphicsLayer');
  wr('TelasDescobrirCelular.kt', s, crlf);
  console.log('graphicsLayer import ok');
}

// 2) transitionSpec canônico: fadeIn+slide togetherWith fadeOut+slide
{
  const [s0, crlf] = rd('MainActivity.kt');
  let s = s0.split('\r\n').join('\n');
  const oldA = `(slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() } + fadeIn(tween(220)))
                        .using(slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() } + fadeOut(tween(150)))`;
  const oldB = `(slideInHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() } + fadeIn(tween(220)))
                        .using(slideOutHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() } + fadeOut(tween(150)))`;
  const novo = `(fadeIn(tween(220)) + slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() }) togetherWith (fadeOut(tween(150)) + slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() })`;
  let n = 0;
  for (const o of [oldA, oldB]) if (s.includes(o)) { s = s.split(o).join(novo); n++; }
  wr('MainActivity.kt', s, crlf);
  console.log('transitionSpec: ' + n);
}