import fs from 'node:fs';
import path from 'node:path';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';
const jt = proj + 'app/src/main/java/com/romeu/meuappiptv/';
const rd = (p) => fs.readFileSync(p, 'utf8');
// Lê normalizando p/ LF; escreve devolvendo o separador original do arquivo.
const seps = new Map();
const readN = (p) => { const s = rd(p); seps.set(p, s.includes('\r\n') ? '\r\n' : '\n'); return s.split('\r\n').join('\n'); };
const writeN = (p, s) => fs.writeFileSync(p, s.split('\n').join(seps.get(p) || '\n'));
let log = [];

// ══ 1) PerfilDispositivo — RAM total + regra <4GB do Rodrigo ══
{
  const p = jt + 'data/PerfilDispositivo.kt';
  let s = readN(p);
  if (!s.includes('ramTotalMb')) {
    s = s.replace(
      `    /** Otimização C5 — ambiente root/rom de fábrica (diagnóstico + fallbacks). */`,
      `    /** F2 (17/12) — RAM física TOTAL em MB; 0 até [iniciar] rodar (boot). */
    @Volatile var ramTotalMb: Long = 0L
        private set

    /** Otimização C5 — ambiente root/rom de fábrica (diagnóstico + fallbacks). */`
    );
    s = s.replace(
      `    /** T41 (T34-Média) — MODO LEVE: box 2 GB sem partículas/gradiente (navegação mais rápida). */
    val ehLeve: Boolean get() = nivel == Nivel.LIMITADO`,
      `    /** T41/F2 — MODO LEVE: box antiga (LIMITADO) OU RAM total < 4 GB (regra do Rodrigo 17/12:
     *  "modelo adaptável — <4 GB já aplica o layout leve"). Sem partículas/gradiente/hover. */
    val ehLeve: Boolean get() = nivel == Nivel.LIMITADO || (ramTotalMb in 1L until 4096L)`
    );
    s = s.replace(
      `            nivel = nivelDetectado
            temRoot = detectarRoot()`,
      `            nivel = nivelDetectado
            ramTotalMb = totalMb
            temRoot = detectarRoot()`
    );
    writeN(p, s);
  }
  log.push('1 PerfilDispositivo: ' + (s.includes('ramTotalMb in 1L until 4096L') && s.includes('ramTotalMb = totalMb')));
}

// ══ 2) ParticulasEstrelas segue o ehLeve (não só LIMITADO) ══
{
  const p = jt + 'ui/components/Estetica.kt';
  let s = readN(p);
  const old = `    val fraco = com.romeu.meuappiptv.data.PerfilDispositivo.nivel ==
        com.romeu.meuappiptv.data.PerfilDispositivo.Nivel.LIMITADO`;
  const neu = `    // F2 (17/12) — segue o MODO LEVE inteiro (RAM < 4 GB entra, não só a box LIMITADO)
    val fraco = com.romeu.meuappiptv.data.PerfilDispositivo.ehLeve`;
  if (s.includes(old)) { s = s.replace(old, neu); writeN(p, s); }
  log.push('2 Particulas: ' + s.includes(neu));
}

// ══ 3) Home sem "Ao vivo agora" + sem jogos (banner e linha) ══
{
  const p = jt + 'TelaHomeFeed.kt';
  let s = readN(p);
  const ini = s.indexOf('            if (aoVivoAgora.isNotEmpty()) {');
  const fim = s.indexOf('            if (slidesFilmes.size >= 5) {');
  if (ini > 0 && fim > ini) {
    s = s.slice(0, ini) + `            // Rodrigo 17/12 — HOME sem "Ao vivo agora" e sem a parte de Jogos: quem
            // precisar acessa pela aba/tile correspondente. (SecaoJogosHome,
            // LinhaJogosHome e CardAoVivo seguem definidos abaixo, sem uso na home.)

` + s.slice(fim);
    writeN(p, s);
    log.push('3 Home: ok');
  } else log.push('3 Home: FALHOU (ini=' + ini + ' fim=' + fim + ')');
}

// ══ 4) contentType nas grades lazy ══
{
  const repl = [
    ['TelaPerfilAleatorio.kt', 'items(itens, key = { it.id }) { item ->', 'items(itens, key = { it.id }, contentType = { "poster" }) { item ->'],
    ['TelasDescobrirCelular.kt', 'items(spanCount * 3) {', 'items(spanCount * 3, contentType = { "skel" }) {'],
    ['TelasDescobrirCelular.kt', 'items(favsAncorados, key = { "fa_${it.id}" }) { item ->', 'items(favsAncorados, key = { "fa_${it.id}" }, contentType = { "poster" }) { item ->'],
    ['TelasDescobrirCelular.kt', 'items(listaExibida.filterNot { idsFavAncorados.contains(it.id) }, key = { it.id }) { item ->', 'items(listaExibida.filterNot { idsFavAncorados.contains(it.id) }, key = { it.id }, contentType = { "poster" }) { item ->'],
    ['TelasDescobrirCelular.kt', 'items(favs) { CardRender(', 'items(favs, contentType = { "poster" }) { CardRender('],
    ['TelasDescobrirCelular.kt', 'items(itens, key = { it.id }) { item ->', 'items(itens, key = { it.id }, contentType = { "poster" }) { item ->'],
    ['TelasDramasFlix.kt', 'items(dramas) { item ->', 'items(dramas, contentType = { "poster" }) { item ->'],
    ['TelasListasBusca.kt', 'items(filtrados, key = { it.id }) { item ->', 'items(filtrados, key = { it.id }, contentType = { "poster" }) { item ->'],
    ['TelasListasBusca.kt', 'items(itensDaCategoria) { item ->', 'items(itensDaCategoria, contentType = { "poster" }) { item ->'],
  ];
  let ok = 0;
  for (const [f, o, n] of repl) {
    const p = jt + f;
    let s = readN(p);
    const qtd = s.split(o).length - 1;
    if (qtd > 0) { s = s.split(o).join(n); writeN(p, s); ok += qtd; }
    else log.push('4 contentType FALHOU em ' + f + ': ' + o.slice(0, 40));
  }
  log.push('4 contentType: ' + ok + ' substituições');
}

