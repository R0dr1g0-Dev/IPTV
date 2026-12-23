@echo off
rem deploy_web.bat — publica o Web App em DOIS lugares:
rem   • Vercel:  https://webapp-drab-six.vercel.app — função /api/proxy (CORS) + espelho https
rem   • GitHub Pages: http://r0dr1g0-dev.github.io/IPTV/ — HTTP puro: o stream do
rem     painel é http-only (soxcl/sharkcdn sem TLS) e em https o Chrome mata como
rem     mixed content. É O LINK QUE TOCA (canal e filme).
rem 1ª vez: login (`npx vercel login` / git já autenticado).
cd /d "%~dp0"
call npx vercel deploy --prod --yes
call npx gh-pages -d . --no-history -t "deploy webapp"
echo.
rem Avisa o Rodrigo no Telegram (mensagem por arquivo — argv do MSYS corrompia acentos)
> ..\_tmp\_avisa_deploy.txt echo Deploy webapp no ar: http://r0dr1g0-dev.github.io/IPTV/ (http — o que toca) e https://webapp-drab-six.vercel.app (proxy/CORS).
bash ..\avisa.sh "@../_tmp/_avisa_deploy.txt"
echo.
echo Pronto! Teste: http://r0dr1g0-dev.github.io/IPTV/
pause