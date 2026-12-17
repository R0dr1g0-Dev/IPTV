# Plano de Ação — T17 (dublados/legendados + player reels + busca/collection/tokens)

> Baseado nos pedidos do Rodrigo em 05/12 e nas probes de `_tmp/probe_dub_vs_leg.mjs` (verificados ao vivo na APIShort).

## Diagnóstico confirmado (sem achismo)

- Cada plataforma mantém **versões separadas** para legendado e dublado:
  - ShortMax: `17099 "Mamãe, Eu Não Minto Mais"` (leg.) ↔ `848590 "[Dublado]Mamãe…"` (dub.) — mesmo nome, codes diferentes.
  - DramaBox: `"Me Rejeite, Rei Dragão (Dublado)"` ↔ `"Me Rejeite, Rei Dragão"`, com variantes "(Dublado por Atores)" / "(Dublado por IA)"; endpoint dedicado `dramabox/api/dramabox/dubbed` funciona (200 com `lang=pt`).
  - GoodShort/ShortMax trazem marker `[Dublado]` no nome; em `shortmax/popular?lang=pt` só **28/117** títulos têm o marker.
- O endpoint de episódios (`alleps`/`allepisode`) **não devolve campo de áudio/idioma** (probe `_tmp/probe_ep_full.json`) → a única alavanca é escolher o code certo.
- No app hoje, `cleanName()` apaga `[Dublado]` e o dedup `porNome` (ApishortApi.kt) mantém o de **mais views** → o legendado costuma substituir o dublado. Daí a aleatoriedade que o Rodrigo vê.

---

## F1 — Dublado × Legendado (filtro + tag + manter as duas versões)

Arquivos: `data/ApishortApi.kt`, `data/DramaCatalogDb.kt`, `MainActivity.kt` (cards/catálogo).

1. **Parser de versão** (`isDublado(rawName)`): marcadores `[Dublado…]`, `(Dublado…)`, `(DUBBED)`, `Dublado por Atores|IA`; também `corner.name == "Dubbed"` no normalizer do DramaBox.
2. **Modelo**: novo campo `dublado: Boolean` em `DramaItem`; coluna `dubbed INTEGER` em `DramaCatalogEntity` → **bump Room v3→v4** (com fallback se o sync antigo rodar antes do bump).
3. **Dedup**: a chave de `porNome` passa a incluir o flag (`platform|nome|dublado`) → as DUAS versões coexistem. Quando o filtro esconde uma delas, ela sai da lista mas não do banco.
4. **Tag visual**: selo no **canto superior esquerdo** do card — `🔊 DUBLADO` (âmbar) ou `LEG` (cinza); só o do canto sup. esq., sem cobrir a capa.
5. **Filtro no catálogo Dramas (aba Descobrir/Séries)**: chips `DUBLADOS · LEGENDADOS · TODOS`. **Padrão: DUBLADOS**. Persistir a escolha em SharedPreferences. Buscar também respeita o filtro ativo.
6. `carregarMais` e sync mantêm os dois tipos no BD; só a exibição muda.

**Risco baixo.** Único custo: bump do banco (migração vazia = recreate).

## F2 — Player de dramas estilo TikTok/Reels (swipe corrigido)

Arquivo: `MainActivity.kt` (`TelaPlayerDrama`, ~L7080-7160; hoje `detectVerticalDragGestures` com limiar fixo −140 px, **só próximo**, sem animação na volta).

1. Trocar o gesto avulso por **`VerticalPager`** com `pageCount = eps.size` (snap natural, fling/velocidade como o TikTok).
2. Página visível → resolve o m3u8 daquele ep (`dramaApiStream`, já cacheado em memória/prefs/Firebase) e troca o stream no ExoPlayer mantendo a view no ar (padrão que já existe no `update = { }`).
3. **Swipe ↑ = próximo ep · swipe ↓ = anterior ep** (hoje não existe "anterior").
4. Animação de entrada/saída já existente (`slideEp` Animatable) reaproveitada nos dois sentidos.
5. Progresso/vistos gravados na troca de página (hoje só no fim do vídeo e no botão fechar).

**Risco médio:** prechargar o vizinho custa até 1 request de APIShort por troca rápida; o cache `epsComCache` cobre os eps do mesmo título (1 request por título), então o custo real é ~1 req extras por drama novo aberto.

## F3 — Busca alimenta o banco

Arquivo: `MainActivity.kt` L6433 (`buscarTodos` → `toMidiaItem()`, hoje descartado depois de mostrar).

1. Após o resultado da busca APIShort, fazer `dramaCatalogDao().upsertAll(...)` dos itens retornados → busca passa a alimentar o `drama_catalog`.
2. Itens vindos da busca ganham o mesmo tratamento de F1 (flag dublado + tag).

**Risco baixo.**

## F4 — Collection de EPISÓDIOS separada do catálogo

Hoje os eps ficam em prefs (`DRAMA_EPS_*`, TTL 5 h) + Firebase + memória; o `drama_catalog` guarda só metadados. Pedido: **outra collection só para episódios**, para o cache de eps não misturar com o cache de dados dos dramas.

