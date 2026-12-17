import { execSync } from 'node:child_process';
import fs from 'node:fs';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';
const skipFile = proj + 'docs/_lotec_skip.json';
const GIT = 'C:/Program Files/Git/cmd/git.exe';
const ENV = { ...process.env, PATH: 'C:\\Program Files\\Git\\cmd;' + process.env.PATH };

const compila = () => {
  try { return { ok: true, saida: execSync('gradlew.bat compileDebugKotlin 2>&1', { cwd: proj, env: ENV, maxBuffer: 64 * 1024 * 1024 }).toString() }; }
  catch (e) { return { ok: false, saida: ((e.stdout || '') + (e.stderr || '')).toString() }; }
};

for (let rodada = 1; rodada <= 6; rodada++) {
  const r = compila();
  if (r.ok) { console.log('rodada', rodada, ': BUILD OK'); break; }
  const files = new Set();
  for (const m of r.saida.matchAll(/e: file:\/\/\/\S+?\/(app\/src\/main\/java\/\S+?\.kt):\d+:\d+/g)) files.add(m[1]);
  let skip = [];
  try { skip = JSON.parse(fs.readFileSync(skipFile, 'utf8')); } catch { }
  const novos = [...files].filter((f) => !skip.includes(f));
  console.log('rodada', rodada, ':', files.size, 'arq com erro; novos skip:', novos.join(' | ') || '(nenhum)');
  if (!novos.length) {
    console.log('ERROS PERSISTENTES:\n' + r.saida.split('\n').filter((l) => l.startsWith('e: ')).slice(0, 15).join('\n'));
    break;
  }
  for (const f of novos) { try { execSync(`"${GIT}" checkout -- "${f}"`, { cwd: proj, env: ENV }); } catch { } skip.push(f); }
  fs.writeFileSync(skipFile, JSON.stringify(skip, null, 1));
  execSync('node docs/_patch_f2.mjs', { cwd: proj });
}
console.log('skip final:', fs.readFileSync(skipFile, 'utf8'));