// ══ 5) litert-api (lote B) ══
{
  let g = readN(proj + 'app/build.gradle.kts');
  g = g.replace(/^[ \t]*implementation\(libs\.litert\.api\)\n/m, '');
  writeN(proj + 'app/build.gradle.kts', g);
  let t = readN(proj + 'gradle/libs.versions.toml');
  t = t.replace(/^litertApi = .*$/m, '').replace(/^litert-api = .*$/m, '');
  t = t.replace(/\n{3,}/g, '\n\n');
  writeN(proj + 'gradle/libs.versions.toml', t);
  log.push('5 litert: ' + (!g.includes('litert') && !t.includes('litert')));
}

// ══ 6) Lote C — órfãs (fun=brace-match; prop=só linha única; skip por arquivo) ══
{
  const md = rd(proj + 'docs/limpeza_candidatos.md');
  const sec = md.slice(md.indexOf('## 2.'), md.indexOf('## 3.'));
  const decls = [];
  for (const m of sec.matchAll(/^- `(fun|prop) ([A-Za-z0-9_]+)` — (\S+):/gm)) decls.push({ tipoFun: m[1] === 'fun', nome: m[2], arq: path.normalize(m[3]) });

  const todos = [];
  (function walk(d) { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const f = path.join(d, e.name); if (e.isDirectory()) walk(f); else if (e.name.endsWith('.kt')) todos.push(f); } })(jt);
  const porChave = new Map(todos.map((f) => [path.normalize(f), f]));
  const conteudo = new Map(todos.map((f) => [f, readN(f)]));
  const count = (nome) => { let c = 0; for (const s of conteudo.values()) c += (s.match(new RegExp('\\b' + nome + '\\b', 'g')) || []).length; return c; };
  let skip = new Set();
  try { skip = new Set(JSON.parse(rd(proj + 'docs/_lotec_skip.json')).map((f) => path.normalize(path.resolve(proj, f)))); } catch { }

  const porArq = new Map();
  let apagadas = 0; const puladas = [];
  for (const d of decls) {
    const c = count(d.nome);
    if (c > 1) { puladas.push(d.nome + '(' + c + ')'); continue; }
    const real = porChave.get(path.normalize(proj + d.arq));
    if (!real) { puladas.push(d.nome + '(arq?)'); continue; }
    if (skip.has(real)) { puladas.push(d.nome + '(skip)'); continue; }
    const texto = conteudo.get(real);
    const lines = texto.split('\n');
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
    if (d.tipoFun) {
      // Scanner c/ strings+comments (Lote C 2ª): chaves dentro de "...", '...',
      // """...""" e // /* */ NÃO contam — era o que comia classes inteiras.
      let started = false, bal = 0, inS = null, inBC = false;
      outer:
      for (let i = ini; i < lines.length; i++) {
        const L = lines[i];
        let inLC = false;
        for (let c = 0; c < L.length; c++) {
          const ch = L[c], nx = L[c + 1];
          if (inBC) { if (ch === '*' && nx === '/') { inBC = false; c++; } continue; }
          if (inLC) break;
          if (inS) {
            if (ch === '\\') { c++; continue; }
            if (inS === '"""') { if (L.startsWith(inS, c)) { inS = null; c += 2; } }
            else if (ch === inS) inS = null;
            continue;
          }
          if (ch === '/' && nx === '/') { inLC = true; c++; continue; }
          if (ch === '/' && nx === '*') { inBC = true; c++; continue; }
          if (L.startsWith('"""', c)) { inS = '"""'; c += 2; continue; }
          if (ch === '"' || ch === "'") { inS = ch; continue; }
          if (ch === '{') {
            let j = c + 1;
            while (j < L.length && (L[j] === ' ' || L[j] === '\t')) j++;
            if (j < L.length && L[j] === '}') continue; // {} de default = transparente
            bal++; started = true;
          }
          else if (ch === '}') { bal--; if (started && bal === 0) { fim = i; break outer; } }
        }
      }
    }
    let ini2 = ini;
    while (ini2 - 1 >= 0) {
      const t2 = lines[ini2 - 1].trim();
      if (t2.startsWith('//')) { ini2--; continue; }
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
  log.push('6 LoteC: apagadas=' + apagadas + ' puladas=' + puladas.length + (puladas.length ? ' [' + puladas.join(' ') + ']' : ''));
}

console.log(log.join('\n'));