1. Nova entity Room `drama_episodes`: PK composta `(platformCode, numero)` + `titulo`, `urlsJson` (mapa qualidade→url), `ts`.
2. Novo DAO `DramaEpisodeDao` + entity registrada no `AppDatabase` (mesmo bump v4 do F1).
3. `epsComCache` ganha camada própria: **memória → tabela `drama_episodes` (<5 h) → Firebase → API**; prefs `DRAMA_EPS_*` viram legado (leitura opcional, escrita nova só na tabela).
4. Limpeza: apagar linhas com `ts` mais velho que X dias quando o catálogo for re-sincronizado (evitar crescimento infinito).

**Risco baixo-médio** (tocar `epsComCache`, `salvarEpsDisco`, Firebase e os 3 consumidores: `dramaApiListarEps`/`dramaApiStream`/detalhes).

## F5 — Marcador de tokens (provisório, fase de teste) — ATUALIZADO

Pedidos exatos: *marcador do limite de tokens; long-press em "Dramas" dentro de "Descobrir" mostra a direita a quantidade disponível.* **Rodrigo confirmou (05/12): token = requisição da APIShort.**

1. Alvo: chip/categoria "Dramas" da tela Descobrir (`MainActivity.kt` ~L5896).
2. Long-press (`combinedClickable` já importado) → painel/toast à direita com a **SOMATÓRIA das 5 chaves**:
   `Restante hoje: NNN/500 req` (= 500 − `RateLimiter.totalUsado(prefs)`), mais o detalhe por chave (`RateLimiter.resumo`).
3. Explicitamente **provisório** (fase de teste): comentar no código como F5-temp.

## F6 — Remover ELENCO nos detalhes de DRAMA (pedido 05/12)

Atores são de IA → não poluir. Forçar `elenco = emptyList()` quando `tipo == "DRAMA"` nos dois pontos que preenchem (TV ~L3705 e mobile ~L3263); a seção some sozinha (já tem guard `elenco.isNotEmpty()`).

## F7 — Firebase: limpar EN + limitar leituras (pedido 05/12: "+5000 consultas hoje")

1. **Guard na leitura**: `FirebaseDramaCache.lerCatalogo()` filtra com `ApishortApi.ehPtBr(name)` (zero custo, mata título EN vindo de outro dispositivo/sync antigo).
2. **Limpeza uma vez**: script `_tmp` apaga docs cujo name/synopsis não parecem PT (reaproveitar `_tmp/fs_lang.mjs`).
3. **Limitar leituras Firestore**:
   - Catálogo: só lê Firestore quando cache local está VAZIO ou no stale-refresh (já é o comportamento — confirmar e manter);
   - Episódios: `lerEpisodios` só quando o cache local (<5 h) falhou (já é a cadeia) — adicionar **TTL negativo**: se o doc não tem eps OU já foi tentado há <30 min, não reler (evita martelar no mesmo título sem eps);
   - Escrever eps em MERGE no doc existente (já faz) — sem set duplicado.
4. Meta: cortar o consumo de leitura drasticamente (métrica manual no console Firebase durante o teste).

## F8 — Cadeia da BUSCA: Local → Firebase → API (salva nas duas)

Pedido literal: *Busca > Tem Local? > Não > Busca no Firebase > senão na API. Salva no Firebase e salva cache local.*

1. Hoje `buscarTodos` vai sempre à API APIShort. Nova ordem:
   a. **Room** (`drama_catalog.search(query)`) → se achou, pronto;
   b. **Firebase** (catalogo já lido/cached, sem request extra quando possível) → se achou, grava no Room;
   c. **API APIShort** → salva no Room **+** Firebase + cache local (prefs).
2. Resultado visível na mesma hora no grid (usa o que a busca retornou, como hoje).

---

## Ordem de execução sugerida (ATUALIZADA 05/12)

1. **F1** (dublado/legendado — EM ANDAMENTO)
2. **F4 + F6** (bump do banco junto com F1; elenco sai de uma linha)
3. **F3 + F8** (busca alimenta BD + cadeia Local→Firebase→API)
4. **F7** (limpeza + limite de leituras Firebase)
5. **F2** (player — o maior trabalho isolado)
6. **F5** (token somado, rápido, no fim)

## Critérios de aceite

- [x] Catálogo Dramas abre mostrando SÓ dublados; chips Legendados/Todos funcionam; escolha persiste.
- [x] Todo card com marcador de versão no canto sup. esquerdo (🔊 DUBLADO / LEG).
- [x] "Mamãe, Eu Não Minto Mais" aparece COM as duas versões quando o filtro é Todos.
- [x] Player: swipe ↑ avança, swipe ↓ volta, com snap/velocidade tipo TikTok; voltar não reinicia o ep atual.
- [x] Buscar um título que não está no catálogo → ele aparece na próxima abertura do catálogo (veio do BD alimentado pela busca).
- [x] Episódios salvos em `drama_episodes` (Room), não em prefs; catálogo intocado.
- [x] Long-press em "Dramas" mostra `Restante hoje: NNN/500` à direita (somatório das 5 chaves APIShort).
- [x] Detalhes de DRAMA sem seção Elenco.
- [x] Firestore sem títulos EN (limpeza + guard na leitura); leituras do dia bem abaixo de 5000.
- [x] Busca: título novo encontrado na API aparece no Room/Firebase e na próxima abertura vem do cache local.

> **Status 05/12**: todos implementados, `compileDebugKotlin` ok. Pendente: **instalar no Xiaomi/TVBox e validar no aparelho** (swipe do pager, painel de tokens, filtros).