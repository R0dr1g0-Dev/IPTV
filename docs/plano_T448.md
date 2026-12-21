# Plano T448 — player no estilo YouCine + cards retrato (aguardando aprovação)

## O que o YouCine tem (testado na TVBox, 21/12)
- Player fullscreen: seek bar + título + hints na base: `EXIT Sair | OK Reproduzir/Pausar | ◀ Voltar | ▶ Acelerar | ▲ Info` + velocidade (113KB/S) no canto.
- **OK** = play/pause direto (botão play central ao pausar).
- **Seta pra baixo** abre painel ESQUERDO rolável: **IDIOMA** (Configurações) → **RESOLUÇÃO** (720p selecionada) → **PROPORÇÃO DA TELA** (Tela cheia / Normal / 16:9 / 4:3).
- Grade de filmes: cards **retrato 2:3** com nota no rodapé + CC, título abaixo.

## 1. Botão Pausar não funciona
- Hoje o OK alterna a barra (T446) e o botão Pausar/Tocar existe na barra, mas some junto com o auto-hide de 5 s.
- **Fix**: OK no player = play/pause direto E mostra a barra; botão Pausar/Tocar da barra focável por D-pad (navega até ele sem perder o foco).

## 2. Painel da seta pra baixo (estilo YouCine)
- DOWN no player abre painel à esquerda (mesma estrutura): **IDIOMA** (abre as Configurações do player), **RESOLUÇÃO** (troca entre as qualidades do grupo — reaproveita `qualidades`/`versoes` + `trocarQualidadeNova`), **PROPORÇÃO DA TELA** (Tela cheia = RESIZE_MODE_FILL, Normal = FIT, 16:9 = ZOOM, 4:3 = FIT com crop).
- Manter a barra inferior com hints (EXIT/OK/◀/▶/▲) + velocidade da rede no canto.

## 3. Cards de filmes em retrato
- A grade por gênero (FileirasNetflix) usa `fillMaxWidth().height(240.dp)` → estica. Trocar por `aspectRatio(2f/3f)` (igual ao YouCine), nota + título abaixo.
- Verificar também Top 10 (CardTop10) e a grade Ver Tudo (CardRender já é 2:3 no T445).

## 4. Execução (após aprovação)
- Lote único: player (pausa + painel DOWN) + cards retrato → build → install → prints na TV (player com painel aberto, grade retrato) → push TG.