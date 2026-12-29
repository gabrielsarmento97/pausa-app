package io.github.gabrielsarmento97.pausa.protecao

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import androidx.core.content.edit
import io.github.gabrielsarmento97.pausa.dominio.Popup
import java.util.concurrent.Executors

/**
 * Cala o app coberto pelo pop-up, que para o sistema continua na frente e por isso segue tocando. Atinge também a música
 * de outro app, pois o sistema não informa quem está tocando. Usar só na thread principal: o trabalho vai para outra, pois
 * o sistema leva mais de 100 ms para responder, o que atrasaria o pop-up.
 */
class Silencio(contexto: Context) {
    private val audio = contexto.getSystemService(AudioManager::class.java)
    private val registro = preferencias(contexto)

    // Ganho permanente: com um temporário, o app voltaria a tocar sozinho quando o pop-up fechasse.
    private val pedido = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        )
        .setOnAudioFocusChangeListener { }
        .build()
    private var silenciado: String? = null

    init {
        // O processo pode ter caído com o pop-up aberto.
        fila.execute { devolverSom() }
    }

    /** Age uma vez por app coberto, e não a cada segundo: se o usuário aumentar o volume, vale a vontade dele. */
    fun atualizar(popup: Popup?) {
        if (popup == null) {
            encerrar()
        } else if (popup is Popup.Cooldown && popup.pacote != silenciado) {
            silenciado = popup.pacote
            // O foco faz pausar os apps que o respeitam; o mudo vale para os que o ignoram, como o rednote.
            fila.execute {
                tirarSom()
                audio.requestAudioFocus(pedido)
            }
        }
    }

    fun encerrar() {
        if (silenciado == null) return
        silenciado = null
        fila.execute {
            devolverSom()
            audio.abandonAudioFocusRequest(pedido)
        }
    }

    private fun tirarSom() {
        // Já mudo por escolha do usuário: não é para ser desfeito depois.
        if (audio.isStreamMute(AudioManager.STREAM_MUSIC)) return
        registro.edit { putBoolean(MUDO, true) }
        ajustar(AudioManager.ADJUST_MUTE)
    }

    private fun devolverSom() {
        if (!registro.getBoolean(MUDO, false)) return
        ajustar(AudioManager.ADJUST_UNMUTE)
        registro.edit { remove(MUDO) }
    }

    /** Uma falha aqui não pode derrubar o pop-up. */
    private fun ajustar(direcao: Int) {
        try {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direcao, 0)
        } catch (e: SecurityException) {
            Log.e("Pausa", "O sistema recusou a mudança do som", e)
        }
    }

    private companion object {
        const val MUDO = "mudoPeloPausa"

        /** Uma só para o processo, para a ordem valer mesmo se o serviço for recriado. */
        val fila = Executors.newSingleThreadExecutor()
    }
}
