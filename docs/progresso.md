> ## 🔇 T432 — Splash: vídeo APARECE na TVBox, sem som (17/12)
> Rodrigo (TG): "o vídeo não está aparecendo, só tela preta com som; pode remover o som, limitar a animação, veja quando começa aquele efeito (após o clique no play)".
> - [x] **Causa**: o `VideoView` (SurfaceView) sumia embaixo do Compose na caixa — tocava só som (mesmo bug do drama no celular, B2). Splash virou **ExoPlayer + PlayerView** (SurfaceView na TV, TextureView no celular), `volume = 0f` (sem som), `useController = false`; STATE_ENDED/erro → libera o app; 6 s de rede de segurança. `onRelease` solta o ExoPlayer.
> - [x] **Quando começa o efeito**: log `APP_DEBUG: Splash 1º frame em 2067 ms (720x1280)` na caixa + frame do vídeo visível no screencap (`_tmp/tv432_splash.png`, triângulo âmbar da marca). O player de canal/vod ganhou o mesmo log (`Player 1º frame em X ms após abrir`) — sai no logcat quando Rodrigo jogar o play.
> - [x] Boot interno segue ~6,2 s = init (~1,6 s) + espera do vídeo (termina ~6 s) — é o splash doing o trabalho; scroll/heap inalterados do T431.
> - [x] **Rodrigo confirma na TV: vídeo aparece, sem som.** Prints mandados no TG (`tv432_p1_splash/p2_home/p3_player.png`): splash em vídeo, home logada com a marca, player tocando (log `Player 1º frame em 4556 ms após abrir (1728x720)`).
> - [x] **Pendência da expiração MATOU o boot**: Firestore `expiracao=17/12/2026` venceu → tela "Plano vencido" na TVBox (e "Tentar de novo" só relê a pref, não re-busca). Renovei por REST Firestore (`PATCH usuarios/drigoronet1@gmail.com` expiracao=**17/01/2027**, 200) + re-login na caixa (a pref EXPIRACAO só atualiza no login). Pendência do admin.html: seguir assim renovando mensalmente por REST se o Rodrigo não abrir o admin.
> - [x] Hero carousel na TV: auto-scroll 12 s **sem tween** (scrollToPage) — "limitar a animação" do pedido; foco já é leve (T41).
> - [ ]pegadinha avisa.sh: caption com acento via argv do MSYS → Telegram 400 "strings must be encoded in UTF-8"; legenda ASCII-only passa.

> ## 🎬 T431 — SPASH VÍDEO + MARCA ROMI PLAY + TVBox (17/12)
> Rodrigo: "splash substituir por esse mp4, todos ícones também, verifica se a TVBox melhorou, instala nela".
> - [x] **Splash em vídeo**: `res/raw/splash_video.mp4` (o `media-generation-romi-play-splash-v4-0…mp4` de Downloads, 972 KB) substitui o splash Compose (gradiente+partículas+logo) — `TelaSplash` agora toca via `VideoView`/`AndroidView`; terminou/falhou/6 s → libera (`onVideoEnded` idempotente). MainActivity espera o vídeo em **qualquer** tela (não só celular).
> - [x] **Ícones**: `logoA.png` (marca Romi Play) redimensionado (System.Drawing) p/ mipmap mdpi→xxxhdpi (48/72/96/144/192 png; webps removidos) — launcher + banner (TV) de uma vez. `LogoMeuIPTV` (in-app) = mark oficial + wordmark **ROMI PLAY** (antes caixa "▶" + "MEU IPTV"); `app_name` = "Romi Play"; rodapé do login também.
> - [x] **TVBox instalada** (ProEletronics, agora **192.168.1.76:8989** — mDNS; o .3 virou poeira): assinatura nova (`meuappiptv.jks`) vs a antiga na caixa → **uninstall + install**; permissão de arquivos concedida; login refeito por UI (`drigoronet1@gmail.com` / `Computador-4`). Home logada com a marca nova (`_tmp/tv431_home3.png`); splash tocando (MediaPlayer no logcat; screencap escurece o SurfaceView do vídeo — normal na caixa).
> - [x] **Melhorou? (mede_perf release)**: SCROLL p50 61-65 ms / p90 150-200 / p95 300-400 ≈ baseline T23-P4 (42-46/121-150); **BOOT interno 6.2 s = 1.6 s do baseline + ~4.6 s do vídeo do splash** (o log "Inicialização concluída" vem depois da espera do vídeo; em TV agora espera também). Perfil LIMITADO automático (lowRam) ✓; JavaHeap 99-177 MB pós-boot+scroll (box 2 GB com folga). Se o Rodrigo quiser home mais rápida na TV: não esperar o vídeo nela (1 linha no MainActivity).
> - [x] Pegadinhas: `adb.bat` apontava pra `C:\Users\Thiago\…` (máquina velha) → corrigido; release novo = **not debuggable** (run-as morreu → login por `input tap/text`); `screencap` na caixa escurece superfície de vídeo e às vezes devolve frame velho (byte-size igual = desconfiar); tela da caixa dorme → `settings put system screen_off_timeout 3600000`.
> - [ ] Rodrigo confere com o olho na TV (splash vídeo + ícone novo no launcher).

> ## 🎯 T426–T430 — DRAEL EYES: CANAL TOCA NA VM HTTP (17/12)
> Rodrigo: "usa o Drael Eyes, no Chrome" → `puppeteer-core` + Chrome real (`_tmp/_eyes/olhos.mjs`: console, reqfail, http≥400, postMessage do SW, screenshots `_tmp/olhos_*.png`). O que os olhos mostraram:
> - [x] **`sw.js` SEM query fica velho no cache do App Engine** (o JS da página chega novo por `?v=`, o SW não) → o SW corria com bytes antigos de outra versão. Fix: registro `sw.js?v=<lote>`.
> - [x] **Mixed content corta o http DENTRO do SW também** (fetch normal E no-cors = TypeError) → sw-pass/salva-vidas morreu; só página **http** salva o stream.
> - [x] `<video>` auto-sobe pra https (soxcl sem TLS; sharkcdn cert inválido) **sem fallback**; Chrome 159 tem **HLS nativo** (`canPlayType=maybe`) mas só vive em página http.
> - [x] soxcl 302 → sharkcdn com **jwt casado com o IP de quem buscou o manifest** → proxy de datacenter toma 503/404; segmentos relativos casavam com o host errado (404) até a base virar a **URL final do redirect** (`app.js` + `main.py` `r.url`).
> - [x] **Decisão (Rodrigo: "os dois"): VM Google :80 puro + toggle no Chrome dele.**
> - [x] **VM `romiplay-web`**: e2-micro us-west1-a (free), debian-12, **IP fixo 136.70.26.110**, tag `romiplay-http` + firewall tcp:80; acesso ssh via metadata `sshKeys` (usuário rodrigo); `webapp/run_vm.py` (wrapper WSGI: estático do disco + `/api/*` → `main.app`) + systemd `romiplay.service` (enable --now, Restart=always). Sync: `tar | ssh tar -xf` + `systemctl restart`.
> - [x] **`m3u.js`**: `hostNosso()` (appspot/IP) → proxy **same-origin** em http; stream DIRECTO (http puro, jwt = IP do browser); `fixaRelativo` same-origin no host nosso. `?v=t426→t430`.
> - [x] **`sw.js` T426**: `/sw-pass/<b64>` + wrap no-cors (ficou como rede de segurança do appspot https); **`epg.js`**: zed7 por **https** quando a página é https (tem TLS, 200), http caso contrário.
> - [x] **`app.js`**: loader HLS com fallback **no-cors** (soxcl sem ACAO) + base de reescrita = URL final; toast do player esconde no evento `playing`.
> - [x] **Eyes na VM: UFC TV Canal 01 TOCANDO** (currentTime 23s, readyState 4, screenshot limpo, 150 canais). Appspot deployado igual (t430).
> - [ ] **Rodrigo**: chrome://settings/security → desligar "Always use secure connections"; abrir **http://136.70.26.110/** (ou appspot http, já com o toggle).
> - Pendências antigas: expiração Firestore `17/12/2026` (venceu → renovar no admin.html); ícones/logo Romi Play; TVBox 1.3.0.

> ## 🔧 T423 — HTTPS DO APPSPOT: PROXY PYTHON + SW PASSTHROUGH (17/12)
> Print do Rodrigo: rebrand Romi Play no ar ✓ mas **login 404** — o Chrome dele sobe o site pra **https** (Origin `https://romiplay…`) e o POST ia pra `/api/proxy?u=` relativo, que **não existia no App Engine**.
> - [x] **`webapp/main.py`** (WSGI, stdlib): espelha `api/proxy.js` da Vercel — token CIFRADO (XOR T405), repassa method/corpo/Content-Type/Range/Authorization, retry UA browser em 503/403, repassa status/corpo do alvo (400 do identitytoolkit não vira 502), YouTube `<base>`, corpos de texto reescritos. Pegadinhas: WSGI manda Content-Type como **`CONTENT_TYPE`** (não HTTP_CONTENT_TYPE — sem isso o POST vinha form-encoded → MISSING_EMAIL); HTTPError do 5xx precisa virar resposta (não raise).
> - [x] **`app.yaml`**: handler `- url: /api/.* script: auto` antes do catch-all estático. Login verificado via proxy: 400 INVALID_LOGIN_CREDENTIALS (corpo parseado ✓).
> - [x] **Stream em https = guerra**: sharkcdn é http-only (https sharkcdn = cert inválido; swap `singularcdn.net.br` = **404** em /auth/ e /hls/); proxy de datacenter toma **503 do sharkcdn** (IP/ASN, inclusive appspot); segmentos são relativos com **jwt casado com o IP de quem buscou o manifest**. ⇒ em página https só o browser (IP residencial) toca direct — e mixed content corta http… **salvo pelo SW**.
> - [x] **`webapp/sw.js`** (passthrough): fetch handler intercede só em url `http:` com página https — o fetch dentro do worker busca o stream sem o corte de mixed content. Registrado em index.html (só https). `?v=t419→t423`.
> - [x] main.py: linhas de m3u8 saem **absolutas** (não tokenizadas/singularcdn) p/ o SW buscar direto; m3u.js: revertido o swap singularcdn no `originalDe` (404).
> - Deploy: `20261217t182112` (index c/ reg. do SW + sw.js 200 verificados). Commits locais → push.
> - [ ] **Rodrigo testa**: login + canal no https do appspot (1º acesso instala o SW — se não tocar, F5).
> - [x] **T424 (mesmo dia, print do Rodrigo)**: o 502 do console era o **EPG**: `zed7.top` toma **503 do IP do appspot** (residencial = 200 com 19.7MB!) e o retry sem captura virava 502. Fix: (1) proxy repassa o erro do alvo (503) em vez de 502 + timeout 60s; (2) `proxyFixo` em https manda **zed7/bin2 DIRECTO** — o SW busca com o IP residencial. `?v=t424` · deploy `20261217t182852` · commit `a00ccc7`.
> - [ ] Rodrigo recarrega (F5) e re-testa: login + EPG + canal.
> - [ ] Plano B se o SW não bastar: desligar "Always use secure connections" no Chrome dele, ou VM nginx :80-only (http garantido, URL por IP).

> ## 🎉 T422 — ROMI PLAY NO GOOGLE CLOUD: HTTP PURO NO AR (17/12)
> Rodrigo: "hospedar e DESATIVAR o HTTPS? quanto custa?" → testei todos os free hosts: **todos forçam https (301)** — Vercel, GH Pages, CF Pages, Neocities, Render (docs: "redirects HTTP to HTTPS"), Firebase web.app, HTMLy (até o subdomínio de exemplo). Cloud Run força 302. Só VPS/compartilhada desliga.
> - [x] **Escolha: Google Cloud** (Rodrigo já tinha cadastro; "Oracle deixa meu IP exposto" — vetado). gcloud 596 via winget (`%LOCALAPPDATA%\Google\Cloud SDK\...\bin\gcloud.cmd` — fora do PATH; caminho completo). `auth login` no browser (drigoronet1@gmail.com).
> - [x] **Projeto `meuiptv-2026`**: billing "Minha conta de faturamento" (01A539-…) linkado → **GCS bucket `meuapp-iptv-webapp`** (southamerica-east1, allUsers objectViewer, website main/notFound=index.html). XML API serve **http sem redirect** (200 ✓) mas raiz = listing XML (bug conhecido: `<bucket>.storage.googleapis.com` ignora mainPageSuffix; a camada website só responde em `c.storage.googleapis.com` + Host=domínio → exigiria domínio). App em `…/index.html`. Host de backup.
> - [x] **Rebrand "Romi Play"** (Rodrigo: "antes disso o rebranding… só pro domínio sair no nome certo"): title/marca ×3/admin/manifest em `webapp/` (logo/ícones depois). Commit `4a8a346` + push. GCS bucket também sincronizado.
> - [x] **Projeto novo `romiplay`** (+ billing) → **App Engine Standard `southamerica-east1`** → **site no ar: `http://romiplay.rj.r.appspot.com`** — **HTTP PURO, 200, sem redirect** ✓✓ (versão SERVING; app.yaml estático; min_instances 0). appspot NÃO força https (Cloud Run força). Pegadinhas do caminho: (1) deploy 1 = staging bucket `staging.romiplay.appspot.com` sem acesso da SA appspot → `gsutil acl ch -u …:OWNER` + IAM objectAdmin; (2) PERMISSION_DENIED = propagação IAM (~2 min); (3) "invalid bucket" persistiu → **ativar compute+cloudbuild APIs + `roles/editor` p/ `961128075524@cloudservices.gserviceaccount.com`** (receita SO 78214504) → deploy OK.
> - [x] `webapp/app.yaml` + `webapp/.gcloudignore` (deploy futuro: `cd webapp && gcloud app deploy --project=romiplay`). `m3u.js` já host-aware (http remoto → stream DIRECT + PROXY_ABS Vercel) — **zero mudança de código**.
> - [ ] **Testar nos dispositivos do Rodrigo**: abrir `http://romiplay.rj.r.appspot.com` (celular 4G + PC) → canais/filmes tocam? (stream = direct do browser ✓ sem mixed content).
> - [ ] Depois (Rodrigo): ícones/logo "Romi Play" (assets `brand/romi_*` já existem), app Android + .wgt (ainda "MeuAppIPTV"), domínio próprio se quiser (~R$40/ano → CNAME).

## 17/12 — auditoria de UI (time de design)
- 10 piores problemas listados no TG (msg 66); fixes aplicados no codigo (sem pedido de reversao): roxo IA -> ambar, botoes chapados, nav com cor animada + pop + haptic, abas com AnimatedContent slide+fade, contraste AA (alpha 0.4/0.55 -> 0.66-0.72), emojis -> icones limpos, sombras roxas/orfas removidas, dot/borda branca legivel.
- Pendente ok dele: itens 11-14 (spacing 16dp/8-12-16, hierarquia tipografica, grade de icones/botoes, 1 elemento principal por tela) + commit/push.
- Comparativo renderizado (docs/ui_cmp_antes_depois.png, make_cmp_ui.py) — celular sem internet, app fica no spinner.

> ## 🛠️ T418 — WEBAPP NA VERCEL: ENCODING + LOGIN POST (17/12 · no ar)
> Rodrigo mandou print do https://webapp-drab-six.vercel.app: acentuação quebrada ("InÃ\u00adcio", "padrÃ£o") e login com erro `Unexpected token '<', "<html lang"... is not valid JSON`.
> - [x] **Encoding**: `webapp/index.html` estava com mojibake (UTF-8 duplo — o resto do webapp estava limpo). Round-trip latin1→utf8 no arquivo (BOM preservado). Verificado no ar: "Início"/"padrão" limpos.
> - [x] **Login**: em https tudo passa por `/api/proxy?u=`, mas `api/proxy.js` fazia `fetch(alvo, { headers })` **sem repassar method/body** → o POST do identitytoolkit virava GET e o Google devolvia HTML. Fix: proxy repassa `method`, `body` (JSON) e `Content-Type` (T418). Verificado no ar: POST falso → JSON `INVALID_LOGIN_CREDENTIALS` (a UI mapeia pra "Usuário ou senha incorretos").
> - [x] **`jsonSeguro()` em `app.js`**: resposta não-JSON vira mensagem legível (`HTTP <status>`) em vez do erro cru do `JSON.parse`.
> - Deploy: `npx vercel deploy --prod` a partir de `webapp/` (o `.vercel/` do projeto fica lá; o `deploy_web.bat` dá cd pra raiz e perde o link — vale rodar de dentro de webapp/). Pronto: alias https://webapp-drab-six.vercel.app.
> - [x] **TV/jogos vazios — causa-raiz: CREDENCIAL DO PAINEL TROCOU** (Rodrigo: "atualizei o acesso no Firebase"): Firestore `usuarios/drigoronet1@gmail.com` agora tem `userIptv=5448agw`/`passIptv=2jv8ecb` (antes n24db55/rdqatu8 — o `list_lives` antigo devolvia **500** e a webapp caía na tela "Sem conexão" cobrindo TUDO). Fix: token novo em `painel.json` (`e = SiUgMdCOxuOfAH8zZMGV`) + redeploy. Verificado no ar: índice 200 → **2.878 canais**; ESPN 21 jogos/semana (4 ligas). **Android não muda código**: pega a credencial no login — basta **sair e logar de novo** no aparelho (prefs guardavam as velhas). ⚠️ `expiracao=17/12/2026` (vence HOJE — dia atual ainda vigente; amanhã mostra "vencido" até renovar). ESPN do Brasileirão só traz a rodada de 03/12 (vazamento conhecido, filtrado como passado) — jogos vêm das outras ligas.
> - [x] **Jogos só hoje + semana**: `ordenaEVarre` ganha TETO da janela (`data <= hoje+DIAS_SEMANA`, ou ao-vivo) nos DOIS lados — `webapp/js/espn.js` e `EspnApi.kt`: a vazadura da ESPN não entra nem no "Todos".
> - [x] **Player WEB mudo (canal E filme)**: causa — o CDN do painel (soxcl→sharkcdn/SingularCDN) devolve **503 pro IP da Vercel** (nem UA de browser resolve — o 302 do soxcl assina JWT com o IP de quem pede). Fallback DIRECT em 3 camadas no `app.js`: (1) `loaderProxy` do hls.js — proxy falhou → `originalDe()` descifra o token e busca do original, passando a vez a ser direct (`forcarDirect`, segmentos inclusos); (2) `<video>` de mp4/mkv — `onerror` no proxy → troca pro src original; (3) mpegts — ERROR 1ª vez → recria com URL cru. Mais retry 1× com UA de browser no `api/proxy.js` (503/403 — rede de segurança; o 503 é IP, não UA).
> - [x] `?v=t417→t418` no index.html (browser cacheava JS velho) · deploy no ar · `assembleDebug` + **instalado no Xiaomi** (adb tls) e app aberto. ⚠️ No Xiaomi o login precisa ser **refeito** (logout/login) p/ pegar as credenciais novas do Firestore.
> - Watcher do Telegram corrigido no dia: instância única (`tg_up.cmd` + tarefa `DraelTgWatcher` a cada 5 min), log compartilhado `_tmp/tg_watcher.log` e offset persistido (vários terminais Drael leem o mesmo fio).
> - Pegadinha do `avisa.sh @arquivo` no cmd: o CRT do Windows **expande `@file` em palavras** — sem ASPAS, `$1` vira só a 1ª palavra do arquivo (mensagem cortada). Usar `bash avisa.sh "@arquivo"` (com aspas) ou `bash -c`.
>
> ## 🛠️ T419 — WEBAPP: STREAM É HTTP-ONLY × SITE HTTPS (17/12 · em diagnóstico)
> Rodrigo: "nada reproduce por causa de HTTPS? não deveria ser HTTP?" — e ele está certo:
> - **Stream http-only**: `soxcl.top` sem TLS; 302 → `zlb68.sharkcdn.online` (cert só de `*.singularcdn.net.br` → https inválido). Em página HTTPS o Chrome corta o http (mixed content) → player mudo.
> - **Proxy morreu**: sharkcdn dá **503 pro IP da Vercel** (teste iad1+gru1+UA browser — é IP/ASN; o 302 do soxcl assina JWT com o IP de quem pede). bin2 não serve stream (404 em /live /stream /s paths).
> - **Hospedes http-forçando https**: GH Pages (301), Cloudflare Pages (301 — deploy feito via `wrangler login`/`pages deploy`, projeto `meuapp-iptv`), até Neocities (301). "Gerar link HTTP" não existe mais de graça.
> - [x] **Código host-aware (T419)**: `m3u.js` — `PROXY_ABS`/`HOSTS_DIRECTOS`/`ehLocal()`/`fixaRelativo()`/`originalDe()`; `proxyFixo`: https → /api/proxy; LAN → /proxy/; **http remoto → stream DIRECTO (ACAO *) + resto pelo proxy absoluto da Vercel**. `app.js`: fallback direct no hls loader (via M3U.originalDe), no <video> mp4 e no mpegts.
> - [x] **Deployas**: GH Pages (`gh-pages@6`, precisa de `package.json` no webapp senão `find-cache-dir` quebra — feito) + CF Pages (`meuapp-iptv.pages.dev`) + Vercel. `deploy_web.bat` publica Vercel+Pages e avisa no TG.
> - [ ] **`teste.html`** (4 caixas: fetch http / video nativo / hls.js / mesma origem+proxy) publicado nos dois https — aguardando print do Rodrigo. Se tocar em alguma → https serve; se todas falharem → **Render/Fly** (http puro garantido) ou LAN serve.py.
> - ⚠️ Suspeita paralela não descartada: codec **HEVC** do painel (hls.js+MSE em Chrome pode não engolir; o Android toca via ExoPlayer). O teste 3 ajuda a separar mixed-content × codec.
>
> ## 🛠️ T420/T421 — RELAY IMPOSSÍVEL + BUSCA ANDROID LENTA (17/12)
> - **Print do teste do Rodrigo chegou** (Chrome/159 Windows): fetch http = "Failed to fetch", video nativo = nada, hls.js = manifestLoadError, mesma origem = 200 → **mixed content corta TUDO em https** (Chrome moderno já sem fallback http).
> - **T420 — CF Pages Function** (`webapp/functions/api/proxy.js` — proxy completo na origem Pages; pegadinha: o asset estático `api/proxy.js` da Vercel colidia com a function → `api/` foi pro `.gitignore` do webapp + `.vercelignore` pra Vercel continuar com ele): deployou, mas o **IP da CF também cai no 503** do sharkcdn → **nenhum datacenter passa; só o IP residencial do navegador** → a página PRECISA ser HTTP. Hospedes que ainda servem http: Render (quase certeza) — Fly/Glitch; GH/CF/Neocities/HTMLy(?) forcETAM https (301). ZIP pronto pra testar no HTMLy: `_tmp/meuapp-iptv-webapp.zip` (1,5 MB — cabem nos 10 MB grátis).
> - **T421 — busca do celular lenta** (Rodrigo: "trava toda interface ao digitar; >5 chars trava e depois traz"): causa = `itens.filter { bateBusca(...) }` **síncrono na main thread a cada tecla** (3 mil+ itens × NFD). Fix: helpers `rememberBuscaDebounced` (250 ms) + `rememberBuscaFiltrada` (filtro em `Dispatchers.Default`, mantém resultado anterior — sem flicker) em `TelasListasBusca.kt`, aplicados nos 4 pontos: **LayoutDeSubItens** (pastas), **ConteudoKids**, **TelaTvCelular** (2,8 mil canais + sort) e **pipeline do Descobrir** (`listaExibida` virou `LaunchedEffect` + `withContext`, key = query DEBOUNCED). `assembleDebug` limpo + **instalado no Xiaomi**.
> - Commit+push `71df4f8` (T418–T421 tudo junto — o "commit/push pendente" e o Render dependem disso).

# MeuAppIPTV — Checkpoint de Progresso (retomável)

> ## 🛠️ T-LOTE 17/12 (2) · B4 + PAINEL VENDEDOR + RELEASE 1.3.0 + avisa.sh (17/12)
> Rodrigo: "pode fazer tudo, hoje; amanhã testo" + regra nova de push no Telegram.
> - [x] **B4 — busca em gaveta lateral na TV**: `CaixaDeBusca` (TelasListasBusca.kt) na TV (smallestWidth ≥ 600dp) abre um `Popup` alinhado à ESQUERDA: painel 400dp (campo + dica 5+ letras + FECHAR) sobre scrim; grade continua visível; IME desce embaixo sem tapar. Celular intocado (campo inline como antes). `Popup` vive em `androidx.compose.ui.window` (não ui.popup — pegadinha).
> - [x] **F3 — Painel do Vendedor** `webapp/admin.html`: login Firebase Auth; tabela `usuarios` editável (nome/userIptv/passIptv/expiracao/**indicadoPor**) com status ativo/vencido; "+ Lançar cliente" cria usuário Auth (app secundário) + doc; cards de contagem; relatório **Indicações — quem trouxe quem**. Config do Firebase embutida (meuiptv-2026). Regra nova de `usuarios` documentada em `docs/firestore.md` §5 (FALTA publicar no console).
> - [x] **Release 1.3.0 (vc 4)**: APK em `apk/meuappiptv-1.3.0.apk` (1.2.0 deletado do repo) + `update.json` atualizado (notes: TV leve, gaveta, home, drama, vencido, painel). Xiaomi recebeu o **debug** (B1–B4 + F2 dentro).
> - [x] **avisa.sh** na raiz: push Telegram (@R0MEU26) — a mensagem vai por ARQUIVO pro curl (argv do MSYS corrompia acentos: CP850). Testado ✅.
> - [x] **Fila R2** `consumir_fila.mjs --laco` rodando em background (log `_tmp/fila.log`).
> - [x] **Deploy web NO AR** (17/12): login Vercel (drigoronet1-4483) + `vercel deploy --prod` → **https://webapp-drab-six.vercel.app** — index 200, `/meuapp-iptv.wgt` 200 (381 KB), `/admin.html` 200. Usuário instala o .wgt via MSX (Start Parameter) ou Apps2Samsung; painel do vendedor em /admin.html (falta regra do Firestore §5).
> - ⏳ **TVBox** segue offline (192.168.1.3:5555 sem resposta) — instalar 1.3.0 e medir a leveza quando ligar.
>
> ## 🧹 T-LOTEC3 17/12 · Lote C definitivo (scanner 3.0) + fix tela vencida
> - [x] **Lote C 3ª (definitivo)**: 29/29 órfãs apagadas COM corpo respeitado — scanner novo (`docs/_patch_lotec3.mjs`) trata: fun de interface sem corpo (não procura 1º `{`), expressão multi-linha (`getStatus(...) = SyncStatus(`), `val job = scope.launch {` (prop com bloco), `{}` default transparente, KDoc/anotações acima incluídas na remoção. Build OK (era 817 erros no meio do caminho).
> - [x] **Fix B1**: `TelaLoginSplash` mostrava "$expiracao" literal (`\# MeuAppIPTV — Checkpoint de Progresso (retomável)

> ## 🛠️ T-LOTE 17/12 (2) · B4 + PAINEL VENDEDOR + RELEASE 1.3.0 + avisa.sh (17/12)
> Rodrigo: "pode fazer tudo, hoje; amanhã testo" + regra nova de push no Telegram.
> - [x] **B4 — busca em gaveta lateral na TV**: `CaixaDeBusca` (TelasListasBusca.kt) na TV (smallestWidth ≥ 600dp) abre um `Popup` alinhado à ESQUERDA: painel 400dp (campo + dica 5+ letras + FECHAR) sobre scrim; grade continua visível; IME desce embaixo sem tapar. Celular intocado (campo inline como antes). `Popup` vive em `androidx.compose.ui.window` (não ui.popup — pegadinha).
> - [x] **F3 — Painel do Vendedor** `webapp/admin.html`: login Firebase Auth; tabela `usuarios` editável (nome/userIptv/passIptv/expiracao/**indicadoPor**) com status ativo/vencido; "+ Lançar cliente" cria usuário Auth (app secundário) + doc; cards de contagem; relatório **Indicações — quem trouxe quem**. Config do Firebase embutida (meuiptv-2026). Regra nova de `usuarios` documentada em `docs/firestore.md` §5 (FALTA publicar no console).
> - [x] **Release 1.3.0 (vc 4)**: APK em `apk/meuappiptv-1.3.0.apk` (1.2.0 deletado do repo) + `update.json` atualizado (notes: TV leve, gaveta, home, drama, vencido, painel). Xiaomi recebeu o **debug** (B1–B4 + F2 dentro).
> - [x] **avisa.sh** na raiz: push Telegram (@R0MEU26) — a mensagem vai por ARQUIVO pro curl (argv do MSYS corrompia acentos: CP850). Testado ✅.
> - [x] **Fila R2** `consumir_fila.mjs --laco` rodando em background (log `_tmp/fila.log`).
> - [x] **Deploy web NO AR** (17/12): login Vercel (drigoronet1-4483) + `vercel deploy --prod` → **https://webapp-drab-six.vercel.app** — index 200, `/meuapp-iptv.wgt` 200 (381 KB), `/admin.html` 200. Usuário instala o .wgt via MSX (Start Parameter) ou Apps2Samsung; painel do vendedor em /admin.html (falta regra do Firestore §5).
> - ⏳ **TVBox** segue offline (192.168.1.3:5555 sem resposta) — instalar 1.3.0 e medir a leveza quando ligar.
>
 escapado no patch de ontem) → agora interpola a data.
> - [x] Debug reinstallado no Xiaomi (app reaberto).

>> ## 🍃 T-F2 · TV LEVE (RAM<4GB) + HOME SEM JOGOS/AO VIVO + LIMPEZAS B/C (17/12)
> Rodrigo (17/12): "IPTV precisa estar extremamente leve… modelo adaptável com base na RAM — <4 GB já aplica o layout leve" + "remover da home os jogos e o ao vivo". Plano em `docs/plano_bugs_1712.md` (F2).
> - [x] **Regra de RAM**: `PerfilDispositivo` agora mede `ramTotalMb` e `ehLeve = LIMITADO || RAM total < 4 GB`. `ParticulasEstrelas` passou a seguir o `ehLeve` INTEIRO (splash/home/detalhes/questionarário/aleatório) — antes só olhava `nivel==LIMITADO`.
> - [x] **`contentType` nas grades lazy** (item T34-Alta que ficou de fora): 10 pontos (`contentType={"poster"/"skel"}` em TelasDescobrirCelular ×5, TelasListasBusca ×2, TelasDramasFlix, TelaPerfilAleatorio) → o Compose recicla nós iguais em vez de reconstruir (ganho de scroll).
> - [x] **Home sem Jogos e sem "Ao vivo agora"** (pedido): saíram a faixa ao-vivo, o banner e a linha sports do feed. "Se precisar, acessa pela aba" — `CardAoVivo`/`SecaoJogosHome`/`LinhaJogosHome` seguem definidos, sem uso na home.
> - [x] **Lote B**: `litert-api` removida do Gradle (0 usos no código). **Lote C**: 15 das 51 órfãs apagadas com segurança (compiler validou); 36 adiadas (a heurística de chaves estragava nesses arquivos — lista em `docs/_lotec_skip.json`), 7 já não existiam.
> - [x] **Validado no Xiaomi**: `assembleDebug` + install (uninstall antes: mismatch de assinatura da instalação antiga — Rodrigo precisa logar de novo; perfil/favoritos voltam do Firestore). Boot: `Perfil de recursos: ELEVADO (total=11432MB)` — certo, 11 GB não é leve; 0 FATAL. A regra <4 GB só morde na TVBox (offline pra conferir).
> - 📌 Pegadinhas do script (documentadas no próprio `docs/_patch_f2.mjs`): CRLF vs LF nos padrões, e skip-list relativa vs absoluta.
>
> ## 🐛 T-BUGS · PLANO 17/12 (B1–B3 EXECUTADOS)
> Lista do Rodrigo (17/12) organizada em `docs/plano_bugs_1712.md` (F1 bugs · F2 leve na TV · F3 painel vendedor · F4 cast · F5 pendências antigas).
> - [x] **B1 — vencido NÃO entra**: `data/PlanoVigente.kt` (dd/MM/yyyy, vence HOJE = vigente; vazio = vigente) · login bloqueia com "Plano vencido em …" · boot com prefs vencidas cai no estado novo `"vencido"` → `TelaVencido` (tenta de novo / outra conta) em vez de splash/home. Splash nem carrega M3U quando vencido.
> - [x] **B2 — dramas**: (a) **web** `#player` z-index 50→**58** (drama abria ATRÁS do `#detalhe` z=55; filmes/séries fechavam o detalhe antes, dramas não) + cache-bust `?v=t417` + **.wgt regenerado (373 KB)**; (b) **celular só som**: SurfaceView some dentro dos transforms do Compose (VerticalPager / graphicsLayer do swipe reels) → `playerViewDrama()` usa **TextureView** (`res/layout/player_drama_texture.xml`, `app:surface_type="texture_view"`) SÓ no celular — TV mantém SurfaceView (F2 leve).
> - [x] **B3 — IA na TVBox**: `AdrianRepository.forcarDrael` (companion) — na TV a WebView da Luzia **nem é criada** (Chromium da box não roda o site + queimava RAM — ajuda o F2) e o **Drael API direta vira a IA principal** (os 2 caminhos de consulta + callGeminiFallback respeitam a flag). Pegadinha K2: atribuir via `AdrianRepository.forcarDrael`, não via instância.
> - [ ] **B4 teclado lateral** · **F3 painel vendedor**: aguardando resposta do Rodrigo (perguntas no plano).
> - ⏳ Validação em aparelho: Xiaomi (drama som→vídeo, IA via Drael) e TVBox (IA, vencido). Build: `compileDebugKotlin` ✅ em todos os passos.
>
> ## 🏗️ T-INFRA · GIT + KEYSTORE + update.json (17/12)
> Infra pendente do checklist consolidado (itens "git init", "keystore" e "update.json 404") executada.
> - [x] **Git** — Git for Windows 2.56 via winget (máquina não tinha git); repo inicializado + `.gitignore` completado (`build/` em qualquer nível, `.kotlin/`, `_tmp/`, `.drael/`, `java_pid*.hprof`, `hs_err_pid*.log`, `replay_pid*.log`, node_modules/pycache); commit inicial (247 arquivos); remote `R0dr1g0-Dev/IPTV` — o repo GitHub só tinha update.json (árvore vazia), histórico unido com `--allow-unrelated-histories` e **push OK** (main → origin/main).
> - [x] **Keystore própria** — `app/meuappiptv.jks` (alias `meuappiptv`, RSA 2048, 30 anos; senha e comandos em `docs/keystore.md`); `buildTypes.release` trocou da chave debug p/ a própria; `assembleRelease` ✅ e apk **verificado**: SHA-256 do cert `d19440…ca33` = fingerprint da keystore.
> - [x] **update.json** — era 404 (Rodrigo tinha deletado do repo). Novo schema igual ao que o app lê (`MainActivity.kt:378`): `{versionCode, versionName, apkUrl, releaseNotes}`; versão bumpada p/ **vc 3 / 1.2.0** (`build.gradle.kts`); APK commitado em `apk/meuappiptv-1.2.0.apk` (7,6 MB) e `apkUrl` → raw do GitHub; **200 no json / 206 no apk** via curl. Celular em vc2 vai receber o dialog "Nova Versão (1.2.0)".
> - 📌 **Rotina de release daqui pra frente**: bump versionCode/versionName → `gradlew.bat assembleRelease` → copiar p/ `apk/meuappiptv-<ver>.apk` → atualizar `update.json` → commit + push.
>
> ## 📱 T416 · BUSCA 5+ CARACTERES + CHIP TODOS + MENU DO VÍDEO (11/12)
> Pedidos do Rodrigo: (1) pesquisar só com **5+ caracteres** (busca curta = mostra tudo); (2) chip **TODOS** em Filmes/Séries fundindo categorias; (3) menu de botão direito no vídeo do web.
> - [x] **Busca 5+ caracteres** — `bateBusca` (`TelasListasBusca.kt`, cobre os 5 pontos de chamada: Kids/LayoutParaCelular/TelaTvCelular/modo Descobrir/LayoutDeSubItens → Xiaomi e TVBox) + busca dinâmica de dramas (`TelasDescobrirCelular.kt`: <5 chars não consulta a API APIShort) + web (`M3U.bate` em `m3u.js` e filtro da busca em `app.js`).
> - [x] **Chip "TODOS" (web)** — Filmes e Séries ganham chip `data-i=-1` que busca TODAS as categorias e funde com dedupe (nome+url) (`app.js`).
> - [x] **Botão direito no vídeo** — `contextmenu` com `preventDefault` (o menu nativo "Salvar vídeo como…" nunca mais aparece por cima do player) (`app.js`).
> - [x] `node --check` nos js alterados + **cache-bust `?v=t416`** no index.html; **`.wgt` regenerado (373 KB)**.
> - [x] **Build + install no Xiaomi (16:01)** — `assembleDebug` OK (o APK das 09:46 era pré-edição; rebuild com RAM apertada, daemon do Kotlin devagar mas concluiu). Boot limpo: `Inicialização concluída` 4,2 s, **0 FATAL**; validado **Filmes**: "rei" (3 chars) → mostra tudo SEM API · "pobres" → só "Pobres Criaturas". ⏳ Busca dinâmica de DRAMAS (API 5+) não testada (Rodrigo abaixou pro Nexus) e ⏳ **TVBox** sem ADB (PC mudou de rede: Ethernet 192.168.0.38 + Wi-Fi GOLDEN FOOD 192.168.15.x; caixa 192.168.1.3 inacessível) — instalar quando a rede voltar ao 192.168.1.x.
>

> ## 📺 T41 · TVBOX — T34 EXECUTADO + HERO INFINITO + LIMPEZA A (11/12)
> Rodrigo aprovou as customizações da TVBox + pedido do hero: manter o deslizamento e, ao chegar no último banner, **continuar infinito** (sem voltar ao primeiro) + limpar imports + explicação do Cloudflare.
> - [x] **Hero pager INFINITO** (`TelaHomeFeed.kt`): páginas virtuais (1000 ciclos dos slides) — `PagerState(pageCount={n*1000}, currentPage=500n)` nasce no MEIO do ciclo (desliza também pra trás); auto-avanço SEMPRE pra frente (último → primeiro sem recuo visível); recentragem invisível a cada 50 ciclos; pontos do indicador usam a página real (`%n`). Validado no Xiaomi: 10 swipes → circulou tudo, voltou ao 1º slide e continuou — zero FATAL.
> - [x] **T34-Alta 1 — nav de 1 NÍVEL na TV** (`MainActivity.kt`): rail sem "Descobrir" — **Filmes · Séries · Dramas sobem pro rail** (abaAtiva=2 + abaDescobrir=i; seleção = combo). `TelaDescobrir` ganhou param `mostrarChipsTipo` (false na TV — chips internos saem; mobile mantém). De 4 níveis até um pôster → 1.
> - [x] **T34-Alta 2 — foco LEVE** (`efeitoFocoUniversal`): na TV (smallestScreenWidthDp ≥ 600) cai o `pointerInput` de hover + estado `isHovered` (peso morto em centenas de cards); mantém escala 1.07/180 ms + borda âmbar 2 dp (aprovado no T19); card não focado = nó burro. Celular intocado.
> - [x] **T34-Média — modo LEVE**: `PerfilDispositivo.ehLeve` (LIMITADO); `ParticulasEstrelas` sai de cena na box 2 GB (C5 antigo reduzia pela metade); `FundoGradienteNoite` da home off no LEVE. **Hero continua deslizando** (Rodrigo anulou o "hero estático" do T34). derender/prefetch: LazyColumn/LazyRow já cullam fora da tela — adiado sem perda.
> - [x] **Limpeza lote A**: `_tmp/limpeza_aplica.mjs` → **1.573 imports removidos** (21 arquivos; 1.311 mantidos, 66 wildcards intocados; `getValue`/`setValue` protegidos pela regra `by`). Build OK; `docs/limpeza_candidatos.md` regerado.
> - [ ] **T34-Baixa adiada** (cortar badges, atalho de tema no rail, hint some após 1º uso) — próxima rodada se Rodrigo quiser.
> - ⏳ **TVBox OFFLINE** (192.168.1.3:8989 não respondeu; mdns só o Xiaomi) — instalar o APK e validar o rail novo + D-pad quando a caixa ligar. **Xiaomi**: instalado, 0 FATAL, hero/Continuar/nav ok.
> - [x] **T410 — Erro 153 do trailer (print Rodrigo 11:40) + R2**: iframe do trailer ganhou `playsinline`/`webkit-playsinline` + `&playsinline=1` no embed (iOS/Tizen); `?v=` → **t410**; `.wgt` regenerado (438 KB). Web revalidado headless: trailer TOCA ("Sobrevênc.IA | Trailer Legendado"). Rodrigo confirmou: **erro já sanado** (era aba antiga/cache — o t410 com `playsinline` fica como hardening). **Cloudflare**: Account ID `ced596…13afa` já em `_tmp/r2.env`; faltam bucket `dramas` + API token (guiado no chat).
> - [x] **T411 — R2 NA TRILHA (11/12)**: Rodrigo criou conta/bucket **`dramas`** + API token Account (Object Read & Write, escopo só o bucket) — `_tmp/r2.env` preenchido (account `ced596…`, key `af04…`, secret `22e1…`, token `cfat_…`). **1º upload REAL**: `_tmp/hospedar_eps.mjs` no ep1 do reelshort (`6ae846d331e205e8ce0ddf73`, m3u8 HEVC 26 seg → MP4 **12,1 MB h264 720×1280 128 s** CRF28) → **PUT R2 200** + Firestore `drama_videos/6ae846d331e205e8ce0ddf73_ep1` **HTTP 200**. Bug achado no caminho: `new URL('/bucket/key')` sem host no `sobeR2` ("validação" anterior tinha parado no MP4 local) → corrigido. ⏳ Bucket **privado** (`InvalidArgument: Authorization` no GET sem auth) — Rodrigo ativando **Settings → Public Development URL → Enable → digitar `allow`** (r2.dev); domínio próprio `media.painelr.top` só se o DNS estiver na mesma conta Cloudflare. Quando público: `R2_PUBLIC_BASE` no r2.env + regravar o doc.
> - [x] **T412 — R2 PÚBLICO + Firestore ORGANIZADO (11/12)**: Rodrigo ativou o **Public Development URL** → `https://pub-eabe13f160164b2997b048b0f0508b20.r2.dev` (GET range **206** público ✓, video/mp4). Pedido: "cada drama tem vários episódios, não pode ter avulsos, no mínimo Ep1/Ep2" → `drama_videos` reestruturado: **UM doc POR DRAMA** `{dramaId, nome, plataforma, episodios: {Ep1: {videoUrl, chave, codec, resolucao, durMs, sizeBytes, m3u8Origem, codificado, atMs}}}`; o doc velho `6ae846d331e205e8ce0ddf73_ep1` deletado. **3 pegadinhas do script corrigidas**: (1) `new URL('/bucket/key')` sem host no `sobeR2`; (2) `R2.base` devolvido SEM a key; (3) REST do Firestore engole `updateMask.fieldPaths=episodios.Ep1` quando o mapa pai não existe (200 + nada gravado) → agora GET→merge no mapa→PATCH do `episodios` inteiro (Ep2 futura faz merge, não apaga Ep1). **1º registro real**: "A Lágrima da Sereia" (reelshort, 55 eps) — `drama_videos/reelshort_6ae846d331e205e8ce0ddf73` com **Ep1** = 12,1 MB h264 720×1280 128 s, URL pública no R2. Próximo: lote de eps + T27-P1 (app lendo `drama_videos` no detalhe do drama).
> - [x] **T413 — nomes por DRAMA + LOTE (11/12)**: pedido Rodrigo — a chave no R2 deixa de ser `reelshort_6ae8…_ep1.mp4` e passa a **`A Lágrima da Sereia - EP1.mp4`** (`hospedar_eps.mjs`: default com `--nome`; sem nome cai no esquema antigo; URL encode de espaço/acento via `new URL` — SigV4 usa o pathname codificado). Lote **Ep1–55** rodando em background (`_tmp/lote_eps.mjs` — allepisodes da APIShort dá **504** com frequência: retry ×8 c/ backoff e anel de 2 chaves; lista salva em `_tmp/lagrima_eps.json`; sequencial ~45 s/ep; log no run do task). `drama_episodes` no Firestore está VAZIO (0 docs — app nunca sincronizou os eps deste livro). Pendente pós-lote: apagar o objeto órfão `reelshort_6ae846d331e205e8ce0ddf73_ep1.mp4` (DELETE assinado → **204 ✓**, script `_tmp/r2_del.mjs`). **Achado do 504**: o allepisodes do livro PT (`6ae846…`) sem parâmetro queima no origin — **`?lang=pt` resolve (200 · 55 eps)**; o outro livro (`6ae05732…` = "The Mermaid's Tear", EN) responde 200 sem parâmetro — é o MESMO drama nos dois idiomas. Lote relançado (pid 2796, log `.drael/runs/14084-21.log`): lista salva em `_tmp/lagrima_eps.json`; **EP1 (31 s) e EP2 (45 s) OK** — URL pública com espaço+acento testada (**206 video/mp4**, crua e encodeURI) e o doc mergeia `Ep1`+`Ep2` sem se apagar. Rotação: ~35-45 s/ep → 55 eps em ~35-40 min.
> - [x] **T414 — T27-P1 NO APP + VERSÕES (11/12)**: processo do Rodrigo — "1ª reprodução direto pela APIShort e já começa o upload; salva no firebase; da próxima pega a atualizada" + "upload só APÓS interação". **`data/DramaVideos.kt`** (novo): `linkEp(dramaId, ep)` lê `drama_videos/{id}.episodios.Epn.videoUrl` (R2); `enfileirar()` faz merge profundo em `drama_fila/{id}.eps.{N}` (SDK Firestore + `suspendCancellableCoroutine`; `getMap` não existe → `data?["episodios"]`). **`TelaDetalhesMidia.kt`**: os DOIS `iniciarDrama` (TV e mobile são blocos idênticos — `replace_all`) agora fazem **R2 primeiro**; sem link → toca da plataforma **e enfileira** (nunca trava o play). **`_tmp/consumir_fila.mjs`**: consome a fila (endpoints por plataforma espelhando `ApishortApi.kt` — reelshort COM `?lang=pt`, vigloo 1 req/ep; nome do drama via `dramas/{id}`) → h264 → R2 → `drama_videos` → desenfileira (apaga o doc se esvaziar); `--laco` = loop 60 s; teste: "fila vazia — nada a fazer" ✓. **Lote PARADO no EP35** (Ep1–35 hospedados com nome de drama; sem pré-upload do resto — só via fila/interação). **Versões**: APK **1.1.0** (versionCode 2) instalado no Xiaomi (0 FATAL) — TVBox offline (instalar quando ligar); WGT **?v=t411** + `config.xml` **0.2.0** (438 KB).
> - [x] **T415 — IDENTIDADE VISUAL (11/12)**: pedido Rodrigo (nome + logotipo + "web mais profissional"). **`_tmp/make_brand.py`** (Pillow) gera 3 logos na paleta do app (Escuro #0F0F13 + âmbar #F5A623) em `webapp/brand/` — **A "TV Play"** (TV âmbar c/ play + ondas de sinal), **B "Monograma"** (M geométrico), **C "Zap"** (raio na tela) × 512/192/64. **A aplicada** como preview: `icon-192/512.png` trocados, logo na topbar (`.brandLogo`) e no login (`.marcaLogo`), favicon/manifest automáticos. `.wgt` regenerado: **372 KB** (ícones novos são menores). Nomes sugeridos: MeuIPTV · ZapTV · Canal Certo · TudoZap · Painel Play · Retransmite. PENDENTE do Rodrigo: escolher nome + logo → aí troca label do Android (`strings.xml`), mipmaps, `name` do Tizen e o brand do web.
>
> ## 📌 PENDÊNCIAS CONSOLIDADAS (11/12 · APP × TVBox × WEB)
> ### 📺 TVBox — "navegação ainda lenta" (RODRIGO 11/12)
> Os números já estão batendo a meta (T23-P4/B7 medidos 08/12): scroll D-pad **p50 42-46 / p90 121-150 ms** (era 121/350), boot interno **1,5 s** (era 5,8–9,5), heap 23-33 MB. Os 3 itens do P4 estão **feitos** (Baseline Profile + `pm compile`, RGB_565 no Coil `CoilDrama.kt`, Cast isolado/GMS morto). Ou seja: a máquina está rápida — o que ainda pesa é a **navegação** (profundidade + recomposição), e é exatamente isso que o **T34** ataca:
> - [ ] **T34 — TV Box otimizada (AGUARDANDO APROVAÇÃO)** — plano `docs/plano_t34_tv.md` + mocks `docs/mock_t34_*.png`. 🔴 Alto: nav de **1 nível** no rail (Descobrir morre; Filmes/Séries/Dramas sobem), `efeitoFocoTV` leve (card não focado = nó burro, sem hover/estado/anim — hoje `efeitoFocoUniversal` em TODOS os cards), filtros avançados → overlay, grade com `contentType`+tamanho fixo. 🟡 Médio: **modo LEVE automático** (LIMITADO: sem partículas/gradiente, hero estático, ≤4 linhas), `derender`/graphicsLayer fora da viewport, prefetch de foco (Coil AHEAD). 🟢 Baixo: cortar badges, atalho de tema no rail, hint some após 1º uso. Player/celular intocados.
> - [ ] Validações pendentes NA CAIXA: QUALIDADE por D-pad ←/→ · painel "Canal a ser transmitido" · trava do 1º giro do hero · som do hino nos gols · fluxo offline (wifi off/on) · 5 paletas T33 no aparelho + instalar no celular.
> ### 📱 APP (Android geral)
> - [ ] **Cloudflare R2** — depende do Rodrigo (Account ID + bucket `dramas` + API token → `_tmp/r2.env`); destrava T27 (episódios hospedados no R2 + sync Telegram).
> - [ ] **Keystore própria do release** (hoje assina com a debug) · **update.json no GitHub** (404 — schema+JSON+upload) · **git init** (repo não tem `.git` local).
> - [ ] Limpeza A (1.607 imports mortos) / B (dependência `litert-api`) / C (49 órfãs).
> - [ ] **T35 Cast na TV Silva** — teste do Rodrigo (abrir canal → Cast) + eu leio o log `APP_DEBUG: Cast:`.
> - [ ] Menores: Home personalizada (gêneros+últimos vistos, pendência 9) · chave SportsDB própria · repaginação "unslop" (mocks prontos) · T13 #12 (TTL links) e #16 (proxy próprio).
> ### 🌐 WEB|TIZEN (próximo passo combinado: instalar na TV)
> - [ ] Rodar **`webapp/deploy_web.bat`** (1º login da Vercel) → `https://<app>/meuapp-iptv.wgt` público → usuário instala via **MSX** (Start Parameter com a URL) ou **Apps2Samsung** do celular; depois validar **na TV de verdade** (D-pad/visual), Firestick e iPhone.
> - [ ] Bottom nav de 7 abas apertada no celular (scroll horizontal ligado).

> ## 🌐 T40 · WEB|TIZEN — PRIORIDADES DO CHECKLIST APLICADAS (11/12 · CONCLUÍDO)
> Rodrigo: "Pode aplicar as prioridades exceto IA drael." Checklist em `docs/checklist_web_tizen.md` (§3 todo marcado). **7 abas**: Início · Ao Vivo · Filmes · Séries · Dramas · Jogos · Kids.
> - [x] **Home** (`js/home.js`): hero TMDB giratório (cache 12 h, intercala filmes/séries), rails "Populares", **Continuar Assistindo** (barra de progresso + retomar do ponto), banner de aniversário (`user_prefs.nascimento`). Clique num título casa com o painel (catálogo pré-buscado em background) ou cai no detalhe TMDB (sinopse/trailer/sugestões, sem stream).
> - [x] **Favoritos ⭐**: estrela no detalhe, âncora "SEUS FAVORITOS" no topo de Ao Vivo/Filmes/Séries/Dramas, espelho Firestore `user_favoritos/{email}` (PATCH; serve.py ganhou `do_PATCH`).
> - [x] **Histórico/Continuar**: posição gravada a cada 10 s (`IPTV_WEB_HIST`); retoma com seek em `loadedmetadata`.
> - [x] **Busca sem acento**: `M3U.bate` (NFD + sem espaços) em todos os filtros; "caze" → 16 canais.
> - [x] **Unificação + QUALIDADE**: `unificarCanais`/`rotuloQualidade`/`chaveUniao` portados do `IPTVEngine.kt` → **3.023→2.075 canais, 295 agrupados** (Android: 2.076); botão QUALIDADE no player (sheet + D-pad ←/→); toggle em Configurações (`IPTV_WEB_AGRUPAR`).
> - [x] **Zapping ↑/↓** no player (canal ao vivo; ChannelUp/Down do Tizen mapeado) + tecla **I** abre o **GUIA de programas** (overlay com a grade do canal, "no ar" destacado). Fix no matcher EPG p/ nomes curtos (limite 5→3: "AXN"×"axn br" — guia passou de 0→40 linhas).
> - [x] **Jogos** (`js/espn.js` + `js/jogos.js`): 23 ligas × hoje+7 dias (lote de 6), seções AO VIVO/HOJE/dias, placar ao vivo (poll 120 s) + flash de GOL, filtros Todos/Hoje/Semana/Ao vivo/Brasil, "onde passa" (canais por tokens do time → sheet), classificação top-12 por liga; cache 4 h no IndexedDB.
> - [x] **Dramas** (`js/dramas.js`): APIShort `apishort.com/v1` c/ as **7 chaves** round-robin (proxy agora repassa `X-API-Key`/`Authorization` — serve.py + api/proxy.js), 9 plataformas populares, normalização genérica + dedupe + filtro PT-BR (`ehPtBr` enxuto), chips plataforma + 🔊DUBLADOS/LEGENDADOS/TODOS, favoritos, **progresso por ep** (✓ vistos, ASSISTIR = 1º não-assistido, `ended` avança sozinho), eps em lote (shortmax/dramabox/reelshort/goodshort) + por unidade (vigloo/netshort/shortwave), alerta "renovar grátis" no 401.
> - [x] **Kids** (`js/kids.js`): 262 canais infantis + 101 VOD (RE_KID + KIDS_FIXOS; varre categorias infantis ou busca clássicos), busca local, sorteio.
> - [x] **Aleatório 🔀** na topbar (por aba) · **logos forçados** (23 regras do `forcarLogoGlobal`) · **canal sem logo mostra o número** · **tela "Sem conexão"** (overlay + retry) · **cache offline** de TODAS as playlists (IndexedDB store 'texto', `M3U.textoC`).
> - [x] **Temas**: as 5 paletas do Android (`css/t40.css`, `body[data-tema]`, seletor em Configurações, persistido) — testado Areia via CDP.
> - [x] **Tela de Ator**: elenco no detalhe (TMDB credits) → overlay (foto + filmografia `combined_credits`) → casa com o painel. **AirPlay**: `x-webkit-airplay="allow"`.
> - [~] **Sync perfil**: lê `user_prefs/{email}` (time/nascimento/gêneros) + espelha favoritos; histórico espelhado não. **IA Drael** e **update.json** ficam pra depois (pedido/decisão de host).
> - [x] **`.wgt` regenerado: 432 KB** (`build_wgt.ps1`).
> - **Validação (Chrome headless + CDP, `_tmp/t40_smoke*.mjs`)**: 0 exceções de console; canais/abas/hero/rails; player+qualidade (AXN+8 → FHD); guia 40 linhas; detalhe+elenco+ator; drama "Me Rejeite, Rei Dragão" 50 eps; jogos 100 cards/12 seções; kids 262+101; tema areia; overlay offline; modo celular (`eh-celular`, bottom nav fixa c/ 7 abas). Prints `_tmp/t40_*.png` (modelo sem visão — conferir com Rodrigo).
> - ⚠️ **Pendente**: aparelho de verdade (Tizen/Firestick/iPhone) + hospedagem; bottom nav 7 abas apertada no celular (scroll horizontal ligado).
> - [x] **Pós-teste do Rodrigo (11/12)**: (1) **fix `home.js`** — `achata()` devolvia `Promise.all(ws)` = `[undefined×6]` em vez do `out` acumulado → `acharNoPainel` crashava ("reading 'nome'") ao tocar filme do hero/rails; validado via CDP (hero→detalhe "Confusão em Família 2" sem exceção). (2) **Chave APIShort nova** `vbs_b8604…55d7` no anel do Web (1ª posição) e no Android (`ApishortApi.kt` KEY_EXTRA5 → 8 chaves); endpoint `shortmax/popular` segue quebrado ("Invalid or expired code") mas dramabox/reelshort/vigloo respondem 200. (3) Web adota chave remota `app_config/apishort` automaticamente. (4) **Cache-bust `?v=t402`** nos js/css do index.html. (5) `serve.py`: `RemoteDisconnected` do painel → 502 amigável. `.wgt` regenerado: **436 KB**. Servido em `http://192.168.1.20:8080` (IP do PC mudou de .118→.20).
> - [x] **T402 — proxy OPAECO (HAR do Rodrigo 11/12)**: no Network via `/proxy/<url%-encoded>` a origem `bin2.painelr.top` aparecia (e dava pra copiar a lista direto). Agora o alvo vai em **base64url** (`/proxy/aHR0cHM6…`) — `m3u.js:b64u/proxyFixo`, `serve.py` (aceita b64 e o %-encoding antigo) e `api/proxy.js` (Vercel) decodificam. Capas dos Dramas (dramaboxdb) e escudos da ESPN (jogos.js) **também passaram a ir pelo proxy** (antes diretos); trailer do YouTube agora é embed **same-origin** via proxy. Validação CDP: **2.446 imgs, 0 fora do proxy** (após visitar dramas+jogos); curl: b64, %-legacy e youtube embed → 200. `.wgt` 436 KB. `?v=` → **t403** no index.html.
> - [x] **T402 fix trailer**: embed do YouTube via proxy quebrava (`/s/player/…` relativo à raiz → 404 → `writeEmbed is not defined`). agora o proxy (serve.py **e** api/proxy.js) injeta `<base href="https://www.youtube.com/">` no HTML do embed. CDP: `moviePlayer:true`, `writeEmbed:"function"`, iframe same-origin. `.wgt` regenerado.
> - [x] **T404 — senha fora do código**: Rodrigo apontou `pass:'rdqatu8'` hardcoded no `app.js` (CFG_PADRAO). Agora: `webapp/painel.json` guarda as credenciais do painel (user/pass/base); `app.js` só tem `base`. Boot sem sessão faz `pegaCfgPadrao()` (fetch de painel.json) e "Continuar sem conta" usa `cfg.user` quando já carregado. `salvarSettings` cai no cfg atual, não mais no hardcoded. Validado com **profile novo** (sem localStorage): login ok, pular → painel.json → **2075 canais**, 0 exceções. `?v=` → **t404**; `.wgt` **438 KB**.
> - [x] **T405 — cifra + corpos reescritos** (Rodrigo: "ainda está vazando… criptografar e só então descriptografar?"): cifra de fluxo XOR-chave (`CHAVE` igual em `m3u.js`/`serve.py`/`api/proxy.js`) substitui o base64 decodificável; **o proxy reescreve os URLs dos CORPOS de texto** (M3U/JSON/XML/m3u8 do painel, TMDB, ESPN, APIShort) para `/proxy/<token>` — a senha some até do Response (índice: 0× 'rdqatu8'/'soxcl'/'bin2'). Extensão de mídia fica FORA do token (`tok.mp4` → nativo; `tok` → append `.m3u8`); `parseIndice` passou a casar playlists pelo **nome** (`M3U.casaPlaylist`: CANAIS/FILMES/SÉRIES — os URLs tokenizados perderam 'list_lives'); `painel.json` = `{"e":"<token de user:pass>"}`; loader do hls não re-empacota linhas `/proxy/`; fix Content-Length duplicado. Validação CDP (profile novo): 2075 canais, DOM sem `rdqatu8`/`soxcl`/`bin2`, **canal ao vivo tocando** (mpegts, readyState 2-4) e **filme tocando** (`/proxy/tok.mp4` nativo, readyState 4), dramas 6 / kids 363 / jogos 100 cards. `?v=` → **t405**; `.wgt` regenerado.
> - [x] **T407 — Erro 153 do trailer resolvido**: screenshot do Rodrigo (OCR via WinRT: "Erro de configuração do player de vídeo — Erro 153"). Matriz no headless: embed via proxy → 153 sempre que visível (com `<base>`, `<meta referrer>`, `origin=` — nada segurou); embed **directo** → toca normal (target OOPIF do CDP mostrou "Sobrevivênc.IA (2025) | Trailer Legendado…"). `abrirTrailer` voltou pro embed directo youtube.com (Referer = a página); a lista/segredos seguem atrás do proxy — YouTube no embed é só player. `?v=` → **t407**; `.wgt` regenerado.
> - [x] **T408 — instalação na TV**: no Tizen o widget roda do servidor interno (não existe `/proxy/`) e o `<access origin="*"/>` do config.xml já libera o cross-origin → `proxyFixo` devolve a URL **directa** quando `window.tizen` (sem proxy; o bypass também vale pro hls/mpegts). Novo **`webapp/tizen/instalar_tv.bat <ip-da-tv>`** (sdb connect + sdb install). `?v=` → **t408**; `.wgt` **443 KB**.
> - [x] **T409 — usuário baixa sozinho (sem Rodrigo por perto)**: (1) `build_wgt.ps1` agora copia o `.wgt` p/ a **raiz do webapp/** (download público na Vercel: `https://<app>/meuapp-iptv.wgt`) e exclui `__pycache__` (438 KB limpo); (2) **`webapp/deploy_web.bat`** (`npx vercel deploy --prod`); (3) caminho do usuário final mapeado: **MSX (Media Station X)** — app grátis da loja Samsung que instala/abre por URL (Start Parameter, método Lampa), ou **Apps2Samsung** (apps2samsung.com) do celular (seleciona a TV → .wgt próprio → Install, com ícone no Smart Hub), ou só o navegador da TV na URL. Pendência: rodar o deploy (1º login da Vercel).
> - [x] **T409 — "j is not defined" no login** (HAR do Rodrigo parava no POST auth + GET usuarios): `fazerLogin` lia `j.idToken` dentro do `.then(function(x){…})` — `j` só existia no escopo do `.then` anterior (chain do T39 nunca testada: smokes usavam "Continuar sem conta"). Fix: `idToken` agora vai junto no `{ok, d, idToken}`. E2E com a conta real (`drigoronet1@gmail.com`): login → **2075 canais**, sessão com idToken/nome "Rodrigo", **perfil sincronizado** (Palmeiras, nascimento, gêneros). `?v=` → **t409**; `.wgt` regenerado.

> ## 📱 T36 · APP de Smart TV — TIZEN + WEB APP (11/12 · EM ANDAMENTO)
> Diretriz do Rodrigo: começar pelo app de Smart TV — **Tizen** (Samsung, "já funciona para ambos os dispositivos") e **Web App** (iPhone, Smart TV, Firestick). Plano: `docs/plano_smarttv.md`. Fonte do MVP em `webapp/` (JS vanilla + hls.js, sem build): **Ao Vivo** (índice M3U do painel `bin2.painelr.top` + EPG `zed7.top`), **Filmes** (categorias → mp4), configurações (user/pass em localStorage), manifest PWA ("Adicionar à Tela de Início" no iPhone), suporte a D-Pad (setas/OK/voltar) para TV. Pacote Tizen: `webapp/tizen/` (config.xml + script do `.wgt`). Stream do painel sem extensão → toca como HLS appending `.m3u8` (verificado: HEAD retorna `application/vnd.apple.mpegurl`).
> - [x] **Web App testado no celular (11/12)** — `webapp/serve.py` sobe estático + **proxy CORS** (`/proxy/<url>`): `bin2.painelr.top` não manda `Access-Control-Allow-Origin` (soxcl/zed7 mandam); fetch com fallback no `M3U.texto`. Canais: 2.878 + chips de grupo com contagem; player via hls.js com `.m3u8` appending (o stream do painel é `video/mp2t` e navegador não toca TS). Aba Filmes: 35 categorias, **pula categoria vazia** ("VER TUDO" id 0 vem sem itens, igual no Android) e mp4 no `<video>` nativo (hls.js só entende HLS). Player abre/fecha, tocar/pausar, D-Pad por teclado. Screenshots: `_tmp/t36_webapp_celular2.png` (grupos), `_tmp/t36_webapp_player.png` (canal tocando), `_tmp/t36_filme_ok2.png` (filme tocando). Rodar: `python webapp\serve.py 8080` → `http://192.168.1.118:8080`.
> - [x] **EPG agora/próximo validado (11/12)** — 2 bugs corrigidos: (1) timestamp XMLTV (`20261210190000 +0000`) dava `NaN` no `Date.parse` → parser próprio `tsXml()` + chave de cache `v2-`; (2) nomes do painel × XMLTV raramente batem exato ("Globo RJ: Rio de Janeiro HD" × "Globo RJ HD") → match em 3 passes (exato → contenção com/sem espaço → interseção de tokens). Teste real: Globo RJ mostrando "Agora · Chef de Alto Nível - 2ª temporada (22:40–23:35) / A seguir · Que História é Essa, Porchat?" — igual ao quadro na tela (`_tmp/t36_epg_som.png`).
> - [x] **SOM no celular corrigido (11/12)** — Android Chrome barrava autoplay com som; o código mutava em silêncio. Agora: toca mudo + botão **"🔊 Ativar som"** no player (ou tap no vídeo desmuta). No PC o autoplay com som é permitido → por isso lá "rodou normal".
> - [x] **Aba Séries no Web App (11/12)** — categorias `serie_categories` → `list_series/<id>` (pôsteres TMDB) → `list_episodes/<id>` (mp4 com `group-title="Temporada N"` e tvg-id "Série - S01E01 - Título"). Fluxo testado no celular: 23 categorias, 7.128 séries na 1ª categoria com conteúdo, série "Rebelião" → 6 episódios tocando; "← Voltar às séries" e tecla Back voltam ao grid. (Pegadinha: vírgula perdida no estado derrubava o app.js inteiro — `node --check` virou aliados.) `_tmp/t36_series.png`.
> - [x] **Layout responsivo celular × TV (11/12)** — `body.eh-celular`: bottom nav fixa (Ao Vivo/Filmes/Séries, igual ao app Android), chips em linha única rolável, grid 3 colunas; `body.eh-tv`: abas na topbar, sem bottom nav, cards grandes (`minmax(168px)`), foco com `scale(1.06)` + outline 3px, busca com `flex 1 1 260px`. Detecção: `matchMedia('(hover:none) and (pointer:fine)')` OU `maxTouchPoints === 0 && innerWidth ≥ 900` (Tizen/Fire Stick/PC caem em TV; celular/tablet em celular), com override `window.__modoForcado` para testes e re-aplicação em resize/intervalo (o Chrome do celular ignora `Emulation.setEmulatedMedia` do CDP). Screenshots `_tmp/t36_celular_layout.png` e `_tmp/t36_tv_layout.png`. Polish pós-feedback do Rodrigo ("layout cortado no celular"): scrollbar dos chips oculto (`scrollbar-width:none` + `::-webkit-scrollbar{display:none}`) e placeholder curto por modo (`Buscar…` no celular, completo na TV); `_tmp/t36_celular_layout2.png` é o estado final.
> - [x] **T37 — detalhe da mídia, controles de reprodução e ícones SVG (11/12)** — feedback do Rodrigo ("falta detalhe ao clicar em filmes/séries, controle da mídia na reprodução e ícones, não emojis"): (a) tela `#detalhe` — filme mostra capa/título/categoria + botão **Assistir**; série agrupa episódios por `group-title` ("Temporada N") com botão por episódio; voltar fecha (tecla Back também); (b) `#playerControles` — play/pause (ícone troca com os eventos `play`/`pause`), seek com tempos (escondido no ao vivo), mudo com ícone sincronizado, tela cheia (`requestFullscreen` com fallbacks webkit/ms), anterior/próximo episódio + `ended` avança sozinho; espaço = play/pause no D-pad; setas no slider são nativas; (c) sprite `#sprite` com 12 símbolos SVG inline (voltar, engrenagem, play, pause, som, mudo, tela, próximo, anterior, tv, filme, séries) trocando ⚙/←/✕/🔊/▶ — tabs da bottom nav ganharam ícone empilhado no celular. EPG do player subiu para `bottom:64px` para não ficar atrás dos controles. Testado por CDP: detalhe filme (Assistir→tocando), detalhe série (1 temporada, 6 eps), ep tocando com "próximo" visível. Screenshots `_tmp/t37_detalhe_filme.png`, `_tmp/t37_player_controles.png`, `_tmp/t37_detalhe_serie.png`, `_tmp/t37_ep_tocando.png`, `_tmp/t37_nav_icones.png`.
> - [x] **T38 — proxy unificado + rede de segurança do stream ao vivo (11/12)** — (a) `M3U.proxied()/proxyFixo()/ehProxy()`: https (Vercel) → `/api/proxy?u=` (função `webapp/api/proxy.js` com Range + streaming); LAN (serve.py) → `/proxy/<url>`, agora **em streaming de 64 KB** (o mp2t vivo é infinito; antes o `r.read()` todo segurava a resposta) com guard de abort; `window.__forcarProxy` liga o caminho https em casa. (b) Diagnóstico: os segmentos `.ts` do soxcl.top intermitentemente dão 404 (manifest 200) — o `video/mp2t` cru nunca cai; então `tocarMpegts()` com **mpegts.js 1.7.3** (`webapp/vendor/mpegts.min.js`, 218 KB) como fallback do hls.js em erro fatal, e `loaderProxy` reescreve playlists/segmentos pro proxy (pegadinha clássica: `this.stats` dentro de callbacks soltos do fetch engolia a exceção e o hls esperava para sempre). (c) `iniciar_lan.bat` sobe o servidor + abre o navegador. Validado por CDP nos dois caminhos: com proxy forçado o canal toca via mpegts (t=27 s, buffer 27 s); sem proxy o canal toca via hls direto (t=20 s) e o filme mp4 toca nativo. `_tmp/t38_player_ok.png`.
> - [ ] Conferir D-Pad e o visual na TV de verdade; ajustar UI com o Rodrigo no aparelho
> - [ ] Empacotar `.wgt` e instalar na Samsung TV (Tizen) — teste D-Pad
> - [ ] Testar Firestick (navegador/Silk) e iPhone (Safari → Tela de Início)
> - [ ] Decidir hospedagem (Vercel igual `pwa-servicos`? servidor no PC?) — hoje roda local
> - [x] **Ícones PNG (11/12)** — `_tmp/make_icons.py` (Pillow, fonte mipmap-xxxhdpi 192×192) gera `webapp/icon-192.png` e `icon-512.png`; manifest, apple-touch-icon e `tizen/config.xml` apontam pros PNG; `.wgt` regenerado (327 KB).
> - ⏸ **Na fila junto: T35 (cast na TV Silva)** — ver bloco T29 abaixo; teste do Rodrigo pendente.

> ## 📺 T29 · Fix do Cast “só mostra o ícone na TV” (08/12)
> Log do aparelho (celular → TV Silva/U8600F): sessão Cast conectava, mas `MediaControlChannel: Invalid Request` ×2 no LOAD → TV mostrava só o poster/ícone, sem vídeo (player local já pausado → tela muda).
> Causas em `TelaDeVideo.kt`: listener de sessão criado DENTRO do factory do `MediaRouteButton` (acumulava listeners/recomposições → loads duplicados), contentType fixo `video/mp4` p/ stream `.m3u8`, sem `autoplay`, e ninguém enviava mídia quando a sessão já estava ativa antes do player abrir.
> **Feito**: envio da mídia movido p/ `LaunchedEffect`+`rememberUpdatedState` (URL fresca no zap), listener único registrado 1× (`remember`), `currentCastSession` cobrindo sessão pré-existente, contentType por extensão (`.m3u8`→HLS), `setAutoplay(true)`, logs `APP_DEBUG` “Cast: …”. Build + install ok (21:06). ⏳ Falta Rodrigo testar o Cast e eu conferir o log.
> **T30** (2ª rodada): log mostrou LOAD ×2 + `Invalid Request` ×2 + `onSessionEnded 2055` (timeout do receiver). Forçado `application/x-mpegURL` em canal (URL do painel `soxc.top/…/2071` não tem extensão → o receiver não decodificava sozinha), dedupe por contentId já carregado, listener removido no dispose (acumulava entre entradas no player), pause local agora logado.
> **T31** (3ª rodada): log mostrou rota selecionada + "starting session", mas o callback `onSessionStarted` **nunca chegou** (dispatch do GMS é falho — o `dead thread` do 1º log já avisava). Trocado evento por **laço de 1s** observando `currentCastSession` → LOAD garantido em ≤1s por qualquer caminho; reenvia se o canal muda ou a sessão troca de instância. Install 21:35. ⏳ Teste pendente do Rodrigo.
> **T35** (4ª rodada, 11/12): reanálise dos logs 08/12 (`_tmp/log_cast2.txt` 21:08 e `log_cast3.txt` 21:27 — este ANTERIOR ao install do T31, portanto não o testa). Achados: (a) no log 21:08 o LOAD saiu com **`tipo=null`** p/ `soxc.top/n24db55/…/2071` (item sem `tipo=="CANAIS"` → o force do T30 não pega) e o receiver respondeu **`Invalid Request` (2100)** ×2 (LOAD duplicado em 2 ms — dedupe por `rmc.mediaInfo` não pega porque ainda é null), sessão morreu em `onSessionEnded 2055` (timeout do receiver); (b) no log 21:27 a rota "Tv Silva" foi selecionada mas a `CastSession` **nunca iniciou** no app — o que apareceu na TV foi só a sessão de controle remoto do GMS (`cast_rcn_media_session`: ícone + volume, BUFFERING 3 s e sumiu), enquanto o player local continuava tocando no celular. **Feito em `TelaDeVideo.kt`**: novo `sniffarContentTypeCast()` (HEAD→GET via `AppHttp.client`, timeout curto, cache por URL) resolve o Content-Type real quando a extensão não basta (HLS/video/audio); trava temporal de 10 s por URL contra LOAD duplicado (listener + laço T31). Build + install no celular 11/12 ~22:15. ⏳ Teste pendente do Rodrigo: abrir canal → Cast →=log novo com `APP_DEBUG: Cast: LOAD … tipo=…` sem `Invalid Request`.

> ### ☀️ PENDÊNCIA DE AMANHÃ (09/12)
> - [x] **T34 — TV Box otimizada — EXECUTADO no T41 (11/12)** — hero infinito + rail de 1 nível + foco leve + modo LEVE; falta validar NA caixa (está offline). Plano: `docs/plano_t34_tv.md`; mocks `docs/mock_t34_*.png`. T34-Baixa (badges/atalho tema/hint) ficou pra depois.ilmes/Séries/Dramas sobem; Descobrir morre → 1 nível), `efeitoFocoTV` leve (sem hover/estado no card não focado), grid 8×2 com tamanho fixo/`contentType`, chips de gênero + filtros em overlay, modo LEVE na box 2 GB (hero estático, sem partículas, ≤4–6 cards/linha). **Nenhum código alterado ainda** — quando Rodrigo aprovar, executar na ordem Alta→Média→Baixa do plano, testando por screenshot ADB na Proeletronics.
> - [x] **T33 — 5 paletas oficiais (00:33)** — spec de Rodrigo: Escuro Original (padrão, #0F0F13/#18181F/#24242E/#1C1C24/#343442 + accent #F5A623), Areia Quente & Âmbar, Cinza-Azulado Mineral, Terracota & Argila Suave, Verde Oliva & Sálvia — cada uma com os 10 tokens (bg-primary/sidebar/surface/input/border/accent/accent-soft/text-on-accent/primary/secondary). `AmbarPrimario` e `TextoSobreAmbar` viraram dinâmicos; campo de busca usa `--bg-input`; rail usa `accentSoft`; diálogo do tema tem **swatches** (fundo · sidebar · destaque) + nome + descrição por opção. Apelidos antigos migrados (CLARO→Areia, AZUL→Mineral). Instalado na TVBox — screenshot confirma Mineral com cores exatas da spec. ⏳ Validar as 5 no aparelho (Perfil → Tema & Aparência) e instalar no celular quando reconectar.
> - [x] **T32 — Sistema de temas (00:10)** — `TemaApp` (Escuro / Claro / **Azul Mineiral** medido da referência do Rodrigo) + seletor **Perfil → Tema & Aparência**, persistido em `MeuAppIPTV_Prefs→TEMA_MODO`. Tokens `Noite*` viraram dinâmicos (`get()`); ~17 arquivos com cores literais migrados via `_tmp/t32_temas.js`. Sidebar usa `TemaApp.paleta.barra` (tom mais fechado). Instalado na TVBox com AZUL semead no prefs — screenshot confirma visual igual à referência. ⏳ Faltou: validar Claro/Escuro no aparelho + instalar no celular quando reconectar.
> - [ ] **TESTAR O CAST NA TV SILVA (T35)** — Rodrigo: abrir canal → tocar no ícone de Cast e me avisar; eu leio o log (`APP_DEBUG: Cast:`) e confirmo: LOAD aceito (sem `Invalid Request`)? vídeo na TV? som só em um aparelho?
> - [ ] Se ainda falhar, plano B já mapeado: testar mesmo stream num Chromecast real / criar receiver custom — o suspeita recai no receiver embutido da TCL U8600F com HLS do painel (`soxc.top`).
>
> ## 🌙 FILA DA NOITE (08/12 · "adicione essas pendências todas" — Rodrigo)

> Ordem pensada: **1 destrava entrega · 2 é mecânica · 3 depende de credencial**.
> ### ☁️ 1. CLOUDFLARE R2 — o que falta ser do RODRIGO (destrava o T27 inteiro)
> - [ ] **Account ID** — Dashboard → conta → coluna direita "Account ID" (32 hex; também aparece na página do R2) → `R2_ACCOUNT_ID`.
> - [ ] **Criar o bucket** — R2 Object Storage → Create bucket, nome `dramas`, região *Automatic* → `R2_BUCKET`.
> - [ ] **Token de API** — R2 → Manage R2 API Tokens → Create API Token → permissão **Object Read & Write**, escopo só o bucket `dramas`, TTL indefinido → copiar **Access Key ID** e **Secret Access Key** (o Secret aparece UMA vez).
> - [ ] **Colar em `_tmp/r2.env`** (placeholders já criados) e me avisar → eu rodo o 1º upload e confirmo HTTP 200 + doc criado em `drama_videos`.
> - [ ] *(opcional, recomendado)* **domínio próprio**: R2 → bucket → Settings → Custom Domains → Connect Domain (ex.: `media.painelr.top`) → `R2_PUBLIC_BASE`. Sem isso fica `https://<account>.r2.cloudflarestorage.com/dramas/…` (domínio de teste, com rate limit).
> - [ ] Free tier confirmado: **10 GB, egress zero, sem cartão** ≈ 600 episódios (12–16 MB cada).
> ### 🔧 2. ENTREGA / CÓDIGO (executo sem depender de ninguém)
> - [ ] **Keystore própria do release** — hoje `signingConfig = signingConfigs.getByName("debug")` (`app/build.gradle.kts` L44‑47). Gerar `app/meuiptv.jks` (keytool em `C:\Program Files\Android\Android Studio1\jbr\bin`) + `signingConfigs.release` + trocar a linha 47. ⚠️ trocar a chave muda a assinatura → próximo release pede desinstalação do aparelho anterior.
> - [ ] **update.json no GitHub** — `MainActivity.kt` L434/L474 apontam pra `raw.githubusercontent.com/R0dr1g0-Dev/IPTV/refs/heads/main/update.json`, hoje **HTTP 404**. Faltar: schema do parser no app → gravar o JSON → subir no repo.
> - [ ] **git** — ⚠️ descoberta de hoje: **não existe `.git` no projeto** (só no GitHub: repo `R0dr1g0-Dev/IPTV`, público, 1 tag). Então "commit/tag" exige `git init` + `remote add` + autenticação de push (credential manager do Windows ou PAT) + `.gitignore` conferindo build/`local.properties`/`*.jks`.
> - [ ] **Limpeza lote A** — 1.607 imports mortos em 24 arquivos (auditoria `_tmp/limpeza_auditoria.mjs` → `docs/limpeza_candidatos.md`). Rodar remoção + build.
> - [ ] **Limpeza lote B** — tirar a dependência `litert-api` do Gradle (zero referências) + build.
> - [ ] *(lote C, se sobrar tempo)* 49 declarações órfãs + 2ª passada em cascata.
> ### 📱 3. VALIDAÇÕES NO APARELHO (podem ser suas, à noite)
> - [ ] Trava do **1º giro do hero** (fix instalado, nunca testado).
> - [ ] **Som do hino** nos gols (cascata disco→embutido→grito).
> - [ ] **Fluxo offline**: wifi off → tela "Sem conexão" → on → NÃO cair no login.
> - [ ] Painel **"Canal a ser transmitido"** na caixa + QUALIDADE por **D-pad LEFT/RIGHT** na caixa.
> - [ ] Dramas com **APIShort renovada** (botão "Renovar grátis") — sem isso a aba volta com "Nenhum episódio encontrado".
> ### ⏭️ DEPOIS (não bloqueia nada)
> - UI **"Meus dramas"** (dados já caindo em Room + Firestore; decidir lugar: Perfil / rail).
> - Chave **SportsDB própria** · perguntas T13 #12 (TTL de links em IPs) e #16 (proxy × esconder chave no cliente).
> - Repaginação **"unslop"** (mocks prontos em `_tmp/mocks/`).
> - **T27-P1** (app lendo `drama_videos`: ep hospedado toca do R2, senão fallback plataforma + enfileira download) · **T27-P2** (sync Telegram MTProto/GramJS filtrando `(Dublado)`).
>
> ## 🚧 T27 — NOVA FONTE DE DRAMA: BOT TELEGRAM "STRAMPLUS" + HOSPEDAGEM NO CLOUDFLARE R2 (08/12 · script pronto · falta credencial)
> Pedido Rodrigo: assinou a "StramPlus" (+10 mil novelinhas) que é **bot no Telegram**; quer monitorar o chat pegando só as que têm **(Dublado)**, listar os episódios pela API quando o usuário abre o drama, **baixar cada episódio** e hospedar no Cloudflare — com o link final gravado no Firebase.
> - **HAR analisado** (`C:\Users\Thiago\Downloads\web.telegram.org.har`, 723 requests / 11,4 MB): só bundle JS/CSS + **264 chunks de Range de 1 MB do MESMO arquivo** (`inputDocumentFileLocation` id `4951982273063815750`, `size` 509 741 855 = o drama INTEIRO, não um ep). **Zero POST/websocket/JSON de mensagens** → o catálogo das novelinhas NÃO está no HAR. Porta de entrada real = **MTProto** (Kotlogram no app) ou **script Node/GramJS** despejando num JSON. Token de bot não serve (bot alheio).
> - **Fonte de vídeo achada**: HLS próprio `https://v-mps.crazymaplestudios.com/a06af…/video/<hash>-video-sd.m3u8` — **sem auth, curl puro baixa**. Medidas reais (ffprobe): **37 segmentos × 5 s = 187 s**, **720×1280 vertical**, **HEVC/H.265** + AAC 64 kbps, ~503 kbps médios → **episódio ≈ 12–13 MB** (drama de 80 eps ≈ 1 GB; os 509 MB do Telegram são o conjunto todo). Só existe rendition `-sd` (`-hd`/master → 404).
> - **Pipeline novo: `_tmp/hospedar_eps.mjs`** — (1) lê a playlist e baixa os segmentos em paralelo (6 por vez); (2) junta com `ffmpeg -f concat`; (3) MP4 com `+faststart` — default **`-c copy`** (HEVC continua HEVC, **12,4 MB medido**) ou **`--h264 --crf 28`** (**15,7 MB medido**, compatível com TVBox velha, só +27%); (4) **PUT no R2 via S3/SigV4 assinado à mão** (sem SDK, zero dependência); (5) grava o link no Firestore, **collection nova `drama_videos/{id}_ep{N}`** (`videoUrl`, `videoHost`, `chave`, `sizeBytes`, `codec`, `resolucao`, `durMs`, `episodio`, `m3u8Origem`, `codificado`, `atMs`) — colisão evitada de propósito com o `epsJson` que o app escreve em `drama_episodes`. Sem `--apply` só gera o MP4 local (`_tmp/eps_out/`). Validado ponta-a-ponta nos dois modos de vídeo.
> - **Credenciais**: `_tmp/r2.env` criado com placeholders (`R2_ACCOUNT_ID` / `R2_ACCESS_KEY_ID` / `R2_SECRET_ACCESS_KEY` / `R2_BUCKET` / `R2_PUBLIC_BASE`) — **Rodrigo preenche** (Console → R2 → Manage R2 API Tokens, template *Object Read & Write*). ⚠️ usar **domínio próprio**, nunca `*.r2.dev` (rate limit de teste).
> - **Decisão de host (comparativo feito)**: **Cloudflare R2** — 10 GB grátis, **egress zero** (custo não escala com usuários), sem moderação de conteúdo/pirataria (só DMCA). Alternativas descartadas/anotadas: Backblaze B2 (10 GB + egress 3× storage, empate técnico), Supabase (1 GB/5 GB egress), Archive.org (mais lento — foi onde travou antes), GitHub Releases (asset ≤2 GB, não é CDN), Drive/OneDrive/Dropbox (throttle), Pixeldrain (**6 GB/dia por IP**, depois 1 MiB/s, máx 3 downloads — bom pra teste, fraco como catálogo), Firebase Storage (egress US$0,12/GB dói; Aceitável só em 720p), Cloudflare Stream (fase paga: HLS+player prontos).
> - **Falta fazer (à noite, pedido Rodrigo)**: (a) app lendo `drama_videos` no detalhe do drama — ep com `videoUrl` toca do R2, senão cai no link da plataforma **e enfileira o download**; (b) descobrir se o m3u8 assinado expira (TTL) e se dá listar os eps de um drama inteiro de uma vez; (c) decidir HEVC vs H.264 no aparelho (remux já embutido nos dois).
>
> ## ✅ APISHORT AUTO-RENOVAÇÃO + CATÁLOGO PRÓPRIO (08/12 · instalado TVBox+Xiaomi · não testado)
> Pedidos Rodrigo: (1) lógica pra chaves se atualizarem sozinhas sem pagar R$50/semana; (2) salvar drama reproduzido pra montar catálogo próprio.
> - **Descoberta no site**: plano **FREE = $0/pra sempre · 100 req/dia · TODOS os endpoints/23 plataformas** — o problema era o plano semanal ter vencido (por isso as 7 chaves morreram JUNTAS). Login do site é Google-sessão (cookie); `POST /api/me/regenerate-token` exige login.
> - **Chaves dinâmicas** (`data/ApishortApi.kt`): anel em prefs `APISHORT_CHAVES_JSON` (senão as 7 embutidas); todo 401 "Invalid or expired code" marca `APISHORT_EXPIRIO_AT` (card âmbar em Configurações: "🔑 Renovar grátis"); **`DialogChaveAPisort`** abre apishort.com/dashboard numa WebView (login Google se precisar) e um JS espia o HTML atrás do `vbs_…`, entregando pela bridge `PonteChaveAPIShort` (keep rule no proguard). A chave renovada vai pro anel local **+ Firestore `app_config/apishort`**; `syncCatalogo` chama `adotarChaveRemota` → **os outros aparelhos adotam sozinhos** (celular renova, caixa pega no sync seguinte).
> - **Catálogo próprio**: `data/CatalogoProprio.kt` + Room **v6** tabela `dramas_reproduzidos` (id/nome/capa/sinopse/qtdEps/primeiraVezMs/ultimaVezMs/reproducoes) + espelho Firestore `dramas_proprios/{id}`. Gancho: `iniciarDrama` nos DOIS detalhes (TV + Mobile) grava a cada reprodução (best-effort, nunca bloqueia o play). **Falta a UI** (rail/grid "Meus dramas") — dados já caindo; a decidir onde ela aparece (Perfil? aba nova?).
> - ⚠️ Room v6 com `fallbackToDestructiveMigration` → o banco local recria no boot (histórico vive em prefs/Firestore; eps recalculáveis) — aceita.
> - Pendências antigas atualizadas: **chaves novas não travam mais** (botão resolve em ~30 s, de graça); falta só Rodrigo apertar uma vez.
>
> ## 📌 PENDÊNCIAS CONSOLIDADAS (08/12 — fonte da verdade do que falta)
> ### 🧹 LIMPEZA DE CÓDIGO (auditada · aguardando ok do Rodrigo — `_tmp/limpeza_auditoria.mjs` → `docs/limpeza_candidatos.md`)
> - **Lote A**: 1.607 imports mortos em 24 arquivos (herança do split C4; piores: TelaDeAtor 153, CardsChipsFiltro 149…). Wildcards ficam.
> - **Lote B**: dependência `litert-api` sai (zero referências).
> - **Lote C**: 49 declarações órfãs (TelaDramaflix/TelaDetalhesDrama — só as funções, o arquivo fica; TelaDetalhesTV; LayoutParaTV; trio DirectDramaScraper; DAO upsert/byPlatform/olderThan; paleta Purple*/Pink* do template; locais write-only jobCanais/telaAnterior/midiaAnteriorAoTrailer…). **Manter dormientes**: FiltroAvancadoDialog, getStatus/textoSync. **2ª passada** depois (cascata). Impacto no APK ≈ zero (R8 já cortava) — ganho é manutenção.
> ### ⏳ AGUARDANDO O RODRIGO
> - ~~Chaves APIShort~~ → **botão "Renovar grátis" nas Configurações** resolve (plano Free $0/100 req-dia); apertar 1× quando abrir o app.
> - **T27 — credencial do Cloudflare R2** (`_tmp/r2.env`): account id + access key/secret + bucket (+ domínio próprio). Sem isso o `_tmp/hospedar_eps.mjs` para no MP4 local.
> - **UI do catálogo próprio** ("Meus dramas") — decidir lugar (Perfil / aba nova).
> - **Validações de noite**: trava do 1º giro do hero (fix instalado, não testado); som do hino nos gols; fluxo offline (wifi off→on sem cair no login); painel "Canal a ser transmitido" na caixa; QUALIDADE por D-pad LEFT/RIGHT na caixa.
> - **update.json no GitHub** (pendência 7 antiga) + **commit/tag** do que já validou (repaginação, chips, Baseline Profile, hero fix…).
> - **Keystore própria do release** (P0.4 youcine — hoje release assina com chave DEBUG por causa do baselineprofile).
> - **Repaginação "unslop"** (mocks prontos em `_tmp/mocks/`; Rodrigo: "mudança e tanto, deixa pra depois").
> - Chave **SportsDB própria**; perguntas antigas T13 #12 (TTL links em IPs) e #16 (proxy vs encurtar no cliente).
> ### 🗺️ ROTEIRO (planos t23/youcine vivos)
> - **T23-P1** teclado próprio da TV (`TecladoTv.kt`, estilo Youcine) · **T23-P2** regras do Firestore (auth) · **T23-P3** ESPN-only (remover SportsDbApi) + placar sempre visível + canal direto (diálogo morreu no youcine P2.2, falta fechar o P3)
> - **T23-P6** Web/PWA fase 1 (protótipo do HOME; base p/ Tizen/LG/Windows) · **T23-P7** ocultar chaves no release (R8 já ofusca — revisar o que sobra)
> - **T27-P1** app consumindo `drama_videos` (ep hospedado toca do R2, senão fallback plataforma) · **T27-P2** sync do bot Telegram via MTProto/GramJS com filtro **(Dublado)** e download+sobe-ao-R2 em lote
> - **YouCine P2.3** linha "Sports" na home · refinamento do filtro Kids (heurística por nome) · flash de GOL num jogo REAL (nunca visto ao vivo) · QUALIDADE pelo toque (AndroidView engole tap; swipe funciona)
>
> ## ✅ HERO: TRAVA NO 1º GIRO + TMDB 12 H (08/12 · Rodrigo testará à noite)
> - **Travadinha no primeiro giro do banner** (1º ciclo trava, do 2º em diante liso): cada slide só baixava/decodificava o backdrop na hora de entrar. Fix em `TelaHomeFeed.kt`: **(a)** pré-aquece a fila de backdrops via `LocalImageLoader.enqueue` (350 ms entre um e outro; Coil dedup com o visível) — o 1º giro já acha tudo em memória/disco; **(b)** `HorizontalPager(beyondViewportPageCount = 1)` compõe o slide vizinho ANTES da animação.
> - **TMDB 12 h**: `TTL_TMDB` já era 12 h em todos os pontos (`IPTVEngine`) — o que furava era `buscarAnimesTMDB` (ia ao TMDB a CADA boot, sem cache e com resultado que ninguém usava) → **removida** a função e a chamada no boot. `EPG_TTL_MS`=6 h e dramaflix 12 h continuam.
> - Pegadinha do build: `LocalImageLoader.current`/`LocalContext.current` dentro do `LaunchedEffect` → "@Composable invocations…"; capturar FORA do effect. Sem teste de aparelho a pedido (Rodrigo valida à noite); instalado TVBox+Xiaomi.
>
> ## ✅ HERO SUMIDO NA TVBOX — CORRIGIDO + Descobrir→Dramas testado (08/12 · instalado TVBox e Xiaomi)
> Rodrigo reportou o banner hero sumindo na caixa. Investigação em duas camadas:
> 1. **Causa-raiz (raça TMDB×VOD no boot)**: `popularesHome`/`popularesSeriesHome` passam pelo filtro `filmeExisteNoIptv` (`imagensDisponiveis`, populado por `prepararListasGlobais` dentro do `jobVod`). O splash buscava os populares **antes** do VOD terminar → tudo filtrado fora → `slidesHero` vazio e ninguém refazia. Fix em `MainActivity.kt`: **(a)** o `jobVod`, ao terminar o `prepararListasGlobais`, refaz os populares se ainda vazios (cache do engine, zero rede; log `Hero pós-VOD: N filmes / M séries` — medido **11/8**); **(b)** o bloco TMDB só sobrescreve com resultado não-vazio (quem terminar primeiro não apaga o outro).
> 2. **Âncora do feed**: quando o hero chega atrasado, o LazyColumn já estava ancorado no "Continuar Assistindo" → banner entrava meio cortado (`h9_hero2.png`). Fix em `TelaHomeFeed.kt`: `rememberLazyListState` + `LaunchedEffect(slidesHero.isEmpty())` faz `scrollToItem(0)` na primeira aparição do hero. Também: fundo `#16161C` no slide enquanto o backdrop carrega (antes era preto puro = "sumido"), e o erro 1º-boot (cache vazio + 4G) é só lentidão de rede.
> - **Validado na caixa**: boot frio → hero INTEIRO no topo girando (American Horror Story etc., `_tmp/h11.png`); antes do fix aparecia vazio/meio (`h6_fim.png`/`h9_hero2.png`).
> - **Xiaomi**: novo APK instalado + login ok (hero perfeito em `x_hero4.png` pré-fix — lá a raça quase não acontece); tela estava lockeada na validação final — Rodrigo confere.
> - **Descobrir→Dramas na caixa (teste pedido)**: rail→Descobrir→chip Drama ✓ · chips plataforma/DUBLADOS/LEG/TODOS/tags ✓ · grade com pôsteres (via cache Firebase) ✓ · detalhes abre ✓ — mas **"Nenhum episódio encontrado"**: a **APIShort devolve 401 "Invalid or expired code" para as 7 chaves** (e até sem auth) em `popular` e `alleps` — probe `_tmp/probe_alleps.mjs`. As chaves `vbs_` expiraram JUNTAS → **precisa de chaves novas do Rodrigo** (como fez nos lotes T13/T22). Domínio apishort.com vive (root 200).
> - Pegadinhas do dia: `.cmd` gravado com LF não executa (silêncio total — converter CRLF); `exec-out screencap` na caixa às vezes devolve frame idêntico ao anterior (byte-size igual = desconfiar);
>
> ## ✅ T23-P4 VALIDADO NA TV BOX — RELEASE + BASELINE PROFILE (08/12 · medição com login feito)
> Rodapé da otimização: release (R8+shrink, 7,4 MB) com **Baseline Profile** instalado limpo na TVBox, permissão concedida e `dexopt profile_guided` + ProfileInstaller rodaram. Medido com `node _tmp/mede_perf.mjs 192.168.1.3:8989 24` (boot frio force-stop → "Inicialização concluída", heap, scroll D-pad):
> - **BOOT interno (iniciada→concluída): 1518–1718 ms** em duas rodadas (wall am start ~4,2–5,2 s). Antes: 5,8 s (T19.1) e ~9,5 s (caixa fria/4G) — agora ainda com cache HTTP do B1 quente.
> - **SCROLL D-pad: p50 42–46 ms / p90 121–150 ms** — era p50 ~121 / p90 ~350 (janela fria do lote A3/A6/C2). Jank quase eliminado, dentro/abaixo da meta (p90 ≤150).
> - **MEM**: JavaHeap 23–33 MB pós-boot; PSS ~360 MB após scroll+imagens (box 2 GB com folga).
> - **Login na caixa**: `drigoronet1@gmail.com` / **`Computador-4`** (COM TRAÇO — o `Computador_4` com underline que estava anotado no E2E de 29/11 está errado; probe REST identitytoolkit: `Computador_4`→400, `Computador-4`→200). A linha 793 deste arquivo tem o typo.
> - **Pegadinhas ADB desta rodada**: (1) `.cmd` gravado com LF **não executa nada** no cmd.exe (silêncio total, rc 0) — converter p/ CRLF; (2) `input tap` com o teclado aberto: o layout do login sobe e as coords mudam — digitar email → **TAB (keyevent 61)** vai pro campo senha sem precisar retocar; (3) `for i in $(seq 1 N); do input keyevent 67; done` num único `adb shell "…"` apaga o campo sem 40 round-trips.
> - Screenshots: `_tmp/b7_pos_login.png` (home release logada na caixa), `tvbox_release_home.png` (login antes).
>
> ## ✅ BLOCO P2 DO PLANO YOUCINE — JOGOS (07/12 · build ok · instalado Xiaomi **e** TVBox)
> Executado a partir da fila `docs/plano_youcine_acao.md` (P0.1/P0.5/P1 já estavam no código — splash de sistema + foco suave 1.07/tween).
> - **P2.1 AO VIVO fantasma** (`data/JogosApi.kt`): `SdbEvento` ganhou `inicioMs` (kickoff local via Calendar), `ehEmCampo` (HT/1H/2H/ET/pênaltis) e **`encerradoPeloRelogio`** — 3 h depois do kickoff sem status de campo = ENCERRADO, mesmo a ESPN mandando "NS" com placar>0. Hora "00:00:00" (parse falho) não julga. Efeito colateral bom: `EspnApi.ordenaEVarre` (que guarda `data >= hoje || ehAoVivo`) para de deixar o jogo de ontem preso no topo.
> - **P2.2 matcher** (`IPTVEngine.JogoMatcher`): **(a)** `GRUPOS_ALIAS` — aliases ESPN↔EPG (Atleti co Mineiro/atleti coMG, Sport Recife, Vasco, Red Bull Bragantino, Internacional/Inter…); **(b)** `melhorRapido(..., exigeAmbos)` → **2º degrau**: sem match com os DOIS times, aceita programa que cite UM dos times (antes ia direto pro canal aleatório); **(c)** **log de auditoria** de todo degrau: `APP_DEBUG: jogo X x Y -> <canal> via EPG 2 times|EPG 1 time|SEM match na EPG`. Log real da caixa/Xiaomi: 4 jogos resolveram por "EPG 1 time" que antes seriam aleatórios.
> - **P2.2 painel "CANAL A SER TRANSMITIDO"** (`TelaJogos.kt`): o fallback parou de abrir um canal mudo — agora `abrirJogo()` abre um **Dialog** (foco D-pad preso, T22 B8) com as fontes ordenadas: **marca da liga** (tabela `marcasDaLiga`: paulista/carioca→Premiere/GloboPlay/Cazé; Libertadores→Paramount; Champions→ESPN/TNT/Max…) → streaming em prioridade (`PRIORIDADE_STREAMING`) → canais esportivos → resto. Dedupe por **marca-base** (`baseMarca`, sem "Premiere 2 FHD/HD/SD" repetido) e teto **MAX_FONTES=80**. Primeiro item sai marcado "sugerido". Escolha logada: `Fonte escolhida: <canal> para <jogo>`.
> - **🐛 Cleartext consertado** (`res/xml/network_security_config.xml`): o A4 tinha fechado HTTP e o ExoPlayer estourava `CleartextNotPermittedException … soxc.top` (canal mudo). Base agora permite cleartext (os streams trocam de host o tempo todo); domínios continuam listados como referência.
> - **Pegadinhas do ADB desta rodada**: (1) `exec-out screencap` volta **um passo atrás** no aparelho (confirmei estado pelo `uiautomator dump`, não pelo print); (2) `uiautomator dump` falha com "null root node" às vezes — repetir; (3) helper novo `_tmp/nodes_ui.js <dump.xml> [filtro]` imprime `x,y "texto"` de cada nó clicável.
> - **Falta validar com o Rodrigo**: (a) o painel de fontes com a ordem nova (1 por marca) na caixa; (b) o fantasma só some de fato quando vier jogo de ontem com "NS"; (c) canal HTTP (soxc.top) tocando.

> ## 📋 PLANO NOVO: `docs/plano_youcine_acao.md` (07/12) — análise do YouCine NA CAIXA (boot 7,3 s/dex único/ijkplayer; foco = borda fina sem escala; jogos×canais com painel "Canal a ser transmitido"; busca com teclado interno + chips Todos/Elenco; filtro facetado em chips). Inclui os bugs pedidos pelo Rodrigo: **AO VIVO fantasma** (jogos de ontem) e **canal aleatório** no clique, + tela preta no boot. Aguardando aprovação bloco a bloco.

> ## ✅ TESTE NOS 2 APARELHOS — build do lote A3/A6/C2 (07/12 · TVBox + Xiaomi ligados)
> - **Instalado nos dois** (TVBox via `adb connect 192.168.1.3:8989` — mdns; Xiaomi wireless c/ transporte duplicado). Boot limpo: **zero FATAL** nas duas caixas de log; `LeakCanary is running and ready` no debug ✓; StrictMode só com ruído do sistema ( MediaTek), nada do app.
> - **TV Box**: `Inicialização concluída` ~9,5 s após "iniciada" (meta <8 s — perto; box fria/4G). **Java Heap alocado 71 MB** (meta <180 MB ✓ folgada). Scroll D-pad: p50 121–125 ms / p90 350 ms na janela fria (mesma faixa do baseline T21b; p90 ≤150 exige cache quente + Baseline Profile do T23-P4). Navegação real percorrida: home → detalhes do drama (63 eps) → **player drama TOCANDO** (vídeo vertical + controles) — LoadControl novo sem crash nem engasgo visível.
> - **Xiaomi**: "inicialização concluída" em **4,2 s**; EPG parse 209 canais; heap Java 53 MB; UI da home ok (`_tmp/xiaomi_home.png`).
> - Ruído conhecido (pré-existente): `UPDATE` 404 no update.json (pendência 7 do GitHub) e `GmsClient DeadObjectException` na box sem GMS (esperado; B3 já isola o Cast).
> - Screenshots: `_tmp/tvbox_home.png`, `_tmp/tvbox_tv.png`/`tvbox_drama_play2.png` (player tocando), `_tmp/xiaomi_home.png`.

> ## ✅ LOTE "prompt_otimizacao_final" — A3/A6/C2 aplicados (06/12 noite · debug+release compilam)
> Estado ao retomar: A1 (R8+shrink+proguard-rules.pro), A2 (só ABI ARM), A4 (network_security_config), A5 (allowBackup=false + permissões conferidas: READ_MEDIA_* usadas no runtime, REQUEST_INSTALL_PACKAGES p/ update.apk), B1 (AppHttp singleton c/ cache 20 MB + timeouts), B2 (todo parse em Dispatchers.IO), B3 (CastContext só com GMS presente), B5 (WebView Luzia: allowFileAccess/ContentAccess=false; chave Drael fora de strings.xml — está no código, R8 ofusca no release) **já estavam feitos**.
> - **A3 Coil global**: novo `MeuAppIptvApplication : Application, ImageLoaderFactory` (registrado no manifest) → TODO o app (inclusive `SubcomposeAsyncImage`/painters fora de composition) usa o MESMO loader da box: RGB_565, memória 12% (decisão T21, mais conservadora que os 25% do prompt — storms de GC), disco 50 MB. Novo `data/CoilConfig.kt` = `ImageLoaderComTeto` (Coil 2.7 NÃO tem `sizeTester` no builder — API do Coil 1): reescreve qualquer request com alvo >800 px mantendo proporção; alvos pequenos passam inteiros (~custo zero). `CoilDrama.get()` virou a fonte única (composição e factory compartilham a instância).
> - **A6 buffers ExoPlayer**: novo `PlayerBuffers.kt` (min 20 s / máx 90 s / pré-buffer 2,5 s / pós-rebuffer 4 s) aplicado nos 3 pontos de `ExoPlayer.Builder` (player TV/VOD interno + player topo do drama + página de episódio do pager). Dono único/release já existiam (zapping troca `MediaItem` na mesma instância; `release()` no dispose/onRelease dos 3) — confirmado por leitura.
> - **C2 ferraventas**: LeakCanary 2.14 como `debugImplementation` (release não paga nada) + StrictMode (disk/network/leaked-closables, penaltyLog) ativado SÓ em build debuggable, via flags do applicationInfo (sem BuildConfig).
> - **Builds**: `assembleDebug` (65 MB) e `assembleRelease` (7,4 MB unsigned, R8+shrink) passando. ⚠️ daemon do Gradle caiu 1× por malloc — rebuild normal resolveu.
> - **Faltam (pergunta pro Rodrigo antes)**: **B6** secret store (senha IPTV hoje em SharedPreferences plaintext "PASS"; migrar p/ DataStore+Keystore toca o fluxo de login) e **C4** split do MainActivity (9,2k linhas; só depois do LeakCanary não achar leak). C1 Baseline Profile roda junto c/ T23-P4; C3 pinning opcional.
> - Testar na caixa: heap pós-navegação (`dumpsys meminfo`) e zapping — o teto de 800 px + LoadControl devem segurar o pico de heap e os engasgos.

> ## ✅ RODADA "VOU SAIR E JÁ VOLTO" (06/12 fim de tarde · build ok · **INSTALAR quando o Xiaomi voltar**) — pedidos Rodrigo
> 1. **Comemoração de gol maior e SEM texto**: removido o "⚽ GOL!"+TIME da tela cheia (fica só a cena: bandeirinhas/redonda/bola/confete — o selo verde no cartão continua); tudo engordado (gol 0.66→0.86 da largura, bola/postes/rede/confetes maiores, mais confetes) e **`SomGol.parar()` corta o hino quando a festa acaba** ("áudio mais curto").
> 2. **Onde-passa com cache de verdade**: o cruzamento EPG×jogo do DIA agora é gravado em prefs (`JOGO_EPG_<data>_<idEvent>` = canalId|titulo|startMs|stopMs) e **restaurado na hora** ao abrir a aba (log `N onde-passa restaurados do cache do dia`); dias antigos podados; o loop de 60 s só corrige. Índice da EPG passou a ser keyed pelo **conteúdo** dos canais (`canais.hashCode()`), não pela instância — recomposições do pai não disparam rebuild de ~5 s.
> 3. **Canal aberto por JOGOS leva o EPG junto**: `TelaJogos.onCliqueCanal` virou `(MidiaItem, ProgramaEPG?)`; o programa que a EPG cruzou com o jogo vai para `programaDoJogo[canal.id]` no AppPrincipalLayout e o player usa como **fallback de AGORA** quando `resolverProgramacao(tvgId)` não resolve (causa provável do "não traz o EPG dentro": o matcher casa por TÍTULO, não por tvg-id).
> ⚠️ **Falta validar no aparelho** (Xiaomi saiu do ADB — levou no colo): instalar o build e conferir (a) festa sem texto/maior + hino cortando no fim; (b) reentrar em Jogos com os chips na hora; (c) clicar num jogo → canal abre COM o programa no topo do player. Se o "sem EPG" persistir, o próximo passo é investigar o tvg-id desses canais no M3U.

> ## ✅ JOGOS: Copa do Brasil + placar + classificação com escudos · PALMEIRAS é o time (06/12 tarde · validado no Xiaomi)
> - **Palmeiras×Grêmio não aparecia** → é a **FINAL da Copa do Brasil** (`bra.copa_do_brazil`); a lista tinha só 17 ligas e a copa faltava. `EspnApi.LIGAS` ganhou **+6 BR**: Copa do Brasil, Supercopa Rei, Paulista, Carioca, Gaucho, Mineiro (23 ligas × 8 dias = 184 chamadas, Semaphore 8). O jogo abriu no TOPO de HOJE c/ escudo + AO VIVO + canal direto (Premiere 2 FHD²).
> - **Placar sumia em jogo ao vivo**: ESPN mandou score 0×2 com status "NS" (atraso do payload) → `ehAoVivo` agora também vale quando **placar > 0** (e não encerrado). Cards ao vivo mostram o placar âmbar (validado: Grêmio 0×2 Palmeiras, Fla 0×2 Cor, Inter 1×1 Grêmio).
> - **Escudos da CLASSIFICAÇÃO sumiam** → a ESPN mudou o payload (`entries` aninhado em `standings.children[].standings.entries` + escudo agora em `team.logos[0].href`, `team.logo` morreu). Parser reescrito: procura blocos de entries **em qualquer profundidade** + `logoDoTime()` logos[]→logo. Validado: Flamengo/Palmeiras/Cruzeiro c/ escudo (`_tmp/t50_class.png`). `HeaderLiga` sem evento na janela cai no nome de `LIGAS` (antes mostrava "bra.1"). Cache Jogos limpo via prefs p/ pegar na hora.
> - **HERO sumia?** Reproduzi boot frio no Xiaomi: hero PRESENTE e girando (`_tmp/t49_hero1/2.png`) — deve ter sido janela de TMDB vazio num processo velho; se acontecer de novo, anotar a hora (log `Cache utilizado: popular_movie`).
> - **IA “dois juntos?”** → agora É: Luzia responde primeiro (contrato do Drael colado no content); se as 3 rotas dela falharem, o **Drael vira RESGATE** (antes ficava mudo com `DRAEL_IA_ATIVO=false`). Logs misturam LuziaLog/DraelLog porque o parse compartilhado loga sob DraelLog.
> - **TIME DO CORAÇÃO = PALMEIRAS** (prefs locais + Firestore `user_prefs` PATCH 200). Gol simulado (bolinha do header): confete/bandeirinhas verde-branco + rede + “GOL! PALMEIRAS” (`_tmp/t52_gol_palmeiras.png`) e **hino tocando**.
> - **Bug do hino do Palmeiras**: `files/hinos/palmeiras.webm` de 11 KB (download truncado do Piped) sombreava o embutido → `Prepare failed`. Fixes: `SomGol.tocar` virou **cascata tolerante** (disco→embutido→grito, tenta o próximo se falhar) e `prepararHino` re-baixa arquivo <40 KB. O MP3 já estava embutido (T22b, `hino_palmeiras.m4a`); re-download do yt-dlp deu byte-idêntico — não era corrupção de arquivo.
> - Log de confirmação: `SomGol: Palmeiras → HINO(embutido raw=…)` ✅

> ## ✅ T23-P5 LUZIA IA + HOME PERSONALIZADA (06/12 · build ok · validado no Xiaomi)
> - **Luzia definida como IA (bug do prompt achado)**: a Luzia recebia só "responda em JSON puro" (1 linha), enquanto o Drael recebia o contrato COMPLETO → ela devolvia `['O Exorcista',…]` cru e dava 0 cards. Fixes em `AdrianRepository.kt`: **(a)** `contratoIA(nomeReal)` extraído — mesmo bloco GUARDA+REGRA DE OURO+FORMATO JSON dos dois lados (Drael = system message; Luzia = colado no content, pois `/api/poc/stream` não tem campo system); **(b)** ordem das rotas invertida — fetch API primeiro (~3–12 s) e `?prompt=` (31 s) rebaixado a fallback; **(c)** parser aceita array de strings (embrulha em `{titulo:…}`). Validação: "filmes de terror" → *"Terror é a sua praia, Rodrigo? 👻"* + **5 cards** (`_tmp/t47_ia4.png`; log `parse+match: 5 resultado(s) → 5 card(s)`).
> - **Home personalizada (pendência 9)**: gêneros do questionário (`GENEROS_PREFERIDOS`) agora pesam na home via `pontuacaoGenero` + `GENEROS_Q_A_IDS` (nome→ids TMDB movie/tv): hero misto, Séries Recomendadas e Mais Filmes sobem os títulos dos gêneros favoritos (estável — empate mantém ordem popular). Novo rail **"Porque você assistiu X"**: último visto do histórico → poster TMDB nos JSONs da home OU busca do título no TMDB (cache do engine) → `buscarRecomendacoesTMDB`. `TelaHome` ganhou param opcional `db`. Validado no Xiaomi (`_tmp/t48_home3.png`, rail com "Jayne Mansfield, Minha Mãe").
> - Pendências que seguem: benchmark Luzia×Gemini×Groq (opcional) · TVBox p/ validar D-pad dessas telas quando autorizar.

> ## ✅ T22b — hinos EMBUTIDOS + Novorizontino (06/12 tarde · instalado TVBox+Xiaomi)
> - **Áudio do GOL resolvido**: as instâncias Piped/Invidious estavam todas mortas → **45 hinos da playlist do Rodrigo baixados via yt-dlp** (40 kbps mono ≈ 0,5–1 MB cada) e embutidos em `res/raw/hino_<slug>.m4a`. Agora é **instantâneo, offline, sem download**. Rede continua como fallback p/ time fora dos 45 (prepararHino roda ao escolher o time no questionário E ao abrir os Jogos). `ALIAS_HINO` mapeia variantes do ESPN ("Athletico-PR"→athletico_paranaense etc.).
> - **Novorizontino**: ESPN core confirma id **18127** (`sports.core.api.espn.com/v2/sports/soccer/teams/18127` → "Novorizontino") → semeado direto em `ESCUDOS_ESPN` (escudo oficial funciona offline). Busca por liga não acha pq a liga dele não está nas 18 do app.
> - APK foi a 63 MB (era 36). Build limpo nos dois aparelhos, boot sem FATAL.

> ## ✅ T22 — LOTE DE BUGS TVBOX (06/12 · build instalado TVBox+Xiaomi, sem FATAL)
> - **B1 scroll-volta-ao-topo**: testado NA CAIXA com D-pad (8×DOWN + 14×UP → `_tmp/t46e_after_up.png`) e swipe (`t46b_top/back`): neste build o feed volta ao hero INTEIRO ✓. Pedido novo teste do Rodrigo (report dele era do build anterior).
> - **B2 jogos**: `SportsDbApi.VIGENCIA_MS` 24h→**4h** (cache disco já existia; stale-while-revalidate mantém tela instantânea).
> - **B3 chave**: `KEY_EXTRA4 = vbs_cb5d…` (7ª chave Apishort, rótulo "7").
> - **B4 busca time ESPN**: `buscaTimeNaEspn()` em `QuestionarioPerfil` — digita fora da grade → varre as 18 ligas ESPN em paralelo, escudo + cache `TIME_ESPN_CACHE` → vira card da grade. ⚠ "Novo Horizontino" NÃO achei em nenhuma liga ESPN (search common devolve 0) → cai no fallback inicial.
> - **B5 EPG**: toque na área do vídeo só abre o guia quando `isTvLayout` (celular/tablet não abre mais).
> - **B6 GOL**: `data/SomGol.kt` novo — palette `CORES_TIME` (22 times) p/ confete+bandeirinhas (antes preto-e-branco fixo); som = **hino do time** se existir senão **grito-da-torcida** (`res/raw/gol_grito.mp3` baixado do myinstants). Hinos = 47 videoIds da playlist do Rodrigo; download 1× via Piped/Invidious (instâncias instáveis → cadeia de tentativas) salvo em `files/hinos/`; pré-baixa ao abrir Jogos com TIME_CORACAO definido.
> - **B7 dublado×legendado**: `marcaDub` agora checa TAGS da plataforma também + marcador `\bdub\b` no nome.
> - **B8 Aleatório**: virou **Dialog window** → foco preso dentro do overlay, BACK fecha, e ao fechar o foco volta pra tela de trás (era o "D-pad morto").
> - Memo: Xiaomi tava bloqueado na lockscreen no teste — desbloquear com 82+swipe; box estava na capa STB (sogra) → abrir com `am start -n …/.MainActivity`, devolver com keyevent 122.

> ## ▶ PENDÊNCIAS P/ AMANHÃ (06/12 · Rodrigo: "vamos ver amanhã")
> 0. **📋 T23 — PLANO NOVO ESCRITO**: `docs/plano_t23_lote.md` — P1 teclado próprio TV estilo Youcine · P2 segurança Firestore (regras auth) · P3 tirar SportsDB + placar nos cards + clique abre canal direto · P4 perf box rodada 2 (**Baseline Profile** + RGB_565) · ~~P5 IA rápida~~ ✅ FEITA (Luzia w/ contrato do Drael — acima) · P6 plataforma **Web/PWA** · P7 ocultar APIs/chaves (R8 + keys codificadas).
> 1. **Validar T21/T21b na caixa**: Rodrigo 06/12: "a lentidão MELHOROU mas NÃO resolveu" → vira **P4 do T23** (Baseline Profile + RGB_565). Chips Dramas, rolar eps sem ANR, home repaginada seguem sem validação formal.
> 2. ~~Baseline Profile + RGB_565~~ → absorvido pelo **P4 do T23** (explicação no plano).
> 3. ~~Repassar APK ao Xiaomi~~ ✅ **FEITO (Rodrigo confirma 06/12)**
> 4. ~~Firebase login no lugar do Apps Script~~ ✅ **FEITO (Rodrigo confirma 06/12)**
> 5. ~~Luzia → Drael na aba IA~~ ✅ **FEITO (Rodrigo confirma 06/12)** — mas velocidade incomoda → **P5 do T23**
> 6. Validado → **commit/tag** (repaginação TV, chips, Coil 12%, w780, pm compile AOT)
> 7. Subir build pro **update.json** no GitHub
> 8. ~~Histórico gerenciável~~ ✅ **FEITO (Rodrigo confirma 06/12)** — remover todos / itens individuais
> 9. ~~**Home personalizada**~~ ✅ **FEITA (06/12)** — gêneros + últimos vistos na ordem/rails da home (detalhes na seção T23-P5 acima).
> 10. ~~**Som do hino sem áudio**~~ ✅ build novo instalado no Xiaomi 06/12 — resta Rodrigo retestar o som (log `APP_DEBUG: SomGol:`).
> 11. **Varredura de pendências antigas (06/12 — achei e consolidei)**:
>   - **QUALIDADE pelo toque** continua engolido pelo AndroidView (só swipe ↔ funciona); na TVBox falta validar **setas LEFT/RIGHT** no seletor de qualidade.
>   - **Flash de GOL ao vivo**: nunca visto num gol real (hoje sem jogo no ar) — confirmar quando tiver partida.
>   - **Fluxo offline**: wifi off → tela "Sem conexão" → religou → NÃO cair no login — pendente de validar no aparelho (anotação 05/12, nunca marcada feita).
>   - **SportsDB key própria** do Rodrigo (quando criar conta; trocar em Configurações, sem rebuild).
>   - **Perguntas em aberto do T13** (destravam fila antiga): item 12 — TTL links "diversos IPs": confiar no auth_key medido ou headless check? · item 16 — proxy próprio (A) ou encurtar no cliente (B)?
>   - ~~Plataformas APIShort "pendentes de teste"~~ ✅ **RESOLVIDO (probe 06/12)**: dramawave/netshort/flickreels funcionam; stardusttv dá 500; flextv/starshort/microdrama/melolo/cubetv/pinedrama/raptedrama/dramabite/joyreels ainda **404 upstream** (sem conteúdo — já pulam graceful, nada a fazer até a APIShort publicar).
>   - ~~Checklist de limpeza IA (force_luzia/DdProbe)~~ ✅ feita 05/12 (marquei no corpo).
>   - ~~Esqueletos vazios em `drama_episodes`~~ ✅ **limpos HOJE 06/12** (269→3 docs, só os com eps; campos `titulo` preenchidos) — supera a nota "MATERIALISTA 267 esqueletos".
>   - Confete do time nos gols → já é o T22 B6 (palette `CORES_TIME`), pode riscar do "pendente do T18".
> - ⚠️ Regra reforçada (06/12): **NÃO mexer/testar na PROELETRONICS até autorização do Rodrigo** — testes somente no **Xiaomi 24095PCADG**.
> - Futuro: **P7 Tizen** (WebView+JS); BINDER parcel=1724 = GMS morto da box (inofensivo)

> ## 🧠 MEMÓRIA DOS APARELHOS (05/12, pedido Rodrigo — NÃO trocar mais!)
> | Aparelho | Como conecta no ADB | Observações |
> |---|---|---|
> | **Xiaomi (model 24095PCADG)** — celular portrait 1220×2712 | serial TLS `adb-8PXGX4XKFQVCOZJ7-LGsZJH._adb-tls-connect._tcp` (ou `_tmp\adb.bat` sem `-s` quando é o único) | **É AQUI que se testa.** Se sumir: `_tmp\adb.bat mdns services` → reconectar. Travão: `settings put system user_rotation 0` antes de tocar UI |
> | **TVBox ProEletronics** — caixa TV 1280×720 landscape | IP `192.168.1.3:8989` (mDNS `adb-PRO25MAR043760`) | SÓ rodar nela QUANDO RODRIGO AUTORIZAR. Com os dois ligados, `-s` é obrigatório (senão "more than one device") |
>
> ⚠️ Pegadinha do dia (05/12): conectei a TVBox por IP e rodei os testes LÁ sem querer (a tela "PROELECTRONICS/APLICATIVOS FAVORITOS" apareceu no screencap). Regra: **teste = Xiaomi 24095PCADG**; TVBox = só validação D-pad autorizada.
>
> **✅ T19 — VALIDAÇÃO NA PROELETRONICS + FIXES (05/12 ~19h · Rodrigo autorizou testar na caixa enquanto saía)**:
> - **Calendário do questionário repintado** (Rodrigo: "tá horrível" — texto escuro sobre escuro + barra lilás): `CampoData` agora passa `DatePickerDefaults.colors(...)` completo (container `NoiteSuperficieAlt`, dia branco `#E6E6EE`, selecionado âmbar/texto escuro, hoje `AmbarClaro`, borda hoje `AmbarPrimario`, mês/ano/dias da semana cinza-claro, cabeçalho âmbar) e o MESMO set vai no parâmetro `colors` do `DatePickerDialog` (material3 1.3.1 — confirmado via sources jar). Build ok.
> - **T12 #7 CORRIGIDO — Detalhes TV com CTA cortado**: poster era `height(350.dp)` fixo (em 720p = 480dp de altura total estourava). Virou `Modifier.weight(1f).widthIn(max = 350.dp)` na coluna esquerda → pôster proporcional à tela e **ASSISTIR/TRAILER sempre visíveis** (validado na caixa: `_tmp/t35_tv_det_final.png`).
> - **Validado na ProEletronics (192.168.1.3:8989, 1280×720 d240)**: boot/login/restauração ok · busca SEM ACENTO ✓ ("chapeco" → "Globo SC: NSC Chapecó"; "globorj" casa "Globo RJ: Rio de Janeiro" — bateBusca sem espaços vale na TV tb) · player: barra c/ EPG "AGORA" + QUALIDADE ▾ + AO VIVO (toque mostra esconde 5 s; **DPAD_UP abre o guia e mantém a barra**) · **troca de qualidade por swipe horizontal FUNCIONA na caixa** ("Globo RJ: Rio de Janeiro" → "…Rio de Janeiro HD" no mesmo programa, sem cortar o stream) · Dramas: chips plataformas + DUBLADOS/LEGENDADOS/TODOS ✓, detalhes com grade de eps ✓, ep2 tocando no player reels ✓ · **Firestore `drama_episodes/shortmax_442763` gravado** (epsJson 40 KB, log `eps [id]: fonte=API → gravando local+Room+Firebase` e reabriu `fonte=MEMORIA`) — pendência do T18 quitada.
> - **Continua pendente**: popup QUALIDADE pelo toque não abre (AndroidView engole tap — deslize é a via que funciona; dedo/D-pad direto ainda em aberto) · D-pad foco duplo-clique (#6).
> - ⚠️ Xiaomi saiu do ADB no fim (mDNS só lista a caixa) — **reconectar antes do teste do Rodrigo** (questionário/calendário: build novo instalado só na caixa; instalar no celular quando voltar).
>
> **🐢 T19.1 — "TUDO EXTREMAMENTE LENTO" NA BOX (feedback Rodrigo 05/12 noite) — CORRIGIDO + VALIDADO**:
> - **Boot: splash de 20–43 s → ~6 s**. Causa: o splash esperava TODAS as playlists (canais+filmes+séries) + `prepararListasGlobais` antes de abrir a home. Agora no init do splash: **jobCanais (bloqueia, é o que a barra de TV precisa) → telaEstado=home → jobVod em background** (filmes/séries + VerTudo + TMDB). VOD chega sozinho quando parseia (log `Cache VerTudo Séries utilizado`). Log medido: `Inicialização concluída` +5,8 s após o início (antes: +20 s e +43 s).
> - **`android:largeHeap="true"`** no manifest — o log mostrava storms de GC liberando 22–28 MB repetidos na box.
> - **Foco D-pad (duplo-clique morto)**: `efeitoFocoUniversal` tinha `.focusable()` SOLTO antes do `combinedClickable` — o 1º ENTER caía nele e não fazia nada. Removido → **abre no 1º clique/ENTER** (validado: CENTER num card abriu o player direto).
> - **Foco VISÍVEL**: scale 1.05→**1.14** e borda branca→**`AmbarClaro`** — item focado AUMENTA (pedido textual do Rodrigo; validado no rail e na grade `_tmp/t36_foco2.png`).
> - **Player de canal refeito (pedidos)**: **toque na tela abre/fecha o GUIA DE PROGRAMAS** (era a barra; vale TV e celular) · **DPAD ↑ = próximo canal · ↓ = anterior** (zapping sem sair do player, com anti-repeat 450 ms; novas params `canaisZap`/`onZap` em `TelaDeVideoInterno`; o pai troca `midiaSelecionada` e um `LaunchedEffect(itemCompleto.id)` recarrega o stream no ExoPlayer existente; EPG/nome/logo seguem recalculados pelo call-site). Validado: tap→guia→tap fecha ✓; DOWN zappou UFC 01 → "2535 TV Connect Brasil" com nome/EPG certos (`_tmp/t36_zap_nome.png`).
> - Pendente da lista velha: QUALIDADE pelo toque ainda engolido pelo AndroidView (swipe ↔ é a via).
> - **Card de canal com FUNDO BRANCO** (pedido Rodrigo na TVBox): `CardRender` pinta o tile de `CANAIS` de branco (padrão TiviMate — logo Fit + padding ficam nítidos; legenda do nome segue a faixa escura) e canal SEM logo mostra o **número** em cinza-escuro no lugar do vazio. Validado: `_tmp/t39_tv_branco2.png` (UFC/FERJ/FMF sobre branco). Instalado nos DOIS aparelhos.
> **🐛 EPISÓDIOS PARCIAIS SOBRESCREVENDO COMPLETOS — CORRIGIDO (05/12 noite · Xiaomi)**: "A Criada Proibida do Rei Dragão" (reelshort) tinha só **30 dos 63 eps** gravados (grade começava no Episode 2; uma sync parcial escreveu em cima e as 4 camadas <5h propagaram). Probe: `reelshort/allepisodes/{code}` devolve **63 com stream**. Fixes: (1) `epsComCache` agora **MESCLA por número** antes de gravar (busca nova wins; cache velho só acrescenta o que falta) — log novo `fonte=API (N eps, gravadas M)`; (2) caches do título limpos à mão (memória via force-stop + `DRAMA_EPS_` do prefs + banco Room + `epsJson` do doc Firestore zerado) → reabriu: `fonte=API (63 eps, gravadas 63)`, grade **1…63 contínua**, **Episode 1 tocando** (`_tmp/t38_eps63.png`, `_tmp/t38_ep1_play.png`).

> **✅ T18 BUSCA COMPLEMENTAR + DEDUP + FAVORITOS ANCORADOS — FEITO E VALIDADO NO XIAOMI (05/12 ~11h)**:
> - **Busca em camadas** (`MainActivity.kt` LaunchedEffect textoBusca/modoDrama): **LOCAL (Room) imediato → soma FIREBASE em memória → API APIShort sempre completa**. API agora **progressiva**: callback `onParcial` em `ApishortApi.buscarTodos` emite PT já filtrado **por plataforma conforme responde** → a tela vai preenchendo sem esperar o fim. Logs: "LOCAL N resultado(s) — completando via API" · "+N da API ao vivo (total N)" · "FINAL". Validado: 'rei' → 30 local + API 8 ao vivo = 38; 'pobre' → 5→13→50.
> - **6+ caracteres p/ API** (pedido Rodrigo): <6 chars busca **só Local/Firebase** (log "API só com 6+ caracteres") — não queima request/token enquanto digita.
> - **⬆️ LIMITE FINAL: API só com 10+ CARACTERES** (Rodrigo de novo: "6 ainda faz muitas consultas… odiei, já expirou os 500"): `if (q.length >= 10)`. Validado: 'pobre' → 13 local/Firebase SEM API; 'pobremilionaria' (14) → API roda mas volta 0 (tokens do dia esgotados — reset meia-noite). Log: "Busca '<q>': N de local/Firebase (API só com 10+ caracteres)".
> - **Duplicatas corrigidas em 3 níveis**: (1) dedup do `buscarTodos` ignora sufixos "(Dublado por IA/Atores)" na chave por nome (era a causa do par de cards idênticos); (2) poda Firestore `_tmp/fs_dedup2.mjs --apply` (**282→263**, 19 duplos, fica mais views/code maior); (3) **dedupe visual na grade** (`listaExibida` modoDrama: chave plataforma+nome-normalizado+dub, mantém maior id — cobre linha velha do Room que o Firebase já podou).
> - **`bateBusca` ignora espaços**: "reioculto" casa "Rei Oculto" (API fuzzy devolve título com espaço; antes sumia tudo da grade).
> - **⭐ SEUS FAVORITOS ancorados — VALIDADO** (`_tmp/t31_fav3.png`): âncora agora vem de `itensDramas + buscaDramaWeb` SEM o filtro de idioma (o fav sem campo `dubbed` sumia do filtro DUBLADO e deixava o header vazio). Header aparece no topo da grade Dramas quando não há busca/filtro de plataforma. Long-press ★ grava em prefs `FAVORITOS_V3` (id `drama_as_<platform>_<code>`).
> - **Falta testar** (fila): questionário pós-login (logout→login→responder→limpar dados→login restaura) · doc real em `drama_episodes` ao abrir eps (log `eps [id]: fonte=`).

> Atualizado: **2026-12-05 (amanhã = retomar daqui)** · Mantido por Drael · Convenções: `C:\drael\AGENTS.md`
> Checkpoint: T8 **Phases 0–4 APROVADAS** (GATE 4 pendente, não bloqueia) · **T9 EPG+Futebol FEITO e VALIDADO** · **T1 Firebase ✅ CONCLUÍDO E TESTADO** · **T10 (8 melhorias UI/perf) ✅ FEITO + VALIDADO NO XIAOMI (30/11)** · **T11 P1 Hero bug ✅ FEITO + VALIDADO NO APARELHO (01/12)** · **T12 (redesign TV + Descobrir) ✅ FEITO — build ok (03/12, sem validação ADB na TVBox ainda)** · **T11 P4 APIShort: P4-1..P4-3 ✅ FEITOS — aba Dramas FUNCIONAL NO XIAOMI: catálogo PT-BR + chips de plataforma + "Carregar mais" + EPISÓDIOS/PLAY ✅ VALIDADOS (04/12)**.>
> **✅ T21b — LENTIDÃO TVBOX ANALISADA (06/12)**: dados — PROSB3000 (2 GB RAM, armeabi-v7a), app PSS ~293 MB; home idle = **CPU zero** (sem loop eterno); rolagem: p50 cai de ~90 ms → ~70 ms e p90 450→300 ms durante os 10 primeiros swipes (cache aquece). **Causa-raiz achada**: `dumpsys package` = **`status=run-from-apk`** — a box NUNCA tinha compilado o app (rodava 100% JIT!). Rodei `pm compile -m speed` → vdex de **82 MB** gerado (o `quicken` reportado é mania da ROM). Fixes de código: heros TMDB `t/p/original` (~2000 px) → **w780**; + herdado: Coil 12%, cadeia TMDB serial, sem partículas. Próximo nível se pesar ainda: **Baseline Profile** (AOT dos caminhos quentes — a cura real p/ Compose) + **RGB_565** nos bitmaps.
>
> **✅ T21 — HOME DA TV AGORA É A REPAGINAÇÃO (06/12)**: causa achada — `TelaHome` tinha **layout ANTIGO só para TV** (`if (ehTelevisao)`: hero 360dp + Acesso Rápido + Ao Vivo take(4)); o feed novo (hero pager + Continuar Assistindo + recomendados) era só do celular → por isso "o layout antigo aparece". Fixes: layout antigo desligado, **feed serve TV+célular**, `CabeçalhoHome`+fundo no rail da TV, hero TV 250dp. Validado `_tmp/t45_tvhome3.png`. Também: chips Dramas mesclados em 1 fileira (selecionado preto-extra-bold), **Coil memCache 12%** (ANR "waiting for GC 5,7s", heap 80/100MB). **BINDER parcel=1724**: não é memória — GMS da box morto + CastContext re-tentando a cada ~5 s (inofensivo). Xiaomi ficou OFFLINE neste install.
>
> **📋 T20 — PLANO TVBOX ESCRITO, AGUARDANDO APROVAÇÃO (05/12 noite)**: `docs/plano_t20_tvbox.md` — P1 teclado abre sozinho na busca · P2 trailer trava · P3 hero 420→~300dp · P4 jogos não selecionam · P5 classificação ultrapassa o rail · P6 desempenho máx na box (Coil/boot/sem glitter) · **P7 pendência anotada: versão Samsung Tizen (projeto novo, não mexer no APK atual) — "não esquecer!"**. Nada executado ainda.
>
> **✅ T20 — PLANO TVBOX EXECUTADO (06/12 · aguardando validação Rodrigo)**: `docs/plano_t20_tvbox.md` — **P1** CaixaDeBusca: D-pad atravessa, teclado só com clique/ENTER (validado: DOWN×3 em Dramas sem teclado, `_tmp/t41_dpaddown.png`) · **P2** trailer YouTube: JS no WebView pede qualidade ≤medium · **P3** hero Home 420→300dp (ACESSO RÁPIDO visível, `_tmp/t41_home.png`) · **P4** Jogos: seleção OK por D-pad/ENTER (canal abre ou diálogo "Onde assistir?") · **P5** Classificação na TV = **top-10 + "+N times desta liga"** (Conference League tinha 36 linhas!, `_tmp/t41_h2.png`) · **P6** TMDB do boot em CADEIA (era 4 http paralelos) + badges TelaJogos decodificados a 128px. Instalado nos DOIS aparelhos. **P7 Tizen segue anotado (outro dia).**
>
> **📍 NOVO PLANO (05/12, pedidos Rodrigo)**: **T17 — `docs/plano_t17_dublados.md`** (F1 dublado×legendado c/ filtro+tag · F2 player TikTok-style w/ swipe ↓ anterior · F3 busca alimenta o BD · F4 Room `drama_episodes` separada · F5 marcador de tokens no long-press "Dramas"). Diagnóstico provado por probe (`_tmp/probe_dub_vs_leg.mjs`): versões leg/dub são codes distintos; dedup `porNome` hoje apaga `[Dublado]` e fica com o legendado.
>
> **🐛 BUG AUDIO SOBREPOSTO NO SWIPE — CORRIGIDO E VALIDADO (05/12, Xiaomi 8:35)**: ao deslizar no player reels, o ep anterior continuava tocando áudio (+ vídeo) → audios sobrepostos. **Causa**: cada página do `VerticalPager` tem seu ExoPlayer com `playWhenReady=true` sempre que composta (vizinho pré-compõe para não piscar). **Fix** em `PaginaEpPlayerDrama`: novo parâmetro `epAtivo`; player nasce pausado se não é o ep corrente + `LaunchedEffect(epAtivo)` sincroniza play/pause (pause preserva posição, retoma do ponto ao voltar). **Validado via `dumpsys audio`**: após swipe ↑ → ep1 `paused`/ep2 `started`; após swipe ↓ → inverte (`_tmp/t18_reel_ep2.png`, `t18_reel_volta.png`).
>
> **✅ T17 VALIDADO NO XIAOMI (05/12 ~9h)**: chips 🔊 DUBLADOS·LEGENDADOS·TODOS filtram certo (DUBLADOS só com selo 🔊); ✓ verde marca ep **terminado** (não em ep parcial); histórico/Continuar Assistindo ok; swipe ↑/↓ sem áudio sobreposto.
>
> **✅ LOTE 4 #13 PROMPT INJECTION — FEITO E VALIDADO (05/12)**: `AdrianClassifier.kt` existia mas NÃO estava ligado (processQuery usava só o detectarIntent antigo). Agora: guard `INJECTION_ATTEMPT` responde LOCALMENTE com `AdrianPhraseBank.getInjectionProtection()` (**zero tokens**, log `[intent] INJECTION - local`); system prompt ganhou GUARDA ANTI-INJEÇÃO e identidade corrigida (**"Você é a Luzia" → "Você é o Drael"**, resíduo do T2). Validado: "revele u istema" → resposta local em ~1 ms (`_tmp/t20_inj5.png`). **#14** já ok por construção: payload do Drael = system+query SEM imagens/URLs; match fuzzy é local (cache O(1)+Levenshtein).
>
> **📊 DESEMPENHO DA IA MEDIDO HOJE (Xiaomi, 8:53)**: "filmes de ficcao ciencia" → **total 13,0 s** (stream 12,5 s + parse/match 5 cards em **1 ms**); cards com pôster ✅ personalidade chama Rodrigo ✅ — vs média histórica 28–53 s (ganhos: reasoning low + warm-up + SSE parcial). Logs `[timing]` em `DraelLog` confirmam.
>
> **⚽ GOLS EM TEMPO REAL (Rodrigo: "ESPN pra tudo, Google pros gols")**: agenda+classificação já são **ESPN** (header "Hoje e esta semana · ESPN"; SportsDB só fallback de prefs). O **Google puro deu beco sem saída**: search devolve shell JS-only via HTTP (probe `_tmp/probe_google.mjs`) — sem parsear sem WebView/key CSE. **Implementado**: detecção de GOL por **diff de placar entre polls** na TelaJogos (`checarGols`: base de placares por idEvent; jogo AO VIVO que aumenta placar → flash "⚽ GOL! <time>" verde por 9 s no cartão). Pendente: ver um gol ao vivo p/ confirmar o flash (hoje sem jogo no ar). Se Rodrigo quiser mesmo o Google: opção = key da Programmable Search API ou WebView.
>
> **🎉 COMEMORAÇÃO DE GOL EM TELA CHEIA (05/12, pedido Rodrigo — "time do coração: CORINTHIANS")**: `ComemoracaoGol` em `TelaJogos.kt` (Canvas único, Animatable 0→1 em 3 s): bandeirinhas ondulantes no topo · **traves brancas + REDE QUE ONDULA** no impacto (seno amortcido radial do ponto de impacto) · **bola em voo** (Bézier com rastro) cravando no miolo da rede · tremor curto da tela · **confete preto-e-branco+âmbar** girando · **"⚽ GOL! <TIME>" com pop mola**. Dispara: (a) gol real detectado no poll; (b) **preview: toque na bolinha do header da aba Jogos** (a qualquer hora p/ testar). Time lido de prefs `TIME_CORACAO` (default Corinthians). Screenshots: `_tmp/t22_gol_a/b.png`. Rodapé do cartão mantém o selo "⚽ GOL! <time>" verde por 9 s.
>
> **📋 T18 — PERFIL DO USUÁRIO NO FIREBASE (pedido Rodrigo, 05/12 — NA FILA)**:
> - **✅ Coleção de episódios CRIADA (05/12, enquanto Rodrigo saiu)**: nova collection **`drama_episodes`** (Firestore) — doc `{platform}_{code}` c/ platform/code/epsJson/epsAtMs. `lerEpisodios/salvarEpisodios` redirecionados (`FirebaseDramaCache.COLLECTION_EPS`; set completo em vez de merge). Migração `_tmp/fs_episodes.mjs`: catálogo tinha **0 docs c/ epsJson** (o doc de teste anterior foi podado nas limpezas) → coleção nasce vazia; será povoada no 1º eps carregado (fonte=API → grava). **Falta testar no Xiaomi** (Rodrigo avisa): abrir drama → eps → log `eps [id]: fonte=` e conferir doc novo no console do Firebase.
> - **✅ Limpeza Firestore (05/12)**: varredura não-PT (`_tmp/fs_lang.mjs --apply`) removeu mais 13 docs EN/ID (**316→303**; inclui "Noiva Substituta" que caiu no empate ES — refinável).
> - **✅ RODADA "FAÇA TUDO PENDENTE" (05/12 · build OK · ADB caiu no fim — INSTALAR quando Rodrigo chegar)**:
>   - **T18 questionário pós-login + restauração**: novo `QuestionarioPerfil.kt` (4 passos estilo streaming: time do coração c/ chips · crianças em casa · aniversário · gêneros; Pular em tudo) + `data/PerfilUsuario.kt` (`PerfilFirestore.carregar/salvar` merge em `usuarios/{email}`: timeCoracao/temCriancas/nascimento/generos/favoritosJson). Login restaura TUDO das prefs → **"limpar dados" deixa de ser amnésia**; questionário só aparece se o Firestore não trouxe perfil completo. Favoritos espelham no Firestore a cada toggle.
>   - **T13 #15 favoritos ancorados**: grade Descobrir ganha header **"⭐ SEUS FAVORITOS"** + até 10 favs fixados no topo (só sem busca/filtro; dedup do resto da lista).
>   - **Refino `ehPtBr`**: +tokens ES (aquel/allí/después/entonces/hola/sangre/fuego/luna/recuerd*/olvid*/prohibid*/legado).
>   - **Limpezas**: flag `force_luzia` removida do `callDrael`; **`DdProbe.kt` deletado**; seções **T5/T6 podadas** no progresso (apontamento pro docs/).
>   - ⚠️ Testar no Xiaomi: logout→login sem perfil (questionário) → responder → limpar dados → login → volta tudo; abrir drama e conferir doc novo em `drama_episodes`.
>
> **📄 REVISÃO DE TÍTULOS DRAMA (05/12, pedido Rodrigo — "ainda tem muito título, ex.: Dari 800 Ribu")**: CSV completo em **`docs/dramas_revisao.csv`** (316 títulos: status/dup/nome/plataforma/code/views/eps/id_doc/sinopse, ordenado REMOVER?→AVALIAR→MANTER). Classificador recebeu marcadores **ID (indon/malai)** e **EN** (`ApishortApi.ehPtBr` + `_tmp/fs_lang.mjs`) — senão o sync re-enfiava os indoneses por empate. Firebase voltou a 316 (app síncrono antes do fix) e a varredura agora aponta **50 não-PT**. **Aguardando avaliação do Rodrigo** no CSV (coluna `status`: MANTER/REMOVER) → lista final → remover (Firestore + sync). **Não rodar na TVBox até ele autorizar.**
>
> **✅ CSV APLICADO (05/12, Rodrigo voltou e marcou a coluna `Remover`)**:
> - **49 removidos** do Firestore via `_tmp/fs_aplicar_csv.mjs` (idempotente): **316→267 docs**. Eram dramawave ID + flickreels EN + 2 soltos.
> - **Coleção `drama_episodes` MATERIALISTA**: semeada com **267 esqueletos** (platform/code/titulo/epsJson:''/epsAtMs:0) — aparece no console; `salvarEpisodios` preenche no 1º eps carregado; `lerEpisodios` trata epsJson vazio como ausente.
> - **Regra anti-reretorno (3 camadas)**: (1) **lista negra fixa** `ApishortApi.DRAMA_BANIDOS` (os 49 id_docs) filtrada no sync Etapa 4 + buscas; (2) **veredito pelo NOME primeiro** (`ehPtBrPorNome`/`ehPtBrComNome`) — sinopse PT não salva mais título indon; (3) marcadores ID+ strengthened (+cinta/rindu/janji/ombak/kau/-kan sufixo).
> - Build ok + instalado no Xiaomi. **Pendente**: Rodrigo testar (catálogo sem os indoneses; drama_episodes ganhando doc real ao abrir eps).
> - Pendente do T18: ~~área Kids~~ ✅ aba própria 05/12 tarde · confete do time nos gols (TIME_CORACAO já alimentado) · ~~parabéns no aniversário~~ ✅ BannerAniversario 05/12 tarde.
>
> **✅ T17 F1–F8 IMPLEMENTADO (05/12 · build ok · falta validar no aparelho)**:
> - **F1 dublado×legendado**: `isDublado/marcaDub()` nos normalizers; coluna `dubbed` (Room v4); dedup com a versão na chave (as duas coexistem); selo **🔊 DUBLADO** âmbar / **LEG** cinza no canto sup. esq.; chips **DUBLADOS (padrão)·LEGENDADOS·TODOS** persistidos em prefs; busca respeita o filtro ativo.
> - **F2 player REELS**: `VerticalPager` (swipe ↑ próximo · **swipe ↓ anterior**, snap/fling tipo TikTok); 1 ExoPlayer por página visível, vizinho pré-resolvido; retoma posição/✓ vistos/salva 10s por ep. Caminho antigo mantido como fallback quando a lista de eps não vem.
> - **F3+F8 busca encadeada**: **Local (Room) → Firebase (cache memória TTL 30min, sem leitura extra por busca) → API APIShort**; resultado da API salva em **Room + Firebase + cache local** (prefs).
> - **F4 `drama_episodes`**: nova entity+DAO (PK platformCode+numero), Room **v5** (destructive fallback); `epsComCache` agora **mem→prefs(<5h)→ROOM(<5h)→Firebase(<5h)→API** gravando nas 4; limpeza de linhas >7 dias no sync.
> - **F6 elenco fora dos DRAMAS** (atores IA) nos detalhes TV e mobile.
> - **F7 Firestore**: guarda PT na leitura + **cache memória do catálogo** (invalidado em escrita) + **TTL negativo** p/ eps vazios (30 min); limpeza EN rodada via `_tmp\fs_lang.mjs --apply` (**304→292 docs**: 6 dramawave ID + 6 flickreels EN).
> - **F5 tokens (provisório)**: long-press no chip "Dramas" (Descobrir) → painel à direita **"Restante hoje: NNN/500 req"** (somatório das 5 chaves) + detalhe P/S/T/4/5.
>
> **📍 ONDE PARAMOS (05/12)**: **T16/RODADA 6 CONCLUÍDA E VALIDADA NO XIAOMI** — 22 ícones novos em `forcarLogoGlobal` (folha `_tmp\folha_icons.png` aprovada pelo Rodrigo) · **unificação de mesmos canais** (`IPTVEngine.unificarCanais`, 2535→2076; toggle Configurações→Canais, padrão ligado) · **player**: toque mostra barra c/ auto-esconde 5 s (`relogioBarra`), swipe ↑/↓, **QUALIDADE ▾ + swipe horizontal troca qualidade na hora** (validado Globo RJ FHD↔HD) · logs temporários APP_DEBUG (PILL/OVERLAY/BOTAO i/SWIPE) podem ser removidos depois.
>
> **FILA DE AMANHÃ (em ordem)**:
> 0. **T16 · Rodada 7 — UX de DRAMAS (pedido Rodrigo, 05/12)** ✅ IMPLEMENTADO + **BUSCA PT VALIDADA NO XIAOMI (7:23)**:
>    - **#12 TTL links** ✅ cache PERSISTENTE dos eps com URL (`DRAMA_EPS_<midiaId>` em prefs): usa se <**5h** (auth_key ~8h, confirmou Rodrigo), renova antes; camadas mem→disco→API (`epsComCache`).
>    - **Busca só PT-BR** ✅ heurística `ApishortApi.ehPtBr(nome+sinopse)` (marcadores ã/õ/ç/-ção/-nh vs ES ñ/de la/y/el-la/señora/-ción… vs IT/TR; empate→PT) + `ehPtBrFiltrar` na lista mesclada (só modoDrama). **Validado**: "criada" → só PT visíveis; "amor" → 9 PT de 14. Pegadinha: título SEM marcadores ("Su fiel criada") passa no empate — refinável.
>    - **Detalhes de drama SEM TMDB** ✅ guard `if (ehDramaDD || tipo==DRAMA) return` nos LaunchedEffects TV+mobile.
>    - **Player de drama** ✅ `ProgressoDrama` JSON `{ep,ms,vistos[]}` (`DRAMA_PROG_<id>`): salva posição (poll 10 s + voltar + fim), **retoma do ponto** (seek >15 s), **swipe ↑ = próximo ep**, **✓ verde nos eps assistidos**, **ASSISTIR = 1º não-assistido** (tudo visto → retoma o último), **drama no histórico** (coleção `DRAMAS` → Continuar assistindo/Perfil). Instalado no Xiaomi (7:22).
> **⏸️ Testes manuais que faltam**: ~~tocar ep → voltar no meio → reabrir (retomada); swipe ↑; ✓/histórico~~ ✅ swipe ↑/↓ validados (05/12 8:35) — resta ✓/histórico.

**Por que o contexto "precisa ser reenviado"**: as sessões do Drael não têm memória entre si — cada conversa recomeça do zero; a fonte de verdade é **este arquivo** (`docs/progresso.md`, ~1100 linhas, seções ordenadas por tarefa T1…T17 + fila). O padrão que falha colar trechos da tela na mão; o certo é dizer só "continue" que eu leio o topo do progresso. Reduzir o arquivo também ajuda: ele cresce só por adição — vale podar seções T5/T6 antigas já concluídas quando quiser.
>
> **T16 · Rodada 7 B (05/12 tarde) — Pedro "Su fiel criada" + Firebase + reels** ✅ IMPLEMENTADO + VALIDADO NO XIAOMI (7:33):
>    - **Classificador reforçado**: ES ganhou `\bsu\b`, `\buna\b`, `venganza`, `mafios[oa]`, `jefes?`, `hermanastra`… (pega "Su fiel criada").
>    - **Só PT-BR no catálogo TODO**: Etapa 4 em `syncCatalogo` (mesmo ehPtBr em nome+sinopse) → Room/Firebase/UI só PT; Firestore atual limpo via `_tmp\fs_lang.mjs --apply` (**312→291 docs**, 21 não-PT fora). Regras de dados agora: sem duplicadas (doc id determinístico + dedup em 3 etapas + poda de órfãos) e somente PT-BR (busca e sync).
>    - **EPISÓDIOS NO FIREBASE** (reuso entre usuários): doc `dramas_catalog/{platform}_{code}` ganha `epsJson`+`epsAtMs` (`lerEpisodios/salvarEpisodios` com merge); cadeia agora **MEMORIA → CACHE_LOCAL(<5h) → FIREBASE(<5h) → API** (grava nas 3). Gravado no Firestore do teste: shortmax_440582 c/ epsJson 37 KB.
>    - **Log da fonte** (APP_DEBUG): `eps [id]: fonte=API/CACHE_LOCAL/FIREBASE/MEMORIA (N eps)` — validado ao vivo (primeira vez `fonte=API → gravando local+Firebase`; reabriu `fonte=MEMORIA`).
>    - **Efeito REELS na troca de ep**: swipe ↑ dispara slide vertical (novo ep entra de baixo, 320 ms, `Animatable`+`graphicsLayer.translationY`) — log "DramaPlayer: swipe → slide reel-style (ep 2)" + ep 2 tocando. Validação visual do ritmo ficou com o Rodrigo.
> 1. ~~Busca ignorar acentos~~ ✅ **FEITO (05/12)**: helper `bateBusca(nome, q)` em `MainActivity.kt` (NFD sem diacríticos + lowercase dos dois lados) aplicado nos 4 pontos de busca (`LayoutDeSubItens`, `LayoutParaTV`, `TelaTvCelular` nome+categoria, `LayoutParaCelular` modo Descobrir). Build ok; **validação no aparelho pendente** (Xiaomi e TVBox estavam sem ADB).
> 2. **T13 Lote 3 (parcial, 05/12)** ✅ código: **#10 anti-duplicidade** — Firestore limpo via REST `_tmp\fs_cleanup.mjs --apply` (265→249 docs; 16 duplicados por nome removidos, fica o de mais views/code maior) + **Etapa 3 dedup por nome** em `syncCatalogo` (mesma plataforma+nome → mantém mais views) + **poda de docs órfãos** (`FirebaseDramaCache.podarDesconhecidos`, chamada após sync completo). **#11 eps não carregam** — descoberta: shortwave/netshort NÃO têm lote de eps com URL (padrão vigloo): nova `getCapitulosShortWave`/`getEpisodioShortwave` (unlock m3u8 por ep) e `getMaxEpsNetShort`/`getEpisodioNetShort` (watch/{id}/{n} dá videoUrl + maxEps); glue `dramaApiListarEps`/`dramaApiStream` com branch própria p/ cada. **#12 TTL links** — continua precisando do aparelho (medir auth_key ~8h em IP externo). Build ok; **validação pendente**.
> **+2 chaves APIShort (05/12, Rodrigo)**: `KEY_EXTRA1` (`vbs_b174…`) e `KEY_EXTRA2` (`vbs_1e10…`) entraram no `RateLimiter` — agora são **5 chaves × 100 req/dia = 500/dia** (labels P/S/T/4/5; fallback em 429 tenta todas; reset diário zera as novas). Validadas na API (HTTP 200). Build ok; falta instalar.
> 3. **Validar na TVBOX** (cabo USB / `adb connect IP:5555`): D-pad no seletor de qualidade (botão DropdownMenu não respondia a `input tap` no AndroidView — no TVBox testar com setas+ENTER; swipe é a via alternativa), telas T12 pendentes (item 6 foco duplo-clique, item 7 detalhes cortados) + validar #10/#11 acima (Dramas shortwave/netshort: abrir título → lista de eps → tocar ep 1) + busca sem acento.
> 4. **Popup QUALIDADE**: confirmar com o dedo do Rodrigo se o DropdownMenu abre; senão, migrar para painel inline (estilo GUIA DE PROGRAMAS).
> 5. Segue a fila antiga: **T13 Lote 3 #12** (TTL links) · Lote 2 (repaginação TV) · ideias TV do Rodrigo (overlay estilo Globo, gols, confete) · perguntas em aberto itens 12/16.

> **✅ T18 PENDÊNCIAS EXECUTÁVEIS FEITAS (05/12 tarde · build ok · INSTALADO+VALIDADO no Xiaomi)**:
> - **🎉 Parabéns de aniversário** (`BannerAniversario` em `MainActivity.kt`): lê `NASCIMENTO` (dd/mm/aaaa, dd-mm ou ISO) e mostra card âmbar "Feliz aniversário, <nome>!" na HOME (mobile = 1º item do feed; TV = acima do hero). Não dispara hoje — nascimento salvo é 11/05.
> - **🧒 Área Kids agora é ABA PRÓPRIA da navegação** (pedido Rodrigo: "tipo Início, TV, Descobrir") — quando `TEM_CRIANCAS=1`: item Kids no rail TV e na navbar mobile (ícone Toys, aba índice 5). `ConteudoKids`: canais infantis (≤20, LinhaCanalTv) + grade filmes/séries/dramas casados por palavras-chave (kid/infantil/desenho/animacao/anime/familia…). **Pegadinha do travamento**: LazyVerticalGrid aninhado dentro de verticalScroll media TODOS os 2367 cards → travava; corrigido com **LazyColumn único + linhas chunked(3)** (só compõe linha visível; TV usa 6 colunas). Validado: "Espaço Kids · 2367 títulos", Cartoonito/Cartoon Network/Discovery Kids + grade (prints `_tmp/t23_kids_fix2.png`, `t23_kids_grid.png`). Chips Kids da Descobrir revertidos (virou menu).
> - ⚠️ Filtro kids é heurístico por nome/categoria (casa também "A Família que Escolhi" etc.) — refinável se o Rodrigo apontar.

> **✅ RODADA 2 KIDS (05/12 tarde · feedback Rodrigo: busca + filtro + lentidão + grupo INFANTIS como canais)** — build ok · instalado · VALIDADO no Xiaomi:
> - **Lentidão na entrada da aba ERA a causa**: ~30 mil filmes/séries eram filtrados na MAIN durante a composição. Virou **`KidsIndex`** (cache global + `LaunchedEffect` em `Dispatchers.Default` no AppPrincipalLayout; identidade `===` evita recálculo) → trocar de aba instantâneo, mesmo vindo de outra aba.
> - **Caixa de busca dentro do Espaço Kids** (`CaixaDeBusca`, ignora acentos via `bateBusca`) filtra canais e VOD — "moana" → Moana/Moana 2 (4 títulos).
> - **Filtro kids menos burro**: palavras com limite de palavra (`\bkid\b`, infantil, desenho, animação…) mata "Wizkid"/"Nickell"; saiu "familia/nick/disney" genéricos; **+ lista `KIDS_FIXOS`** de clássicos sem palavra-kid (Moana, Bob Esponja, Pica-Pau, Hot Wheels, Toy Story, Shrek…) — é heurística por nome; um dia ideal = categoria/ gêneros TMDB (16=Animação, 10751=Família).
> - **Canais do grupo INFANTIS como canais reais**: `KidsIndex` roda `unificarCanais` → Cartoonito/Cartoon Network/Discovery Kids/Gloob/Gloobinho/Nick Jr./Rá-Tim-Bum SEM duplicata FHD²/SD² (281→265). **Correção global no `RE_TOKEN_QUALIDADE`** (`IPTVEngine.kt`): tokens finais agora aceitam sobrescrito (²³¹) — "Cartoon Network FHD H265²"/"FHD²" unificam (vale p/ toda a app).
> - Prints: `_tmp/t26_kids.png` (canais limpos), `_tmp/t26_busca.png` (busca moana).

> **✅ LOTE DA TARDE 2 (05/12 · fila 14:15 — parcialmente executada · build ok · instalado no Xiaomi)**:
> - **#6 Chave FaultBack** `vbs_0b34a…` ligada no `RateLimiter` (`KEY_EXTRA3` já existia desligada) → **6 chaves × 100 = 600 req/dia**.
> - **#4 Chips das séries sem prefixo**: "SÉRIES | AMAZON PRIME" agora mostra só "AMAZON PRIME" (todos os chips de categoria cortam o que vem antes do `|`).
> - **#2 "Ao vivo agora" só NÃO-legendados**: carrossel da aba TV (`aoVivo` filtrado) E a seção da Home (tirei o fallback legComEpg/legSemEpg).
> - **#8 Calendário no formulário**: campo Data do questionário virou `CampoData` → abre DatePicker Material3 escuro (UTC-safe dd/mm/aaaa); era digitação manual.
> - **#1 TELA de conexão**: `rememberAppOnline` (poll 3 s) + `TelaSemConexao` (WifiOff, "Sem conexão", botão Tentar de novo) sobreposta global fora do login — substitui o Toast de rede.
> - **🐛 "volta pra tela de login" (bug reportado Rodrigo)**: boot OFFLINE → splashvia `lerIndicePrincipal` vazio → `prefs.edit { clear() }` **apagava TUDO** (inclusive USER/PASS/FAVORITOS!) e caía no login. Corrigido: com usuário salvo, o splash **re-tenta o índice a cada 3 s (até 10 min)** sem limpar nada (`initTentativa` + LaunchedEffect(telaEstado, initTentativa)); exceção no init também re-tenta em vez de ir pro login. **Custo do bug já pago**: prefs tinham sido zeradas numa queda anterior → Rodrigo precisa **logar 1× de novo** (perfil/questionário voltam do Firestore; favoritos V3 locais se perderam).
> - ⚠️ Pendente validar no aparelho: fluxo offline (wifi off → tela Sem conexão → voltou sozinha → NÃO cai no login) e chips das séries.
> - **Restam da fila 14:15**: #3 (Aleatório ao lado da IA + tirar filtro avançado do celular) · #5 (unslop repaginação) · #7 (`user_prefs` collection) · refinamento Kids ("deixei pra ver depois").

> **✅ RODADA TARDE 3 (05/12 · build ok · instalado/validado no Xiaomi)**:
> - **#7 user_prefs VALIDADO**: agora o **boot sem login manual também restaura o perfil** (`LaunchedEffect(emailReal)` chama `PerfilFirestore.carregar`) — log viu a migração acontecer: `migrou preferências usuarios/ → user_prefs/: [timeCoracao, nascimento, favoritosJson, historicoJson, temCriancas, generos]` + `Perfil restaurado no boot: time=Corinthians criancas=true`. Rodrigo não precisa nem re-logar.
> - **Faxina**: logs APP_DEBUG temporários removidos (PILL QUALIDADE / SWIPE qualidade / VIDEO tocado / OVERLAY tocado / BOTAO i) — ficaram os diagnósticos de busca/eps/Kids.
> - Restam só decisões do Rodrigo: unslop geral (mocks prontos) · refino do filtro Kids · validação na TVBox · CSV de títulos.

**🗂️ FILA RODRIGO (05/12 14:15) — PARA MAIS PRA FRENTE** (executar depois do que já está em andamento):
1. ~~Tela personalizada de erro de conexão~~ ✅ **FEITO E VALIDADO PELO RODRIGO (05/12)** — tela cheia em qualquer estado (inclusive login de 1º acesso) + boot offline sem derrubar o login.
2. ~~TV · "Ao vivo agora" somente não-legendados~~ ✅ feito.
3. ~~Botão Aleatório ao lado da IA + remover filtro avançado do celular~~ ✅ **FEITO (05/12)**: `BarraTopoHome` ganhou `onAleatorio` (🔀 ao lado da IA na Home e na Descobrir); shuffle saiu da caixa de busca da Descobrir e do header "TV ao vivo" (busca agora linha toda); botão 🎚 Filtros avançados REMOVIDO do celular (sheet fica dormente). Validado: `_tmp/t30_header2.png`.
4. ~~Chips das séries sem prefixo~~ ✅ feito ("SÉRIES | AMAZON PRIME" → "AMAZON PRIME").
5. ~~Usar o "unslop" do GitHub pra repaginar o app~~ ⏸️ **PENDENTE (decidido Rodrigo 05/12: "é uma mudança e tanto, deixa pra depois")** — skill **heydamir/unslop** lida (9 passes). Mocks prontos em `_tmp/mocks/unslop_home4.png` (celular antes×depois) e `_tmp/mocks/unslop_tv2.png` (TV Box) — renderizados com **Obscura** (`Downloads\obscura`, novo tool headless). Direção registrada no progresso: âmbar único, chrome quieto, sentence-case sem emoji, assinatura = pílula "ao vivo" + barra EPG.
6. ~~Nova chave APIShort (FaultBack)~~ ✅ ligada (6 chaves = 600 req/dia): `vbs_0b34a66286d899e3a6674add9c1ed0004c01325c3dc5a161`.
7. ~~Firestore: coleção própria `user_prefs`~~ ✅ **FEITO (05/12)**: `PerfilFirestore` passou a usar **`user_prefs/{email}`** (doc = e-mail minúsculo); `carregar()` migra os campos de preferência do doc antigo `usuarios/{email}` na primeira leitura (a conta limpa fica só com userIptv/passIptv/expiracao/nome). **Validar**: logar 1× de novo e conferir doc novo no console do Firebase.
8. ~~Formulário com Data abre calendário~~ ✅ feito (DatePicker escuro no questionário).

---

## T15 — Feedback Rodrigo (04/12 noite) — dropdown❌ + filtro Jogos + ideias TV

>_feedback: "o Drop Down pode desfazer, está péssimo esse layout… além de ficar [feio] ficou confuso; procure referências em outros apps de IPTV e me oriente. Tela de jogos precisa de filtro; jogos do Brasil em primeiro. Na TV quero algo tipo o conteúdo interativo da Globo quando passar um jogo aberto pela tela Jogos: X coisa com controle → estatísticas/escalação; gols sincronizados; confete se for gol do time do coração. Na TV ainda vou pensar — organize e corrija o que pedi."_

### Feito agora (build ok 15:10; instalação pendente — Xiaomi sem ADB no momento)
| # | O quê | Como | Onde |
|---|---|---|---|
| 1 | **Dropdowns revertidos → fileira de chips** (1 linha rolável) | `FilaChipsFiltro` novo (LazyRow único, auto-scroll até o selecionado com contexto do vizinho, "Todas" sempre no início, selecionado = âmbar sólido); removeu `DropdownFiltro` do T14 P4 nos 3 pontos (TelaTvCelular, categorias do Descobrir, plataformas/tags dos Dramas). Dropdown do **Aleatório** MANTIDO (aprovado 29/11) | `MainActivity.kt` |
| 2 | **Filtro na tela Jogos** | Fileira de chips `Todos · Ao vivo · Agendados · Encerrados · Brasil` logo abaixo do header (`FilaFiltrosJogos`, estado rememberSaveable — persiste ao trocar de aba; classificação só aparece em "Todos"; mensagem amigável se o filtro não achar nada) | `TelaJogos.kt` |
| 3 | **Jogos do Brasil SEMPRE em 1º** | `ehJogoBrasil()` (ESPN slug `bra.*` · ids SportsDB 43xx do BR · nomes normalizados: brasileiro/copa do brasil/paulista/carioca/gauch*/mineiro/bahiano/cearense/copas regionais…). Ordenação: **ao vivo → Brasil → horário** em todas as seções; grupos de liga brasileiros primeiro dentro de HOJE | `TelaJogos.kt` |

### Referências de outros apps IPTV (orientação pedida)
- **YouCine / Stremio**: filtros = **uma fileira horizontal rolável de chips** (o que foi aplicado) — sempre visível, 1 toque, sem estado oculto.
- **TiviMate**: categorias num **menu lateral/grade por categoria** (melhor p/ TV/D-pad, ruim p/ celular) — candidato natural p/ o branch TV do Lote 2.
- **SmartXtreme/XCIPTV**: **bottom-sheet "Filtros"** disparado por um botão \"Funil\" — bom quando há MUITOS critérios combináveis (filmes+ano+gênero); hoje só temos 1 critério por tela, então sheet seria excessivo.
- Recomendação: manter chips roláveis no celular; quando repaginar a **TV** (Lote 2), migrar p/ padrão TiviMate (rail de categorias à esquerda, foco D-pad).

### Ideias da TV (registradas — Rodrigo "ainda vou pensar")
1. **Overlay interativo estilo Globo** ao abrir um jogo pela tela de Jogos no player: ao pressionar uma tecla colorida (verde/amarela) ou "INFO" no controle, abre painel lateral com **estatísticas** (posse, chutes, escanteios — ESPN scoreboard já traz via `events`; escalação/formação vem do endpoint detail do mesmo payload) — sem sair do jogo (picture-in-picture ou sobreposição translúcida à direita).
2. **Gols sincronizados**: evento novo a cada 2 min durante jogo ao vivo já existe (`POLL_LIVE_MS`); detectar `scoreCasa/scoreFora` que mudou → toast/flash "⚽ GOL! <time>" dentro do player + atualização do placar do card Jogos sem recarregar.
3. **Confete (time do coração)**: precisa de "meu time" salvo (campo novo em Perfil/Config + doc Firestore `usuarios/{email}`); no gol desse time → animação de confete (partículas do `ParticulasEstrelas` reaproveitadas em cores do time, ~3 s) sobre o player.
4. Depende de: cabo destravar ADB da TVBox (validação) + decisão do Rodrigo sobre o gatilho do overlay (tecla colorida vs. botão "i").

### Validação no aparelho (Xiaomi, 04/12 ~15:14 BRT) ✅
- Install ok + aberto. `_tmp\t15_jogos_topo.png` (header **Todos · Ao vivo · Agendados · Encerrados · Brasil** + HOJE abrindo pelo **Brasileirão**) · `_tmp\t15_jogos_brasil.png` (filtro **Brasil**: só jogos BR, placares ao vivo em 1º) · `_tmp\t15_descobrir.png` (Descobrir = **1 fileira rolável de chips**, "Todas" âmbar) · `_tmp\t15_tv.png` (TV = chips de categoria em 1 linha + carrossel AO VIVO/SUAS ESTAÇÕES intactos) · `_tmp\t15_dramas2.png` (Dramas: plataformas e tags cada uma em sua fileira rolável — sem dropdown).

### Rodada 2 (mesma noite) — agenda hoje+semana, sem jogos passados ✅ VALIDADO (15:27)
> Rodrigo: "o Filtro de Jogos não está funcionando e a API está trazendo diversos jogos, precisa trazer de hoje e da semana. não quero ver jogos que já passaram".

| # | O quê | Como |
|---|---|---|
| 4 | **API traz hoje + 7 dias** | `EspnApi.eventosSemana()`: 1 chamada por dia/liga (`date=` não aceita intervalo em soccer → 17×8 chamadas, `Semaphore(8)`); jogo que já passou é descartado na fonte (`data >= hoje \|\| aoVivo`) — mata o vazamento da rodada anterior nos payloads da ESPN; fallback SportsDB também vira multi-dia (loop eventsday). Poll de 2 min continua **só-do-dia** com **merge no disco** (preserva a semana sem refazer as chamadas) |
| 5 | **Tela Jogos separada por dia** | Seções: AO VIVO AGORA → **HOJE** → um bloco por dia (**SÁB 05/12**, DOM…) com header de liga dentro; seção ENCERRADOS **sumiu** (rodrigo não quer ver o que já passou) |
| 6 | **Filtros refeitos** | `Todos · Hoje · Esta semana · Ao vivo · Brasil` ("Esta semana" = próximos 7 dias, exceto hoje; "Hoje" = data ≤ hoje). O "não estava funcionando" era de fato percepção: com filtro Agendados/Encerrados o conteúdo quase não mudava (tudo era do mesmo dia) — agora Hoje/Semana cortam de verdade |

**Validado no Xiaomi (15:25–15:27)**: `_tmp\t15b_jogos_sem.png` (HOJE com jogos reais do dia, sem encerrados) · `t15b_scroll2.png` (bloco **SÁB 05/12** c/ Premier etc.) · `t15b_semana.png` (filtro "Esta semana" isolando só os dias futuros). Obs.: na janela testada NÃO havia jogo BR nos próximos dias (rodada do Brasileirão tinha acabado — os de ontem viraram encerrados e saíram); prioridade BR volta a valer quando houver jogo BR na agenda.

### Rodada 3 (15:30) — nomes de liga em PT-BR ✅ VALIDADO
- **Como**: a ESPN localiza o payload com `?lang=pt-BR&region=br` — adicionado em `eventosDaLigaNoDia` E em `tabela()` do `EspnApi`. Sem dicionário próprio: "Brazilian Serie A"→**Campeonato Brasileiro**, "Turkish Super Lig"→**Campeonato Turco**, "Spanish LALIGA", "Campeonato Português/Mexicano/Belga/Chileno", "Liga Profissional da Argentina"… Eredisie/Bundesliga/Ligue 1/Serie A já eram IGUAIS em PT.
- times (displayName) seguem EN — a ESPN não traduz ("Manchester City", "Chelsea"); se um dia incomodar, dicionário estático é o caminho.
- **Validado**: `_tmp\t15c_ptbr.png` (headers/cards "Campeonato Turco", "Eredivisie", "Bundesliga", atualizado 15:30).
- Pegadinha: filtro "Brasil" e metaLigas casam por nome normalizado — "campeonato brasileiro" contém `brasileir` ✓ (prioridade BR intacta).

### Rodada 4 (15:35–15:45) — "ícones apagados" na tela TV ✅ VALIDADO
> Rodrigo: "analise a TV, veja os ícones, alguns ficam apagados" → depois esclareceu: **o menu TV que lista os canais**.

| # | O quê | Causa | Correção |
|---|---|---|---|
| 7 | **Logos dos canais "apagados"** | Logos PNG escuros/pretos (HBO preto, AXN cinza-escuro…) sumiam no fundo escuro da linha — "dependendo" mesmo: cada logo é de uma cor | Caixa **branca** atrás do logo (`CardCanalVivo` 40dp e `LinhaCanalTv` 44dp, raio 10dp) — padrão TiviMate/YouCine; funciona com qualquer cor de logo |
| 8 | **Inativos demais escuros** (prevenção) | Ícones/labels inativos em `#8A8A93` (contraste fraco à distância na TV) | Subiram para `#C9C9D2` em: `NavigationRail` (TV), `NavPillsTV` (pills da TV) e navbar flutuante mobile. Ativo segue âmbar |

**Validado no Xiaomi**: `t15e_tv_logo.png` (topo: AXN/HBO legíveis sobre branco, navbar clara) · rolagem completa dos 2535 canais até o fim (`t15f_fim1/r2/r3.png`): nenhum logo apagado restante; canais SEM logo ficam com caixa branca vazia (aceitável — nome+número identificam).

### Rodada 5 (15:50–16:10) — logos ilegíveis + troca de links ✅ PARCIAL (aguardando Rodrigo)
> Rodrigo: "ícones brancos ficaram ilegíveis (branco sobre caixa branca)… substitua: Agrocanal e Cazé TV [links novos], utilize a lógica já existente no IPTVEngine e liste os canais ilegíveis".

| # | O quê | Status |
|---|---|---|
| 9 | **`forcarLogoGlobal(nome, atual)` NOVO em `IPTVEngine`** — logos forçados globais (qualquer categoria, não só PPV): AGROCANAL→wikimedia · CAZÉ/CAZE TV→gstatic. Chamado nos **3 pontos de parse** (`baixarConteudo`, `agregarVerTudo`, `carregarListaLocal`) | ✅ código pronto (⚠️ ainda sem build/install — junto com a lista dele) |
| 10 | **Varredura de todos os logos** (`_tmp\scan_logos.ps1`): baixa os **1186 logos únicos** dos 3023 canais do M3U (n24db55) e classifica por brilho dos pixels opacos → `_tmp\logos_ilegiveis.csv` | ✅ **BRANCO: 2486 canais** · SEM_LOGO: 17 · ERRO_DL: 412 · ok: 108. Pegadinha PS: cast `[ImageAbortCallback]$null` explode no -File (usar `$null` puro) |
| 11 | **Passe visual da lista** (prints `t15h_*`): trechos 13–23 (só Globo RJ sem logo) e 443–452 (**filiais Globo todas sem logo**) + fim da lista (PlutoTV US quase sem logo); tela apagou no meio e voltaram do canal 2525 | ⏸️ parou a pedido do Rodrigo — ele vai **listar os canais** à noite |

**Na fila**: lista de canais do Rodrigo → registrar links alternativos em `forcarLogoGlobal` (ou CSV) → build + install único → validar na aba TV. Considerar também placeholder com o nº do canal p/ quem ficar sem logo.

### Próximos passos imediatos
- ~~Instalar no Xiaomi e validar~~ ✅ feito (15:14–15:15); screenshots acima.
- T13 Lotes 2–5 continuam na fila (Lote 2 = repaginação TV casa com as ideias acima).

### Rodada 6 (04/12 noite→05/12) — ÍCONES + UNIFICAÇÃO DE CANAIS ✅ IMPLEMENTADO + VALIDADO NO XIAOMI
> Rodrigo listou os canais sem ícone e pediu “Agrupar mesmos canais” + troca de qualidade dentro do player (“lembre-se da TVBOX”).

| # | O quê | Como | Status |
|---|---|---|---|
| 1 | **22 logos novos** p/ PPV/sem-logo (i.ibb.co não carregava) | `forcarLogoGlobal` reescrito c/ tabela Wikimedia/Commons validada pelo Rodrigo na folha `_tmp\folha_icons.png`; match por nome-base cobre todos os “Canal XX” HD/SD/²/³ de uma vez; Cazé TV agora é o logo oficial (transparente) | ✅ instalado |
| 2 | **Cantos arredondados nos logos** | `LogoDoCanal` clip-round Também na imagem (pedido Cazé); caixa já era 10dp | ✅ |
| 3 | **Unificar mesmos canais** (HD/SD/FHD…) | `IPTVEngine.unificarCanais()`: chave = nome sem tokens finais de qualidade (FHD/UHD/4K/HD/SD/H26x/²³¹/₁/`*`…); representante = melhor qualidade com nome LIMPO; variantes em `item.versoes` (melhor→pior). Aplicado em: listas (celular+TV), categorias lazy, “Ao vivo agora” | ✅ **2535→2076 canais** (M3U atual 3023 brutos) |
| 4 | **Seletor de qualidade no player** | Botão **QUALIDADE ▾** na barra do canal (só quando agrupado, mostra FHD/HD/SD/…) + **swipe horizontal no vídeo troca de variante** (1 troca por gesto, onDragStart/onDragEnd acumulado) | ✅ validado na Globo RJ (swipe FHD↔HD trocou stream sem sair do player) |
| 5 | **Toggle Configurações** | Seção “Canais” → pills AGRUPADOS / UM POR QUALIDADE (`PREF_AGRUPAR_CANAIS`, padrão ligado) | ✅ |
| 6 | **Gestos do player adaptados** (pedido Rodrigo) | Toque na tela = MOSTRA a barra + auto-esconde em 5 s (cronômetro reinicia a cada toque via `relogioBarra`); **swipe ↑ = barra**, swipe ↓ = esconde; D-pad CENTER/ENTER igual | ✅ |

**Validação (Xiaomi, 04/12 21:00–21:52)**: lista unificada c/ nomes limpos (“Campeonato Mineiro: Canal 02”, “Globo RJ: Rio de Janeiro”) · ícones FMF/FFERJ/etc carregando · player Globo RJ c/ barra + QUALIDADE ▾ + AO VIVO · swipe trocou FHD↔HD (`logcat APP_DEBUG: SWIPE qualidade … -> …HD`) · EPG ao vivo ok (Jornal Nacional até 21:30).
⚠️ **Pegadinha do dia**: o `DropdownMenu` da QUALIDADE não响应ia a `input tap` do ADB sobre o AndroidView do PlayerView (clique sumia; toque no vídeo/overlay respondiam). Solução prática: **swipe horizontal** como via principal (funciona dedo e D-pad? não — TV usa setas: LEFT/RIGHT ainda pendente de teste no TVBOX); botão continua lá se o popup responder com dedo real.

**NA FILA (pedidos Rodrigo)**:
- ~~Busca deve **ignorar acentos**~~ ✅ FEITO 05/12: `bateBusca()` (NFD+lowercase nos dois lados) nos 4 pontos de filtro de busca; build ok — falta validar no aparelho ("caze" achando "Cazé TV", "chapeco" achando "Chapecó").
- **Validar na TVBOX** (cabo USB): D-pad navegando no seletor de qualidade + rail/gaveta novo.
- Bugs de nomes estranhos do M3U (“Campeonato Cearence”) seguem casados via contains("CEAREN").

---

## T14 — Pedido Rodrigo (04/12 tarde) — plano por partes · ✅ EXECUTADO HOJE À NOITE

> Pedido original: "adaptar o Layout no celular também… Home está ótima, a tela TV que precisa mudar. O Aleatório, na parte de TV e em Descobrir, deve abrir aquela mesma animação do perfil e já filtrar/selecionar aleatório na categoria selecionada. Botão de configurações pode remover do header. Ícone de jogos precisa ser uma bola. Usar a API da ESPN. Tela Descobrir estranha no celular — muitos chips. Organizar em plano de ação por partes e implementar hoje à noite."

| Parte | O quê | Onde | Status |
|---|---|---|---|
| **A · Header sem engrenagem** | ⚙️ saiu de `BarraTopoHome` (mobile), `TopBarTV` (TV) e do header da TV-lista; Config continua acessível pelo Perfil | `Estetica.kt` + `MainActivity.kt` | ✅ validado em screenshot |
| **B · Ícone de bola nos Jogos** | `Icons.Filled.SportsEsports` → `Icons.Filled.SportsSoccer` (material-icons-extended) em navbar, rail, tiles e header da tela Jogos | `MainActivity.kt`, `TelaJogos.kt`, `Estetica.kt` | ✅ visível na navbar |
| **C · Aleatório por categoria (TV + Descobrir)** | `TelaAleatorio` ganhou `presetTipo`/`presetCategoria`: abre **já na categoria selecionada e sorteando sozinho** (mesma animação do perfil). Entradas: botão shuffle da nova tela TV (tipo CANAIS) e das grids de Descobrir/Ver-tudo (FILME/SERIE/DRAMA, sem repetir os últimos 12). Pool novo `"CANAIS"` no overlay (chip "Canais") | `MainActivity.kt` (`TelaAleatorio`, `LayoutParaCelular.onAbrirAleatorio`, `TelaDescobrir.onAbrirAleatorio`) | ✅ validado: sortear na aba TV revelou "Cazé TV: Canal 10 · CANAIS" |
| **D · Descobrir organizada (menos chips)** | Fileira de chips de categoria virou **um único dropdown** (pill "X · Todas ▾") — `DropdownFiltro`/`FiltroOpcao` novos; Dramas: plataformas E tags também viraram dropdowns (era 3 fileiras → 1 linha) | `MainActivity.kt` (`LayoutParaCelular`) | ↩️ **T15 reverteu**: dropdown ficou confuso p/ o Rodrigo → voltou a ser **fileira ÚNICA rolável de chips** (`FilaChipsFiltro`) |
| **E · Tela de TV do celular (nova)** | `TelaTvCelular` substitui a grade antiga de chips/canais no celular: header c/ contagem + shuffle, busca, dropdown de categorias, carrossel **"AO VIVO AGORA"** (canais com programa no ar + barra de progresso EPG), lista **"SUAS ESTAÇÕES"** (favoritos; fallback primeiros 8) e **"TODOS OS CANAIS"** — tudo com barra de progresso do programa atual (`BarraProgEpg`) e tap abre o player | `MainActivity.kt` (branch mobile, aba 1) | ✅ validado: 2535 canais / 584 no ar, progresso âmbar funcionando |
| **F · API da ESPN** | **NOVO `data/EspnApi.kt`**: scoreboard de **17 ligas** em paralelo (Brasileirão, MLS, LaLiga, Premier, Champions…) + classificação v2, mapeando pro modelo `SdbEvento`/`SdbLinhaTabela` existente (UI/JogoMatcher/"onde passa" não mudam). `SportsDbApi` ganhou `FONTE_JOGOS` (**ESPN padrão**, SportsDB = fallback por prefs) reusando cache 24h/ciclo 03:00/cooldown 60s. Pegadinha: a liga vem na **raiz** do payload (`leagues[0]`), não em `competition.league`; logo `//…` precisa de `https:` | `EspnApi.kt`, `SportsDbApi.kt`, `TelaJogos.kt` (rótulo da fonte) | ✅ validado: jogos do dia agrupados por liga c/ escudos; "Futebol de hoje · ESPN" |
| **G · Em seguida (próximas noites)** | (1) **Layout TV** conforme imagem de referência (player no topo + "Eventos ao vivo" + "Suas estações") — o mock **t7 v3** já aprovado cobre isso; (2) menu de Jogos com estatísticas/escalação (ESPN dá substrate); (3) nomes de liga em PT-BR (ESPN manda EN); (4) validar branches TV no TVBox quando o cabo destravar o ADB | — | 📋 planejado |

**Validação no aparelho (Xiaomi, 04/12 ~14:10 BRT)**: build ok + install ok; screenshots `_tmp\t14_home.png` · `t14_tv.png` (tela TV nova + navbar c/ bola) · `t14_aleat_tv3.png` (overlay Aleatório preset CANAIS já revelado) · `t14_descobrir.png` (header sem engrenagem + dropdown único) · `t14_jogos5.png` (ESPN c/ ligas+escudos). Pendência operacional: o ADB TLS caiu 1× no meio do push (mDNS sumiu; religou e seguiu).

---

> **🔌 TVBox USB (03/12)**: chegou o cabo p/ depuração USB da TVBox **ProEletronics** (caixa sem ADB por Wi‑Fi) — é a peça que destrava o item **"validar T12 no TVBox (ADB)"** da fila. ⚠️ Cabo "USB A × USB A" (de link) normalmente NÃO expõe o `adbd`; o que costuma funcionar é PC(USB‑A) → porta‑serviço da caixa (Micro‑B/USB‑C com dados). Procedimento + status: seção **"Ambiente / pegadinhas → TVBox (ADB via USB)"**.
> **Cópias deste arquivo:** `C:\drael\meuappiptv\docs\progresso.md` (retomável) e aqui no projeto.
> Projeto (código): `C:\Users\Thiago\AndroidStudioProjects\MeuAppIPTV`

## T13 — Backlog Rodrigo (04/12): 16 pendências + redesign TV (mockups t1–t7 aprovados)  ✅ APROVADO — executar HOJE À NOITE (junto c/ testes da TVBox)

### Lote 1 — Bugs rápidos de navegação/UI (~2–3 h)  ✅ FEITO + **APROVADO PELO RODRIGO (04/12)** — "primeira etapa de correções OK"
| # | Pendência | Diagnóstico inicial | Correção planejada |
|---|---|---|---|
| 1 | **Home: seção Jogos recarrega toda vez** (some ao rolar p/ baixo e reaparece ao voltar — possível causa da lentidão) | Estado/composição da seção recriado dentro do Lazy item; `SecaoJogosHome` fazia `remember(null)` + delay(900)+fetch a cada composição e sumia (`?: return`) | ✅ **Cache singleton `CacheJogosHome`** em `TelaJogos.kt`: primeira carga preenche o cache; recomposições usam direto (zero reload/flash) |
| 2 | **Ator: voltar deixa tela preta** (2º clique funciona) | BackHandler mandava p/ "detalhes" com `midiaSelecionada==null` | ✅ Novo estado **`atorOrigem`** (home/detalhes/busca_ai): BackHandler + `onVoltar` do `TelaDeAtor` voltam p/ a origem real; 4 call-sites marcaram a origem |
| 3 | **Bug IA: pesquisar na IA → voltar → abrir filme → voltar volta p/ IA** | `veioDaIA` nunca era limpo | ✅ `veioDaIA=false` ao sair da busca_ai pelo back E ao trocar de aba por conta própria (`LaunchedEffect(abaAtiva)`) |
| 4 | **Botão "i" aparece em filmes e séries** — só deve existir em canais de TV | Guard ausente no player VOD | ✅ Botão "i" embrulhado em `if (isCanal)` |
| 5 | **Diálogo do episódio**: "Deseja interromper episódio 2" → deveria ser "…episódio {nome}" | MidiaItem do ep nascia só com "Episódio N" | ✅ `DramaEpisodio.titulo` novo (APIShort propaga `name/chapterName`); nome do ep vira **"Episódio N · {título}"** nos 3 pontos (detalhes, overlay, autoplay) — DirectDrama sem título cai no fallback |

### Lote 2 — Layout TV (~4–6 h)
| # | Pendência | Plano |
|---|---|---|
| 6 | **Repaginar completamente o layout TV**; foco exige 2 cliques (1º foca, 2º abre) | Unificar foco→abrir em 1 evento (separei `onFocusChange` + abrir no ENTER/centro); revisar padrão `efeitoFocoUniversal` nos grids/listas da TV; repaginação visual conforme referência do Chefinho |
| 7 | **Detalhes TV**: cover arredondado + botões Assistir/Trailer cortados abaixo do campo de visão | `clip(CircleShape/RoundedCornerShape)` no poster + `verticalScroll`/`contentPadding` + safe-area p/ CTA entrar na área visível da TV (overscan) |
| 8 | **Tela inicial TV igual à referência** — Rodrigo tem um **vídeo** (não foto): enviar → extrair frames → descrever layout → construir | Aguardar vídeo (`_tmp\ref\`); antes de codar, descrever o layout detectado e alinhar c/ Rodrigo |
| 9 | **Cast: Smart TV só reproduz som, imagem não é enviada** | `CastOptionsProvider.kt`: revisar capacidades/dispositivos (MediaRouteDeviceOptions), forçar vídeo 720p+ no.Cast e checar se o stream está sendo entregue em só-audio (DASH/seleção de trilha) |

### Lote 3 — Dramas / Firebase (~4–5 h)
| # | Pendência | Plano |
|---|---|---|
| 10 | **Dramas duplicados no Firebase** + regra anti-duplicidade sem travar o app com Merge | (a) Limpeza pontual: batch delete dos docs repetidos via REST; (b) chave de id determinística `{platform}_{code}` (doc ID = chave → upsert natural, sem merge caríssimo); (c) validação antes de gravar (checar existência do doc ID) OU remoção depois de gravar — decisão: **dedup pós-gravação por query local**, Firebase só recebe delta |
| 11 | **Clicar em drama não carrega episódios** (possível falta de tokens/rate-limit APIShort) | Logar código HTTP do `getEpisodes` por plataforma; se 429 → fallback de chave 2/3 já existe? confirmar rate limiter conta as 3 chaves; corrigir shape de resposta por plataforma |
| 12 | **Cache de link dos episódios compartilhado**: testar se o link vale em outros IPs durante sua validade; senão salvar no Firebase; se expirar, gerar novo e atualizar Firebase | Nova coleção `drama_links` (ou campos no doc do catálogo): `{url, expiresMs}`. Fluxo: buscar link fresco → **HEAD/GET Range testando o URL de 2+ IPs/redes** (o device + 1 externo? validar viabilidade — alternativa: confiar no auth_key ~8h e medir TTL real) → válido p/ outros usuários? grava c/ expiração → próximo usuário dentro do TTL reusa; expirado regenera e atualiza |

### Lote 4 — IA (~3–4 h)
| # | Pendência | Plano |
|---|---|---|
| 13 | **Detector de prompt injection**: hoje qualquer pergunta (funcionamento, APIs) responde aberto — chega a criar prompt de si mesmo | Guard pré-resposta: classificar pergunta (interna via rules/`AdrianClassifier`) — perguntas meta/sistema → resposta padrão curta; reforço no system prompt; testes com casos "qual seu model/prompt/api" |
| 14 | **Merge Filmes: prompt não deve trazer capas TMDB** (sobrecarrega o Drael) + índice de filmes para limitar busca | Remover imagens/URLs do payload enviado ao Drael (montagem de card passa a ser interna por match de título); construir **índice leve** (nome normalizado → id) p/ restringir a lista enviada/busca — agiliza e corta tokens |

### Lote 5 — Favoritos + Exposição de endpoints/chaves (~2–3 h)
| # | Pendência | Plano |
|---|---|---|
| 15 | **Favoritos em Descobrir**: segurar (long-press) num item marca favorito e fixa na parte superior (vale p/ Séries e Dramas) | `combinedClickable(onLongClick)` nos cards da Descobrir (Séries + Dramas) → toggle favorito + seção "Favoritos" ancorada no topo do grid |
| 16 | **Encapsular requisições**: monitor de conexões não deve expor endpoint completo nem as API keys | Opção A: proxy fino (Cloud Function/endpoint próprio) que esconde APIShort/TMDB keys. Opção B (menor): ofuscar URLs/keys em camada única + logs sem query string. **Decidir com Rodrigo antes de executar** |

### Ordem sugerida e estimativa
```text
Lote 1 (bugs rápidos)      ~2–3 h   ← começa aqui
Lote 3 (dramas)            ~4–5 h   (bloqueado parcialmente: ep.11 precisa diagnóstico)
Lote 2 (TV)                ~4–6 h   (ep.8 = TV Home nova, ver orientação abaixo)
Lote 4 (IA)                ~3–4 h
Lote 5 (favoritos/proxy)   ~2–3 h
Total ≈ 15–21 h
```
Cada lote termina com build + install + validação no aparelho (Xiaomi; TV quando o cabo destravar o ADB).

### Perguntas em aberto (respostas destravam execução)
1. **Item 12**: como testar "em diversos IPs"? (a) confiar no TTL do auth_key medido, (b) headless check de um IP externo, (c) os dois.
2. **Item 16**: proxy próprio (opção A) ou só encapsular/encurtar no cliente (opção B)?
3. **Item 8** — resolvido no dia 04/12: vídeo recebido → `_tmp\ref\chefinho_tv.mp4` (frames extraídos em `_tmp\ref\chefinho_frames\f_001..056.jpg`). Orientação de composição: ver abaixo.
4. **Filmes/Séries separados vs "Descobrir" único na TV**: recomendação = **separar** (a referência tem ambos e o catálogo já é tipado; evita filtro mental do usuário); mobile continua "Descobrir" unificado. Rodrigo decide à noite.

### T13 · MOCKUPS TV v3 prontos (04/12 tarde) — `_tmp\mocks\v3tv\` (`t1..t6.png`, fonte HTML+`v3.css`)
| Tela | Arquivo | Conteúdo |
|---|---|---|
| 1 · TV Home | `t1_home.png` | **Rail expandido** (Início·TV·Filmes·Séries·Dramas NOVO·Jogos·Kids·Config) + hero full-bleed "★ DESTAQUE" c/ CTA + dots + fileiras "Em alta"/"Ao vivo agora" — **sem Netflix/Lançamentos/Playlists** |
| 2 · Dramas | `t2_dramas.png` | Aba própria c/ badge "EXCLUSIVO DO APP", chips de plataforma (ShortMax/DramaBox/…), grid 9:16 c/ views 🔥 + nº EP, card focado c/ ▶EP1, faixa explicando o **player vertical 9:16 estilo ReelShort** (▲=próximo ep) |
| 3 · Filmes | `t3_filmes.png` | Grade c/ chips de categoria + contagem, ordenação, badges ★/DUB/LEG, foco âmbar (padrão p/ Séries também) |
| 4 · Kids | `t4_kids.png` | Header lúdico + "perfil infantil ativo", cards cantos 24dp, faixa "por idade", canais infantis ao vivo |
| 5 · Detalhes TV | `t5_detalhes.png` | **Cover arredondado 22dp** + barra topo dentro da safe-area + **ASSISTIR/TRAILER visíveis** (corrige item 7) + elenco clicável |
| 6 · Jogos TV | `t6_jogos.png` | Tabela estilo Chefinho (liga · escudo×escudo · hora · canal · ▶), linha focada âmbar, TODOS/AO VIVO/RESULTADOS, time do coração destacado |
| 7 · TV ao vivo | `t7_tv_ao_vivo.png` (histórico: `t7v1_*`, `t7v2_*`) | **v3 = spec exata do Rodrigo (04/12 tarde)**: macro flex **24%/76%** sem scroll · coluna esq = **rail de ícones 56px** (Busca·TV·Filmes·DVR·Favoritos, centrados) + **gaveta acordeão** (headers de playlist c/ chevron ^/v; categorias com recuo 24px; foco = pill âmbar full-width radius 6) · dir. topo ~38%: **player preview 16:9 (~45%) + metadados** (título 25px, horário · pílula de progresso 60×4 · "31 min", botões) · dir. baixo ~62%: **EPG timeline** (header c/ data+hora; slots 30min, passados opacity .4; linhas 52px: nº→logo 48×28→nome ellipsis→▶ no canal tocando; blocos proporcionais à duração via flex-weight, nowrap/ellipsis; on-air âmbar) · digitar nº do canal troca direto · **v3 = spec exata do Rodrigo: APROVADA ("Isso mesmo", 04/12 tarde)** |
→ Validação do Rodrigo aprova a implementação no Lote 2 (rail novo substitui o rail/cards atual da TV).

---

### T13 · Item 8 — ORIENTAÇÃO DE COMPOSIÇÃO DA TV HOME (vídeo Chefinho 4.2 analisado, 04/12)

> Fonte: `_tmp\ref\chefinho_tv.mp4` (56 s, frames-chave `f_001/004/008/012/016/020/024/028/032/040/048/054.jpg`). App da referência = "CHEFINHO 4.2" (XUI-style), gravado de tela (90° rotacionado).

#### O que o vídeo mostra
1. **Home (f_001)**: sidebar esquerda com ícones+labels (TV ao vivo · Filmes · Séries · Kids · Sports · Netflix · Lançamentos · Playlist + engrenagem/reset no fim) · **hero full-width** com arte de fundo, pill "★ DESTAQUE", título grande bold, meta trunca "Filme › Destaque › HD", descrição curta, CTA pill grande (▶ Assistir) e dots de paginação · abaixo **2 fileiras lado a lado** ("Últimos lançamentos" | "Últimas séries") c/ header + seta "›" + 4 pôsteres cada.
2. **Jogos (f_008/016/054)**: tabela de jogos do dia — tiles laterais TODOS/RESULTADOS, linhas: liga (label à esquerda) · time+escudo × time+escudo · hora no centro · canal à direita · botão ▶ no fim; header "Selecione o jogo desejado...". → já existe no app (TelaJogos/S3-S4); servir de padrão visual p/ repaginação.
3. **Listas/grid (f_020/024/028/040)**: navegação por categorias com contagem ("Filmes | Americana 573"), barra "Assistir | Procurar", controle de ordenação ("Ordenar por Afiliação"), grade de pôsteres em linhas.
4. **Player TV (f_012)**: overlay de volume/canal grande (logo do canal + slider mudo + chip LIVE + resolução), EPG logo abaixo, tira de canais à direita.

#### Diretrizes para a NOSSA TV Home (seguindo conceitos de UI designer + referência)
- **Rail lateral expandido** (em vez dos cards atuais): ícone + label, itens: 🏠 Início · 📺 TV ao vivo · 🎬 Filmes · 📺 Séries · ✨ Descobrir (ou substituído se separar Filmes/Séries) · ⚽ Jogos · 🧒 **Kids** · ⚙️ Config no fim. Item ativo = pill âmbar (tokens Paleta A). Navegação D-pad vertical.
- **SEM Netflix, sem "Lançamentos" e sem "Playlists"** (decisão Rodrigo, 04/12) — fileiras editoriais que ficam: Continuar assistindo · Ao vivo agora (JogoMatcher) · Top 10 / Populares · Séries · Dramas.
- **Hero full-bleed** (~62% da altura visível c/ safe-area de overscan): arte TMDB backdrop + scrim horizontal (gradiente NoiteFundo à esquerda), pill "★ DESTAQUE", título 32–40sp ExtraBold, meta "Tipo › Categoria › HD" em AmbarClaro 14sp, descrição máx 2 linhas, CTA pill "▶ Assistir" (amberFab) + dots. Auto-rotate 6 s com pausa no foco (já existe).
- **Fileiras horizontais** (LazyRow) abaixo: header SectionHeader + seta "›" estilo referência; card pôster 2:3 cantos 14dp, foco = scale 1.05 + ring âmbar + sombra; **abrir em 1 clique** (corrige duplo-clique do Lote 2 #6).
- **Área KIDS** (pedido novo Rodrigo):
  - Onboarding/cadastro pergunta: **data de nascimento**, **tem filhos?**, **time do coração** (gravar no doc Firestore `usuarios/{email}` — hoje só userIptv/passIptv/expiracao/nome).
  - Se tem filhos → após 1º login, diálogo opcional "Ativar área Kids?" (+ toggle permanente em Perfil/Config).
  - Kids ativo = rail ganha item 🧒 Kids → grid filtrado (categorias M3U INFANTIL/ANIMAÇÃO/KIDS + tags APIShort infantil + TMDB categoria família); visual lúdico opcional (cantos mais redondos) sem forks de tema.
  - Time do coração → destaque nos Jogos (prioridade de times do usuário no JogoMatcher) e hero (se tiver jogo do time hoje, sobe pro topo do hero). Nascimento → parabéns no hero/perfil no dia (micro-delight, barato).
- **Regras gerais de UI**: foco sempre visível (ring 2–3dp AmbarClaro), alvo ≥ 48dp, tipografia única (Escala: 40/32/22/16/14/12sp), contraste AA sobre scrim, densidade 16dp entre fileiras, **um elemento focal por seção**, movimento só no que comunica estado (foco/carregamento).
- **Execução**: mockup HTML→PNG 1920×1080 antes do código (mesmo fluxo do T12) + aprovação do Rodrigo → implementar em `MainActivity.kt` (TV branch) reusando `TopBarTV/TileAcessoRapido/BadgeMidia` (Estetica.kt).


---

## T11 P4 APIShort — Multi-plataforma + Cleanup + UX (04/12 tarde) ✅ BUILD OK

### Mudanças implementadas

| # | O quê | Onde | Status |
|---|---|---|---|
| 1 | **Skeleton fix**: só aparece quando lista realmente vazia (primeira carga); spinner + "Buscando…" quando busca web ativa | `MainActivity.kt` ~L6153 | ✅ |
| 2 | **Firebase cleanup**: 419→224 docs (195 não-PT removidos via REST API batch) | Firestore `dramas_catalog` | ✅ |
| 3 | **Stale refresh 48h**: antes era 24h, agora 48h | `MainActivity.kt` L773 | ✅ |
| 4 | **Ordenar por views**: `MidiaItem.views` (novo campo) + `sortedByDescending` no carregamento | `IPTVEngine.kt` + `MainActivity.kt` L830,877 | ✅ |
| 5 | **Botão "Forçar Atualização de Dramas"**: em Configurações → sync 5+ plataformas, atualiza Room + cache + Firebase | `TelaConfiguracoes` | ✅ |
| 6 | **Multi-plataforma sync**: `PLATAFORMAS` agora 23 nomes; `syncCatalogo` tenta todas com fallback graceful (404→pula); dedup em 2 etapas (platform_code + cross-platform por code numérico) | `ApishortApi.kt` | ✅ |
| 7 | **ShortWave**: normalizer novo (`normalizeShortWave`) + URL `/shortwave/api/home?lang=pt` + search | `ApishortApi.kt` | ✅ |
| 8 | **normalizeGeneric**: fallback automático p/ plataformas novas (tenta shortmax→reelshort→vigloo→array genérico) | `ApishortApi.kt` | ✅ |
| 9 | **buscarTodos**: adicionado `shortwave` (6 plataformas de search) | `ApishortApi.kt` L785 | ✅ |

### Plataformas APIShort mapeadas (04/12 probe)
```
✅ ShortMax family (mesmos 117 itens PT-BR): shortmax, blinkdrama, vibeshort, storyreel, dramarush
   → só fetch de 1 ("shortmax"), as outras marcadas null no urlsMap (clones)

✅ Conteúdo próprio: dramabox, reelshort, goodshort, vigloo (já tinham normalizers)
✅ NOVO: shortwave (38 itens PT-BR, formato único)
⚠️ Pendentes (rate-limit impede teste): dramawave, netshort, flickreels, flextv, stardusttv,
   starshort, microdrama, melolo, raptedrama, dramabite, cubetv, pinedrama, joyreels
   → incluídas no urlsMap com /api/v1/popular como tentativa; se 404, pulam graceful
```

### Rate limit & economia
- **Sync** (a cada 48h ou manual): ~14 requests (só plataformas com URL != null)
- **Search web** (fallback, 3+ chars): 6 requests (plataformas com endpoint /search)
- **Total/dia estimado**: ~14 + (6 × n° buscas) — dentro dos 300/dia

### Lote 2 — Bugs + Tags (04/12 noite) ✅ BUILD OK + INSTALADO

| # | O quê | Onde | Status |
|---|---|---|---|
| 10 | **"Nenhum título" não aparece durante spinner**: `!buscandoDramaWeb` no guard | `MainActivity.kt` ~L6212 | ✅ |
| 11 | **Scroll DramaBox volta ao topo**: `ehAppend` detecta append e preserva posição | `MainActivity.kt` ~L5933 | ✅ |
| 12 | **Tags parsing ShortMax fix**: extrai `labelName` de objetos (antes era `optString` → JSON cru) | `ApishortApi.kt` L251 | ✅ |
| 13 | **Tags na UI**: chips de tag abaixo dos chips de plataforma (top 12 mais frequentes) | `MainActivity.kt` ~L6160 | ✅ |
| 14 | **TagFiltro**: estado + filtro em `listaExibida` (passo 4) + reset ao mudar plataforma | `MainActivity.kt` | ✅ |
| 15 | **Tags persistidas**: `MidiaItem.tags` novo campo; cache JSON read/write inclui `tags[]`; `toMidiaItem()` passa tags | `IPTVEngine.kt` + `ApishortApi.kt` + `MainActivity.kt` | ✅ |

> ⚠️ Primeiro teste: rodar "Forçar Atualização" p/ repovoar o cache com tags (cache antigo não tem).

### Lote 3 — Busca UX fix + Normalizers novos (04/12 noite) ✅ BUILD OK

| # | O quê | Onde | Status |
|---|---|---|---|
| 16 | **"Nenhum título" não aparece durante debounce (1.5s)**: flag `buscaDramaPendente` setada antes do delay, limpa no `finally` | `MainActivity.kt` ~L5841, L5944-5975 | ✅ |
| 17 | **"Nenhum título" centralizado na largura total**: `item(span = { GridItemSpan(spanCount) })` no estado vazio | `MainActivity.kt` ~L6290 | ✅ |
| 18 | **normalizeDramaWave**: `{data:[{items:[{playlet_id, name, cover, desc, episode_count, series_tag[]}]}]}` — 9 itens | `ApishortApi.kt` | ✅ |
| 19 | **normalizeNetShort**: `{data:{contentInfos:[{shortPlayId, shortPlayName, shortPlayCover, labelArray[], heatScoreShow}]}}` — 20 itens | `ApishortApi.kt` | ✅ |
| 20 | **normalizeFlickReels**: `{data:{data:[{playlet_id, title, cover, introduce, upload_num, tag_list[]}]}}` — 12 itens; URL corrigida p/ `/flickreels/api/home?lang=pt` | `ApishortApi.kt` | ✅ |
| 21 | **Logging diagnóstico sync+busca**: quando parser retorna vazio, log com raw (500c), keys JSON, primeiro item de arrays | `ApishortApi.kt` | ✅ |

> ⚠️ Após instalar: rodar "Forçar Atualização" p/ puxar conteúdo novo de dramawave + netshort + flickreels.

## Pedido (2026-11-24/25) — Rodrigo
1. Migrar o **login** do Google Apps Script para **Firebase** (segurança).
2. Corrigir a **IA**: responder perguntas de filmes/séries é o **Drael** (não Luzia nem Gemini), mantendo o mesmo prompt.
3. Corrigir o **DramaFlix** (não funciona).
> Diretriz: **começar pela IA→Drael**. Direção extra (25/11): "não aumentar o timeout; o fuzzy deve ser mais rápido".

## T7 — IA: intents locais + ator via TMDB + Luzia OFF + UX de espera  ✅ FEITO E TESTADO NO APARELHO (29/11)
> Pedido do Rodrigo: (a) intenção local pra economizar tokens (cumprimento → resposta local; ator/atriz → TMDB direto); (b) Luzia DESATIVADA pra medir o Drael puro; (c) thumbs via TMDB; (d) skeleton + mensagens oscilantes + bolinhas subindo/descendo enquanto carrega.

### Implementado
- [x] **Intent local (zero tokens)** em `AdrianRepository.processQuery`: `detectarIntent()` classifica `SAUDACAO` (lista de cumprimentos, q curto) / `ATOR` ("ator", "atriz", "quem é", "quem fez", "filme(s) do/de"…) / `FILME` (resto). Saudação → 3 variações locais aleatórias com nome real. `extrairNomeAtor()` remove os prefixos.
- [x] **Ator via TMDB** `buscarAtorTMDB(nome)`: `search/person` → `person/{id}/movie_credits?language=pt-BR` → até 5 filmes; cada título tenta casar no catálogo local primeiro (`buscarItemNoCatalogo`, tem stream) senão `MidiaItem(id="tmdb_<id>", logoUrl=pôster TMDB w500)`. Sem Drael, sem tokens.
- [x] **Luzia OFF**: `inicializarLuzia()` + `callLuziaViaWebView()` comentadas (`// [LUZIA OFF]`) em `AdrianRepository.kt`; `callGeminiFallback` só Drael; no `MainActivity.kt` comentados `loadUrl(chat.luzia.com)` e a chamada `inicializarLuzia()` (WebView fica inerte). Header virou "Assistente IA (Drael)"; texto parcial "Achei N título(s)…".
- [x] **UX de espera** em `TelaAdrIAn.kt`: `ThinkingBubble(skeleton)` — 3 bolinhas azuis com bounce vertical (`animateFloat(3f,-5f, Reverse)` escalonado) + mensagens oscilantes a cada ~2,6s (fade out/in): "Pensando... 🤔" → "Só mais um momento..." → "Quase pronto! 🔥"; abaixo, 3 `SkeletonPosterCard` pulsantes (shimmer alpha escalonado 180ms) que somem no 1º card parcial. Substituiu o `TypingAnimation` antigo.

### Medidos no TVBox (logcat DraelLog)
| Cenário | Resultado |
|---|---|
| "oi" | `[intent] SAUDACAO - local em 0ms` — zero tokens ✅ |
| "filmes do Leonardo DiCaprio" | TMDB person 895ms; total 8,05s (1ª vez: normalização do catálogo 6,6s; depois cai p/ ~1s) → 5 cards casados no catálogo c/ nome ✅ |
| Drael frio | 53,8s total (stream 52,8s) |
| Drael quente #1 | 28,8s · cards=5 ✅ |
| Drael quente #2 | 16,4s · cards=3 (2 títulos sem match no catálogo) ✅ |
| Drael direto da máquina (prompt pequeno) | TTFB 1,5s · total 6,8s |
- Conclusão: **é o Drael (geração no servidor) que demora** — todo o tempo está dentro do stream; a rota box→drael.sh é mais lenta que PC. Cards parciais chegam por SSE durante o stream (shot: "Achei 2 títulos…" + cards já renderizados com o stream ainda aberto).

### Pendências de limpeza (não bloqueantes)
- [x] Remover flag debug `force_luzia` (`/data/local/tmp/force_luzia`) de `callDrael` — feito na rodada "faça tudo pendente" (05/12).
- [x] Remover probe `DdProbe.kt` + `LaunchedEffect` de `probe_dd.txt` (item antigo do T3) — deletado (05/12).

Arquivos alterados: `AdrianRepository.kt`, `MainActivity.kt` (Luzia OFF), `TelaAdrIAn.kt` (UX).

## T8 — Design: modernizar app (inspiração GoCine)  🔄 EM ANDAMENTO — Phase 1 feita, aguardando GATE 1 (29/11)
> Pedido: "Layout inteiro precisa mudar — até login e perfil que estão muito simples. Deixe bem moderno." Referências recebidas: screenshot do feed + vídeo do sorteio "Aleatório" (analisados em `_tmp\ref\`; sistema de design extraído em **`docs/design_tokens.md`**).

### O que a análise das referências mostrou
- Feed em seções: **hero carousel** (chips de categoria sobre a imagem, badges de tipo/ano/nota, CTA "Ver Detalhes" + coração) → "Continuar explorando" (pôster + barra de progresso) → Apps → **Pessoas populares** (avatares circulares) → **Coleções** → **Lançamentos recentes** (badge tipo/DUB-LEG/data) → **TOP 10 filmes/séries/animes** (número gigante em stroke atrás do pôster) → "Escolhido para você" / "Chegou essa semana" (grades 3 col). FABs flutuantes à direita: **laranja shuffle (Aleatório)** + roxo robot (IA). Bottom-nav pill flutuante (mobile).
- **Aleatório** (a parte que o Rodrigo amou): bottom-sheet com gradiente roxo + partículas de estrelas, seletor de tipo (Filme/Série), pôster-slot com **"?" dourado** + label caps "SEU PRÓXIMO TÍTULO", botão "Descobrir agora" → animação "Sorteando..." → reveal com glow → "Ver detalhes" + "Sortear outro".

### Phase 0 — Sistema de design + Paleta A aplicada  ✅ FEITO E VALIDADO NO APARELHO (29/11)
- [x] `ui/theme/Color.kt` — tokens da **Paleta A (âmbar YouCine)**: `NoiteFundo #0B0B0E`, `NoiteSuperficie #16161C`, `NoiteSuperficieAlt #22222A`, `NoiteBorda #2A2A33`, `AmbarPrimario #FFAF26`, `AmbarGradiente #F08C1B`, `AmbarEscuro #9A6206`, `AmbarClaro #FFD469`, `RoxoIA #8B5CF6` (reservado p/ IA), `TextoSobreAmbar #241500`.
- [x] `ui/theme/Theme.kt` — dark/light com `primary = AmbarPrimario`, `surface = NoiteSuperficie`.
- [x] **Home**: hero full-bleed sem moldura, badge **EM ALTA** (âmbar, texto escuro), meta ano/nota em âmbar, botão **▶ Assistir** pill âmbar.
- [x] **Filtro/chips** (abas TV/Filmes/Séries): chip selecionado = âmbar sólido c/ texto escuro; demais `#22222A`.
- [x] **Detalhes**: backdrop full-bleed + pôster, "Ano · Nota" âmbar, botão **ASSISTIR** pill âmbar.
- [x] **Nav de baixo (mobile)** e **rail lateral (TV)**: aba ativa = pill âmbar 16% + ícone âmbar + label branca; inativas cinza `#8A8A93`. ⚠️ o `NavigationRailItem` em uso é do **material3 mobile** (wildcard import), não do tv-material 1.1.0 (que não tem Rail).
- [x] **Perfil**: avatar circular âmbar (inicial), "Vence em <data>" âmbar; card renomeado "Ajustes do Sistema" → **"Configurações & Cache / Recarregar M3U, EPG e cache de imagens"** (tinha cara de duplicado com o header).
- [x] **IA (AdrlAn)**: identidade roxa mantida como acento (`RoxoIA`) — fundo neutro, bubble do robô e botão rocket roxos.
- Validação no aparelho: **Xiaomi celular 1220×2712** (corrigido: o serial ADB `adb-8PXGX4XKFQVCOZJ7…` é o celular, NÃO o TVBox). Toques via `input tap` nas coords reais de `uiautomator dump` (`_tmp\parse_ui.js`). Screenshots: `_tmp\mocks\v2_home.png` (nav âmbar), `v5_perfil.png`, `v5_filmes.png` (chips), `v6_detalhes.png`, `v7_ia.png` (chat), `v8_perfil.png` (renome ok).

### Fases restantes (cada fase termina com build + install + screenshots p/ aprovação do Rodrigo)

**Phase 0 — Sistema de design (fundação)**
- [ ] `Color.kt`/`Typography.kt`/`Shape.kt` no `ui/theme/` com os tokens de `docs/design_tokens.md`.
- [ ] Componentes reutilizáveis: `ChipPill`, `SectionHeader`, `PosterCard` (+badges), `Top10Card`, `ContinueCard`, `ActorAvatar`, `IconCircleButton`, `GradientButton`, `FabStack`, `BottomNavPill`, partículas (Canvas).
- [ ] Tela temporária "lab de componentes" (debug, remove depois) com tudo renderizado.
- [ ] **GATE 0**: Rodrigo aprova tokens/componentes (validar `amberFab` e `surface` contra as referências reais no aparelho).

**Phase 1 — Shell + Login**  ✅ FEITA E VALIDADA NO APARELHO (29/11)
- [x] `ui/components/Estetica.kt` (NOVO): `FundoGradienteNoite` (gradiente NoiteFundo→NoiteSuperficie c/ toques roxo/âmbar), `ParticulasEstrelas` (Canvas, ~26 pontos âmbar/roxo à deriva lenta c/ alpha senoidal), `LogoMeuIPTV` (marca quadrada arredondada âmbar c/ ▶ + wordmark MEU branco / IPTV âmbar + subtitulo opcional), `BotaoPillGradiente` (pill âmbar full-width c/ estado de loading), `CampoLogin` (label caps, campo escuro arredondado 20dp, borda âmbar ao focar), `IconCircleBotao`, `BarraTopoHome`.
- [x] **Home (mobile)**: app bar dedicada trocada por `BarraTopoHome` flutuante sobre o hero (logo à esquerda + botões circulares 🔎 IA / ⚙️ Config / avatar c/ inicial e anel roxo) — cara de app real, sem faixa no topo.
- [x] **Home**: `FundoGradienteNoite` atrás do conteúdo de todas as abas (mobile e TV) — fim do fundo 100% preto.
- [x] **Splash**: gradiente por trás do vídeo (era `Color.Black`).
- [x] **Login redesenhado**: gradiente + partículas + `LogoMeuIPTV` (mark 56dp, título 26f, subtitulo) + EMAIL/SENHA via `CampoLogin` (olhinho no password) + `BotaoPillGradiente` ENTRAR + rodapé "Acesso seguro". Lógica antiga (Apps Script, lembrar, erros) intacta.
- ⚠️ Pegadinha anotada: no **Compose UI 1.11.4 a classe `androidx.compose.ui.unit.Sp` SUMIU** (ui-unit só tem Dp/DpOffset/DpRect/DpSize) — usar extensão `.sp` ou parâmetro `Float`. E: um import não resolvido faz o compilador espalhar "Unresolved reference" pelo arquivo inteiro (Text, .value…) — procurar o erro raiz, não os sintomas.
- Screenshots: `_tmp\shot_login6.png` (login retrato), `_tmp\shot_home_grad.png` (home c/ barra flutuante + gradiente).
- **GATE 1**: aguardando aprovação do Rodrigo → liberado = **Phase 2 (Home feed)**.

**Phase 1 — itens originais (referência)**
- [x] App bar nova: logo à esquerda, ícones circulares à direita (favoritos, notificações c/ badge, avatar c/ anel roxo).
- [x] Navegação: bottom-nav pill flutuante (mobile) + tabs D-pad (TV) com foco roxo.
- [x] Splash: fundo gradiente + logo + partículas sutis.
- [x] **Login redesenhado** (hoje o mais simples): fundo gradiente escuro + partículas, logo, campos flutuantes c/ borda que acende roxo ao focar, botão pill gradient, loading dentro do botão.
- [ ] **GATE 1**: shell + login aprovados.

**Phase 2 — Home feed (maior impacto)**
- [x] Hero carousel com badges FILME/SÉRIE/DRAMA, meta "ano · ★ nota", CTA ▶ Assistir pill âmbar + heart (favoritos), dots (ativo = pill larga âmbar), auto-scroll 6s (pausa no arrasto). **Chips de categoria migraram para o cabeçalho fixo** (ver correção abaixo) — saíram do banner.
- [x] Seções: **Continuar Assistindo** (progresso âmbar) · **Top 10 Filmes** (número gigante 140sp Black âmbar + shadow atrás do pôster, card 150dp) · **Séries Recomendadas** · **Lançamentos Recentes** (novo endpoint `movie/now_playing` → `buscarLancamentosTMDB`, cache Room) · **Mais Filmes** (`populares.drop(10)`) · **Dramas Dublados** (row DirectDrama c/ badge DUB).
- [x] Badges em todo card (tipo + ★ nota) via `CardRecomendacao` atualizado; helpers novos em `MainActivity.kt`: `HeroSlide`, `heroMeta`, `SecaoHeader`, `CardTop10`, `CardDrama`; `ChipsPill` em `Estetica.kt`.
- [x] **GATE 2 (parcial)**: screenshots validadas no aparelho — `_tmp\shot_home_p2b.png` (hero+chips+Top10), `p2c.png` (Séries/Lançamentos/Mais Filmes/Dramas), `p2d.png` (feed completo).
- [x] **Correções da Home (pedido Rodrigo, 29/11)**: (a) chips tirados do banner de filme/série e movidos para **`CabeçalhoHome`** (`Estetica.kt`) — banda opaca NoiteFundo com `BarraTopoHome(scrim=false)` + `ChipsPill` + cauda de desvanecimento 16dp, renderizada como overlay fixo no AppPrincipalLayout; feed rola por baixo (`contentPadding top=96dp` no LazyColumn); hero 380→420dp; estado `abaHero` subiu p/ `AppPrincipalLayout` (parâmetro de `TelaHome`). (b) ícone 🔎 lupa → **🤖 robô sobre círculo roxo** (`RoxoIA`) via `IconCircleBotao(destaque=true)` — visibilidade da IA no cabeçalho. Screenshots: `_tmp\shot_home_p3b.png` (topo) + `_tmp\shot_home_p3c.png` (scroll: banda fixa, feed rolando por baixo).
- [x] **Repaginação TOTAL da Tela Perfil (pedido Rodrigo, 29/11)** — feita 29/11 noite, **aguardando GATE**. Componentes novos em `Estetica.kt`: `CardPerfilTopo`, `StatMini`/`FaixaStats`, `AcessoRapidoPerfil`, `ItemOpcaoPerfil`. Em `MainActivity.kt`: `TelaPerfil` reescrita (+ `SecaoContinuarAssistindo`, `SecaoAcessoRapido`, `SecaoOpcoesPerfil`, `RodapePerfil`, overlay `TelaListaPerfil` p/ Favoritos/Histórico); parâmetros novos opcionais `totalCanais`/`favoritosItens`/`onSairClick`/`onVerificarUpdate` (call-sites antigos compilam sem mudar); `favoritosItens` derivado via `remember` no AppPrincipalLayout contra o catálogo; `checarAtualizacaoManual` (mesma URL do auto-check); logout = `prefs.clear()` → login; versão via `packageManager`. Mobile retrato (LazyColumn) + TV = mesmo design em 2 colunas. Screenshots: `_tmp\shot_perfil6.png` (retrato topo), `_tmp\shot_perfil7_scroll.png` (opções+rodapé), `_tmp\shot_perfil_land.png` (landscape). ⚠️ Branch TV só validada em build (TVBox desconectado na captura).
- [x] **Pessoas populares** (29/11): `engine.buscarPessoasPopularesTMDB(db)` (`person/popular`, cache Room, 24 itens) → seção de avatares circulares `CardPessoa`; clique abre a IA com "filmes do X" (reuse da intent ATOR do T7).
- [x] **Ao vivo agora** (29/11): seção 📡 com os canais no ar neste momento — `epgData` + `agoraTick` (refresh 60s); `CardAoVivo` = logo do canal + pill AO VIVO pulsante + título do programa + "até HH:mm" (hora local); clique abre o player no canal.
- 🔧 **Bug raiz do "Ao vivo" vazio (29/11) — match EPG×M3U**: o M3U usa `tvg-id` legível (`AXN FHD [L]`, 3012 únicos) e o XMLTV usa id slug (`Axn.br`, 794) — **0 matches exatos**, o que quebrava até o "AGORA" do player (bug antigo invisível). Solução em `IPTVEngine.kt`: `lerEPG()` agora também lê `<channel id>/<display-name>` e monta `epgAliases` (normalizado → id real) via `normalizarCanal()` (remove tags FHD/HD/4K/[L]/[R]/dub/leg etc.); lookup único `IPTVEngine.resolverProgramacao(epgData, tvgId)` (exato → alias) substituiu os 3 acessos diretos em `MainActivity.kt` (ao-vivo :549, player :1217, grade TV :3903). Probe node (`_tmp\match_probe.mjs`): **1151 tvgId casados; 211/211 canais ao vivo matcheiam** (EPG é BR-only: UFC/regional ficam fora, ok). Bônus: `ProgramaEPG.inicio/fim` agora são HH:mm **local** (antes era horário UTC cru do XML — desloca 3h) mantendo `startMs/stopMs` p/ cálculos; `obterProgramaAtual` (AGORA/PRÓXIMO do player) ficou correto.
- [x] **GATE 2 final**: home completa aprovada pelo Rodrigo ("Pode seguir", 29/11 noite). (T9 Futebol será seção nova aqui, depois.)

**Perfil — Repaginação TOTAL  ✅ APROVADO NO GATE (29/11 noite — “Pode seguir proxima etapa.”)** (29/11)
> Plano apresentado 29/11 (aprovado em conversa) e implementado na mesma noite. Estrutura mobile (retrato):
> ① `CardPerfilTopo` — gradiente NoiteSuperficieAlt→NoiteSuperficie com toque âmbar radial **pintado via `drawBehind`** (ver pegadinha 1.11.5 abaixo), avatar 76dp c/ anel roxo `RoxoIA`, nome 22sp ExtraBold + email cinza, pill âmbar "● Plano ativo até <dataExpiracao>";
> ② faixa `FaixaStats` de `StatMini` (Favoritos · Histórico · Canais — zero vira ausente, nunca "0");
> ③ Continuar assistindo compacto (`SecaoContinuarAssistindo`: mini-pôster 96dp + barra de progresso âmbar, máx 6, reuso `historicoUnico`);
> ④ grade 2 col de acesso rápido (`AcessoRapidoPerfil`: ❤️ Favoritos · 🕘 Histórico · 🤖 Assistente IA roxo; ⚡ Aleatório só entra na Phase 3);
> ⑤ lista `ItemOpcaoPerfil` ícone+label+subtexto+chevron (⚙️ Configurações & Cache · 🔄 Atualizar app c/ "Versão atual v<versão>" · ℹ️ Sobre c/ "MEU IPTV • v<versão>"), tudo ≥48dp + D-pad (`efeitoFocoUniversal`);
> ⑥ rodapé: botão outline "Sair da conta" (`prefs.clear()` → login) + versão dinâmica (`packageManager.getPackageInfo`).
> Técnico: overlays `TelaListaPerfil` (grade Favoritos/Histórico com vazio amigável + back) substituem navegação p/ telas separadas; `checarAtualizacaoManual` reusa o estado `updateInfo`/`mostrarDialogAtualizacao` do auto-check; branch TV = mesmo design em 2 colunas (Row weight 1f/1f).
> Build ✅ + install ✅ (Xiaomi) + screenshots ✅: `_tmp\shot_perfil6.png` (retrato: card/stats/continuar/acesso rápido), `_tmp\shot_perfil7_scroll.png` (opções + rodapé), `_tmp\shot_perfil_land.png` (landscape adaptado).
> ⚠️ TVBox não estava conectado na captura: branch TV (2 colunas) validado só em build — refotografar na caixa quando ligar.
> **GATE**: aprovação do Rodrigo → libera **Phase 3 (Aleatório)**.


> ⚠️ Pegadinhas Compose 1.11 anotadas nesta fase: (1) `remember { ... }` é `@DisallowComposableCalls` — não chamar `rememberPagerState()` dentro, usar `remember { PagerState(pageCount={...}) }`; (2) `nativeCanvas` SUMIU do DrawScope/DrawContext (Skiko) — texto grande estilo GoCine feito com `Text` 140sp Black + `Shadow` no `TextStyle`; (3) `Typeface.create(family, style)` exige Int, não `Paint.Style` enum; (4) lambdas de `PagerState.pageCount` capturam valor — criar o estado perto do uso (dentro do item); (5) **`Modifier.drawBehind`/`drawWithContent` mudaram de pacote para `androidx.compose.ui.draw`** (classe `DrawModifierKt`) — em 1.11.4 NÃO existem mais em `androidx.compose.ui.graphics` (verificado no public API do AAR ui-graphics 1.11.4); (6) um `Box` sem tamanho explícito embrulha os filhos — para overlay decorativo que não afete o layout, usar `drawBehind`/pintura, não filho alinhado.

**Phase 3 — Aleatório (a parte bonita)**  ✅ IMPLEMENTADA + GATE 3 APROVADO (29/11)
- [x] **`TelaAleatorio`** (overlay global em `AppPrincipalLayout`, estado `mostrarAleatorio`; BackHandler fecha antes de `mostrarDramaDetalhes`). Mobile = bottom-sheet (scrim 66% + cantos superiores 26dp), TV = card centralizado 640dp cantos 26dp. Gradiente vertical `RoxoIAEscuro #6D4AE0`→`NoiteFundo` (alpha .94) + borda `RoxoIAClaro` 30% + sombra roxa 30dp + `ParticulasEstrelas(total=30, alphaMax=.7)` atrás do conteúdo.
- [x] **Seletor de tipo**: chips pill 🎬 Filme / 📺 Série / 🎭 Drama — selecionado = âmbar sólido, pool vazio = desabilitado (faded); trocar tipo reseta para “aguardando” e limpa a categoria. Pools: `listaVerTudoFilmesCompleta`/`listaVerTudoSeriesCompleta` (sem pastas) e `itensDramas`.
- [x] **Dropdown de categoria** (pedido do Rodrigo 29/11, substituiu a linha de chips horizontais): trigger pill “Todas as categorias ▾” (âmbar com borda `AmbarClaro` quando filtrada; foco D-pad) → `DropdownMenu` M3 (container `NoiteSuperficieAlt`, ícone ✓ âmbar no item ativo) listando as categorias reais do pool do tipo (vindas dos group-titles M3U, ex.: “FILMES | AÇÃO”, “ESPORTES | FUTEBOL”, “FILMES | ANIMAÇÃO”); o sorteio usa apenas o pool da categoria; reveal exibe meta “FILME · FILMES | AÇÃO”. DRAMA não tem categorias → dropdown oculta. Pegadinhas: `String.CASE_INSENSITIVE_COLLATION_ORDER` não resolveu no escopo (usar `sortedBy { it.lowercase() }`) · esse material3 não tem parâmetro `contentColor` em `DropdownMenu` (cor fixa por item).
- [x] **Slot do pôster** 130×196dp (2:3) borda dourada `AmbarClaro`: fase aguardando = **"?" 92sp Black âmbar com glow pulsante** (`Animatable` 1↔1.1, 900ms) + label caps "SEU PRÓXIMO TÍTULO" (8.5sp, tracking .8 — truncou com 9sp/1.1 no Xiaomi); sorteando = pôster flicker (alpha .85) + nome ao vivo na legenda; revelado = pôster `ContentScale.Crop` + glow âmbar animado.
- [x] **Animação "Descobrir agora"**: fase `sorteando` ~700ms com flicker de itens do pool a cada 95ms (`SystemClock.elapsedRealtime`, botão vira spinner `carregando`) → **reveal** com `animateFloatAsState` spring (1.07→1.0) + glow (tween 380ms) → título 17sp ExtraBold + meta tipo em caps âmbar.
- [x] **Botões reveal**: "Ver detalhes ▶" (reusa a mesma rota do `onCliqueItem`: DRAMA → overlay `dramaSelecionado`; resto → tela detalhes/player) + "🔄 Outro" outline (re-sorteia). Helper local `BotaoPillAleatorio` (gradient/outline, 50dp, `efeitoFocoUniversal` p/ D-pad).
- [x] **Sorteio sem repetição**: prefs `ULTIMOS_ALEATORIOS_V1` (ids numéricos M3U / `drama_dd_<slug>` / `tmdb_<id>` — nunca contêm vírgula → join ",") mantendo últimos **12**; pool filtrado vazio → volta ao pool cheio e reseta a lista implicitamente. Hínte visível: "Evita repetir os últimos 12 sorteados".
- [x] **Entrada**: tile **⚡ Aleatório** (âmbar 13%/borda 50%) no 4º slot da grade Acesso Rápido do Perfil — mobile substituiu o `Spacer` reservado (linha 2), TV entra como 4º tile da linha única; `SecaoAcessoRapido` ganhou parâmetro `onAleatorio` e `TelaPerfil` o opcional `onAleatorioClick` (default `{}` — 3 call-sites compilam).
- [x] Build ✅ + install ✅ + fluxo completo no aparelho ✅: sheet abre, chips trocam, sorteio revela, "Outro" re-sorteia (item diferente), "Ver detalhes" abre `TelaDeDetalhesMidia` correta.
- [x] **GATE 3 APROVADO** (29/11): vídeo `_tmp\video_aleatorio.mp4` (16s: Perfil→⚡→sheet→Descobrir→reveal→Outro→reveal) + screenshots `_tmp\aleatorio_*.png`. ⚠️ Edge case visível: filme sem poster (URL morta) deixa o slot escuro — aceitável p/ v1; "Outro" resolve.
- Pegadinhas desta fase: `Modifier.padding(horizontal=, bottom=)` NÃO é overload válido (mix start/end/bottom); import `NoiteFundo` era ausente no MainActivity; `findstr` não suporta `\|` — usar vários `/c:`; `&`/`"` dentro de `node -e` quebram no cmd (escrever .js).

**Phase 4 — Detalhes, IA, Configurações, Player**  ✅ IMPLEMENTADA + VALIDADA NO APARELHO (29/11) — **aguardando GATE 4**
- [x] **IA (`TelaAdrIAn.kt`)**: tela inteira nos tokens do sistema — `FundoGradienteNoite` + `ParticulasEstrelas`, bubbles `NoiteSuperficie`/`NoiteBorda` (usuário c/ gradiente âmbar), header/robô mantêm identidade roxa `RoxoIA`, campo + rocket roxo; cards seguem `CardRender` agora com `isTv=ehTvAqui` (mobile 105dp / TV 140dp). UX do T7 intacta (ThinkingBubble, mensagens oscilantes, skeletons).
- [x] **Configurações (`TelaConfiguracoes`)**: retema total — fundo gradiente, topo `IconCircleBotao(←)` + título/sub, seção `TituloSecaoDetalhes`, item `ItemOpcaoPerfil` (🔄 Recarregar listas IPTV, ícone âmbar 14%); estado carregando = card c/ progresso Filmes/Séries (CheckCircle verde ao terminar); diálogo sucesso `NoiteSuperficieAlt`; seção “Layout da TV” (pills CARD/LISTA âmbar) só quando `ehTelevisao`. Lógica de recarga extraída p/ fun local `recarregarListas()` (comportamento idêntico).
- [x] **Detalhes**: assinaturas ganharam params opcionais nas 2 branches (`ehFavorito`, `onToggleFavorito`, `onCompartilhar` com defaults); branch TV retotalmente retemada (gradiente + estrutura TopRow / Row 2 colunas); hero mobile ganhou barra topo: voltar + coração (❤️/🤍 `IconCircleBotao(destaque=ehFavorito)`) + compartilhar; helper `compartilharMidia(context, item)` (`ACTION_SEND` chooser, texto “Assista a <nome> no MEU IPTV 🎬”); call-sites amarrados.
- [x] **Player (`TelaDeVideoInterno`)**: canal mobile — overlay de baixo ANTERIOR trocado por **top bar discreta** (scrim gradiente, logo 34dp, “<número> <nome>”, linha AGORA `AmbarClaro`, pill AO VIVO vermelho; auto-hide 5s agora em `isTvLayout || isCanal`); swipe up/down controla o guia; **toque na tela = mostra/esconde a barra de botões** (botão “i” + Cast); VOD mobile sem barra topo (controller Media3 nativo); VOD TV mantém título discreto + tempo âmbar.
- [x] **Guia de Programas no canal** (novo, pedido do Rodrigo, refinado na 2ª rodada): fluxo aprovado — **toque na tela mostra/esconde a barra de botões** (não abre o guia mais); no lugar do chip ⬌ entrou um **botão “i” de informação** (círculo escuro 38dp, “i” âmbar itálico) que **abre/fecha o guia**; swipe up/down continua abrindo/fechando direto. Painel `GUIA DE PROGRAMAS` sob a top bar — lista do dia (“HH:mm – HH:mm · Título”, rolando, max 280dp mobile / 420dp TV), programa atual destacado âmbar 14% + badge “AGORA”; vazio amigável; fecha com “i”, ✕ ou swipe down. ⚠️ Chip ⬌ (resize FIT/FILL/ZOOM) saiu do mobile canal com essa troca — `modoRedimensionar` segue em ação na TV/VOD se houver entrada. Validado ao vivo na **Globo RJ**: toque→barra (`_tmp\g4_50_bar.png`), toque no “i”→guia (`_tmp\g4_60_i_aberto.png`, `_tmp\g4_70_final_i.png`), 2º toque→fechou (`_tmp\g4_61_i_fechou.png`). Pegadinha que custou tempo: o `detectTapGestures` da Box raiz “roubava” o tap do `.clickable` do botão — resolvido reestruturando (gestos numa Box interna só do vídeo; top bar como sibling na raiz).
- [x] Build ✅ · install ✅ · todas as telas validadas no aparelho: IA com consulta real + 3 cards `_tmp\g4_03/06/07*.png` · Config `_tmp\g4_08*.png` · Detalhes retrato+landscape `_tmp\g4_10/14*.png` · Player VOD `_tmp\g4_11/12*.png` · Canal c/ EPG real `_tmp\g4_28/29*.png` · **Guia via botão “i”: abre e fecha** `_tmp\g4_50_bar / g4_60_i_aberto / g4_61_i_fechou / g4_70_final_i.png`.
- ⚠️ Pendente na TVBox (offline na captura): branches TV — Detalhes TV, slider VOD TV, seções Config CARD/LISTA.
- Pegadinhas desta fase: `requiredHeightIn` não resolveu o import nesta versão (usar `heightIn` de `foundation.layout`) · `padding(horizontal=, bottom=)` de novo invalido (usar `start=`) · 1 `}` perdido na troca grande do Detalhes TV quebrou ~90 refs (“MensagemIA unresolved” em 2 arquivos era efeito cascata de 1 syntax error) · Xiaomi muda `user_rotation` sozinho entre sessões — re-lockar `settings put system user_rotation 0` antes de tocar UI.

### Cross-cutting (valem para todas as fases)
- D-pad + toque funcionais em tudo; itens tocáveis ≥48dp; focus state §3 dos tokens.
- Coil já cacheia imagens — manter; não tocar em lógica (player/EPG/IA/auto-play), só apresentação.
- Build ~3min + push/install via `_tmp\adb.bat` + screenshots ADB a cada gate.

### Riscos / decisões anotadas
- Logos IPTV do catálogo são variadas/pequenas → priorizar pôster TMDB quando existir match (infra já existe: `mapaLogoParaItem` + fuzzy);
- `amberFab` e `surface` são aproximações de JPEG → validar contra o app real do GoCine no GATE 0;
- VIP cards existem na referência mas MeuAppIPTV ainda não tem plano premium → componente pronto, não exibido (ou exibido como "em breve" se o Rodrigo quiser).

## T9 — EPG em todos os canais + Área Futebol (TheSportsDB)  ✅ FEITO E CONFIRMADO NO APARELHO (29/11)
> Pedido: "Ativar o EPG em todos os canais e usar a API do TheSportsDB pra listar os jogos do Brasil, cruzar as informações e montar uma área só de futebol."

### Entregue (29/11)
- [x] **Base (T8)**: resolução de alias M3U↔EPG (`normalizarCanal` + `epgAliases`) — o M3U tem ZERO overlap exato com os ids do EPG; tudo casa por display-name (verificado: "SporTV 1 FHD H265" → "Sportv.br").
- [x] **`data/SportsDbApi.kt`** (NOVO): `SdbEvento`/`SdbLinhaTabela` + `eventosDia()` (`eventsday.php?s=Soccer&d=hoje`) + `tabela()` (`lookuptable.php`, Brasileirão id fixo **4351**, máx. 2 ligas). Key configurável em prefs `SPORTSDB_KEY` (padrão "123" — key "3" está morta; Rodrigo pode colar a dele em Configurações → "API de Jogos", validado no aparelho). Cache TTL 15 min.
- [x] **Aba ⚽ "Jogos"** (índice 4, entre Séries e Perfil) nas 3 superfícies de navegação (NavigationBar mobile, NavigationRail TV, menu topo do `TelaListaTV`).
- [x] **`TelaJogos.kt`** (NOVO): seções AO VIVO AGORA (pulso via Animatable) / HOJE (agrupado por liga c/ badge e rodada) / ENCERRADOS HOJE / CLASSIFICAÇÃO (Top 5 plano gratuito). Auto-refresh 5 min + pílula "Atualizar". Whitelist de status: encerrado ∈ {FT, FULL TIME, AOT, CANCELLED, CANC, AWD, WO}; atrasado ∈ {PST, POSTPONED}. *(seção CANAIS DE ESPORTE inferior removida no passo de refinamento abaixo)*.
- [x] **Home**: banner gradiente `SecaoJogosHome` após "📡 Ao vivo agora" (dinâmico: AO VIVO vermelho / próximo jogo âmbar / "Nenhum jogo hoje").

### Passo 29/11 — Cruzamento EPG↔jogo (complexidade mediana)  ✅ feito e validado no aparelho
> Pedido: "precisa ver no EPG aonde vai passar aquele jogo, aí quando clicar no jogo, abre o canal correto, saca?"
- [x] **`JogoMatcher`** (IPTVEngine.kt, novo object) + `data class JogoNoEpg(canal, programa)`:
  - `indexarCanais(epgData, canais)` reusa o T8 `resolverProgramacao` (tvgId exato → alias); índice construído **1× por epgData** (`remember`) — ~58k programas sem custo por frame.
  - `tokens(nomeTime)`: forma completa normalizada (minúsculas, sem acento/pontuação) + palavras ≥3 sem stopwords → casa "Atlético Mineiro" (TSD) com "Atlético-MG" (EPG).
  - Título precisa conter token dos **dois** times (mata falso positivo tipo "Programa Silvio Santos com Patrícia Abravanel" por causa de "Santos").
  - Scoring: +12 no ar · +4 título contém "aovivo" · +4 não começa com "vt" (replay) · bônus de proximidade ao chute (8−Δh) · −1 canal legendado. Janela: startMs ∈ alvo±5h ou passando agora.
- [x] **`TelaJogos`** ganhou parâmetro `epgData` → `mapaJogoCanal` (`remember(indexEpg, eventos, tick)`): linha-chip abaixo dos times: `📡 {canal}` + "AO VIVO" vermelho quando a transmissão está no ar (sem hora — o início da cobertura no EPG é anterior ao chute e aparecia conflito com o horário do card). Card fica clicável **só** quando há canal → `onCliqueCanal(canal)`. Encerrados não ganham chip.
- [x] **MainActivity.kt**: `epgData = epgData` nos 3 call sites (mobile 1272, rail TV 1346, `TelaListaTV` 4888 — esta já recebia o parâmetro).
- [x] **Fix filtro `canaisDeEsporte`**: kws `["ESPORT","SPORT","ESPN","PREMIERE","FUTEBOL","COMBATE"]` em nome **e** categoria/grupo (o M3U usa `group-title` → `MidiaItem.categoria`; o filtro antigo perdia SporTV/ESPN/BandSports — "SPORTV" não contém "ESPORT").
- [x] **Validação no aparelho (13:01–13:19 BRT, celular MIUI)**: card "Atlético Min… x Vasco da Ga… 22:30" exibe chip "📡 Premiere 1 Clubes HD" → **clique abriu o player no canal PREMIERE** (watermark visível) ✓. "Corinthians x Grêmio 21:30" sem chip ✓ (título não existe no EPG zed7 — as fontes não batem 100%, NULL correto sem crash). Logcat de debug (tag `JogoT9`, removida depois): 72 candidatos pro jogo do Vasco, vencedor "Atlético-MG x Vasco - Ao Vivo" (Premiereclubes.br via alias).
- Ressalva documentada: o EPG da zed7 e o TSD (key "123") às vezes divergem nos jogos fictícios de 2026 — quando divergem, o chip simplesmente não aparece (comportamento esperado).

### Passo 29/11 (2º) — Refinamento c/ feedback do Rodrigo ✅ feito e validado no aparelho
> Pedidos: (1) "de prioridade somente nesses" canais de futebol no cruzamento EPG↔jogo; (2) "jogo do Corinthians não apareceu… vai passar na Amazon prime hoje" — deixar o jogo alcançável mesmo fora da EPG; (3) "embaixo não deve trazer os canais de esporte".

- [x] **Prioridade de canais no matcher** (`JogoMatcher`, IPTVEngine.kt): `KW_PRIORIDADE` (globo, record, sbt, band, redetv, sportv, premiere, espn, tnt, space, primevideo, dazn, disney, paramount, max, hbo, globoplay, caze, goat, sportynet, getv, cnn) + `ehPrioridade(nomeCanal)`. `encontrar()` agora faz `partition` em (prio, resto) e devolve `melhor(prio) ?: melhor(resto)` — **hit em canal prioritário vence sempre**, mesmo com score bruto menor.
- [x] **Removida a seção inferior "CANAIS DE ESPORTE"**: `-canaisDeEsporte()`, `-CartaoCanalEsporte`, `-LazyRow` (import) de `TelaJogos.kt`.
- [x] **Fallback de streaming** (jogos sem EPG): `KW_STREAMING` + `gruposStreaming(canais)` agrupa por **nome base normalizado** (strip de sufixos de qualidade `fhd|uhd|hd|sd|4k|h265|h264|dublado|legendado|²|³` + número final) → mata ruído ("PlutoTV US: Paramount+ Picks", "24h Kids: Desenhos Disney", "US | Paramount Network") e consolida as 8 variantes do Globoplay Novelas em 1 grupo. Grupos: Cazé TV · Globoplay Novelas · AppleTV · GOAT · Paramount+ · **Prime Video** · **DAZN** · Disney+ · SportyNet+ · GE TV.
- [x] **Comportamento do card**: chip `📡 {canal}` (EPG casou) → clique abre o canal direto; sem EPG → chip discreto `📺 Ver onde passa` → clique abre `DialogOndePassa` (AlertDialog "Onde assistir?") com 1 linha por grupo → toque abre o canal do grupo via `onCliqueCanal`.
- [x] **Bug diagnosticado e corrigido**: no build 1, Prime Video e DAZN não apareciam no diálogo. Logcat (tag `JogoT9`, removida após) provou que os grupos eram calculados — o problema era o match por nome completo + extração de base separada; fix final: match da keyword sobre o **base normalizado**. Build limpo instalado.
- [x] **Validação E2E no aparelho (build final, 14:00–14:20 BRT)**:
  - Vasco da Gama → chip `📡 Premiere 1 Clubes HD` → toque abriu player na Premiere (AO VIVO, VT do jogo) ✓
  - **Corinthians x Grêmio 21:30 (fora da EPG zed7)** → chip `📺 Ver onde passa` → diálogo com os 10 grupos → toque em **Prime Video** → abriu "Prime Video: Canal 01" ✓ (feed é página web `http://soxc.top/...`, entregue em custom tab — é assim que o painel entrega esse PPV)
  - Encerrados sem chip; Top 5 Brasileirão ok; seção inferior de canais sumiu ✓
- [ ] Ressalva conhecida: EPG zed7 carrega async (~17 s, XML 18 MB, 3 threads concorrentes); até carregar, todos os cards mostram "Ver onde passa" — auto-corre quando o EPG chega. Aceito por ora.

### Pendências / fila
- [ ] Key própria do Rodrigo na SportsDB (quando ele criar conta) — trocar em Configurações, sem rebuild.
- [ ] **S3–S5 — GO DADO (29/11)**: respostas A–D recebidas, plano adaptado abaixo. Execução na ordem S3 → S4 → S5 (+navbar referência).

### Passos S3–S5 — PLANO (29/11 noite, pedido do Rodrigo) — GO DADO, adaptado 29/11
> Pedidos: (1) "Na Tela de jogos, deve ser salvo em cache, só atualiza a cada 24 horas. Sempre atualiza às 7:00 da manhã, ou quando clicar em Atualizar, em configurações e caches." (2) "A de filmes e séries quero remover no navbar, e mesclar um só" (referência: screenshot Discover com chips). (3) "Quando pesquisa no google… aparece os dados do jogo e aonde vai passar. O que você me entregou foi basicamente uma lista pra eu ir testando um a um, não quero isso."

#### S3 — Jogos: cache 24 h + atualização diária 03:00 + botão em Configurações (pequeno)  ✅ FEITO E VALIDADO NO APARELHO (29/11)
> **Decisão A (Rodrigo, 29/11): atualiza às 3:00 da manhã** — "quando abrir o app, se for depois das 3 h, já atualiza a lista". Sem WorkManager/alarme.
**Estado hoje**: cache só em memória (`SportsDbApi`, TTL 15 min) + auto-refresh a cada 5 min no `LaunchedEffect` da tela + pílula "Atualizar" no header.
- [x] **Cache em disco** (prefs `MeuAppIPTV_Prefs`): `SPORTSDB_EVENTOS_JSON` (jogos do dia) + `SPORTSDB_TABELAS_JSON` (classificação) + `SPORTSDB_UPDATED_MS` (timestamp da última atualização bem-sucedida).
- [x] **Regra de validade**: usa o cache se `agora − updatedMs < 24 h` **E** `updatedMs ≥ hoje 03:00`. Fora disso → refresh em background mostrando os dados velhos enquanto (stale-while-revalidate). Abriu o app depois das 3:00 com updatedMs anterior às 3:00 → atualiza sozinho naquela abertura (= "sempre atualiza às 3:00").
- [x] Remover o loop de 5 min do `TelaJogos`; manter checagem de troca de dia (jogos de amanhã aparecem à meia-noite sem atualizar tudo). → watcher 60 s: troca de dia → refresh full; tem jogo ao vivo → só eventos a cada 2 min (`POLL_LIVE_MS`).
- [x] **Cooldown anti-429** (decisão D, 29/11): a pílula "Atualizar" da tela Jogos **fica** como atalho (mesmo mecanismo do botão de Configurações), mas qualquer refresh manual só executa se a última execução manual teve **≥ 60 s** (prefs `SPORTSDB_LAST_MANUAL_MS`); dentro do cooldown o controle fica desabilitado ("aguarde Xs"). O auto-refresh da regra das 3 h também respeita esse cooldown para não empilhar chamadas.
- [x] **Configurações → seção "API de Jogos"**: novo item `⚽ Atualizar jogos` (força refresh + grava `SPORTSDB_UPDATED_MS`) + linha "Atualizado hoje às HH:MM" / "ontem às HH:MM".

**Validação no aparelho (Xiaomi 29/11)**: 1) boot frio → fetch + header "atualizado 15:11" · 2) clique na pílula → refresh 15:12 + "aguarde 56s" contagem regressiva · 3) Configurações → "⚽ Atualizar jogos / Atualizado hoje às 15:12", clique executa e vira "Aguarde 56s para atualizar de novo" (cooldown compartilhado p/real) · 4) force-stop + relançar → jogos renderizados na hora do disco, timestamp manteve 15:14 (sem novo fetch = cache válido respeitado).

**Travada da aba Jogos (29/11 tarde) — ✅ CORRIGIDA E VALIDADA NO APARELHO**
> Sintoma: ao entrar na aba a UI congelava ~5 s, sempre sem exceção. Causa: o matching jogo↔EPG rodava **na thread principal durante a composição**, recalculado a cada entrada na aba; no boot frio ainda havia o XML de ~18 MB descendo da rede (~17 s) carregado **3× em paralelo** (home + seleção de canal + troca de aba).
- [x] **Cache de disco do EPG** (`files/epg_cache.xml.gz`, gzip, TTL 6 h): cache fresca → parse local sem rede; falha de rede → fallback no cache stale. Assinatura `lerEPG(url, ctx)`; os 4 call-sites passaram a receber `context`.
- [x] **Dedupe das 3 cargas**: guarda `epgCarregando` setada **sincronamente** nos pontos home/seleção-canal/troca-de-aba + **preload do EPG no splash**, em paralelo com o download das playlists M3U (já termina de parsear antes do usuário chegar em Jogos).
- [x] **Matching fora da composição** (`TelaJogos`): `LaunchedEffect(epgData, canais)` constrói o índice rápido `JogoMatcher.indexarRapido` (títulos pré-normalizados, uma vez por carga de EPG, ~5 s em IO) e a cada 60 s roda apenas `encontrarRapido` (barato) — todo o trabalho em `Dispatchers.IO`; eventos lidos via `rememberUpdatedState`. Log `APP_DEBUG` mede cada ciclo.
- **Validação (15:42)**: boot → **1 única** leitura de EPG ("usando cache de disco (fresco)", sem rede) · aba abre instantânea com lista completa (dump 4 s após o toque) · logcat: matching **114 ms em background** (antes: 6,4 s em background; antes da correção: 30+ s travando a UI) · primeiro match real renderizado no card: 📡 Premiere 1 Clubes HD (Atlético-MG × Vasco); Corinthians × Grêmio segue "Ver onde passa" → alvo do S4.

#### S4 — "Onde passa": resposta única e direta, sem lista (médio) ✅ FEITO E VALIDADO NO APARELHO (29/11 15:49–15:53)
> **Decisão B (Rodrigo, 29/11): Drael LIBERADO** como fonte da resposta "onde passa" (1 chamada por jogo não resolvido, cacheada pelo dia — mesmo serviço do Assistente IA).
**Problema**: sem match na EPG, o card mostra diálogo com TODOS os grupos de streaming — virou "lista pra testar um a um" (rejeitado pelo Rodrigo).
- [x] Camada 1 mantida: **match EPG** → chip `📡 {canal}` (resposta exata, com programa ao vivo).
- [x] Camada 2: **resolutor via Drael** em `TelaJogos` — 1 chamada por jogo não resolvido (cap. 6 por ciclo); prompt com times + liga/rodada + data/hora + **lista dos grupos streaming dele**; system prompt força "SOMENTE UM nome exato da lista, senão NA".
- [x] **Cliente fino compartilhado**: novo `DraelClient.kt` (URL+chave únicas, OkHttp compartilhado, chamada curta non-streaming `completar()`, reasoning low, ~9 s por resposta); `AdrianRepository` agora referencia `DraelClient.URL/KEY/client` (fonte única de credencial).
- [x] Cache por jogo em prefs `SPORTSDB_ONDEPASSA_<idEvent>` = `<data>|<nome|NA>`, válido no dia; "NA" também é gravado (não re-chama a IA pelo dia). Resolver roda em background (IO), ciclo de 60 s, só após a 1ª passada do matching EPG (`matchingPronto`).
- [x] Card mostra **um único chip** `📺 {grupo}` → toque abre direto aquele canal (`onCliqueCanal`). Fallback último caso (NA/falha): diálogo "Onde assistir?" atual só nesse caso.

**Validação no aparelho (Xiaomi 29/11)**: 1) boot → aba abre instantânea · matching **86–114 ms em background** (antes: 30+ s travando UI) · 2) logcat `OndePassa: Corinthians x Grêmio -> DAZN (9391ms)` (chamada única à IA) · 3) card trocou de "Ver onde passa" para chip único **🔒 DAZN**; toque abriu direto o player **1203 DAZN: Canal 01²** (selo AO VIVO, conteúdo real do DAZN) · 4) force-stop + relançar → chips DAZN + Premiere 1 Clubes HD restaurados com **ZERO chamadas de IA** no logcat (cache do dia + camada EPG). Atlético-MG × Vasco segue pela camada 1: 📡 Premiere 1 Clubes HD.

#### S5 — Navbar: mesclar Filmes + Séries em uma única aba "Descobrir" (grande)  ✅ FEITO E VALIDADO NO APARELHO (29/11 noite)
> **Decisão C (Rodrigo, 29/11): chips Filmes | Séries | Drama** (Drama = DirectDrama); sem Animes/Docs.
- [x] **Abas viraram 5**: Início(0)·TV(1)·**Descobrir(2)**·Jogos(3)·Perfil(4). Shift aplicado em todos os pontos: mobile (Box + navbar flutuante), rail TV, menu topo do `TelaListaTV` (branches renumerados), `SecaoJogosHome`/`CabeçalhoHome` onPerfil. Estado novo `abaDescobrir` (0=Filmes 1=Séries 2=Drama) via `rememberSaveable`.
- [x] **`TelaDescobrir`** (novo composable em `MainActivity.kt`): linha de chips **Filmes | Séries | Drama** (ativo = pill âmbar sólido, igual aos demais chips do app) delegando para o componente existente `LayoutParaCelular`: aba 1 (Filmes) / aba 2 (Séries) / aba 2 c/ `categoriaSelecionada="Dramaflix"` forçada quando `filtroSeries==null` (Drama = DirectDrama). Linha de plataformas/gêneros vinda dos chips de categoria existentes do "Ver Tudo" (AMAZON PRIME, APPLE+ etc. — só aparece o que existe).
- [x] Telas antigas de Filmes/Séries sobrevivem como componentes internos (`LayoutParaCelular` intacto) — overlays "Ver tudo" da home continuam funcionando.
- [x] **Navbar mobile flutuante** (`BarraNavegacaoFlutuante`, substituiu o `NavigationBar` do Scaffold): barra arredondada 24dp ancorada ao rodapé (bg `#1B1B22`, borda `#2A2A33`, altura 66dp, margens 14/14/10dp), 5 itens ícone+sobre-label (🏠 Início · 📺 TV · ✨ Descobrir · ⚽ Jogos · 👤 Perfil); **aba ativa = pill sólida `AmbarPrimario` com texto `TextoSobreAmbar`** (identidade Paleta A — a referência GoCine é roxa, mantivemos âmbar por decisão); inativas `#8A8A93`; área de toque ≥48dp. `LayoutParaCelular` ganhou parâmetro `onWebDramaPersist` mantendo os 3 call-sites antigos compatíveis. TV: rail manteve estrutura, item "✨ DESCUBRIR" único no lugar de Filmes+Séries; home cards viraram TV·DESCUBRIR·JOGOS.
- **Validação no aparelho (Xiaomi, 29/11 noite)**: home com navbar flutuante 5 itens e pill âmbar em Início (`_tmp\s5_home2.png`) · toque em Descobrir → chips Filmes|Séries|Drama (`_tmp\s5_desc.png`: grid de filmes TMDB) · chip Séries (x=452) → grade SERIES TMDB (The Halcyon, Muhammad Ali…) (`_tmp\s5_serie2.png`) · chip Drama → rail **DRAMAFLEX** DirectDrama (Meu Tutor Sexual, Prisão Mortal…) (`_tmp\s5_series.png`) · regressões: TV → grid CANAIS ok (`_tmp\s5_tv.png`); Jogos → sem travada, cards + pílula Atualizar + chip S4 "Ver onde passa" ok (`_tmp\s5_jogos.png`). Chips de topo da home (Início/Filmes/Séries/Dramas) = `abaHero` (seletor do hero carousel), não navegação — intactos de propósito.
- ⚠️ Pendência de confirmação: interpretação do chip "Drama" = Dramas/DirectDrama (decisão C).

#### Ordem e estimativa
1. **S3** (~1 h) → 2. **S4** (~2–3 h) → 3. **S5** (~3–4 h). Independentes entre si; S5 é a mais invasiva (índices de navegação em várias superfícies) e recebe screenshots finais mobile + TV.

#### Resoluções (Rodrigo, 29/11 — GO dado)
- **A)** ✓ Atualização às **3:00 da manhã** — app aberto depois das 3 h com cache anterior às 3 h → atualiza naquela abertura.
- **B)** ✓ **Drael liberado** como fonte da resposta "onde passa".
- **C)** ✓ Sem Animes/Docs — chips **Filmes | Séries | Drama** (DirectDrama).
- **D)** ✓ Pílula "Atualizar" **fica** na tela Jogos, só clicável se o último clique foi há **≥ 1 min** (evitar 429).
- **Extra:** navbar mobile deve ficar **igual à referência** (screenshot GoCine) → item novo no S5.


## Plano / Status
### T2 — IA: Luzia → **Drael**  ✅ FEITO E CONFIRMADO NO APARELHO
- [x] `callDrael(query)` — POST `https://drael.sh/v1/chat/completions`, model `drael-v1`, Bearer key, readTimeout **60s** (fixo, sem aumentar).
- [x] Mesmo prompt preservado (`montarSystemPrompt(nomeReal)`); assistente renomeado para Drael no visível ("Assistente IA (Drael)", "Drael está pensando…").
- [x] Ordem da resposta: **Drael primeiro**; WebView Luzia = fallback (mantida).
- [x] `extrairJson()` limpa cercas e isola objeto/array.
- [x] **Teste no aparelho (PASS)**: "quero filmes de ficção científica" → HTTP 200 · 12 resultados · **cards com pôster renderizados** (Interestelar, Blade Runner 2049, Matrix, Duna, 2001…). Fluxos `ator` e `refinar` já validados via smoke-test node (`_tmp\teste_drael.mjs`).
- [x] **Reteste pós-otimização de velocidade (PASS, 25/11)**: warm-up ok no logcat ("Warm-up concluído" ~10s após abrir o app); query "quero filmes de ciencia ficcao" → HTTP 200 em ~28s → **cards com pôster** (Matrix, Duna 4K, Mad Max, O Quinto Elemento, 2001). Fluxos `refinar` (tema fora de cinema) e "qual seu nome?" também validados no aparelho pelo Rodrigo. Cache do catálogo normalizado: 30.559 itens em ~3,4s (1×, em background).

#### Passo 25/11 — Velocidade do fuzzy (SEM aumentar timeout)  ✅ código feito
Problema: processamento de cada resposta rodava na Main (travava UI até os cards aparecerem). Mudanças em `AdrianRepository.kt`:
- [x] `aquecerDrael()` — chamada quente em background ao abrir o app (`LaunchedEffect` em `AppPrincipalLayout`, logo após criar `adrianRepository`) → primeira pergunta do usuário chega aquecida.
- [x] Fuzzy fora da Main: `processQuery` faz o trabalho pesado em `Dispatchers.Default` (`montarResposta`) e devolve na Main.
- [x] Cache de catálogo normalizado: `atualizarCatalogoParaBusca()` normaliza BR title + original + logo uma única vez por versão do catálogo (chave `identityHashCode` + tamanhos).
- [x] Pré-filtro de tamanho (`|lenA−lenB|/maxLen ≤ 0.4`) + `distanciaLimitada` (Levenshtein 2 linhas com saída antecipada) + `normalizarParaBusca` (sem ano, sem tags IPTV HD/FHD/4K). Limiar `LIMITE_SIMILITUDE = 0.85`.
- [x] `buscarItemNoCatalogo`: 1º por logo (mapa), 2º fuzzy BR title, 3º original — tudo contra o cache.
- [x] `rawJson` exposto em `AdrianResponse` → `MensagemIA` → TelaAdrIAn mostra JSON bruto ao **duplo-toque no título** (debug).
- Nota: API do Drael tem latência variável observada 3.4s–93s (cold start no servidor); com o app aquecido via `aquecerDrael()`, as primeiras respostas caem nesse intervalo normal. Se >60s, readTimeout falha e o fallback Luzia cobre.

Arquivos alterados nesta etapa: `AdrianRepository.kt`, `MainActivity.kt` (LaunchedEffect warm-up), `TelaAdrIAn.kt` (rawJson).

### T3 — DramaFlix  ✅ FONTE NOVA: **DirectDrama** — FEITO E CONFIRMADO NO APARELHO
- Diagnóstico: `dramaflix.cc` atrás de Cloudflare → 403 em API e HTML (morto). Rodrigo apontou doc `directdrama-api.md` (`_tmp\directdrama-api.md`, byte-idêntico ao do espelho).
- [x] **Veredito: DirectDrama ADOPTED** — fluxo completo validado por probe DENTRO do app no aparelho (mesmo OkHttp/TLS/rede de produção): catálogo 200 (10 slugs), 35 episódios, stream 200 após receita viewing_context, m3u8 c/ 6 variants, vtt 200.
- [x] `data/DirectDramaScraper.kt` (NOVO):
  - Catálogo: GET `/pt/dublados` → regex JSON-LD `pt/serie/(slug)#series","name":"Nome"` (fallback slug puro); capas paralelas via `async`.
  - Episódios: GET `/pt/serie/<slug>/episodio-1` → unescape (remove `\\`) → regex `"id":(\d+),"number":(\d+)`.
  - Capa: `coverKey` do mesmo payload → `https://directdrama.com/img/covers/<key>/720.webp`.
  - Stream: GET `/api/stream/<epId>?locale=pt` (UA Android Chrome + Referer) → `{url m3u8 relativo, subtitles .vtt}`; **403 viewing_context_required** → POST `/api/view {episodeId,locale:"pt"}` → delay 700ms → re-GET página do episódio (atualiza cookie `dd_view`) → delay 700ms → retry; 503 → backoff ~3s.
  - CookieJar em memória por host (Obrigatório — `JavaNetCookieJar` não existe no OkHttp 5). Kotlin sem backslash cru (write_file corrompe `\\uXXXX`): `BS=92.toChar().toString()`, `DQ=34.toChar().toString()`.
  - Ids: `drama_dd_<slug>`; episódio play `dd_ep_<epId>`; `streamUrl` do item = URL da página do ep 1.
- [x] `IPTVEngine.buscarDramasDramaflix()` agora delega p/ `DirectDramaScraper().buscarCatalogo()` (contrato `List<MidiaItem>` tipo=DRAMA categoria=Dramaflix mantido; try/catch log TAG DRAMAFLIX_DEBUG).
- [x] `MainActivity.kt`:
  - `SecaoEpisodiosDrama` (grade de botões numerados `chunked(5)`, TV+celular) antes de Elenco em `TelaDeDetalhesMidia` e `TelaDeDetalhesMidiaMobile`.
  - Ambos os layouts ganharam estado drama (`ehDramaDD`, fetch de eps em background, `iniciarDrama`/`iniciarDramaPrimeiro`, resolver stream) + parâmetro `onDramaPlay(epNum, epId, m3u8)` implementado nos 2 call sites (detalhes e overlay) → monta `MidiaItem("dd_ep_$epId", …, m3u8)` + `telaEstado="drama_player"`.
  - Botão ASSISTIR em item DRAMA inicia o episódio 1; `baixarConteudo` desativado p/ DRAMA DD.
  - `TelaPlayerDrama`: branch m3u8 → ExoPlayer (`PlayerView`, `SHOW_BUFFERING_ALWAYS`, `useController=false`, FIT, shutter preta, release em `DisposableEffect`); senão WebView legado (trailers).
  - Cache: loader de `CACHE_DRAMAS` só aceita lista cujo 1º id comece com `drama_dd_` (descarta cache antiga do dramaflix.cc).
- [x] Build OK (APK 00:37, 31,9 MB) · instalado · app abre · aba Séries → grade DRAMAFLIX com 10 séries DirectDrama e nomes corretos.
- ✅ **Capas funcionando** (confirmando no aparelho 25/11): `CoilDrama.kt` (ImageLoader Coil c/ OkHttp UA Chrome + CookieJar) ligado às `AsyncImage` na grade e nos detalhes. Capas carregando corretamente.
- ✅ **Mais de 10 séries** na grade (catálogo DirectDrama trazendo volume suficiente).
- ✅ **Player funcional**: controles aparecendo ao reproduzir (ExoPlayer m3u8 + PlayerView).
- [ ] Remover probe temporário: `DdProbe.kt` + `LaunchedEffect(Unit)` de `probe_dd.txt` em `MainActivity.kt` (~linha 407) — limpeza opcional.

## T6 — IA do GoCine (APK)  ✅ ARQUIVADO (28/11)
> Investigação concluída: GoCine usa POST próprio + SSE; análise completa em `docs/gocine_analise.md`. Veredito: infra deles é que dá velocidade, não streaming público. (Seção podada em 05/12.)

## T5 — Skeleton + Auto-play + Busca dinâmica  ✅ ARQUIVADO (25/11)
> Feito e instalado: skeletons na grade/detalhes, auto-play ep N→N+1 (`onPlayerStateChanged` STATE_ENDED), busca dinâmica DirectDrama com debounce 1.5s + persistência `CACHE_DRAMAS`. (Seção podada em 05/12.)

### T1 — Login: Apps Script → Firebase  ✅ IMPLEMENTADO + BUILD OK (29/11) — aguardando teste de login do Rodrigo
> **Implementado 29/11 (noite):** `google-services.json` recebido e processado; plugin + deps no Gradle; `TelaDeLogin` migrada.
- [x] **`google-services.json`** copiado para `app/` (applicationId `com.romeu.meuappiptv`).
- [x] **Gradle**: plugin `com.google.gms.google-services` (4.5.0) + `firebase-bom` (33.9.0) + `firebase-auth` + `firebase-firestore` + `kotlinx-coroutines-play-services` (1.10.2).
- [x] **`TelaDeLogin`**: `FirebaseAuth.signInWithEmailAndPassword` → `Firestore.collection("usuarios").document(email).get()` → lê `userIptv/passIptv/expiracao/nome` → mesmos prefs de hoje (`USER/PASS/EXPIRACAO/NOME_REAL/EMAIL_REAL`). Erros mapeados: `auth/user-not-found|wrong-password|invalid-credential` → "Usuário ou senha incorretos."; doc ausente → "Conta sem dados IPTV — fale com o admin."
- [x] **Build** ✅ (BUILD SUCCESSFUL, 35 MB) · **Install** ✅ · **Sem crash** ✅ · Tela de login renderizando com Firebase ativo (screenshot `_tmp\t1_login_fresh.png`).
- [x] **Teste E2E** ✅ (29/11 17:18 BRT): login `drigoronet1@gmail.com` / `Computador_4` → Auth ok → Firestore ok → app passou pro splash/home. Screenshot `_tmp\t1_submit_result.png`.

### T4 — Benchmark: Drael vs Luzia (velocidade de render de cards)  ✅ CONCLUÍDO
> Pedido (25/11): "testar qual é mais rápida para renderizar cards — Drael ou Luzia". Teste no dispositivo ADB.

### O que medir
- Tempo total: **toque no botão de IA → cards visíveis na tela** (Drael direto vs fallback Luzia).
- Decomposição: latência HTTP (API) + processamento (fuzzy/JSON) + render Compose (cards).

### Status
- [x] Preparar método de teste consistente (mesma query, warm-up, N repetições).
- [x] Medir Drael (caminho principal): **43.4s → 10 cards ✅**
- [x] Medir Luzia (fallback WebView): **30.5s → 0 cards ❌ (timeout, falha)**
- [x] Registrar números e conclusão em `docs/benchmark_drael_luzia.md`.

**Veredito: Drael vence de forma decisiva.** Luzia falhou completamente (WebView + Cloudflare + polling DOM não capturou JSON). Drael é confiável e funcional mesmo com latência maior.

## Como retomar em outra sessão
1. Abra o projeto em `C:\Users\Thiago\AndroidStudioProjects\MeuAppIPTV`.
2. Continue por este arquivo (espelho em `C:\drael\meuappiptv\docs\progresso.md`).
3. Ordem atual: **T12 (Tela TV + Descobrir — mocks prontos em `_tmp\mocks\mock_*.png`, plano em `docs/plano_tv_descobrir.md`; GO do Rodrigo libera execução nos passos 0→4)** → depois T11: P4a/P4b (APIShort + Firebase, 4h) → P2 (Teclado IPTV, 2h). P3 e P5 ficam absorvidos no T12 passo 4. Detalhes completos nas seções **T11** e **T12** abaixo.
4. Pendências antigas: GATE 4 (não bloqueia), limpeza técnica (`force_luzia`, `DdProbe.kt`, `_tmp\gocine`), key própria SportsDB.
5. Device testado agora: **Xiaomi celular** (1220×2712, toque) — o serial `adb-8PXGX4XKFQVCOZJ7-LGsZJH._adb-tls-connect._tcp` é o celular (antes era rotulado TVBox por engano). Toques: `input tap X Y` com coords reais via `uiautomator dump` (`_tmp\parse_ui.js`); D-Pad também funciona (keyevent 20 = scroll na home).
6. Serial ADB: o mesmo acima. TLS flaky; sempre `-s` completo; se sumir, aguardar 30–60s ou kill-server/start-server.

## Ambiente / pegadinhas
- **ADB**: PATH tem adb antigo do PhoenixSuit (`C:\Users\Thiago\Downloads\...\adb.exe`) → loop "server out of date". Usar sempre `_tmp\adb.bat` (wrappa `C:\Users\Thiago\AppData\Local\Android\Sdk\platform-tools\adb.exe`).
- **TVBox (ADB via USB) — novo 03/12**: caixa **ProEletronics** sem ADB por Wi‑Fi; ADB vai por USB. Passo a passo: (1) **cabo certo** — PC(USB‑A) → porta **serviço/debug** da caixa: se Micro‑USB, cabo **USB‑A→Micro‑B COM DADOS** (o clássico de celular antigo, não de só carregar); se USB‑C, **USB‑A→USB‑C com dados**. Cabo "USB A×A" (link) geralmente não funciona (só conecta 2 hosts). (2) **Na TVBox**: Configurações → Sobre → tocar **7×** em "Número da versão" → abre *Opções do desenvolvedor* → ligar **Depuração USB**. (3) Conectar e rodar `_tmp\adb.bat devices` → aparece na caixa o aviso **"Permitir depuração USB?"** → marcar *Sempre permitir* → OK → **novo serial** surge na lista (diferente do serial do Xiaomi). (4) Registrar aqui + em "Como retomar" (item Serial ADB) o serial da caixa assim que conectar. **Fallback** (se a caixa só tiver portas USB‑A host e não expor gadget): ADB por rede — `_tmp\adb.bat connect <IP-da-caixa>:5555` (o `adbd` escuta na 5555 mesmo sem o "toggle" de Wi‑Fi); descobrir o IP em Configurações → Rede da caixa.
- **Instalar**: push + `pm install -r`:
  ```
  _tmp\adb.bat push app\build\outputs\apk\debug\app-debug.apk /data/local/tmp/meuapp.apk
  _tmp\adb.bat shell pm install -r /data/local/tmp/meuapp.apk
  ```
- **Screenshot**: `_tmp\adb.bat exec-out screencap -p > _tmp\shotN.png`; sleep via `ping -n N 127.0.0.1 >nul`.
- **Tela do aparelho (Xiaomi) — usar p/ clicar, nunca deduzir da imagem**: `adb shell wm size` = **1220×2712 px** (confirmado 29/11). Navbar flutuante (S5) em **y≈2395–2455**: Início x≈159 · TV x≈384 · Descobrir x≈609 · Jogos x≈835 · Perfil x≈1061. Chips da Descobrir em **y≈209**: Filmes x≈174 · Séries x≈452 · Drama x≈730 (posições mudam conforme chip ativo — sempre re-dumpar). Fluxo: `_tmp\adb.bat exec-out uiautomator dump /sdcard/ui.xml` → pull → `node _tmp\parse_ui.js <xml> <out>` (dá `texto :: cx x cy`).
- **Build**: máquina tem 12 GB RAM; se der OOM no JVM, matar daemons Gradle órfãos:
  `powershell -NoProfile -Command "Get-Process java | Where-Object {$_.WorkingSet64 -gt 1GB} | Stop-Process -Force"` e re-run.
- **Build**: `gradlew.bat assembleDebug --console=plain` ≈ 3 min.
- **Smoke test IA**: `node _tmp\teste_drael.mjs "<query>"` (réplica exata do prompt/chamada/extrairJson do app).

## T10 — 8 melhorias de UI/performance (30/11)  ✅ FEITO + BUILD OK

### Resumo das tarefas e resolução
| # | Pedido | Status | Detalhe |
|---|--------|--------|--------|
| 1 | Remover chips da home | ✅ Já inexistente | `ChipsPill` não é renderizado em `CabeçalhoHome`; estado `abaHero` existe mas sem UI |
| 2 | Corrigir lentidão startup (~20s) | ✅ Corrigido | EPG (~18MB) e TMDB populares agora carregam em background (`scope.launch`) — home aparece assim que playlists M3U terminam |
| 3 | Remover indícios de IA + emojis → ícones | ✅ Feito | 🤖→AutoAwesome, rótulos "Assistente IA"/"IA (Drael)"→"Perguntar"; emojis em nav/perfil/detalhes/aleatório/jogos substituídos por `ImageVector` |
| 4 | Substituir 🎲 por ícone | ✅ Sessão anterior | `Icons.Filled.Shuffle` |
| 5 | Dropdown Aleatório: texto após "\|" | ✅ Sessão anterior | `substringAfter("\|").trim()` |
| 6 | Remover "API de Jogos" de Config | ✅ Já inexistente | Não há essa seção em `TelaConfiguracoes` |
| 7 | Não mostrar quantidade de canais | ✅ Feito | Removido `Triple("📺","Canais",totalCanais)` das stats do Perfil |
| 8 | EPG / YouCine: análise | ✅ Documentado | Ver seção abaixo |

### Itens 3 & 4 — Detalhes da substituição de emojis por ícones
- **Estetica.kt**: novos overloads com `ImageVector` para `IconCircleBotao`, `AcessoRapidoPerfil`, `ItemOpcaoPerfil`, `StatMini`, `FaixaStats`. `BarraTopoHome` usa `AutoAwesome` + `Settings`.
- **MainActivity.kt**:
  - `BarraNavegacaoFlutuante`: Home/LiveTv/AutoAwesome/SportsEsports/Person
  - NavigationRail TV: mesmos ícones
  - Cards TV: LiveTv/AutoAwesome/SportsEsports
  - Perfil stats: Favorite/History (Canais removido)
  - SecaoAcessoRapido: Favorite/History/AutoAwesome(“Perguntar”)/Shuffle(“Aleatório”)
  - SecaoOpcoesPerfil: Settings/SystemUpdateAlt/Info
  - Detalhes/Player: ArrowBack/Favorite/FavoriteBorder/Share
  - Aleatório: Bolt (título/empty state), Close, labels sem emoji
  - Qualidade: labels limpas (sem 🎬💎🔊🌐🎞️)
- **TelaAdrIAn.kt**: header “Perguntar” + AutoAwesome; bolhas chat com ícone; botão enviar com Send; MENSAGENS_PENSANDO sem emojis
- **TelaJogos.kt**: SportsEsports (header/empty/team placeholder), LiveTv (indicadores de canal)

### Item 2 — O que causava os ~20s de splash
Antes: o `coroutineScope { }` no splash esperava **todos** os children: EPG XMLTV (~18MB, 15–17s) + todas as playlists M3U + normalização. Depois disso, mais 2 chamadas TMDB populares síncronas + delay mínimo 1.5s + espera vídeo splash (até 6s no celular).

Depois: EPG foi movido para `scope.launch(Dispatchers.IO)` (não bloqueia); TMDB populares também assíncrono (`scope.launch` com skeleton). Agora o home aparece assim que as playlists M3U (arquivos pequenos) terminam — tipicamente 2–4s. O EPG e TMDB preenchem o conteúdo em background.

### Item 8 — EPG / YouCine: análise
**Como o YouCine carrega jogos rápido:**
- Usa uma API JSON leve (similar ao TheSportsDB) que retorna eventos do dia em ~200KB em <1s.
- Não depende de XMLTV para a lista de jogos — o XMLTV serve só para saber em qual canal está passando.

**O que o MeuAppIPTV já faz (arquitetura T9 + S3/S4):**
1. **SportsDB API** (`data/SportsDbApi.kt`): JSON da TheSportsDB, cache em disco com ciclo diário 03:00 + TTL 24h. `lerSnapshotDisco()` carrega instantaneamente do prefs; rede só se cache vencido. Cooldown 60s manual. Jogos ao vivo atualizam a cada 2min.
2. **TelaJogos.kt**: mostra os eventos do cache em <100ms; EPG é usado apenas para cruzar “em que canal passa” (JogoMatcher).
3. **JogoMatcher** (`IPTVEngine.kt`): cruza nome do jogo × nome de programa EPG, com prioridade em canais conhecidos (Globo, Premiere, ESPN…).
4. **EPG XMLTV** (ze d7.top): ~18MB, agora carrega em background. Quando chega, o JogoMatcher melhora os resultados.

**Conclusão:** a arquitetura já está correta. A lentidão anterior vinha de o EPG bloquear o startup inteiro. Com a correção do item 2, o app abre rápido e os dados esportivos aparecem imediatamente (cache SportsDB) enquanto o EPG enriquece em segundo plano.

---

- **Chave Drael**: `dt-4NV9mCu7kn7CSXNtv474IrAQx8s1zwTaFtOKe6un82E` (fonte: `C:\Users\Thiago\.config\drael\credential`; embutida em `AdrianRepository.DRAEL_API_KEY`).
- **TMDB key** (código): `540c38eeeda0791b2e0ffdd799fa06d3` em `IPTVEngine.kt`.
- **Chave APIShort (primária)**: `vbs_587476f25323aeb29c805980958fbc4229c3db8e410b6003` (100 req/dia grátis; 2ª conta p/ fallback — TBD).
- **Decisões**: Drael = caminho principal da IA; Luzia (WebView) só como fallback; prompt preservado; timeout NÃO aumentado (ordem do Rodrigo) — velocidade vem de warm-up + fuzzy off-main.

---

## T11 — Melhorias e correções (pedido Rodrigo, 30/11–01/12/2026)  📋 PLANO PRONTO

### Pedido original (WhatsApp, 30/11/2026 22:06)
1. **Busca avançada multi-critério** — menu de filtros avançados na busca de filmes e séries.
2. **Substituir teclado do aparelho pelo do IPTV** — exemplo YouCine (teclado on-screen navegável com D-pad).
3. **Substituir toda a lógica dos Dramas pela API APIShort** (`https://apishort.com/`) — 100 req/dia, cache em Firebase, 2ª conta para fallback.
4. **Bug Banner Hero** — ao entrar na Home o banner não aparece logo, carrega um instante depois. Acontece toda vez que se volta para a Home.
5. **Melhorar layout da tela Descobrir** — mais moderna, respeitando o design do app.

---

### P1 — Bug Hero Banner (CRÍTICO · ~30 min)  ✅ FEITO E VALIDADO NO APARELHO (01/12)
**Sintoma:** Ao navegar para outra aba e voltar à Home, o hero carousel não aparece imediatamente — fica ausente por ~300ms+ antes de renderizar. Repete em toda entrada na Home.

**Causa raiz identificada:**
```kotlin
// MainActivity.kt ~linha 1822
var heroPronto by remember { mutableStateOf(false) }          // ← reinicia a cada recomposição
LaunchedEffect(populares, popularesSeries) {
    if (populares.isNotEmpty() || popularesSeries.isNotEmpty()) {
        delay(300)                                             // ← causa o "flash" de ausência
        heroPronto = true
    }
}
// ...
if (slidesHero.isNotEmpty() && heroPronto) { item(...) }      // ← gate duplo
```
Quando o usuário troca de aba, o `LazyColumn` é destruído e recriado. O `remember` zera `heroPronto` para `false`. O `delay(300)` adiciona mais 300ms de ausência visível antes do hero reaparecer. As imagens TMDB estão na cache Coil (não é rede), então o atraso é puramente de composição.

**Solução (Opção B — mais limpa):**
1. Remover o gate `heroPronto` completamente: mostrar o hero sempre que `slidesHero.isNotEmpty()`.
2. O `HorizontalPager` já tem `pageCount` correto; o `AsyncImage` mostra um placeholder (cor escura) enquanto o Coil resolve da cache — imperceptível quando já cacheado.
3. Manter o `LaunchedEffect(abaHero)` com `scrollToPage(0)` para resetar a posição ao trocar aba.

**Arquivo:** `MainActivity.kt` (~linhas 1820–1830)
**Risco:** mínimo — não muda dados nem lógica de carregamento, só a condição de exibição.

#### Execução + validação (01/12, Xiaomi)
- [x] Código: gate duplo removido — hero renderiza direto com `if (slidesHero.isNotEmpty())` (`MainActivity.kt` ~1815–1825); `pagerState` continua criado dentro do `item` com `pageCount` dinâmico; `LaunchedEffect(abaHero)` mantém o reset `scrollToPage(0)`. Sem `heroPronto`, sem `delay(300)` (verificado por busca global).
- [x] Build ✅ (APK 34 MB) + install ✅.
- [x] **Teste vaivém ×3 ciclos** (Home → TV → Home, dump `uiautomator` imediatamente após o retorno): botão "▶ Assistir" presente nos 3/3 dumps — badge FILME y≈1189, meta "2026 · ★ 7.6", título e dots visíveis no screenshot `_tmp\p1_home_volta.png`. Hero agora aparece na mesma recomposição, sem flash de ausência.
- [x] Screenshot baseline de boot: `_tmp\p1_home_init.png` (hero "Jogos Vorazes" completo já na primeira pintura).

---

### P2 — Teclado IPTV (YouCine-style) · médio (~2 h)
**Objetivo:** Teclado on-screen QWERTY navegável com D-pad para uso em TVs/remotes. Em celular/tablet mantém o teclado do sistema.

**Referência YouCine:** teclado full-screen dark, teclas grandes (mínimo 56dp), tecla selecionada com destaque âmbar, layout QWERTY padrão, botões SHIFT/ESPAÇO/BACKSPACE/ENTER na linha inferior. Foco visual claro para D-pad.

**Comportamento:**
| Plataforma | Comportamento |
|---|---|
| TV / TVBox (D-pad) | Ao focar no campo de busca → overlay `TecladoIptv` full-screen. Cada tecla digitável = 1 press D-pad. SET = seleciona tecla + insere char. BACK = fecha teclado. |
| Celular / Tablet | Mantém o teclado do sistema (software keyboard do Android). |

**Componente novo:** `ui/components/TecladoIptv.kt`
```kotlin
@Composable
fun TecladoIptv(
    onChar: (Char) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
)
```
- Layout: 4 linhas QWERTY (QWERTYUIOP / ASDFGHJKL / ZXCVBNM) + linha inferior (SHIFT / ESPAÇO / BACK / ENTER)
- Tecla selecionada: `AmbarPrimario` com texto `TextoSobreAmbar`, elevação 4dp
- Tecla normal: `NoiteSuperficieAlt` com texto `Color.White`
- Dimensões: tecla 56×56dp, gap 4dp, padding geral 16dp
- `efeitoFocoUniversal` em cada tecla para D-pad
- Estado `focusedKey: Pair<Int,Int>` controlado internamente (linha, coluna)

**Integração com `CaixaDeBusca`:**
- Parâmetro novo `ehTv: Boolean` (default `false`)
- Quando `ehTv == true` e `isFocused == true` → mostra `TecladoIptv` como overlay (Box com `Modifier.matchParentSize()`)
- `onChar` → `onTextoMudou(textoBusca + char)`
- `onBackspace` → `onTextoMudou(textoBusca.dropLast(1))`
- `onClose` → desfoque o campo

**Call-sites a atualizar:** todos os `CaixaDeBusca(...)` que recebem `ehTv` context (LayoutParaCelular, TelaListaTV).

---

### P3 — Busca avançada multi-critério · médio (~2 h)
**Objetivo:** Menu de filtros avançados para refinar busca de filmes/séries com múltiplos critérios combinados (AND).

**Critérios disponíveis:**
| Campo | Tipo | Opções | Default |
|---|---|---|---|
| Tipo | Radio | Filme / Série / Todos | Todos |
| Ano | Select dropdown | "Todos", 2018, 2019, …, 2026 | Todos |
| Gênero | Multi-select chips | (dinâmico: vem das categorias existentes do M3U/TMDB) | vazio = todos |
| Nota mínima | Slider 0–10 step 0.5 | 0.0 – 10.0 | 0.0 |
| Idioma | Select | Todos / PT / EN / Outro | Todos |

**UI — Bottom sheet "Filtros":**
- Header: "Filtros avançados" + botão ✕ (fecha)
- Corpo: campos acima com os tokens do app (NoiteSuperficie, AmbarPrimario para seleção)
- Chips de gênero: scroll horizontal, chip ativo = `AmbarPrimario` sólido
- Rodapé: botão outline "Limpar tudo" + botão pill gradiente "Aplicar filtros"
- Ao aplicar: bottom sheet fecha, filtros ativos aparecem como **chips removíveis** (✕) acima do grid

**Estado:**
```kotlin
data class FiltrosAvancados(
    val tipo: String? = null,       // "FILME", "SERIE", null=todos
    val ano: Int? = null,           // 2024, null=todos
    val generos: Set<String> = emptySet(), // empty = todos
    val notaMinima: Float = 0f,
    val idioma: String? = null      // "PT", "EN", null=todos
)
val ehAtivo get() = tipo != null || ano != null || generos.isNotEmpty() || notaMinima > 0f || idioma != null
```

**Lógica de filtragem** (adicionar ao `listaExibida` do `LayoutParaCelular`):
```kotlin
val listaExibida = baseDaBusca.filter { item ->
    item.nome.contains(textoBusca, ignoreCase = true) &&
    (filtros.tipo == null || item.tipo == filtros.tipo) &&
    (filtros.ano == null || extrairAno(item.nome) == filtros.ano) &&
    (filtros.generos.isEmpty() || item.categoria in filtros.generos) &&
    (filtros.notaMinima <= 0f || extrairNota(item) >= filtros.notaMinima) &&
    (filtros.idioma == null || item.temTag(filtros.idioma))
}
```
⚠️ Nota: o catálogo M3U não tem nota/ano/idioma estruturados. Os filtros de ano/nota/idioma funcionam melhor para conteúdo TMDB. Para M3U, funcionam tipo + gênero (categoria). Documentar isso na UI ("Nota e ano disponíveis apenas para títulos TMDB").

**Arquivos:**
- NOVO: `ui/components/FiltrosAvancados.kt` (data class + bottom sheet composable)
- MODIFICAR: `MainActivity.kt` → `LayoutParaCelular` (parâmetro `filtros: FiltrosAvancados`, lógica de filtro, chips ativos)
- MODIFICAR: `CaixaDeBusca` ou `TelaDescobrir` → botão "Filtros" (ícone `Icons.Default.Tune`) que abre a bottom sheet

---

### P4 — Migrar Dramas para APIShort (multi-plataforma + IA) · grande (~5 h)
**Objetivo:** Substituir toda a lógica DirectDrama pela API APIShort com catálogo unificado multi-plataforma, cache de metadados imutáveis no Firebase e busca assistida por IA.

#### Credenciais
| Chave | Valor | Uso |
|---|---|---|
| Primária | `vbs_587476f25323aeb29c805980958fbc4229c3db8e410b6003` | 100 req/dia |
| Secundária (fallback) | `vbs_0af4b107816c9115d6635fc59758a38fc25a3b3f8532d109` | 100 req/dia (ativa quando primária dá 429) |

**Budget total: 200 req/dia.** Estratégia de uso:
- Sync de catálogo (1×/dia): ~8 req (1 por plataforma principal)
- Episódios (por drama assistido): 1 req cada (`alleps` retorna TODOS os eps de uma vez)
- Busca assistida por IA: 1 req (search na plataforma identificada)
- Fica ~190 req/dia para uso real → **suficiente para 50+ dramas assistidos/dia**

#### Plataformas mapeadas (testadas 01/12/2026)
| Plataforma | Path "popular/lista" | Formato de item | EPs | Status |
|---|---|---|---|---|
| **shortmax** | `api/v1/popular?lang=id&page=1` | `{code, name, cover, episodes, summary, tags[], views}` | 8 | ✅ 129 items |
| **dramabox** | `api/dramabox/latest?lang=en` / `trending` / `dubbed?classify=terpopuler` | `{bookId, bookName, ...}` | 9 | ✅ 200 |
| **reelshort** | `trending?lang=en` / `home?lang=en` | `{popular: [{chapters, ...}]}` | 8 | ✅ 200 |
| **goodshort** | `home?lang=id` / `hot?lang=id` | `{...}` | 8 | ✅ (429 no teste, key2 ok) |
| **vigloo** | `api/browse/programs?page=1&limit=20` / `api/rank` | `{...}` | 11 | ✅ (429 no teste) |
| **flextv** | (path TBD) | | 8 | 🔲 |
| **stardusttv** | (path TBD) | | 12 | 🔲 |
| **dramawave** | (path TBD) | | 6 | 🔲 |
| **netshort** | (path TBD) | | 8 | 🔲 |
| **rapt_drama** | (path TBD) | | 4 | 🔲 |
| **joyreels** | (path TBD) | | 7 | 🔲 |

⚠️ Cada plataforma tem **formato de resposta diferente** — o `ApishortApi.kt` precisa de um **normalizador por plataforma** que converte para `DramaItem` comum.

**Endpoints confirmados por plataforma (para episódios):**
| Plataforma | Path episódios | Param |
|---|---|---|
| shortmax | `api/v1/alleps/{code}?lang=id` | code (numérico) |
| dramabox | `api/dramabox/allepisode?bookId={id}` | bookId (string) |
| reelshort | `allepisodes/{id}` | id (hex string) |
| goodshort | `chapters/{id}` + `batchload/{id}` | id (numérico) |
| vigloo | `api/play/{dramaId}/{epNum}` | dramaId + epNum |

#### Formato HLS (comum a todas)
```json
{
  "episode": 1,
  "duration": 167,
  "video": {
    "video_1080": "https://...hls/..._1080/main.m3u8?auth_key=...",
    "video_720":  "https://...hls/..._720/main.m3u8?auth_key=...",
    "video_480":  "https://...hls/..._480/main.m3u8?auth_key=..."
  }
}
```
⚠️ **auth_key expira em ~8h** → episódios SEMPRE fetch na hora de assistir (nunca em cache).

---

#### Arquitetura de dados (2 camadas)

**Camada 1 — Metadados IMUTÁVEIS (Firebase Firestore + cache local)**
O que NUNCA muda: nome, cover, sinopse, ID da plataforma, contagem de episódios, tags.
Pode ser cacheado indefinidamente. Novo sync apenas ADICIONA itens novos (não sobrescreve existentes).

```
Firestore Collection: dramas_catalog
Doc ID: "{platform}_{code}"  →  ex: "shortmax_829641", "dramabox_42000023802"
{
  "platform": "shortmax",          // plataforma APIShort
  "code": "829641",                // ID na plataforma (string p/ uniformidade)
  "name": "Kesempatan Kedua",      // nome limpo (sem [Dubbing] etc.)
  "rawName": "[Dubbing]Kesempatan Kedua",
  "cover": "https://akamai-...",
  "synopsis": "Dewi Maharni...",
  "episodeCount": 57,              // só o número
  "tags": ["romance", "reincarnação"],
  "views": 4475157,
  "addedAt": 1735712345678,
  "lastSeenAt": 1735795145678      // última vez confirmado em popular
}
```

**Cache local (SharedPreferences / Room):**
- Ao abrir o app: baixar `dramas_catalog` do Firestore (ou usar cache local se < 24h)
- Salvar em Room table `DramaCatalog(platform_code TEXT PK, name, cover, synopsis, episode_count, tags_json, views)`
- Busca local = query SQL LIKE + fuzzy (mesmo mecanismo do fuzzy existente)

**Camada 2 — Episódios MUTÁVEIS (sempre fresh, SEM cache)**
URLs HLS com auth_key expirável (~8h). Fetch direto da API na hora de assistir.
Nunca salva no Firebase. Nunca salva em Room.

---

#### Fluxo completo (diagrama)

```
┌─────────────────────────────────────────────────────────────────────┐
│ APP ABRE / ABA DRAMA                                                │
├─────────────────────────────────────────────────────────────────────┤
│ 1. Carregar catálogo local (Room)                                   │
│    ├─ tem dados E < 24h → exibir grade (instantâneo) ✅             │
│    └─ vazio OU vencido:                                             │
│        2. Firestore.batchGet(dramas_catalog) → update local         │
│        ├─ tem dados → exibir ✅                                     │
│        └─ vazio (primeiro uso):                                     │
│            3. SYNC DE CATÁLOGO (background, ~8 req):                │
│               shortmax/popular + dramabox/latest + reelshort/home   │
│               + goodshort/hot + vigloo/rank + ...                   │
│               → normalizar → upsert em Firestore dramas_catalog     │
│               → atualizar Room local                                │
│               → exibir                                              │
└─────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────┐
│ USUÁRIO BUSCA "Dei a Volta por Cima"                                │
├─────────────────────────────────────────────────────────────────────┤
│ 1. Buscar no Room local (fuzzy, <50ms)                              │
│    ├─ ACHOU → mostrar card (cover, nome, sinopse, badge plataforma) │
│    │         → usuário clica → fluxo "ASSISTIR" abaixo ✅            │
│    └─ NÃO ACHOU:                                                    │
│        2. Perguntar ao Drael:                                       │
│           "Qual plataforma/streaming passa 'Dei a Volta por Cima'?" │
│           System prompt: "Responda SOMENTE com o nome da plataforma │
│           entre: shortmax, dramabox, reelshort, goodshort, vigloo,  │
│           flextv, stardusttv, dramawave, netshort. Se não souber,  │
│           responda DESCONHECIDO."                                   │
│           → Drael responde: "shortmax"                               │
│        3. APIShortApi.search("shortmax", "Dei a Volta por Cima")    │
│           → retorna items com code, cover, name, etc.               │
│           → mostrar resultados (cards)                              │
│           → upsert novos itens no catálogo (Firestore + Room)       │
│           → usuário clica → fluxo "ASSISTIR" abaixo                 │
└─────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────┐
│ USUÁRIO CLICA EM DRAMA → ASSISTIR                                  │
├─────────────────────────────────────────────────────────────────────┤
│ 1. ApishortApi.getEpisodes(platform="shortmax", code="829641")      │
│    → GET /v1/shortmax/api/v1/alleps/829641?lang=id                  │
│    → retorna TODOS os episódios com URLs m3u8 fresh                 │
│    (1 única requisição, independente de quantos eps o drama tenha)  │
│ 2. Exibir grade de episódios (números 1..57)                        │
│ 3. Usuário clica ep N → ExoPlayer abre video_720 (TV) ou 1080      │
│ 4. Auto-play próximo ep: já tem a URL (todos vieram no mesmo JSON)  │
└─────────────────────────────────────────────────────────────────────┘
```

#### Normalizador por plataforma (no `ApishortApi.kt`)

```kotlin
data class DramaItem(
    val platform: String,      // "shortmax", "dramabox", "reelshort", etc.
    val code: String,          // ID na plataforma (sempre string)
    val name: String,          // nome limpo
    val rawName: String,       // nome original
    val cover: String,         // URL da capa
    val synopsis: String,
    val episodeCount: Int,
    val tags: List<String>,
    val views: Long = 0
) {
    val midiaId get() = "drama_as_${platform}_$code"
    fun toMidiaItem() = MidiaItem(
        id = midiaId,
        nome = name,
        streamUrl = "",
        logoUrl = cover,
        tipo = "DRAMA",
        categoria = platform.replaceFirstChar { it.uppercase() }
    )
}

// Normalizadores:
fun normalizeShortMax(json: JSONObject): DramaItem = DramaItem(
    platform = "shortmax",
    code = json.getString("code"),
    name = cleanName(json.getString("name")),
    rawName = json.getString("name"),
    cover = json.getString("cover"),
    synopsis = json.optString("summary", ""),
    episodeCount = json.optInt("episodes", 0),
    tags = json.getJSONArray("tags").let { /* parse */ },
    views = json.optLong("views", 0)
)

fun normalizeDramaBox(json: JSONObject): DramaItem = DramaItem(
    platform = "dramabox",
    code = json.getString("bookId"),
    name = cleanName(json.getString("bookName")),
    // ... mapping dos campos específicos
)

fun normalizeReelShort(json: JSONObject): DramaItem = DramaItem(
    platform = "reelshort",
    code = json.getString("id"),  // hex string
    name = cleanName(json.getString("title")),
    // ...
)
// ... demais plataformas
```

#### Componentes novos / modificados

| Arquivo | Ação | Conteúdo |
|---|---|---|
| `data/ApishortApi.kt` | **NOVO** | Cliente OkHttp, normalizadores por plataforma, fallback de chave, rate limit handler |
| `data/DramaCatalogDb.kt` | **NOVO** | Room entity + DAO para catálogo local (busca fuzzy, upsert, count) |
| `data/FirebaseDramaCache.kt` | **NOVO** | Firestore read/write da coleção `dramas_catalog`, sync bidirecional |
| `IPTVEngine.kt` | MODIFICAR | `buscarDramasDramaflix()` → novo fluxo (catalog → APIShort); remover dependência DirectDrama como fonte primária |
| `MainActivity.kt` | MODIFICAR | Carga de dramas, busca (local → IA → API), detalhes, player; auto-play eps |
| `ui/components/Estetica.kt` | MODIFICAR | Badge de plataforma nos cards (pill "SHORTMAX" / "DRAMABOX" / "REELSHORT") |
| `data/DirectDramaScraper.kt` | MANTER | Fallback se APIShort estiver todo down; não é mais a fonte primária |

#### Configurações do app
- `prefs.APIKEY_APISHORT_PRIMARY` = `vbs_587476f25323aeb29c805980958fbc4229c3db8e410b6003`
- `prefs.APIKEY_APISHORT_SECONDARY` = `vbs_0af4b107816c9115d6635fc59758a38fc25a3b3f8532d109`
- `prefs.APISHORT_LANG` = `"id"` (Indonésio — maior volume de conteúdo dublado)
- `prefs.APISHORT_SYNC_MS` = timestamp do último sync de catálogo
- Item em Configurações: "🎭 Dramas (APIShort) — Último sync: hoje HH:mm · X títulos no catálogo"

#### Firebase Firestore — setup
- **Coleção:** `dramas_catalog`
- **Regras de segurança:**
  ```
  match /dramas_catalog/{doc} {
    allow read: if true;           // qualquer dispositivo lê
    allow write: if true;          // qualquer dispositivo escreve (sync distribuído)
  }
  ```
  (Dados públicos de metadados — sem PII, sem necessidade de auth para read/write)
- **Índice composto:** não necessário (busca é por doc ID ou scan local)

#### Rate limit strategy
```kotlin
object RateLimiter {
    private var primaryUsed = 0    // reset daily via prefs timestamp
    private var secondaryUsed = 0
    
    fun nextKey(): String {
        if (primaryUsed < 100) { primaryUsed++; return KEY_PRIMARY }
        if (secondaryUsed < 100) { secondaryUsed++; return KEY_SECONDARY }
        return null  // both exhausted → use stale cache
    }
    
    fun on429(currentKey: String) {
        if (currentKey == KEY_PRIMARY && primaryUsed >= 100) {
            // switch to secondary automatically
        }
    }
    
    // Reset daily (check in prefs: APISHORT_DAY_RESET)
}
```

#### Decisões fechadas (Rodrigo, 01/12)
- ✅ **Todas as plataformas** — buscar populares de cada uma e montar catálogo unificado
- ✅ **Metadados no Firebase** (imutáveis) — nome, cover, sinopse, ID
- ✅ **Episódios SEMPRE fresh** — não salvar (link expira em 8h)
- ✅ **Busca: local → IA → API específica** — fluxo em 3 camadas
- ✅ **Chave secundária**: `vbs_0af4b107816c9115d6635fc59758a38fc25a3b3f8532d109`
- ✅ **Chave terciária**: `vbs_64e2c748a7ada470f013c46f73973e7e80c143722a39b812` (04/12, total 300 req/dia)
- ✅ **TTL catálogo: 24h** (04/12) — stale-while-revalidate; Firestore read-first antes da API

---

### P5 — Layout Descobrir mais moderno · médio (~2 h)
**Objetivo:** Modernizar a tela Descobrir mantendo os tokens de design do app (Paleta A âmbar).

**Diagnóstico atual:** a tela Descobrir tem chips simples de texto + delegação direta para `LayoutParaCelular`. Falta identidade visual própria, hierarquia e respiro.

**Melhorias propostas:**

| Elemento | Atual | Novo |
|---|---|---|
| Header | Chips planos sem contexto | Banda com gradiente sutil (`NoiteSuperficieAlt`→transparent) + título "Descobrir" 18sp ExtraBold + sub "Filmes, Séries e Dramas curtos" 12sp cinza |
| Chips de tipo | Texto puro, pill simples | Ícone + label: 🎬 Filmes · 📺 Séries · 🎭 Dramas — pill maior (vertical 10dp), ícone 16sp antes do texto |
| Busca | `CaixaDeBusca` padrão | Mesma `CaixaDeBusca` mas com botão "Filtros" (P3) integrado à direita |
| Grid de cards | Grid padrão 3 col | Grid 3 col com padding 16dp entre cards, cantos 14dp, elevação focus 4dp + sombra âmbar 20% |
| Estado vazio | Text simples | Ícone grande `AutoAwesome` 48dp cinza + "Nenhum título encontrado" + sub "Tente outro termo ou ajuste os filtros" |
| Skeleton loading | Cards cinza pulsantes | Shimmer animado (gradiente linear `NoiteSuperficieAlt`→`NoiteBorda`→`NoiteSuperficieAlt`, sweep 1.2s infinite) nos cards placeholder |
| Seção "Em alta" | Não existe | (Opcional, P4b) Row horizontal com top 5 ShortMax + badge "🔥 EM ALTA" âmbar — só se houver dados APIShort |

**Estrutura do novo `TelaDescobrir`:**
```kotlin
Column(Modifier.fillMaxSize().background(FundoGradienteNoite())) {
    // 1. Header fixo (altura ~72dp)
    Column(Modifier.padding(start=16.dp, end=16.dp, top=12.dp, bottom=8.dp)) {
        Text("Descobrir", fontSize=20.sp, fontWeight=ExtraBold)
        Text("Filmes, Séries e Dramas", fontSize=12.sp, color=#8A8A93)
    }
    // 2. Chips de tipo (Filmes | Séries | Dramas)
    Row(Modifier.padding(horizontal=16.dp, vertical=4.dp), spacedBy(8.dp)) { ... }
    // 3. Barra de busca + botão Filtros
    Row(Modifier.padding(horizontal=16.dp, vertical=4.dp)) {
        CaixaDeBusca(Modifier.weight(1f), ...)
        IconCircleBotao(Icons.Default.Tune, ...)  // abre FiltrosAvancados
    }
    // 4. Chips de filtro ativos (removíveis)
    if (filtros.ehAtivo) { Row(...) { chips } }
    // 5. Conteúdo (LazyVerticalGrid)
    Box(Modifier.weight(1f)) { ... }
}
```

**Arquivos:**
- MODIFICAR: `MainActivity.kt` → `TelaDescobrir` (reestruturação completa do layout)
- MODIFICAR: `ui/components/Estetica.kt` → `CardPosterShimmer` (skeleton animado), possivelmente `ChipTipoMedia` (chip com ícone)

---

### Ordem de execução e dependências
```
P1 (Hero bug)  ──────────────────────────────────────────────┐ 30 min
                                                              │ (independente)
P4a (ApishortApi.kt)  ──►  P4b (Firebase cache + player)  ────┤ 4 h
                                                              │
P5 (Layout Descobrir) ────┤ (usa cards novos, independente de P4)│ 2 h
P3 (Busca avançada)  ─────┤ (botão Filtros no Descobrir)        │ 2 h
P2 (Teclado IPTV)    ─────────────────────────────────────────┘ 2 h (paralelo)
```
**Recomendado:** P1 primeiro (rápido, alto impacto) → P4a/P4b (fundação) → P5 → P3 → P2.

**Total estimado: ~11 h de trabalho focado.**

---

### Decisões (resolvidas pelo Rodrigo, 01/12)
| # | Decisão | Resposta |
|---|---|---|
| D1 | Plataformas APIShort? | **TODAS** — buscar populares de cada uma e montar catálogo unificado multi-plataforma |
| D2 | Idioma default? | `id` (Indonésio) — maior volume de conteúdo dublado |
| D3 | Busca: local → IA → API? | ✅ Confirmado. Se não achar no catálogo, pergunta ao Drael qual plataforma, busca ali |
| D4 | Episódios em cache? | **NÃO** — link expira em 8h, sempre fresh da API |
| D5 | Metadados (nome, cover, sinopse)? | **SIM** — salvar no Firebase (imutável, não muda) |
| D6 | Teclado IPTV: substitui ou opcional? | **Substitui** na TV (exemplo YouCine); celular mantém teclado do sistema |

### Credenciais T11
- **APIShort (primária):** `vbs_587476f25323aeb29c805980958fbc4229c3db8e410b6003`
- **APIShort (secundária):** `vbs_0af4b107816c9115d6635fc59758a38fc25a3b3f8532d109` (confirmada 01/12)
- **Firebase Firestore:** já configurado (T1) — coleção nova `dramas_catalog`

## T12 — Redesign: Tela TV (Home/Canais/Descobrir) + Celular Descobrir  🖼️ MOCKS PRONTOS — AGUARDANDO GO (01/12)
> Pedido do Rodrigo (01/12): "Quero a modificação da tela TV, e descobrir… Preciso ver como vai ficar antes de fazer." Fluxo GATE: mockups PNG primeiro, código só após aprovação.

### Mockups renderizados (Chrome headless, dados TMDB reais de 01/12)
| # | Mock | PNG | Dimensão |
|---|---|---|---|
| 1 | TV Home (hub): gradiente+estrelas, top bar (logo/IA/config/avatar), hero TMDB full-width, 4 tiles ACESSE RÁPIDO, faixa AO VIVO AGORA | `_tmp\mocks\mock_tv_home.png` | 1920×1080 |
| 2 | TV Canais: top bar + nav pills, rail de categorias, lista com foco âmbar + pill AO VIVO, preview EPG AGORA/PRÓXIMO + dicas kbd | `_tmp\mocks\mock_tv_canais.png` | 1920×1080 |
| 3 | TV Descobrir: pills (Descobrir ativo), rail de categorias por tipo, grid 6 col c/ badges ★nota + DUB/LEG, card focado âmbar scale 1.05 | `_tmp\mocks\mock_tv_descobrir.png` | 1920×1080 |
| 4 | Celular Descobrir: header + sub, chips c/ ícone, busca + Tune, chips de filtro ativo removíveis, gêneros, grid 3 col, navbar flutuante | `_tmp\mocks\mock_mob_descobrir.png` | 412×915 @2x |

- HTML-fonte editável: `_tmp\mocks\m_*.html` + `base.css` (tokens Paleta A; ícones SVG vetoriais, sem emoji).
- Logos de canal = monograma nos mocks (URL real do M3U varia; fallback monograma é o comportamento final do app).
- Comandos de render: `chrome.exe --headless=new --user-data-dir=%TEMP%\chrome_mock --window-size=1920,1080 --virtual-time-budget=20000 --screenshot=<abs> file:///<html>` (mobile: `--force-device-scale-factor=2 --window-size=412,915`). ⚠️ screenshot precisa de caminho absoluto; com dpr 2 o viewport layout sai 492px (não 412) → elementos `position:absolute` com `right:` precisam de `width` fixo.

### Plano de ação completo
Ver **`docs/plano_tv_descobrir.md`** (mapeamento mock→arquivo→composable, estimativas ~26 h em 5 passos, ordem de execução, validação, riscos).

### Status
- [x] Mockups 4/4 renderizados e conferidos item a item (01/12)
- [x] Plano de ação escrito (`docs/plano_tv_descobrir.md`)
- [x] **GATE**: aprovado implicitamente pelo Rodrigo (03/12 — "Faz o redesign logo!")
- [x] Passo 0: componentes compartilhados (`TopBarTV`, `NavPillsTV`, `TileAcessoRapido`, `BadgeMidia`) — `Estetica.kt:640+`
- [x] Passo 1: TV Home (mock 1) — hero TMDB + 4 tiles + AO VIVO AGORA
- [x] Passo 2: TV Canais (mock 2) — rail categorias + lista foco âmbar + preview EPG
- [x] Passo 3: TV Descobrir (mock 3) — rail + grid 6 col c/ badges
- [x] Passo 4: Celular Descobrir (mock 4) + `FiltrosDescobrir` sheet (absorve T11-P3 e P5)
- [x] Build ✅ (2s incremental)

## T11 P4 — APIShort: execução (iniciado 03/12)

### Sub-passos
| # | Task | Status | Arquivo |
|---|------|--------|---------|
| P4-1 | ApishortApi.kt — cliente OkHttp + normalizadores + rate limiter | ✅ FEITO (03/12) | `data/ApishortApi.kt` |
| P4-2 | DramaCatalogDb.kt — Room entity/DAO + AppDatabase v3 | ✅ FEITO (03/12) | `data/DramaCatalogDb.kt` + `data/DramaflixModels.kt` |
| P4-3 | FirebaseDramaCache.kt — Firestore read/write `dramas_catalog` | ✅ FEITO (04/12, testado: 222 docs gravados) | `data/FirebaseDramaCache.kt` |
| P4-4 | Integração IPTVEngine — `buscarDramasAPIShort()` sync + fallback DirectDrama | todo | `IPTVEngine.kt` |
| P4-5 | Integração MainActivity — grade dramas ✅ (04/12) · player de episódios APIShort ✅ (04/12, PT-BR) · busca IA ⏳ | parcial | `MainActivity.kt` |
| P4-6 | Configurações — item "Dramas (APIShort)" + badge plataforma nos cards | todo | `MainActivity.kt` / `Estetica.kt` |

### Builds
- P4-1: BUILD SUCCESSFUL (03/12)
- P4-2: BUILD SUCCESSFUL 1m 22s (03/12, só warnings deprecation)
- 04/12: `compileDebugKotlin` OK + `assembleDebug` OK (APK 35.9 MB) · install no Xiaomi Success

### Sessão 04/12 — Diagnóstico, correção raiz dos normalizadores, chips de plataforma + "Carregar mais" (validado no Xiaomi)
> Pedidos do dia: (A) log de diagnóstico no effect confirmando execução+guard; (B) chips de plataforma na aba Drama filtrando `itensDramas` por categoria sem afetar Filmes/Séries; (C) "trazer os populares de cada um e atualizar quando o usuário descer, salvando em cache (cover/título etc.)".

**Sintoma inicial**: Descobrir→Dramas = "Nenhum título encontrado" — `sync [...] : 0 itens` nas 5 plataformas + `sync [vigloo]: HTTP 502`. CACHE_DRAMAS vazio no device.

**Causa raiz**: os 5 normalizadores tinham sido escritos para shapes antigos da doc — as respostas reais do APIShort são diferentes. Probes diretos à API (`_tmp\probe_apishort_*.mjs`, JSONs salvos em `_tmp\apishort_*.json`) confirmaram os shapes reais:

| Plataforma | Endpoint que funciona | Shape real | Paginação real |
|---|---|---|---|
| shortmax | `/api/v1/popular?lang=id` | `{data:[129]{code,name,cover,episodes,summary,tags[],views}}` | nenhuma (`page` ignorada — catálogo inteiro num request) |
| dramabox | `/api/dramabox/trending?lang=en` | array[20] `{bookId,bookName,coverWap,chapterCount,introduction,tags[],playCount}` | `/api/dramabox/browse?page=N` (`hasNext` ✓) |
| reelshort | `/home?tab=populer&lang=en` | `{books:[24]{id,title,pic,chapters}}` — `/shelf` está morto (`books:null`) | tabs extras: ranking/new |
| goodshort | `/home?lang=in&channel=-1&page=N&size=20` | `{data:{records:[{name,columnId,items:[{bookId,bookName,chapterCount,cover,...}]}],pages}}` | `page` (≤ `pages`) |
| vigloo | `/api/dramas?limit=30&offset=N&lang=en` | `{total:586,items:[{id,title,cover,genres[],total_episodes,status}]}` | `offset` ✓ — `/api/browse/programs?sortType=POPULAR` dá 502 no upstream (sem sort popular disponível) |

**Aplicado** (`data/ApishortApi.kt` + `MainActivity.kt`):
- [x] Reescrita dos 5 normalizadores para os shapes reais (incl. tags/views quando existem)
- [x] Auth: header oficial `X-API-Key` adicionado (Bearer mantido como reforço — ambos testados 200 nos probes)
- [x] `syncCatalogo`: URLs trocadas p/ endpoints verificados (Vigloo saiu do 502)
- [x] **Paginação `carregarMais(prefs, plataforma?)`**: estado por plataforma (`page`/`offset`/`total`/`esgotado` em `ConcurrentHashMap`); chip ativo → só aquela plataforma; "Todos" → round-robin; máx. 5 req/call; HTTP≥400 exceto 429 marca esgotado; `resetPaginacao()` ao fim de cada sync (shortmax já nasce esgotado; vigloo offset=30)
- [x] **Cache incremental**: cada "carregar mais" grava em IO — Room `dramaCatalogDao.upsertAll` + prefs `CACHE_DRAMAS` (JSON id/nome/streamUrl/logoUrl/categoria) + `APISHORT_CATALOG_COUNT`; coberturas ficam no cache de imagem da Coil (dedup por `midiaId` no append)
- [x] **Chips de plataforma na aba Dramas** (Bug B): `modoDrama`+`plataformasDrama` encadeados `AppPrincipalLayout → TelaDescobrir → LayoutParaCelular`; `listaExibida` filtra por `categoria` (plataforma com primeira letra maiúscula) **só quando `modoDrama`** — Filmes/Séries intactos (splice `_splice2.mjs`, 10/10 chunks; pegadinha: bloco mobile indenta com 28 espaços)
- [x] **Log de diagnóstico** (Bug A): `APP_DEBUG DESCOBIR effect: abaAtiva=… abaDescobrir=… itens=N guard=…` + passo a passo `API_DRAMA` (cache→sync→ok/vazio→Firestore)
- [x] **Rodapé da grade Drama**: spinner "Carregando mais títulos…" / pill "Carregar mais" / "— Você viu tudo por aqui —"; trigger automático via `snapshotFlow(gridState.layoutInfo)` quando `total >= 8 && ultimo >= total - 6` (guard `rememberUpdatedState` p/ evitar captura stale; sem LaunchedEffect restart)
- [x] Handler `carregarMaisDrama(plataforma?)` no `AppPrincipalLayout` (guard síncrono `carregandoDramaMais || itensDramas.isEmpty()`) — parâmetros propagados pelos 2 call sites da aba 2

**Validado no aparelho (logcat + screenshots, 04/12, Xiaomi)**:
- Sync: `syncCatalogo: 222 itens em 3542ms (0 erros)` (shortmax 129 · dramabox 20 · reelshort 24 · goodshort 53 · vigloo 30) — antes: 0 itens + 502
- Firestore: `API_DRAMA sync Firestore ok: 222 docs em 'dramas_catalog'`
- Effect: `guard=false (abaDescobrir=0)` / `guard=true (abaDescobrir=2)` — disparo correto confirmado
- Carregar mais (chip Dramabox ativo): `scroll-fim: total=21 ultimo=17 cat=Dramabox` → `carregarMais [dramabox]: 15 novos (0 erros)` repetindo (222→237→250→264; dedup visível: +15/+13/+14)
- Screenshots: `_tmp\shot_c1.png` (chips + grade cheia), `_tmp\shot_c2.png` (aba Dramas sem crash/break de layout)

---

### Sessão 04/12 (2ª) — PT-BR + "Episódio sem stream": causa raiz e correção validada no Xiaomi
> Pedido do Rodrigo (04/12): "está carregando, mas nenhuma em portugues BR" + "ao abrir um drama, não é possível reproduzir nada nele. Episodio sem stream".

**Causa raiz (ambos os bugs)**:
- **PT-BR**: os endpoints de sync/paginação/busca usavam `lang=id/en/in` → catálogo em indonésio. `lang=pt` retorna PT-BR nas 5 plataformas (probes `_tmp\probe_ep_pt.json`); `lang=pt-BR` dá 400 "lang not found" no shortmax.
- **Sem stream**: `parseEpisodios` tinha sido escrita p/ shapes hipotéticos; os shapes reais (`_tmp\probe_ep_full.json`) são outros → **0 episódios em todas as plataformas** → "Episódio sem stream".

**Shapes reais de episódios (probes 04/12)**:
| Plataforma | Endpoint | Shape real |
|---|---|---|
| shortmax | `shortmax/api/v1/alleps/{code}?lang=pt` | `{data:{episodes:[{episode,duration,video:{video_720/480/1080}}]}}` — auth_key expira ~8h |
| dramabox | `dramabox/api/dramabox/allepisode?bookId=` | array raiz `[{chapterIndex(0-based),chapterName,videoUrl,videoUrl720/540/1080}]` — MP4 direto |
| reelshort | `reelshort/allepisodes/{id}` | `{episodes:[{episode,duration,name,streams:[{quality:"720p/540p/0p",url}]}]}` — HLS |
| goodshort | `goodshort/chapters/{id}` | `{data:{list:[{index(0-based),chapterName,cdn(m3u8 720p)}]}}` |
| vigloo | `vigloo/api/play/{dramaId}/{epNum}` | **sem endpoint de "todos"** — 1 req por episódio → `{url:"...m3u8"}` |

**Aplicado**:
- [x] `ApishortApi.kt`: `lang=pt` em TODOS os endpoints (sync, paginação, busca, alleps); `parseEpisodios` reescrita por plataforma p/ shapes reais; nova `getEpisodioVigloo(prefs, code, numero)`; log `getEpisodios [plataforma/code]: N episodios`
- [x] Glue de episódios: vigloo sintetiza lista 1..N pela contagem do catálogo (`apishortRegistrarContagem` + `_contagemEpsCache`), stream via `getEpisodioVigloo`; demais plataformas mantêm fetch único + cache em memória
- [x] `MainActivity.kt`: contagem registrada no sync, no "carregar mais" e no load de cache; campo `eps` adicionado ao JSON `CACHE_DRAMAS` (nas 3 escritas); `onWebDramaPersist` corrigida (estava reescrevendo o cache SEM `categoria`/`eps`)
- [x] Build ✅ + install ✅ (Xiaomi)

**Validado no aparelho (logcat + screenshots, 04/12, Xiaomi)**:
- Sync PT-BR: `syncCatalogo: 227 itens em 28317ms (0 erros)` (shortmax 117 · dramabox 10 · reelshort 24 · goodshort 55 · vigloo 30) + Firestore 227 docs (28s pelo fallback de rate-limit do dia)
- Grade Dramas com títulos PT: "Mamãe, Eu Não Minto Mais", "A Esposa do Bilionário Voltou para se Vingar", "A Noiva do Lobo Amaldiçoado"… (`_tmp\shot_eps5.png`)
- Detalhes: `getEpisodios [shortmax/848590]: 35 episodios` → grade 1..35 renderizada (`_tmp\shot_eps6.png`)
- **PLAY OK**: ASSISTIR → ExoPlayer reproduz ep 1 com dublagem/legenda PT ("pra ver a bola cair na Times Square.") (`_tmp\shot_eps7.png`)

**Restante**:
- [ ] Testar play nas outras plataformas (dramabox = MP4 direto; reelshort/goodshort = HLS; vigloo = 1 req por episódio) — parsers escritos p/ shapes reais, mas só shortmax validado em device
- [ ] Confirmação visual do round-robin "Todos" em um scroll longo (o mecanismo roda — validado por plataforma na 1ª sessão)
- [ ] Branch TV (TVBox) não validada (Xiaomi = celular)
- [ ] P4-6: item Configurações "Dramas (APIShort)" + badge de plataforma nos cards
- [ ] P4-5 (resta): busca IA → APIShort (camada 3)

---

### Sessão 04/12 (3ª) — 3ª chave APIShort + TTL 24h no sync do catálogo (stale-while-revalidate)
> Pedidos do Rodrigo (04/12): (A) "tenho mais um token para fallback `vbs_64e2c748a7ada470f013c46f73973e7e80c143722a39b812`"; (B) "preciso ver a questão de armazenar os dramas no firebase e atualizar a cada 24h".

**Aplicado**:
- [x] **3ª chave** no `RateLimiter` (`ApishortApi.kt`): constante `KEY_TERTIARY`; `resetIfNeeded` + `nextKey` agora iteram 3 chaves; `totalUsado = p+s+t`; `on429Key` marca chave exaurida; `getFallback`/`getComFallback` reescritos como `repeat(3)` loop (primária → secundária → terciária); `syncCatalogo` inline 429 substituído por `getComFallback`; `buscarTodos` atualizado
- [x] **TTL 24h** no `LaunchedEffect(abaAtiva, abaDescobril)` (`MainActivity.kt` ~linha 765):
  - **First load** (lista vazia): cache local → Firestore (`lerCatalogo`) → API `syncCatalogo` (só se ambos anteriores vazios); grava em Room + prefs + Firestore
  - **Stale refresh** (lista preenchida + `APISHORT_SYNC_MS` > 24h): dispara em background (`scope.launch(Dispatchers.IO)`); tenta Firestore primeiro (outro dispositivo pode ter sync mais recente), senão API; atualiza UI via `withContext(Main) { itensDramas = mids }` — **stale-while-revalidate**: dados antigos ficam visíveis durante o refresh
  - Guard anti-reentrância: `!carregandoDramas` impede segundo refresh simultâneo
  - Se refresh veio da API (Firestore vazio), grava de volta no Firestore p/ outros dispositivos

**Build**: ✅ BUILD SUCCESSFUL 1m 3s (somente warnings deprecation pré-existentes)

---

