@echo off
rem tg_checar.cmd - le as ultimas mensagens do TG do log compartilhado (sem depender do push ao vivo).
powershell -NoProfile -Command "Get-Content _tmp\tg_watcher.log -Tail 10"
