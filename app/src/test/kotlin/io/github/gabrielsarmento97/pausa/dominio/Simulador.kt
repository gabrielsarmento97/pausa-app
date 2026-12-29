package io.github.gabrielsarmento97.pausa.dominio

/** Conduz o motor com um relógio controlado pelo teste. */
class Simulador(
    vararg ligados: String,
    limiteMin: Int = 5,
    cooldownMin: Int = 15,
    private var agora: Momento = Momento(inicializacao = 1, decorridoMs = 1_000_000, redeMs = 50_000_000),
) {
    var resultado = Resultado(
        Estado(
            configuracao = Configuracao(
                gerais = Tempos(limiteMin, cooldownMin),
                apps = ligados.associateWith { AppLimitado(it, ligado = true) },
            ),
            telaAtiva = true,
        ),
        popup = null,
        prazoMs = null,
    )
        private set

    val popup get() = resultado.popup
    val prazoMs get() = resultado.prazoMs
    val estado get() = resultado.estado

    fun ciclo(pacote: String) = estado.ciclos[pacote]

    fun app(pacote: String) = estado.configuracao.apps[pacote]

    fun situacao(pacote: String) = Motor.situacao(estado, pacote, agora)

    fun proximaMudancaMs(vararg pacotes: String) = Motor.proximaMudancaMs(estado, pacotes.toList(), agora)

    /** [pacotes] são os apps instalados, na ordem da lista. */
    fun proximaLiberacao(vararg pacotes: String) = Motor.proximaLiberacao(estado, pacotes.toList(), agora)

    fun evento(evento: Evento) {
        resultado = Motor.processar(estado, evento, agora)
    }

    fun mostrar(vararg pacotes: String) = evento(Evento.Visiveis(pacotes.toSet()))

    /** Passa o tempo sem que o motor seja chamado. */
    fun passar(ms: Long) {
        agora = agora.copy(decorridoMs = agora.decorridoMs + ms, redeMs = agora.redeMs?.plus(ms))
    }

    /** Passa o tempo chamando o motor em cada prazo que ele pede, como faz o serviço. */
    fun usar(ms: Long) {
        var falta = ms
        while (true) {
            val prazo = prazoMs ?: break
            if (prazo > falta) break
            passar(prazo)
            falta -= prazo
            evento(Evento.Prazo)
        }
        passar(falta)
        evento(Evento.Prazo)
    }

    /** O processo morre e volta depois de [foraMs], só com o que estava gravado. */
    fun derrubar(foraMs: Long) {
        val gravado = estado
        passar(foraMs)
        recuperar(gravado)
    }

    /** O celular desliga sem aviso, fica [desligadoMs] assim e está ligado há [ligadoMs] quando o serviço volta. */
    fun reiniciar(desligadoMs: Long, ligadoMs: Long, comRede: Boolean) {
        val gravado = estado
        val rede = redeReal() + desligadoMs + ligadoMs
        agora = Momento(agora.inicializacao + 1, ligadoMs, rede.takeIf { comRede })
        redeOculta = rede.takeIf { !comRede }?.minus(ligadoMs)
        recuperar(gravado)
    }

    /** O relógio de rede passa a responder. */
    fun obterRede() {
        agora = agora.copy(redeMs = redeReal())
        redeOculta = null
    }

    private var redeOculta: Long? = null

    private fun redeReal() = agora.redeMs ?: (redeOculta!! + agora.decorridoMs)

    private fun recuperar(gravado: Estado) {
        val ciclos = gravado.ciclos.filterValues { it !is Ciclo.Liberado }
        resultado = Resultado(Motor.recuperar(gravado.configuracao, ciclos, agora), popup = null, prazoMs = null)
        evento(Evento.Tela(ativa = true))
    }

    fun usadoMs(pacote: String) = when (val ciclo = ciclo(pacote)) {
        is Ciclo.EmUso -> ciclo.usadoEm(agora)
        is Ciclo.Pausado -> ciclo.usadoMs
        else -> error("Sem uso em andamento: $ciclo")
    }

    fun restanteMs(pacote: String) = (ciclo(pacote) as Ciclo.EmCooldown).restanteEm(agora)
}

const val A = "app.a"
const val B = "app.b"
const val INICIO = "tela.inicial"

const val SEGUNDO = 1_000L
const val MINUTO = 60_000L
