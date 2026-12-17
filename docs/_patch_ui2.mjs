// _patch_ui2.mjs — closes das sobras da auditoria: haptic na nav, spec do
// AnimatedContent com assinatura certa, gradiente vertical que sobrou.
import fs from 'node:fs';
const jt = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/';
const rd = (p) => { const r = fs.readFileSync(jt + p, 'utf8'); return [r, r.includes('\r\n')]; };
const wr = (p, s, crlf) => fs.writeFileSync(jt + p, crlf ? s.split('\n').join('\r\n') : s);
const log = [];

// 1) haptic antes do Row da navbar
{
  const [s0, crlf] = rd('TelasDescobrirCelular.kt');
  let s = s0.split('\r\n').join('\n');
  const a = '    Row(\n        modifier = Modifier\n            .fillMaxWidth()\n            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)';
  if (s.includes(a) && !s.includes('LocalHapticFeedback.current')) {
    s = s.replace(a, '    val haptic = LocalHapticFeedback.current\n' + a);
    log.push('nav haptic: ok');
  } else log.push('nav haptic: ja/' + (!s.includes(a)));
  for (const im of ['androidx.compose.ui.platform.LocalHapticFeedback', 'androidx.compose.ui.hapticfeedback.HapticFeedbackType'])
    if (!s.includes('import ' + im)) s = s.replace(/(^import [^\n]+\n)/m, '$1' + 'import ' + im + '\n');
  wr('TelasDescobrirCelular.kt', s, crlf);
}

// 2) AnimatedContent: spring COMO animationSpec (sem tween+spring juntos)
{
  const [s0, crlf] = rd('MainActivity.kt');
  let s = s0.split('\r\n').join('\n');
  const n1 = s.split('slideInHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f))').length - 1;
  const n2 = s.split('slideOutHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f))').length - 1;
  s = s.split('slideInHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f))').join('slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f))');
  s = s.split('slideOutHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f))').join('slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f))');
  wr('MainActivity.kt', s, crlf);
  log.push('AnimatedContent spec: ' + (n1 + n2));
}

// 3) gradiente vertical sobrando em Estetica
{
  const [s0, crlf] = rd('ui/components/Estetica.kt');
  let s = s0.split('\r\n').join('\n');
  const re = /Brush\.verticalGradient\(listOf\(AmbarPrimario, AmbarGradiente\)\)/g;
  const n = s.split(re).length - 1;
  s = s.replace(re, 'AmbarPrimario');
  wr('ui/components/Estetica.kt', s, crlf);
  log.push('Estetica vertical: ' + n);
}
console.log(log.join('\n'));