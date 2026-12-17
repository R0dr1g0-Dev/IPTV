import fs from 'node:fs';
const p = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/TelasListasBusca.kt';
let s = fs.readFileSync(p, 'utf8');
const sep = s.includes('\r\n') ? '\r\n' : '\n';
s = s.split('\r\n').join('\n');

const anchor = `    LaunchedEffect(armado) { if (armado) runCatching { focoBusca.requestFocus() } }
}
`;
if (!s.includes(anchor)) { console.log('ANCHOR NAO ACHOU'); process.exit(1); }
if (s.includes('B4 (17/12)')) { console.log('ja aplicado'); process.exit(0); }

const drawer = `    LaunchedEffect(armado) { if (!ehTvB4) runCatching { focoBusca.requestFocus() } }

    // B4 (17/12) — TV: o teclado do sistema abria EM CIMA da grade (dificultava o
    // D-pad). Na TV a busca vira uma GAVETA LATERAL ESQUERDA (Popup por cima de
    // tudo): painel à esquerda, grade visível à direita, IME embaixo sem tampar nada.
    val cfgB4 = LocalConfiguration.current
    val ehTvB4 = cfgB4.smallestScreenWidthDp >= 600
    if (ehTvB4 && armado) {
        val focoDrawer = remember { FocusRequester() }
        val fecharB4: () -> Unit = {
            armado = false
            onFocusChanged(false)
            esconderTeclado()
        }
        androidx.compose.ui.popup.Popup(
            alignment = Alignment.CenterStart,
            properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        ) {
            // Scrim — clique fecha a gaveta
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { fecharB4() },
            )
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(400.dp)
                    .background(NoiteSuperficie)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Buscar", color = AmbarPrimario, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    IconButton(onClick = { fecharB4() }) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar", tint = TextoSuave)
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = textoBusca,
                    onValueChange = onTextoMudou,
                    modifier = Modifier.fillMaxWidth().focusRequester(focoDrawer),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { fecharB4() }),
                    trailingIcon = {
                        if (textoBusca.isNotEmpty()) {
                            IconButton(onClick = { onTextoMudou("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar", tint = Color.Gray)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextoPrincipal,
                        unfocusedTextColor = TextoPrincipal,
                        focusedBorderColor = AmbarPrimario,
                        unfocusedBorderColor = TemaApp.paleta.borda,
                        cursorColor = AmbarPrimario,
                        focusedContainerColor = TemaApp.paleta.input,
                        unfocusedContainerColor = TemaApp.paleta.input,
                    ),
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true,
                    placeholder = { Text("O que vamos assistir?", color = TextoSuave) },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Digite 5+ letras para filtrar — vazio mostra tudo.",
                    color = TextoSuave, fontSize = 11.sp,
                )
                Spacer(Modifier.height(16.dp))
                BotaoPillGradiente(
                    texto = "FECHAR BUSCA",
                    carregando = false,
                    onClick = { fecharB4() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        LaunchedEffect(Unit) { onFocusChanged(true); runCatching { focoDrawer.requestFocus() } }
    }
}
`;
s = s.replace(anchor, drawer);

// `ehTvB4` é usado no LaunchedEffect ANTES da declaração → mover a declaração pra cima
s = s.replace(
  `    var armado by rememberSaveable { mutableStateOf(false) }
    val focoBusca = remember { FocusRequester() }
    val viewBusca = LocalView.current`,
  `    var armado by rememberSaveable { mutableStateOf(false) }
    val focoBusca = remember { FocusRequester() }
    val viewBusca = LocalView.current
    val cfgB4 = LocalConfiguration.current
    val ehTvB4 = cfgB4.smallestScreenWidthDp >= 600 // B4 — TV = gaveta lateral`
);
s = s.replace(`    // tudo): painel à esquerda, grade visível à direita, IME embaixo sem tampar nada.
    val cfgB4 = LocalConfiguration.current
    val ehTvB4 = cfgB4.smallestScreenWidthDp >= 600
    if (ehTvB4 && armado) {`,
`    // tudo): painel à esquerda, grade visível à direita, IME embaixo sem tampar nada.
    if (ehTvB4 && armado) {`);

fs.writeFileSync(p, s.split('\n').join(sep));
console.log('OK', s.includes('GAVETA LATERAL'), s.includes('val ehTvB4 = cfgB4'));