package com.romeu.meuappiptv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.focusRequester

/**
 * T438 — Âncora de foco da Home na TV (pedido Rodrigo, 19/12):
 *  - DOWN no banner cai na ÂNCORA = primeiro card da primeira fileira visível;
 *  - DOWN repetido desce fileira a fileira mantendo a coluna (clamp na vizinha curta);
 *  - UP na fileira de cima volta pro banner (botão Assistir);
 *  - LEFT/RIGHT seguem o padrão do Compose dentro da LazyRow (card a card).
 *
 * Mesmo padrão da grade de resultados da busca (T436 item 4): FocusRequester
 * explícito por (linha, coluna) em vez de busca de foco geométrica — que é o que
 * trava na TVBox (box lowRam, LazyRow dentro de LazyColumn).
 *
 * Fileiras são lazy: só apontam up/down pra vizinha DEPOIS que ela compôs
 * ([registrar]/[remover]); sem vizinha composta cai na busca geométrica (null).
 */
object FocoHome {
    /** Botão "▶ Assistir" do banner (TelaHomeFeed registra). */
    var frHero: FocusRequester? by mutableStateOf(null)

    /** Âncora: primeiro card da primeira fileira composta (coluna 0). */
    var frAncora: FocusRequester? by mutableStateOf(null)
    private var ancoraLinha: Int? = null

    /** Linha (fileira) do foco agora — null quando o foco não está em card.
     *  O intercept de UP da LazyColumn (T434 E2 → menu do topo) só age com
     *  linhaFocada == null; com foco em card, o UP da matriz responde. */
    var linhaFocada: Int? by mutableStateOf(null)

    // T438 — movimento vertical entre fileiras LAZY: o node da fileira vizinha
    // pode estar descompesso (LazyColumn); aí focusProperties aponta pra node
    // morto. Estes hooks deixam o scroll-to-row + requestFocus comandar o salto.
    var listaState: androidx.compose.foundation.lazy.LazyListState? = null
    var escopo: kotlinx.coroutines.CoroutineScope? = null
    val idxDaLinha = mutableMapOf<Int, Int>()

    private val reqs = mutableMapOf<Pair<Int, Int>, FocusRequester>()
    private val compostas = mutableStateMapOf<Int, Boolean>()
    private val tamMap = mutableStateMapOf<Int, Int>()

    fun req(linha: Int, coluna: Int): FocusRequester =
        reqs.getOrPut(linha to coluna) { FocusRequester() }

    /** Chamado quando uma fileira (linha) compõe: registra tamanho e vira âncora se é a de cima. */
    fun registrar(linha: Int, tam: Int) {
        compostas[linha] = true
        tamMap[linha] = tam
        val atual = ancoraLinha
        if (atual == null || linha < atual) {
            ancoraLinha = linha
            frAncora = req(linha, 0)
        }
    }

    fun remover(linha: Int) {
        compostas.remove(linha)
        tamMap.remove(linha)
        // T447 — NÃO zera a âncora quando a linha 0 sai de cena (scroll): o
        // FocusRequester fica no mapa `reqs` e o vaiParaAncora scrolla de volta;
        // zerar fazia o DOWN do banner pular direto pra fileira de baixo.
    }

    /** Salta verticalmente (dir -1/ +1) até a fileira vizinha: foco direto se
     *  ela está composta; senão scrolla a lista até o item da fileira e foca. */
    fun pedidoVertical(linha: Int, coluna: Int, dir: Int): Boolean {
        val todas = (compostas.keys.toList() + reqs.keys.map { it.first }).distinct()
        val cand = todas.filter { if (dir > 0) it > linha else it < linha }
        val l2 = if (dir > 0) cand.minOrNull() else cand.maxOrNull()
        if (l2 == null) {
            // subida sem fileira acima = banner: o hero pode estar lazy/descompesso
            // (lista no meio) → scrolla pro item 0 e só então foca.
            if (dir < 0) {
                val st = listaState
                val sc = escopo
                if (st != null && sc != null) {
                    sc.launch {
                        runCatching { st.scrollToItem(0) }
                        delay(220)
                        runCatching { frHero?.requestFocus() }
                        // T438 — o scrollIntoView do foco alinha o botão "Assistir"
                        // na borda e corta o TOPO do banner sob a barra fixa;
                        // re-scrolla pro item 0 depois do foco.
                        delay(80)
                        runCatching { st.scrollToItem(0) }
                    }
                } else runCatching { frHero?.requestFocus() }
            }
            return true
        }
        val idx = idxDaLinha[l2] ?: return false
        val tam = tamMap[l2] ?: 1
        val c2 = coluna.coerceIn(0, maxOf(0, tam - 1))
        val alvo = reqs[l2 to c2] ?: reqs[l2 to 0]
        if (compostas[l2] == true) { runCatching { alvo?.requestFocus() }; return true }
        val st = listaState ?: return false
        val sc = escopo ?: return false
        sc.launch {
            runCatching { st.scrollToItem(idx) }
            delay(200)
            runCatching { alvo?.requestFocus() }
        }
        return true
    }

