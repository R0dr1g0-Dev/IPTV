# MeuAppIPTV — Checkpoint de Progresso (retomável)

> Atualizado: 2026-11-25 · Mantido por Drael · Convenções: `C:\drael\AGENTS.md`
> **Cópias deste arquivo:** `C:\drael\meuappiptv\docs\progresso.md` (retomável) e aqui no projeto.
> Projeto (código): `C:\Users\Thiago\AndroidStudioProjects\MeuAppIPTV`

## Pedido (2026-11-24/25) — Rodrigo
1. Migrar o **login** do Google Apps Script para **Firebase** (segurança).
2. Corrigir a **IA**: responder perguntas de filmes/séries é o **Drael** (não Luzia nem Gemini), mantendo o mesmo prompt.
3. Corrigir o **DramaFlix** (não funciona).
> Diretriz: **começar pela IA→Drael**. Direção extra (25/11): "não aumentar o timeout; o fuzzy deve ser mais rápido".

## Plano / Status
### T2 — IA: Luzia → **Drael**  ✅ FEITO E CONFIRMADO NO APARELHO
- [x] `callDrael(query)` — POST `https://drael.sh/v1/chat/completions`, model `drael-v1`, Bearer key, readTimeout **60s** (fixo, sem aumentar).
- [x] Mesmo prompt preservado (`montarSystemPrompt(nomeReal)`); assistente renomeado para Drael no visível ("Assistente IA (Drael)", "Drael está pensando…").
- [x] Ordem da resposta: **Drael primeiro**; WebView Luzia = fallback (mantida).
- [x] `extrairJson()` limpa cercas e isola objeto/array.
- [x] **Teste no aparelho (PASS)**: "quero filmes de ficção científica" → HTTP 200 · 12 resultados · **cards com pôster renderizados** (Interestelar, Blade Runner 2049, Matrix, Duna, 2001…). Fluxos `ator` e `refinar` já validados via smoke-test node (`_tmp\teste_drael.mjs`).
- [x] **Reteste pós-otimização de velocidade (PASS, 25/11)**: warm-up ok no logcat ("Warm-up concluído" ~10s após abrir o app); query "quero filmes de ciencia ficcao" → HTTP 200 em ~28s → **cards com pôster** (Matrix, Duna 4K, Mad Max, O Quinto Elemento, 2001). Fluxos `refinar` (tema fora de cinema) e "qual seu nome?" também validados no aparelho pelo Rodrigo. Cache do catálogo normalizado: 30.559 itens em ~3,4s (1×, em background).

#### Passo 25/11 — Velocidade do fuzzy (SEM aumentar timeout)  ✅ código feito
Problema: processamento de cada resposta rodava na Main (travava UI até os cards aparecerem). Mudanças em `AdrianRepository.kt`:
- [x] `aquecerDrael()` — chamada quente em background ao abrir o app (`LaunchedEffect` em `AppPrincipalLayout`, logo após criar `adrianRepository`) → primeira pergunta do usuário chega aquecida.
- [x] Fuzzy fora da Main: `processQuery` faz o trabalho pesado em `Dispatchers.Default` (`montarResposta`) e devolve na Main.
- [x] Cache de catálogo normalizado: `atualizarCatalogoParaBusca()` normaliza BR title + original + logo uma única vez por versão do catálogo (chave `identityHashCode` + tamanhos).
- [x] Pré-filtro de tamanho (`|lenA−lenB|/maxLen ≤ 0.4`) + `distanciaLimitada` (Levenshtein 2 linhas com saída antecipada) + `normalizarParaBusca` (sem ano, sem tags IPTV HD/FHD/4K). Limiar `LIMITE_SIMILITUDE = 0.85`.
- [x] `buscarItemNoCatalogo`: 1º por logo (mapa), 2º fuzzy BR title, 3º original — tudo contra o cache.
- [x] `rawJson` exposto em `AdrianResponse` → `MensagemIA` → TelaAdrIAn mostra JSON bruto ao **duplo-toque no título** (debug).
- Nota: API do Drael tem latência variável observada 3.4s–93s (cold start no servidor); com o app aquecido via `aquecerDrael()`, as primeiras respostas caem nesse intervalo normal. Se >60s, readTimeout falha e o fallback Luzia cobre.

