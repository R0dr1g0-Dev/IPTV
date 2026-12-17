# Plano de Ação — Correções (29/11)

> Criado por Drael · 2026-11-29
> Projeto: MeuAppIPTV · Prioridade: bugs simples + layout + 1 feature nova

## Visão Geral

8 itens identificados. Classificados por esforço e impacto. A ordem de implementação maximiza entregas rápidas e minimiza risco de regressão.

| # | Item | Tipo | Esforço | Risco | Arquivo(s) alvo |
|---|------|------|---------|-------|-----------------|
| 1 | TV mode ao girar celular | Bug | Trivial (1 linha) | Baixo | `MainActivity.kt:357` |
| 2 | Botão voltar do trailer → home | Bug | Trivial (1 linha) | Baixo | `MainActivity.kt:1198` |
| 3 | Episódios esticados na vertical | Bug/CSS | Pequeno | Baixo | `MainActivity.kt:4693+` |
| 4 | Botão "Atualizar" dá erro | Bug | Médio | Médio | `MainActivity.kt:5245+` (TelaConfiguracoes) |
| 5 | Canais ao vivo só dublados | Bug/Dados | Médio | Médio | `MainActivity.kt:543+`, `IPTVEngine.kt` |
| 6 | Splash screen novo | Redesign | Médio | Baixo | `MainActivity.kt:3417+` (TelaSplash) |
| 7 | Layout Filmes/Séries novo | Redesign | Grande | Médio | `MainActivity.kt` (LayoutParaCelular) |
| 8 | Área de Jogos (atuais/futuros) | Feature nova | Grande | Médio | Novo arquivo + MainActivity |

---

## Ordem de Implementação

### Lote A — Quick Wins (30 min total, build 1×)

#### 1. TV mode ao girar celular 🐛
**Sintoma:** Girar o celular para landscape ativa layout de TV; ao voltar para portrait volta ao normal.
**Causa raiz:** `configuration.screenWidthDp >= 800 && orientation == LANDSCAPE` — em celulares com tela larga (ex: Xiaomi 1220×2712 @440dpi → ~914dp em landscape), a condição é satisfeita.
**Fix:** Trocar `screenWidthDp` por `smallestScreenWidthDp` (não muda com rotação). Limiar 600dp = tablet padrão Android.

```kotlin
// ANTES (linha 357):
val isLandscapeLarge = configuration.screenWidthDp >= 800 && configuration.orientation == ORIENTATION_LANDSCAPE

// DEPOIS:
val isLandscapeLarge = configuration.smallestScreenWidthDp >= 600
```

**Validação:** build → instalar → girar celular para landscape → layout deve permanecer mobile.

---

#### 2. Botão voltar do trailer vai pra home 🐛
**Sintoma:** Na tela de detalhes da mídia, clica "Trailer" → assiste → clica voltar → cai na Home (deveria voltar pra detalhes).
**Causa raiz:** No handler `onTrailerClick` da tela `detalhes` (line 1198), a variável `telaAnteriorAoTrailer` **não é setada** antes de navegar. Ao voltar, `telaAnteriorAoTrailer ?: "home"` = null → "home". O handler do overlay (line 1332) sim faz `telaAnteriorAoTrailer = "detalhes"`.
**Fix:** Adicionar a linha faltante.

```kotlin
// ANTES (linhas 1198-1200):
onTrailerClick = { vid ->
    midiaSelecionada = MidiaItem("trailer", "Trailer", vid, "", "DRAMA", "")
    telaEstado = "drama_player"
},

// DEPOIS:
onTrailerClick = { vid ->
    telaAnteriorAoTrailer = "detalhes"
    midiaSelecionada = MidiaItem("trailer", "Trailer", vid, "", "DRAMA", "")
    telaEstado = "drama_player"
},
```

**Validação:** detalhes → trailer → voltar → deve permanecer em detalhes.

---

#### 3. Botões de episódio esticados na vertical 🐛
**Sintoma:** Na tela de detalhes do DramaFlix, os botões "Ep 1", "Ep 2"... aparecem muito altos.
**Causa raiz:** Os `Button` em `SecaoEpisodiosDrama` não têm altura fixa — em alguns layouts/estados a altura default do Material3 Button é grande demais, e o texto de 13sp fica no centro de uma área excessiva.
**Fix:** Adicionar `.height(40.dp)` nos botões de episódio.

```kotlin
// NA SecaoEpisodiosDrama (~linha 4710):
modifier = Modifier.weight(1f).height(40.dp).efeitoFocoUniversal(onClick = { onClicar(ep) })
```

**Validação:** detalhes drama → episódios → botões compactos e alinhados.

---

### Lote B — Bugs médios (1h, build 1×)

