# Plano — App de Smart TV (T36): Tizen + Web App · 11/12/2026

> Diretriz do Rodrigo: “vamos começar com o APP de Smart TV, Tizen (que já funciona para
> ambos os dispositivos) e Web App (funciona em iPhone, em Smart TV, Firestick).”

## 1. Ideia central — UMA base de código, quatro telas

Um único **Web App** (HTML/CSS/JS vanilla, sem framework, sem build) roda em tudo:

| Alvo | Como roda | Observações |
|---|---|---|
| **Samsung TV (Tizen)** | Web app empacotado (`.wgt` + `config.xml`), ou direto pelo navegador da TV | D-Pad: setas/OK/voltar via eventos de teclado |
| **Fire Stick** | Navegador/Silk (Chrome/Chromium embutido) | Mesmo site; instalar atalho na home do Fire TV |
| **iPhone/iPad** | Safari + “Adicionar à Tela de Início” (manifest PWA) | HLS nativo do Safari (sem precisar de hls.js) |
| **PC/navegador** | Local ou hospedado | Desenvolvimento e teste |

Por que vanilla JS: Tizen WebKit, Silk do Fire TV e Safari antigos são o elo mais fraco —
quanto menos JS moderno, melhor. hls.js é a ÚNICA dependência (vendorizada em `webapp/vendor/`).

## 2. Dados (mesmas fontes do app Android)

| Uso | URL |
|---|---|
| Índice M3U | `https://bin2.painelr.top/s/<user>/<pass>/download_m3u/` (user/pass salvos em `localStorage`, padrão `n24db55`/`rdqatu8`) |
| Canais | `…/list_lives/` — 2.878 entradas `type="stream"`, URL sem extensão → **`.m3u8` appending** (HEAD confirma `application/vnd.apple.mpegurl`; sem ele o servidor responde `video/mp2t`, que o navegador não toca) |
| Filmes | `…/movie_categories/` → `…/list_movies/<id>/` — `type="video"` com capa TMDB e `.mp4` (nativo no navegador). “VER TUDO” (id 0) vem vazio → agregar categorias como o Android faz |
| EPG | `http://zed7.top/xmltv.php?username=…&password=…` (~18 MB) → `DOMParser`, cache em **IndexedDB** por dia, agora/próximo por canal (match normalizado tvg-id/nome) |

## 3. Estrutura

```
webapp/
├── index.html          ← UI única (topbar + abas Ao Vivo/Filmes + player overlay)
├── css/style.css       ← tema escuro do app (#0F0F13 / âmbar #F5A623)
├── js/m3u.js           ← parser #EXTINF (type/tvg-id/tvg-logo/group-title)
├── js/epg.js           ← fetch+parse XMLTV, cache IndexedDB, now/next
├── js/app.js           ← estado, abas, grids, busca, D-Pad, player, settings
├── vendor/hls.min.js   ← hls.js 1.x (única dependência)
├── manifest.webmanifest + icon.webp   ← PWA (Tela de Início no iPhone)
└── tizen/
    ├── config.xml      ← widget Tizen (profile tv-samsung)
    ├── build_wgt.ps1   ← zipa webapp/ → dist/meuapp-iptv.wgt
    └── README.md       ← instalação (TV App Installer / tizen CLI / dev mode)
```

## 4. Funcionalidades do MVP

- **Ao Vivo**: chips de grupos (`group-title`), grid de canais (logo + nome, `loading="lazy"`), busca global, player fullscreen com agora/próximo (EPG) e botão voltar.
- **Filmes**: chips de categorias, grid de pôsteres, play mp4 nativo.
- **Player**: hls.js quando suportado; Safari/iPhone usa HLS nativo; fallback: se `<id>.m3u8` falhar, tenta a URL crua (mp2t) e mostra erro amigável.
- **Configurações**: user/senha/base → `localStorage` → recarrega dados.
- **D-Pad**: setas movem o foco, OK clica, Back/Voltar fecha overlay — essencial para Tizen/Fire TV.
- **Toque**: celular/tablet/Fire Stick com controle.

## 5. Fases

1. **MVP (agora)** — Web App funcional servido local (`python -m http.server`), testado no celular via adb.
2. **Tizen** — gerar `.wgt`, instalar na Samsung TV do Rodrigo, validar D-Pad e performance do WebKit.
3. **Hospedagem** — decidir: Vercel (igual `pwa-servicos`) ou PC/servidor da casa; sem hosting, TV/Firestick precisam de URL reachable (IP local funciona na LAN).
4. **Pós-MVP** — Séries (episódios), favoritos, “continuar assistindo”, login Firebase (quando existir o `google-services.json`/projeto), séries com temporada.

## 6. Riscos / pontos de atenção

- **EPG 18 MB** por sessão → cache IndexedDB obrigatório; parsing em background com tela de “carregando”.
- **Match EPG×M3U**: tvg-id do painel (“UFC TV: Canal 01”) difere dos ids do XMLTV (“Animalplanet.br”) → normalização + fallback por nome (mesma estratégia de aliases do Android).
- **WebKit antigo (Tizen/Fire TV)**: sem módulos ES, sem optional chaining em contextos velhos → scripts clássicos e JS conservador.
- **Autoplay com som**: exige gesto do usuário (tap no canal) — ok no fluxo; no Tizen, `video.play()` pós-clique funciona.
- **HTTPS × HTTP**: painel é http/https misto; se o site for hospedado em https, repetir `http://` do painel pode dar mixed-content → testar no Fire TV/Samsung.

## 7. Como testar hoje

```bat
cd webapp
python -m http.server 8080
:: celular/TV na mesma rede → http://<IP-DO-PC>:8080
```

Pacote Tizen: `powershell webapp\tizen\build_wgt.ps1` → `webapp\dist\meuapp-iptv.wgt`.