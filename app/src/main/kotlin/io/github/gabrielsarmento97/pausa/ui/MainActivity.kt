package io.github.gabrielsarmento97.pausa.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.gabrielsarmento97.pausa.R
import io.github.gabrielsarmento97.pausa.protecao.InicioAutomatico
import io.github.gabrielsarmento97.pausa.protecao.ServicoPausa

class MainActivity : ComponentActivity() {

    private var inicioAutomatico by mutableStateOf(InicioAutomatico.DESCONHECIDO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TemaPausa {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().padding(24.dp)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                        Text(if (ServicoPausa.conectado) "Serviço conectado" else "Serviço desconectado")
                        Text("Início automático: ${inicioAutomatico.name.lowercase()}")
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Pode ter mudado enquanto o usuário estava nas configurações do sistema.
        inicioAutomatico = InicioAutomatico.ler(this)
    }
}
