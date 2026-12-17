# DirectDrama — Documentação da API (não oficial)

Fonte: `https://directdrama.com` · Catálogo: mini novelas / séries verticais (~32 mil títulos, ~4,4 mil dubladas em PT)
Documento gerado em 2026-11-25 a partir de HAR real de reprodução (episódio 1 — *A Visão do Destino no Oceano*, dublado).
API privada: sem chave, sem contrato, pode mudar sem aviso.

---

## 1. Visão geral do fluxo

```
GET /pt/serie/<slug>/episodio-N        → HTML com payload embutido (ids de todos os episódios)
GET /api/stream/<episodeId>?locale=pt  → JSON com URL do HLS + legendas + nav next/prev
GET <url m3u8 mestre>                  → HLS: 4 variantes H.264 verticais + 2 trilhas de áudio
GET /subs/<episodeId>/<lang>.vtt       → legendas WebVTT separadas (pt default, en)
```

Requisitos mínimos em todas as chamadas:
- `User-Agent` de navegador (ex.: `Mozilla/5.0 ... Chrome`)
- `Referer` da página do episódio (no stream, `https://directdrama.com/pt/serie/<slug>/episodio-N`)
- Cookie **não é exigido** (HAR real não enviou nenhum cookie no caminho de reprodução)

## 2. Catálogo (listagem)

Não existe rota JSON de listagem (`/api/series`, `/api/search` → 404). O catálogo é server-rendered: parsear os `<a href>` das páginas HTML.

| Página | Conteúdo |
|---|---|
| `/pt/dublados` | dublados em português |
| `/pt/completas` | séries completas |
| `/pt/populares` · `/pt/lancamentos` · `/pt/explorar` | rankings |
| `/pt/genero/<g>` | romance, vinganca, mafia, lobisomem, bilionario, fantasia, renascer, ceo, suspense-2 ... (22) |
| `/pt/plataforma/<p>` | reelshort, netshort, freereels, pinedrama, moboreels, shortmax, idrama, luminareels ... (17) |
| `/pt/buscar?q=<termo>` | busca |

Cada página renderiza ~36 cards sem paginação visível. Para catálogo completo: varrer páginas de gênero + plataforma e deduplicar por slug.

Extração de slug (regex):
```
href="https://directdrama.com/pt/serie/([a-z0-9-]+)"
```

## 3. Página do episódio → ids

`GET /pt/serie/<slug>/episodio-1` devolve HTML (Next.js App Router) com o payload no `self.__next_f.push(...)` duplamente escapado:

```json
"episodes":35,"episodes":[{"id":10674419,"number":1,"durationSec":null,"thumbKey":null,"title":null},{"id":10674420,"number":2,...}]
```

Junto vem metadados da série: nome, `coverKey`, `status` ("completed"/...), total de episódios.
**Um único GET dá o mapa de todos os ids da série** — é de lá que sai o parâmetro do stream.

Cobertura extra na página: capa em `https://directdrama.com/img/covers/<coverKey>/720.webp`.

Unescape antes de parsear: `"\\\\" → "\"`, `"\\\\\\\" → "\\\""` (o número exato de barras varia conforme onde o HTML é interceptado — calibrar com o trecho bruto).

## 4. Stream (o coração)

### Request
```
GET /api/stream/<episodeId>?locale=pt&hevc=1
User-Agent: Mozilla/5.0 ... Chrome
Referer: https://directdrama.com/pt/serie/<slug>/episodio-N
```
`locale`: pt, en, es, tr, id, ja, ko, de, ar, ... (31 idiomas).
`hevc=1`: oferece variante HEVC se existir (opcional; a maioria veio só H.264).

### Response (resposta literal capturada)
```json
{
  "episodeId": 10674419,
  "type": "hls",
  "url": "/px/fr/vt/d5599c56-7f09-4946-8824-16a5bb88fa03/h264-b0326ea3-7f5e-4889-893d-00c67925ca1e.m3u8",
  "expiresAt": null,
  "ttl": null,
  "sourceTag": "ad044s",
  "renditions": [],
  "subtitles": [
    {"lang":"pt","label":"pt","url":"/subs/10674419/pt.vtt","default":true},
    {"lang":"en","label":"en","url":"/subs/10674419/en.vtt","default":false}
  ],
  "durationSec": null,
  "next": {"number": 2, "href": "/pt/serie/a-visao-do-destino-no-oceano-dublado/episodio-2"},
  "prev": null
}
```

