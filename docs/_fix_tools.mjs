import fs from 'node:fs';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';

// 1) watcher: ignorar comandos (/start etc.)
{
  const p = proj + 'docs/_aguarda_tg.mjs';
  let s = fs.readFileSync(p, 'utf8');
  const anchor = "      const txt = (m.text || m.caption || '[mídia/sem texto]').replace(/\\s+/g, ' ').trim();";
  if (s.includes(anchor) && !s.includes('ruído')) {
    s = s.replace(anchor, anchor + "\n      if (txt.startsWith('/')) continue; // /start e afins = ruído");
    fs.writeFileSync(p, s);
    console.log('1 watcher filtrado: ok');
  } else console.log('1 watcher: nada a fazer');
}

// 2) Lote C 2ª tentativa: scanner de chaves c/ strings+comments em _patch_f2.mjs
{
  const p = proj + 'docs/_patch_f2.mjs';
  let s = fs.readFileSync(p, 'utf8');
  const oldBlk = [
    '    let fim = ini;',
    '    if (d.tipoFun) {',
    '      let braceLine = -1;',
    "      for (let i = ini; i < lines.length; i++) if (lines[i].includes('{')) { braceLine = i; break; }",
    '      if (braceLine >= 0) {',
    '        let bal = 0;',
    '        for (let i = braceLine; i < lines.length; i++) {',
    "          for (const ch of lines[i]) { if (ch === '{') bal++; else if (ch === '}') bal--; }",
    '          if (bal === 0) { fim = i; break; }',
    '        }',
    '      }',
    '    }',
  ].join('\n');
  const newBlk = [
    '    let fim = ini;',
    '    if (d.tipoFun) {',
    '      // Scanner c/ strings+comments (Lote C 2ª): chaves dentro de "...", \'...\',',
    '      // """...""" e // /* */ NÃO contam — era o que comia classes inteiras.',
    '      let started = false, bal = 0, inS = null, inBC = false;',
    '      outer:',
    '      for (let i = ini; i < lines.length; i++) {',
    '        const L = lines[i];',
    '        let inLC = false;',
    '        for (let c = 0; c < L.length; c++) {',
    '          const ch = L[c], nx = L[c + 1];',
    "          if (inBC) { if (ch === '*' && nx === '/') { inBC = false; c++; } continue; }",
    '          if (inLC) break;',
    '          if (inS) {',
    "            if (ch === '\\\\') { c++; continue; }",
    "            if (inS === '\"\"\"') { if (L.startsWith(inS, c)) { inS = null; c += 2; } }",
    '            else if (ch === inS) inS = null;',
    '            continue;',
    '          }',
    "          if (ch === '/' && nx === '/') { inLC = true; c++; continue; }",
    "          if (ch === '/' && nx === '*') { inBC = true; c++; continue; }",
    "          if (L.startsWith('\"\"\"', c)) { inS = '\"\"\"'; c += 2; continue; }",
    "          if (ch === '\"' || ch === \"'\") { inS = ch; continue; }",
    "          if (ch === '{') { bal++; started = true; }",
    "          else if (ch === '}') { bal--; if (started && bal === 0) { fim = i; break outer; } }",
    '        }',
    '      }',
    '    }',
  ].join('\n');
  if (s.includes(oldBlk)) { s = s.replace(oldBlk, newBlk); fs.writeFileSync(p, s); console.log('2 scanner: ok'); }
  else console.log('2 scanner: BLOCO NAO ACHOU (já trocado?)');
}