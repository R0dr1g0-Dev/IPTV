# Limpeza — candidatos (auditado por script em 08/12)

## 1. Imports não usados — 24 em 21 arquivos (66 wildcards listados à parte)

### app/src/main/java/com/romeu/meuappiptv/QuestionarioPerfil.kt (2)
- L43 `androidx.compose.runtime.getValue`
- L48 `androidx.compose.runtime.setValue`

### app/src/main/java/com/romeu/meuappiptv/TelaJogos.kt (2)
- L43 `androidx.compose.runtime.getValue`
- L50 `androidx.compose.runtime.setValue`

### app/src/main/java/com/romeu/meuappiptv/ui/components/Estetica.kt (2)
- L33 `androidx.compose.runtime.getValue`
- L38 `androidx.compose.runtime.setValue`

### app/src/main/java/com/romeu/meuappiptv/ui/components/FiltrosDescobrir.kt (2)
- L29 `androidx.compose.runtime.getValue`
- L32 `androidx.compose.runtime.setValue`

### app/src/main/java/com/romeu/meuappiptv/ui/components/LogoCanal.kt (2)
- L16 `androidx.compose.runtime.getValue`
- L19 `androidx.compose.runtime.setValue`

### app/src/main/java/com/romeu/meuappiptv/ui/theme/TemaApp.kt (2)
- L4 `androidx.compose.runtime.getValue`
- L6 `androidx.compose.runtime.setValue`

### app/src/main/java/com/romeu/meuappiptv/CardsChipsFiltro.kt (1)
- L28 `androidx.compose.runtime.setValue`
- wildcards: L20 `androidx.compose.foundation.lazy.grid.*`, L25 `androidx.compose.material.icons.filled.*`, L26 `androidx.compose.material3.*`, L27 `androidx.compose.runtime.*`, L49 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/MainActivity.kt (1)
- L53 `androidx.compose.runtime.setValue`
- wildcards: L43 `androidx.compose.foundation.lazy.grid.*`, L49 `androidx.compose.material.icons.filled.*`, L50 `androidx.compose.material3.*`, L51 `androidx.compose.runtime.*`, L100 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelaConfiguracoes.kt (1)
- L29 `androidx.compose.runtime.setValue`
- wildcards: L22 `androidx.compose.foundation.lazy.grid.*`, L26 `androidx.compose.material.icons.filled.*`, L27 `androidx.compose.material3.*`, L28 `androidx.compose.runtime.*`, L49 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelaDeAtor.kt (1)
- L24 `androidx.compose.runtime.setValue`
- wildcards: L17 `androidx.compose.foundation.lazy.grid.*`, L21 `androidx.compose.material.icons.filled.*`, L22 `androidx.compose.material3.*`, L23 `androidx.compose.runtime.*`, L39 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelaDetalhesMidia.kt (1)
- L39 `androidx.compose.runtime.setValue`
- wildcards: L27 `androidx.compose.foundation.lazy.grid.*`, L36 `androidx.compose.material.icons.filled.*`, L37 `androidx.compose.material3.*`, L38 `androidx.compose.runtime.*`, L74 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelaDeVideo.kt (1)
- L37 `androidx.compose.runtime.setValue`
- wildcards: L28 `androidx.compose.foundation.lazy.grid.*`, L34 `androidx.compose.material.icons.filled.*`, L35 `androidx.compose.material3.*`, L36 `androidx.compose.runtime.*`, L79 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelaHomeFeed.kt (1)
- L32 `androidx.compose.runtime.setValue`
- wildcards: L21 `androidx.compose.foundation.lazy.grid.*`, L29 `androidx.compose.material.icons.filled.*`, L30 `androidx.compose.material3.*`, L31 `androidx.compose.runtime.*`, L65 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelaLoginSplash.kt (1)
- L33 `androidx.compose.runtime.setValue`
- wildcards: L24 `androidx.compose.foundation.lazy.grid.*`, L30 `androidx.compose.material.icons.filled.*`, L31 `androidx.compose.material3.*`, L32 `androidx.compose.runtime.*`, L50 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelaPerfilAleatorio.kt (1)
- L40 `androidx.compose.runtime.setValue`
- wildcards: L29 `androidx.compose.foundation.lazy.grid.*`, L37 `androidx.compose.material.icons.filled.*`, L38 `androidx.compose.material3.*`, L39 `androidx.compose.runtime.*`, L75 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelasDescobrirCelular.kt (1)
- L33 `androidx.compose.runtime.setValue`
- wildcards: L25 `androidx.compose.foundation.lazy.grid.*`, L29 `androidx.compose.material.icons.filled.*`, L30 `androidx.compose.material3.*`, L31 `androidx.compose.runtime.*`, L63 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelasDramasFlix.kt (1)
- L38 `androidx.compose.runtime.setValue`
- wildcards: L28 `androidx.compose.foundation.lazy.grid.*`, L35 `androidx.compose.material.icons.filled.*`, L36 `androidx.compose.material3.*`, L37 `androidx.compose.runtime.*`, L77 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/TelasListasBusca.kt (1)
- L39 `androidx.compose.runtime.setValue`
- wildcards: L25 `androidx.compose.foundation.lazy.grid.*`, L35 `androidx.compose.material.icons.filled.*`, L36 `androidx.compose.material3.*`, L37 `androidx.compose.runtime.*`, L66 `com.romeu.meuappiptv.ui.components.*`

