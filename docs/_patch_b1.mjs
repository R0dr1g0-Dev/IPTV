import fs from 'node:fs';
const base = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/';

// ── 1) novo helper data/PlanoVigente.kt ──
fs.writeFileSync(base + 'data/PlanoVigente.kt', `package com.romeu.meuappiptv.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * B1 (plano 17/12) — portão de vencimento do plano.
 * "Quando vencido, não deve permitir entrar no app."
 *
 * Formato do campo: "dd/MM/yyyy" (mesma string que o Firestore \`usuarios.expiracao\`
 * e a prefs "EXPIRACAO" já guardam). Vazio/ininterpretável = VIGENTE (evita
 * travar quem não tem o campo preenchido).
 */
object PlanoVigente {
    fun ehVigente(expiracao: String?): Boolean {
        if (expiracao.isNullOrBlank()) return true
        return runCatching {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val dataExp = sdf.parse(expiracao.trim()) ?: return true
            val hoje = Calendar.getInstance()
            val exp = Calendar.getInstance().apply { time = dataExp }
            // compara só o dia (zera horas)
            for (c in listOf(hoje, exp)) {
                c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
                c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
            }
            !exp.before(hoje) // vence HOJE = ainda vigente; dia anterior = vencido
        }.getOrDefault(true)
    }
}
`);

// ── 2) TelaLoginSplash.kt — gate no login + composable TelaVencido ──
let t = fs.readFileSync(base + 'TelaLoginSplash.kt', 'utf8');
const gate = `                if (iptvUser.isEmpty() || iptvPass.isEmpty()) {`;
if (!t.includes('PlanoVigente.ehVigente(expiracao)')) {
  t = t.replace(gate, `                // B1 (17/12) — plano vencido NÃO entra no app (renova no admin)
                if (!com.romeu.meuappiptv.data.PlanoVigente.ehVigente(expiracao)) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        errorMessage = "Plano vencido em \\$expiracao — renove com o admin para entrar."
                    }
                    return@launch
                }

` + gate);
}
if (!t.includes('fun TelaVencido')) {
  t += `
// ─────────────────────────────────────────────────────────────
// B1 (plano 17/12) — "quando vencido, não deve permitir entrar":
// tela-state "vencido" do MainActivity cai aqui em vez de splash/home.
// ─────────────────────────────────────────────────────────────
@Composable
fun TelaVencido(
    dataExpiracao: String,
    nomeReal: String,
    onTentarDeNovo: () -> Unit,
    onTrocarConta: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        FundoGradienteNoite(Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(AmbarPrimario.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.LockClock,
                    contentDescription = null,
                    tint = AmbarPrimario,
                    modifier = Modifier.size(40.dp),
                )
            }
            Spacer(Modifier.height(22.dp))
            Text("Plano vencido", color = AmbarPrimario, fontSize = 26.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            if (nomeReal.isNotBlank()) {
                Text(nomeReal, color = Color.White, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
            }
            Text(
                if (dataExpiracao.isNotBlank()) "O acesso desta conta venceu em $dataExpiracao." else "O acesso desta conta venceu.",
                color = TextoSuave, fontSize = 13.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text("Peça a renovação ao admin e tente de novo.", color = TextoSuave, fontSize = 13.sp)
            Spacer(Modifier.height(30.dp))
            BotaoPillGradiente(
                texto = "TENTAR DE NOVO",
                carregando = false,
                onClick = onTentarDeNovo,
                modifier = Modifier
                    .width(300.dp)
                    .efeitoFocoUniversal(onClick = onTentarDeNovo),
            )
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = onTrocarConta) {
                Text("Entrar com outra conta", color = AmbarClaro, fontSize = 13.sp)
            }
        }
    }
}
`;
}
fs.writeFileSync(base + 'TelaLoginSplash.kt', t);

// ── 3) MainActivity.kt — estado "vencido" ──
let m = fs.readFileSync(base + 'MainActivity.kt', 'utf8');
const initOld = `var telaEstado by remember { mutableStateOf(if (userLogado.isEmpty() || passLogada.isEmpty()) "login" else "splash") }`;
const initNew = `var telaEstado by remember { mutableStateOf(if (userLogado.isEmpty() || passLogada.isEmpty()) "login" else if (com.romeu.meuappiptv.data.PlanoVigente.ehVigente(prefs.getString("EXPIRACAO", "") ?: "")) "splash" else "vencido") }`;
if (m.includes(initOld)) m = m.replace(initOld, initNew);
else console.log('WARN: init telaEstado não achou o texto');

const loginOld = `                mostrarQuestionario = !perfilCompleto
                telaEstado = "splash"`;
const loginNew = `                mostrarQuestionario = !perfilCompleto
                // B1 — login de conta vencida cai na tela "vencido" (rede de segurança)
                telaEstado = if (com.romeu.meuappiptv.data.PlanoVigente.ehVigente(exp)) "splash" else "vencido"`;
if (m.includes(loginOld)) m = m.replace(loginOld, loginNew);
else console.log('WARN: handler de login não achou o texto');

const whenOld = `            "splash" -> TelaSplash(ehTelevisao = ehTelevisao, onVideoEnded = { videoTerminou = true })`;
const whenNew = `            "vencido" -> TelaVencido(
                dataExpiracao = dataExpiracao,
                nomeReal = nomeReal,
                onTentarDeNovo = {
                    if (com.romeu.meuappiptv.data.PlanoVigente.ehVigente(dataExpiracao)) {
                        telaEstado = "splash"
                    } else {
                        android.widget.Toast.makeText(context, "Ainda vencido — renove com o admin.", android.widget.Toast.LENGTH_LONG).show()
                    }
                },
                onTrocarConta = { telaEstado = "login" },
            )
            "splash" -> TelaSplash(ehTelevisao = ehTelevisao, onVideoEnded = { videoTerminou = true })`;
if (m.includes(whenOld)) m = m.replace(whenOld, whenNew);
else console.log('WARN: branch "splash" não achou o texto');

fs.writeFileSync(base + 'MainActivity.kt', m);
console.log('OK', m.includes('"vencido" -> TelaVencido'), m.includes('ehVigente(prefs.getString'), m.includes('rede de segurança'));