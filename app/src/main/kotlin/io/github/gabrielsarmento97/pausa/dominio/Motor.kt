package io.github.gabrielsarmento97.pausa.dominio

data class Estado(
    val configuracao: Configuracao = Configuracao(),
    val ciclos: Map<String, Ciclo> = emptyMap(),
    val visiveis: Set<String> = emptySet(),
    /** Tela ligada e desbloqueada. */
    val telaAtiva: Boolean = false,
) {
    /** Com a tela apagada ou bloqueada não há uso, mesmo que o app continue aberto. */
    val emTela get() = if (telaAtiva) visiveis else emptySet()

    fun limitado(pacote: String) = configuracao.apps[pacote]?.ligado == true
}

sealed interface Evento {
    data class Visiveis(val pacotes: Set<String>) : Evento
    data class Tela(val ativa: Boolean) : Evento
    data class Alternar(val pacote: String, val ligado: Boolean) : Evento
    data class DefinirGerais(val tempos: Tempos) : Evento

    /** [tempos] nulo faz o app voltar a seguir os gerais. */
    data class DefinirProprios(val pacote: String, val tempos: Tempos?) : Evento
    data class VoltarAoApp(val pacote: String) : Evento
    data class Desinstalado(val pacote: String) : Evento

    /** Passou o tempo pedido em [Resultado.prazoMs]. */
    data object Prazo : Evento

    /** O serviço vai parar; o estado será gravado pela última vez. */
    data object Desligando : Evento
}

sealed interface Popup {
    val pacote: String

    data class Cooldown(override val pacote: String, val restanteMs: Long) : Popup
    data class Liberado(override val pacote: String) : Popup
}

data class Resultado(
    val estado: Estado,
    val popup: Popup?,
    /** Em quanto tempo o motor precisa ser chamado de novo se nada acontecer antes. */
    val prazoMs: Long?,
)

/** Regras do ciclo (data-model.md). Não guarda nada: recebe o estado e o momento e devolve o novo estado. */
object Motor {

    /** De quanto em quanto tempo o uso é gravado; é também o máximo que se perde numa queda. */
    const val INTERVALO_GRAVACAO_MS = 10_000L

    fun processar(estado: Estado, evento: Evento, agora: Momento): Resultado {
        // O tempo até agora pertence à situação anterior ao evento.
        val atualizado = avancar(estado, agora)
        var novo = ajustarAoQueEstaNaTela(aplicar(atualizado, evento), agora)
        if (evento == Evento.Desligando || evento == Evento.Tela(ativa = false)) novo = consolidar(novo, agora)
        return Resultado(novo, popup(novo, agora), prazo(novo, agora))
    }

    /** Estado inicial a partir do que estava gravado. O tempo sem monitoramento conta como ausência, não como uso. */
    fun recuperar(configuracao: Configuracao, ciclos: Map<String, Ciclo>, agora: Momento): Estado {
        val pausados = ciclos.mapValues { (_, ciclo) ->
            if (ciclo is Ciclo.EmUso) Ciclo.Pausado(ciclo.tempos, ciclo.usadoMs, 0, ciclo.desde) else ciclo
        }
        return avancar(Estado(configuracao, pausados), agora)
    }

    /**
     * O que mostrar de um app em [agora], pelas mesmas regras do bloqueio. Nula se ele não estiver limitado. Só consulta:
     * o avanço do ciclo é descartado, porque o estado recebido pode estar defasado, mas só um evento o muda.
     */
    fun situacao(estado: Estado, pacote: String, agora: Momento): Situacao? =
        situacaoAtual(avancar(estado, agora), pacote, agora)

    /** Quanto esperar até mudar o texto de algum dos [pacotes], de 1 a 1000 ms. Nulo se nenhum tempo corre. */
    fun proximaMudancaMs(estado: Estado, pacotes: Collection<String>, agora: Momento): Long? {
        val atual = avancar(estado, agora)
        return pacotes.mapNotNull { situacaoAtual(atual, it, agora)?.correndoMs }.minOfOrNull(::ateMudarSegundo)
    }