### app/src/main/java/com/romeu/meuappiptv/data/DramaCatalogDb.kt (0)
- wildcards: L3 `androidx.room.*`

### app/src/main/java/com/romeu/meuappiptv/data/DramaflixModels.kt (0)
- wildcards: L3 `androidx.room.*`

### app/src/main/java/com/romeu/meuappiptv/TelaAdrIAn.kt (0)
- wildcards: L4 `androidx.compose.animation.core.*`, L8 `androidx.compose.foundation.layout.*`, L20 `androidx.compose.material3.*`, L21 `androidx.compose.runtime.*`

## 2. Declarações nunca chamadas (só a declaração existe) — 51

- `prop searchTerm` — app/src/main/java/com/romeu/meuappiptv/AdrianClassifier.kt:27
- `fun getRandomGreeting` — app/src/main/java/com/romeu/meuappiptv/AdrianPhraseBank.kt:142
- `fun getOutOfScopeMessage` — app/src/main/java/com/romeu/meuappiptv/AdrianPhraseBank.kt:151
- `fun getActorMessage` — app/src/main/java/com/romeu/meuappiptv/AdrianPhraseBank.kt:155
- `fun getDirectorMessage` — app/src/main/java/com/romeu/meuappiptv/AdrianPhraseBank.kt:159
- `fun getGenreMessage` — app/src/main/java/com/romeu/meuappiptv/AdrianPhraseBank.kt:163
- `fun FiltroAvancadoDialog` — app/src/main/java/com/romeu/meuappiptv/CardsChipsFiltro.kt:56
- `fun PillGenero` — app/src/main/java/com/romeu/meuappiptv/CardsChipsFiltro.kt:344
- `prop duracaoSeg` — app/src/main/java/com/romeu/meuappiptv/data/ApishortApi.kt:73
- `fun expirou` — app/src/main/java/com/romeu/meuappiptv/data/ApishortApi.kt:131
- `prop PREFS_USADO` — app/src/main/java/com/romeu/meuappiptv/data/ApishortApi.kt:147
- `prop SHORTMAX_FAMILY` — app/src/main/java/com/romeu/meuappiptv/data/ApishortApi.kt:260
- `fun publicarChave` — app/src/main/java/com/romeu/meuappiptv/data/ApishortApi.kt:947
- `fun textoSync` — app/src/main/java/com/romeu/meuappiptv/data/ApishortApi.kt:1375
- `fun getStatus` — app/src/main/java/com/romeu/meuappiptv/data/ApishortApi.kt:1389
- `prop clientLento` — app/src/main/java/com/romeu/meuappiptv/data/AppHttp.kt:33
- `fun buscarCatalogoRapido` — app/src/main/java/com/romeu/meuappiptv/data/DirectDramaScraper.kt:153
- `fun buscarCatalogoRestante` — app/src/main/java/com/romeu/meuappiptv/data/DirectDramaScraper.kt:166
- `fun buscarPorNome` — app/src/main/java/com/romeu/meuappiptv/data/DirectDramaScraper.kt:247
- `fun byPlatform` — app/src/main/java/com/romeu/meuappiptv/data/DramaCatalogDb.kt:83
- `fun olderThan` — app/src/main/java/com/romeu/meuappiptv/data/DramaCatalogDb.kt:86
- `prop isDrama` — app/src/main/java/com/romeu/meuappiptv/data/DramaflixModels.kt:11
- `fun clearDramas` — app/src/main/java/com/romeu/meuappiptv/data/DramaflixModels.kt:94
- `fun getRecentUserNome` — app/src/main/java/com/romeu/meuappiptv/data/DramaflixModels.kt:122
- `fun textoUltimaAtualizacao` — app/src/main/java/com/romeu/meuappiptv/data/JogosApi.kt:184
- `prop ultimaPosicao` — app/src/main/java/com/romeu/meuappiptv/IPTVEngine.kt:33
- `fun indexarCanais` — app/src/main/java/com/romeu/meuappiptv/IPTVEngine.kt:171
- `prop movieGenres` — app/src/main/java/com/romeu/meuappiptv/IPTVEngine.kt:355
- `prop tvGenres` — app/src/main/java/com/romeu/meuappiptv/IPTVEngine.kt:356
- `fun buscarFilmesPorDiretor` — app/src/main/java/com/romeu/meuappiptv/IPTVEngine.kt:1277
- `fun buscarPorGeneroEAnos` — app/src/main/java/com/romeu/meuappiptv/IPTVEngine.kt:1309
- `fun descobrirFilmesSugestao` — app/src/main/java/com/romeu/meuappiptv/IPTVEngine.kt:1331
- `prop telaAnteriorAoTrailer` — app/src/main/java/com/romeu/meuappiptv/MainActivity.kt:336
- `prop midiaAnteriorAoTrailer` — app/src/main/java/com/romeu/meuappiptv/MainActivity.kt:337
- `prop jobCanais` — app/src/main/java/com/romeu/meuappiptv/MainActivity.kt:1084
- `fun SkeletonGridRows` — app/src/main/java/com/romeu/meuappiptv/TelaConfiguracoes.kt:348
- `fun processarMensagemModoIA` — app/src/main/java/com/romeu/meuappiptv/TelaDeAtor.kt:187
- `fun TelaDetalhesTV` — app/src/main/java/com/romeu/meuappiptv/TelaDetalhesMidia.kt:1030
- `fun PerfilConfigItemModern` — app/src/main/java/com/romeu/meuappiptv/TelaPerfilAleatorio.kt:820
- `fun LayoutParaTV` — app/src/main/java/com/romeu/meuappiptv/TelasDescobrirCelular.kt:75
- `fun getIconForCategory` — app/src/main/java/com/romeu/meuappiptv/TelasDescobrirCelular.kt:1340
- `fun TelaDramaflix` — app/src/main/java/com/romeu/meuappiptv/TelasDramasFlix.kt:86
- `fun TelaDetalhesDrama` — app/src/main/java/com/romeu/meuappiptv/TelasDramasFlix.kt:130
- `prop CinzaFooter` — app/src/main/java/com/romeu/meuappiptv/ui/components/Estetica.kt:88
- `fun ChipsPill` — app/src/main/java/com/romeu/meuappiptv/ui/components/Estetica.kt:350
- `prop Purple80` — app/src/main/java/com/romeu/meuappiptv/ui/theme/Color.kt:41
- `prop PurpleGrey80` — app/src/main/java/com/romeu/meuappiptv/ui/theme/Color.kt:42
- `prop Pink80` — app/src/main/java/com/romeu/meuappiptv/ui/theme/Color.kt:43
- `prop Purple40` — app/src/main/java/com/romeu/meuappiptv/ui/theme/Color.kt:45
- `prop PurpleGrey40` — app/src/main/java/com/romeu/meuappiptv/ui/theme/Color.kt:46
- `prop Pink40` — app/src/main/java/com/romeu/meuappiptv/ui/theme/Color.kt:47

## 3. Recursos res/ nunca referenciados — 0


## 4. Gradle (plugins aplicados)

### build.gradle.kts
```

    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.google.services) apply false

```

### app/build.gradle.kts
```

    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    // P0.2 (plano youcine) — embute o Baseline Profile do módulo :baselineprofile
    alias(libs.plugins.baselineprofile)

```

### settings.gradle.kts
```

    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"

```

### gradle/libs.versions.toml
```

```

