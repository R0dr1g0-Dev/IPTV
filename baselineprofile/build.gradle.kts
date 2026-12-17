// P0.2 (plano youcine) — módulo do Baseline Profile.
// Roda um macrobenchmark (boot → home → scroll) NA BOX e grava o profile em
// src/main/generated/baselineProfiles. O plugin do :app copia pro APK
// (assets/dexopt/baseline.prof) e o ART usa na INSTALAÇÃO — é isto que mata
// os ~16 s de dexopt/JIT no primeiro boot depois de cada APK novo.
plugins {
    // AGP já está no classpath via :app — pedir com versão conflita;
    // por isso o id sem version aqui.
    id("com.android.test")
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.romeu.meuappiptv.benchmark"
    compileSdk = 36

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    defaultConfig {
        minSdk = 23
        targetSdk = 35
        // Coleta o perfil em QUALQUER execução deste connected*AndroidTest
        testInstrumentationRunnerArguments["androidx.benchmark.enabledRules"] = "BaselineProfile"
    }
    // Mesmo alvo do :app — sem isto o módulo de teste casa Java 11 × Kotlin 21
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // Obs.: o par correto é connectedNonMinifiedReleaseAndroidTest — é o que
    // casa com o app SEM R8 (nonMinifiedRelease do :app) e com a tarefa
    // collectNonMinifiedReleaseBaselineProfile do producer.
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }
    }
}

baselineProfile {
    // (plugin 1.5: o ciclo de vida da integração é o padrão)
}

// O check de ofuscação (AGP 9) exige minify no módulo de teste também, mas
// nenhum posicionamento do flag satisfez. Para GERAÇÃO de perfil o pareamento
// não importa — os métodos rastreados vêm do ART do app real.
tasks.matching { it.name.startsWith("checkTestedAppObfuscation") }
    .configureEach { enabled = false }

dependencies {
    // A classe do app chega pelo próprio AGP (self-instrumenting + targetProjectPath);
    // o implementation(project(":app")) antigo criava aresta dupla e jogava um
    // artefato "provider(?)" no grafo do KSP do :app.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.junit.ktx)
    implementation(libs.androidx.espresso.core)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.compose.ui.test.junit4)
}