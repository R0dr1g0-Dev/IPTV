# GoCine — Análise de Funcionalidades para MeuAppIPTV

> Gerado: 2026-11-25 · Drael · Fonte: `gocine.app` + Play Store + reviews + comparação com app atual.
> Objetivo: identificar funcionalidades do GoCine que valem copiar/adaptar no **MeuAppIPTV**.

---

## Contexto: O que é o GoCine

| Aspecto | GoCine | MeuAppIPTV |
|---------|--------|------------|
| Plataforma | Celular + TV + Fire TV + Browser + Cast | Celular + TVBox (D-Pad) |
| Conteúdo | Filmes, séries, animes (streaming) + trailers | Canais IPTV + filmes + séries + dramas |
| Modelo | Freemium (anúncios → VIP R$15/30d) | Login email/senha (→ Firebase) |
| IA | "Assistente GoCine" (recomendações NL) | Drael (recomendações + busca) ✅ |
| Social | Comunidade (follow, avaliar, comentar) | Não tem |

---

## Funcionalidades para copiar — Priorizado por impacto/esforço

### 🥇 P1 — Alto impacto, médio esforço

#### 1. "Continuar de onde parou" (Resume Playback)
**No GoCine:** Barra horizontal no topo da Home com cards dos itens que o usuário parou no meio (com mini progress bar). Um toque → retoma exatamente de onde parou.

**No MeuAppIPTV hoje:** `engine.salvarHistorico(...)` já salva posição/duração. Não há uma seção visual dedicada.

**Como implementar:**
- Na aba Início (aba 0), abaixo do banner de canais, adicionar **row "Continuar assistindo"** (LazyRow).
- Query ao DB Room: `historico WHERE posicao > 0 AND posicao < duracao * 0.9 ORDER BY data DESC LIMIT 10`.
- Card: poster + barra de progresso proporcional (`posicao/duracao`) + título + "Restam X min".
- Clique → abre player já seeked à posição salva.
- **Esforço:** ~3h (query + composable + integração player).

---

#### 2. Perfis múltiplos (Household Profiles)
**No GoCine:** Tela inicial pede "Quem está assistindo?" → avatares (nome + foto + nível). Cada perfil tem favoritos, histórico e recomendações próprios. Modo infantil bloqueia conteúdo adulto.

**No MeuAppIPTV hoje:** Um único login. Favoritos/histórico compartilhados.

**Como implementar:**
- Ao logar, se houver >1 perfil cadastrado, mostrar seletor de perfil (avatar circular + nome).
- Room: adicionar coluna `perfil_id` em `favoritos`, `historico`, `buscas_recentes`.
- Perfil = nome + emoji/foto + idade (0–17 desbloqueia modo infantil: filtra por categoria em TMDB).
- SharedPreferences `PERFIL_ATIVO` = id do perfil corrente.
- **Esforço:** ~5h (schema migration + UI seletor + filtro em queries).

---

#### 3. Watchlist / Lista Desejos (separada de "Já vi")
**No GoCine:** Duas listas claras: "Minha lista" (quer ver) e "Assistidos" (marquei como visto). Filtro rápido por status.

**No MeuAppIPTV hoje:** Só "Favoritos" (star). Sem "Já vi" nem status.

**Como implementar:**
- Room: tabela `watchlist(id, midia_id, tipo: TO_WATCH | WATCHED, data)`.
- UI: nos detalhes de filme/série → botões "➕ Quero ver" / "✓ Vi".
- Aba ou filtro dedicado "Minha lista" na aba Séries/Filmes.
- Integração com "Continuar assistindo" (se pausou → sai da watchlist, entra em "Resumir").
- **Esforço:** ~4h (tabela + UI + 2 call sites).

---

### 🥈 P2 — Médio impacto, baixo-médio esforço

#### 4. Sugestão IA proativa ("O que você quer assistir hoje?")
**No GoCine:** Na Home, um card/banner rotativo com sugestão do dia gerada pela IA com base no perfil: "Baseado nas suas séries de sci-fi, que tal X?"

