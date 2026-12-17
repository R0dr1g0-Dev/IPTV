# T11 P4 — APIShort Multi-plataforma (Dramas)

> Plano de execução · Criado 03/12/2026 · ~8 h estimadas

## O que é
Substituir o DirectDrama (fonte única, scraping frágil) pela API **APIShort** com
catálogo unificado de **5+ plataformas**, cache local Room + Firebase Firestore
para metadados, e episódios HLS sempre fresh (auth_key expira em ~8h).

## Credenciais
| Chave | Valor | Limite |
|---|---|---|
| Primária | `vbs_587476f25323aeb29c805980958fbc4229c3db8e410b6003` | 100 req/dia |
| Secundária | `vbs_0af4b107816c9115d6635fc59758a38fc25a3b3f8532d109` | 100 req/dia |

Budget total: **200 req/dia**. Uso estimado: ~8 req/sync + 1 req/ep + 1 req/search = sobra p/ 50+ dramas/dia.

## Plataformas (confirmadas funcionando 01/12)
| Plataforma | Popular | Episódios | Formato |
|---|---|---|---|
| shortmax | `api/v1/popular?lang=id&page=1` | `api/v1/alleps/{code}?lang=id` | `{code, name, cover, episodes, summary, tags[]}` |
| dramabox | `api/dramabox/latest?lang=en` | `api/dramabox/allepisode?bookId={id}` | `{bookId, bookName, ...}` |
| reelshort | `home?lang=en` | `allepisodes/{id}` | `{popular: [{chapters, ...}]}` |
| goodshort | `home?lang=id` | `chapters/{id}` + `batchload/{id}` | `{...}` |
| vigloo | `api/browse/programs?page=1&limit=20` | `api/play/{dramaId}/{epNum}` | `{...}` |

Base URL: `https://apishort.com/v1/{platform}/...`
Headers: `Authorization: Bearer <key>` + `User-Agent: MeuIPTV/1.0`

## Arquitetura (2 camadas)

```
┌─────────────────────────────────────────────────────────┐
│ CAMADA 1 — Metadados imutáveis (Room + Firestore)       │
│ nome, cover, sinopse, code, tags, views, ep_count       │
│ Sync 1×/dia · Cache local < 24 h = mostra sem rede      │
└─────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────┐
│ CAMADA 2 — Episódios mutáveis (SEMPRE FRESH)            │
│ m3u8 URLs com auth_key (expira ~8 h)                    │
│ Fetch na hora de assistir · Nunca em cache              │
└─────────────────────────────────────────────────────────┘
```

## Passos de execução

### Passo 1 — `data/ApishortApi.kt` (~2 h)
- Cliente OkHttp (reusa o shared client de `IPTVEngine`)
- Rate limiter: reset diário (prefs `APISHORT_DAY`), fallback automático primária→secundária
- `syncCatalogo(): List<DramaItem>` — 1 chamada por plataforma (5 req), normaliza, deduplica
- `buscar(platform, query): List<DramaItem>` — busca na plataforma específica
- `getEpisodios(platform, code): List<DramaEpisodio>` — 1 req, retorna TODOS eps c/ m3u8
- Normalizadores por plataforma (converter formato diferente → `DramaItem` comum)
- Modelos: `DramaItem`, `DramaEpisodio`

### Passo 2 — `data/DramaCatalogDb.kt` (~1 h)
- Room entity: `DramaCatalogEntity(platformCode PK, platform, code, name, cover, synopsis, epCount, tagsJson, views, addedAt)`
- DAO: `upsertAll(List)`, `all()`, `search(text)`, `count()`, `clear()`
- Integrar no `AppDatabase` existente (nova table + migration)

### Passo 3 — Sync de catálogo + Firebase (~1.5 h)
- `LaunchedEffect` no AppPrincipalLayout: checar Room < 24h → pronto; senão → `syncCatalogo()`
- Upsert no Firestore `dramas_catalog` (coleção aberta, sem auth) — multi-device
- Skeleton da grade durante o primeiro sync
- Prefs: `APISHORT_SYNC_MS` (timestamp último sync ok)

### Passo 4 — Player + episódios (~1.5 h)
- Integração no fluxo existente: `MidiaItem(tipo=DRAMA, id="drama_as_{platform}_{code}")`
- Detalhes do drama: fetch `getEpisodios()` em background → grid de números (reusar pattern)
- Clique ep N → `ExoPlayer.setMediaItem(m3u8_url)` (mesmo `TelaPlayerDrama` de hoje)
- Auto-play: próximo ep já tem URL na memória (todos vieram no mesmo JSON)
- Fallback: se APIShort falhar → DirectDrama ainda funciona (mantido como backup)

### Passo 5 — Busca 3 camadas (~1 h)
- Aba Dramas na Descobrir: campo de busca
- **Camada 1**: `dao.search(query)` (fuzzy local, <50 ms)
- **Camada 2**: Drael — "Qual plataforma entre [shortmax, dramabox, reelshort, goodshort, vigloo] passa '{query}'? Responda SOMENTE o nome ou DESCONHECIDO." (1 req)
- **Camada 3**: `ApishortApi.buscar(plataforma, query)` → cards → upsert novos no catálogo
- Resultado mesclado: local + remoto (dedupe por platform_code)

### Passo 6 — UI + Config (~1 h)
- Badge de plataforma nos cards: pill pequena (coloreada por plataforma)
- Config: seção "Dramas APIShort" com "Último sync: hoje HH:mm · N títulos" + botão "Recarregar"
- Estado vazio: ícone + "Catálogo carregando…" durante sync inicial
- Remover `DirectDramaScraper` como fonte primária (manter código p/ fallback)

## Ordem e dependências
```
Passo 1 ──► Passo 2 ──► Passo 3 ──► Passo 4 ──► Passo 5 ──► Passo 6
(2h)       (1h)        (1.5h)     (1.5h)      (1h)        (1h)
  └─────────── pode rodar em paralelo com P2 (Teclado IPTV) ───────────┘
```

## Riscos
- **auth_key expira em 8h** → nunca cachear episódio (fetch sempre fresh); mitigação: se URL 403, re-fetch `getEpisodios`
- **Rate limit 429** → fallback chave automática + stale cache
- **Formato das APIs muda** → normalizador isolado por plataforma; se uma quebrar, as outras continuam
- **Firestore sem regras** → criar coleção com `allow read/write: if true` antes do primeiro push

## Validação
- Build + install no Xiaomi (celular)
- Testar: abrir aba Dramas → grade populada em <1s (cache Room)
- Testar: buscar nome → encontra no local / IA / API
- Testar: clicar drama → episódios carregam → play m3u8 → auto-play próximo
- Testar: force-stop → relançar → grade aparece sem rede (cache)
- TVBox (quando disponível): D-pad nos cards + player fullscreen