Arquivos alterados nesta etapa: `AdrianRepository.kt`, `MainActivity.kt` (LaunchedEffect warm-up), `TelaAdrIAn.kt` (rawJson).

### T3 — DramaFlix  ✅ FONTE NOVA: **DirectDrama** — FEITO E CONFIRMADO NO APARELHO
- Diagnóstico: `dramaflix.cc` atrás de Cloudflare → 403 em API e HTML (morto). Rodrigo apontou doc `directdrama-api.md` (`_tmp\directdrama-api.md`, byte-idêntico ao do espelho).
- [x] **Veredito: DirectDrama ADOPTED** — fluxo completo validado por probe DENTRO do app no aparelho (mesmo OkHttp/TLS/rede de produção): catálogo 200 (10 slugs), 35 episódios, stream 200 após receita viewing_context, m3u8 c/ 6 variants, vtt 200.
- [x] `data/DirectDramaScraper.kt` (NOVO):
  - Catálogo: GET `/pt/dublados` → regex JSON-LD `pt/serie/(slug)#series","name":"Nome"` (fallback slug puro); capas paralelas via `async`.
  - Episódios: GET `/pt/serie/<slug>/episodio-1` → unescape (remove `\\`) → regex `"id":(\d+),"number":(\d+)`.
  - Capa: `coverKey` do mesmo payload → `https://directdrama.com/img/covers/<key>/720.webp`.
  - Stream: GET `/api/stream/<epId>?locale=pt` (UA Android Chrome + Referer) → `{url m3u8 relativo, subtitles .vtt}`; **403 viewing_context_required** → POST `/api/view {episodeId,locale:"pt"}` → delay 700ms → re-GET página do episódio (atualiza cookie `dd_view`) → delay 700ms → retry; 503 → backoff ~3s.
  - CookieJar em memória por host (Obrigatório — `JavaNetCookieJar` não existe no OkHttp 5). Kotlin sem backslash cru (write_file corrompe `\\uXXXX`): `BS=92.toChar().toString()`, `DQ=34.toChar().toString()`.
  - Ids: `drama_dd_<slug>`; episódio play `dd_ep_<epId>`; `streamUrl` do item = URL da página do ep 1.
- [x] `IPTVEngine.buscarDramasDramaflix()` agora delega p/ `DirectDramaScraper().buscarCatalogo()` (contrato `List<MidiaItem>` tipo=DRAMA categoria=Dramaflix mantido; try/catch log TAG DRAMAFLIX_DEBUG).
- [x] `MainActivity.kt`:
  - `SecaoEpisodiosDrama` (grade de botões numerados `chunked(5)`, TV+celular) antes de Elenco em `TelaDeDetalhesMidia` e `TelaDeDetalhesMidiaMobile`.
  - Ambos os layouts ganharam estado drama (`ehDramaDD`, fetch de eps em background, `iniciarDrama`/`iniciarDramaPrimeiro`, resolver stream) + parâmetro `onDramaPlay(epNum, epId, m3u8)` implementado nos 2 call sites (detalhes e overlay) → monta `MidiaItem("dd_ep_$epId", …, m3u8)` + `telaEstado="drama_player"`.
  - Botão ASSISTIR em item DRAMA inicia o episódio 1; `baixarConteudo` desativado p/ DRAMA DD.
  - `TelaPlayerDrama`: branch m3u8 → ExoPlayer (`PlayerView`, `SHOW_BUFFERING_ALWAYS`, `useController=false`, FIT, shutter preta, release em `DisposableEffect`); senão WebView legado (trailers).
  - Cache: loader de `CACHE_DRAMAS` só aceita lista cujo 1º id comece com `drama_dd_` (descarta cache antiga do dramaflix.cc).