    /**
     * O app em cooldown com menos tempo até a liberação; em empate, o primeiro dos [pacotes]. Compara milissegundos:
     * pelos segundos mostrados, dois apps quase empatados se alternariam.
     */
    fun proximaLiberacao(estado: Estado, pacotes: Collection<String>, agora: Momento): Destaque? {
        val atual = avancar(estado, agora)
        return pacotes
            .mapNotNull { pacote ->
                (situacaoAtual(atual, pacote, agora) as? Situacao.EmCooldown)
                    ?.let { Destaque(pacote, it.liberaEmMs, it.totalMs) }
            }
            .minByOrNull { it.restanteMs }
    }

    /** [atual] já precisa estar avançado até [agora]. */
    private fun situacaoAtual(atual: Estado, pacote: String, agora: Momento): Situacao? {
        if (!atual.limitado(pacote)) return null
        return when (val ciclo = atual.ciclos[pacote]) {
            null, is Ciclo.Liberado -> Situacao.SemUso(atual.configuracao.temposDe(pacote).limiteMs)
            is Ciclo.EmUso -> Situacao.EmUso(
                restanteMs = ciclo.tempos.limiteMs - ciclo.usadoEm(agora),
                limiteMs = ciclo.tempos.limiteMs,
            )
            is Ciclo.Pausado -> Situacao.Pausado(
                restanteMs = ciclo.tempos.limiteMs - ciclo.usadoMs,
                zeraEmMs = ciclo.tempos.cooldownMs - ciclo.ausenteEm(agora),
                limiteMs = ciclo.tempos.limiteMs,
            )
            is Ciclo.EmCooldown -> Situacao.EmCooldown(ciclo.restanteEm(agora), totalMs = ciclo.tempos.cooldownMs)
        }
    }

    private fun avancar(estado: Estado, agora: Momento): Estado {
        val ciclos = estado.ciclos.transformar { pacote, ciclo ->
            when (ciclo) {
                is Ciclo.EmUso -> when {
                    ciclo.usadoEm(agora) >= ciclo.tempos.limiteMs ->
                        Ciclo.EmCooldown(ciclo.tempos, ciclo.tempos.cooldownMs, agora)
                    Momento.intervalo(ciclo.desde, agora) >= INTERVALO_GRAVACAO_MS ->
                        ciclo.copy(usadoMs = ciclo.usadoEm(agora), desde = agora)
                    else -> ciclo
                }
                is Ciclo.Pausado -> ciclo.takeIf { it.ausenteEm(agora) < it.tempos.cooldownMs }
                is Ciclo.EmCooldown -> when {
                    ciclo.restanteEm(agora) > 0 -> ciclo
                    pacote in estado.emTela -> Ciclo.Liberado(ciclo.tempos)
                    else -> null
                }
                is Ciclo.Liberado -> ciclo
            }
        }
        val apps = estado.configuracao.apps.mapValues { (pacote, app) ->
            if (app.desligarAoFim && ciclos[pacote] !is Ciclo.EmCooldown) {
                app.copy(ligado = false, desligarAoFim = false)
            } else {
                app
            }
        }
        return estado.copy(configuracao = estado.configuracao.copy(apps = apps), ciclos = ciclos)
    }

    private fun aplicar(estado: Estado, evento: Evento): Estado = when (evento) {
        is Evento.Visiveis -> estado.copy(visiveis = evento.pacotes)
        is Evento.Tela -> estado.copy(telaAtiva = evento.ativa)
        is Evento.Alternar -> alternar(estado, evento.pacote, evento.ligado)
        // Os ciclos em andamento guardam os tempos com que começaram, então as mudanças só valem para os próximos.
        is Evento.DefinirGerais -> estado.copy(configuracao = estado.configuracao.copy(gerais = evento.tempos))
        is Evento.DefinirProprios -> definirProprios(estado, evento.pacote, evento.tempos)
        is Evento.VoltarAoApp ->
            if (estado.ciclos[evento.pacote] is Ciclo.Liberado) {
                estado.copy(ciclos = estado.ciclos - evento.pacote)
            } else {
                estado
            }
        is Evento.Desinstalado -> estado.copy(
            configuracao = estado.configuracao.copy(apps = estado.configuracao.apps - evento.pacote),
            ciclos = estado.ciclos - evento.pacote,
        )
        Evento.Prazo, Evento.Desligando -> estado
    }

    private fun alternar(estado: Estado, pacote: String, ligado: Boolean): Estado {
        val app = estado.configuracao.apps[pacote] ?: AppLimitado(pacote)
        val novo = when {
            ligado -> app.copy(ligado = true, desligarAoFim = false)
            app.ligado && estado.ciclos[pacote] is Ciclo.EmCooldown -> app.copy(desligarAoFim = true)
            else -> app.copy(ligado = false, desligarAoFim = false)
        }
        return estado.comApp(novo)
    }

