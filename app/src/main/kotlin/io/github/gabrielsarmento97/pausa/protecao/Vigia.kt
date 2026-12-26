package io.github.gabrielsarmento97.pausa.protecao

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper

/** Confere a proteção de tempos em tempos, porque um serviço derrubado não consegue avisar por si. */
class Vigia : JobService() {

    private val espera = Handler(Looper.getMainLooper())

    override fun onStartJob(params: JobParameters): Boolean {
        if (ServicoPausa.instancia != null) {
            Avisos.conferir(this)
            return false
        }
        // O próprio vigia pode ter iniciado o processo: dá tempo para o sistema reconectar o serviço.
        espera.postDelayed({
            Avisos.conferir(this)
            jobFinished(params, false)
        }, ESPERA_MS)
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        espera.removeCallbacksAndMessages(null)
        return false
    }

    companion object {
        private const val ID = 1
        private const val ESPERA_MS = 30_000L

        /** O menor intervalo que o Android permite. */
        private const val INTERVALO_MS = 15 * 60_000L

        fun agendar(contexto: Context) {
            val agenda = contexto.getSystemService(JobScheduler::class.java)
            // Agendar de novo reiniciaria a contagem do intervalo.
            if (agenda.getPendingJob(ID) != null) return
            agenda.schedule(
                JobInfo.Builder(ID, ComponentName(contexto, Vigia::class.java))
                    .setPeriodic(INTERVALO_MS)
                    .setPersisted(true)
                    .build(),
            )
        }
    }
}
