# Plano T447 — ação (aguardando aprovação do Rodrigo)

## Contexto
- 20/12: chip "Início" menor que os outros (foto) + "Continuar Assistindo" sem foco (vídeo).
- 20/12: teclado UP ainda volta pro menu superior (vídeo novo) → este plano junta os 3.

## 1. Chip "Início" menor que os outros
- `MenuTopoNav` (Estetica.kt:834+): todos os chips compartilham padding 14x7 + borda 2dp, mas o selecionado (âmbar, camada filha matchParentSize) renderiza mais estreito.
- **Fix**: altura fixa igual nos chips (`height(36.dp)` + `defaultMinSize`?) e padding único; medir bounds ativo vs inativo no dump e equalizar. Validar: print do menu com o foco em cada chip.

## 2. "Continuar Assistindo" sem foco (DOWN pula pra fileira de baixo)
- Feed: hero = item 0, aniversário = 1, Continuar = item 2 (`LinhaHome(0, ..., 2)` ✓ índice certo).
- **Fix**: auditar `FocoHome.vaiParaAncora()`/`registrar`/`remover`: a linha 0 pode desregistrar (dispose) e a âncora virar a linha 1 antes do DOWN do banner/menu. Travar a âncora na 1ª fileira COM DADO visível; garantir `scrollToItem(2)` + `req(0,0).requestFocus()`. Validar: DOWN do menu → banner → Continuar (print + foco no 1º card).

## 3. Teclado: UP volta pro menu superior
- T446 já colocou a fila de ações como linha 0 da matriz. Falha provável: o campo de busca retoma o foco após cada tecla → UP do campo sobe pro menu.
- **Fix**: campo com `onPreviewKeyEvent` UP → última tecla focada (hoisted `ultimaTeclaFr` no drawer); UP da 1ª fileira de letras → fila de ações (já feito); UP da fila de ações → campo. Validar: digitar letra → UP → linha de cima (não menu), no print.

## 4. Execução (após aprovação)
- Lote único: 3 fixes → build → install → prints (menu, DOWN até Continuar, teclado UP) → push TG.
- Nada de teste de TV antes da aprovação deste plano.