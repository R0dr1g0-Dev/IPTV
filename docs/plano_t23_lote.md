# T23 — Plano atualizado (06/12 · pedidos Rodrigo) — AGUARDANDO APROVAÇÃO

> Substitui/complementa o `plano_t20_tvbox.md`. Regras do jogo: **testes só no Xiaomi**; TVBox ProEletronics só com autorização. Pendências vivas em `docs/progresso.md`.

## P1 · Teclado próprio na TVBox (estilo Youcine) 🔤
**Problema**: teclado nativo do Android na caixa é ruim de navegar/fechar (T20-P1 só amenizou).
**Referências**: Youcine tem teclado próprio (`ic_remote_keyboard_gov4cine` no decomp de `_tmp/gocine/gov4x/res/`); padrão Remote Keyboard/SmartTube — grade de letras com foco visível.
**Plano**: novo `TecladoTv.kt` (composable, D-pad-first):
- Grade QWERTY em linhas + linha de números/símbolos; tecla **Acentos** alterna Ç/Á/É/Í/Ó/Ú/Ã/Õ;
- Foco NAVIGABLE por setas (foco = pill âmbar como os outros focos do app), ENTER digita, BACK apaga carácter / fecha, LONG-PRESS repete backspace;
- Botões: ✓ OK (fecha e confirma) · ⌫ apagar · espaço · 123;
- Integra nos pontos de digitação da TV: busca geral, busca Dramas, login (se houver campo na TV), pesquisa YouTube/IAs;
- Celular continua com IME nativo (nada muda lá).

## P2 · Segurança do Firestore 🔒
**Problema**: banco "completamente exposto" — regras em modo teste (`allow read, write: if true`): qualquer um com as URLs lê/escreve TUDO.
**Plano**:
```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /usuarios/{email} {
      allow read: if request.auth != null && request.auth.token.email == email;
      allow write: if false;            // Rodrigo edita pelo console
    }
    match /dramas_catalog/{id} {
      allow read: if request.auth != null;
      allow write: if request.auth != null;   // sync do app (só logado)
    }
    match /drama_episodes/{id} {
      allow read: if request.auth != null;
      allow write: if request.auth != null;   // eps compartilhados entre dispositivos
    }
  }
}
```
- Checagem no app: **sync (catálogo/eps) só roda após login** — se o boot sincroniza antes do auth, mover para depois (senão quebra);
- Bônus: sem login, nada vaza; o Firebase Auth já existe desde o T1.

## P3 · ESPN-only + PLACAR + abrir direto no canal ⚽
**Problemas**: (a) placar não aparece nos cards; (b) clique no jogo abre lista "Onde assistir?" e exige escolher; (c) SportsDB é fonte duplicada.
**Plano**:
1. **Remover `SportsDbApi.kt`** e todo o caminho dele em `TelaJogos` (cache disco `SPORTSDB_*`, regra 3h, cooldown manual, seção "API de Jogos" das Configurações, header "· TheSportsDB"). **ESPN vira a única fonte** de agenda/jogos/classificação (já é "pra tudo" desde T9);
2. **Placar sempre visível**: ao vivo/encerrado → `${scoreCasa} x ${scoreFora}` do `displayValue` da ESPN (vermelho se AO VIVO); não começou → horário local + sinal;
3. **Clique → canal direto** (Rodrigo 06/12: "sempre tem canal, são 2000+ — só precisa descobrir onde está passando"): **DIÁLOGO MORTO**. Escolha automática em cascata:
   - (1) canal da EPG passando a liga/dois times **agora** (matcher T9);
   - (2) EPG não resolveu → heurística por nome: grupo `KW_STREAMING` casando com o time/liga (ex.: "Premiere", "ESPN", "Cazé") varrendo os 2000+ canais;
   - (3) último recurso → primeira estação do grupo de maior afinidade com o mandante. Nenhum caso abre diálogo.

## P4 · Desempenho TVBox — RODADA 2 🐢 ("melhorou, mas não resolveu")
**Contexto**: T21b achou run-from-apk (JIT puro) e correu `pm compile -m speed` (vdex 82 MB) → melhorou. Falta o passo definitivo:
1. **Baseline Profile** (explicação abaixo ↓) — `androidx.baselineprofile` plugin + profile gerado NA PRÓPRIA BOX (macrobenchmark de boot/home/player) e commitado no repo → AOT concentrado nos caminhos quentes a cada instalação;
2. **RGB_565** nos bitmaps de pôster/badge (Coil `BitmapConfig.RGB_565`) → ~metade da memória de imagem (heap 80/100 MB na box);
3. **Matar re-tentativas do GMS morto** (CastContext ~5 s, parcel=1724): cast lazy/desligado quando `packageManager` marca GMS indisponível;
4. Medir antes/depois: mesmos `dumpsys gfxinfo` (p50/p90) + tempo até `Inicialização concluída`. Meta: scroll p90 ≤ 150 ms, boot frio < 8 s.

> **O que é Baseline Profile (resumo p/ Rodrigo)**: hoje o Android *interpreta* o código Kotlin/Compose e vai compilando em tempo de execução (por isso os primeiros minutos na box são lentos). Baseline Profile é um arquivo que diz "esses métodos são os mais quentes — compila AOT deles na instalação". Resultado: segunda execução em diante abre e rola mais rápido, sem depender do `pm compile` manual por adb. Custa ~100 KB no APK e um pouco de build.

## P5 · IA rápida p/ filmes/séries — análise feita 06/12 ⚡
**Medições de hoje (PC, `_tmp/drael_bench.mjs`)**: Drael-v1 → **TTFB 1,0 s mas TOTAL 120 s** (1520 chunks) — lento de verdade. Rodrigo quer: **gratuito + rápido + JSON**.

