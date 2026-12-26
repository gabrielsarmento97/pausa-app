package io.github.gabrielsarmento97.pausa.protecao

import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.edit

/** O que precisa estar concedido para a proteção funcionar, na ordem do guia. */
enum class Exigencia(val nome: String) {
    ACESSIBILIDADE("Acessibilidade"),
    INICIO_AUTOMATICO("Início automático"),
    BATERIA("Bateria sem restrições"),
    NOTIFICACOES("Notificações"),
}

/** Situação da proteção num instante. É sempre calculada, nunca gravada. */
data class EstadoProtecao(
    val faltam: Set<Exigencia>,
    /** Só as que existem neste aparelho. */
    val exigencias: List<Exigencia>,
    /** Ligado nas configurações sem estar conectado: iniciando ou, se durar, parado (research.md, R3). */
    val ligadoSemConectar: Boolean,
    /** O ajuste não pôde ser lido: só o usuário sabe se está ligado. */
    val inicioAutomaticoIlegivel: Boolean,
) {
    val ativa get() = faltam.isEmpty()

    companion object {
        private const val CONFIRMADO = "inicio_automatico_confirmado"

        fun ler(contexto: Context): EstadoProtecao {
            val conectado = ServicoPausa.instancia != null
            val temInicioAutomatico =
                InicioAutomatico.telaDoSistema().resolveActivity(contexto.packageManager) != null
            val inicio = InicioAutomatico.ler(contexto)
            val inicioLigado = when (inicio) {
                InicioAutomatico.LIGADO -> true
                InicioAutomatico.DESLIGADO -> false
                InicioAutomatico.DESCONHECIDO -> preferencias(contexto).getBoolean(CONFIRMADO, false)
            }
            val energia = contexto.getSystemService(PowerManager::class.java)
            val exigencias = Exigencia.entries.filter { it != Exigencia.INICIO_AUTOMATICO || temInicioAutomatico }
            return EstadoProtecao(
                faltam = exigencias.filterNot {
                    when (it) {
                        Exigencia.ACESSIBILIDADE -> conectado
                        Exigencia.INICIO_AUTOMATICO -> inicioLigado
                        Exigencia.BATERIA -> energia.isIgnoringBatteryOptimizations(contexto.packageName)
                        Exigencia.NOTIFICACOES -> Avisos.permitidos(contexto)
                    }
                }.toSet(),
                exigencias = exigencias,
                ligadoSemConectar = !conectado && constaLigado(contexto),
                inicioAutomaticoIlegivel = inicio == InicioAutomatico.DESCONHECIDO,
            )
        }

        /** Usado só quando o ajuste não pode ser lido. */
        fun confirmarInicioAutomatico(contexto: Context) =
            preferencias(contexto).edit { putBoolean(CONFIRMADO, true) }

        private fun constaLigado(contexto: Context): Boolean {
            val servico = ComponentName(contexto, ServicoPausa::class.java)
            return Settings.Secure.getString(contexto.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty()
                .split(':')
                .any { ComponentName.unflattenFromString(it) == servico }
        }
    }
}

/** Fora da configuração e dos ciclos, que têm gravação própria. */
internal fun preferencias(contexto: Context) = contexto.getSharedPreferences("protecao", Context.MODE_PRIVATE)
