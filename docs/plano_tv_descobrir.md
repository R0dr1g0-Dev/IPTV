# T12 — Tela TV + Descobrir: Redesign Visual · Plano de Ação (01/12)

> Pedido do Rodrigo: "Quero a modificação da tela TV, e descobrir — preciso ver como vai
> ficar antes de fazer". Este documento é o **plano pré-aprovação**: 4 mockups renderizados
> (PNG) + mapeamento exato do que muda no código. **Nada de código é tocado até o GO.**

## Mockups (renderizados 01/12, Chrome headless, dados reais TMDB)

| # | Mock | Arquivo | Dimensão |
|---|------|---------|----------|
| 1 | TV — Home (hub) | `_tmp/mocks/mock_tv_home.png` | 1920×1080 |
| 2 | TV — Canais ao vivo | `_tmp/mocks/mock_tv_canais.png` | 1920×1080 |
| 3 | TV — Descobrir (grid) | `_tmp/mocks/mock_tv_descobrir.png` | 1920×1080 |
| 4 | Celular — Descobrir | `_tmp/mocks/mock_mob_descobrir.png` | 412×915 @2x |

HTML-fonte dos mocks: `_tmp/mocks/m_*.html` + `base.css` (tokens Paleta A idênticos ao app).
Logo de canal nos mocks = **monograma** (URL real do M3U varia; o app mantém fallback monograma).

---

## Tela 1 — TV HOME (hub)  · mock 1

**Estado atual** (`TelaHome`, `MainActivity.kt` ~1672, branch TV ~1704):
Box preta plana; cantos superior-direito só ícones Person+Settings; 3 cards centrais
280×180dp (TV / DESCUBRIR / JOGOS). É a "tela nua" que o Rodrigo quer trocar.

**Meta (mock 1):**
- Fundo `FundoGradienteNoite` + `ParticulasEstrelas` (componentes já existem em `Estetica.kt`).
- Top bar TV: `LogoMeuIPTV` à esquerda + botões circulares à direita (IA roxo → `busca_ai`,
  Config → `configuracoes`, avatar com inicial → `perfil`).
- Hero TMDB full-width reutilizando o `HeroSlide` da home mobile (badge EM ALTA, meta ano/nota,
  ▶ Assistir pill âmbar + coração).
- "ACESSE RÁPIDO": 4 tiles (CANAIS AO VIVO→aba 1 · DESCUBRIR→aba 2 · JOGOS→aba 3 · PERFIL→aba 4),
  ícone + label, foco D-pad = contorno/glow âmbar (o primeiro fica pré-focado no mock).
- Faixa "AO VIVO AGORA": row horizontal com cards de canal no ar (reuso do `CardAoVivo` da home —
  logo + pill AO VIVO vermelha + programa + "até HH:mm"). Dados: `aoVivoAgora` já é parâmetro de `TelaHome`.

**Mudanças de código:**
| Item | Ação |
|---|---|
| `TopBarTV` | NOVO composable (reusa `LogoMeuIPTV` + `IconCircleBotao`) |
| `TileAcessoRapido` | NOVO (ícone ImageVector + label, `efeitoFocoUniversal`) |
| Branch TV de `TelaHome` | REESCREVER: fundo → top bar → hero → tiles → faixa ao vivo |
| Hero em TV | Extrair `HeroSlide` p/ ser compartilhado (hoje vive no feed mobile) |
| Faixa ao vivo | Reuso `CardAoVivo` + `LazyHorizontalRow` |

**Estimativa:** 6–8 h · **Risco:** baixo (só apresentação; `aoVivoAgora` e hero já existem).

---

## Tela 2 — TV CANAIS AO VIVO  · mock 2

**Estado atual** (`TelaListaTV`, ~4696, aba 1 "canais"):
Row 3 colunas (categorias 25% / lista de canais 35% / preview 40%); menu topo em texto amarelo
(`Color.Yellow` — identidade antiga, pré-token); linhas nº+logo+nome com foco DarkGray;
preview = caixa preta 200dp + nome + EPG cru.

**Meta (mock 2):**
- Top bar TV + **nav pills** (Início / TV / Descobrir / Jogos / Perfil) substituindo o menu amarelo;
  item ativo = pill âmbar sólida.
- Rail de categorias (`ESPORTES | FUTEBOL` etc.): tokens Paleta A, categoria ativa âmbar sólida.
- Lista de canais: número âmbar monoespaçado, logo real (Coil) com **fallback monograma**,
  linha focada = anel âmbar + glow + pill "● AO VIVO" quando o canal está no ar.
- Painel preview: monograma/logo grande, "CANAL <número>" cinza, nome + pill AO VIVO,
  linha **AGORA** (título em caixa âmbar 14% + "até HH:mm") e **PRÓXIMO** (cinza),
  rodapé de dicas de controle estilo kbd (`SET` próximo · `VOL+` favorito · `VOL−` info).

**Mudanças de código:**
| Item | Ação |
|---|---|
| `Color.Yellow` → `AmbarPrimario` (e afins) na tela | substituir todos os usos nesta screen |
| Menu topo | substituir por `TopBarTV` + `NavPills` (composable novo, reusado nas 3 telas TV) |
| Linha de canal | redesenhar: `LinhaCanal` (nº + logo/monograma + nome + pill live); live checado via `resolverProgramacao` (já existe) |
| Preview | redesenhar: `PreviewCanal` (logo grande + EPG AGORA/PRÓXIMO via `obterProgramaAtual`) + rodapé kbd |
| D-pad VOL+/VOL− | conferir comportamento atual antes de fixar (favorito/info) |

**Estimativa:** 6 h · **Risco:** baixo-médio (toque no layout que a TVBox usa mais; dados/EPG intactos).

---

## Tela 3 — TV DESCUBRIR  · mock 3

