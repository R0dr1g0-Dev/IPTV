# T34 — TV Box otimizada: diagnóstico + plano (aprovação antes do código)

> 09/12/2026 · Escopo: **só navegação/layout da TV Box**. Player/reprodução 100% intocado. Celular intocado (é a base de coerência). Nenhum código alterado nesta etapa.

## 1 · Diagnóstico da navegação atual (TV Box)

### Fluxo mapeado (como está)
```
NavigationRail (5–6 itens: Início · TV · Descobrir · Jogos · Perfil · [Kids])
 ├─ Início  → TelaHome: LazyColumn com HERO + pager de abas (abaHero) + 6+ linhas LazyRow
 │            (populares, lançamentos, AO VIVO, futebol, pessoas, continuar) + CabeçalhoHome sobreposto
 ├─ TV      → LayoutParaCelular (mega-composable MOBILE reusado na TV)
 └─ Descobrir → chips próprios (Filmes | Séries | Drama)
      └─ cada aba → LayoutParaCelular de novo: busca + chips de categoria
           (horizontalScroll) + filtros avançados + LazyVerticalGrid de ~1.000+ pôsteres
```
Profundidade real na TV: **rail → aba → sub-aba → chips de categoria → chip → grid** = 4 níveis até chegar num pôster. No controle remoto isso vira 6–10 cliques de D-pad por sessão.

### O que trava (evidências no código)
| # | Causa | Onde | Efeito na box (2 GB / LIMITADO) |
|---|---|---|---|
| 1 | **`efeitoFocoUniversal` em todo card**: `remember` + `animateFloatAsState` + `pointerInput` (hover!) + scale 1.07 + borda por ITEM | MainActivity L239; usado em cards, chips, tiles, rail | centenas de holders de estado/anim；cada movimento de D-pad recompose/ressincroniza a fila de foco inteira; hover não existe em D-pad → `pointerInput` é peso morto na TV |
| 2 | **`LayoutParaCelular` é um mega-composable** com filtros/busca/categorias/drama/plataformas tudo encadeado na composição | TelasDescobrirCelular L754+ | cada toque em chip refaz a grade inteira; TV reusa o layout de celular (que tem bottom-nav, buscas extras etc.) |
| 3 | **Grids enormes sem contenção extra na TV**: ~30 mil itens categorizados, chips horizontais dentro da página | Descobrir + FiltrosDescobrir (horizontalScroll) | scroll interno + externo disputam o D-pad; foco atravessa chips antes de chegar no grid |
| 4 | **Home com hero pager + 6 linhas LazyRow ativas** e cabeçalho sobreposto | TelaHomeFeed L476+ | 1º paint caro; em LIMITADO as partículas já são throttled (C5 ✔) mas ainda há camadas de gradiente/pintura |
| 5 | **Troca de aba recompose tudo** (`when(abaAtiva)` sem guardar estado de composição) | MainActivity L1596+ | scroll salvo (lastScroll*) ✔, mas o conteúdo recompose do zero a cada ida/volta |

### O que já está bom (preservar)
- `PerfilDispositivo` (LIMITADO/EQUILIBRADO/ELEVADO) → Coil 12%/50 MB, rede ×4 na box ✔ (C5/Otimização §12);
- `KidsIndex` calculado fora da main thread ✔; caches de disco das listas ✔;
- Foco presente na TV (borda âmbar + escala) — é pedido do Rodrigo, só precisa ficar **barato**;
- Player/EPG/zapping (T19) — intocados;
- Celular (mocks T12/T14) — intocado, serve de referência visual.

## 2 · Melhorias priorizadas

### 🔴 ALTA (mata o travamento e a confusão)
1. **Navegação de 1 nível na TV**: o rail vira **Início · Canais · Filmes · Séries · Dramas · Jogos · Perfil** (Kids só se houver crianças). **Descobrir morre como contêiner** — as sub-abas Filmes/Séries/Drama sobem para o rail. Foco D-pad: ↓ sai do rail → entra direto na 1ª linha do conteúdo (sem atravessar chips).
2. **`efeitoFocoTV` leve**: na TV, card focado = borda âmbar 2dp + scale 1.05 **sem `pointerInput`/hover** e com `graphicsLayer` estático quando não focado (item não focado vira um nó "burro": sem estado, sem animação). No celular mantém o efeito atual.
3. **Descobrir→Filmes/Séries/Dramas**: 1 chip-row de gênero (rolável com D-pad ←/→) + 1 grid. Filtros avançados (ano/idioma/tag) viram **um overlay** (bottom-sheet) em vez de ficarem na tela.
4. **Grade com `contentType` + tamanho fixo** e `AsyncImage` já resolvido por tamanho (o Coil do perfil LIMITADO baixa imagem menor); metas de scroll sem recomposição (remember key estável).

### 🟡 MÉDIA (leveza extra, alinhada ao RAM)
5. **Modo LEVE automático na TV LIMITADO**: sem `ParticulasEstrelas`, sem `FundoGradienteNoite` (fundo chapado `--bg-primary`), hero vira estático (sem pager/aba), linhas da home limitadas a 4.
6. **Pós-render**: `derender`/`graphicsLayer` nas linhas fora da viewport; desligar animações de tween >100 ms na box.
7. **Prefetch de foco**: pré-carregar imagem do vizinho (coil `memoryCachePolicy` READ+AHEAD só na linha focada).

### 🟢 BAIXA (polimento)
8. Reduzir badges/overlays por card (manter: AO VIVO, DUB/LEG — cortar o resto na TV).
9. Unificar o "Tema & Aparência" no rail (atalho) em vez de só no Perfil.
10. Hint de D-pad no rodapé some após 1º uso (persistido).

### Regras de ouro desta fase
- Reprodução e todo o fluxo do celular **não mudam**;
- Toda mudança visual passa pelos tokens do `TemaApp` (5 paletas T33 já prontas);
- Cada item acima vira um T novo testável via screenshot ADB na Proeletronics.

## 3 · Mockups (gerados antes de qualquer código)
- `docs/mock_t34_home_tv.png` — Home da TV proposta (rail direto + 1 nível).
- `docs/mock_t34_filmes_tv.png` — "Filmes" como item do rail (chips de gênero + grid único).
- `docs/mock_t34_comparativo.png` — fluxo atual (4 níveis) vs proposto (1 nível).

> ⏳ Aguardando aprovação de Rodrigo para ir ao código.