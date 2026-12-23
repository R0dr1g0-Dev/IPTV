## T440 (19/12) — boot rápido + cache persistente + banner antes do corte
> - [x] `data/HomeCache.kt`: JSON em filesDir (populares/series/lancamentos/pessoas) com TTL 12 h; splash branch carrega do cache e **pula a cadeia TMDB** quando fresco; grava no fim da cadeia e no refill pós-VOD.
> - [x] Corte splash→home espera o banner (`waitHero` cap 5 s; cache = na hora) — acabou a home sem banner na frente do conteúdo.
> - [x] Splash “mais lenta” = espera vídeo + dado pronto (pedido Rodrigo).
> - [x] Tira warm: splash t03–t08, home com banner no corte t10 (`warmB_t10`). Push 185 com foto; commits+push ok.
> - [ ] Rodrigo valida o boot novo na box (1ª = frio grava; 2ª = quente instantâneo).
> - [x] **T440e (noite)**: índice M3U também cacheado (boot quente sem rede antes do corte); corte com **cross-fade 450 ms** (sumiu o frame preto); **sem loop** do vídeo (pedido dele — o reinício também quebrava a experiência), grace de 1,6 s após o vídeo acabar; pre-aquece hero **sem delay de 350 ms** (banner primeiro no desenho). Rodrigo vai mandar vídeo de 15 s: trocar `res/raw/splash_video_h.mp4` quando chegar.
> - [ ] Vídeo novo de 15 s do Rodrigo (watcher TG).
> - [x] **Auditoria Romi Play (push 189)**: stack (Compose, MainActivity:221/283, TelaSplash TelaLoginSplash.kt:75), rede (OkHttp manual, chave hard-coded IPTVEngine.kt, cadeias sequenciais), endpoints TMDB+dono com linhas, PerfilDispositivo.kt:73-90 avaliada (correta p/ 2 GB), cache Room tmdb_cache TTL 12 h já existe (DramaflixModels.kt:35 + IPTVEngine.kt:345) — o que pesa é o re-decode de imagens (Coil disco sobrevive); splash: cap de espera 8 s → **15 s** (spec dele), vídeo do repo = 4,08 s até o dele chegar.
> - Otimização PAUSADA até o vídeo novo (palavra dele).
> - [x] **T441 — entrega da medição do boot** (push 192/193): marcadores `Log.i("BOOT", t0_create/t_cut/t_banner)` + `_tmp/_bootmeasure.cjs`. Base: warm banner 5,5 s/corte 6,7 s; cold 9,25 s. C1 cadeia TMDB paralela = PIOROU cold (9,9-10,6 s) → revertida. C2 pré-aquece fileiras 1-2 (posters w500 + perfis w185) = fileiras pintadas no corte (t441_home_final). C3 crossfade off no LIMITADO. Depois: warm banner 4,9 s/corte 6,4 s; cold 9,3 s. Gargalo restante = init do app na box (~4-6 s), não o dado. Lista "itens 1 a 7" do Rodrigo chegou cortada — pedido reenvio.

> - [x] **T442 — itens faltantes da lista do Rodrigo (push 195)**: item 1 = único `original` no boot era o hero estático (TelaHomeFeed.kt:160) → w780/w500; item 2 = pré-aquece mínimo no LIMITADO (2 slides do pager + 8 perfis; pôsteres lazy) e folgado no ELEVADO; item 3 = chave TMDB → `BuildConfig.TMDB_KEY` via local.properties (bug do espaço no fim da linha → 401 → home vazia, corrigido com trim()); bônus = espera do corte em relógio de parede (ticks da box viravam ~600 ms). Números: cold corte 8,5 s (base 9,25); warm 6,9/5,7 (ruído ±0,5).

> - [x] **T443 (push 197)**: vídeo splash NOVO de 15,02 s com áudio (aac) no raw; loop de ticks do T431 removido (segurava o corte até o vídeo acabar — corte em +15 s mesmo com dado em +7 s); `TMDB_HTTP` loga todo não-200 + mensagem de home vazia no topo do feed; medianas warm ×3: corte 5979 ms / banner 5959 ms (melhor que a base 6700/5500). Pendente: chave TMDB nova (painel dá 401 — ele cola) e o texto do item 4 ("SUBIDA DO APP") que chegou cortado.