**Estado atual** (`TelaDescobrir`, ~5026, branch `ehTv`):
Row de chips Filmes|Séries|Drama + delegação p/ `LayoutParaCelular`; no rail TV o item único
"DESCUBRIR" (S5) — sem categorias laterais e sem cara de vitrine.

**Meta (mock 3):**
- `TopBarTV` + nav pills (Descobrir ativo).
- Rail lateral com **categorias reais do tipo** (deriva dos group-titles M3U / chips de gênero
  existentes — "AÇÃO", "DRAMA", "ANIMAÇÃO", …), categoria ativa âmbar.
- Cabeçalho da vitrine: `<TIPO> | <CATEGORIA>` + contagem "N títulos".
- Grid de pôsteres **6 colunas** (1920dp) com badges: ★nota embaixo-esquerda e
  DUB/LEG em cima-direita (extender o badge existente dos cards).
- Foco D-pad: contorno âmbar + `scale(1.05)` + sombra âmbar (mesma linguagem do mock;
  implementar como modifier local, não mudar `efeitoFocoUniversal` global).
- 3ª linha parcial visível = dica de scroll (LazyVerticalGrid natural).

**Mudanças de código:**
| Item | Ação |
|---|---|
| `TelaDescobrir` branch TV | reescrever: rail de categorias + header + `LazyVerticalGrid(6)` |
| Fonte das categorias | reutilizar as chips de categoria já extraídas do "Ver tudo" (existem no app) |
| Badges de poster | estender card da grade: `nota` + `DUB/LEG` (verificar se já existe; senão adicionar em `CardRender`/`Estetica.kt`) |
| Foco de grade | modifier local (outline âmbar + scale animado) nos itens da grade |

**Estimativa:** 6 h · **Risco:** médio (derivar categorias consistentes p/ os 3 tipos; grid grande — perf Coil ok pelo cache).

---

## Tela 4 — CELULAR DESCOBRIR  · mock 4

**Estado atual** (`TelaDescobrir` mobile + `LayoutParaCelular`):
chips simples de texto Filmes|Séries|Drama + grid padrão. Sem header próprio, sem busca dedicada,
sem filtros visíveis. **Este mock absorve o T11-P5 (layout Descobrir) e prepara o gatilho do P3.**

**Meta (mock 4):**
- `BarraTopoHome` flutuante (já existe) sobre o gradiente + partículas.
- Header: "Descobrir" 24sp ExtraBold + sub "Filmes, Séries e Dramas curtos" 13sp cinza.
- Chips de tipo **com ícone vetorial**: Filmes (film) / Séries (stack) / Dramas (celular) —
  ativo = pill âmbar sólida.
- Linha busca: campo `CaixaDeBusca` + botão circular `Tune` âmbar (abre a bottom-sheet de
  **filtros avançados = T11-P3**).
- Chips de filtro ativo removíveis (✕) derivados do estado `FiltrosAvancados` ("Ano · 2024", "Nota mín. · 7.0").
- Row horizontal de chips de gênero (AÇÃO ativa âmbar, resto discreta).
- Grid 3 colunas com badges ★nota + DUB/LEG (mesmo card da tela 3).
- Navbar flutuante existente (Descobril = pill âmbar ativa) — sem mudança.

**Mudanças de código:**
| Item | Ação |
|---|---|
| `TelaDescobrir` branch mobile | reestruturar conforme mock (header/chips/busca/filtros/gêneros/grid) |
| Chips com ícone | novo `ChipTipoMedia(icon: ImageVector)` em `Estetica.kt` |
| Botão Tune | abre sheet `FiltrosAvancados` (T11-P3 — data class + sheet planejados no plano T11) |
| Chips de filtro ativo | nova view derivada de `FiltrosAvancados.ehAtivo` |
| Estado vazio | ícone `AutoAwesome` cinza + "Nenhum título encontrado" (já previsto no P5) |

**Estimativa:** 4 h (layout) + 2 h (sheet P3, já orçada no T11) · **Risco:** baixo.

---

## Ordem de execução (após GO)

| Passo | Entrega | Est. |
|---|---|---|
| 0 | Componentes compartilhados: `TopBarTV`, `NavPills`, `TileAcessoRapido`, badges DUB/LEG, foco-de-grade | 2–3 h |
| 1 | TV Home (mock 1) | 6–8 h |
| 2 | TV Canais (mock 2) | 6 h |
| 3 | TV Descobrir (mock 3) | 6 h |
| 4 | Celular Descobrir (mock 4) + sheet Filtros (P3) | 6 h |

Depois de cada passo: **build (~3 min) → install Xiaomi → screenshots → checkpoint neste doc.**
A fila T11 restante (P4 APIShort, P2 Teclado IPTV) segue **depois** deste bloco, na ordem original.

## Validação
- Telas TV: validadas em **landscape no Xiaomi** (determina `ehTelevisao` por largura) + TVBox
  quando disponível (hoje só o celular está conectado).
- D-pad: SET (mover foco), ENTER (abrir), VOL+/VOL− (favorito/info nos canais) conferidos no remote
  ou `input keyevent`.
- Regressão: home mobile (hero), player, jogos, perfil — smoke por screenshot no fim de cada passo.

## Riscos / decisões anotadas
- **Logos de canal**: qualidade das URLs do M3U varia → fallback monograma é comportamento final,
  não provisório (igual aos mocks).
- **VOL+/VOL−**: mapeamento favorito/info precisa ser confirmado contra o comportamento atual
  (passo 0 do item 2).
- **6 colunas em 1080p**: ~150dp/pôster — conferir distância mínima de toque do remote (foco ≠ toque; ok).
- Mocks usam dados TMDB reais de 01/12; conteúdo dinâmico no app pode variar (normal).
