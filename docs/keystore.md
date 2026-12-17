# Keystore do release — MeuAppIPTV

> Criada em 17/12/2026 · `app/meuappiptv.jks` (PKCS12, RSA 2048, validade 30 anos).
> O release deixa de assinar com a chave debug (comentário do "Lote performance 07/12").

| Campo | Valor |
|---|---|
| Arquivo | `app/meuappiptv.jks` (versionado no git) |
| Alias | `meuappiptv` |
| Store password | `F5aG2aPDb5hgSGSD` |
| Key password | `F5aG2aPDb5hgSGSD` |
| DN | `CN=R0dr1g0-Dev, OU=MeuAppIPTV, O=R0dr1g0-Dev, L=Brasil, C=BR` |

## Como usar

- `app/build.gradle.kts` → `signingConfigs.create("release")` já aponta pra `meuappiptv.jks`;
  `buildTypes.release` usa `signingConfigs.getByName("release")`.
- Gerar APK/Bundle de release: `gradlew.bat assembleRelease` (ou `bundleRelease`).

## ⚠️ Regras

- **Nunca perder este arquivo**: é a assinatura do app na Play Store / atualização
  in-place (mesma chave = update sem desinstalar).
- Backup fora do repo recomendado (ex.: drive + um pendrive).
- Se trocar de chave no futuro, o primeiro APK assinado com a nova chave não
  atualiza por cima do antigo (precisa desinstalar).

## Comandos úteis

```bat
"C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v ^
  -keystore app\meuappiptv.jks -storepass F5aG2aPDb5hgSGSD
```