# Plano de Ação — Bugs Rodrigo (17/12) + pendências anteriores

> Pedido: organizar o plano de ação **com os outros** (pendências consolidadas do
> `progresso.md`) e executar. Fases em ordem de execução; ✅ = feito, ⏳ = aguarda.

## F1 — Bugs rápidos do app (executar agora)

### B1 · "Quando vencido, não deve permitir entrar no app" 🔴 ✅ EXECUTADO (17/12)
- **Hoje**: login Firebase lê `usuarios/{email}.expiracao` (dd/MM/yyyy) e joga nos
  prefs `EXPIRACAO` — mas **nada bloqueia a entrada** quando vencida (só o card do
  perfil mostra "Plano ativo até …" em `Estetica.kt:463`).
- **Fazer**: parse da `expiracao` no login + no boot (prefs) → vencida = tela
  "Plano vencido" (nome + data + instrução "fale com o admin/renove") no lugar do
  app; botão "Sair/Tentar de novo". Vale p/ sessão salva (abrir app amanhã
  vencido → mesmo portão).

### B2 · Bugs de DRAMA 🟠 ✅ EXECUTADO (17/12 — aguarda teste)
- **(a) Site**: drama abre **atrás** dos detalhes de mídia → overlay do player com
  z-index menor que o painel de detalhes (`webapp/css/style.css` — overlays 50/55/60/70/90;
  subir o do drama acima ou fechar o painel ao abrir o drama).
- **(b) Celular**: só toca som, sem vídeo → player do drama em
  `TelasDramasFlix.kt` (AndroidView/PlayerView) — investigar z-ordem SurfaceView
  dentro do overlay `mostrarDramaDetalhes` e/ou `PlayerView` sem surface attached;
  provável fix: trocar SurfaceView→TextureView no mobile ou elevar o container do vídeo.

### B3 · IA não funciona na TVBox 🟠 ✅ EXECUTADO (17/12 — aguarda teste)
- **Hoje**: IA = **Luzia via WebView oculta** (chat.luzia.com) + Drael só de
  resgate (`DRAEL_IA_ATIVO=false`). Na TVBox a WebView (Chromium da box) falha/é
  fraca → as 3 rotas Luzia morrem e o Drael de resgate nem dispara bem.
- **Fazer**: na TV (smallestScreenWidthDp ≥ 600) ou quando a WebView não carrega,
  **Drael API direta vira principal** (pula Luzia/WebView); manter Luzia no celular.
  (DraelClient já existe, OkHttp puro — barata.)

### B4 · "Teclado lateral (esquerda) ao invés de abrir o teclado" 🟡 ✅ EXECUTADO (17/12 — drawer à esquerda via Popup; aguarda teste)
- Hoje o campo de busca da TV exige clique/enter e abre o IME em cima da grade
  (`TelasListasBusca.kt:677`). Pedido: teclado **lateral**.
- ❓ Confirmar com Rodrigo: (a) drawer lateral do app (gaveta com teclado no
  esquerdo) ou (b) o IME da TVBox tem modo lateral próprio que devíamos ligar?
- Plano padrão: drawer lateral à esquerda em `CaixaDeBusca` na TV (teclado do sistema
  embutido num painel de ~40% da largura, grade continua visível/focável).

## F2 — CRÍTICO: app TV extremamente leve 🟠 ✅ EXECUTADO (17/12)
> + pedido Rodrigo: **home sem Jogos e sem "Ao vivo agora"** (acessa pela aba) — também feito.
> Regra final: **RAM total < 4 GB ⇒ modo leve** (`ehLeve`); validado no Xiaomi (11 GB = ELEVADO, intacto).
> "A versão site roda leve na TV; não sei o que ela usa." → o site é DOM + hls.js
> (leve por natureza); o app paga Compose + imagens + efeitos. O plano T34 já
> criou o **modo LEVE** (`PerfilDispositivo.ehLeve`) — falta **aplicar agressivo
> na TVBox específica** e podar o que sobra:
- [ ] TVBox entra SEMPRE no modo LEVE (partículas off ✅ já, gradiente off ✅ já,
      **mais**: hero vira grade estática? ← Rodrigo anulou hero estático antes —
      manter deslizamento mas sem recentragem/prefetch pesado; desligar
      `ParticulasEstrelas`/`FundoGradienteNoite` ✅ já feito).