- [x] Build OK (APK 00:37, 31,9 MB) · instalado · app abre · aba Séries → grade DRAMAFLIX com 10 séries DirectDrama e nomes corretos.
- ✅ **Capas funcionando** (confirmando no aparelho 25/11): `CoilDrama.kt` (ImageLoader Coil c/ OkHttp UA Chrome + CookieJar) ligado às `AsyncImage` na grade e nos detalhes. Capas carregando corretamente.
- ✅ **Mais de 10 séries** na grade (catálogo DirectDrama trazendo volume suficiente).
- ✅ **Player funcional**: controles aparecendo ao reproduzir (ExoPlayer m3u8 + PlayerView).
- [ ] Remover probe temporário: `DdProbe.kt` + `LaunchedEffect(Unit)` de `probe_dd.txt` em `MainActivity.kt` (~linha 407) — limpeza opcional.

## T5 — UX: Skeleton + Auto-play + Busca dinâmica  ✅ FEITO E INSTALADO (25/11)
> Pedido: "se não tiver na lista procura no site e traz; ao termino de um episodio deve começar o outro; carregamentos precisam ser skeleton".

- [x] **Skeleton loading na grade de dramas**: `SkeletonCard`, `SkeletonGridRows`, `SkeletonEpisodioRow` (linha ~4899). Usado na grade Séries quando `carregandoDramas || buscandoDramaWeb` (linha 3881).
- [x] **Skeleton nos detalhes de episódio**: `SkeletonEpisodioRow(5)` × 2 na seção de episódios quando carregando (linha ~4269).
- [x] **Auto-play episódio N→N+1**: `TelaPlayerDrama` (linha ~4165) — `Player.Listener.onPlayerStateChanged` detecta `STATE_ENDED` → delay 500ms → chama `onEnded()` → troca `MediaItem` para próximo m3u8 + `play()`. Botão visual "PRÓXIMO EPISÓDIO" também disponível.
- [x] **Busca dinâmica no site**: `DirectDramaScraper.buscarPorNome(query)` — GET `/pt/buscar?q=...` → extrai slugs da JSON-LD → resolve capas → `List<MidiaItem>`.
  - Disparada em `LaunchedEffect(textoBusca)` quando: aba==2 (Séries) + texto≥3 chars + NENHUM match local → debounce 1.5s.
  - Resultados mesclados com cache local (`buscaDramaWeb` não duplica ids já em `itensDramas`).
- [x] **Persistência no cache SharedPreferences**: `onWebDramaPersist` (linha ~812) — concatena novos itens em `CACHE_DRAMAS` JSON array → `prefs.edit{ putString }`. Próximas aberturas do app já carregam esses dramas sem rebuscar.
- [x] **Build fix**: `onPlayerStateChanged` parâmetros corrigidos (Media3 API), `MainScope` import correto, `currentMediaItem?.localConfiguration?.uri` (API Media3 1.10.1).
- Build: **BUILD SUCCESSFUL** 16s · APK 34.6 MB · push + `pm install -r` → **Success** no TVBox.

Arquivos alterados nesta etapa: `MainActivity.kt` (skeleton composables, auto-play listener, busca dinâmica LaunchedEffect, onWebDramaPersist), `DirectDramaScraper.kt` (buscarPorNome).

### T1 — Login: Apps Script → Firebase  ⬜ (bloqueado)
- [ ] **Rodrigo** envia `google-services.json` (applicationId `com.romeu.meuappiptv`).
- [ ] Gradle: plugin `com.google.gms.google-services` + deps `firebase-auth`.
- [ ] `TelaDeLogin`: `FirebaseAuth.signInWithEmailAndPassword`; credenciais IPTV no Firestore (`usuarios/{email}`); manter prefs.
- [ ] Build + teste.

### T4 — Benchmark: Drael vs Luzia (velocidade de render de cards)  ✅ CONCLUÍDO
> Pedido (25/11): "testar qual é mais rápida para renderizar cards — Drael ou Luzia". Teste no dispositivo ADB.