**Análise da LUZIA (candidata do Rodrigo)**:
- Site é Next.js; achat usa `/api/poc/chat` + `/api/guest-session`, mas o guest-session **exige Turnstile (anti-bot de navegador)** → **não existe API HTTP pura** sem browser;
- Logo: o caminho é **WebView** — e o código já existe dormente no app (`callLuziaViaWebView` em `AdrianRepository.kt`, marcado [LUZIA OFF] do Lote 4); o `MainActivity` mantém a WebView **persistente** → a sessão anônima NÃO morre entre usos (resolve o "pede login toda hora": é uma sessão só, viva enquanto o app viver);
- Screenshot do Rodrigo mostra Luzia respondendo "Filmes suspense 2026" em **JSON puro com título/gênero/sinopse/elenco/lançamento BR em ~segundos** → atende o requisito de velocidade e formato;
- "Onde passa X jogo": a Luzia responde bem, mas **nosso matcher local (EPG zed7) já resolve mais rápido e sem token** — manter local; Luzia entra como reforço quando o matcher falhar (ela conhece canais que a EPG não cobre).

**Alternativas gratuitas com API (precisam de key grátis do Rodrigo)**: Gemini Flash-Lite (AI Studio, free tier) e Groq (free tier, Llama/Qwen pequenos — os mais rápidos do mercado). 
**Plano executado no Xiaomi (autorizado 06/12; ProEletronics só de noite c/ ok)**:
1. Religar a Luzia WebView p/ as duas intenções (filmes JSON + "onde passa") mantendo Drael p/ conversa livre;
2. Benchmark lado a lado no Xiaomi: Luzia-WebView × Drael × (Gemini Flash-Lite e Groq se o Rodrigo criar as keys grátis);
3. Contrato JSON igual ao da screenshot (`titulo/genero/sinopse/elenco/lancamento_brasil`) + parser tolerante + cards parciais;
4. Regra de ouro mantida: query simples → match LOCAL primeiro (Room/Firebase O(1)); IA só quando local falha.

## P6 · Plataformas: WEB primeiro, depois Tizen/Windows 🌐
**Racional**: um app **Web responsivo (PWA)** abre em qualquer lugar — navegador do celular, PC Windows, tablet; e serve de base p/ **Tizen** (WebView da Samsung) e **Windows** (PWA instalável ou wrapper).
**Plano em 2 fases**:
- **Fase 1 (custo baixo)**: protótipo web do **HOME apenas** (decisão Rodrigo 06/12) consumindo as MESMAS fontes (TMDB/APIShort/ESPN/Firestore); stack candidata: Compose Multiplatform p/ WASM (reaproveita lógica Kotlin) vs Flutter web vs React — decido com protótipo na mão;
- **Smart Samsung (Tizen) roda o protótipo?** SIM no navegador do TV (web moderno; player via hls.js funciona p/ m3u8) — mas navegador de TV é limitado (sem DRAM widevine completo em modelos antigos, storage pequeno). Empacotar como app Tizen (.wgt) vem depois, se valer a pena;
- **LG**: HOJE o APK **não roda** (webOS não instala APK Android — precisa .ipk/.wgt ou o navegador webOS). É exatamente por isso que a meta Web vale a pena: **um site cobre Tizen + webOS + Windows + celular**; empacotamento nativo (LG .ipk) só se o navegador decepcionar;
- **Windows**: PWA instalável (Edge "instalar app") ou wrapper Tauri se quiser ícone nativo;
- Player principal e D-pad da TV seguem ANDROID-only (web não substitui a experiência de controle).

## P7 · Ocultar as APIs (monitor não vê) 🕶️
**Problema**: decompilando/proxiando o APK, as chaves e requisições aparecem em claro (TMDB key, Apishort `vbs_…` ×7, URLs completas).
**Plano**:
1. **R8 minify + obfuscar** no build release (`isMinifyEnabled = true`, `shrinkResources`) — nomes viram a.b.c;
2. **Chaves codificadas** no código (Base64+XOR em const; decodifica em runtime) — grep no dex não acha mais `vbs_…` nem a key TMDB literal;
3. Proxy monitorando vê host+path ( inevitável), não as chaves; se um dia incomodar, rota curta própria (`api.meuapp.top/tmdb/…`) escondendo paths upstream.

## Fila viva (não morreu nesta rodada)
- Som do hino: fix aplicado 06/12 (bola dispara sem eventos + logs) — **Rodrigo ainda não testou a versão nova**;
- **Home personalizada** (gêneros do cadastro + últimos vistos) — pendência 9;
- QUALIDADE pelo toque (AndroidView engole) + setas LEFT/RIGHT na TVBox;
- Flash de GOL num jogo real; fluxo offline (wifi off/on sem cair no login);
- T13 perguntas em aberto: TTL links (item 12) · proxy próprio (item 16);
- Commit/tag após validações · build no update.json no GitHub;
- stardusttv dá 500 na APIShort (observar; pula graceful);
- Futuro distante: Tizen formal (abaixa pra P6), BINDER parcel=1724 ignorado.

## Ordem de execução proposta
1. **P3** (remover SportsDB + placar + canal direto) — pedido mais operacional, desatasga a tela Jogos;
2. **P2** (segurança Firestore) — rápido, evita susto de conta lida;
3. **P1** (teclado TV) — visível na caixa;
4. **P4** (perf rodada 2 c/ Baseline Profile) — precisa demedição antes/depois;
5. **P7** (ocultar APIs) — só no build release, junto do commit/tag;
6. **P5** (IA rápida) — precisa do benchmark + decisão de provedor;
7. **P6** (web) — Fase 1 é protótipo, rodar em paralelo quando der.