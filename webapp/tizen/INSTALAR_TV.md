# Instalar o Romi Play (wgt) na TV Samsung

O `sdb install` puro **não registra** o wgt nesse firmware (Tizen 10, `install failed[118, -4]
"Load archive info fail"`). Quem resolve é o **Apps2Samsung CLI**: ele cria o certificado público
da TV (login na conta Samsung no browser), gera o device-profile e re-assina o pacote.

```bat
:: 1. baixar o CLI (uma vez)
curl -L -o _tmp\_a2s.zip https://github.com/Apps2Samsung/Apps2Samsung/releases/download/v3.3.1/Apps2Samsung.Cli-v3.3.1-win-x64.zip
powershell -NoProfile -Command "Expand-Archive -Path _tmp\_a2s.zip -DestinationPath _tmp\_a2s -Force"

:: 2. gerar o wgt assinado (staging limpo do webapp em _tmp/_wgt_stage)
cd _tmp\_wgt_stage
..\node_modules\.bin\tizenjs.cmd build . -t wgt -o ..\_romi.wgt --author ..\_certs\author.p12 --authorPwd romiplay --distributor ..\_certs\distributor.p12 --distributorPwd romiplay
cd ..\..

:: 3. instalar (o browser abre pra logar na conta Samsung; 5 min de janela)
_tmp\_a2s\apps2samsung-cli.exe install _tmp\_romi.wgt --tv 192.168.1.3 --local-ip 192.168.1.21 --plain --yes

:: 4. abrir
_tmp\_a2s\apps2samsung-cli.exe launch hnNbXF1Hky.hnNbXF1Hky --tv 192.168.1.3 --plain --yes
```

## Lições deste firmware
- **Id do pacote travado na TV** = `install failed[118, -4]` mesmo com pacote bom. Se travar,
  troca o `tizen:application id/package` no `config.xml` (o a2s remaneja sozinho por TV e
  "lembra" do id pra updates: `hnNbXF1Hky` nesta TV).
- Assinatura própria (node-forge, senha `romiplay`, DUID no SAN) basta: o a2s re-assina com o
  certificado público da conta Samsung.
- `sdb install` empurra o arquivo mas o `vd_appinstall` não registra; o cliente node do
  SushyDev/tizen-homebrew (`_tmp/thb/`) empurra via sync stream e só o a2s fecha o install.
- Com o **TizenBrew** na TV, pacotes futuros podem ser mandados pelo celular/PC sem a2s.