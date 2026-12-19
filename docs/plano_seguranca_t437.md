# T437 — Plano de segurança do Firebase + splash horizontal na TV

> 19/12/2026 · sonda sem credencial: `node _tmp/_probe_rules.mjs`
> Splash: `res/raw/splash_video_h.mp4` (1280×720, gerado com ffmpeg-static a partir do vertical).

## 1. O que a sonda mostrou (sem auth, REST público)
| Coleção | Status hoje | Esperado com a regra nova |
|---|---|---|
| `usuarios/{email}` | **200** (lê sem login!) | 403 sem auth |
| `sessoes` | 200 | 200 (aberto por enquanto) |
| `user_favoritos` | 200 | 200 (aberto por enquanto) |
| `user_prefs` | 200 | 200 (aberto por enquanto) |
| `dramas_catalog` | 200 | 200 (aberto) |

**Conclusão**: o `usuarios` lendo sem login = a regra publicada no console NÃO é a do
`firestore.rules` (ou não foi publicada). O repo já tem o arquivo certo
(`firestore.rules`, commit de hoje) — colar em Firestore → Regras → **Publicar** e
rodar a sonda de novo: `usuarios` tem que virar **403**.

## 2. O que precisa corrigir (lista)
1. **Publicar a regra dos `usuarios`** (auth obrigatório pra ler o doc do painel).
   Sonda: 200 → 403 sem auth.
2. **Escrita de `user_*`**: hoje qualquer um escreve qualquer doc. Apertar pra
   `request.auth.token.email == email` DO DOCUMENTO — mas só depois que o fluxo
   "Continuar sem conta" (painel padrão, favoritos locais) migrar; senão quebra o
   device deslogado.
3. **`sessoes/{id}`**: cria/pareamento por código precisa criar sem auth (QR e
   controle celular↔TV). Manter aberto + **limpeza**: doc de sessão velha nunca
   morre → plano: job diário (function ou no app) que apaga sessão com mais de
   7 dias, ou regra de create exigindo campo `code` presente.
4. **`dramas_proprios`/`dramas_catalog`**: leitura aberta ok (webapp sem login em
   alguns lares); escrita = admin (auth).
5. **Regressão**: rodar `node _tmp/_probe_rules.mjs` depois de CADA mudança de
   regra (30 s) — a sonda é o teste de segurança repeats do plano.

## 3. Plano de ação (ordem)
- [x] A1 sonda sem credencial escrita (`_tmp/_probe_rules.mjs`).
- [x] A2 `firestore.rules` no repo como fonte da verdade.
- [x] A3 Rodrigo: colar `firestore.rules` no console → Publicar → sonda rodou:
      **usuarios 403 sem auth (GET e PATCH)** e 200 no aberto; app logado lê normal
      (home TVBox com dados). Fecho 19/12 — o bug do “200 teimoso” foi o wildcard
      `/{document=**}` (matches são OR).
- [ ] A4 Apertar escrita de `user_*` por e-mail do auth (depois do passo "sem conta" migrar).
- [ ] A5 Limpeza de `sessoes` velhas (function ou job no app).
- [ ] A6 Escrita de `dramas_*` = auth.

## 4. Splash horizontal na TV (feito hoje)
- `splash_video.mp4` = 720×1280 (vertical). Render com ffmpeg-static
  (`_tmp/node_modules/ffmpeg-static/ffmpeg.exe`): `splash_video_h.mp4` 1280×720 =
  vídeo central + fundo desfocado escuro (estilo shorts) — nada é cortado.
- `TelaSplash(ehTelevisao)`: TV usa `R.raw.splash_video_h`, celular mantém o vertical.
- Se um dia quiser o motion design "de verdade" horizontal (o tal MD): trocar o
  arquivo `splash_video_h.mp4` por outro com o MESMO nome — o app não muda nada.