    private fun definirProprios(estado: Estado, pacote: String, tempos: Tempos?): Estado {
        val app = estado.configuracao.apps[pacote]
        if (app == null && tempos == null) return estado
        return estado.comApp((app ?: AppLimitado(pacote)).copy(tempos = tempos))
    }

    private fun Estado.comApp(app: AppLimitado) =
        copy(configuracao = configuracao.copy(apps = configuracao.apps + (app.pacote to app)))

    private fun ajustarAoQueEstaNaTela(estado: Estado, agora: Momento): Estado {
        val emUso = estado.emTela.filter(estado::limitado)
        val existentes = estado.ciclos.transformar { pacote, ciclo ->
            when {
                ciclo is Ciclo.EmUso && pacote !in emUso ->
                    Ciclo.Pausado(ciclo.tempos, ciclo.usadoEm(agora), 0, agora)
                ciclo is Ciclo.Pausado && pacote in emUso -> Ciclo.EmUso(ciclo.tempos, ciclo.usadoMs, agora)
                ciclo is Ciclo.Liberado && pacote !in estado.emTela -> null
                else -> ciclo
            }
        }
        val iniciados = emUso.filter { it !in existentes }.associateWith { pacote ->
            Ciclo.EmUso(estado.configuracao.temposDe(pacote), 0, agora)
        }
        return estado.copy(ciclos = existentes + iniciados)
    }

    /** Traz as referências dos ciclos para agora, para que um reinício em seguida perca o mínimo. */
    private fun consolidar(estado: Estado, agora: Momento): Estado = estado.copy(
        ciclos = estado.ciclos.transformar { _, ciclo ->
            when (ciclo) {
                is Ciclo.EmUso -> ciclo.copy(usadoMs = ciclo.usadoEm(agora), desde = agora)
                is Ciclo.Pausado ->
                    if (podeTrocar(ciclo.desde, agora)) {
                        ciclo.copy(ausenteMs = ciclo.ausenteEm(agora), desde = agora)
                    } else {
                        ciclo
                    }
                is Ciclo.EmCooldown ->
                    if (podeTrocar(ciclo.desde, agora)) {
                        ciclo.copy(restanteMs = ciclo.restanteEm(agora), desde = agora)
                    } else {
                        ciclo
                    }
                is Ciclo.Liberado -> ciclo
            }
        },
    )

    /** Uma referência com relógio de rede é mantida até haver outra igual: só ela confirma um período desligado. */
    private fun podeTrocar(desde: Momento, agora: Momento) = agora.redeMs != null || desde.redeMs == null

    private fun popup(estado: Estado, agora: Momento): Popup? {
        val naTela = estado.ciclos.filterKeys { it in estado.emTela }
        return naTela
            .mapNotNull { (pacote, ciclo) ->
                (ciclo as? Ciclo.EmCooldown)?.let { Popup.Cooldown(pacote, it.restanteEm(agora)) }
            }
            .maxByOrNull { it.restanteMs }
            ?: naTela.entries.firstOrNull { it.value is Ciclo.Liberado }?.let { Popup.Liberado(it.key) }
    }

    private fun prazo(estado: Estado, agora: Momento): Long? {
        if (!estado.telaAtiva) return null
        return estado.ciclos.mapNotNull { (pacote, ciclo) ->
            when (ciclo) {
                is Ciclo.EmUso -> minOf(
                    ciclo.tempos.limiteMs - ciclo.usadoEm(agora),
                    INTERVALO_GRAVACAO_MS - Momento.intervalo(ciclo.desde, agora),
                )
                is Ciclo.EmCooldown -> ciclo.restanteEm(agora).takeIf {
                    pacote in estado.emTela || estado.configuracao.apps[pacote]?.desligarAoFim == true
                }
                is Ciclo.Pausado, is Ciclo.Liberado -> null
            }
        }.minOrNull()?.coerceAtLeast(0)
    }

    private fun Map<String, Ciclo>.transformar(regra: (String, Ciclo) -> Ciclo?): Map<String, Ciclo> =
        entries.mapNotNull { (pacote, ciclo) -> regra(pacote, ciclo)?.let { pacote to it } }.toMap()
}
