# Checklist — App Android × versão Web/Tizen (T36–T40)

> Analise os dois lados em 11/12/2026. Fonte do Web: `webapp/` (JS vanilla + hls.js/mpegts.js, sem build).
> Registro de execução no topo de `docs/progresso.md`.

## 1. O que o app Android tem (inventário)

- **5 abas**: Início (hero TMDB giratório, Continuar Assistindo, rails personalizados, aniversário) · TV (2.878 canais, grupos, EPG, zapping ↑/↓, QUALIDADE, guia de programas) · Filmes/Séries (categorias, TMDB, elenco, trailer) · Perfil (questionário, 5 temas, favoritos, histórico gerenciável, chaves APIShort, time do coração).
- **Dramas**: DramaFlix + APIShort (chaves que se renovam sozinhas, catálogo PT-BR, dublado×legendado, progresso por episódio estilo reels, favoritos ancorados, catálogo próprio).
- **Jogos**: ESPN (23 ligas BR), placares ao vivo, classificação, detecção de gol + comemoração, hino do time, painel "Canal a ser transmitido" (EPG×jogo).
- **IA Luzia/Drael**, **Busca IA**, **tela de Ator**, **Kids** (aba própria), **Aleatório** animado.
- **Infra**: Firebase (login, `user_prefs`, `drama_episodes`, catálogo), Room, cache TMDB/EPG, Chromecast, verificação de update (`update.json`), release + Baseline Profile.

## 2. O que a versão Web já implementa (T36–T39)

- [x] **Ao Vivo**: índice M3U do painel, chips de grupo com contagem, grid lazy (2.878 canais), busca, long-press/menu → sheet (assistir/copiar).
- [x] **Filmes**: 35 categorias (pula "VER TUDO" vazia), pôsteres, mp4 no `<video>` nativo.
- [x] **Séries**: categorias → séries → episódios agrupados por temporada; "Voltar às séries".
- [x] **Detalhe da mídia (T37/T39)**: capa/título/categoria + Assistir; **TMDB** (sinopse, ano, gêneros, duração, ★ nota), **trailer** (YouTube), **sugestões** que casam com o painel.
- [x] **Player**: hls.js (`.m3u8` appending) → fallback **mpegts.js** (mp2t cru) → nativo; proxy unificado (`/proxy/` LAN, `/api/proxy` Vercel) com streaming; play/pause, seek, mudo, tela cheia, anterior/próximo ep, auto-avança no fim; "🔊 Ativar som" (autoplay barrado).
- [x] **EPG agora/próximo** no player (parser XMLTV próprio + cache IndexedDB + match em 3 passes).
- [x] **Login Firebase por REST** (identitytoolkit + `usuarios/{email}` → userIptv/passIptv), sessão em localStorage, "Continuar sem conta", Sair.
- [x] **D-Pad** (setas/OK/voltar) + **layout responsivo celular×TV** (bottom nav no celular, abas na topbar + cards grandes na TV).
- [x] **PWA**: manifest + ícones PNG (192/512) + apple-touch-icon; **pacote Tizen** `webapp/tizen/` (config.xml + `build_wgt.ps1` → `.wgt`).
- [x] Configurações do painel (user/senha/base) em localStorage.

## 3. O que falta na Web | Tizen — **aplicado no T40** (11/12, exceto IA a pedido do Rodrigo)

### 🔴 Alta — paridade de uso diário  → ✅ todas
- [x] **Home (Início)** — hero TMDB giratório (cache 12 h) + rails de populares + Continuar Assistindo + banner de aniversário; clique casa com o painel (abre com stream) ou cai no detalhe TMDB (sinopse/trailer/sugestões).
- [x] **Favoritos** — estrela no detalhe, âncora "⭐ SEUS FAVORITOS" no topo de Ao Vivo/Filmes/Séries/Dramas, espelho Firestore `user_favoritos/{email}`.
- [x] **Histórico / Continuar Assistindo** — posição gravada a cada 10 s; rail na Home com barra de progresso; retoma do ponto (filmes, série e drama).
- [x] **Busca sem acento** — `M3U.bate` (NFD + ignora espaços, igual `bateBusca`); "caze" acha "Cazé TV" (16 canais no smoke).
- [x] **Qualidade / unificar canais** — `unificarCanais` portado (**3.023→2.075 canais, 295 agrupados** = igual ao Android); botão QUALIDADE no player (sheet + D-pad ←/→); toggle nas Configurações.
- [x] **Zapping de canais** — ↑/↓ (e ChannelUp/Down do Tizen) trocam de canal sem sair do player.