**No MeuAppIPTV hoje:** Drael responde perguntas, mas não faz sugestão proativa na Home.

**Como implementar:**
- LaunchedEffect ao abrir Home: se `!sugestiaoHojeExibida` → chama Drael com prompt "Sugira 1 filme/série baseado no histórico de [perfil]. Responda JSON {titulo, ano, motivo}".
- Mostra card horizontal no topo com pôster + "Sugestão do dia: {motivo}".
- Persiste `sugestiao_data` (uma por dia).
- Se Drael falhar → sugere random de "Tendências TMDB".
- **Esforço:** ~2h (prompt + card + lógica diária).

---

#### 5. "Explorar por gênero/mood" (Browse by Mood)
**No GoCine:** Aba "Explorar" com chips de mood: "Ação", "Romance", "Comédia", "Suspense", "Para maratonar", "Rápido (<1h)"... Clicou → grid filtrado.

**No MeuAppIPTV hoje:** Categorias IPTV (pasta de canais) + busca. Sem mood/genre browsing p/ filmes.

**Como implementar:**
- Chips horizontais (LazyRow) abaixo da busca na aba Filmes/Séries.
- Categorias fixas (10-15): Ação, Comédia, Drama, Terror, Romance, Sci-Fi, Anime, Aventura, Documentário, "Rápido", "Maratona".
- Filtro local no catálogo TMDB/IPTV (campo `genres` já vem da API).
- Para IPTV: mapear por nome do canal/categoria.
- **Esforço:** ~3h (chips + filtro + mapeamento).

---

#### 6. Notificações push de "Novo episódio" / "Lançamento"
**No GoCine:** Push quando uma série favor/watchlist recebe episódio novo. "X estreou hoje!"

**No MeuAppIPTV hoje:** Não tem notificações.

**Como implementar:**
- WorkManager periodic task (diária): checar TMDB `/trending/tv` + episódios novos das séries na watchlist.
- `NotificationCompat.Builder` com poster thumbnail + "Novo ep. disponível em [Nome]".
- Clique → abre detalhes/série.
- **Esforço:** ~4h (WorkManager + API check + notification channel).

---

#### 7. Modo "Maratona" (Binge mode)
**No GoCine:** No player, opção "Maratona: tocar todos os episódios em sequência sem parar".

**No MeuAppIPTV hoje:** Auto-play já implementado (ep N→N+1). Falta o conceito de "temporada completa" + skip recap/next preview.

**Como melhorar (delta):**
- Ao iniciar temporada, mostra "Maratonando S1 (Ep 1/X)".
- Progress bar da temporada inteira (não só do episódio).
- Opção "Pular recap/next" nos primeiros 10s (botão overlay).
- Ao terminar temporada → auto-sugere S2.
- **Esforço:** ~3h (UI temporada + pular intro + auto-next temporada).

---

### 🥉 P3 — Gamificação / Retenção (alto esforço, retorno longo prazo)

#### 8. Níveis, XP e Conquistas
**No GoCine:** Cada ação (assistir, avaliar, comentar) dá XP. Subir de nível desbloqueia títulos ("Crítico de Cadeira", "Maratonista"). +100 conquistas coleccionáveis (badges com moldura).

**No MeuAppIPTV:** Não tem.

**Como implementar (MVP):**
- Room: `stats(perfil_id, eps_vistos, filmes_vistos, dias_streak, xp_total, nivel)`.
- XP: +10 assistir ep, +20 film completo, +5 busca IA, +1 dia streak.
- Níveis: 1→100 (cada nível = XP × número do nível). Títulos: 1="Cineasta novato", 10="Crítico", 25="Maratonista", 50="Lenda do sofá".
- Conquistas: array de booleans em JSON (prefs). Ex: "Primeiro drama", "10 episódios", "Maratonou S1", "Usou a IA 10x".
- UI: na aba Perfil → header com avatar + nível + barra XP + grid de badges (locked/unlocked).
- **Esforço:** ~6h MVP (schema + cálculo + UI perfil).

---

