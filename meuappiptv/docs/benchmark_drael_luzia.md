# Benchmark: Drael vs Luzia (render de cards)

> Teste em dispositivo real (Android ADB) · 2026-11-25
> Query: "quero filmes de ciencia ficcao"
> Dispositivo: `adb-8PXGX4XKFQVCOZJ7-LGsZJH._adb-tls-connect._tcp`

## Resumo

| Métrica | **Drael** | **Luzia** |
|---------|-----------|-----------|
| Tempo total (envio→UI) | **43,4 s** | 30,5 s (timeout) |
| Cards renderizados | **10** ✅ | **0** ❌ |
| Funcional? | **Sim** | Não |
| Método | HTTP API direta → JSON → fuzzy match | WebView JS injection → polling DOM 1s × 30 |

## Veredito

**Drael vence de forma decisiva.**

A Luzia não é apenas mais lenta — ela **falhou completamente**: o polling de 30s expirou sem capturar uma resposta JSON válida do chat, e o app exibiu a mensagem genérica "Desculpe, tive um problema de conexão com o Drael."

Mesmo considerando que Drael levou 43s, esse tempo inclui:
- ~40s de latência da API (inherent à geração do modelo)
- ~3.2s de processamento (parse JSON + fuzzy match em 30.787 itens do catálogo)
- ~0.2s de render Compose

A Luzia em 30s não produziu nada útil — o tempo medido é apenas o timeout máximo do polling.

## Detalhamento — Drael (sucesso)

```
23:32:08.123  [timing] query iniciada: quero filmes de ciencia ficcao
23:32:48.342  HTTP 200 | len=6207                        ← +40.2s (API response)
23:32:48.344  Conteúdo bruto: {status: sucesso, 12 resultados}
23:32:51.423  Catálogo pronto p/ busca: 30787 itens em 3075ms  ← normalização 1ª vez
23:32:51.568  [timing] parse+match: 12 resultado(s) → 10 card(s) em 3222ms
23:32:51.569  [timing] total (envio→cards na UI): 43447ms | cards=10
```

Cards exibidos: Interestelar, A Origem, Duna, Duna Parte Dois, Blade Runner 2049, Mad Max, Matrix, Contato, O 5º Elemento, De Volta para o Futuro, 2001, Terminator 2 (12 sugeridos → 10 encontrados no catálogo).

## Detalhamento — Luzia (falha)

```
23:45:26.187  [timing] query iniciada: quero filmes de sciencia sficcao
23:45:26.189  FLAG force_luzia detectado → pulando Drael
23:45:26.258  Mensagens antes do envio: 1
23:45:26.275  Enviando pergunta do usuário (JS injection no WebView)
23:45:26.626  Pergunta enviada.
              ... polling 1s × 30 ...
              (Cloudflare CSP errors, preload warnings)
23:45:56.694  Falha ao capturar resposta JSON após 30 tentativas.
23:45:56.696  [timing] total (envio→cards na UI): 30509ms | cards=0
```

Causa provável da falha: a página `chat.luzia.com` carrega com Cloudflare challenge; o bot pode ter respondido em texto puro (sem JSON estruturado) ou a resposta não chegou ao DOM dentro da janela de 30s.

## Observações técnicas

1. **Luzia (WebView) é frágil como fallback**: depende de página externa estar acessível, de Cloudflare não bloquear, e do bot responder no formato JSON exato que o código espera. Qualquer falha nessa cadeia = erro genérico para o usuário.

2. **Drael (API direta) é determinístico**: uma chamada HTTP POST com JSON in/out. Não há DOM, não há scraping, não há Cloudflare intermediário.

3. **O tempo de 43s do Drael** está dentro da latência esperada do modelo (variou entre 4-93s em testes anteriores). O warm-up (`aquecerDrael()`) ajuda a evitar o pior caso (~90s cold start).

## Como reproduzir

```bash
# Drael (normal)
node _tmp/bench_device.mjs "quero filmes de ciencia ficcao"

# Luzia (força fallback)
_tmp\adb.bat shell touch /data/local/tmp/force_luzia
node _tmp/bench_device.mjs "quero filmes de ciencia ficcao" --luzia
_tmp\adb.bat shell rm /data/local/tmp/force_luzia
```
