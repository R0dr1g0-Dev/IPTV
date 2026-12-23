# Plano de ação — Telegram: "digitando infinito" + nada no terminal

Diagnóstico (23/12, logcat/log do watcher): o watcher captura as mensagens
(offset avança, `TG> ...` entra no `_tmp/tg_watcher.log`). O sintoma é de
apresentação/turno, não de rede:

## Problemas listados

- **P1 — Duas instâncias possíveis**: `tg_up.cmd` tem guard, mas se falhar
  sobem 2 watchers → o `getUpdates` devolve **409** e uma instância fica
  "presa" no long-poll antigo, a outra avança o offset → mensagem some
  de um lado.
- **P2 — Flag "digitando" sem dono**: a flag `.drael_typing` é ligada na
  chegada da msg e só apagada pelo `avisa.sh`. Sem resposta no terminal,
  o heartbeat de 4 s deixa o "digitando…" **infinito**. (Expiração de
  90 s já entrou na 01:50 — manter e ligar a flag só quando houver turno.)
- **P3 — Saída não aparece no terminal**: o `tg_up.cmd` sobe um `cmd /min`
  destacado; o `TG> ...` vai só pro arquivo. A sessão do terminal só
  acorda numa nova mensagem digitada por ele — por isso "nada aparece".
- **P4 — Poll sem rede de segurança**: `fetch(getUpdates)` sem timeout
  explícito; se a rede cair, o `while(true)` pode travar numa chamada
  longa e atrasar a próxima mensagem.

## Correção um por vez

1. **P1** — trava de arquivo `.tg_watcher.lock` no início do `_aguarda_tg.mjs`:
   se já houver lock fresco (< 60 s), sai. Re-checar com `tasklist`.
2. **P2** — flag só no heartbeat de 90 s (feito) + `avisa.sh` já limpa;
   reforçar: flag recriada só quando chega msg nova (não em loop).
3. **P3** — subir o watcher também via `run` background com `watch=^TG>`
   (a saída acorda a sessão) e `tg_checar.cmd` = tail do log p/ qualquer
   terminal ler sem depender do push ao vivo.
4. **P4** — `AbortController` de 30 s no `fetch` + backoff 2 s no catch;
   offset continua salvo **antes** de imprimir (sem replay de backlog).

## Validação

- Enviar "Teste" no TG → `TG>` no log em ≤ 30 s → flag ON → `avisa.sh`
  → flag OFF em ≤ 1 s → "digitando" some.
- Matar o watcher, rodar `tg_up.cmd` 2× seguidas → só 1 PID node.
- Ler o log do terminal sem digitar nada: o `watch` deve acordar a sessão.