#### 9. Missões diárias + Tickets
**No GoCine:** 3 missões/dia (ex: "Assista 1 episódio", "Faça 1 busca na IA", "Avalie algo"). Completar → tickets. Tickets trocam por dias VIP.

**No MeuAppIPTV:** Não tem.

**Como implementar (MVP):**
- Diariamente (reset à meia-noite): sortear 3 de um pool (~10 missões).
- Progresso em tempo real (barra 1/1, 2/2...).
- Reward: badge XP ou "dia VIP" (remove limite de canais, desbloqueia 4K).
- **Esforço:** ~4h (lógica diária + pool + reward).

---

#### 10. Comunidade (Follow, Avaliar, Comentar)
**No GoCine:** Feed social. Segue amigos, vê avaliações deles, comenta em filmes. Perfil público com capa + conquistas.

**No MeuAppIPTV:** Não tem. (Seria o maior investimento — requer backend social.)

**Como implementar (futuro, post-Firebase):**
- Firestore: `usuarios/{uid}/{avaliacoes, feed}`.
- Avaliação: 1-5 estrelas + texto opcional.
- Feed: "Rodrigo avaliou Matrix ⭐⭐⭐⭐⭐ — 'Melhor da década'".
- Follow → notifica push.
- **Esforço:** ~8h+ (requer Firebase Firestore + auth social).

---

## Funcionalidades GoCine que JÁ temos (paridade)

| Funcionalidade | Status MeuAppIPTV |
|----------------|-------------------|
| Busca por título | ✅ (busca local + web dinâmica DirectDrama) |
| Assistente IA (NL) | ✅ Drael (mais rápido que Luzia) |
| Auto-play próximo episódio | ✅ (STATE_ENDED → play N+1) |
| Skeleton loading | ✅ (grade + episódios) |
| Favoritos | ✅ (star toggle) |
| Histórico | ✅ (salva posição) |
| Multi-plataforma (TV + celular) | ✅ (D-Pad + toque) |
| Trailers | ✅ (YouTubePlayer) |
| Chromecast | ✅ (API pronta) |
| EPG (programação TV) | ✅ (XMLTV) |
| DRM-free HLS playback | ✅ (ExoPlayer) |

---

## Roadma sugerido (ordem de implementação)

```
Sprint 1 (1 dia):
  ├── Continuar de onde parou         (~3h) ← maior UX win
  └── Watchlist "Quero ver" / "Vi"    (~4h)

Sprint 2 (1 dia):
  ├── Sugestão IA proativa na Home    (~2h)
  ├── Browse by Mood/Genre chips      (~3h)
  └── Maratona: progress bar temp.    (~3h)

Sprint 3 (1-2 dias):
  ├── Perfis múltiplos + modo infantil (~5h) ← migration schema
  └── Notificações "novo episódio"    (~4h)

Sprint 4 (2 dias, pós-Firebase):
  ├── Níveis + XP + Conquistas        (~6h)
  ├── Missões diárias                 (~4h)
  └── (Opcional) Comunidade           (~8h+)
```

---

## Decisões pendentes (Rodrigo define)

- [ ] **Perfis:** fazer agora (P1) ou esperar Firebase? (Sem backend, perfis são locais só — ok?)
- [ ] **Gamificação:** vale o investimento antes do Firebase? (XP/conquistas funcionam 100% offline.)
- [ ] **Notificações:** push local (WorkManager) ou push remoto (FCM)? Local basta p/ "novo ep."?
- [ ] **Modo infantil:** bloquear por classificação TMDB (16+, 18+)? Qual a idade limite?
- [ ] **Comunidade:** entrar no roadmap? (Requer backend.)

---

## Referências / Screenshots

- Site oficial: https://gocine.app
- Play Store (gocine.app): `com.gocine.moviesandtvshowandroid`
- Play Store (IPTV player "gocine"): `com.gocine.ibo` (Gcpapps) — player simples
- MOD/v8 (M&E): `com.gocineappguiadefilmeseseries`
- Benchmark IA nosso: `docs/benchmark_drael_luzia.md` (Drael vence Luzia 43s vs timeout)