Notas:
- `url` e `subtitles[].url` são **relativas** → prefixar com `https://directdrama.com`.
- `expiresAt`/`ttl` vieram `null`, mas tratar a m3u8 como cache curto (minutos), não eterno.
- `next`/`prev` = navegação automática de episódio grátis.
- O `fr` em `/px/fr/vt/...` é roteamento por geo (o meu teste resolveu para FR).

### Códigos de erro do stream (tratar todos — são fluxo normal)
| Código | `error.code` | Ação |
|---|---|---|
| 403 | `viewing_context_required` | fazer `HEAD`/`GET` na página do episódio e repetir |
| 503 | `media_preparing` | backoff curto (~3s) e repetir |
| 409 | `not_ready` | backoff com retry-after e repetir |
| 429 | `rate_limited` | respeitar header `retry-after` |
| 404 | — | id errado / episódio sumiu |
| 410 | `gone` | episódio removido da fonte |

Backoff padrão do player deles: exponencial, timeout 15s por tentativa.

## 5. HLS (formato real)

Master m3u8 capturado — **4 variantes verticais H.264 (avc1.64) + grupo de áudio**:

| Resolução | Bandwidth | Notas |
|---|---|---|
| 1080×1920 | ~2.3 Mbps | avc1.640033 |
| 720×1280 | ~1.7 Mbps | avc1.640032 |
| 540×960 | ~1.1 Mbps | avc1.640028 |
| 480×854 | ~960 kbps | avc1.64001e |

Trilhas de áudio (`EXT-X-MEDIA`):
- `pt-PT` — dublado (DEFAULT=NO, AUTOSELECT=YES)
- `en-US` — original, AAC

Segmentos: fMP4 (`.mp4` com `init.mp4`) servidos direto de `directdrama.com/px/...` (mesmo host, sem referer adicional no HAR).
Legendas: **não** estão no HLS — só nos `.vtt` do item 4.

## 6. Endpoints auxiliares (login opcional)

Base: `https://directdrama.com/api`. Login opcional; token Bearer `access_token` (JWT).

| Rota | Uso |
|---|---|
| `POST /api/auth/login` `{email,password}` | login (CSRF resolvido via Origin/Referer do site) |
| `POST /api/auth/register` | cadastro |
| `POST /api/auth/logout` · `logout-all` | sessão |
| `GET /api/me` · `PUT /api/me/profile` | usuário, `vip_until` (null = grátis) |
| `GET/POST/DELETE /api/favorites/` | favoritas |
| `GET /api/lists` · `GET /api/progress` · `GET /api/series-completed/` | listas/progresso |
| `POST /api/view` `{episodeId, locale}` | registra visualização (fire-and-forget, `sendBeacon`) |
| `POST /api/progress` `{episodeId, positionSec, durationSec, ended}` | resume de playback |
| `POST /api/ratings/<id>` · `GET /api/comments` · `POST /api/requests` | notas, comentários, pedir série |
| `GET /api/presence` | presença |

Registro exige mais campos: `{username, email, password, code(6 dígitos), consents}`.

## 7. Cliente Kotlin (OkHttp + Media3/ExoPlayer)

Dependências:
```
androidx.media3:media3-exoplayer
androidx.media3:media3-datasource-okhttp
androidx.media3:media3-exoplayer-text   // WebVTT (WebvttParser)
com.squareup.okhttp3:okhttp
com.google.code.gson:gson               // ou Moshi
```