#### 4. Botão "ATUALIZAR LISTA IPTV" dá erro 🐛
**Sintoma:** Em Configurações, clicar no botão âmbar gera erro/crash.
**Diagnóstico (3 problemas):**
1. **Sem try-catch**: qualquer exceção (rede fora, timeout, storage denied) mata a coroutine e crasha.
2. **Não recarrega CANAIS**: só baixa FILMES e SERIES — ignora a playlist de canais (que pode ter mudado).
3. **Não atualiza estado em memória**: após baixar, as variáveis `todosCanais`, `categoriasFilmes`, `categoriasSeries` do AppPrincipalLayout continuam com os dados antigos. O usuário não vê mudança até fechar e reabrir o app.
4. **Storage API deprecated**: `Environment.getExternalStoragePublicDirectory` sem permissão específica pode falhar em Android 11+.

**Fix:**
```kotlin
scope.launch {
    try {
        carregandoFilmes = true
        carregandoSeries = true
        
        // 1. Re-baixar TODO o conteúdo (CANAIS + FILMES + SERIES)
        val indiceUrl = "https://bin2.painelr.top/s/$user/$pass/download_m3u/"
        val indices = engine.lerIndicePrincipal(indiceUrl)
        
        val listCanais = mutableListOf<MidiaItem>()
        val listFilmes = mutableListOf<MidiaItem>()
        val listSeries = mutableListOf<MidiaItem>()
        
        kotlinx.coroutines.coroutineScope {
            indices.forEach { item ->
                launch {
                    val content = engine.baixarConteudo(item.urlPlaylist, item.tipo, item.tipo != "CANAIS")
                    when (item.tipo) {
                        "CANAIS" -> synchronized(listCanais) { listCanais.addAll(content) }
                        "FILMES" -> synchronized(listFilmes) { listFilmes.addAll(content) }
                        "SERIES" -> synchronized(listSeries) { listSeries.addAll(content) }
                    }
                }
            }
        }
        
        // 2. Agregar "Ver Tudo" p/ Filmes/Séries (persistência em prefs)
        if (listFilmes.isNotEmpty()) engine.agregarVerTudo(context, listFilmes, "FILMES")
        if (listSeries.isNotEmpty()) engine.agregarVerTudo(context, listSeries, "SERIES")
        
        // 3. Atualizar estado em memória (callback para cima)
        onAtualizacaoSucessosa(listCanais, listFilmes, listSeries)
        
        mostrarSucesso = true
    } catch (e: Exception) {
        Toast.makeText(context, "Erro ao atualizar: ${e.message}", Toast.LENGTH_LONG).show()
    } finally {
        carregandoFilmes = false
        carregandoSeries = false
    }
}
```
Novo parâmetro em `TelaConfiguracoes`: `onAtualizacaoSucessosa: (List<MidiaItem>, List<MidiaItem>, List<MidiaItem>) -> Unit` que atualiza `todosCanais`, `categoriasFilmes`, `categoriasSeries` + `listaVerTudo*` no AppPrincipalLayout.

**Validação:** Config → Atualizar → dados recarregam sem crash → estado atualiza na home.

---

#### 5. Canais ao vivo só aparecem os dublados 🐛
**Sintoma:** Seção "📡 Ao vivo agora" na Home mostra apenas canais dublados.
**Diagnóstico provável:** A EPG (XMLTV) cobre predominantemente canais dublados. Canais [L] (legendado) podem:
- (a) Não ter `tvgId` no M3U → filtrados por `c.tvgId.isEmpty()`
- (b) Ter `tvgId` mas não existir no XMLTV → `resolverProgramacao` retorna null
- (c) Ter `tvgId` que normalize para o mesmo slug do dublado → `putIfAbsent` no alias map pega o primeiro (que pode ser o [D])

**Fix (duas frentes):**
1. **No `aoVivoAgora` (line 543):** relaxar o filtro — se um canal é tipo CANAIS mas não tem EPG, ainda assim exibi-lo (só sem nome do programa). Alternativa: manter filtro EPG, mas garantir que a deduplicação por alias não elimine variants.
   ```kotlin
   val pares = mutableListOf<Pair<MidiaItem, ProgramaEPG?>>()
   for (c in todosCanais) {
       if (c.tipo != "CANAIS") continue
       val prog = IPTVEngine.resolverProgramacao(epgData, c.tvgId)
           ?.firstOrNull { p -> p.startMs > 0L && agoraTick in p.startMs..p.stopMs }
       pares.add(c to prog)
   }
   pares.take(12)
   ```
   E no card `CardAoVivo`: se `prog == null`, mostrar apenas o nome/logo do canal (sem "AGORA: ...").

2. **Investigação (log):** adicionar `Log.d` no init que imprime contagem de canais por variante [D]/[L] e % que têm tvgId não-vazio. Isso confirma qual é a causa real antes de decidir.

**Validação:** Home → seção "Ao vivo agora" mostra mix de dublados E legendados (ou todos os canais se a opção 1 for adotada).

---

### Lote C — Redesign (meio dia)

