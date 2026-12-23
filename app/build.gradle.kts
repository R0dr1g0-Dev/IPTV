plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    // P0.2 (plano youcine) — embute o Baseline Profile do módulo :baselineprofile
    alias(libs.plugins.baselineprofile)
}

import java.util.Properties

android {
    namespace = "com.romeu.meuappiptv"
    compileSdk = 36

    // T442 — chave do TMDB fora do código-fonte: vem de local.properties
    // (machine-specific, fora do git) e vira BuildConfig.TMDB_KEY.
    val localProps = Properties().apply {
        val f = rootProject.file("local.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    val tmdbKey = localProps.getProperty("TMDB_KEY", "").trim()

    defaultConfig {
        applicationId = "com.romeu.meuappiptv"
        
        // 1. minSdkVersion 23 (Android 6.0) é o mínimo suportado pela Media3/ExoPlayer
        minSdk = 23
        targetSdk = 35

        versionCode = 5
        versionName = "1.3.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "TMDB_KEY", "\"$tmdbKey\"")

        // Otimização A2 — só ABI ARM: x86/x86_64 não existe em TV Box nem celular;
        // tirar os dois corta ~40% do APK (libs nativas Media3/Coil) sem perder aparelho.
        ndk {
            abiFilters.addAll(setOf("armeabi-v7a", "arm64-v8a"))
        }
    }

    // Keystore própria do release (T-infra 17/12) — antes o release assinava
    // com a chave debug. Senha registrada em docs/keystore.md.
    signingConfigs {
        create("release") {
            storeFile = file("meuappiptv.jks")
            storePassword = "F5aG2aPDb5hgSGSD"
            keyAlias = "meuappiptv"
            keyPassword = "F5aG2aPDb5hgSGSD"
        }
    }

    buildTypes {
        release {
            // Otimização A1 — R8 + shrink no release (debug segue rápido p/ testar).
            // Regras em proguard-rules.pro (Room/Firestore/Cast/media3).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // T-infra 17/12 — keystore própria (app/meuappiptv.jks); o baselineprofile
            // instala o release assinado normalmente.
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // Migrado de kotlinOptions para compilerOptions (Requisito AGP 9.x)
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.pierfrancescosoffritti.androidyoutubeplayer:core:13.0.0")

    // Media3 / Cast
    implementation("androidx.media3:media3-exoplayer:1.10.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.10.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.10.1")
    implementation("androidx.media3:media3-ui:1.10.1")
    implementation("androidx.media3:media3-cast:1.10.1")
    implementation("androidx.mediarouter:mediarouter:1.8.1")
    implementation("com.google.android.gms:play-services-cast-framework:22.3.1")

    // Networking / Images
    implementation("com.squareup.okhttp3:okhttp:5.4.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    // T433 P3-a — QRCode de login pelo celular (sem UI, só encode)
    implementation("com.google.zxing:core:3.5.3")

    // Otimização B6 — cofre de credenciais (EncryptedSharedPreferences + Keystore)
    implementation("androidx.security:security-crypto:1.0.0")

    // Android TV
    implementation(libs.androidx.tv.foundation)
    implementation(libs.androidx.tv.material)

    // Room + Jsoup
    implementation(libs.jsoup)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Firebase (Auth + Firestore — T1: login Apps Script → Firebase)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")

    testImplementation("junit:junit:4.13.2")
    // Otimização C2 — caça-a-vazamentos só no debug (release não paga nada)
    debugImplementation("com.squareup.leakcanary:leakcanary-android:2.14")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// P0.2 (plano youcine) — liga o módulo gerador do Baseline Profile ao variant
// RELEASE pela DSL do consumer plugin (o `baselineProfile(project(...))` solto
// jogava um artefato "provider(?)" no classpath do KSP e quebrava o build).
baselineProfile {
    variants {
        create("release") {
            from(project(":baselineprofile"))
        }
    }
}

// 🐛 O consumer do Baseline Profile injeta nos source sets "release"‑derivados
// (nonMinifiedRelease/benchmarkRelease) um srcDir LITERAL "provider(?)" (um
// DirectoryProperty não resolvido vira string); os tasks de compilação/KSP do
// AGP explodirem em Paths.get ("Illegal char <?>"). A limpeza roda NO MAIS EARLY
// possível (onVariants, antes dos tasks serem registrados) e o pós-.evaluate
// pega o que sobrar.
fun limpaSrcDirsFantasma() {
    runCatching {
        val android = extensions.findByName("android") ?: return@runCatching
        val sets = android.javaClass.getMethod("getSourceSets").invoke(android) as Iterable<Any>
        for (sset in sets) {
            val name = (sset as org.gradle.api.Named).name
            if (!name.contains("onMinifiedRelease") && !name.contains("enchmarkRelease")) continue
            val kds = sset.javaClass.getMethod("getKotlin").invoke(sset)
            @Suppress("UNCHECKED_CAST")
            val dirs = kds.javaClass.getMethod("getSrcDirs").invoke(kds) as java.util.Set<java.io.File>
            val limpos = dirs.filter { !it.path.contains("provider(") }
            if (limpos.size != dirs.size) {
                kds.javaClass.methods.first { it.name == "setSrcDirs" }.invoke(kds, limpos)
            }
        }
    }.onFailure { println("BP-FIX-AGP-ERRO: $it") }
}

extensions.findByName("androidComponents")?.let { ac ->
    runCatching {
        val selector = ac.javaClass.getMethod("selector").invoke(ac)
        val action = object : groovy.lang.Closure<Any?>(this) {
            fun doCall(it: Any?): Any? { limpaSrcDirsFantasma(); return null }
            fun doCall(): Any? { limpaSrcDirsFantasma(); return null }
        }
        var mm: java.lang.reflect.Method? = null
        for (cand in ac.javaClass.methods) {
            if (cand.name == "onVariants" && cand.parameterCount == 2) { mm = cand; break }
        }
        mm!!.invoke(ac, selector, action)
    }.onFailure { println("BP-FIX-ONVARIANTS-ERRO: $it") }
}

afterEvaluate {
    runCatching {
        val kotlinExt = extensions.findByName("kotlin") ?: return@runCatching
        val sourceSets = kotlinExt.javaClass.getMethod("getSourceSets").invoke(kotlinExt) as Iterable<Any>
        for (ss in sourceSets) {
            val name = (ss as org.gradle.api.Named).name
            if (!name.contains("onMinifiedRelease") && !name.contains("enchmarkRelease")) continue
            val kds = ss.javaClass.getMethod("getKotlin").invoke(ss)
            @Suppress("UNCHECKED_CAST")
            val dirs = kds.javaClass.getMethod("getSrcDirs").invoke(kds) as java.util.Set<java.io.File>
            println("BP-FIX-KGP [$name] antes=${dirs.map { it.path }.filter { it.contains("provider(") }}")
            val limpos = dirs.filter { !it.path.contains("provider(") }
            if (limpos.size != dirs.size) {
                val setter = kds.javaClass.methods.first { it.name == "setSrcDirs" }
                setter.invoke(kds, limpos)
            }
        }
    }.onFailure { println("BP-FIX-KGP-ERRO: $it") }
    // O MESMO srcDir fantasma também entra pelo lado do AGP (android.sourceSets): é
    // de lá que o KSP monta os inputs do task. Limpa nos dois.
    runCatching {
        val android = extensions.findByName("android") ?: return@runCatching
        val sets = android.javaClass.getMethod("getSourceSets").invoke(android) as Iterable<Any>
        for (sset in sets) {
            val name = (sset as org.gradle.api.Named).name
            if (!name.contains("onMinifiedRelease") && !name.contains("enchmarkRelease")) continue
            val kds = sset.javaClass.getMethod("getKotlin").invoke(sset)
            @Suppress("UNCHECKED_CAST")
            val dirs = kds.javaClass.getMethod("getSrcDirs").invoke(kds) as java.util.Set<java.io.File>
            val limpos = dirs.filter { !it.path.contains("provider(") }
            println("BP-FIX-AGP [$name] antes=${dirs.size} depois=${limpos.size}")
            if (limpos.size != dirs.size) {
                val setter = kds.javaClass.methods.first { it.name == "setSrcDirs" }
                setter.invoke(kds, limpos)
            }
        }
    }.onFailure { println("BP-FIX-AGP-ERRO: $it") }
    // …e a lista de bibliotecas dos tasks de COMPILAÇÃO dessas variants (o KSP usa
    // compileLibraries como entrada e o fantasma volta por aí).
    runCatching {
        tasks.matching { it.name == "compileNonMinifiedReleaseKotlin" || it.name == "compileBenchmarkReleaseKotlin" }
            .configureEach {
                val lib = javaClass.getMethod("getLibraries").invoke(this) as org.gradle.api.file.ConfigurableFileCollection
                val files = lib.files.toList()
                val bad = files.filter { it.path.contains("provider(") }
                println("BP-FIX-COMPILE [$name] ruins=${bad.size}")
                if (bad.isNotEmpty()) lib.setFrom(files.filter { !it.path.contains("provider(") })
            }
    }.onFailure { println("BP-FIX-COMPILE-ERRO: $it") }
    // …e os INPUTS do próprio task KSP: as file trees de sourceRoots foram criadas NO
    // REGISTRO das tasks (antes desta limpeza) com a raiz fantasma. Em vez de
    // resolver a coleção antiga (o stat explode), RECONSTRÓI do zero a partir dos
    // srcDirs já limpos.
    runCatching {
        val kotlinExt2 = extensions.findByName("kotlin") ?: return@runCatching
        val allSets = kotlinExt2.javaClass.getMethod("getSourceSets").invoke(kotlinExt2) as Iterable<Any>
        val goodDirs = mutableListOf<java.io.File>()
        for (ss2 in allSets) {
            val kds2 = ss2.javaClass.getMethod("getKotlin").invoke(ss2)
            @Suppress("UNCHECKED_CAST")
            val dirs2 = kds2.javaClass.getMethod("getSrcDirs").invoke(kds2) as java.util.Set<java.io.File>
            for (d in dirs2) {
                if (d.path.contains("provider(")) continue
                if (d.path.replace('/', '\\').contains("\\build\\generated\\ksp\\")) continue
                goodDirs.add(d)
            }
        }
        val trees = goodDirs.map { project.fileTree(it) }
        for (tn in listOf("kspNonMinifiedReleaseKotlin", "kspBenchmarkReleaseKotlin")) {
            val t = tasks.findByName(tn) ?: continue
            val cfg = t.javaClass.methods.first { it.name == "getKspConfig" }.invoke(t)
            for (getter in listOf("getSourceRoots", "getJavaSourceRoots")) {
                @Suppress("UNCHECKED_CAST")
                val coll = cfg.javaClass.methods.first { it.name == getter }.invoke(cfg)
                        as org.gradle.api.file.ConfigurableFileCollection
                println("BP-FIX-KSPIN [$tn.$getter] -> ${trees.size} árvores limpas")
                coll.setFrom(trees)
            }
        }
    }.onFailure { println("BP-FIX-KSPIN-ERRO: $it") }
}
