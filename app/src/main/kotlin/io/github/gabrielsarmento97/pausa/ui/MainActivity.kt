package io.github.gabrielsarmento97.pausa.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.gabrielsarmento97.pausa.R
import io.github.gabrielsarmento97.pausa.dados.Aparencia
import io.github.gabrielsarmento97.pausa.dados.AppInstalado
import io.github.gabrielsarmento97.pausa.dados.AppsInstalados
import io.github.gabrielsarmento97.pausa.dados.RelogioAndroid
import io.github.gabrielsarmento97.pausa.dados.Repositorio
import io.github.gabrielsarmento97.pausa.dados.Tema
import io.github.gabrielsarmento97.pausa.dominio.Estado
import io.github.gabrielsarmento97.pausa.dominio.Evento
import io.github.gabrielsarmento97.pausa.dominio.Motor
import io.github.gabrielsarmento97.pausa.protecao.Avisos
import io.github.gabrielsarmento97.pausa.protecao.EstadoProtecao
import io.github.gabrielsarmento97.pausa.protecao.Exigencia
import io.github.gabrielsarmento97.pausa.protecao.InicioAutomatico
import io.github.gabrielsarmento97.pausa.protecao.ServicoPausa
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val repositorio by lazy { Repositorio(this) }
    private val relogio by lazy { RelogioAndroid(this) }

    /** Usado só enquanto o serviço não está conectado. */
    private var estadoGravado by mutableStateOf(Estado())
    private var aberturas by mutableIntStateOf(0)

    /** Muda sempre que as permissões podem ter mudado fora do app. */
    private var conferencias by mutableIntStateOf(0)
    private var permissoesAbertas by mutableStateOf(false)

    private var permissaoPedida = ""
    private var podiaExplicar = false
    private val pedidoPermissao = registerForActivityResult(ActivityResultContracts.RequestPermission()) { aceito ->
        // Recusado sem explicação possível antes nem depois: o sistema nem mostrou o pedido.
        if (!aceito && !podiaExplicar && !shouldShowRequestPermissionRationale(permissaoPedida)) {
            abrirAjustesDe(permissaoPedida)
        }
    }

    /**
     * O enableEdgeToEdge reaplica sozinho o estilo da primeira chamada quando o tema do celular muda. Por isso ele é um
     * só e consulta a escolha a cada vez. As cores só valeriam antes do Android 10.
     */
    private val barras = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { recursos ->
        Aparencia.escuro(recursos.configuration.isNightModeActive)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Aparencia.carregar(this)
        definirAbertura()
        vestirJanela()
        setContent {
            val escuro = temaEscuro()
            // O sistema não recria a tela quando o tema do celular muda (configChanges, no manifesto).
            DisposableEffect(escuro) {
                vestirJanela()
                onDispose {}
            }
            val servico = ServicoPausa.instancia
            LaunchedEffect(servico) { if (servico == null) lerGravado() }
            var apps by remember { mutableStateOf<List<AppInstalado>?>(null) }
            LaunchedEffect(aberturas) {
                apps = withContext(Dispatchers.IO) { AppsInstalados(applicationContext).listar() }
            }
            var releituras by remember { mutableIntStateOf(0) }
            val protecao = remember(servico, conferencias, releituras) { EstadoProtecao.ler(this) }
            // O HyperOS fecha a tela de bateria antes de gravar o ajuste: ler uma vez ao voltar não basta.
            LaunchedEffect(protecao.ativa) {
                if (!protecao.ativa) {
                    repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        while (true) {
                            delay(RELEITURA_MS)
                            releituras++
                        }
                    }
                }
            }
            // Logo após uma queda, o sistema leva alguns segundos para reconectar o serviço.
            var esperou by remember { mutableStateOf(false) }
            LaunchedEffect(protecao.ligadoSemConectar) {
                esperou = false
                if (protecao.ligadoSemConectar) {
                    delay(ESPERA_CONEXAO_MS)
                    esperou = true
                }
            }
            val verificando = protecao.ligadoSemConectar && !esperou
            LaunchedEffect(conferencias, verificando) {
                if (!protecao.ativa && !verificando) permissoesAbertas = true
            }
            TemaPausa(escuro) {
                Box(Modifier.fillMaxSize().background(LocalCores.current.fundo)) {
                    Telas(protecao, verificando, apps, servico?.estado ?: estadoGravado, escuro)
                }
            }
        }
    }

    @Composable
    private fun Telas(
        protecao: EstadoProtecao,
        verificando: Boolean,
        apps: List<AppInstalado>?,
        estado: Estado,
        escuro: Boolean,
    ) {
        val configuracao = estado.configuracao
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
        BackHandler(enabled = permissoesAbertas) { permissoesAbertas = false }
        when {
            permissoesAbertas -> TelaPermissoes(
                protecao = protecao,
                verificando = verificando,
                aoAbrirAjuste = { abrirAjuste(it) },
                aoAbrirInformacoes = { abrir(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, esteApp())) },
                aoConfirmar = {
                    EstadoProtecao.confirmar(this, it)
                    conferencias++
                },
                aoFechar = { permissoesAbertas = false },
            )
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
                    protecao = protecao,
                    verificando = verificando,
                    apps = ordenados,
                    estado = estado,
                    agora = relogio::agora,
                    temaEscuro = escuro,
                    aoTrocarTema = {
                        Aparencia.escolher(this, if (escuro) Tema.CLARO else Tema.ESCURO)
                        definirAbertura()
                    },
                    aoAlternar = { pacote, ligado -> enviar(Evento.Alternar(pacote, ligado)) },
                    aoAbrirPermissoes = { permissoesAbertas = true },
                    aoAbrirGerais = { ajustando = GERAIS },
                    aoAbrirApp = { ajustando = it },
                )
            }
        }
    }

    /**
     * O sistema desenha a tela de abertura antes de o app rodar: o tema dela precisa ficar definido desde já para a
     * próxima vez. Sem escolha, volta a valer o do manifesto, que segue o celular.
     */
    private fun definirAbertura() = splashScreen.setSplashScreenTheme(
        when (Aparencia.escolha) {
            Tema.CLARO -> R.style.Theme_Pausa_Claro
            Tema.ESCURO -> R.style.Theme_Pausa_Escuro
            null -> Resources.ID_NULL
        },
    )

    /** Ícones das barras do sistema e a cor que aparece onde a tela ainda não foi desenhada. */
    private fun vestirJanela() {
        enableEdgeToEdge(barras, barras)
        val escuro = Aparencia.escuro(resources.configuration.isNightModeActive)
        window.setBackgroundDrawable(ColorDrawable(Cores.de(escuro).fundo.toArgb()))
    }

    /** O tema é translúcido com o celular no escuro (values-night). Opaca, a tela não mantém a de baixo ativa. */
    override fun onEnterAnimationComplete() {
        super.onEnterAnimationComplete()
        setTranslucent(false)
    }

    override fun onStart() {
        super.onStart()
        // Apps podem ter sido instalados ou removidos com a tela fechada.
        aberturas++
        lerGravado()
    }

    override fun onResume() {
        super.onResume()
        Avisos.retirarResolvidos(this)
        conferencias++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == VER_PERMISSOES) permissoesAbertas = true
    }

    private fun abrirAjuste(item: Exigencia): Unit? = when (item) {
        Exigencia.ACESSIBILIDADE -> abrir(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        Exigencia.INICIO_AUTOMATICO -> abrir(InicioAutomatico.telaDoSistema())
        // Não há tela de ajuste: o cadeado fica no cartão do app.
        Exigencia.CADEADO -> ServicoPausa.instancia?.abrirRecentes()
        Exigencia.BATERIA -> pedirBateria()
        Exigencia.TELEFONE -> pedir(Manifest.permission.READ_PHONE_STATE)
        Exigencia.NOTIFICACOES -> pedir(Manifest.permission.POST_NOTIFICATIONS)
    }

    // A restrição do lint é uma política da Play Store, onde este app não é publicado.
    @SuppressLint("BatteryLife")
    private fun pedirBateria() {
        val pedido = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, esteApp())
        try {
            // No HyperOS, duas telas atendem ao pedido e o sistema perguntaria qual usar.
            startActivity(Intent(pedido).setPackage("com.miui.powerkeeper"))
        } catch (_: ActivityNotFoundException) {
            abrir(pedido)
        }
    }

    private fun pedir(permissao: String) {
        // Notificações só viraram permissão no Android 13; antes, e com só a categoria desligada, o ajuste é na tela.
        val podePedir = permissao != Manifest.permission.POST_NOTIFICATIONS ||
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        if (podePedir && checkSelfPermission(permissao) != PackageManager.PERMISSION_GRANTED) {
            permissaoPedida = permissao
            podiaExplicar = shouldShowRequestPermissionRationale(permissao)
            pedidoPermissao.launch(permissao)
        } else {
            abrirAjustesDe(permissao)
        }
    }

    private fun abrirAjustesDe(permissao: String) = abrir(
        if (permissao == Manifest.permission.POST_NOTIFICATIONS) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, esteApp())
        },
    )

    private fun esteApp() = Uri.fromParts("package", packageName, null)

    private fun abrir(tela: Intent) {
        try {
            startActivity(tela)
        } catch (e: ActivityNotFoundException) {
            Log.w("Pausa", "Tela do sistema ausente: ${tela.action}", e)
            // As informações do app existem em todo Android e levam a quase todos os ajustes.
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, esteApp()))
        }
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

    companion object {
        /** Não coincide com nenhum pacote. */
        private const val GERAIS = ""
        private const val ESPERA_CONEXAO_MS = 5_000L

        /** Só com o app na tela e enquanto faltar algo. */
        private const val RELEITURA_MS = 1_000L
        private const val VER_PERMISSOES = "io.github.gabrielsarmento97.pausa.VER_PERMISSOES"

        fun verPermissoes(contexto: Context) =
            Intent(contexto, MainActivity::class.java).setAction(VER_PERMISSOES)
    }
}
