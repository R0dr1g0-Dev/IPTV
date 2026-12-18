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

