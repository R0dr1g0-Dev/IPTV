# Plano de ação — inspirado no YouCine (análise na TV Box · 07/12/2026)

> Análise feita NA CAIXA com o YouCine instalado (`com.world.youcinetv`, v1.15.5 —
> rebrand do BrasiliPTV: 1 só `classes.dex`, player **ijkplayer nativo**, 39 MB de APK)
> cruzada com o estado do nosso app. Screenshots em `_tmp/yc_*.png`.
> Nada abaixo foi codado ainda — é fila p/ aprovação do Rodrigo.

---

## O que o YouCine faz (coletado tela a tela)

| Tela | Padrão observado | implicação p/ nós |
|---|---|---|
| **Boot** | `WelcomeActivity` Displayed **+7,3 s** cold; parece imediato pq é view nativa + dex único (zero verificação Compose). Depois cai na home com heróis já prontos. | Nosso gargalo NÃO é rede: é processo→1º frame Compose (JIT/verificação 262 ms+186 ms só de `AppPrincipalLayout`) e a splash Compose de 1,5–2 s DEPOIS do 1º frame. |
| **Home** | Abas no TOPO (INÍCIO/FILMES/SÉRIES/KIDS/ANIME/EXPLORAR); herói duplo com dots; **linha Sports por liga** logo abaixo do herói; ícones utilitários à direita (busca, filtro, perfil, histórico, sino, TV). | Linha "liga → jogos" na home vale ouro (nosso JOGOS é aba escondida na sidebar). |
| **Foco** | **Contorno âmbar fino, SEM escala nem sombra pesada**; transição imperceptível entre cards. | O nosso é `scaleX/Y=1.05 instantâneo + shadow(26-30 dp)` → leitura do Rodrigo: "muito agressivo". |
| **Jogos × Canais** | Clicar numa liga/jogo → **entra direto no stream da partida** (placar/bug do canal na imagem) com faixa "Pressione [OK] para mudar a fonte de transmissão"; [OK] abre painel lateral **"Canal a ser transmitido"** listando as fontes (ex.: *Vivo 1 — Rosario Central × Boca Juniors*), vídeo continua tocando no lado direito. | Nosso clique num jogo cai na cascata EPG→IA→prioridade→"qualquer canal" (= canal aleatório quando nada casa). O modelo deles: **painel de fontes explícito**, nunca mudo. |
| **Busca** | Painel ESQUERDO fixo: campo de texto + **teclado interno QWERTY** (grid de letras, toggle "123", lixeira, backspace, botão Buscar); direita = "Buscas populares" com grade + contador Total; após Buscar vira grade de resultados com chips **Todos / Elenco**. D-pad navega tudo (sem IME do sistema). | Nossa busca usa teclado do sistema/WebView; na caixa com D-pad isso é atrito. Teclado interno + busca viva por prefixo = padrão da casa. |
| **Filtro** (ícone topo-direita) | Overlay full-screen com **facetadas em chips**: Tipo / Gênero / Ano / País / Áudio; chip ativo = pill âmbar; grade embaixo recarrega no lugar. | Nosso configuracoes/busca não têm facetado visual assim; bom candidato p/ Filmes/Séries/Dramas. |
| **Player de jogo** | Bitrate/canal visíveis no rodapé ("157KB/S"), fontes nomeadas — transparência de "onde está caindo". | Nosso player mostra QUALIDADE mas não a origem do jogo; fácil plugar no mesmo painel. |

---

## Fila proposta (aprovar em blocos)

### P0 — Boot sem tela preta (maior dor relatada)
1. **Splash de sistema no tema** (`androidx.core.splashscreen` já é dependência):
   `windowSplashScreenAnimatedIcon` + `postSplashScreenTheme` → o sistema desenha o
   splash NO instante do processo (zero preto). Nossa splash Compose vira só ornamento
   opcional depois do 1º frame.
2. **Baseline Profile (C1/T23-P4)**: módulo `baselineProfile` (boot→home→scroll→zapping).
   É a cura da verificação JIT: os 262 ms de `AppPrincipalLayout` e afins viram AOT.
3. **Auditoria do `onCreate`**: mover p/ depois do 1º frame o que não desenha tela
   (pedidos de permissão, check de update, pré-aquecimento de scrapers). Medir com
   `am start -W` antes/depois (hoje: **WaitTime 10,2 s + Status timeout** na caixa).
4. **APK release na caixa**: hoje a box roda DEBUG (dex grande, debuggable). Testar
   release assinado (R8 já pronto) — ganho gratuito de boot e heap. Precisa da keystore
   (pergunta: temos ela em algum lugar? se não, gerar uma e guardar no repo seguro).