```kotlin
object DramaApi {
    const val BASE = "https://directdrama.com"
    private val UA = "Mozilla/5.0 (Linux; Android 15) Chrome/158 Mobile Safari/537.36"

    val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun get(url: String, referer: String? = null): Response =
        http.newCall(Request.Builder().url(url)
            .header("User-Agent", UA)
            .apply { if (referer != null) header("Referer", referer) })
            .build()).execute()
}

data class EpisodeRef(val id: Long, val number: Int)
data class Subtitle(val lang: String, val url: String, val isDefault: Boolean)
data class StreamInfo(
    val episodeId: Long, val type: String, val url: String,
    val subtitles: List<Subtitle>, val nextHref: String?, val prevHref: String?
)

fun abs(u: String) = if (u.startsWith("/")) DramaApi.BASE + u else u

// --- 1) page → ids dos episódios ---
fun episodeIds(pageHtml: String): List<EpisodeRef> {
    val clean = pageHtml.replace("\\\"", "\"")
    return Regex("\"id\":(\\d+),\"number\":(\\d+)").findAll(clean)
        .map { EpisodeRef(it.groupValues[1].toLong(), it.groupValues[2].toInt()) }
        .toList()
}

// --- 2) stream, com retry dos estados de negócio ---
fun stream(epId: Long, referer: String): StreamInfo {
    var tries = 0
    while (true) {
        val resp = DramaApi.get("${DramaApi.BASE}/api/stream/$epId?locale=pt", referer)
        when (resp.code) {
            200 -> return run {
                val j = JsonParser.parseString(resp.body!!.string()).asJsonObject
                fun sub(o: JsonObject) =
                    Subtitle(o["lang"].asString, abs(o["url"].asString), o["default"]?.asBoolean ?: false)
                StreamInfo(epId, j["type"].asString, abs(j["url"].asString),
                    j.getAsJsonArray("subtitles").mapNotNull { it?.asJsonObject?.let(::sub) },
                    j.getAsJsonObject("next")?.get("href")?.asString,
                    j.getAsJsonObject("prev")?.get("href")?.asString)
            }
            403 -> { DramaApi.get(referer, method = "HEAD").close() }   // viewing_context_required
            503 -> Thread.sleep(3000)                                   // media_preparing
            409 -> Thread.sleep((resp.header("retry-after")?.toLongOrNull() ?: 2L) * 1000)
            429 -> Thread.sleep((resp.header("retry-after")?.toLongOrNull() ?: 3L) * 1000)
            else -> throw IllegalStateException("stream http ${resp.code}")
        }
        resp.close()
        check(++tries < 6) { "retries_exceeded" }
    }
}

// --- 3) player ---
fun play(player: Player, ds: OkHttpDataSource.Factory, info: StreamInfo) {
    val item = MediaItem.Builder().setUri(abs(info.url))
        .setMediaMetadata(MediaMetadata.Builder()
            .setSubtitleConfigurations(listOf(info.subtitles.map { SubtitleConfiguration(
                Uri.parse(abs(it.url)), C.MIME_TEXT_VTT, it.lang,
                if (it.isDefault) C.WEBVTT_STYLE_IDENTIFIER : null, it.lang) }))
        .build())
        .build()
    player.setMediaSource(HlsMediaSource.Factory(ds).createMediaSource(item))
    // preferir áudio pt (dublado):
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
        .setPreferredAudioLanguages("pt").build()
    player.play()
}
```

Catálogo offline-first: raspar as páginas do item 2 uma vez, salvar em Room, cache de algumas horas. Não martelar o site (429).

## 8. Ruído / o que ignorar

- `bancadeltempoidea.org`, `aarems.org` (text/plain vazio c/ `uidm=UUID`), `/img.gif`, `/25`, `/20` → beacons de telemetria/ad, nada a ver com o player.
- Firebase (`/sb/au/...`) → analytics.
- Cookie `dd_view` aparece em sessões web, mas **não** é exigido no caminho stream do HAR.

## 9. Plano B / observações

- Arquitetura idêntica à do Dramaflix (`/api/stream`, JWT, `vip_until`) — bom fallback se este site mudar.
- Se as m3u8 passarem a expirar, revalidar stream a cada abertura de player (já é o comportamento do código acima).
- Diagnóstico quando algo quebrar: capturar HAR no navegador e diffar contra esta doc.
