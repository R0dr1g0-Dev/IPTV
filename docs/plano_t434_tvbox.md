# PLANO T434 — bugs da TVBox + controle no app do celular (18-19/12)

> Feedback do Rodrigo no TG (18/12 à noite): erros do teclado lateral, do
> banner hero, Voltar nas Configurações, controle pelo APP do celular (não
> pelo site) e a regra do BACK. Status por item; ordem de execução no fim.

## E1 — Teclado lateral da busca (TV)
- [x] **Campo não abre mais o teclado nativo**: `readOnly = ehTelevisao` no
  campo de busca da fileira — só recebe as teclas do teclado virtual.
- [x] **Tecla focada mantém a borda** (vira âmbar): antes o foco comia a
  borda cinza e a tecla sumia no painel escuro.

## E2 — Banner hero na home (TV)
- [ ] **UP do controle vai pro menu, não rola o banner**: hoje o D-pad CIMA,
  com o foco lá embaixo, rola o carousel em vez de subir ao menu. Proposta:
  `onPreviewKeyEvent` na coluna da home intercepta `DirectionUp` e chama
  `MenuTopoNav.focar()` (FocusRequester do primeiro item do menu, exposto por
  um singleton que o MenuTopoTV registra); consome o evento.
- [ ] **Banner cortado**: medir e ajustar (contentPadding 96 dp vs altura do
  menu + altura do hero em 720p); garantir que o banner inteiro aparece
  quando o foco volta ao topo.

## E3 — Configurações
- [x] **BACK do controle fecha**: `BackHandler { onVoltar() }` na
  TelaConfiguracoes (antes só o ícone respondia).

## E4 — Controle pelo APP do celular (todo o celular vira controle)
- Contexto: o pad do SITE funciona (sessão Firestore), mas o Rodrigo quer o
  **app Android do celular** como controle — "um código que conversa entre
  apps". Análise de similares: YouTube/Netflix = controle em tela cheia com
  D-pad (não pareiam); "Smart TV Remote" = IR/BLE (inviável na nuvem); o
  nosso padrão já resolvido = **sessão Firestore** (o site já usa).
- Proposta (sem infra nova):
  1. QR da TVBox (Configurações) ganha destino: o site abre e mostra o botão
     "**Abrir no app**" (intent filter `romiplay://controle?sess=<id>`); ou o
     app do celular escuta a coleção `sessoes` e oferece "Controle TVBox"
     quando há sessão do dispositivo dele.
  2. No app: **tela-cheia de controle** — D-pad 4 zonas + OK central,
     Voltar, Play/Pause, Home; cada toque = PATCH `controle+ts` na sessão
     (mesmo protocolo do site). Latência ~100–400 ms.
  3. Bônus: teclado do telefone vira "digitação" do controle (campo remoto).
- Esforço: ~1,5 d (UI de controle + intent/QR + pulir protocolo).

## E5 — Regra do BACK (D-pad voltar)
- [ ] Hoje: BACK em qualquer tela → diálogo "Deseja sair?". Regra nova:
  1. Player/detalhes/overlay → volta pro estado anterior (fluxo interno).
  2. Aba ≠ Início → volta pro **Início**.
  3. No Início (aba 0, home) → aí sim o diálogo "Deseja sair do app?".
- Implementação: `BackHandler` global no AppPrincipalLayout com essa cascata
  (player/detalhes já têm estados próprios; a cascata vive num único lugar).

## Ordem de execução
1. E2 (hero UP + corte) — mexe na home toda, testar com prints.
2. E5 (cascata do BACK) — rápido, afeta tudo.
3. E4 (controle no app) — maior; QR/intent primeiro, tela de controle depois.
4. Polimento: volume no controle? (pergunta abaixo).

## Perguntas (Rodrigo)
1. Controle no app: incluir **volume/mute** e "abrir player direto"?
2. QR do site: botão "Abrir no app" força o app Android ou aceita os dois?
3. No celular, o controle substitui o site ou convive (pad do site segue lá)?