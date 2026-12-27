package io.github.gabrielsarmento97.pausa.protecao

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.content.edit
import io.github.gabrielsarmento97.pausa.R
import io.github.gabrielsarmento97.pausa.ui.MainActivity

/** Notificação de que a proteção caiu. Cada causa é avisada uma vez, até ser resolvida. */
object Avisos {
    private const val CANAL = "protecao"
    private const val ID = 1
    private const val AVISADAS = "causas_avisadas"

    fun permitidos(contexto: Context): Boolean {
        val gerente = contexto.getSystemService(NotificationManager::class.java)
        // O canal só existe depois do primeiro aviso, e o usuário pode desligá-lo separadamente.
        val canal = gerente.getNotificationChannel(CANAL)
        return gerente.areNotificationsEnabled() && canal?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Avisa se faltar algo que ainda não foi avisado. */
    fun conferir(contexto: Context) {
        retirarResolvidos(contexto)
        val faltam = EstadoProtecao.ler(contexto).faltam
        // Sem permissão, nada é marcado como avisado: o aviso sai quando ela for concedida.
        if (faltam.all { it.name in avisadas(contexto) } || Exigencia.NOTIFICACOES in faltam) return
        notificar(contexto, faltam)
        gravar(contexto, faltam.map { it.name }.toSet())
    }

    /** Retira o aviso quando algo que ele apontava volta a funcionar. */
    fun retirarResolvidos(contexto: Context) {
        val avisadas = avisadas(contexto)
        val pendentes = avisadas intersect EstadoProtecao.ler(contexto).faltam.map { it.name }.toSet()
        if (pendentes == avisadas) return
        contexto.getSystemService(NotificationManager::class.java).cancel(ID)
        gravar(contexto, pendentes)
    }

    private fun notificar(contexto: Context, faltam: Set<Exigencia>) {
        val gerente = contexto.getSystemService(NotificationManager::class.java)
        gerente.createNotificationChannel(
            NotificationChannel(CANAL, "Proteção inativa", NotificationManager.IMPORTANCE_HIGH),
        )
        val parou = Exigencia.ACESSIBILIDADE in faltam
        val texto = if (parou) {
            "Os limites não estão valendo. Toque para corrigir."
        } else {
            "Falta: ${faltam.joinToString { it.nome }}. Toque para corrigir."
        }
        val abrir = PendingIntent.getActivity(
            contexto,
            0,
            MainActivity.verPermissoes(contexto),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        gerente.notify(
            ID,
            Notification.Builder(contexto, CANAL)
                .setSmallIcon(R.drawable.ic_notificacao)
                .setContentTitle(if (parou) "A proteção do Pausa parou" else "A proteção do Pausa pode falhar")
                .setContentText(texto)
                .setStyle(Notification.BigTextStyle().bigText(texto))
                .setContentIntent(abrir)
                .build(),
        )
    }

    private fun avisadas(contexto: Context): Set<String> =
        preferencias(contexto).getStringSet(AVISADAS, null).orEmpty().toSet()

    private fun gravar(contexto: Context, causas: Set<String>) =
        preferencias(contexto).edit { putStringSet(AVISADAS, causas) }
}
