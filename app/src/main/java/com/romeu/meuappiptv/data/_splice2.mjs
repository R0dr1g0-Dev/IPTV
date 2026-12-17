import fs from 'fs';
const P = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/MainActivity.kt';
let s = fs.readFileSync(P, 'utf8');
const NL = s.includes('\r\n') ? '\r\n' : '\n';
let L = s.split(/\r?\n/);

// 1) CHUNK por indice de linha (5919..5930) — corpo do lambda dos chips
const chunk = [
`                items(chipsFonte) { catOriginal ->`,
`                    val nomeExibido = if (modoDrama || aba == 2) catOriginal else {`,
`                        catOriginal.substringAfter("|").trim().lowercase().replaceFirstChar { it.uppercase() }`,
`                    }`,
`                    val selecionado = if (modoDrama) categoriaSelecionada?.equals(catOriginal, ignoreCase = true) == true`,
`                        else if (aba == 2) categoriaSelecionada?.contains(catOriginal) == true`,
`                        else categoriaSelecionada == catOriginal`,
``,
`                    val onChipClick = {`,
`                        val novaCat = if (selecionado) null else {`,
`                            if (modoDrama) catOriginal`,
`                            else if (aba == 2) categoriasDisponiveis.find { it.contains(catOriginal) } else catOriginal`,
`                        }`,
`                        onCategoriaMuda(novaCat)`,
`                    }`
];
if (!L[5918].includes('items(categoriasExibidas)')) { console.error('chunk start mismatch: ' + L[5918]); process.exit(1); }
if (!L[5929].trim().endsWith('}')) { console.error('chunk end mismatch: ' + L[5929]); process.exit(1); }
L = [...L.slice(0, 5918), ...chunk, ...L.slice(5930)];
s = L.join(NL);
console.log('ok :: chunk chips (5919-5930)');

function rep(name, o, n, expect = 1) {
  const c = s.split(o).length - 1;
  if (c !== expect) { console.error(name + ': ocorrencias=' + c + ' esperado=' + expect); process.exit(1); }
  s = s.split(o).join(n);
  console.log('ok :: ' + name);
}

// E1: log de disparo do effect (confirma execucao + estado do guard)
rep('E1_flog',
`    LaunchedEffect(abaAtiva, abaDescobrir) {
        if (abaAtiva == 2 && abaDescobrir == 2 && itensDramas.isEmpty()) {`,
`    LaunchedEffect(abaAtiva, abaDescobrir) {
        val guardDrama = abaAtiva == 2 && abaDescobrir == 2 && itensDramas.isEmpty()
        Log.d("APP_DEBUG", "DESCOBIR effect: abaAtiva=$abaAtiva abaDescobrir=$abaDescobrir itens=\${itensDramas.size} guard=$guardDrama")
        if (guardDrama) {`);

// E2: novos parametros
rep('E2_params',
`    // T12 P3 — modo "Descobrir" mobile: busca + filtros avançados + grade plana com nomes
    modoDescobrir: Boolean = false
) {`,
`    // T12 P3 — modo "Descobrir" mobile: busca + filtros avançados + grade plana com nomes
    modoDescobrir: Boolean = false,
    // T11 P4 — aba Drama (APIShort): chips de plataforma de streaming + filtro por plataforma
    modoDrama: Boolean = false,
    plataformasDrama: List<String> = emptyList()
) {`);

// E3a: var chipsFonte
rep('E3a_chipsfonte',
`    val categoriasExibidas = remember(aba, categoriasDisponiveis) {
        if (aba == 2) { // SERIES
            categoriasDisponiveis.map { it.replace("SÉRIES | ", "").trim() }.distinct()
        } else {
            categoriasDisponiveis
        }
    }`,
`    val categoriasExibidas = remember(aba, categoriasDisponiveis) {
        if (aba == 2) { // SERIES
            categoriasDisponiveis.map { it.replace("SÉRIES | ", "").trim() }.distinct()
        } else {
            categoriasDisponiveis
        }
    }
    // T11 P4 — aba Drama: chips viram plataformas de streaming (APIShort)
    val chipsFonte = if (modoDrama) (plataformasDrama.ifEmpty { listOf("Shortmax", "Dramabox", "Reelshort", "Goodshort", "Vigloo") }) else categoriasExibidas`);

