package io.github.gabrielsarmento97.pausa.protecao

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.edit

/** O que precisa estar concedido para a proteção funcionar, na ordem do guia. */
enum class Exigencia(val nome: String) {
    ACESSIBILIDADE("Acessibilidade"),
    INICIO_AUTOMATICO("Início automático"),
    CADEADO("Cadeado nos recentes"),
    BATERIA("Bateria sem restrições"),
    TELEFONE("Telefone"),
    NOTIFICACOES("Notificações"),
}

/** Situação da proteção num instante. É sempre calculada, nunca gravada. */
data class EstadoProtecao(
    val faltam: Set<Exigencia>,
    /** Só as que existem neste aparelho. */
    val exigencias: List<Exigencia>,
    /** Ligado nas configurações sem estar conectado: iniciando ou, se durar, parado (research.md, R3). */
    val ligadoSemConectar: Boolean,
    /** Ajustes que não puderam ser lidos: só o usuário sabe se estão ligados. */
    val ilegiveis: Set<Exigencia>,
) {
    val ativa get() = faltam.isEmpty()

    companion object {
        fun ler(contexto: Context): EstadoProtecao {
            val conectado = ServicoPausa.instancia != null
            val temHyperOs =
                InicioAutomatico.telaDoSistema().resolveActivity(contexto.packageManager) != null
            val inicio = when (InicioAutomatico.ler(contexto)) {
                InicioAutomatico.LIGADO -> true
                InicioAutomatico.DESLIGADO -> false
                InicioAutomatico.DESCONHECIDO -> null
            }
            val cadeado = Cadeado.ligado(contexto)
            val energia = contexto.getSystemService(PowerManager::class.java)
            val temTelefone = contexto.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
            val exigencias = Exigencia.entries.filter {
                when (it) {
                    Exigencia.INICIO_AUTOMATICO, Exigencia.CADEADO -> temHyperOs
                    Exigencia.TELEFONE -> temTelefone
                    else -> true
                }
            }
            return EstadoProtecao(
                faltam = exigencias.filterNot {
                    when (it) {
                        Exigencia.ACESSIBILIDADE -> conectado
                        Exigencia.INICIO_AUTOMATICO -> inicio ?: confirmado(contexto, it)
                        Exigencia.CADEADO -> cadeado ?: confirmado(contexto, it)
                        Exigencia.BATERIA -> energia.isIgnoringBatteryOptimizations(contexto.packageName)
                        Exigencia.TELEFONE ->
                            contexto.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
                                PackageManager.PERMISSION_GRANTED
                        Exigencia.NOTIFICACOES -> Avisos.permitidos(contexto)
                    }
                }.toSet(),
                exigencias = exigencias,
                ligadoSemConectar = !conectado && constaLigado(contexto),
                ilegiveis = buildSet {
                    if (inicio == null) add(Exigencia.INICIO_AUTOMATICO)
                    if (cadeado == null) add(Exigencia.CADEADO)
                },
            )
        }

        /** Usado só quando o ajuste não pode ser lido. */
        fun confirmar(contexto: Context, item: Exigencia) =
            preferencias(contexto).edit { putBoolean(chaveConfirmado(item), true) }

        private fun confirmado(contexto: Context, item: Exigencia) =
            preferencias(contexto).getBoolean(chaveConfirmado(item), false)

        private fun chaveConfirmado(item: Exigencia) = "confirmado_${item.name}"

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
