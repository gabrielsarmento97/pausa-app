package io.github.gabrielsarmento97.pausa.ui

import android.animation.ValueAnimator
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.gabrielsarmento97.pausa.R
import io.github.gabrielsarmento97.pausa.dados.AppInstalado
import io.github.gabrielsarmento97.pausa.dominio.AppLimitado
import io.github.gabrielsarmento97.pausa.dominio.Destaque
import io.github.gabrielsarmento97.pausa.dominio.Estado
import io.github.gabrielsarmento97.pausa.dominio.Momento
import io.github.gabrielsarmento97.pausa.dominio.Motor
import io.github.gabrielsarmento97.pausa.dominio.Situacao
import io.github.gabrielsarmento97.pausa.dominio.descreverRestante
import io.github.gabrielsarmento97.pausa.dominio.formatarRestante
import io.github.gabrielsarmento97.pausa.dominio.segundosMostrados
import io.github.gabrielsarmento97.pausa.protecao.EstadoProtecao
import java.text.Normalizer
import kotlinx.coroutines.delay

private val BORDA_LISTA = 4.dp
private val DIVISORIA = 3.dp
private val SOMBRA_LISTA = 8.dp
private val ENTRE_SECOES = 20.dp

/** [apps] é nulo enquanto a lista carrega e já vem na ordem em que deve aparecer. */
@Composable
fun TelaPrincipal(
    protecao: EstadoProtecao,
    verificando: Boolean,
    apps: List<AppInstalado>?,
    estado: Estado,
    agora: () -> Momento,
    temaEscuro: Boolean,
    aoTrocarTema: () -> Unit,
    aoAlternar: (pacote: String, ligado: Boolean) -> Unit,
    aoAbrirPermissoes: () -> Unit,
    aoAbrirGerais: () -> Unit,
    aoAbrirApp: (pacote: String) -> Unit,
) {
    val busca = rememberTextFieldState()
    val procurado = busca.text.toString()
    val encontrados = remember(apps, procurado) {
        apps.orEmpty().filter { procurado.simplificada() in it.nome.simplificada() }
    }
    val instante = rememberInstante(estado, apps, agora)
    val destaque = remember(estado, apps, instante) {
        // Todos os apps, inclusive os que a busca escondeu.
        val pacotes = apps.orEmpty().map { it.pacote }
        derivedStateOf { Motor.proximaLiberacao(estado, pacotes, instante()) }
    }
    // Separado, para a lista só ser refeita quando o destaque aparece ou some.
    val haDestaque by remember(destaque) { derivedStateOf { destaque.value != null } }
    // As chaves mantêm a posição quando algo aparece ou some mais acima. Os dois-pontos não existem em nome de pacote.
    LazyColumn(
        Modifier.safeDrawingPadding().fillMaxSize(),
        // À direita e embaixo, inclui a folga das sombras.
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 24.dp, bottom = 24.dp),
    ) {
        item("secao:cabecalho") { Cabecalho(temaEscuro, aoTrocarTema, Modifier.padding(bottom = ENTRE_SECOES)) }
        item("secao:protecao") {
            SituacaoProtecao(protecao, verificando, aoAbrirPermissoes, Modifier.padding(bottom = ENTRE_SECOES))
        }
        if (haDestaque) {
            item("secao:destaque") {
                CartaoDestaque(
                    destaque,
                    nomeDe = { pacote -> apps.orEmpty().first { it.pacote == pacote }.nome },
                    Modifier.padding(bottom = ENTRE_SECOES + SOMBRA_LISTA),
                )
            }
        }
        item("secao:gerais") {
            Cartao(
                Modifier.padding(bottom = ENTRE_SECOES + SOMBRA_LISTA).fillMaxWidth(),
                aoTocar = aoAbrirGerais,
            ) {
                Texto("Configuração global", estilo = LocalLetras.current.titulo, maiusculas = true)
                Texto(estado.configuracao.gerais.descricao(), estilo = LocalLetras.current.detalhe)
            }
        }
        item("secao:busca") { Campo("Buscar app", busca, Modifier.padding(bottom = ENTRE_SECOES)) }
        item("secao:titulo") {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Texto("Apps", estilo = LocalLetras.current.titulo, maiusculas = true)
                if (apps != null) Etiqueta("${apps.count { estado.limitado(it.pacote) }} com limite")
            }
        }
        if (apps == null) {
            item("secao:carregando") { Etiqueta("Carregando apps…") }
        } else {
            itemsIndexed(encontrados, key = { _, app -> app.pacote }, contentType = { _, _ -> "app" }) { i, app ->
                LinhaApp(
                    app,
                    estado,
                    instante,
                    aoAlternar,
                    aoAbrirApp,
                    primeira = i == 0,
                    ultima = i == encontrados.lastIndex,
                )
            }
        }
    }
}

