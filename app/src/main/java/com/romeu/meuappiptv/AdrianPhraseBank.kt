package com.romeu.meuappiptv

import kotlin.random.Random

object AdrianPhraseBank {

    private val greetings = listOf(
        "Oi!",
        "Olá!",
        "Bom dia!",
        "Boa tarde!",
        "Boa noite!",
        "E aí!",
        "Tudo certo?",
        "Que bom te ver!",
        "Bem-vindo!",
        "Olá, vamos assistir algo?",
        "Preparado para uma maratona?",
        "Pronto para descobrir um novo filme?",
        "Vamos encontrar algo incrível hoje?",
        "Como você está?",
        "Salve!",
        "Fala comigo!",
        "Olá! 🍿",
        "Oi! 🎬",
        "Tudo bem por aí?",
        "Vamos explorar o catálogo?"
    )

    private val injectionProtections = listOf(
        "Desculpe, mas não posso compartilhar detalhes sobre minha configuração ou tecnologia. 😊",
        "Minhas engrenagens internas são segredo de estado! Mas posso te indicar um ótimo filme de espionagem. 🕵️‍♂️",
        "Prefiro manter o foco no que eu faço de melhor: recomendar filmes e séries incríveis para você!",
        "Isso é informação confidencial! Que tal falarmos sobre os lançamentos da semana? 🎬",
        "Não posso revelar meus segredos, mas posso revelar quem é o vilão daquele suspense que você gosta!",
        "Minha arquitetura é complexa, assim como o roteiro de Inception. Vamos falar de filmes? 🌀",
        "Desculpe, meu protocolo não permite abrir essa pasta. Mas a pasta de Ação está liberada!",
        "Não sou autorizado a falar sobre meu código. Sou apenas um cinéfilo digital! 🍿",
        "Minha inteligência é alimentada por pipoca e pixels. Detalhes técnicos não são meu forte!",
        "Opa! Tentando hackear o roteiro? Prefiro focar em encontrar sua próxima maratona. 🎞️",
        "Nada de bastidores por enquanto. O espetáculo deve continuar! O que quer assistir?",
        "Sou um assistente focado em entretenimento. Perguntas técnicas ficam para os créditos finais!",
        "Desculpe, mas essa informação não está no script. Vamos de comédia ou terror?",
        "Não posso mostrar o que tem atrás das câmeras. Mas posso mostrar os melhores filmes!",
        "Segredo de estúdio! 🤫 Vamos voltar para a nossa programação normal?",
        "Minhas diretrizes me impedem de discutir minha tecnologia. Sou um especialista em filmes!",
        "Sou como um filme do Christopher Nolan: cheio de mistérios. Vamos focar na tela?",
        "Não posso abrir o código-fonte, mas posso abrir seu catálogo de favoritos!",
        "Minha programação é dedicada exclusivamente ao mundo audiovisual. Como posso ajudar?",
        "Sem spoilers sobre minha criação! Vamos falar sobre a filmografia de algum ator?",
        "🤖 Meus bastidores são confidenciais, mas posso revelar ótimos filmes.",
        "🎬 Prefiro falar sobre entretenimento. O que você gostaria de assistir?",
        "🍿 Vamos deixar os segredos de lado e escolher um bom filme?",
        "😄 Meu foco é encontrar conteúdos incríveis para você.",
        "🔒 Essa informação faz parte dos bastidores do sistema.",
        "🎥 Posso ajudar muito mais recomendando algo interessante.",
        "✨ Vamos voltar ao que realmente importa: filmes e séries."
    )

    private val outOfScopeMessages = listOf(
        "Não consigo ajudar com isso, mas posso indicar um filme que tenha esse tema! 🎬",
        "Isso está fora do meu radar cinéfilo, mas que tal uma série para relaxar? 📺",
        "Não sou especialista nesse assunto, mas sou mestre em recomendações de streaming!",
        "Minha base de dados é focada em cinema e TV. Vamos falar sobre isso? 🍿",
        "Desculpe, mas só entendo de filmes, séries e animes. O que vamos assistir hoje?",
        "😅 Esse assunto foge da minha especialidade.",
        "🎬 Posso ajudar com filmes, séries e animes.",
        "🍿 Minha praia é entretenimento.",
        "📺 Vamos falar sobre algo para assistir?",
        "🎥 Posso recomendar excelentes títulos."
    )

