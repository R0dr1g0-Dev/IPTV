# Prompt final — Otimização MeuAppIPTV p/ TV Box (adaptado à realidade do projeto)

> Gerado em 06/12/2026 a partir do prompt-genérico de otimização, cruzado com o
> estado real do código (`MainActivity.kt` 9.2k linhas, `app/build.gradle.kts`,
> `AndroidManifest.xml`) e com os planos vivos (`docs/plano_t20_tvbox.md`,
> `docs/plano_t23_lote.md`, `docs/progresso.md`).

---

Você é um engenheiro Android sênior (Kotlin, Android TV/TV Box, streaming, OWASP MASVS)
trabalhando DENTRO da pasta do projeto `MeuAppIPTV`. Leia o que existir antes de alterar.

## Estado atual (já mapeado — use como ponto de partida, não repita a varredura)
- **Compose puro** (sem RecyclerView/Leanback views): as listas são `LazyColumn/LazyRow`
  + Room/Firebase/APIShort. → Paging 3 só vale se as listas de canais VOD ultrapassarem
  ~2–3 mil itens RESIDENTES; senão, prefira keys estáveis + recomposition barata.
- `MainActivity.kt` ≈ **9.202 linhas** (monólito). `IPTVEngine.kt` ≈ 1.600 linhas.
- `ExoPlayer.Builder` criado em ≥3 pontos (MainActivity ~L4903, ~L7992, ~L8143) —
  validar **reuso da instância** e `release()` ao sair de cada tela de player.
- `app/build.gradle.kts`: `isMinifyEnabled=false`, sem `shrinkResources`,
  `abiFilters` = armeabi-v7a + arm64-v8a + **x86 + x86_64**, sem Baseline Profile,
  sem testes de macrobenchmark.
- `AndroidManifest.xml`: `usesCleartextTraffic="true"` (sem `network_security_config`),
  `allowBackup="true"`, `largeHeap="true"`, permissões de mídia externas possivelmente
  não usadas (validar com lint antes de remover).
- Chaves em claro: key TMDB em `IPTVEngine.kt`, tokens Apishort `vbs_…` espalhados,
  chave Drael/APIs próprias — R8 (T23-P7) vai ofuscar; confirmar nada logado/backupado.
- Coil já usado, mas **sem ImageLoader customizado** (sem RGB_565, sem limitação de
  tamanho/downsampling) — 30+ `AsyncImage` em `MainActivity.kt`.
- WebView persistente da Luzia em `MainActivity` (~L576, L8079) — auditar JS/file://.
- Planos JÁ aprovados/em curso que NÃO devem ser reescritos, só executados juntos:
  T20 (teclado TV, hero menor, jogos) e T23 (ESPN-only, Firestore rules, Baseline
  Profile P4, R8/ocultar chaves P7, IA rápida P5).

## Regras do jogo
1. **Não quebrar nada**: mesma API das fontes (APIShort, TMDB, ESPN, M3U/bin2.painelr,
   EPG zed7, Firebase, DramaFlix) e mesmos comportamentos das telas.
2. minSdk 23 preservado; Kotlin idiomático; PT-BR nos comentários/logs; usuário = Rodrigo.
3. Mudança arriscada (split do `MainActivity`, trocar storage, mexer no fluxo de login)
   → **perguntar antes**; micro-otimizações → aplicar direto e compilar (`gradlew.bat assembleDebug`).
4. Cada lote termina compilando. Medir antes/depois quando a métrica existir
   (`dumpsys meminfo`, `dumpsys gfxinfo`, tempo até "Inicialização concluída").

## Fila de trabalho (por prioridade)

### ALTO impacto / baixo risco — começar aqui
- [x] **A1 Build release**: `isMinifyEnabled=true` + `shrinkResources=true` + regras
      ProGuard (Media3, Retrofit-less OkHttp, Room, Firebase). Remover logs sensíveis no
      release (`Log` → wrapper `Asserção debugOnly` ou `BuildConfig.DEBUG`).
- [x] **A2 abiFilters**: manter só `armeabi-v7a` e `arm64-v8a` (APK ~metade do tamanho).
- [x] **A3 Coil customizado** (`Application` + `ImageLoaderFactory`): ✅ 06/12 — `MeuAppIptvApplication` + `ImageLoaderComTeto` (teto 800 px; Coil 2.7 não tem sizeTester no builder) + `CoilDrama.get()` como fonte única. Memória ficou em 12% (decisão T21 > os 25% do prompt).
      `BitmapConfig.RGB_565`, `sizeTester` com limites reais dos alvos
      (pôster w342/w500, logo w185, banner ≤780), memory cache ≈ 25 % do heap,
      disk cache 50 MB. Ganho direto nos 80–100 MB de heap da box.
