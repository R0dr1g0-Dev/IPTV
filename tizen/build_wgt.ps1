# build_wgt.ps1 — empacota o Web App como .wgt (Tizen)
# Uso:  powershell -ExecutionPolicy Bypass -File build_wgt.ps1
# Saida: webapp\dist\meuapp-iptv.wgt
#
# O .wgt e um ZIP: todo o conteudo de webapp\ (index.html, css, js, vendor,
# icon, manifest) + tizen\config.xml na RAIZ do pacote.

$ErrorActionPreference = 'Stop'
$raiz    = Split-Path $PSScriptRoot -Parent          # pasta webapp\
$dist    = Join-Path $raiz 'dist'
$wgt     = Join-Path $dist 'meuapp-iptv.wgt'
$staging = Join-Path $env:TEMP ('wgt_' + [guid]::NewGuid().ToString('N'))

if (-not (Test-Path $dist)) { New-Item -ItemType Directory -Path $dist | Out-Null }
New-Item -ItemType Directory -Path $staging | Out-Null

# Copia tudo MENOS dist\, tizen\ e a cópia do próprio .wgt (evita empacotar
# dentro dele mesmo). A cópia viva fica na raiz do webapp/ p/ a Vercel servir
# em https://<app>/meuapp-iptv.wgt — é a URL que o usuário joga no MSX/Apps2Samsung.
Get-ChildItem -Path $raiz -Force | Where-Object { $_.Name -ne 'dist' -and $_.Name -ne 'tizen' -and $_.Name -ne 'meuapp-iptv.wgt' -and $_.Name -ne '__pycache__' } |
    ForEach-Object { Copy-Item $_.FullName -Destination $staging -Recurse -Force }

# config.xml do Tizen vai para a raiz do pacote
Copy-Item (Join-Path $PSScriptRoot 'config.xml') -Destination $staging -Force

if (Test-Path $wgt) { Remove-Item $wgt -Force }
$zipTmp = Join-Path $dist 'meuapp-iptv.zip'
if (Test-Path $zipTmp) { Remove-Item $zipTmp -Force }
Compress-Archive -Path (Join-Path $staging '*') -DestinationPath $zipTmp -CompressionLevel Optimal
Move-Item $zipTmp $wgt
# Cópia pública (download do usuário — MSX/Apps2Samsung na raiz do site)
Copy-Item $wgt (Join-Path $raiz 'meuapp-iptv.wgt') -Force

Remove-Item $staging -Recurse -Force
$kb = [math]::Round((Get-Item $wgt).Length / 1KB)
Write-Host ("OK: " + $wgt + " (" + $kb + " KB)")