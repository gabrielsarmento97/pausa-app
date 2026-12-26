package io.github.gabrielsarmento97.pausa.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.gabrielsarmento97.pausa.dados.AppInstalado
import io.github.gabrielsarmento97.pausa.dados.AppsInstalados
import io.github.gabrielsarmento97.pausa.dados.RelogioAndroid
import io.github.gabrielsarmento97.pausa.dados.Repositorio
import io.github.gabrielsarmento97.pausa.dominio.Estado
import io.github.gabrielsarmento97.pausa.dominio.Evento
import io.github.gabrielsarmento97.pausa.dominio.Motor
import io.github.gabrielsarmento97.pausa.protecao.ServicoPausa
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val repositorio by lazy { Repositorio(this) }
    private val relogio by lazy { RelogioAndroid(this) }

    /** Usado só enquanto o serviço não está conectado. */
    private var estadoGravado by mutableStateOf(Estado())
    private var aberturas by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val servico = ServicoPausa.instancia
            LaunchedEffect(servico) { if (servico == null) lerGravado() }
            var apps by remember { mutableStateOf<List<AppInstalado>?>(null) }
            LaunchedEffect(aberturas) {
                apps = withContext(Dispatchers.IO) { AppsInstalados(applicationContext).listar() }
            }
            TemaPausa {
                Surface(Modifier.fillMaxSize()) {
                    TelaPrincipal(
                        servicoConectado = servico != null,
                        apps = apps,
                        configuracao = (servico?.estado ?: estadoGravado).configuracao,
                        aoAlternar = ::alternar,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Apps podem ter sido instalados ou removidos com a tela fechada.
        aberturas++
        lerGravado()
    }

    private fun lerGravado() {
        estadoGravado = Motor.recuperar(repositorio.lerConfiguracao(), repositorio.lerCiclos(), relogio.agora())
    }

    private fun alternar(pacote: String, ligado: Boolean) {
        val evento = Evento.Alternar(pacote, ligado)
        val servico = ServicoPausa.instancia
        if (servico != null) {
            servico.processar(evento)
        } else {
            // Só a configuração é gravada: os ciclos são do serviço, que os recupera ao voltar.
            estadoGravado = Motor.processar(estadoGravado, evento, relogio.agora()).estado
            repositorio.gravarConfiguracao(estadoGravado.configuracao)
        }
    }
}
