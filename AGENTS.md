# MeuAppIPTV — contexto do projeto

> Projeto ativo. Convenções gerais: `C:\drael\AGENTS.md` (fonte única).
> Checkpoint de progresso: `docs/progresso.md`.

## O que é
App Android **IPTV** (Kotlin + Jetpack Compose). Rodeia em **TV/TVBox (D-Pad)** e **celular/tablet (toque)**.
- Package / applicationId: `com.romeu.meuappiptv`
- Build: AGP 9.5.2 · Kotlin 2.2.10 · Compose BOM 2025.01.01 · compileSdk 36 · minSdk 23
- Vídeo: Media3/ExoPlayer 1.10.1 · YouTubePlayer (trailers) · Chromecast
- Dados: Room (`meu_iptv_db`) + SharedPreferences · Rede: OkHttp 5, Coil, Jsoup

## Mapa de telas (`telaEstado` em `MainActivity.AppPrincipalLayout`)
`login → splash → home → (detalhes | player | drama_player | actor_details | busca_ai | configuracoes)`
+ overlay `mostrarDramaDetalhes`. Abas 0–4: Início/TV/Filmes/Séries/Perfil.

## Endpoints externos (pontos frágeis)
| Uso | URL |
|---|---|
| Índice M3U | `https://bin2.painelr.top/s/<user>/<pass>/download_m3u/` |
| EPG (XMLTV) | `http://zed7.top/xmltv.php?username=…&password=…` |
| Login (hoje Apps Script) | `https://script.google.com/macros/s/AKfycb…/exec?email=…&senha=…` → **virará Firebase** |
| DramaFlix | `https://dramaflix.cc/api/series?language=PT&limit=1315&offset=0&dubbed=1` (⚠️ Cloudflare 403) |
| TMDB | API key fixa no código `IPTVEngine.kt` |
| IA (Luzia) | `https://chat.luzia.com/pt/luzia` via WebView → **virá Drael** |
| Verificação de update | `https://raw.githubusercontent.com/R0dr1g0-Dev/IPTV/refs/heads/main/update.json` |

## Chaves / credenciais
- **Drael (IA)**: base `https://drael.sh/v1`, rota `chat/completions`, modelo `drael-v1`, auth `Bearer <key>`. Chave em `C:\Users\Thiago\.config\drael\credential` (`dt-…`).
- **Firebase**: ainda sem `google-services.json`.

## Convenções deste projeto
- Código-fonte em `app/src/main/java/com/romeu/meuappiptv/`.
- Saídas/relatórios em `docs/` · trabalho temporário em `_tmp/` (apagável).
- Seguir o `AGENTS.md` global: um projeto = uma pasta, PT-BR, nome do usuário = **Rodrigo**.

## Avisos e respostas no Telegram (regra permanente)
> Push de conclusão/erro/opções via `./avisa.sh "msg"` (Telegram @R0MEU26).
> **Foto**: `AVISA_FOTO=_tmp/x.png` **com barra normal** (com `\` o bash engole e o `[ -f ]` falha silencioso → texto sem foto); o `set` precisa estar no MESMO cmd do avisa e na forma `set "VAR=valor"` — `set VAR=valor & cmd` mete um ESPAÇO no fim do valor e o `[ -f ]` quebra igual; caption ASCII-only via `AVISA_CAP=@_tmp/_capN.txt`.
> **Regra do Rodrigo (19/12): TODA resposta dele ganha push no TG** — não só conclusão/erro; cada reply aqui acompanha um `avisa.sh`.
> **Regra do Rodrigo (23/12): CADA RACIOCÍNIO no TG** — não só o final: antes/depois de cada etapa (diagnóstico, decisão, próximo passo) manda um `avisa.sh` curto dizendo o que está fazendo/pensando. Não esperar concluir tudo para avisar.
> **Quando o push pedir resposta, ESPERAR**: o watcher `docs/_aguarda_tg.mjs` (background; garantir vivo com `tg_up.cmd` na raiz — idempotente, e o Agendador `DraelTgWatcher` o relança a cada 5 min) imprime `TG> <texto>` com o que o Rodrigo digitar no Telegram — **acatar e executar** com base nessa mensagem (sem precisar repetir aqui na conversa). Em VÁRIOS terminais: o watcher é único (guard do `tg_up.cmd` + tarefa `DraelTgWatcher`); toda saída também vai p/ `_tmp/tg_watcher.log` — sessão sem push ao vivo lê esse arquivo; offset em `_tmp/.tg_offset.json` (reinício não repete backlog).
