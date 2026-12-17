package com.romeu.meuappiptv.benchmark

import androidx.benchmark.macro.StartupTimingMetric
import android.content.Intent
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P0.2 (plano youcine) — caminhos quentes que o Baseline Profile precisa pré-compilar:
 * boot do processo → composição da Home (rails/hero) → scroll das listas.
 *
 * Reescrito para o benchmark 1.5.0 (AGP 9):
 *  - `BenchmarkRule` (androidx.benchmark.junit4) não existe mais no 1.5.0 →
 *    [MacrobenchmarkRule] (mesmo artifact macro-junit4);
 *  - sem composeRule: o módulo é self-instrumenting; medimos via Intent+UiDevice,
 *    que funciona igual dentro do próprio APK instrumentado;
 *  - regras de coleta vêm de `testInstrumentationRunnerArguments`
 *    (enabledRules=BaselineProfile) posto no build.gradle do módulo.
 */
@RunWith(AndroidJUnit4::class)
class BootHomeScrollBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private val pkg = "com.romeu.meuappiptv"

    @Test
    fun boot_home_scroll() = benchmarkRule.measureRepeated(
        packageName = pkg,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        setupBlock = { pressHome() },
        measureBlock = {
            // Sem import de :app (o módulo é self-instrumenting e o target casa por
            // atributos; importar a classe criava aresta dupla no grafo do KSP).
            UiDevice.getInstance(getInstrumentation()).executeShellCommand("am start -n $pkg/.MainActivity")
            // deixa a home compor (hero TMDB, rails) antes de Exercitar o scroll
            Thread.sleep(2_500)
            val ui = UiDevice.getInstance(getInstrumentation())
            repeat(8) {
                ui.swipe(ui.displayWidth / 2, ui.displayHeight * 3 / 4,
                    ui.displayWidth / 2, ui.displayHeight / 4, 150)
                Thread.sleep(120)
            }
        }
    )
}