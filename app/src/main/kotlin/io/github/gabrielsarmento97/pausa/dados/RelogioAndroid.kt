package io.github.gabrielsarmento97.pausa.dados

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import io.github.gabrielsarmento97.pausa.dominio.Momento
import java.time.DateTimeException

class RelogioAndroid(contexto: Context) {

    // Só muda quando o celular reinicia, e o processo não sobrevive a isso.
    private val inicializacao =
        Settings.Global.getInt(contexto.contentResolver, Settings.Global.BOOT_COUNT)

    fun agora() = Momento(
        inicializacao = inicializacao,
        decorridoMs = SystemClock.elapsedRealtime(),
        redeMs = redeMs(),
    )

    private fun redeMs(): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return try {
            SystemClock.currentNetworkTimeClock().millis()
        } catch (_: DateTimeException) {
            null // O sistema ainda não obteve a hora da rede.
        }
    }
}
