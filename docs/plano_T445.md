# Plano T445 — correções de 20/12 (pedido do Rodrigo no TG)

> Regra do dia: **criar o plano e NÃO testar na TV**. Execução amanhã, item a item, com build+print por lote.

## 1. Remover "Pessoas populares" da Home
- `TelaHomeFeed.kt:663` (`SecaoHeader("Pessoas populares")` + a LazyRow de perfis abaixo) sai do feed.
- O dado (`pessoasHome`, `HomeCache.pessoas`) fica parado de carregar/save — UI some, cache não quebra.

## 2. Teclado digital no layout da foto
- Hoje (`TecladoOnScreenTv`, `TelasListasBusca.kt:871`): QWERTY 10 colunas × 4 linhas + fila LIMPAR/OK em cima.
- Foto do Rodrigo (20/12): **grade alfabética**, 7 teclas por linha:
  - fila de ações: `123` · lixeira (limpar) · `⌫` (backspace) · `Buscar` (confirma/fecha)
  - `A B C D E F G` / `H I J K L M N` / `O P Q R S T U` / `V W X Y Z` + espaço
- Tecla focada = **preenchimento âmbar** (como o "A" da foto), não só anel.

## 3. Cards de Filmes | Séries sem esticar
- Referência da própria foto (card de "Buscas populares"): pôster **vertical 2:3** com badge de nota (5.0 / S1·E107) e título abaixo.
- Corrigir o modifier dos cards das fileiras: `aspectRatio(2f/3f)` + largura fixa por coluna, sem `weight(1f)` esticando.

## 4. Bug: clique no filme não abre
- Sintoma dele: busca "guerra" → clica em vários → **nenhum abre de fato**.
- Hipótese a verificar amanhã: `onCliqueItem` da tela de busca não chega em `telaEstado="detalhes"` (conflito de onClick com `efeitoFocoUniversal`, ou o click exige OK duplo). Logcat + print na TV.

## 5. Bug: tecla perde a borda ao focar e perder em seguida
- `TeclaTv`: estado `focado` via `onFocusChanged` + `efeitoFocoUniversal`. Teste que ele pediu: **letra Q → tecla ao lado → Q perde o contorno**.
- Suspeita: o anel do `efeitoFocoUniversal` pinta por cima da borda e ao perder foco o state `focado` fica dessincronizado (remember por instância recreada).

## 6. Bug: UP numa letra salta pro menu superior
- Com a grade nova (item 2), UP deve ir **linha de cima** dentro do teclado; só saindo da 1ª linha é que sobe pro menu.
- Implementação: interceptar `onInterceptReveal`/FocusFinder por linha (RestaurarFoco custom) na grade.

## 7. Splash: animação precisa respirar (mín. 4 s)
- "Boot muito rápido, a animação aparece e já some": o corte antecipado (dado pronto) corta a animação do splash.
- Mudança em `MainActivity.kt` (loop de corte): `corte = max(dadoPronto, t0+4000 ms)` — o vídeo/logo roda pelo menos 4 s; grace 1,6 s e cap 15 s continuam valendo depois.

## 8. Chave ApiShort no Firebase (fonte única, sem recompilar)
- Hoje: 9 constantes `vbs_…` fixas em `ApishortApi.kt:102-112` + doc Firestore `app_config/apishort` (campo `chave`) que o app ADOTA no sync (`adotarChaveRemota`, linha 691).
- Amanhã: publicar a chave nova dele `vbs_50583d32ee84ab14945f89f09a44bba93cb3dd0ca372032e` no doc (REST PATCH se a regra deixar; senão o próprio app publica no próximo refresh/renovação do dashboard).
- As constantes do código viram **fallback** de última hora (ou saem depois, se o Firestore responder sempre).
- Verificação: logcat `Chave APIShort adotada do Firestore` + drama tocando com a chave nova.

## 9. Fechamento
- Sem teste de TV hoje; amanhã: lotes 1-3 (UI), 4-6 (bugs teclado/busca), 7 (splash), cada lote com build + print + commit + push TG.