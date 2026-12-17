# GoCine IA — Como Funciona (Análise do APK)

> Análise de `com.gov4cinefilmeseseries` — JADX + strings dex + probe API
> Data: 2026-11-28 · Fonte: `_tmp/gocine/decomp` + probe node

## Resumo em 1 frase

O GoCine faz um **POST simples** pra um backend próprio que chama o LLM, faz o match no catálogo server-side, e devolve **itens prontos pra renderizar** (com poster, id, nome). Sem streaming, sem fuzzy local.

---

## Arquitetura

```
┌──────────────┐         POST /ai/v2/chat/send/{code}
│   APP GoCine │ ────────────────────────────────────────┐
│  (Android)   │                                         ▼
│              │         JSON completo com recomendações  ┌─────────────────────────────┐
│  renderiza   │ ◄──────────────────────────────────────── │  Backend Laravel (GoCine)   │
│  cards direto│                                          │  gocinev4.notfounderror404.com│
└──────────────┘                                          │                               │
                                                           │  1. Chama LLM (qual?)        │
                                                           │  2. Faz match no DB deles    │
                                                           │  3. Devolve Media[] prontos │
                                                           └─────────────────────────────┘
```

## Endpoints IA

Base: `https://gocinev4.notfounderror404.com/public/api/`

| Método | Rota | Uso |
|--------|------|-----|
| POST | `ai/v2/chat/send/{code}` | **Principal** — enviar pergunta |
| GET | `ai/v2/chat/history/{code}` | Histórico da conversa |
| POST | `ai/v2/chat/reset/{code}` | Resetar conversa |
| POST | `ai/v2/chat/unlock/start/{code}` | Iniciar trial grátis (ver anúncio) |
| POST | `ai/v2/chat/unlock/claim/{code}` | Claimar uso grátis pós-anúncio |
| GET | `ai/recommend/{code}` | Recomendações passivas |

## Auth

- Header: `Authorization: Bearer <access_token>`
- Path: `{code}` = código de sessão do dispositivo (obtido no login)
- Backend: Laravel + Cloudflare

## Request Body (`sendAiChatMessageV2Call`)

```json
{
  "message": "quero filmes de ficção científica",
  "profile_id": 42,
  "session_id": "sessao-xyz"   // opcional — só em multi-turno
}
```

Campos:
- `message` (String) — pergunta do usuário
- `profile_id` (Int) — id do perfil (para personalização por genre)
- `session_id` (String, opcional) — mantém contexto da conversa

## Response

```json
{
  "action": null,
  "reply": "Aqui estão algumas sugestões de ficção científica:",
  "recommendations": [
    { "id": 123, "title": "Interestelar", "poster_path": "/xxx.jpg", "year": "2014", ... }
  ],
  "locked_recommendations": [],
  "session_id": "nova-sessao-abc",
  "usage": { "left": 7, "limit": 10, "used": 3, "vip": false },
  "vip": false,
  "vip_cta_url": null,
  "limit_reached": false,
  "error": null,
  "unlock": null
}
```

### `recommendations[]` — objeto `Media`:
Cada item já vem **pronto para renderizar** com poster, id interno, tipo, ano, etc. O app não faz nenhum processamento local de nomes.

### `usage`:
Sistema de uso limitado: N perguntas/dia. Se esgotar → mostra anúncio (rewarded ad) para liberar mais. VIP = ilimitado.

## Como o GoCine é rápido?

**Não é streaming.** É:

1. **Backend próprio faz tudo** — o LLM + match no catálogo roda no servidor deles
2. **Devolve itens prontos** — o app só renderiza cards (poster + título) sem nenhum processamento
3. **Base de dados curada** — eles têm ~milhares de filmes indexados com ids internos, e o LLM é instruído a retornar esses ids
4. **Latência total estimada**: depende do LLM + match server-side. Provavelmente 3-8s.

## Comparação com MeuAppIPTV atual

| Aspecto | GoCine | MeuAppIPTV (hoje) |
|---------|--------|-------------------|
| LLM | Backend próprio (prov. OpenAI/Gemini) | Drael direto no client |
| Match com catálogo | **Server-side** (backend) | **Client-side** (fuzzy Levenshtein) |
| Stream SSE | Não (POST→JSON completo) | Não (agora; Drael suporta) |
| Percepção de velocidade | Skeleton → cards em ~3-8s | "Pensando..." → cards em ~28-90s |
| Uso limitado | Sim (N/dia + ads) | Não (free) |
| Multi-turno | Sim (session_id) | Não (stateless) |
| Personalização | Por perfil (genres favoritos) | Por nome do usuário |

## O que adaptar no MeuAppIPTV

### Opção A — Streaming SSE (rápido, sem infra nova)
Drael suporta `stream: true` com formato OpenAI (`text/event-stream`). 

Mudança em `AdrianRepository.kt`:
- POST com `"stream": true`
- OkHttp `EventSourceListener` acumula `choices[0].delta.content`
- Mostrar tokens chegando (animação de digitação)
- Quando termina (`finish_reason != null` ou `[DONE]`), extrai JSON, faz fuzzy, renderiza

**Ganho**: TTFB cai para ~1.5s (usuário vê resposta começando imediatamente). Tempo total igual, mas **percepção** muito melhor.

### Opção B — Prompt otimizado p/ match local mais rápido
Pedir ao Drael para retornar títulos EXATOS do nosso catálogo (passar os top-500 títulos como referência no system prompt). Isso elimina a fuzzy match e acelera o passo pós-resposta.

**Ganho**: Remove 1-3s de processamento local.

### Opção C — Proxy server-side (estilo GoCine, a longo prazo)
Um endpoint leve (Cloudflare Worker / Firebase Function) que:
1. Recebe a pergunta
2. Chama Drael
3. Faz match contra catálogo
4. Devolve itens prontos

**Ganho**: Cliente fica mínimo (~1 request), server faz o trabalho pesado. Mas exige infra.

## Conclusão pro Rodrigo

O GoCine **não tem nada mágico em velocidade**. A diferença é:
1. Eles fazem o match **no servidor** (não no aparelho)
2. Devolvem **dados prontos** (poster + id + nome)
3. O app deles só renderiza

Para termos o mesmo efeito com Drael, a **Opção A (SSE)** dá a melhor percepção imediata com zero infra nova. A **Opção B** (prompt mais preciso) reduz o tempo pós-resposta. Juntas, tiram a experiência de "28s parado" para "começa a responder em 1.5s + cards em 5-15s".