/**
 * O relógio único da tela, para o mesmo tempo nunca aparecer diferente em dois lugares. Anda quando muda o segundo de
 * algum dos [apps], mesmo dos que a busca escondeu. É lido por função, para só quem a chama ser redesenhado.
 */
@Composable
private fun rememberInstante(estado: Estado, apps: List<AppInstalado>?, agora: () -> Momento): () -> Momento {
    val instante = remember(estado) { mutableStateOf(agora()) }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(ciclo, estado, apps) {
        val pacotes = apps.orEmpty().map { it.pacote }
        // Para com a tela apagada ou fora da vista e relê assim que ela volta.
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val lido = agora()
                instante.value = lido
                delay(Motor.proximaMudancaMs(estado, pacotes, lido) ?: break)
            }
        }
    }
    return remember(instante) { { instante.value } }
}

@Composable
private fun Cabecalho(temaEscuro: Boolean, aoTrocarTema: () -> Unit, modifier: Modifier) = Column(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Com fonte grande, quem perde espaço é o nome, e não o botão.
        Row(Modifier.weight(1f)) {
            Texto(stringResource(R.string.app_name), estilo = LocalLetras.current.logo, maiusculas = true)
            Texto(
                "//",
                Modifier.clearAndSetSemantics {},
                estilo = LocalLetras.current.logo,
                cor = LocalCores.current.terracota,
            )
        }
        BotaoIcone(
            icone = if (temaEscuro) R.drawable.ic_sol else R.drawable.ic_lua,
            descricao = if (temaEscuro) "Mudar para o tema claro" else "Mudar para o tema escuro",
            aoTocar = aoTrocarTema,
        )
    }
    Spacer(Modifier.padding(top = 12.dp).fillMaxWidth().height(4.dp).background(LocalCores.current.tinta))
}

@Composable
private fun SituacaoProtecao(
    protecao: EstadoProtecao,
    verificando: Boolean,
    aoCorrigir: () -> Unit,
    modifier: Modifier,
) {
    val cores = LocalCores.current
    when {
        protecao.ativa ->
            Etiqueta("Proteção ativa", modifier, cor = cores.verde, corTexto = cores.contraste, inclinacao = -2f)
        verificando -> Etiqueta("Verificando a proteção…", modifier, inclinacao = -2f)
        else -> Cartao(
            modifier.padding(bottom = SOMBRA_LISTA).fillMaxWidth(),
            cor = cores.contraste,
            corSombra = cores.terracota,
        ) {
            Etiqueta(
                "!!",
                Modifier.clearAndSetSemantics {},
                cor = cores.terracota,
                corTexto = cores.sobreTerracota,
            )
            Texto(
                "Proteção inativa",
                estilo = LocalLetras.current.titulo,
                cor = cores.sobreContraste,
                maiusculas = true,
            )
            Texto("Falta: ${protecao.faltam.joinToString { it.nome }}", cor = cores.sobreContraste)
            // A sombra na cor da tinta sumiria sobre o cartão no tema claro.
            BotaoPrincipal(
                "Corrigir",
                aoCorrigir,
                Modifier.padding(top = 4.dp, bottom = 4.dp),
                corSombra = cores.sobreContraste,
            )
        }
    }
}

