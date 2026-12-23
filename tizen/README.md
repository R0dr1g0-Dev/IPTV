# Tizen — empacotar e instalar o MeuApp IPTV na Samsung TV

O app é o MESMO Web App de `webapp/` (raiz sobe: `index.html`, `css/`, `js/`, `vendor/`,
`icon.webp`, `manifest.webmanifest` + `config.xml` aqui na raiz do pacote).

## 1. Gerar o pacote

```bat
powershell -ExecutionPolicy Bypass -File build_wgt.ps1
```

Gera `webapp\dist\meuapp-iptv.wgt` (é um ZIP com o `config.xml` na raiz).

## 2. Instalar na TV — 3 caminhos (do mais fácil ao "oficial")

| Caminho | Como | Quando usar |
|---|---|---|
| **Navegador da TV** | Apps → Internet/Browser → digitar a URL do app (ex.: `http://IP-DO-PC:8080`) | Teste rápido, sem instalar nada |
| **sdb + modo dev** | TV: Apps → rodar o app "Developer Mode" / atalho `12345` → IP do PC → `sdb connect IP` → `sdb install meuapp-iptv.wgt` | Dia a dia na Samsung TV (requer IP fixo/DHCP reserva) |
| **Tizen Studio (CLI)** | `tizen package -t wgt -s cert-profile -- .` e `tizen install -n dist\meuapp-iptv.wgt <ip-da-tv>` | Quando quiser certificado/loja própria |

> Sem certificado de desenvolvedor, a TV pede confirmação na primeira instalação
> (janela "Novo app permitindo instalar?" → Permitir).

## 3. Observações

- `config.xml` já traz `profile tv-samsung`, `hwkey-event=enable` (botão Voltar do
  controle vira `Backspace`/`GoBack` no JS) e `<access origin="*">` para o fetch
 .cross-domínio (painel M3U, EPG, streams e capas).
- O D-Pad é tratado em `js/app.js` (`aoTeclado`): setas movem o foco, OK clica,
  Voltar fecha o player.
- Se a TV for antiga (Tizen 3), testar primeiro pelo navegador da TV — o WebKit
  dela é o elo mais fraco de todos os alvos.