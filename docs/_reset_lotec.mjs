import fs from 'node:fs';
import { execSync } from 'node:child_process';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';
const git = (c) => execSync(c, { cwd: proj, encoding: 'utf8', maxBuffer: 40 * 1024 * 1024 });

// 1) Reset dos .kt tocados pelo 2º passe do Lote C (volta pro estado pré-4cb239c)
const files = git('git show 4cb239c --name-only --format=').split('\n').filter(f => f.endsWith('.kt') && f.startsWith('app/'));
for (const f of files) git(`git checkout 9b13d52 -- "${f}"`);
console.log('1 resetados:', files.length, 'arquivos');

// 2) Scanner do Lote C: "{}" vazio (default de parâmetro) NÃO abre corpo de função
{
  const p = proj + 'docs/_patch_f2.mjs';
  let s = fs.readFileSync(p, 'utf8');
  const old = `          if (ch === '{') { bal++; started = true; }
          else if (ch === '}') { bal--; if (started && bal === 0) { fim = i; break outer; } }`;
  const neu = `          if (ch === '{') {
            let j = c + 1;
            while (j < L.length && (L[j] === ' ' || L[j] === '\\t')) j++;
            if (j < L.length && L[j] === '}') continue; // {} de default = transparente
            bal++; started = true;
          }
          else if (ch === '}') { bal--; if (started && bal === 0) { fim = i; break outer; } }`;
  if (s.includes(old)) { s = s.replace(old, neu); fs.writeFileSync(p, s); console.log('2 scanner corrigido'); }
  else console.log('2 scanner: padrao nao achado');
}

// 3) skip zerado (tudo volta a ser avaliado)
fs.writeFileSync(proj + 'docs/_lotec_skip.json', '[]\n');
console.log('3 skip zerado');