package io.github.gabrielsarmento97.pausa.protecao

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.gabrielsarmento97.pausa.dominio.Popup
import io.github.gabrielsarmento97.pausa.dominio.descreverRestante
import io.github.gabrielsarmento97.pausa.dominio.formatarRestante
import io.github.gabrielsarmento97.pausa.ui.BotaoPrincipal
import io.github.gabrielsarmento97.pausa.ui.BotaoSecundario
import io.github.gabrielsarmento97.pausa.ui.Cartao
import io.github.gabrielsarmento97.pausa.ui.Etiqueta
import io.github.gabrielsarmento97.pausa.ui.LocalCores
import io.github.gabrielsarmento97.pausa.ui.LocalLetras
import io.github.gabrielsarmento97.pausa.ui.Numero
import io.github.gabrielsarmento97.pausa.ui.TemaPausa
import io.github.gabrielsarmento97.pausa.ui.Texto

/** Janela que cobre os apps. Usar só na thread principal. */
class JanelaPopup(
    private val contexto: Context,
    private val nomeDoApp: (pacote: String) -> String,
    private val aoSair: () -> Unit,
    private val aoVoltar: (pacote: String) -> Unit,
) {
    private class Conteudo(val nome: String, val popup: Popup)

    private val janelas = contexto.getSystemService(WindowManager::class.java)
    private var conteudo by mutableStateOf<Conteudo?>(null)
    private var aberta: Pair<ComposeView, Dono>? = null
    val visivel get() = aberta != null

    fun atualizar(popup: Popup?) {
        if (popup == null) {
            fechar()
            return
        }
        val nome = conteudo?.takeIf { it.popup.pacote == popup.pacote }?.nome ?: nomeDoApp(popup.pacote)
        conteudo = Conteudo(nome, popup)
        if (aberta == null) abrir()
    }

    fun fechar() {
        val (tela, dono) = aberta ?: return
        dono.encerrar()
        janelas.removeViewImmediate(tela)
        aberta = null
        conteudo = null
    }

    private fun abrir() {
        val dono = Dono()
        val tela = ComposeView(contexto).apply {
            // Sem isto, o sistema poderia escurecer por conta própria as cores do tema claro.
            isForceDarkAllowed = false
            setViewTreeLifecycleOwner(dono)
            setViewTreeSavedStateRegistryOwner(dono)
            setContent { TemaPausa { conteudo?.let { ConteudoPopup(it.nome, it.popup, aoSair, aoVoltar) } } }
        }
        janelas.addView(tela, parametros())
        aberta = tela to dono
    }

    /** Refaz a área coberta depois de uma rotação. */
    fun ajustarArea() {
        aberta?.let { (tela, _) -> janelas.updateViewLayout(tela, parametros()) }
    }

    /**
     * Cobre a tela menos a barra de navegação, para Início e Recentes continuarem acessíveis. A área é calculada aqui
     * porque esta janela fica acima da barra, e o sistema não aplica a ela as margens da barra.
     */
    private fun parametros(): LayoutParams {
        val metricas = janelas.maximumWindowMetrics
        val barra = metricas.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
        return LayoutParams(
            metricas.bounds.width() - barra.left - barra.right,
            metricas.bounds.height() - barra.top - barra.bottom,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Sem NOT_TOUCH_MODAL, a janela também capturaria os toques na barra de navegação.
            LayoutParams.FLAG_NOT_TOUCH_MODAL or
                LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.OPAQUE,
        ).apply {
            title = "Pausa"
            gravity = Gravity.TOP or Gravity.LEFT
            x = barra.left
            y = barra.top
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        }
    }

    /** O Compose exige um ciclo de vida, que uma janela de serviço não tem. */
    private class Dono : SavedStateRegistryOwner {
        private val controle = SavedStateRegistryController.create(this)
        override val lifecycle = LifecycleRegistry(this)
        override val savedStateRegistry get() = controle.savedStateRegistry

        init {
            controle.performRestore(null)
            lifecycle.currentState = Lifecycle.State.RESUMED
        }

        fun encerrar() {
            lifecycle.currentState = Lifecycle.State.DESTROYED
        }
    }
}

@Composable
private fun ConteudoPopup(nome: String, popup: Popup, aoSair: () -> Unit, aoVoltar: (String) -> Unit) {
    val cores = LocalCores.current
    Column(
        Modifier
            .fillMaxSize()
            .background(cores.fundo)
            // Centraliza enquanto couber e rola quando não couber: tela deitada ou fonte grande.
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Texto(nome, estilo = LocalLetras.current.tituloTela, alinhamento = TextAlign.Center)
        when (popup) {
            is Popup.Cooldown -> {
                Etiqueta(
                    "Tempo esgotado",
                    cor = cores.terracota,
                    corTexto = cores.sobreTerracota,
                    inclinacao = -3f,
                )
                Cartao(Modifier.padding(bottom = 8.dp), cor = cores.areia) {
                    Numero(formatarRestante(popup.restanteMs), descreverRestante(popup.restanteMs))
                }
                BotaoPrincipal("Sair", aoSair)
            }
            is Popup.Liberado -> {
                Etiqueta("Liberado", cor = cores.verde, corTexto = cores.contraste, inclinacao = -3f)
                BotaoPrincipal("Voltar ao app", { aoVoltar(popup.pacote) })
                BotaoSecundario("Sair", aoSair)
            }
        }
    }
}
