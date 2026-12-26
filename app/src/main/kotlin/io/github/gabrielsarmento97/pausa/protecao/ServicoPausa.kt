package io.github.gabrielsarmento97.pausa.protecao

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class ServicoPausa : AccessibilityService() {

    override fun onServiceConnected() {
        conectado = true
        Log.i(TAG, "Serviço conectado")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        conectado = false
        Log.i(TAG, "Serviço desconectado")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        conectado = false
        super.onDestroy()
    }

    companion object {
        private const val TAG = "Pausa"

        /** Conexão real com o sistema. Constar como ligado nas configurações não basta (research.md, R3). */
        var conectado by mutableStateOf(false)
            private set
    }
}