- [x] **A4 network_security_config.xml**: `cleartextTrafficPermitted=false` por padrão +
      exceptions documentadas SOMENTE para os hosts HTTP do provedor
      (`bin2.painelr.top`, `zed7.top`, dramas se for HTTP) com comentário do motivo.
- [x] **A5 Manifest**: `allowBackup="false"` (+ `fullBackupContent=""` ou data-extraction
      rules), remover permissões de mídia não usadas (confirmar via lint),
      `debuggable=false` implícito no release (ok), revisar `READ_MEDIA_*`.
- [x] **A6 Player**: ✅ dono único/release já existiam (zapping troca MediaItem na mesma instância); falta só `PlayerBuffers.kt` (LoadControl conservador p/ ao vivo) nos 3 builders — feito 06/12.: um dono único do `ExoPlayer` por tela de player; criar uma vez,
      trocar `MediaItem` no zapping (rápido), `release()` no dispose/onStop; buffer
      tuned p/ ao vivo (`LoadControl` com `bufferForPlaybackMs` conservador).

### MÉDIO impacto
- [x] **B1 Rede**: `OkHttpClient` **singleton compartilhado** (IPTVEngine, scrapers,
      DdNet, DraelClient) com connect/read/write timeout, gzip, cache disque 20 MB,
      retry+backoff; requests canceláveis via scope da tela.
- [x] **B2 Parsing**: confirmação de que todo parse de M3U/HTML/JSON roda em
      `Dispatchers.IO` e nunca aloia lista intermediária gigante sem necessidade
      (streaming de linha no M3U já deve existir — manter).
- [x] **B3 Cast lazy**: `CastContext`/GMS só inicializar quando GMS presente
      (`packageManager.getApplicationInfo("com.google.android.gms")`) — mata os
      ~5 s de retry do GMS morto na TVBox (T23-P4 item 3).
- [x] **B4 Boot**: serialização TMDB herdada (cadeia serial + Semaphore 8 na ESPN); "adiar libs" fica p/ depois.: serializar chamadas TMDB paralelas com semáforo(2) no init
      (T20-P6 item 2); adiar libs não essenciais (Jsoup só drama, LiteRT preguiçoso).
- [x] **B5 WebView Luzia**: `javaScriptEnabled` mínimo necessário, `allowFileAccess=false`,
      destruir/destacar quando a IA fechar; credencial Drael fora de `strings.xml`.
- [ ] **B6 Secret store**: ⚠️ perguntar antes (mexe no storage/login) — senha IPTV hoje em plaintext `PASS` nas prefs.: credenciais user/pass/URL da lista em
      EncryptedSharedPreferences ou DataStore + Keystore (nunca em log, nunca em backup
      plaintext — casa com A5).

### BAIXO impacto / médio prazo
- [ ] **C1 Baseline Profile** (plugin `androidx.baselineprofile`): módulo
      `baselineProfile` com macrobenchmark de boot → home → troca de canal → scroll.
      Executar junto com T23-P4.
- [x] **C2 DebugTools**: LeakCanary 2.14 debugImplementation + StrictMode só em build debuggable (06/12).: LeakCanary (debugImplementation) + StrictMode em debug;
      rodar 1 ciclo de caça a vazamentos antes do split do `MainActivity`.
- [ ] **C3 Credential pinning**: só nas APIs próprias (drael.sh) — provador com SPKI
      pin; se churn de cert assustar, deixar só HTTPS+cleartext config.
- [ ] **C4 Split do `MainActivity`** (refactor mecânico em `TelaHome.kt`, `TelaCanais.kt`,
      `PlayerTv.kt` etc.) — maior risco; só depois de C2 não achar leak e com Rodrigo de acordo.
- [ ] **C5 Root/Integrity**: play-integrity é opcional na TVBox; se pesar, detectar
      root/ambiente e degradar graciosamente (sem bloquear funcionalidade).

## Medição obrigatória (antes → depois, na TVBox real)
| Métrica | Como medir | Meta |
|---|---|---|
| Boot frio até Home | logcat timestamp | < 8 s |
| Zapping de canal | clique→primeiro frame | < 1,5 s |
| Scroll de grade | `dumpsys gfxinfo` p90 | ≤ 150 ms |
| Heap em uso | `dumpsys meminfo` pós-navegação | < 180 MB (semi-heap ok) |
| Tamanho APK release | output gradle | comparar c/ e s/ R8+ABI |

## Entrega de cada lote
1. Diff resumido do que mudou e por quê (1 linha por mudança).
2. `gradlew.bat assembleDebug` (e `assembleRelease` quando mexer no build) passando.
3. Métricas quando a fila tocar em algo mensurável.
4. Atualização curta em `docs/progresso.md`.
