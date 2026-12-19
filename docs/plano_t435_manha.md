# Plano T435 (amanhã 19/12) — Cast na TV Silva + pendências

## Cast (teste de 18/12 23:26 com Rodrigo, TV Silva = Samsung U8600F)
- [x] C0 LOAD forçado quando o laço detecta a sessão (mediaInfo velho do receiver
      fazia o load com autoplay ser pulado → TV parada, celular tocando). Log:
      `Cast: LOAD (loop de observação)` ✓.
- [x] C1 Toque no celular reiniciava a reprodução (o laço re-LOADava a cada
      reconexão de sessão) → dedupe por `sessionId|url`. **Testar amanhã.**
- [x] C2 Botão "✕ Encerrar cast" no player (topo direito) quando a sessão está
      viva → `endCurrentSession()` e volta a tocar no celular. **Testar amanhã.**
- [ ] C3 Demorou bastante pra aparecer na TV: medir no log (hora do LOAD → 1º
      frame no receiver); opções: load já na seleção da rota, receiver warm,
      ou trocar de formato (HLS vs MP4) — a URL testada era MP4 do soxcl.
- [x] C4 **Instalar o Wgt na TV Silva (Samsung)**: TV achada na rede
      (192.168.1.3 = UN55U8600FGXZD) via scan de portas; sdb 2.3.2 baixado
      (`_tmp/_sdb/`, repo sdb-poc) — `sdb connect 192.168.1.3` ok; wgt
      REBUILDADO (`webapp/tizen/build_wgt.ps1`, 71 MB) e `sdb install` rodou
      sem erro. Falta Rodrigo confirmar no Smart Hub e abrir.
      [ ] C4-b magrar o wgt: 71 MB é o node_modules/ e folders de teste indo
      junto — excluir do build (deixar só index/css/js/vendor/icons).
      [ ] C4-c testar D-Pad/Backspace e o login dentro do WebKit da Samsung.

## Pendências T434 (ficaram de ontem)
- [ ] P1 Testar o fluxo de foco menu↔banner na TVBox (box caiu do adb às 23:13):
      UP no conteúdo → menu; BAIXO no menu → banner; UP no banner → menu.
- [ ] P2 Pareamento celular↔TVBox pelo código de 6 dígitos (tela Controle TVBox
      no celular: Perfil → Controle TVBox).
- [ ] P3 Verificar a demora do primeiro LOAD do cast no log da TVBox (se for lá).

## Notas
- Logs do teste de cast: `_tmp/_log_xiaomi.txt` (retry-loop gravando).
- TVBox: `adb connect 192.168.1.76:8989` (cai à noite; mDNS vazio).