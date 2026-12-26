package io.github.gabrielsarmento97.pausa.dominio

/** App que o usuário já ligou ou personalizou alguma vez. Os que não têm registro são ignorados. */
data class AppLimitado(
    val pacote: String,
    val ligado: Boolean = false,
    /** Nulo quando o app segue os tempos gerais. */
    val tempos: Tempos? = null,
    /** Desligado pelo usuário durante o cooldown: só deixa de ser limitado quando ele terminar. */
    val desligarAoFim: Boolean = false,
)

data class Configuracao(
    val gerais: Tempos = Tempos.PADRAO,
    val apps: Map<String, AppLimitado> = emptyMap(),
) {
    /** Os tempos que o próximo ciclo do app vai usar. */
    fun temposDe(pacote: String) = apps[pacote]?.tempos ?: gerais
}
