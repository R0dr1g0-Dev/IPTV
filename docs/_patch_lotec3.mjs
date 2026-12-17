// _patch_lotec3.mjs — Lote C, 3ª (definitiva).
// Nomes em docs/limpeza_candidatos.md §2; conta refs (count>1 = usado, pula);
// apaga a declaração inteira (KDoc + anotações acima incluídos).
// Correção-chave: fun SEM corpo (interface) não procura o 1º "{" — acha o fim da
// assinatura (parênteses) e só varre chaves se vier "{" depois do ")".
// "{}" default de parâmetro é transparente. Strings/comentários respeitados.
import fs from 'node:fs';
import path from 'node:path';

const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';
const jt = proj + 'app/src/main/java/com/romeu/meuappiptv/';
const rd = (p) => fs.readFileSync(p, 'utf8');
const seps = new Map();
const readN = (p) => { const s = rd(p); seps.set(p, s.includes('\r\n') ? '\r\n' : '\n'); return s.split('\r\n').join('\n'); };
const writeN = (p, s) => fs.writeFileSync(p, s.split('\n').join(seps.get(p) || '\n'));

// processa a linha a partir de `pos` até um caractere significativo ou fim da linha
function step(L, pos, st) {
  for (let c = pos; c < L.length; c++) {
    const ch = L[c], nx = L[c + 1];
    if (st.inBC) { if (ch === '*' && nx === '/') { st.inBC = false; c++; } continue; }
    if (st.inLC) return { col: c, done: true };
    if (st.inS) {
      if (ch === '\\') { c++; continue; }
      if (st.inS === '"""') { if (L.startsWith(st.inS, c)) { st.inS = null; c += 2; } }
      else if (ch === st.inS) st.inS = null;
      continue;
    }
    if (ch === '/' && nx === '/') { st.inLC = true; return { col: c, done: true }; }
    if (ch === '/' && nx === '*') { st.inBC = true; continue; }
    if (L.startsWith('"""', c)) { st.inS = '"""'; c += 2; continue; }
    if (ch === '"' || ch === "'") { st.inS = ch; continue; }
    return { col: c, char: ch };
  }
  return { col: L.length, done: true };
}

const md = rd(proj + 'docs/limpeza_candidatos.md');
const sec = md.slice(md.indexOf('## 2.'), md.indexOf('## 3.'));
const decls = [];
for (const m of sec.matchAll(/^- `(fun|prop) ([A-Za-z0-9_]+)` — (\S+):/gm)) decls.push({ tipoFun: m[1] === 'fun', nome: m[2], arq: path.normalize(m[3]) });

const todos = [];
(function walk(d) { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const f = path.join(d, e.name); if (e.isDirectory()) walk(f); else if (e.name.endsWith('.kt')) todos.push(f); } })(jt);
const porChave = new Map(todos.map((f) => [path.normalize(f), f]));
const conteudo = new Map(todos.map((f) => [f, readN(f)]));
const count = (nome) => { let c = 0; for (const s of conteudo.values()) c += (s.match(new RegExp('\\b' + nome + '\\b', 'g')) || []).length; return c; };

