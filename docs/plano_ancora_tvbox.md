# Plano — Âncora de foco no banner (TVBox) · T438

> Pedido Rodrigo (19/12, Telegram): "Na TVBox, de pé (baixo) ele não está descendo.
> Preciso que você crie uma âncora na parte de baixo: quando eu seleciono para baixo
> ele vai para essa âncora; quando eu vou clicando para baixo ele continua descendo;
> se eu clicar pro lado ele vai pro lado. Hoje eu só consigo acessar do banner para
> baixo se eu rolar totalmente para a direita. Crie o plano antes de qualquer
> alteração — preciso aprovar."

## 1. Diagnóstico do comportamento atual

Estrutura da Home (`TelaHomeFeed.kt`): `LazyColumn` vertical com
1. **Box do banner** (hero, `HorizontalPager`, 250.dp na TV) — os ÚNICOS focáveis
   dentro dele são o botão "▶ Assistir" (`frHero`) e o coração de favorito;
2. itens seguintes: `BannerAniversario`, fileira "Continuar Assistindo" (LazyRow de
   cards) e as demais fileiras/seções.

Problemas que explicam o sintoma do Rodrigo:
- **Não existe caminho explícito banner↔fileira**: o `down` do botão do hero e o
  `up` do primeiro card dependem da busca de foco geométrica do Compose, que na
  TVBox (lowRam, `LazyRow` dentro de `LazyColumn`) falha nos dois sentidos —
  por isso ele só consegue descer num caso extremo (rolar tudo p/ direita).
- A primeira fileira abaixo do banner **não tem `up`** para o banner: depois de
  descer (no caso que funciona), subir de volta também é geométrico.
- Entre fileiras (fileira N → N+1) o caminho também é geométrico; com LazyRow
  dentro de LazyColumn ele depende do foco estar "encontrável" — funciona às
  vezes, trava às vezes.

Padrão já validado no repo (T436, item 4): matriz de `FocusRequester` +
`focusProperties { up/down }` na grade de resultados da busca — foco explícito nas
4 direções, sem depender da geometria. A âncora aplica o MESMO padrão à Home.

## 2. O que será feito (proposta)

### A1 — Âncora = primeiro card da primeira fileira (sem elemento novo na tela)
Em vez de inventar um widget extra no rodapé do banner, o **primeiro card da
primeira fileira** (normalmente "Continuar Assistindo") É a âncora:
- Um objeto `FocoHome` (mesmo truque do `MenuTopoNav`): guarda `frHero` (botão
  Assistir) e `frAncora` (primeiro card da primeira fileira).
- Botão do hero ganha `focusProperties { down = FocoHome.frAncora }` →
  **DOWN no banner cai direto na âncora**.
- Primeiro card ganha `focusRequester(FocoHome.frAncora)` +
  `focusProperties { up = FocoHome.frHero }` → **UP na âncora volta ao banner**.
- Quando não houver "Continuar Assistindo" (histórico vazio), a âncora vira o
  primeiro card da primeira fileira que existir (a flag `primeiraLinha` acompanha
  a primeira `item{ LazyRow }` renderizada).

### A2 — Descer fileira a fileira (DOWN repetido continua descendo)
Matriz de foco linha×coluna **entre as fileiras da Home** (igual à grade da busca):
- Mapa `reqs[(linha, coluna)] -> FocusRequester`, criado sob demanda
  (`getOrPut`) — sobrevive às recomposições;
- Cada card: `down = reqs[(linha+1, col)]` e `up = reqs[(linha-1, col)]`, onde
  `col = min(coluna, tamanho-da-vizinha-1)` (colunas de fileiras têm tamanhos
  diferentes; clamp evita becos sem saída);
- Como as fileiras são lazy, um card só aponta para a fileira vizinha **depois que
  ela compôs** (estado `compostas[linha]`; se a vizinha ainda não compôs,
  `up/down = null` e cai na busca geométrica — recomposa sozinha quando compor).
- Esquerda/direita **não** entra na matriz: dentro da LazyRow o padrão do Compose
  já anda card a card (é o "se eu clicar pro lado ele vai pro lado" dele).

### A3 — Banner inteiro aceita DOWN (rede de segurança)
O `Box` do banner ganha `onPreviewKeyEvent`: se a tecla for `KEYCODE_DPAD_DOWN` e
o foco estiver em QUALQUER ponto do banner (pager, área do título),
`FocoHome.frAncora.requestFocus()`. Assim a âncora funciona mesmo com o foco em
elemento que não é o botão Assistir (ex.: paginação do hero).

### A4 — Teste na TVBox + print
Install do APK em `192.168.1.76:8989` (wake `keyevent 224` se precisar), screenshot
do foco na âncora + descendo fileira a fileira, e o Rodrigo prova o D-pad.

## 3. O que NÃO muda
- Layout visual da Home (âncora não adiciona nada na tela);
- Celular/tablet (toque já funciona; a matriz de foco só vale com D-pad — as
  propriedades são inofensivas no toque, mas o teste roda na TVBox);
- Player, detalhes, busca (a grade da busca keep a matriz do T436 como está);
- Performance: FocusRequesters extras = um por card visível (igual à grade da
  busca, já roda liso na box).

## 4. Riscos e mitigação
| Risco | Mitigação |
|---|---|
| Fileira lazy vizinha não compôs → `down` aponta pra FocusRequester morto | Estado `compostas[linha]` + fallback geométrico (null) |
| Clamp de coluna muda o "lado" que o foco pula em fileiras curtas | `min(col, tamanho-1)`: o foco cai na última coluna da fileira curta (comportamento de TV padrão) |
| `onPreviewKeyEvent` do banner engolir setas que o pager precisa | Só intercepta DOWN (LEFT/RIGHT continuam do pager) |
| Primeira fileira mudar conforme histórico | Flag `primeiraLinha` atribuída na primeira `item{LazyRow}` renderizada, não hardcoded |

## 5. Critérios de aceite (pra aprovar)
1. Foco no banner + DOWN → foco no primeiro card da primeira fileira (âncora).
2. DOWN repetido → desce fileira a fileira mantendo a coluna (clamp na vizinha curta).
3. UP na âncora → volta pro botão do banner; UP na 1ª fileira de qualquer outra
   fileira → fileira de cima.
4. LEFT/RIGHT dentro da fileira continua normal (card a card).
5. Testado na TVBox com print enviado no Telegram.

## 6. Passos de execução (depois da aprovação)
1. `FocoHome.kt` (objeto com `frHero`/`frAncora` + mapa `reqs`/`compostas`) — ~40 linhas.
2. `TelaHomeFeed.kt`: plugar A1/A3 no banner + na primeira fileira.
3. `FileirasNetflix.kt` / fileiras da Home: plugar A2 nas fileiras com índice.
4. Build release → install TVBox → prints → commit → aviso TG.