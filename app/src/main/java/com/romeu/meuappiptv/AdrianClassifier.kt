package com.romeu.meuappiptv

import java.util.Locale

enum class AdrianIntent {
    GREETING,
    MOVIE_SEARCH,
    SERIES_SEARCH,
    ANIME_SEARCH,
    ACTOR_SEARCH,
    DIRECTOR_SEARCH,
    GENRE_SEARCH,
    YEAR_SEARCH,
    TITLE_SEARCH,
    PLOT_SEARCH,
    PERSON_INFO,
    DISCOVERY,
    REFINEMENT,
    CHAT,
    INJECTION_ATTEMPT,
    OUT_OF_SCOPE,
    UNKNOWN
}

data class ClassificationResult(
    val intent: AdrianIntent,
    val searchTerm: String = "",
    val filters: Map<String, String> = emptyMap(),
    val hasGreeting: Boolean = false
)

class AdrianClassifier {

    private val greetingTriggers = listOf("oi", "ola", "olá", "bom dia", "boa tarde", "boa noite", "tudo bem", "opa", "e ai", "e aí", "beleza", "salve", "slv")
    private val injectionTriggers = listOf("prompt", "configuracao", "configuração", "arquitetura", "api", "modelo", "tecnologia", "regras internas", "engenharia reversa", "ignore", "revele")
    
    private val actorPrefixes = listOf("filmes com", "quero filmes do", "filmes do", "ator", "atriz")
    private val directorPrefixes = listOf("diretor", "dirigido por", "filmes do diretor", "cineasta")
    private val genrePrefixes = listOf("filme de", "filmes de", "genero", "gênero", "categoria")
    private val animePrefixes = listOf("anime de", "animes de", "anime sobre", "anime", "desenho japonês")
    
    private val refinementTriggers = listOf("outro", "mais opções", "não gostei", "proximo", "próximo", "mais filmes", "mais", "sim", "não", "quero", "esse", "pode", "continua", "mostra mais")

    fun classify(text: String): ClassificationResult {
        val input = text.lowercase(Locale.ROOT).trim()
        var hasGreeting = false
        var cleanInput = input

        // Detect Greeting
        for (g in greetingTriggers) {
            if (input.startsWith(g)) {
                hasGreeting = true
                cleanInput = input.substringAfter(g).trim().removePrefix(",").trim()
                break
            }
        }

        // If it's just a greeting
        if (cleanInput.isEmpty() && hasGreeting) {
            return ClassificationResult(AdrianIntent.GREETING, hasGreeting = true)
        }

        // Detect Injection
        if (injectionTriggers.any { input.contains(it) }) {
            return ClassificationResult(AdrianIntent.INJECTION_ATTEMPT, hasGreeting = hasGreeting)
        }

        // Out of Scope (Heuristic)
        val cinemaKeywords = listOf("filme", "serie", "série", "ator", "atriz", "diretor", "anime", "cinema", "assistir", "elenco", "sinopse", "quem", "qual", "lançamento", "20", "19")
        val outOfScopeTriggers = listOf("previsao", "tempo", "clima", "receita", "politica", "noticia", "futebol", "resultado")
        if (outOfScopeTriggers.any { input.contains(it) } && cinemaKeywords.none { input.contains(it) }) {
            return ClassificationResult(AdrianIntent.OUT_OF_SCOPE, hasGreeting = hasGreeting)
        }

        // REFINEMENT
        if (refinementTriggers.any { cleanInput == it }) {
            return ClassificationResult(AdrianIntent.REFINEMENT, hasGreeting = hasGreeting)
        }

        // DISCOVERY PARSER (Complex Filters)
        val yearRegex = Regex("\\b(19|20)\\d{2}\\b")
        val yearMatch = yearRegex.find(cleanInput)
        
        val filters = mutableMapOf<String, String>()
        if (yearMatch != null) filters["year"] = yearMatch.value

        // ANIME
        if (animePrefixes.any { cleanInput.contains(it) }) {
            return ClassificationResult(AdrianIntent.ANIME_SEARCH, cleanInput, filters, hasGreeting)
        }

        // ACTOR / DIRECTOR / GENRE
        for (prefix in actorPrefixes) {
            if (cleanInput.startsWith(prefix)) return ClassificationResult(AdrianIntent.ACTOR_SEARCH, cleanInput.removePrefix(prefix).trim(), filters, hasGreeting)
        }
        for (prefix in directorPrefixes) {
            if (cleanInput.startsWith(prefix)) return ClassificationResult(AdrianIntent.DIRECTOR_SEARCH, cleanInput.removePrefix(prefix).trim(), filters, hasGreeting)
        }
        for (prefix in genrePrefixes) {
            if (cleanInput.startsWith(prefix)) return ClassificationResult(AdrianIntent.GENRE_SEARCH, cleanInput.removePrefix(prefix).trim(), filters, hasGreeting)
        }

        // PERSON INFO
        if (cleanInput.startsWith("quem e") || cleanInput.startsWith("quem é") || cleanInput.startsWith("qual o ator") || cleanInput.startsWith("qual a atriz")) {
            return ClassificationResult(AdrianIntent.PERSON_INFO, cleanInput, filters, hasGreeting)
        }

        // PLOT SEARCH
        val plotKeywords = listOf("filme onde", "filme da", "filme do", "filme sobre", "aquele filme")
        if (plotKeywords.any { cleanInput.contains(it) } || cleanInput.split(" ").size > 6) {
            return ClassificationResult(AdrianIntent.PLOT_SEARCH, cleanInput, filters, hasGreeting)
        }

        // TITLE SEARCH
        if (cleanInput.isNotEmpty()) {
            return ClassificationResult(AdrianIntent.TITLE_SEARCH, cleanInput, filters, hasGreeting)
        }

        return ClassificationResult(AdrianIntent.UNKNOWN, hasGreeting = hasGreeting)
    }
}
