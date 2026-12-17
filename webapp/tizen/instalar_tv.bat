@echo off
rem instalar_tv.bat — empurra o .wgt pra TV Samsung (Tizen)
rem Pre-requisitos (uma vez só):
rem   1) Na TV: Smart Hub > Apps > aperta 1 2 3 4 5 no controle > Developer Mode ON
rem      > digita o IP deste PC (192.168.1.20) > OK > TV reinicia.
rem   2) No PC: Tizen Studio (ou só as CLI tools) com o sdb.exe no PATH.
rem Uso:  instalar_tv.bat <ip-da-tv>      (ex.: 192.168.1.50)
setlocal
set TV=%1
if "%TV%"=="" (
  echo Uso: instalar_tv.bat ^<ip-da-tv^>    ex.: instalar_tv.bat 192.168.1.50
  pause
  exit /b 1
)
where sdb >nul 2>nul
if errorlevel 1 (
  echo [ERRO] sdb.exe nao encontrado — instale o Tizen Studio e ponha o sdb no PATH
  echo        (normalmente em %%TIZEN_STUDIO%%\tools\ide-bin\sdb.exe)
  pause
  exit /b 1
)
echo Conectando na TV %TV% ...
sdb connect %TV%
echo Instalando o .wgt ...
sdb install "%~dp0..\dist\meuapp-iptv.wgt"
if errorlevel 1 (
  echo [ERRO] install falhou — ve se a TV aceitou o developer mode
  pause
  exit /b 1
)
echo.
echo Pronto! Na TV: Smart Hub > lista de Apps > "MeuApp IPTV"
echo Pra atualizar depois: roda de novo (reinstala por cima).
pause