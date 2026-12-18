# PLANO T433 — rodada TV/Site (18/12) · Pedro/Rodrigo

> Pedidos do Rodrigo (chat 18/12): (1) site: clique no banner abre o ÚLTIMO
> filme em vez do que passa [**corrigido — P0**]; (2) rever teclado + adaptar
> layout (ref: imagem "Mini teclado viral para smart TV"); (3) login pelo
> celular — DUAS opções: QRCode na TVBox + celular controlando a TV;
> (4) estrutura de filmes/séries igual Netflix; (5) **na TVBox os menus
> irem para CIMA**. Este plano = ordem de execução + critérios de aceite.
> Cada fase termina com build + install na TVBox + prints pro Rodrigo
> (ritmo T432).

## P0 — FEITO (18/12)
- **Bug do banner no site**: slides do hero são `position:absolute;
  opacity:0` — TODOS clicáveis e o último (topo do DOM) absorvia o clique →
  sempre abria o último filme. Fix: `.heroSlide{pointer-events:none}` +
  `.heroSlide.on{pointer-events:auto}` (`webapp/css/t40.css`), `?v=t433`,
  deploy appspot + VM `136.70.26.110`.
- Entra no P1: dots clicáveis trocando o slide; swipe no celular; no TV,
  setas trocam slide com o foco no banner.

## P1 — Layout da TV: MENU NO TOPO + T34
- **Rodrigo**: "Na versão de TVBox, que tal os menus irem para cima."
- Proposta: barra de topo horizontal (Início · Ao Vivo · Filmes · Séries ·
  Dramas · Jogos · Kids · Perfil · busca) estilo YouTube TV/Netflix;
  **rail esquerda sai na TV** (celular mantém nav de baixo).
- Funde com o **T34** (`docs/plano_t34_tv.md`, aguardava aprovação):
  nav 1 nível (Descobrir sai; Filmes/Séries/Dramas sobem),
  `efeitoFocoTV` leve, light-mode automático, grid de tamanho fixo.
- D-pad: CIMA de qualquer fileira sobe ao menu; BAIXO volta ao conteúdo;
  ESQ/DIR percorre a fileira; foco = borda âmbar 1.07 (leve); lembrar o
  último foco ao voltar de tela.
- Aceite: navegação 100% por D-pad na TVBox sem foco morto; prints antes/depois.
- Esforço: Android ~1,5 d · webapp (navegador TV) ~1 d.

## P2 — Teclado viral + layout adaptado à TV
- Ref: mini teclado QWERTY na tela, navegado pelo controle (imagem do Rodrigo).
- Hoje: digitar na TV = IME tecla-a-tecla (TVBox sem QWERTY visível) — dor.
- Proposta:
  - **Overlay de teclado na tela** (QWERTY + números + toggle de acentos +
    espaço/backspace/enter): no **webapp** (navegador TV e celular) e no
    **Android na TV** (Compose); celular mantém o IME.
  - Abre ao focar a busca ou ao apertar qualquer tecla alfa no D-pad.
  - Layout: teclas ≥ 44 px, área segura 1280×720, foco = borda branca.
- Aceite: digitar "charlie" na TVBox só com o controle (como a ref viral).
- Esforço: webapp ~1 d · Android ~1 d.

## P3 — Login pelo celular: as DUAS opções
- **(a) QRCode na TV**: TVBox (e webapp em TV) mostra QR com id de sessão;
  celular escaneia → página "Entrar nesta TV?" (celular já logado no
  Firebase) → grava userIptv/passIptv/exp em `sessoes/{id}` → TV recebe por
  **onSnapshot** (sem polling) e loga sozinha. Sessão expira em 5 min com
  refresh. QR: lib leve (canvas) — webapp e Android.
- **(b) Celular como controle**: mesma sessão entra em modo controle:
  espelha D-pad (setas/OK/voltar/play/pause/home) via Firestore → TV aplica.
  Latência 100–300 ms aceitável; o teclado do P2 vira texto do controle.
- Aceite: login na TVBox em < 30 s usando o celular; controle move o foco na TV.
- Esforço: sessão compartilhada ~1 d · QR ~0,5 d · controle ~1,5 d.

## P4 — Filmes/Séries no estilo Netflix
- Hoje: chips de categoria + grid. Netflix: **fileiras empilhadas por
  gênero** com scroll horizontal, preview no foco, Top 10 numerado e
  "Continuar assistindo" com barra de progresso.
- Proposta:
  - Abas Filmes/Séries = pilha de **fileiras por gênero** (TMDB discover por
    gênero; categorias do painel como fallback/filtro).
  - Card: pôster + escala 1.07 no foco + info rápida (ano/nota) — foco do T34.
  - **Top 10 da semana** com badge numerado (na home).
  - "Continuar assistindo" = 1ª fileira com barra de progresso (dados já existem).
  - Chips/busca viram modo secundário (ícone "Filtrar") — não perder a busca.
  - Na TV: fileira = rail horizontal (ESQ/DIR rola; CIMA/BAIXO troca de
    fileira; CIMA de novo sobe ao menu do P1).
- Aceite: ≥ 6 fileiras de gênero nas abas Filmes/Séries (site e TVBox);
  Top 10 numerado; continuar-assistindo com progresso.
- Esforço: webapp ~1,5 d · Android ~2 d.

## Ordem de execução (proposta)
1. **P1** menu-topo + T34 — base de tudo na TV.
2. **P3-a** QR login — mata a dor do login diário.
3. **P4** Netflix (fileiras).
4. **P2** teclado.
5. **P3-b** controle no celular.

## Perguntas em aberto (Rodrigo)
1. Menu topo: ordem proposta Início · Ao Vivo · Filmes · Séries · Dramas ·
   Jogos · Kids · Perfil · busca no fim — serve?
2. QR: o celular escaneia e abre o site ou o app? (os dois funcionam;
   prefere forçar um?)
3. Controle: quais teclas? proposta: setas, OK, voltar, play/pause, home.
4. Netflix: mantém chips/filtro como secundário? proposta: sim, atrás de
   ícone.
5. Rail esquerda no celular: manter? proposta: sim (nav de baixo).