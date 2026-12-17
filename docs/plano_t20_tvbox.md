# T20 — Plano de ação: feedback TVBox (Rodrigo, 05/12 noite)

> Status: **AGUARDANDO APROVAÇÃO DO RODRIGO** (nada executado ainda).
> Regra do dia: **não mexer no que está funcionando** — cada item toca só o que ele aponta.

## P1 · Teclado abre sozinho na caixa de busca (BUG — testado em Dramas)
**Sintoma**: foco do D-pad entrando na busca abre o teclado e tapa os filmes embaixo (inclusive Dramas).
**Causa provável**: `CaixaDeBusca` (OutlinedTextField) aceita foco por D-pad normalmente; ao focar, o IME sobe e come ~40% da tela.
**Plano**:
1. Campo passa a ser **não-focável por padrão na TV**: o D-pad atravessa ele; **ENTER/toque** é que liga o foco (focusRequester manual) e sobe o teclado.
2. Enquanto o teclado está aberto: DOWN fecha o teclado e devolve o foco pra grade; ENTER/Done também fecha.
3. Vale nos pontos que usam `CaixaDeBusca` na TV (Dramas/Filmes/Séries/Canais — o componente é único, mudar 1× cobre tudo).

## P2 · Trailer dos Detalhes trava muito (mesmo com a barra cinza cheia)
**Sintoma**: player de trailer (YouTube) engasga/trava na TVBox mesmo pré-carregado.
**Causa provável**: box fraca decodificando HD do iframe do YouTube; buffer rede+CPU no limite.
**Plano**:
1. Medir primeiro: `dumpsys media.player`/logcat durante o trailer (buffer events, fps).
2. Pedir qualidade menor pro iframe (`requestYtQuality`: medium/small) — logo de trailer não precisa de 720p numa caixa.
3. Se ainda travar: fallback de trailer via **m3u8 direto do streamUrl do título** (ExoPlayer, como os canais) ou desativar autoplay do trailer na TVBox (prefs `TRAILER_AUTOPLAY_TVBOX`, botão "▶ TRAILER" manual).

## P3 · Banner Hero da Home menor (para aparecer as opções abaixo)
**Onde**: `TelaHome` — `Modifier.fillMaxWidth().height(420.dp)` (MainActivity ~L2538).
**Plano**: 420dp → **~300dp** (e o conteúdo interno escala junto: título/badges já são posicionados por peso). Conferir no aparelho que a 1ª fileira (Continuar Assistindo/Ao vivo) aparece sem rolar. Vale TV e celular (mesmo componente).

## P4 · Tela Jogos — não consigo SELECIONAR nenhum jogo
**Síntomas candidatos** (diagnóstico no aparelho no 1º passo):
- Foco não pousa nos cartões (D-pad) ou ENTER não dispara.
- Sem canal/EPG o clique cai em `verOndePassa = true` e o diálogo pode não estar focável.
**Plano**:
1. Reproduzir na box + `uiautomator dump`/logcat pra cravar a causa.
2. Garantir `efeitoFocoUniversal` em TODOS os cartões (inclusive sem canal — abrir o diálogo "Onde assistir?" funciona também por ENTER).
3. Testar o ciclo completo: focar → ENTER → canal abre (ou diálogo → escolher canal → player).

## P5 · Classificação ultrapassa a tela e o menu lateral
**Onde**: seção CLASSIFICAÇÃO da `TelaJogos` (`LinhaTabela` fillMaxWidth dentro do corpo da tela).
**Plano**: dar limite direito ao conteúdo da tela Jogos na TV (padding-right / coluna com `fillMaxWidth(maxIntrinsicWidth=false)`) — a tabela, cabeçalhos de liga e os cartões de jogo param na borda antes do rail. Validar com screenshot.

## P6 · Desempenho MÁXIMO na TVBox (menos RAM/CPU)
Medir antes/depois (`dumpsys meminfo` + tempo de cada fase do boot no APP_DEBUG).
1. **Coil**: limitar decodificação (pôsteres `w342`, logos `w185`; `sizeTester`/downsampling) — hoje baixa原文 500w+.
2. **Boot**: serializar as chamadas TMDB paralelas (populares, lançamentos, pessoas, animes disparam juntos no init) com semáforo de 2 — menos picos de heap.
3. **TVBox sem glitter**: `ParticulasEstrelas` e sombras pesadas só quando `DefaultMQ`/RAM alta? (região: heurística `screenLayout`/`Build.HARDWARE` simples — decidir no teste).
4. Se sobrar tempo: **dividir `AppPrincipalLayout`** (27k instruções — a JIT reclama a cada frame frio). Refactor mecânico, maior risco — SÓ se P1–P6 restantes ficarem fáceis.

## P7 · PENDÊNCIA FUTURA (anotada, não executar): MeuAppIPTV em Smart TV Samsung (Tizen)
> "Precisamos pegar esse APP e fazer funcionar em uma SmartTV… principalmente Samsung (Tizen). **Não roda** — teria que ser outra versão, certo? Não mexer no que está funcionando."
- **Resposta curta**: sim — Tizen não roda APK Android. Opções:
  - **(A) App Tizen nativo/híbrido**: pasta-projeto NOVA (`MeuAppIPTV-Tizen`) com WebView empacotada (reusa a UI web ou uma camada nova) + a mesma API/logic em JS. É o caminho real.
  - (B) Só vídeo: cast/mirror do celular — quebra-galho, não é "app".
- Este APK continua intocado para TVBox/Android/celular. Deixado **para outro dia**, mas registrado aqui pra não esquecer.

## Ordem de execução sugerida (após aprovação)
```
P1 busca/teclado   ~1 h   ← começa aqui (bug que trava o teste dos Dramas)
P4 jogos/ selecao ~1 h
P5 classificacao  ~0,5 h
P3 hero menor     ~0,5 h
P2 trailer        ~1-2 h (com medição)
P6 desempenho     ~1-2 h (medir → 3 fixes → medir de novo)
Validação completa na TVBox + prints → aprovação Rodrigo
```
Total ≈ 5–7 h. Build único por lote (instala nos 2 aparelhos ao final de cada).