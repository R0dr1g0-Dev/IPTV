# Brief de motion — splash HORIZONTAL do Romi Play (para a EAA criar o vídeo)

> Dono: Rodrigo · Pedido: 19/12/2026 (T437) · Entregável: `splash_video_h.mp4`
> O app já tem o splash vertical em `app/src/main/res/raw/splash_video.mp4` (720×1280).
> Este documento descreve o vídeo NOVO, horizontal (16:9), para as TVs.

## 1. Objetivo
Splash de abertura do app **Romi Play** (IPTV) reproduzido nas TVs (landscape):
marca + tagline + sensação de "catálogo passando", na identidade da marca
(preto/meia-noite + âmbar/dourado).

## 2. Ficha técnica (obrigatória)
| Item | Valor |
|---|---|
| Container/codec | MP4 · H.264 (High) · yuv420p |
| Resolução | **1280×720** (16:9 horizontal) |
| FPS | 24 (ou 30) |
| Duração | 4 a 6 segundos |
| Bitrate alvo | ≤ 2 MB no arquivo final |
| Flags | `+faststart` (moov no início) |
| Áudio | opcional — o app mute (`volume = 0`); se tiver, AAC mono suave |
| Nome do arquivo | `splash_video_h.mp4` |
| Destino no repo | `app/src/main/res/raw/splash_video_h.mp4` (troca 1:1, o código não muda) |
| Loop | não — vídeo único; o app libera a home ao terminar (ou no teto de 6 s) |

## 3. Identidade / paleta
| Uso | Cor |
|---|---|
| Fundo | `#0F0F13` (meia-noite) · superfície `#18181F` |
| Âmbar de ação | `#F08C1B` (gradiente) · `#FFD469` (brilho/destaque) |
| Texto | branco `#F5F5F5` · suave `#9A9AA5` |
| Logo | `webapp/brand/logoA.png` (ou logoB/logoC) + wordmark `romi_wordmark_play.png` |
| Tagline | "Seu cinema em um só lugar" |

Referências de estilo (mesma marca, outros formatos):
`webapp/brand/romi_play_intro_curta.gif`, `romi_play_splash.mp4`,
`romi_play_elastico.mp4` (elasticidade do logo), `romi_grade_2x2.png` (grade de cards).

## 4. Storyboard (6 s)
1. **0.0–1.0 s** — fundo `#0F0F13` com partículas/estrelas quase paradas; brilho
   âmbar crescendo ao centro (anticipação).
2. **1.0–2.5 s** — logo Romi Play entra com efeito ELÁSTICO (overshoot leve) +
   raio de luz âmbar; wordmark "ROMI PLAY" fade-in logo abaixo.
3. **2.5–4.5 s** — atrás, grade de cards de canais/filmes flutuando em perspectiva
   lenta (sensação de catálogo vivo); o lockup logo+wordmark permanece legível no
   centro.
4. **4.5–6.0 s** — tagline "Seu cinema em um só lugar" aparece; tudo fade para
   `#0F0F13` (sem cauda preta longa: o fade termina até 5.6 s).

## 5. Enquadramento / safe zone
- Manter logo, wordmark e tagline dentro da **zona central de 90%** (overscan de TV).
- Nada de texto fino < 24 px de altura em 720p (televisão se lê de longe).
- Sem bordas pretas laterais: o fundo preenche o quadro inteiro.

## 6. Critérios de aceite
- [ ] Abre em qualquer player, 1280×720, ≤ 2 MB, faststart.
- [ ] Toca no ExoPlayer da TVBox (SurfaceView) sem frame preto inicial longo.
- [ ] Marca idêntica às referências (mesmo logo/paleta).
- [ ] Termina sozinho (STATE_ENDED) antes de 6 s ou no máximo em 6 s.
- [ ] Nome `splash_video_h.mp4` → copiar para `app/src/main/res/raw/` e rebuildar:
      a TV passa a tocar o novo (celular continua com o vertical `splash_video.mp4`).

## 7. Como testar depois
```bat
adb -s 192.168.1.76:8989 install -r app\build\outputs\apk\release\app-release.apk
```
(ou trocar o arquivo e rebuildar; não há cache de vídeo no device.)