/** Recebe o estado, e não o valor, para só este cartão ser redesenhado a cada segundo. */
@Composable
private fun CartaoDestaque(destaque: State<Destaque?>, nomeDe: (pacote: String) -> String, modifier: Modifier) {
    val atual = destaque.value ?: return
    val cores = LocalCores.current
    val letras = LocalLetras.current
    // Um só bloco para o leitor de tela, que junta os textos na ordem em que aparecem.
    Cartao(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, cor = cores.areia) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Pisca com o relógio da tela, sem animação própria, e por isso para junto com ele.
            val aceso = segundosMostrados(atual.restanteMs) % 2 == 0L || !ValueAnimator.areAnimatorsEnabled()
            Spacer(
                Modifier
                    .size(16.dp)
                    .background(if (aceso) cores.terracota else cores.areia)
                    .border(3.dp, cores.contraste),
            )
            Texto("Próxima liberação", estilo = letras.rotulo, cor = cores.contraste, maiusculas = true)
        }
        Texto(nomeDe(atual.pacote), estilo = letras.titulo, cor = cores.contraste)
        Numero(formatarRestante(atual.restanteMs), "Liberado em ${descreverRestante(atual.restanteMs)}")
        Barra(
            parte = { atual.fracao },
            altura = 22.dp,
            cor = cores.contraste,
            trilho = cores.sobreContraste,
            corBorda = cores.contraste,
        )
        // Com fonte grande, a segunda legenda passa para a linha de baixo.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Legenda(atual.passadoMs, "passados")
            Legenda(atual.totalMs, "no total")
        }
    }
}

@Composable
private fun Legenda(ms: Long, complemento: String) = Texto(
    "${formatarRestante(ms)} $complemento",
    estilo = LocalLetras.current.tempo,
    cor = LocalCores.current.contraste,
    leitura = "${descreverRestante(ms)} $complemento",
)

@Composable
private fun LinhaApp(
    app: AppInstalado,
    estado: Estado,
    instante: () -> Momento,
    aoAlternar: (String, Boolean) -> Unit,
    aoAbrir: (String) -> Unit,
    primeira: Boolean,
    ultima: Boolean,
) {
    val cores = LocalCores.current
    val letras = LocalLetras.current
    val configuracao = estado.configuracao
    val limitado = configuracao.apps[app.pacote]
    val situacao = remember(estado, app.pacote, instante) {
        derivedStateOf { if (estado.limitado(app.pacote)) Motor.situacao(estado, app.pacote, instante()) else null }
    }
    // Separado, para a linha inteira só ser refeita quando a pausa começa ou termina.
    val emPausa by remember(situacao) { derivedStateOf { situacao.value is Situacao.EmCooldown } }
    val toques = remember { MutableInteractionSource() }
    val apertada by toques.collectIsPressedAsState()
    val fundo = if (emPausa) cores.rosado else cores.fundo
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(toques, indication = null, onClickLabel = "Ajustar os tempos") { aoAbrir(app.pacote) }
            .fatiaDeCartao(
                fundo = if (apertada) cores.tinta.copy(alpha = 0.15f).compositeOver(fundo) else fundo,
                tinta = cores.tinta,
                primeira = primeira,
                ultima = ultima,
            )
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            app.icone,
            contentDescription = null,
            Modifier
                .size(44.dp)
                .sombraDura(cores.tinta, 3.dp)
                .background(cores.fundo)
                .border(3.dp, cores.tinta)
                .padding(3.dp),
        )
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Texto(app.nome)
            Texto(
                configuracao.temposDe(app.pacote).descricao() +
                    if (limitado?.tempos != null) " (config. própria)" else " (config. global)",
                estilo = letras.detalhe,
                cor = cores.apagado,
            )
            if (limitado?.ligado == true) {
                SituacaoDoApp(situacao)
                Barra(
                    parte = { situacao.value?.parteUsada ?: 0f },
                    Modifier.padding(top = 4.dp),
                    cor = if (emPausa) cores.terracota else cores.laranja,
                )
                // Sem o serviço, ninguém desmarca `desligarAoFim` quando o cooldown termina.
                if (limitado.desligarAoFim && emPausa) {
                    Texto("Será desligado ao fim da pausa", estilo = letras.detalhe)
                }
            }
        }
        Chave(
            ligada = limitado.marcado,
            aoMudar = { aoAlternar(app.pacote, it) },
            Modifier.semantics { contentDescription = "Limitar ${app.nome}" },
        )
    }
}