#### 6. Splash screen novo 🎨
**Sintoma:** Splash atual usa vídeo MP4 (ou fallback texto + spinner na TV). Precisa ser substituído por algo coerente com o design novo (Paleta A, gradiente, partículas).
**Plano:**
- Remover dependência de `splash_video.mp4` (ExoPlayer no splash).
- Criar splash Compose:
  - Fundo: `FundoGradienteNoite` (já existe)
  - Partículas sutis: reusar `ParticulasEstrelas` (já existe)
  - Logo animado: `LogoMeuIPTV` (já existe) com fade-in + scale 0.9→1.0 (600ms)
  - Loading bar fina âmbar no rodapé (indeterminado, width 120dp, 3dp altura, shimmer)
  - Tempo mínimo: 2s (antes 1.5s + espera vídeo até 5s)
  - TV: mesmo design (sem vídeo)
- Transição suave para home: `AnimatedVisibility` ou crossfade.

**Arquivo:** `MainActivity.kt` → `TelaSplash()` (reescrita completa).
**Remover:** ExoPlayer factory, PlayerView, vídeo res/raw.

---

#### 7. Layout Filmes/Séries novo 🎨
**Escopo:** Redesenhar a grade de conteúdo nas abas "Filmes" (aba 2) e "Séries" (aba 3), substituindo o grid genérico atual por um layout mais próximo da referência GoCine.
**Diretrizes (do T8 Phase 4, já aprovado como direção):**
- **Header fixo**: busca + chips de categoria (padrão já implementado na home, reaproveitar `CabeçalhoHome` adaptado)
- **Grade de pôsteres**: LazyVerticalGrid 3 colunas (celular) / 5-6 colunas (TV); cards com:
  - Pôster aspect 2:3, cantos 12dp
  - Overlay inferior: badge tipo (FILME/SÉRIE/DRAMA) + ano
  - Nome truncado 1 linha
  - Nota ★ em âmbar (se disponível)
- **Estado vazio**: ilustração minimalista + texto "Nenhum título encontrado"
- **Carregamento**: skeleton cards (já existem)
- **Busca**: campo acima dos chips; resultados filtram em tempo real
- **Scroll**: lazy grid com `contentPadding` correto para não esconder atrás do header fixo

**Arquivos:**
- `Estetica.kt`: criar/reaproveitar `PosterCardGrid`, `ChipsPill`, `CampoBusca`
- `MainActivity.kt` → `LayoutParaCelular` (abas 1 e 2): trocar o grid atual pelo novo componente

**GATE:** Screenshots retrato + landscape para aprovação.

---

### Lote D — Feature Nova (dia inteiro+)

#### 8. Área de Jogos (atuais e futuros) 🎮
**Escopo:** Seção "Jogos" no app mostrando partidas em andamento e futuras (esporte/futebol).
**Dependência:** TheSportsDB API key (Rodrigo precisa criar conta grátis).

**Plano:**
- **Backend:**
  - `data/SportsDbApi.kt` (NOVO): models (Evento, Time, Ligacao) + fetchers (jogos de hoje, próximos dias) via OkHttp
  - Endpoint: `eventsday.php?s=Soccer&d=YYYY-MM-DD` + `eventspastleague.php?id=XXXX&l=BRA`
  - Cache 15 min em SharedPreferences (JSON)
  
- **UI:**
  - Nova aba OU seção na Home: "⚽ Jogos" 
  - Cards: escudo time casa × escudo time fora + hora/status (AO VIVO pulsante / HH:mm)
  - Seção "Ao vivo agora" (jogos em andamento)
  - Seção "Hoje" / "Amanhã" / "Semana" (jogos futuros)
  - Link "Assistir ao vivo" → abre canal esportivo correspondente (match nome do jogo com EPG "TimeA x TimeB")

- **Integração com EPG existente:** cruzar `titulo` do programa AGORA (formato "TimeA x TimeB") com eventos ativos da TheSportsDB → oferece botão play direto para o canal.

**GATE:** Screenshots + teste com jogos reais (requer jogos acontecendo).

**Dependências para começar:**
- [ ] Rodrigo cria conta em thesportsdb.com e fornece a API key
- [ ] Definir: aba nova ou seção na home?

---

## Sequência de Builds

| Build | Contém | Critério de aprovação |
|-------|--------|----------------------|
| **Build 1** | Lote A (itens 1, 2, 3) | 3 fixes visíveis no aparelho em <2 min de teste |
| **Build 2** | Lote B (itens 4, 5) | Atualização sem crash + ao vivo mostra canais variados |
| **Build 3** | Lote C (itens 6, 7) | Splash novo + layout filmes/séries (screenshots aprovadas) |
| **Build 4** | Lote D (item 8) | Área de jogos funcional (pendente key TheSportsDB) |

---

## Riscos & Notas

- **Item 5 (canais ao vivo):** a raiz pode ser **dados do provedor IPTV** (EPG só cobre dublados). Se confirmar, o fix é mostrar TODOS os canais na seção, independente de EPG.
- **Item 7 (layout filmes):** precisa coordenar com a Phase 4 do T8 para não duplicar trabalho. Se o Rodrigo aprovar este layout aqui, vira a base da Phase 4.
- **Item 8 (jogos):** bloqueado pela API key. Podemos preparar toda a infraestrutura (models, parser, UI) antes da key chegar.
- **Pegadinha Compose 1.11:** lembrar que `Sp` é extensão, não classe. E que imports não resolvidos espalham erros falsos.
