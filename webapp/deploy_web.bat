@echo off
rem deploy_web.bat — sobe o Web App (+ meuapp-iptv.wgt) pra Vercel
rem 1ª vez: faz login e aceita o projeto (perguntas padrão).
rem Depois: cada execução publica em https://<projeto>.vercel.app
rem   • app:        /            (index.html)
rem   • download:   /meuapp-iptv.wgt   ← URL que o usuário joga no MSX ou
rem                 no Apps2Samsung (apps2samsung.com) pra instalar na TV.
cd /d "%~dp0.."
call npx vercel deploy --prod --yes
echo.
echo Pronto! Anote a URL e teste: <url>/meuapp-iptv.wgt
pause