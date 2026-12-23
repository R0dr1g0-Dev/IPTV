@echo off
rem iniciar_lan.bat — sobe o Web App na LAN (T38): http://localhost:8080
rem Para usar de TV/Fire Stick/iPhone: mantenha o PC ligado e abra
rem http://192.168.1.118:8080 (IP da máquina) no navegador do aparelho.
cd /d "%~dp0"
start "MeuApp IPTV (web)" cmd /k "python serve.py 8080"
timeout /t 2 >nul
start "" "http://localhost:8080/"