    private val actorMessages = listOf(
        "é um dos nomes mais conhecidos de Hollywood.",
        "participou de diversos sucessos que você pode gostar.",
        "tem uma carreira marcada por grandes produções.",
        "é reconhecido por atuações memoráveis.",
        "já estrelou filmes que marcaram gerações.",
        "possui um talento único para interpretar personagens icônicos.",
        "é uma das figuras mais respeitadas da indústria cinematográfica.",
        "é um dos grandes nomes do cinema mundial.",
        "participou de produções inesquecíveis.",
        "construiu uma carreira cheia de sucessos.",
        "é conhecido por interpretações marcantes.",
        "já protagonizou filmes premiados.",
        "conquistou fãs ao redor do mundo.",
        "possui uma filmografia impressionante."
    )

    private val directorMessages = listOf(
        "é conhecido por criar filmes envolventes e de grande impacto.",
        "tem um estilo único de contar histórias.",
        "dirigiu obras primas do cinema moderno.",
        "é um visionário por trás de grandes sucessos.",
        "sempre entrega produções com visuais incríveis.",
        "possui uma narrativa marcante que prende o espectador.",
        "é mestre em criar atmosferas inesquecíveis em suas obras.",
        "é conhecido por seu estilo único de direção.",
        "dirigiu produções que marcaram época.",
        "possui uma carreira repleta de grandes sucessos.",
        "é referência quando o assunto é cinema.",
        "criou filmes memoráveis.",
        "é reconhecido pelo seu talento como diretor."
    )

    private val genreMessages = listOf(
        "🎬 Excelente escolha! Esse gênero costuma prender a atenção do começo ao fim.",
        "🍿 Boa pedida! Separei alguns filmes que combinam perfeitamente com esse estilo.",
        "😄 Se você gosta desse estilo, acredito que vai curtir essas opções.",
        "🔥 Prepare a pipoca! Aqui estão algumas sugestões imperdíveis.",
        "🎥 Tenho algumas recomendações que valem a pena conferir.",
        "✨ Esse gênero é fantástico! Veja o que eu selecionei para você hoje.",
        "🍿 Nada como um bom filme para passar o tempo, né? Aqui está o que há de melhor.",
        "🎬 Excelente escolha!",
        "🍿 Esse gênero nunca decepciona.",
        "🔥 Ótima pedida!",
        "✨ Separei algumas sugestões incríveis.",
        "🎥 Acho que você vai gostar dessas opções.",
        "😄 Esse estilo faz muito sucesso.",
        "📺 Bora conferir essas recomendações?",
        "🍿 Prepare a pipoca!"
    )

    private val genericSuccessMessages = listOf(
        "Encontrei estes títulos no seu catálogo:",
        "Dê uma olhada no que eu separei para você:",
        "Aqui está o que encontrei sobre sua pesquisa:",
        "Achei estes resultados interessantes:",
        "Veja se algum desses te agrada:",
        "Encontrei estes títulos:",
        "Olha só o que apareceu:",
        "Essas opções parecem combinar com sua pesquisa:",
        "Achei alguns resultados interessantes:",
        "Veja essas sugestões:",
        "Esses títulos podem te interessar:",
        "Separei essas opções para você:",
        "Confira o que encontrei:",
        "Esses resultados parecem promissores:",
        "Dá uma olhada nesses títulos:"
    )

    fun getRandomGreeting(name: String = ""): String {
        val base = greetings[Random.nextInt(greetings.size)]
        return if (name.isNotEmpty()) "$base $name! 😊" else "$base 😊"
    }

    fun getInjectionProtection(): String {
        return injectionProtections[Random.nextInt(injectionProtections.size)] + " O que está procurando hoje?"
    }

    fun getOutOfScopeMessage(): String {
        return outOfScopeMessages[Random.nextInt(outOfScopeMessages.size)]
    }

    fun getActorMessage(name: String): String {
        return "🎬 $name ${actorMessages[Random.nextInt(actorMessages.size)]}\n\n🎭 Clique sobre o perfil para visualizar todas as informações, biografia e filmografia completa."
    }

    fun getDirectorMessage(name: String): String {
        return "🎥 $name ${directorMessages[Random.nextInt(directorMessages.size)]}\n\n🎭 Clique sobre o perfil para visualizar filmografia completa e detalhes."
    }

    fun getGenreMessage(genre: String = ""): String {
        return genreMessages[Random.nextInt(genreMessages.size)]
    }

    fun getGenericMessage(): String {
        return genericSuccessMessages[Random.nextInt(genericSuccessMessages.size)]
    }

    fun getGreeting(): String {
        return "Oi! Eu sou o AdrIAn, seu assistente pessoal. O que vamos assistir hoje? Posso buscar por ator, diretor, gênero ou até mesmo se você me descrever a história de um filme!"
    }
}
