# Plano T447 — pendências registradas (aguardando "Pode Iniciar")

> Regra do Rodrigo (20/12): registrar os bugs e só efetuar a correção após ele enviar **"Pode Iniciar"**.

## 1. Chip "Início" menor que os outros (foto 20/12)
- MenuTopoNav: o chip selecionado (âmbar, camada filha) renderiza mais estreito que TV/Filmes/Séries/Dramas/Jogos/Buscar.
- Verificar padding/forma do chip selecionado vs não-selecionado em `ui/components/Estetica.kt` (MenuTopoNav).

## 2. "Continuar Assistindo" não recebe foco (vídeo 20/12)
- Navegando o D-pad na home, o foco pula direto pra fileira de baixo, sem parar em "Continuar Assistindo".
- Suspeita: matriz FocoHome — a fileira de Continuar Assistindo (linha 0) não está registrada como âncora/vizinha, ou o DOWN do banner salta direto pra Top 10. Verificar `FocoHome.pedidoVertical` / `vaiParaAncora` e o `LinhaHome(0, ...)` da fileira.

## 3. Próximos passos
- Após "Pode Iniciar": lote único (chip + foco Continuar), build + install + prints na TVBox + push TG.