### 🟠 Média — conteúdo extra do Android
- [x] **Jogos (ESPN)** — `espn.js` + `jogos.js`: 23 ligas × hoje+semana, seções AO VIVO/HOJE/dias, placar ao vivo (poll 2 min) + flash de GOL, filtros (Todos/Hoje/Semana/Ao vivo/Brasil), "onde passa" (canais por time → sheet), classificação por liga (top 12). Cache 4 h. *(Comemoração em canvas + hino ficam pra depois.)*
- [x] **Dramas** — `dramas.js`: APIShort (9 plataformas, 7 chaves round-robin, alerta de renovação no 401), filtro PT-BR, chips plataforma + 🔊DUBLADOS/LEGENDADOS/TODOS, favoritos, progresso por ep (✓ vistos, ASSISTIR = 1º não-assistido, avança sozinho), eps em lote (shortmax/dramabox/reelshort/goodshort) + por unidade (vigloo/netshort/shortwave).
- [x] **Temas** — as 5 paletas do Android (`css/t40.css`, `body[data-tema]`), seletor nas Configurações, persistido (`t40_7_tema_areia.png`).
- [x] **Guia de programas** — botão GUIA no player (ou tecla I): programação do canal com "no ar" destacado (40 programas no teste AXN). Fix no matcher p/ nomes curtos ("AXN" × "axn br").
- [x] **Kids** — `kids.js`: 262 canais infantis + 101 VOD (heurística nome/categoria + KIDS_FIXOS), busca local, sorteio.
- [x] **Aleatório** — botão 🔀 na topbar: sorteia canal/filme/série/drama/kids da aba atual.
- [x] **Logos forçados + número** — `forcarLogoGlobal` portado (23 regras); canal sem logo mostra o NÚMERO.
- [x] **Tela "Sem conexão"** — overlay global (offline/erro de boot) com "Tentar de novo"; `online` religa sozinho.
- [x] **Cache offline das playlists** — IndexedDB store 'texto': índice/canais/categorias/VOD/eps/dramas/jogos sobrevivem sem rede.

### 🟡 Baixa
- [x] **Tela de Ator** — elenco no detalhe (TMDB credits) → overlay com foto + filmografia → casa com o painel (teste: James Paxton, 15 trabalhos).
- [x] **AirPlay** — `x-webkit-airplay="allow"` no `<video>` (Safari mostra o botão sozinho).
- [~] **Sync de perfil Firestore** — lê `user_prefs/{email}` (time/aniversário/gêneros → banner) e espelha favoritos; histórico espelhado ainda não.
- [ ] **IA (Drael)** — fora deste lote (pedido do Rodrigo).
- [ ] **Verificação de update** — depende do `update.json`/hospedagem; fica junto com a decisão do host.

## 4. Pendências JÁ anotadas (não são falta de código)
- [ ] Conferir D-Pad e visual na TV de verdade; ajustar UI com o Rodrigo.
- [ ] Instalar o `.wgt` na Samsung (Tizen) — teste D-Pad no aparelho. *(`.wgt` regenerado no T40: **432 KB**.)*
- [ ] Testar Firestick (navegador/Silk) e iPhone (Safari → Tela de Início).
- [ ] Decidir hospedagem (Vercel vs servidor na LAN) — hoje `serve.py` local.
- [ ] Mixed-content: painel `http://` hospedado em `https://` (Fire TV/Samsung) — o proxy já resolve os caminhos conhecidos; validar o resto.
- [ ] ⚠️ 7 abas na bottom nav do celular ficou apertado — validar no aparelho (scroll horizontal já está ligado).