// E3b: filtro drama por plataforma
rep('E3b_filtro',
`    val listaExibida = remember(textoBusca, categoriaSelecionada, todosItensMesclados, listaVerTudoPreparada, itensDramas, buscaDramaWeb, modoDescobrir, anoFiltro, idiomaFiltro) {
        // Passo 1: Isolar a fonte de dados com base na categoria
        val baseDaBusca = when {
            categoriaSelecionada == "Dramaflix" -> (itensDramas + buscaDramaWeb.filter { !itensDramas.any { l -> l.id == it.id } }).distinctBy { it.id }`,
`    val listaExibida = remember(textoBusca, categoriaSelecionada, todosItensMesclados, listaVerTudoPreparada, itensDramas, buscaDramaWeb, modoDescobrir, modoDrama, anoFiltro, idiomaFiltro) {
        // Passo 1: Isolar a fonte de dados com base na categoria
        val baseDaBusca = when {
            modoDrama -> {
                val bd = itensDramas + buscaDramaWeb.filter { !itensDramas.any { l -> l.id == it.id } }
                (if (categoriaSelecionada == null) bd else bd.filter { it.categoria.equals(categoriaSelecionada, ignoreCase = true) }).distinctBy { it.id }
            }
            categoriaSelecionada == "Dramaflix" -> (itensDramas + buscaDramaWeb.filter { !itensDramas.any { l -> l.id == it.id } }).distinctBy { it.id }`);

// E5: guard da row de chips
rep('E5_guard',
`        // 2. Chips de Filtro (Horizontal) - Restaurado: Removido textoBusca.isEmpty()
        if (categoriasDisponiveis.isNotEmpty()) {`,
`        // 2. Chips de Filtro (Horizontal) - Restaurado: Removido textoBusca.isEmpty()
        if ((if (modoDrama) chipsFonte else categoriasDisponiveis).isNotEmpty()) {`);

// C1: remover forca "Dramaflix" (2 ocorrencias: TV + mobile)
rep('C1_sem_dramaflix',
`categoriaSelecionada = if (abaDescobrir == 2 && filtroSeries == null) "Dramaflix" else filtroSeries,`,
`categoriaSelecionada = filtroSeries,`, 2);

// C2: call site TV
rep('C2_tv',
`                    gridState = gridStateSeries,
                    categoriaSelecionada = filtroSeries,
                    onCategoriaMuda = onFiltroSeries,
                    textoBusca = buscaSeries, onTextoBuscaMuda = onBuscaSeries,
                    itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                    lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                    onScrollUpdate = onScrollUpdate, onWebDramaFound = onWebDramaPersist
                )`,
`                    gridState = gridStateSeries,
                    categoriaSelecionada = filtroSeries,
                    onCategoriaMuda = onFiltroSeries,
                    textoBusca = buscaSeries, onTextoBuscaMuda = onBuscaSeries,
                    itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                    lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                    onScrollUpdate = onScrollUpdate, onWebDramaFound = onWebDramaPersist,
                    modoDrama = (abaDescobrir == 2)
                )`);

// C3: call site mobile (bloco indentado em 28 espacos)
rep('C3_mobile',
`                            gridState = gridStateSeries,
                            categoriaSelecionada = filtroSeries,
                            onCategoriaMuda = onFiltroSeries,
                            textoBusca = buscaSeries, onTextoBuscaMuda = onBuscaSeries,
                            itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                            lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                            onScrollUpdate = onScrollUpdate, onWebDramaFound = onWebDramaPersist,
                            modoDescobrir = true`,
`                            gridState = gridStateSeries,
                            categoriaSelecionada = filtroSeries,
                            onCategoriaMuda = onFiltroSeries,
                            textoBusca = buscaSeries, onTextoBuscaMuda = onBuscaSeries,
                            itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                            lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                            onScrollUpdate = onScrollUpdate, onWebDramaFound = onWebDramaPersist,
                            modoDescobrir = true,
                            modoDrama = (abaDescobrir == 2)`);

// C4: resetar filtroSeries ao mudar sub-aba (evita vazar plataforma/pasta entre abas)
rep('C4_reset',
`onAbaDescobrirChange = { novo -> abaDescobrir = novo; if (novo == 2) filtroSeries = null },`,
`onAbaDescobrirChange = { novo -> abaDescobrir = novo; filtroSeries = null },`, 2);

fs.writeFileSync(P, s);
console.log('MAIN atualizado (B chips + A log)');