5. **Splash Compose mais curta com cache quente**: com Room/prefs populados, cair da
   splash p/ home em ~600 ms em vez dos 1,5–2 s atuais (o vídeo de splash só no celular).

*Meta: Displayed ≤ 8 s cold na caixa (medido por `am start -W`), preto inicial = 0.*

### P1 — Foco suave (pedido direto)
- Animar entrada/saída de foco com `tween(140 ms)` (ou spring curto) no locaScale atual,
  **reduzir sombra** (30 dp → ~12 dp ou só borda), e opcionalmente o modo "borda fina"
  idêntico ao YouCine (flag em Configurações p/ Rodrigo escolher).
- Aplicar em TODOS os cards: rails da home, grade de canais, jogos, dramas, busca.

### P2 — Jogos: consertar "AO VIVO velho" e "canal aleatório"  ✅ **EXECUTADO (07/12)**
1. **AO VIVO fantasma**: `SdbEvento.ehAoVivo` vale por placar>0 mesmo com status NS
   (fix do 06/12) e a ESPN manda jogo de ontem como vivo → hoje às 20:5x aparecem
   Supercopa e Copa "AO VIVO AGORA". Correção: **guarda de tempo** — se
   `data+horaLocal + 3 h < agora` e o status não é de meio-de-tempo (HT/1H/2H/ET),
   tratar como ENCERRADO (chip muda p/ "Encerrado" e sai do topo).
2. **Canal aleatório**: hoje a cascata termina em "qualquer canal do painel" quando o
   matching por título do EPG falha. Melhorias:
   - matcher por **NOMES DOS DOIS times** no programa do EPG (não só um) + alias de
     apelidos (Inter→Internacional, Palmeiras→Palmeiras SP etc.);
   - priorizar canal cuja TAG/grupo do M3U case com a liga (premiere/espn/sporvt);
   - quando nada casar, abrir o **painel de fontes estilo YouCine** ("Canal a ser
     transmitido": lista ordenada por probabilidade + o canal atual) em vez de cair
     no primeiro canal mudo;
   - logar qual degrau da cascata usou (`APP_DEBUG: jogo X → canal Y via Z`) p/
     auditar os "aleatórios" que sobremarem.
3. **Linha Sports na HOME** (como o YouCine): cards de liga/destaque do dia que
   entram direto no jogo — JOGOS deixa de ser ilha.

### P3 — Busca e filtro no padrão YouCine
1. **Teclado interno** (D-pad) na tela de busca: grid de letras + 123 + apagar/buscar,
   navegação completa sem IME do sistema; campo mostra o texto digitado em tempo real.
2. **Buscas populares** (cache local dos últimos 10 termos) + chips **Todos/Elenco**
   nos resultados.
3. **Painel de facetado** (chips Tipo/Gênero/Ano/País/Áudio) p/ Filmes/Séries —
   reaproveita os gêneros TMDB já cacheados.

### P4 — Medição final (na caixa, antes/depois)
| Métrica | Hoje | Meta |
|---|---|---|
| `am start -W` cold (Displayed) | 10,2 s + timeout | ≤ 8 s |
| Preto antes do 1º frame | ~2–4 s | 0 (splash de sistema) |
| p90 gfxinfo scroll | ~350 ms (frio) | ≤ 200 ms (com Baseline Profile) |
| Java Heap alocado | 71 MB | manter < 180 MB |

---

## Ordem sugerida de execução
**P0.1+P0.5** (splash tema + splash curta) → **P1** (foco) → **P2.1+P2.2** (bugs dos
jogos) → compila e instala nos dois → **P2.3** (linha Sports home) → **P0.2** (Baseline
Profile, roda junto c/ T23-P4) → **P0.3/0.4** (auditoria onCreate + release na caixa) →
**P3** (busca/filtro) por último (maior volume de UI nova).

> **Status 07/12**: P0.1 ✅ · P0.3 (parcial: EPG espera 3 s na TV, cruzamento cede core) ✅ ·
> P0.5 ✅ · P1 ✅ · **P2.1 + P2.2 ✅ (deste bloco)** · pendentes: **P2.3** (linha Sports na
> home), P0.2 (Baseline Profile), P0.4 (APK release assinado na caixa — falta a keystore),
> P3 (teclado interno/busca popular/facetado). Extras achados no caminho: cleartext HTTP
> (`soxc.top`) liberado no network_security_config.

Cada bloco termina com `assembleDebug` (+`assembleRelease` quando mexer no build) e
instalação nos dois aparelhos p/ Rodrigo validar.