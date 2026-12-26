package io.github.gabrielsarmento97.pausa.dados

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import io.github.gabrielsarmento97.pausa.dominio.AppLimitado
import io.github.gabrielsarmento97.pausa.dominio.Ciclo
import io.github.gabrielsarmento97.pausa.dominio.Configuracao
import io.github.gabrielsarmento97.pausa.dominio.Momento
import io.github.gabrielsarmento97.pausa.dominio.Tempos

/**
 * Um registro de texto por app, com campos separados por ponto e vírgula e vazios quando nulos. Só o serviço grava
 * ciclos.
 */
class Repositorio(contexto: Context) {

    private val configuracao = contexto.getSharedPreferences("configuracao", Context.MODE_PRIVATE)
    private val ciclos = contexto.getSharedPreferences("ciclos", Context.MODE_PRIVATE)

    fun lerConfiguracao(): Configuracao {
        val apps = configuracao.lerRegistros(PREFIXO_APP) { pacote, campos ->
            AppLimitado(
                pacote = pacote,
                ligado = campos[0].toBooleanStrict(),
                desligarAoFim = campos[1].toBooleanStrict(),
                tempos = if (campos[2].isEmpty()) null else tempos(campos[2], campos[3]),
            )
        }
        val gerais = configuracao.lerRegistros(PREFIXO_GERAIS) { _, campos -> tempos(campos[0], campos[1]) }
        return Configuracao(gerais[TEMPOS] ?: Tempos.PADRAO, apps)
    }

    fun gravarConfiguracao(nova: Configuracao) = configuracao.edit {
        clear()
        putString(PREFIXO_GERAIS + TEMPOS, registro(nova.gerais.limiteMin, nova.gerais.cooldownMin))
        nova.apps.values.forEach { app ->
            putString(
                PREFIXO_APP + app.pacote,
                registro(app.ligado, app.desligarAoFim, app.tempos?.limiteMin, app.tempos?.cooldownMin),
            )
        }
    }

    fun lerCiclos(): Map<String, Ciclo> = ciclos.lerRegistros("") { _, campos ->
        val tempos = tempos(campos[1], campos[2])
        val desde = Momento(campos[3].toInt(), campos[4].toLong(), campos[5].ifEmpty { null }?.toLong())
        val valorMs = campos[6].toLong()
        when (campos[0]) {
            EM_USO -> Ciclo.EmUso(tempos, valorMs, desde)
            PAUSADO -> Ciclo.Pausado(tempos, valorMs, campos[7].toLong(), desde)
            EM_COOLDOWN -> Ciclo.EmCooldown(tempos, valorMs, desde)
            else -> error("Situação desconhecida: ${campos[0]}")
        }
    }

    /** [imediato] espera a gravação terminar, para quando o processo está prestes a acabar. */
    fun gravarCiclos(novos: Map<String, Ciclo>, imediato: Boolean) = ciclos.edit(commit = imediato) {
        clear()
        novos.forEach { (pacote, ciclo) ->
            when (ciclo) {
                is Ciclo.EmUso -> putString(pacote, registro(EM_USO, ciclo.tempos, ciclo.desde, ciclo.usadoMs))
                is Ciclo.Pausado ->
                    putString(pacote, registro(PAUSADO, ciclo.tempos, ciclo.desde, ciclo.usadoMs, ciclo.ausenteMs))
                is Ciclo.EmCooldown ->
                    putString(pacote, registro(EM_COOLDOWN, ciclo.tempos, ciclo.desde, ciclo.restanteMs))
                is Ciclo.Liberado -> Unit
            }
        }
    }

    private fun registro(situacao: String, tempos: Tempos, desde: Momento, vararg valores: Long) = registro(
        situacao,
        tempos.limiteMin,
        tempos.cooldownMin,
        desde.inicializacao,
        desde.decorridoMs,
        desde.redeMs,
        *valores.toTypedArray(),
    )

    private fun registro(vararg campos: Any?) = campos.joinToString(";") { it?.toString().orEmpty() }

    private fun tempos(limite: String, cooldown: String) = Tempos(limite.toInt(), cooldown.toInt())

    /** Um registro ilegível é ignorado: falhar aqui deixaria o serviço sem conseguir iniciar. */
    private fun <T> SharedPreferences.lerRegistros(prefixo: String, ler: (String, List<String>) -> T): Map<String, T> =
        all.filterKeys { it.startsWith(prefixo) }.mapNotNull { (chave, valor) ->
            val nome = chave.removePrefix(prefixo)
            try {
                nome to ler(nome, (valor as String).split(";"))
            } catch (e: RuntimeException) {
                Log.e("Pausa", "Registro ignorado: $chave", e)
                null
            }
        }.toMap()

    private companion object {
        const val PREFIXO_APP = "app/"
        const val PREFIXO_GERAIS = "gerais/"
        const val TEMPOS = "tempos"
        const val EM_USO = "uso"
        const val PAUSADO = "pausado"
        const val EM_COOLDOWN = "cooldown"
    }
}