- [ ] Desligar **Coil prefetch/AHEAD** na TVBox; `graphicsLayer`/hover já caem ✅ (T34).
- [ ] **Limpeza lote B** (dependência `litert-api` — TFLite sem uso?) e **lote C**
      (49 classes órfãs) → APK/memória menores.
- [ ] LeakCanary já é debug-only ✅; checar `bigImageView`/tamanhos de cache Coil
      na box (memória 2 GB).
- [ ] Medir com o benchmark existente (Baseline Profile) + logcat de heap antes/depois.

## F3 — Painel do vendedor (interface c/ Firebase) 🟠 ✅ EXECUTADO (17/12 — `webapp/admin.html`; indicadoPor + relatório; falta publicar a regra e o deploy)
- Novo painel **web** (profundamente encaixa no `webapp/` já existente + serve.py):
  - Login do vendedor (Firebase Auth e-mail/senha, role `vendedor`);
  - **Listar/criar/editar clientes**: coleção `usuarios` (Auth user + doc
    `userIptv/passIptv/expiracao/nome`) — "lançar clientes", renovar `expiracao`;
  - **Indicação** ❓ confirmar regra: campo `indicadoPor` (e-mail de quem indicou)
    + relatório "quantos clientes trouxe cada vendedor"? Ou indicação = cliente
    indica cliente? Perguntar ao Rodrigo;
  - Regras Firestore: leitura/escrita de `usuarios` p/ e-mail vendedor.
- Alternativa mais barata: página `admin.html` estática no webapp (mesma infra).

## F4 — Validar CAST (volume ok, mídia não toca) 🟡
- Código já tem T29/T31/T35 (sniff de contentType, autoplay, laço 1 s). "Só
  controla volume" = sessão OK mas LOAD falhando no receiver.
- **Passo**: Rodrigo abre canal → Cast na TV Silva → eu leio `APP_DEBUG: Cast:` no
  logcat (o que o T35 pediu). Suspeitas: stream sem extensão + sniff null, ou
  receiver rejeitando `application/x-mpegURL` com `STREAM_TYPE_LIVE`.

## F5 — Pendências anteriores (mantidas, entram na fila)
1. **TVBox** (quando a rede voltar): instalar APK **1.2.0** + validar rail 1 nível,
   busca 5+, dramas, B2/B3/B4 desta lista na caixa.
2. **R2**: lote eps 36–55 "A Lágrima da Sereia" via `_tmp/consumir_fila.mjs --laco`.
3. **Deploy web** (`webapp/deploy_web.bat` → Vercel) + `.wgt` na TV real.
4. **Marca**: Rodrigo escolhe nome + logo (T415) → label/mipmaps/Tizen/brand.
5. Menores: Home personalizada, SportsDB própria, repaginação "unslop", T13 #12/#16,
   bottom nav 7 abas apertada, IA Drael no web.

## Ordem de execução combinada
```
B1 vencido ──► B2 drama (web+celular) ──► B3 IA TVBox ──► F2 leve TV (+limpeza B/C)
      └────────── F3 painel vendedor (depois de confirmar "indicação") ──────────┘
F4 cast e F5.1 TVBox: aguardam dispositivo/rede do Rodrigo.
```

## Perguntas pro Rodrigo (desbloqueiam F3/B4)
1. **Indicação**: vendedor indica cliente, ou cliente indica cliente? O painel
   precisa de relatório de indicação?
2. **Teclado lateral**: drawer do app ou teclado próprio da TVBox?
3. **Vencido**: bloqueia total (só tela "vencido") ou deixa ver algo (ex.: só TVs
   ao vivo)? — plano assume bloqueio total + botão sair.