> - [x] **T444 (push 199)**: faixa do cabeçalho home (barra ROMI + botões + cauda) removida nos dois layouts + contentPadding do feed 96→4 dp (banner colado no menu, topo inteiro); chave TMDB NOVA girada no painel via headless (login RomeuRdg, aba Chave Regenerada): `9a4ddadb9e1808771fdb23a3af6d5c14` em local.properties, boot sem TMDB_HTTP, dados frescos. Pendente: texto do item 4 ("SUBIDA DO APP") que chegou cortado.

> - [ ] **T445 (plano escrito, push 201+203)**: correções de 20/12 do Rodrigo — `docs/plano_T445.md`: tirar Pessoas populares da Home; teclado no layout da foto (grade alfabética 7/linha + fila 123/lixeira/⌫/Buscar, foco âmbar preenchido); cards filmes|séries 2:3 sem esticar; bugs (clique não abre, borda da tecla some, UP no teclado); splash mín. 4 s; **chave ApiShort no Firebase** (`app_config/apishort` já existe e é adotada no sync — publicar `vbs_50583d…`, constantes do código viram fallback). **Sem teste de TV hoje**; amanhã em lotes.
> - [~] **T445 em execução (20/12, sem TV até liberação)**: código dos 4 lotes feito — A: Pessoas populares fora da Home + card 2:3 com título abaixo (CardsChipsFiltro) + splash mín. 4 s (T0_APP_MS); B: teclado no layout da foto (grade alfabética 7/linha + fila 123/🗑//BUSCAR, foco âmbar preenchido) + borda virou último modifier (bug da borda) + UP/DOWN por linha (onPreviewKeyEvent + matriz FocusRequester); C: `obterOuTmdb`/`itemTmdb` no engine + clique com fallback TMDB nos 10 call sites (bug do clique que não abria); D: `KEY_PRIMARY` = chave nova + `publicarChaveRemota` (app logado publica o anel no Firestore, regra nega anônimo). Build OK (2m41s, push 207). Falta: install + prints na TV + Global Conecta.
> - [~] **T446 (20/12, push 210)**: pendências do Rodrigo — teclado UP (fila de ações = linha 0 da matriz); player OK alterna barra com `faltam` + -30s/Tocar/+30s; 4K fallback (onPlayerError + timeout 12 s sem duração); ON_PAUSE pausa o player; busca spinner no debounce + dublados primeiro; detalhes com `key(item.id)` (âncora); splash sem ícone (1dp transparente — `@null` quebrava com NotFound). Build ok, instalado, barra confirmada na TV. Falta confirmar UP do teclado e pausa no fundo trocando de app.
> - [x] **T448 (21/12, push 221)**: player YouCine — OK = play/pause direto + barra focando Pausar/Tocar; seta pra baixo abre painel esquerdo (Idioma / Resolução via qualidades / Proporção da tela: Tela cheia, Normal, 16:9, 4:3); cards da grade por gênero em 2:3 retrato. Painel confirmado na TV.
> - [x] **T449 (21/12, push 225)**: player YouCine — fora -30/+30/Tocar, só ícone play/pause; opções na parte inferior (Idioma/Resolução/Proporção, linha rolável); perfil VOD rápido (500ms/30s) separado do ao vivo; spinner em IDLE+BUFFERING; fallback 12s re-prepara com 1 versão.
> - [ ] **T452 (23/12) — Configurações/controle**: Column sem `verticalScroll` (conteúdo passava da tela, não descia à seleção) + seção "Controle pelo celular" sem gate (agora só TVBox; celular = tela de controle). Voltar preso no Xiaomi: `onVoltar` só mudava `abaAtiva` (telaEstado ficava `"controle"`) e `TelaControleCelular` sem `BackHandler` → fix: `telaEstado="home"` + BackHandler. Cores/temas vivem no Perfil (5 paletas) — sem seção de cor em Configurações. Watcher: flag "digitando" expira em 90 s (antes ficava até o próximo terminal).
> - [ ] **T451 (23/12) — controle da TV pelo celular**: logcat provou só `cima` chegando; celular manda `esquerda`/`direita`/`home` e o mapa da TV só conhecia `esq`/`dir` (→ -1, sumia) e sem `home`. Fix: mapa aceita os dois nomes + `home`/`back`, e o listener ouve `SESSAO_TV` **e** `SESSAO_CONTROLE` (podem divergir; dedup por `controleTs`). Falta retestar os 6 botões no celular.
> - [ ] **T451b — delay pós-início na TVBox** (PROSB3000, 2 GB): boot quente 4,6–5,3 s até o banner, mas no corte a main thread trava: `Skipped 118 frames` / `Davey! 2086–5218 ms` + GC de 22–40 MB a cada 1–2 s pós-home (canais 2390 + VerTudo + KidsIndex 2307 VOD) e `GmsClient`/`DeadObject` a cada ~5 s (Cast). `InputDispatcher` já derrubou evento por 24,4 s. Alvo: diferir KidsIndex/Cast do 1º frame e reduzir alocação no boot da home.
> - [ ] **T451c — TV nova ROKU encontrada**: AOC•Roku TV **"TV CASA GOMES"** (sala de estar) em **192.168.1.160:8060** (ECP), serial X03200HUPDNP, fw 16.0.4, Wi-Fi HOME 5G, `developer-enabled=false` — sideload exige ligar o modo desenvolvedor (Home 5× + OK). Falta decidir: app via loja Roku ou sideload quando o dev mode ligar.
> - [ ] **T450 (23/12) — busca de Dramas: título fora da lista não aparecia**: API APIShort só rodava com 10+ chars (5–9 caía só no Room/Firebase, vazio na 1ª vez) → API passa a rodar com 5+ (debounce 1,5 s já protege o budget). Causa 2: Passo 2 re-exigia `bateBusca` em tudo (hit fuzzy da API sem a query verbatim era descartado) e o filtro padrão DUBLADO escondia título só-legendado → hit de `buscaDramaWeb` entra como veio; na busca, versão não esconde (mostra as duas, dublados primeiro). Falta validar na TV/celular com título fora do catálogo carregado.

## T439 (19/12) — feedback do TG: banner fluido + bordas de foco
> - [x] **Banner**: na TVBox o giro era `scrollToPage` (pulo seco, decisão T432 de poupar GPU); voltou a `animateScrollToPage` com tween 900 ms (LinearOutSlowInEasing) — pedido "animação fluida".
> - [x] **Menu**: `efeitoFocoUniversal` ganhou parâmetro `forma` (Shape) — o anel de foco agora contorna a forma real do elemento (pill 50dp no chip, 8dp na tecla) em vez de retângulo 10dp por dentro; borda do chip inativo virou `White 28%` (NoiteBorda sumia no painel do Rodrigo).
> - [x] Tecla do teclado lateral já mantinha borda âmbar no foco (T434) — confirmado no código.
> - [ ] Perguntas no TG (msg 167): apk antigo vs novo nos itens menu/teclado; se o travando do banner é só na troca de slide.
> - [x] **Foto do Rodrigo (tv real)**: chip selecionado sem pilula ambar (texto preto no escuro) + anel de foco sumindo por um momento. Correções: estado de foco dos chips subiu pro menu (`chipFocado` na Row — remember por chip zerava em recomposicao); borda do chip focado = AmbarClaro no próprio chip; import AmbarClaro em Estetica.
> - [x] Observação no box: após OK num chip, o traversal do D-pad pode puxar o foco pra fora do menu (anel no avatar R) — provável causa do “anel sumiu”.
> - [x] **Bug do avisa**: `AVISA_FOTO=_tmp\x.png` (barra invertida) e `set VAR=v & cmd` (espaço no fim) quebravam o `[ -f ]` → texto sem foto; fix = barra normal + `set "VAR=v"` (push 176 chegou com foto). Registrado no AGENTS.md.
> - [x] **Correções do anel + boot (T439e)**: anel invisível no chip selecionado+focado (âmbar sobre âmbar) → novo parâmetro `corFoco` no `efeitoFocoUniversal`; chip selecionado+focado usa anel escuro `0xFF241A02`. Foco pós-OK: `FocusRequester` por chip + `pedidoFocoChip` (LaunchedEffect 150 ms). Boot: corpo da home extraído (`ConteudoHome`) e composto EMBAIXO do `TelaSplash` — rede começa durante o vídeo; sem tela preta nem carga por partes no corte.
> - [ ] Rodrigo confirma no remote: anel no selecionado focado + boot limpo.
> - [x] **Video do menu (push 183)** + diagnóstico do pilula-sumia: log `MENUATIVO` provou `ativo=true` com a pilula ausente na tela → o `background` do modifier do chip não pintava com foco no menu; **pilula virou camada filha** (`Box(matchParentSize.clip.background(Ambar))`) → sempre pinta (crop_menu4: foco em Filmes + pilula no Início).
> - [x] **Boot sem tela preta**: home fora do `when` (slot único `home|splash`) — o corte splash→home não recria o nó (stripC_t07 = home carregada no frame seguinte ao splash); `ImageLoaderComTeto` amostra 480 px quando o request vem sem tamanho (decode leve na box).
> - [x] Push 184 com crop da pilula corrigida; commits+push ok.
> - [ ] Rodrigo re-testa: menu (foco em 3 itens) + boot limpo.
> - Prints `t439e_focoSel`, `t439d_home`, `t439b_posOK2/posDIR2`; commits+push ok.

## T438 rodada 2 (19/12 noite) — os 4 bugs do TG + busca só no OK
> - [x] **B4 busca "infe"**: pool de 4 fontes TMDB (search p1/p2 + discover popular + top_rated), cache Room, ordenação substring-primeiro — "Assim na Terra Como no Inferno" entra na 1ª página do grade.
> - [x] **Busca só no OK**: `buscaDigita` (campo) vs `busca` (commit no OK; celular/IME commita ao vivo); LIMPAR limpa os dois. Testado na box: digita "infe" → fileiras normais; OK → grade "Resultados para infe".
> - [x] **B3 teclado lateral**: LIMPAR/OK movidos para CIMA do QWERTY (`TecladoOnScreenTv`).
> - [x] **B2 contraste/borda**: chips inativos com borda cheia + texto alpha 0.7 — visível no print.
> - [x] **Gate de fileiras (GatedRowHome) REVERTIDO**: na box as fileiras sumiram (tela preta); home voltou normal sem ele. Lagadinha de abertura fica pra outra tentativa.
> - [ ] **B1 (DOWN 2×)**: não reproduzido limpo (matriz salta 1 fileira); do chip do menu o DOWN perde o foco (vai pro root) — se ele repetir, investigar aí.
> - Build instalado na TVBox; prints `_tmp/t438j_semOK.png`, `t438j_comOK.png`, `t438n_home.png`. Commit + push ok.

## T438 (19/12) — Âncora de foco no banner (TVBox) + splash horizontal nova
> - [x] Plano aprovado por Rodrigo (`docs/plano_ancora_tvbox.md`) antes de mexer.
> - [x] `FocoHome.kt` novo: matriz de foco linha×coluna da Home (mesmo padrão da
>       grade da busca T436): âncora = 1º card da 1ª fileira; DOWN no banner cai nela
>       (botão Assistir `down` + intercept do Box do hero); UP volta ao banner;
>       DOWN repetido desce fileira a fileira (coluna clampada); LEFT/RIGHT fica com
>       o Compose (card a card).
> - [x] Fileiras lazy: salto vertical comandado (`pedidoVertical`/`vaiParaAncora`):
>       scroll-to-item + requestFocus quando a vizinha está descompessa; itens da
>       LazyColumn viraram SEMPRE-presentes (índice fixo por fileira) — o conteúdo
>       é que aparece quando tem dado.
> - [x] Intercept de UP da home (T434 E2 → menu do topo) agora só age com foco
>       fora dos cards (`linhaFocada == null`); em card, o UP da matriz responde.
> - [x] Bug achado no caminho: DOWN do menu chamava `MenuTopoNav.focarHero` que o
>       `onDispose` de OUTRA página do pager zerava (e o evento era engolido = DOWN
>       morto) — registro agora sai só se ainda for dele + fallback geométrico.
> - [x] Splash HORIZONTAL na TV = vídeo do Rodrigo (1280×720 h264) em
>       `res/raw/splash_video_h.mp4` (TelaSplash já escolhe por `ehTelevisao`).
> - [x] Testado na TVBox (192.168.1.76): prints/ua-dumps da cadeia
>       menu→hero→âncora→fileira→fileira e subida de volta; prints `_tmp/tv438_*.png`.
> - Obs: keycodes do D-pad no adb: 19=UP, 20=DOWN, 21=LEFT, 22=RIGHT (21≠UP!).

## T437 (19/12) — Firestore: regras finais + pipeline de dramas no R2 validado
> - [x] Regras novas (plano T437) publicadas: `usuarios` só auth (sonda: 403 sem auth, GET e PATCH); aberta nome-a-nome o resto — bug do OR do wildcard `/{document=**}` fechado.
> - [x] Regra nova tinha apagado o pipeline de dramas: `drama_videos` (links R2), `drama_fila` (fila que o PC consome sem auth), `drama_episodes`, `app_config` → 403. Regras finais cobrem as quatro (fila/vídeos/episodes abertas; app_config leitura aberta, escrita auth).
> - [x] Consumidor da fila (`_tmp/consumir_fila.mjs`) tinha 3 bugs: `pagePageSize` (inválido → fila “vazia”), `api()` só aceitava `{` (dramabox devolve array), platform do id (`split('_')[0]` = “drama”) → todos corrigidos.
> - [x] `_tmp/hospedar_eps.mjs`: ffmpeg/ffprobe fora do PATH (agora ffmpeg-static/ffprobe-static do `_tmp`) + **suporte a .mp4 direto** (APIShort/dramabox devolvem mp4, não HLS).
> - [x] EP1 de “Me Rejeite, Rei Dragão” (drama_as_dramabox_42000022423) hospedado: 16,8 MB h264 → R2 → link gravado em `drama_videos/…/Ep1.videoUrl`; fila drenada. URL do R2 responde 200 video/mp4.
> - [x] ffprobe do PC: `require('ffprobe-static')` devolve `{path}` (não string) — corrigido; metadados do doc (codec/resolucao/durMs) agora saem certos (h264 720x1280 · 150 s).
> - [x] Vírgula na chave do R2 quebra o SigV4 (`SignatureDoesNotMatch`) — chave agora sanitiza vírgula → `-`.

## T436 (19/12) — pedido Telegram: 6 ajustes de D-pad/TV no app Android
> - [x] 1. Login: na TV campos 520dp, fontes/botões/QR maiores (`tvLogin` em TelaLoginSplash).
> - [x] 2. Teclado do sistema não abre no foco: cortina transparente no `CampoLogin` — só OK/click arma o campo e mostra o IME (mesmo padrão da CaixaDeBusca).
> - [x] 3/4. Busca estilo Netflix já existia (gaveta 30/70 + TecladoOnScreenTv); grade de resultados agora com foco nas 4 direções (matriz de FocusRequester linha×coluna).
> - [x] 5. UP a partir da 1ª fileira → `MenuTopoNav.focar` (menu do topo) em FileirasNetflix (onPreviewKeyEvent).
> - [x] 6. BACK no player já fechava (BackHandler TelaDeVideo:276) — veio no APK 23:42.
> - [x] APK novo instalado… TVBox caiu (offline) — install roda em loop de fundo; Rodrigo testa amanhã (estava na casa do vizinho).
> - Obs: a lista dele chegou via Telegram e o vocabulário (EditText/nextFocusUp/KEYCODE_BACK) era do app Android — não do wgt.

## T436 (19/12) — Romi Play na TV Silva (wgt) + TizenBrew
> - [x] Wgt assinado instalado na Samsung (192.168.1.3, Tizen 10 / UN55U8600FGXZD): pipeline = **Apps2Samsung CLI** (`_tmp/_a2s/apps2samsung-cli.exe install _tmp/_romi.wgt --tv <ip> --local-ip <ip>`), que cria certificado público + profile sozinho (login Samsung account no browser) e re-assina o pacote.
> - [x] Causa do `install failed[118, -4] "Load archive info fail"`: **id do pacote empoeirado na TV** (várias tentativas com `Meuappiptv`). Trocando o id (`RomiplayT1` → a2s remanejou p/ `hnNbXF1Hky`) instalou 100%. Lição: id travado na TV = trocar o id (mesmo truque do config.xml do TizenBrew).
> - [x] sdb 2.3.2 puro não registra o wgt nesse firmware; o cliente node do repo SushyDev/tizen-homebrew (`_tmp/thb/…`) empurra mas o `vd_appinstall` só responde via a2s.
> - [x] **TizenBrew instalado** na TV (GJBBYNLkgP) — instala pacotes pelo celular/PC daqui pra frente.
> - [x] `webapp/tizen/config.xml`: id `RomiplayT1.RomiplayT1` (a2s remaneja por TV), privileges internet/tv.inputdevice/application.launch/unlimitedstorage, features screen.size.all/web.service, `access origin="*"`.
> - [x] App lanitado na TV via `apps2samsung-cli launch hnNbXF1Hky.hnNbXF1Hky`.
> - Falta (Rodrigo): confirmar na tela o que o Romi Play mostra (splash/login/home) e testar D-pad/BACK no wgt (C4-c do T435).

## T434 (18/12) — BACK, UP→menu e controle no app
> - [x] E1 teclado lateral: `readOnly` na TV (sem IME nativo) + borda âmbar no foco da tecla — `17722ff`.
> - [x] E3 BACK do controle fecha Configurações — `17722ff`.
> - [x] E2 UP do controle lá de baixo volta o foco ao menu do topo (`MenuTopoNav` singleton + `onPreviewKeyEvent` na home); banner para de "roubar" o UP.
> - [x] E5 cascata do BACK: aba ≠ Início → Início; player → volta sem diálogo; "deseja sair?" só na home.
> - [x] E4 **Controle TVBox** no app do celular (`TelaControleCelular.kt`): parear por código de 6 dígitos estilo AnyDesk (TV mostra em Configurações; ex. 625605), D-pad + VOLTAR/PLAY/HOME via `controle`/`controleTs` na mesma sessão Firestore, e busca "Enviar pra TV" que abre o título na TVBox (`abrir`/`abrirTs`). Entrada: Perfil → "Controle TVBox". Convive com o pad do site (mesmo doc).
> - Falta: instalar o APK no celular do Rodrigo e testar pareamento (sem adb no celular).
> - Detalhes: `docs/plano_t434_status.md`.

## T433 (18/12) — rodada TV/Site do Rodrigo
> - [x] P0 banner site: pointer-events (só o slide .on clica) — deploy ?v=t433.
> - [x] P1 MenuTopoTV no lugar do NavigationRail (Início/TV/Filmes/Séries/Dramas/Jogos[/Kids] + Buscar + config); celular mantém nav de baixo.
> - [x] P3-a QR login: "Entrar com QR code (celular)" na tela de login: sessão Firestore sessoes/{id}; site ?sess= confirma (PATCH ok + credenciais); TV entra sozinha via listener. Testado na caixa (QR → PATCH → splash → home).
> - [x] P4 FileirasNetflix: abas Filmes/Séries na TV = fileiras por gênero (TMDB discover, cache 12 h) + Top 10 numerado; busca filtra as fileiras.
> - [x] P2 TecladoOnScreenTv: QWERTY na tela na gaveta de busca da TV (ref do mini teclado viral); digitação testada com "char".
> - [x] P3-b controle: pad #controlePad no site (?sess=) grava controle+ts; TV escuta a sessão (prefs SESSAO_TV) e despacha keyevent no decorView. Testado: baixo move/rola e ok clica.
> - [x] PEGADINHA density: TVBox 720p@240dpi = swDp 480 → todo `smallestScreenWidthDp >= 600` era FALSE na caixa (gaveta, hero 12 s sem tween e foco leve não ativavam). Corrigido: `swDp>=600 || uiMode==TELEVISION` (ehTvB4/ehTvHero/ehTvFoco).
> - [x] KeyEvent: o constructor 3-arg não resolvia em Kotlin; usar 2-arg e dispatch no `rootView` (ComposeView isolada descartava o evento).
> - [ ] P4 no site (fileiras no webapp) + respostas das perguntas em aberto do plano (ordem do menu, QR site vs app, teclas do controle).
> - [x] **Feedback YouCine do Rodrigo (TG)**: gaveta de busca virou estilo YouCine — teclado encostado à ESQUERDA (scrim 0.12, não escurece), conteúdo à direita continua visível; com busca ativa a direita vira **grade de 4 colunas** dos resultados; sem busca = fileiras Netflix + Top 10.
> - [x] Crash da grade: `LazyVerticalGrid` dentro de `Column(verticalScroll)` = altura infinita (FATAL em cada measure) → reescrito como `LazyColumn` com fileiras de Rows de 4 cards (peso 1).
> - [x] **Rodrigo pediu MOCK antes**: `_tmp/_mock_3070.html` + screenshot do eyes → TG. Depois executado: split FIXO 30/70 (Coluna busca: campo + `TecladoOnScreenTv` com `weight(1f)`; coluna filmes: fileiras/grade), grade em **5 colunas** com cards **verticais** (240 dp), "Nada encontrado" quando vazio.

