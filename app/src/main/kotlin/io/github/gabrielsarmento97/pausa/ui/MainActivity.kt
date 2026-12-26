package io.github.gabrielsarmento97.pausa.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.gabrielsarmento97.pausa.dados.AppInstalado
import io.github.gabrielsarmento97.pausa.dados.AppsInstalados
import io.github.gabrielsarmento97.pausa.dados.RelogioAndroid
import io.github.gabrielsarmento97.pausa.dados.Repositorio
import io.github.gabrielsarmento97.pausa.dominio.Configuracao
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
                    Telas(servico != null, apps, (servico?.estado ?: estadoGravado).configuracao)
                }
            }
        }
    }

    @Composable
    private fun Telas(servicoConectado: Boolean, apps: List<AppInstalado>?, configuracao: Configuracao) {
        // Pacote do app com a tela de tempos aberta, [GERAIS] ou nulo na tela principal.
        var ajustando by rememberSaveable { mutableStateOf<String?>(null) }
        // Guarda a busca e a posição da lista enquanto a tela de tempos está aberta.
        val guardado = rememberSaveableStateHolder()
        // A ordem só muda quando a lista é recarregada, para a linha não fugir do dedo ao ser ligada.
        val ordenados = remember(apps) { apps?.sortedByDescending { configuracao.apps[it.pacote].marcado } }

        val alvo = ajustando
        // Nulo também se o app tiver sido desinstalado com a tela de tempos aberta.
        val app = apps?.find { it.pacote == alvo }
        val fechar = { ajustando = null }
        BackHandler(enabled = alvo == GERAIS || app != null, onBack = fechar)
        when {
            alvo == GERAIS -> TelaTemposGerais(
                gerais = configuracao.gerais,
                aoSalvar = {
                    enviar(Evento.DefinirGerais(it))
                    fechar()
                },
                aoCancelar = fechar,
            )
            app != null -> TelaTemposDoApp(
                nome = app.nome,
                gerais = configuracao.gerais,
                proprios = configuracao.apps[app.pacote]?.tempos,
                aoSalvar = {
                    enviar(Evento.DefinirProprios(app.pacote, it))
                    fechar()
                },
                aoCancelar = fechar,
            )
            else -> guardado.SaveableStateProvider("principal") {
                TelaPrincipal(
                    servicoConectado = servicoConectado,
                    apps = ordenados,
                    configuracao = configuracao,
                    aoAlternar = { pacote, ligado -> enviar(Evento.Alternar(pacote, ligado)) },
                    aoAbrirGerais = { ajustando = GERAIS },
                    aoAbrirApp = { ajustando = it },
                )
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

    private fun enviar(evento: Evento) {
        val servico = ServicoPausa.instancia
        if (servico != null) {
            servico.processar(evento)
        } else {
            // Só a configuração é gravada: os ciclos são do serviço, que os recupera ao voltar.
            estadoGravado = Motor.processar(estadoGravado, evento, relogio.agora()).estado
            repositorio.gravarConfiguracao(estadoGravado.configuracao)
        }
    }

    private companion object {
        /** Não coincide com nenhum pacote. */
        const val GERAIS = ""
    }
}