    /** A3 — DOWN no banner: foco na âncora (scrollando se a fileira está lazy). */
    fun vaiParaAncora(): Boolean {
        val l = ancoraLinha ?: (compostas.keys.minOrNull() ?: reqs.keys.map { it.first }.minOrNull()) ?: return false
        val idx = idxDaLinha[l] ?: return false
        val st = listaState ?: return false
        val sc = escopo ?: return false
        if (compostas[l] == true) { runCatching { req(l, 0).requestFocus() }; return true }
        sc.launch {
            runCatching { st.scrollToItem(idx) }
            delay(200)
            runCatching { req(l, 0).requestFocus() }
        }
        return true
    }

    /** Vizinha acima(-1)/abaixo(+1) na MESMA coluna (clamp na fileira curta).
     *  Subida: qualquer fileira já composta alguma vez (quem desce sempre
     *  tem por onde voltar — node lazy longe ainda foca se LazyColumn
     *  compõe na hora do scroll). Descida: só vizinha composta AGORA. */
    fun vizinho(linha: Int, coluna: Int, dir: Int): FocusRequester? {
        if (dir < 0) {
            val acima = reqs.keys.map { it.first }.distinct().filter { it < linha }
            val l2 = acima.maxOrNull() ?: return frHero
            val tam = tamMap[l2] ?: 1
            val c2 = coluna.coerceIn(0, maxOf(0, tam - 1))
            return reqs[l2 to c2] ?: reqs[l2 to 0]
        }
        val cand = compostas.keys.filter { it > linha }
        val l2 = cand.minOrNull() ?: return null
        val tam = tamMap[l2] ?: 1
        val c2 = coluna.coerceIn(0, maxOf(0, tam - 1))
        return reqs[l2 to c2] ?: reqs[l2 to 0]
    }
}

/** Pluga o card na matriz de foco: up/down explícitos; left/right ficam com o Compose. */
fun Modifier.focoHome(linha: Int, coluna: Int): Modifier = this
    .focusRequester(FocoHome.req(linha, coluna))
    .onFocusChanged {
        if (it.isFocused) FocoHome.linhaFocada = linha
        else if (FocoHome.linhaFocada == linha) FocoHome.linhaFocada = null
    }
    // T438 — UP/DOWN no card: salto vertical comandado (funciona mesmo com a
    // fileira vizinha descompessa pelo lazy). Preview pega ANTES do intercept
    // da LazyColumn (T434 E2).
    .onPreviewKeyEvent { ev ->
        if (ev.key == Key.DirectionUp) FocoHome.pedidoVertical(linha, coluna, -1)
        else if (ev.key == Key.DirectionDown) FocoHome.pedidoVertical(linha, coluna, +1)
        else false
    }
    .focusProperties {
        // up/down são não-nulos: só sobrescreve quando existe vizinha composta
        // (sem vizinha = busca geométrica padrão do Compose).
        FocoHome.vizinho(linha, coluna, -1)?.let { up = it }
        FocoHome.vizinho(linha, coluna, +1)?.let { down = it }
    }

/** Registra a fileira (lazy) enquanto compõe; ao sumir da tela, libera a matriz. */
@Composable
fun LinhaHome(linha: Int, tam: Int, item: Int, content: @Composable () -> Unit) {
    DisposableEffect(linha, tam, item) {
        FocoHome.registrar(linha, tam)
        FocoHome.idxDaLinha[linha] = item
        onDispose { FocoHome.remover(linha) }
    }
    content()
}