const porArq = new Map();
let apagadas = 0; const puladas = [];
for (const d of decls) {
  const c = count(d.nome);
  if (c > 1) { puladas.push(d.nome + '(' + c + ')'); continue; }
  const real = porChave.get(path.normalize(proj + d.arq));
  if (!real) { puladas.push(d.nome + '(arq?)'); continue; }
  const lines = conteudo.get(real).split('\n');
  let ini = -1;
  for (let i = 0; i < lines.length; i++) {
    const L = lines[i];
    if (d.tipoFun) {
      if (new RegExp('^\\s*(?:(?:public|private|internal|suspend|inline|open|override|abstract|operator)\\s+)*fun\\s+' + d.nome + '\\b').test(L)) { ini = i; break; }
    } else {
      const t = L.trim();
      if (new RegExp('^(?:(?:public|private|internal|lateinit)\\s+)*(val|var)\\s+' + d.nome + '\\b').test(t) && t.includes('=') && !t.endsWith(',') && !t.endsWith('(')) { ini = i; break; }
    }
  }
  if (ini < 0) { puladas.push(d.nome + '(lin?)'); continue; }

  let fim = ini;
  // PROP com corpo de bloco ("val job = scope.launch {") → varre chaves como função
  const propComBloco = !d.tipoFun && lines[ini].trimEnd().endsWith('{');
  if (d.tipoFun || propComBloco) {
    let sig = ini;
    if (d.tipoFun) {
    // (a) assinatura: grupo 1 = parâmetros; grupos seguintes = cauda da expressão
    //     (ex.: `fun getStatus(...) = SyncStatus(` multi-linha). O statement só
    //     termina quando um grupo fecha sem "{" depois — daí saia o bug do Lote C.
    let depth = 0;
    const st = { inS: null, inBC: false, inLC: false };
    let nCloses = 0;
    outer0:
    for (let i = ini; i < lines.length; i++) {
      st.inLC = false;
      let pos = 0;
      for (;;) {
        const r = step(lines[i], pos, st);
        pos = r.col + 1;
        if (r.done) break;
        if (r.char === '(') depth++;
        else if (r.char === ')') {
          depth--;
          if (depth === 0) {
            nCloses++;
            sig = i;
            if (nCloses >= 2) break outer0; // grupo de expressão fechou → fim
            const rest = lines[i].slice(r.col + 1);
            if (!rest.includes('(')) break outer0; // sem expressão → statement acaba aqui
          }
        }
      }
    }
    } // fim do bloco (a)
    const tail = lines[sig].slice(lines[sig].lastIndexOf(')') + 1);
    if (propComBloco || tail.includes('{')) {
      // (b) corpo presente: varre chaves da assinatura em diante
      let started = false, bal = 0;
      const st2 = { inS: null, inBC: false, inLC: false };
      outer:
      for (let i = sig; i < lines.length; i++) {
        st2.inLC = false;
        let pos = 0;
        for (;;) {
          const r = step(lines[i], pos, st2);
          pos = r.col + 1;
          if (r.done) break;
          if (r.char === '{') {
            let j = r.col + 1;
            const L = lines[i];
            while (j < L.length && (L[j] === ' ' || L[j] === '\t')) j++;
            if (j < L.length && L[j] === '}') { pos = j + 1; continue; } // {} default = transparente (consome os DOIS)
            bal++; started = true;
          } else if (r.char === '}') { bal--; if (started && bal === 0) { fim = i; break outer; } }
        }
      }
    } else {
      fim = sig; // sem corpo (fun de interface)
    }
  }

  // sobe sobre KDoc, // e anotações que pertencem à declaração
  let ini2 = ini;
  while (ini2 - 1 >= 0) {
    const t2 = lines[ini2 - 1].trim();
    if (t2.startsWith('//')) { ini2--; continue; }
    if (/^@[A-Za-z]/.test(t2)) { ini2--; continue; }
    if (t2.endsWith('*/')) { let j = ini2 - 1; while (j >= 0 && !lines[j].trim().startsWith('/*')) j--; ini2 = j; continue; }
    break;
  }
  const arr = porArq.get(real) || [];
  arr.push({ ini: ini2, fim });
  porArq.set(real, arr);
  apagadas++;
}
for (const [arq, ranges] of porArq) {
  const lines = conteudo.get(arq).split('\n');
  ranges.sort((a, b) => b.ini - a.ini);
  for (const r of ranges) lines.splice(r.ini, r.fim - r.ini + 1);
  writeN(arq, lines.join('\n'));
}
console.log('LOTEC3: apagadas=' + apagadas + ' puladas=' + puladas.length + (puladas.length ? ' [' + puladas.join(' ') + ']' : ''));