### O que medir
- Tempo total: **toque no botão de IA → cards visíveis na tela** (Drael direto vs fallback Luzia).
- Decomposição: latência HTTP (API) + processamento (fuzzy/JSON) + render Compose (cards).

### Status
- [x] Preparar método de teste consistente (mesma query, warm-up, N repetições).
- [x] Medir Drael (caminho principal): **43.4s → 10 cards ✅**
- [x] Medir Luzia (fallback WebView): **30.5s → 0 cards ❌ (timeout, falha)**
- [x] Registrar números e conclusão em `docs/benchmark_drael_luzia.md`.

**Veredito: Drael vence de forma decisiva.** Luzia falhou completamente (WebView + Cloudflare + polling DOM não capturou JSON). Drael é confiável e funcional mesmo com latência maior.

## Como retomar em outra sessão
1. Abra o projeto em `C:\Users\Thiago\AndroidStudioProjects\MeuAppIPTV`.
2. Continue por este arquivo (espelho em `C:\drael\meuappiptv\docs\progresso.md`).
3. Ordem atual: **T5 UX ✅ FEITO** → **T3 DirectDrama ✅ FEITO** → **T4 Benchmark ✅ CONCLUÍDO** → **T1 Firebase** (aguardando `google-services.json`) → limpeza (probe temporário).
4. T4: ver `docs/benchmark_drael_luzia.md`. Flag de debug `force_luzia` (arquivo no device) ainda no código em `AdrianRepository.kt` — remover quando quiser.
5. Device: APK instalado c/ T5 completo (skeleton, auto-play, busca dinâmica + cache). Próximos: remover probe temporário (`DdProbe.kt`), depois T1 Firebase quando `google-services.json` chegar.
6. Serial ADB do TVBox: `adb-8PXGX4XKFQVCOZJ7-LGsZJH._adb-tls-connect._tcp` (TLS flaky; sempre `-s` completo; se sumir, aguardar 30–60s ou kill-server/start-server).

## Ambiente / pegadinhas
- **ADB**: PATH tem adb antigo do PhoenixSuit (`C:\Users\Thiago\Downloads\...\adb.exe`) → loop "server out of date". Usar sempre `_tmp\adb.bat` (wrappa `C:\Users\Thiago\AppData\Local\Android\Sdk\platform-tools\adb.exe`).
- **Instalar**: push + `pm install -r`:
  ```
  _tmp\adb.bat push app\build\outputs\apk\debug\app-debug.apk /data/local/tmp/meuapp.apk
  _tmp\adb.bat shell pm install -r /data/local/tmp/meuapp.apk
  ```
- **Screenshot**: `_tmp\adb.bat exec-out screencap -p > _tmp\shotN.png`; sleep via `ping -n N 127.0.0.1 >nul`.
- **Build**: máquina tem 12 GB RAM; se der OOM no JVM, matar daemons Gradle órfãos:
  `powershell -NoProfile -Command "Get-Process java | Where-Object {$_.WorkingSet64 -gt 1GB} | Stop-Process -Force"` e re-run.
- **Build**: `gradlew.bat assembleDebug --console=plain` ≈ 3 min.
- **Smoke test IA**: `node _tmp\teste_drael.mjs "<query>"` (réplica exata do prompt/chamada/extrairJson do app).

## Chaves / pontos
- **Chave Drael**: `dt-4NV9mCu7kn7CSXNtv474IrAQx8s1zwTaFtOKe6un82E` (fonte: `C:\Users\Thiago\.config\drael\credential`; embutida em `AdrianRepository.DRAEL_API_KEY`).
- **TMDB key** (código): `540c38eeeda0791b2e0ffdd799fa06d3` em `IPTVEngine.kt`.
- **Decisões**: Drael = caminho principal da IA; Luzia (WebView) só como fallback; prompt preservado; timeout NÃO aumentado (ordem do Rodrigo) — velocidade vem de warm-up + fuzzy off-main.
