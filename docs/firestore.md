# MeuAppIPTV — Firestore (T1: login Apps Script → Firebase)

> Criado por Drael em 29/11/2026 · Usuário de referência: **Rodrigo** (`drigoronet1@gmail.com`)
> Objetivo: substituir o Apps Script (`script.google.com/.../exec?email=&senha=`) por **Firebase Auth + Firestore**.

## 1. Modelo de dados

O Apps Script devolve hoje, por e-mail+senha:

| Campo Apps Script | Tipo | Vai para |
|---|---|---|
| `status` ("sucesso") | — | vira o resultado do `signInWithEmailAndPassword` (erro = "usuário ou senha incorretos") |
| `userIptv` | string | campo `userIptv` |
| `passIptv` | string | campo `passIptv` |
| `expiracao` | string `dd/MM/yyyy` | campo `expiracao` (mesmo formato — o app já parseia assim) |
| `nome` | string | campo `nome` |
| `Email` | string | **ID do documento** (e-mail do usuário) |

**Estrutura no Firestore:**

```
coleção: usuarios
 └── documento: drigoronet1@gmail.com   ← ID = e-mail de login (minúsculo)
      ├── userIptv : string  = "n24db55"
      ├── passIptv : string  = "rdqatu8"
      ├── expiracao: string  = "13/11/2026"
      └── nome     : string  = "Rodrigo"
```

> Um documento por pessoa que usa o app. Para cada novo usuário: criar o **usuário na Auth** (passo 3) **+** o **documento** com o mesmo e-mail como ID (passo 5).

## 2. Passo a passo no Firebase Console

1. **Criar o projeto** — [console.firebase.google.com](https://console.firebase.google.com) → "Adicionar projeto" → nome sugerido `meuappiptv` → Analytics: pode desativar → Criar.
2. **Autenticação** — menu *Build → Authentication → Get started* → aba *Sign-in method* → **E-mail/senha: Ativado** → Salvar.
3. **Cadastrar o usuário de login** — *Authentication → Users → Adicionar usuário*:
   - E-mail: `drigoronet1@gmail.com`
   - Senha: **a mesma senha que você usa hoje no app** (é ela que vai logar; o Firebase guarda hasheada, não precisa anotar).
   - (Se houver outras pessoas usando o app, repetir aqui para cada uma.)
4. **Criar o Firestore** — *Build → Firestore Database → Criar banco de dados* → modo **Produção** → localização: `southamerica-east1` (São Paulo) se aparecer na lista; senão, `nam5` → Criar.
5. **Criar o documento** — no Firestore Database, "+ Criar coleção":
   - Nome da coleção: `usuarios`
   - ID do documento: `drigoronet1@gmail.com` (exatamente o e-mail, minúsculo — o app busca por ele)
   - Adicionar campos (todos **String**):

   | Campo | Valor |
   |---|---|
   | `userIptv` | `n24db55` |
   | `passIptv` | `rdqatu8` |
   | `expiracao` | `13/11/2026` ← atualizar este valor quando o plano vencer |
   | `nome` | `Rodrigo` |

6. **Regras de segurança** — aba *Regras* do Firestore → colar (repor o conteúdo inteiro):

   ```
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {
       // Cada usuário só lê o próprio documento (busca por e-mail)
       match /usuarios/{email} {
         allow get: if request.auth != null
                    && request.auth.token.email == email;
         // create/update/delete ficam negados: os dados são editados
         // por você no console (o console ignora essas regras).
       }
     }
   }
   ```

   > **Modo teste** (opcional, só enquanto estamos implementando o T1 no app — trocar as regras por):
   > ```
   > rules_version = '2';
   > service cloud.firestore {
   >   match /databases/{database}/documents {
   >     match /{document=**} { allow read, write: if true; }
   >   }
   > }
   > ```
   > Depois do T1 aprovado, voltar para as regras do modo produção acima.

7. **Baixar o `google-services.json`** (desbloqueia também a etapa Gradle do T1) — ⚙️ *Configurações do projeto → Geral* → seção "Seus aplicativos" → ícone **Android** → nome do pacote `com.romeu.meuappiptv` → Registrar aplicativo → **Baixar `google-services.json`** → colocar na pasta `app/` do projeto (ao lado do `build.gradle.kts`).

## 3. O que muda no app (para eu implementar no T1, depois que o arquivo existir)

- Gradle: plugin `com.google.gms.google-services` + dependência `firebase-auth` (+ `firebase-firestore`).
- `TelaDeLogin`: substituir a chamada HTTP do Apps Script por
  1. `FirebaseAuth.getInstance().signInWithEmailAndPassword(email, senha)`
  2. Sucesso → `Firestore.getInstance().collection("usuarios").document(email).get()` → ler `userIptv/passIptv/expiracao/nome`
  3. Gravar nos **mesmos prefs de hoje** (`USER/PASS/EXPIRACAO/NOME_REAL/EMAIL_REAL`) → **restante do app não muda nada**.
- Erros: `auth/user-not-found` e `auth/wrong-password` → mensagem atual "Usuário ou senha incorretos."; documento ausente → "Conta sem dados IPTV — fale com o admin.".
- App **não tem tela de cadastro** (mesmo comportamento de hoje): quem quer usar precisa ter o usuário criado no passo 3 + o documento no passo 5.

## 4. Manutenção (dia a dia)

- **Plano venceu?** Console → Firestore → `usuarios/drigoronet1@gmail.com` → editar `expiracao` (dd/MM/yyyy). Sem rebuild, sem tocar no app.
- **Trocou a senha do painel IPTV (painelr.top)?** Editar `userIptv`/`passIptv` no mesmo documento. O app pega os valores novos no próximo login (os prefs locais guardam os da última vez — logout/login renova).
- **Novo usuário:** passo 3 (Auth) + passo 5 (documento) com o e-mail dele.

## 5. Painel do Vendedor (admin.html — 17/12)
> O webapp ganhou `/admin.html`: login Firebase + CRUD da coleção `usuarios` (lançar/editar/excluir clientes, campo `indicadoPor` e relatório de indicações). Para o vendedor ESCREVER, as regras precisam virar:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /usuarios/{email} {
      allow read:  if request.auth != null;
      allow write: if request.auth != null;
    }
    match /{document=**} {
      allow read, write: if true;   // (dramas_catalog, drama_videos, etc. já abertos)
    }
  }
}
```

> Colar em Firestore → Regras → Publicar. O app não muda nada (só ficou mais permissivo).
