package io.github.gabrielsarmento97.pausa.protecao

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.gabrielsarmento97.pausa.dados.AppsInstalados
import io.github.gabrielsarmento97.pausa.dados.RelogioAndroid
import io.github.gabrielsarmento97.pausa.dados.Repositorio
import io.github.gabrielsarmento97.pausa.dominio.Estado
import io.github.gabrielsarmento97.pausa.dominio.Evento
import io.github.gabrielsarmento97.pausa.dominio.Motor
import io.github.gabrielsarmento97.pausa.dominio.Popup

/** Traduz o que acontece no sistema em eventos do motor e aplica o resultado. Tudo na thread principal. */
class ServicoPausa : AccessibilityService() {

    var estado by mutableStateOf(Estado())
        private set

    private val prazos = Handler(Looper.getMainLooper())
    private val aoVencerPrazo = Runnable { processar(Evento.Prazo) }
    private val aoRelerJanelas = Runnable { lerJanelas() }
    private var releituras = 0

    private lateinit var repositorio: Repositorio
    private lateinit var relogio: RelogioAndroid
    private lateinit var janelaPopup: JanelaPopup

    private val aoMudarAudio = AudioManager.OnModeChangedListener { modo -> processar(Evento.Chamada(emChamada(modo))) }

    private val receptor = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SHUTDOWN -> processar(Evento.Desligando)
                Intent.ACTION_PACKAGE_FULLY_REMOVED ->
                    intent.data?.schemeSpecificPart?.let { processar(Evento.Desinstalado(it)) }
                else -> lerTela()
            }
        }
    }

    override fun onServiceConnected() {
        // O sistema pode conectar de novo a mesma instância sem desligá-la antes.
        if (instancia === this) return
        encerrarNaFalha()
        repositorio = Repositorio(this)
        relogio = RelogioAndroid(this)
        val apps = AppsInstalados(this)
        janelaPopup = JanelaPopup(
            contexto = this,
            nomeDoApp = apps::nome,
            aoSair = { performGlobalAction(GLOBAL_ACTION_HOME) },
            aoVoltar = { processar(Evento.VoltarAoApp(it)) },
        )
        estado = Motor.recuperar(repositorio.lerConfiguracao(), repositorio.lerCiclos(), relogio.agora())
        instancia = this
        Log.i(TAG, "Serviço conectado")
        Vigia.agendar(this)
        Avisos.retirarResolvidos(this)

        registerReceiver(
            receptor,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SHUTDOWN)
            },
        )
        registerReceiver(
            receptor,
            IntentFilter(Intent.ACTION_PACKAGE_FULLY_REMOVED).apply { addDataScheme("package") },
        )
        val audio = getSystemService(AudioManager::class.java)
        audio.addOnModeChangedListener(mainExecutor, aoMudarAudio)

        // O que foi desinstalado sem o serviço por perto.
        estado.configuracao.apps.keys.filterNot(apps::instalado).forEach { processar(Evento.Desinstalado(it)) }
        processar(Evento.Chamada(emChamada(audio.mode)))
        lerTela()
        // Grava também o que mudou na recuperação.
        gravar(anterior = null, imediato = false)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (instancia !== this) return
        lerTela()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (instancia === this) janelaPopup.ajustarArea()
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        encerrar()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        encerrar()
        super.onDestroy()
    }

    private fun encerrar() {
        if (instancia !== this) return
        processar(Evento.Desligando)
        instancia = null
        prazos.removeCallbacksAndMessages(null)
        unregisterReceiver(receptor)
        getSystemService(AudioManager::class.java).removeOnModeChangedListener(aoMudarAudio)
        janelaPopup.fechar()
        Log.i(TAG, "Serviço desconectado")
        Avisos.conferir(this)
    }

    /**
     * Numa falha, encerra o processo na hora, para o sistema religar o serviço. O tratamento padrão esperaria a resposta
     * a um diálogo que fica embaixo do pop-up congelado, com o celular coberto e a proteção parada.
     */
    @SuppressLint("DefaultUncaughtExceptionDelegation")
    private fun encerrarNaFalha() = Thread.setDefaultUncaughtExceptionHandler { _, falha ->
        try {
            Log.e(TAG, "Falha: o processo será encerrado", falha)
        } finally {
            Process.killProcess(Process.myPid())
        }
    }

    fun processar(evento: Evento) {
        val anterior = estado
        val resultado = Motor.processar(anterior, evento, relogio.agora())
        estado = resultado.estado
        gravar(anterior, imediato = evento == Evento.Desligando)
        janelaPopup.atualizar(resultado.popup)
        agendar(resultado.popup, resultado.prazoMs)
    }

    private fun gravar(anterior: Estado?, imediato: Boolean) {
        if (estado.configuracao != anterior?.configuracao) repositorio.gravarConfiguracao(estado.configuracao)
        if (estado.ciclos != anterior?.ciclos || imediato) repositorio.gravarCiclos(estado.ciclos, imediato)
    }

    private fun agendar(popup: Popup?, prazoMs: Long?) {
        // Com o pop-up na tela, acorda a cada mudança do segundo mostrado.
        val segundo = (popup as? Popup.Cooldown)?.let { (it.restanteMs - 1).mod(1000L) + 1 }
        prazos.removeCallbacks(aoVencerPrazo)
        listOfNotNull(prazoMs, segundo).minOrNull()?.let { prazos.postDelayed(aoVencerPrazo, it) }
    }

    private fun lerTela() {
        val ativa = getSystemService(PowerManager::class.java).isInteractive &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked
        // As janelas vêm antes de ativar a tela, para não contar um app que já não está nela.
        if (ativa) lerJanelas() else prazos.removeCallbacks(aoRelerJanelas)
        if (ativa != estado.telaAtiva) processar(Evento.Tela(ativa))
    }

    private fun lerJanelas() {
        prazos.removeCallbacks(aoRelerJanelas)
        when (val visiveis = AppsVisiveis.ler(windows)) {
            is AppsVisiveis.Conhecidos -> {
                releituras = 0
                if (visiveis.pacotes != estado.visiveis) processar(Evento.Visiveis(visiveis.pacotes))
            }
            AppsVisiveis.SemApps -> releituras = 0
            AppsVisiveis.EmTransicao ->
                if (releituras < MAXIMO_RELEITURAS) {
                    releituras++
                    prazos.postDelayed(aoRelerJanelas, INTERVALO_RELEITURA_MS)
                } else {
                    // Desiste até o próximo evento, para não consultar sem parar.
                    releituras = 0
                }
        }
    }

    /** Inclui chamada tocando e as de apps como o WhatsApp. */
    private fun emChamada(modoDeAudio: Int) = modoDeAudio > AudioManager.MODE_NORMAL

    companion object {
        private const val TAG = "Pausa"
        private const val INTERVALO_RELEITURA_MS = 200L
        private const val MAXIMO_RELEITURAS = 10

        /**
         * O serviço enquanto estiver de fato conectado. Constar como ligado nas configurações não basta (research.md,
         * R3).
         */
        var instancia by mutableStateOf<ServicoPausa?>(null)
            private set
    }
}