/**
 * Um pedaço do cartão da lista, que não pode ser uma peça só porque as linhas são itens separados: cada uma traz os
 * lados e a divisória, e as das pontas fecham a borda e a sombra. Reserva o espaço das bordas, mas não o da sombra.
 */
private fun Modifier.fatiaDeCartao(fundo: Color, tinta: Color, primeira: Boolean, ultima: Boolean): Modifier {
    val acima = if (primeira) BORDA_LISTA else 0.dp
    val abaixo = if (ultima) BORDA_LISTA else DIVISORIA
    return drawBehind {
        val sombra = SOMBRA_LISTA.toPx()
        val inicio = if (primeira) sombra else 0f
        val fim = size.height + if (ultima) sombra else 0f
        drawRect(tinta, Offset(sombra, inicio), Size(size.width, fim - inicio))
        drawRect(tinta)
        val lado = BORDA_LISTA.toPx()
        drawRect(
            fundo,
            Offset(lado, acima.toPx()),
            Size(size.width - 2 * lado, size.height - acima.toPx() - abaixo.toPx()),
        )
    }.padding(start = BORDA_LISTA, top = acima, end = BORDA_LISTA, bottom = abaixo)
}

/** Recebe o estado, e não o valor, para só este trecho ser redesenhado a cada segundo. */
@Composable
private fun SituacaoDoApp(situacao: State<Situacao?>) {
    when (val atual = situacao.value) {
        is Situacao.SemUso -> {
            LinhaTempo("Uso restante:", atual.restanteMs)
            LinhaTexto("Sem uso contado")
        }
        is Situacao.EmUso -> {
            LinhaTempo("Uso restante:", atual.restanteMs)
            LinhaTexto("Em uso agora")
        }
        is Situacao.Pausado -> {
            LinhaTempo("Uso restante:", atual.restanteMs)
            LinhaTempo("Uso se renovará em", atual.zeraEmMs)
        }
        is Situacao.EmCooldown -> {
            SeloEmPausa()
            LinhaTempo("Liberado em", atual.liberaEmMs)
        }
        null -> Unit
    }
}

/** Ocupa a altura de uma linha de texto e sobra para fora dela, para a linha do app não mudar de tamanho. */
@Composable
private fun SeloEmPausa() = Box(Modifier.fillMaxWidth()) {
    Texto(" ", Modifier.clearAndSetSemantics {}, estilo = LocalLetras.current.tempo)
    Etiqueta(
        "Em pausa",
        Modifier.matchParentSize().wrapContentSize(Alignment.CenterStart, unbounded = true),
        cor = LocalCores.current.terracota,
        corTexto = LocalCores.current.sobreTerracota,
        inclinacao = -2f,
    )
}

@Composable
private fun LinhaTexto(texto: String) = Texto(texto, estilo = LocalLetras.current.tempo)

@Composable
private fun LinhaTempo(rotulo: String, ms: Long) = Texto(
    "$rotulo ${formatarRestante(ms)}",
    estilo = LocalLetras.current.tempo,
    leitura = "$rotulo ${descreverRestante(ms)}",
)

/** O que a chave mostra: desligar durante o cooldown já aparece como desligado. */
val AppLimitado?.marcado get() = this != null && ligado && !desligarAoFim

private fun String.simplificada() =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
