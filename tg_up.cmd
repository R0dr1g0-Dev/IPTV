@echo off
rem tg_up.cmd - garante o watcher do Telegram vivo (idempotente: chamavel de qualquer terminal).
cd /d "%~dp0"
if not exist _tmp mkdir _tmp
powershell -NoProfile -Command "if (Get-CimInstance Win32_Process -Filter \"name='node.exe'\" | Where-Object { $_.CommandLine -like '*_aguarda_tg.mjs*' }) { exit 0 } else { exit 1 }"
if errorlevel 1 start "" /min cmd /c "node docs\_aguarda_tg.mjs >> _tmp\tg_watcher.log 2>&1"