# MeuAppIPTV — Sistema de Design v1 (inspiração GoCine)

> Extraído em 29/11 das referências do Rodrigo: screenshot do feed (`_tmp\ref\gocine_ajuste.jpg`, fatiada em `fatia_0..7`) e vídeo do sorteio "Aleatório" (`_tmp\ref\vid_*.jpg`).
> Cores marcadas **✱** foram medidas por amostragem de pixel nas referências; as demais são aproximações visuais a refinar na validação do Phase 0.

## 1. Paleta

| Token | Hex | Uso |
|---|---|---|
| `bg` ✱ | `#090909` | Fundo base de tudo (quase-preto neutro) |
| `bgVioleta` ✱ | `#0B0914` → `#07060B` | Gradiente do bottom-sheet (toque roxo, pra cima→baixo invertido) |
| `surface` | `#141821` | Cards, list items (azul-acinzentado bem escuro; medido `#182838` quantizado) |
| `surfaceAlt` ✱ | `#151227` | Cards não selecionados (chips de tipo do Aleatório) |
| `surfaceSel` ✱ | `#25195B` | Card selecionado (tipo ativo no Aleatório) |
| `primary` | `#7C5CFF` | Botões principais, chip ativo, focus, CTA (medido `#7A5FE7`/`#6858F8`) |
| `primaryDark` | `#5B3FD4` | Gradiente inferior dos botões roxos |
| `amber` ✱ | `#E9B94D` | Destaques especiais: VIP, botão "?" do Aleatório, estrelas de nota |
| `amberFab` | `#EFA83E` | FAB do "Aleatório" (aprox — medido `#AF7D5A` com sombreamento JPEG; ajustar no aparelho) |
| `textPrimary` | `#FFFFFF` | Títulos |
| `textSecondary` | `#A8ADC5` | Subtítulos, descrições, meta ("De onde você parou") |
| `textMuted` | `#6B7089` | Texto terciário, placeholder |
| `border` | `#FFFFFF14` | Borda 1px dos cards (branco 8%) |
| `borderFocus` | `#7C5CFF` | Stroke de foco D-pad (2px) |
| `badgeBg` | `#000000B3` | Chips sobre imagem (preto 70%) |

## 2. Tipografia (Roboto, fonte do sistema)

| Estilo | Tamanho | Peso | Uso |
|---|---|---|---|
| `heroTitle` | 28–32sp | 800 | Título no hero/carrossel |
| `sectionTitle` | 20sp | 700 | Título de seção ("TOP 10 FILMES") |
| `sectionSub` | 13sp | 400 (`textSecondary`) | Subtítulo de seção ("De onde você parou") |
| `body` | 14sp | 500 | Nomes de item, botões |
| `label` | 12sp | 500 | Meta de card (ano, duração) |
| `caps` | 11sp | 700, letterSpacing 1.5sp | Labels capitulares com tracking ("SEU PRÓXIMO TÍTULO", datas "26 NOVEMBER") |
| `top10Number` | ~110sp | 800, **stroke only** (fill transparente, stroke 8–10sp branco 90%) | Números gigantes do Top 10 atrás do pôster |

## 3. Espaçamento / raios / bordas

- Escala: `4 · 8 · 12 · 16 · 24 · 32`. Padding horizontal da página: **24dp**. Gap entre seções: **28dp**.
- Raios: `sm 8dp` (badges) · `md 14dp` (pôsteres/cards) · `lg 20dp` (cards grandes/VIP) · `pill` (chips, botões, bottom-nav).
- Cards: fill `surface` + borda `border` 1px; **sem sombra dura** — separação por contraste de superfície.
- Focus (TV/D-pad): stroke `borderFocus` 2px + `scale 1.04` + sombra roxa suave (elevation 4dp c/ color `primary` 35%).

## 4. Componentes (spec para o Phase 0)

| Componente | Spec |
|---|---|
| `ChipPill(selected)` | pill, `badgeBg`/`primary` quando ativo, ícone opcional à esquerda, texto `label` branco |
| `SectionHeader(title, sub?, verMais?)` | `sectionTitle` + `sectionSub`; link "Ver mais" `body` `primary` à direita |
| `PosterCard(item, badges)` | ratio 2:3, raio `md`, borda `border`; overlay gradiente preto na base p/ texto; badges no canto sup-esq (tipo) e inf-esq (DUB/LEG); nome + meta abaixo ou embaixo-sobre-overlay |
| `Top10Card(rank, item)` | `top10Number` posicionado atrás-esquerdo do pôster (overlap), pôster desloca +24dp à direita |
| `ContinueCard(item)` | `PosterCard` + barra de progresso `primary` 4dp na base + "% visto" |
| `ActorAvatar(name, img)` | círculo 72dp, borda 2px `border` (focus: `borderFocus`), nome 11sp centralizado abaixo |
| `IconCircleButton(icon, badge?)` | 44dp, fill `#1A1A24`, ícone 22dp; badge numérico vermelho (estilo notificações "34") |
| `GradientButton(text, variant)` | pill; variante `primary` (grad `#8B5CF6→#6D4AE0`) ou `amber`; texto 15sp 700; ícone à esquerda opcional |
| `VipCard(...)` | card `lg` gradiente `#1B1233→#0E0B1A`, ícone estrela em quadradinho roxo, título/sub à esquerda, preço + `GradientButton(amber)` à direita *(usar só se houver plano premium no futuro — placeholder)* |
| `FabStack` | coluna flutuante à direita (mobile): `amberFab` shuffle 56dp + roxo robot IA 56dp, gap 12dp; na TV viram `IconCircleButton` na app bar |
| `BottomNavPill` (mobile) | barra flutuante pill (`surface` + border), 5 itens, ativo = `primary` + fundo pill `surfaceAlt` |
| `BottomSheetGlow` | fundo `bgVioleta` + partículas de estrelas animadas (ver §5) + alça de fechar circular |

## 5. Movimento

| Animação | Duração / curva |
|---|---|
| Transições de tela / scale de cards | 200–250ms `easeOutCubic` |
| Bottom sheet abrir | 350ms slide-up + fade (curva spring `stiffness 180, damping 26`) |
| Reveal do Aleatório | "?" → flip 500ms → glow pulse (alpha 0→0.6→0.3 em 800ms) |
| Carrossel hero auto | 5s/página, pausa com D-pad/toque |
| Partículas (estrelas) | Canvas leve: ~40 pontos, drift lento 0.1–0.3 px/frame + twinkle alpha senoidal; custo baixo (sem physics) |
| Skeleton | shimmer alpha escalonado 180ms (padrão existente do T5 — manter) |

## 6. Regras de uso

1. **Todo** elemento visual passa por esses tokens — cor literal (`Color(0xFF...)`) direto no composable é bug.
2. Imagens: pôster TMDB quando disponível (via match existente), fallback `logoUrl` do catálogo; fallback de layout: placeholder com ícone de play.
3. TV: nada depende de hover; todo item focável tem focus state §3. Mobile: tudo toca ≥48dp.
4. Seção nova do futuro (ex.: **Futebol/T9**) usa os mesmos componentes — nunca inventar visual novo fora do sistema.
5. Não mexer em lógica (player, EPG, IA, auto-play) durante o redesenho — só a camada de apresentação.
