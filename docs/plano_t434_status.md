# T434 — status da execução (17/12)

Plano enviado (TG msg 121-122). Respostas do Rodrigo: controle de verdade no
app, pareamento por código estilo AnyDesk, convive com o pad do site.

| Item | Status | O quê |
|---|---|---|
| E1 teclado lateral (readOnly na TV + borda âmbar no foco) | ✅ commit `17722ff` | |
| E3 BACK fecha Configurações | ✅ commit `17722ff` | |
| E2 UP do controle volta ao menu do topo | ✅ | `MenuTopoNav.focar()` (singleton em Estetica.kt) + `onPreviewKeyEvent` na home (TelaHomeFeed); foco do 1º item do MenuTopoTV registrado via FocusRequester; `MenuTopoNav.noMenu` evita briga quando o foco já está no menu |
| E5 cascata do BACK | ✅ | aba ≠ Início → Início (MainActivity); player → volta sem diálogo (TelaDeVideo `onVoltar`); "deseja sair?" só na home |
| E4 controle no app do celular | ✅ (falta instalar no celular) | `TelaControleCelular.kt`: parear por código de 6 dígitos (runQuery `code`), D-pad (cima/baixo/esq/dir/OK) + VOLTAR/PLAY/HOME escrevendo `controle`+`controleTs` na mesma sessão Firestore; busca de título → `abrir`+`abrirTs` → TV abre os detalhes. Entrada: Perfil → "Controle TVBox". TV mostra o código em Configurações → Controle pelo celular (print: 625605) |

Pendências: instalar o APK novo no celular do Rodrigo (ele atualiza pelo
update.json/keystore ou APK direto); testar pareamento celular↔TVBox.