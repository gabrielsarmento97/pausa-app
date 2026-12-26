package io.github.gabrielsarmento97.pausa.dominio

/** Um instante medido por fontes que o usuário não consegue alterar. */
data class Momento(
    /** Identifica a inicialização do celular em que o momento foi medido. */
    val inicializacao: Int,
    /** Tempo desde que o celular ligou, inclusive com a tela apagada. */
    val decorridoMs: Long,
    /** Relógio de rede, quando disponível. */
    val redeMs: Long?,
) {
    companion object {
        /**
         * Tempo que com certeza passou entre [de] e [ate], nunca negativo. O período com o celular desligado só conta
         * quando o relógio de rede existe nos dois momentos.
         */
        fun intervalo(de: Momento, ate: Momento): Long {
            val passado = when {
                de.inicializacao == ate.inicializacao -> ate.decorridoMs - de.decorridoMs
                de.redeMs != null && ate.redeMs != null -> maxOf(ate.redeMs - de.redeMs, ate.decorridoMs)
                else -> ate.decorridoMs
            }
            return passado.coerceAtLeast(0)
        }
    }
}
