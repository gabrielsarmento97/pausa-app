package io.github.gabrielsarmento97.pausa.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Peças de contracts/interface.md, feature 003.
// As sombras são desenhadas fora da área da peça: quem a usa deixa a folga.

private val BORDA_CARTAO = 4.dp
private val BORDA = 3.dp
private val SOMBRA_CARTAO = 8.dp
private val SOMBRA_BOTAO = 4.dp
private val TOQUE_MINIMO = 48.dp

/** [leitura] é o que o leitor de tela recebe: o texto sem as maiúsculas ou, nos tempos, a forma por extenso. */
@Composable
fun Texto(
    texto: String,
    modifier: Modifier = Modifier,
    estilo: TextStyle = LocalLetras.current.corpo,
    cor: Color = LocalCores.current.tinta,
    maiusculas: Boolean = false,
    alinhamento: TextAlign = TextAlign.Unspecified,
    leitura: String = texto,
) {
    val exibido = if (maiusculas) texto.uppercase() else texto
    BasicText(
        exibido,
        if (exibido == leitura) {
            modifier
        } else {
            modifier.clearAndSetSemantics { text = AnnotatedString(leitura) }
        },
        style = estilo.merge(color = cor, textAlign = alinhamento),
    )
}

/** Tempo em destaque. Diminui o que for preciso para caber em uma linha. */
@Composable
fun Numero(texto: String, leitura: String, modifier: Modifier = Modifier, cor: Color = LocalCores.current.contraste) =
    BasicText(
        texto,
        modifier.clearAndSetSemantics { text = AnnotatedString(leitura) },
        style = LocalLetras.current.numero.merge(color = cor),
        softWrap = false,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 64.sp),
    )

/** Retângulo liso deslocado para baixo e para a direita, sem desfoque nem espaço reservado. */
fun Modifier.sombraDura(cor: Color, deslocamento: Dp, visivel: () -> Boolean = { true }) = drawBehind {
    // Sem o tamanho, o retângulo terminaria na borda da peça e ficaria todo escondido atrás dela.
    if (visivel()) drawRect(cor, Offset(deslocamento.toPx(), deslocamento.toPx()), size)
}

/** Ao ser apertada, a peça ocupa o lugar da sombra. A área de toque, que vem antes na cadeia, não se move. */
private fun Modifier.sombraQueAfunda(cor: Color, deslocamento: Dp, apertada: () -> Boolean) =
    sombraDura(cor, deslocamento) { !apertada() }.absoluteOffset {
        if (apertada()) IntOffset(deslocamento.roundToPx(), deslocamento.roundToPx()) else IntOffset.Zero
    }

/** Só é clicável com [aoTocar]; [acao] diz ao leitor de tela o que o toque faz. */
@Composable
fun Cartao(
    modifier: Modifier = Modifier,
    cor: Color = LocalCores.current.fundo,
    corSombra: Color = LocalCores.current.tinta,
    aoTocar: (() -> Unit)? = null,
    acao: String? = null,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    val toques = remember { MutableInteractionSource() }
    val apertado by toques.collectIsPressedAsState()
    val clicavel = if (aoTocar == null) {
        Modifier
    } else {
        Modifier.clickable(toques, indication = null, onClickLabel = acao, role = Role.Button, onClick = aoTocar)
    }
    Column(
        modifier
            .then(clicavel)
            .sombraQueAfunda(corSombra, SOMBRA_CARTAO) { apertado }
            .background(cor)
            .border(BORDA_CARTAO, LocalCores.current.tinta)
            .padding(BORDA_CARTAO + 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = conteudo,
    )
}

@Composable
fun BotaoPrincipal(
    texto: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    corSombra: Color = LocalCores.current.tinta,
) = Botao(texto, aoTocar, modifier, habilitado, LocalCores.current.areia, LocalCores.current.contraste, corSombra)

@Composable
fun BotaoSecundario(
    texto: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
) {
    val cores = LocalCores.current
    Botao(texto, aoTocar, modifier, habilitado, cores.fundo, cores.tinta, cores.tinta)
}

@Composable
private fun Botao(
    texto: String,
    aoTocar: () -> Unit,
    modifier: Modifier,
    habilitado: Boolean,
    cor: Color,
    corTexto: Color,
    corSombra: Color,
) {
    val cores = LocalCores.current
    val toques = remember { MutableInteractionSource() }
    val apertado by toques.collectIsPressedAsState()
    val forma = if (habilitado) {
        Modifier
            .sombraQueAfunda(corSombra, SOMBRA_BOTAO) { apertado }
            .background(cor)
            .border(BORDA, cores.tinta)
    } else {
        Modifier.background(cores.fundo).bordaTracejada(cores.apagado)
    }
    Box(
        modifier
            .clickable(toques, indication = null, enabled = habilitado, role = Role.Button, onClick = aoTocar)
            .then(forma)
            .defaultMinSize(TOQUE_MINIMO, TOQUE_MINIMO)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Texto(
            texto,
            estilo = LocalLetras.current.botao,
            cor = if (habilitado) corTexto else cores.apagado,
            maiusculas = true,
            alinhamento = TextAlign.Center,
        )
    }
}

/** Botão secundário quadrado; [descricao] diz ao leitor de tela o que o toque faz. */
@Composable
fun BotaoIcone(
    @DrawableRes icone: Int,
    descricao: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cores = LocalCores.current
    val toques = remember { MutableInteractionSource() }
    val apertado by toques.collectIsPressedAsState()
    Box(
        modifier
            .size(TOQUE_MINIMO)
            .clickable(toques, indication = null, role = Role.Button, onClick = aoTocar)
            .sombraQueAfunda(cores.tinta, SOMBRA_BOTAO) { apertado }
            .background(cores.fundo)
            .border(BORDA, cores.tinta),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icone), descricao, Modifier.size(24.dp), colorFilter = ColorFilter.tint(cores.tinta))
    }
}

private fun Modifier.bordaTracejada(cor: Color) = drawBehind {
    val largura = BORDA.toPx()
    val traco = 8.dp.toPx()
    drawRect(
        cor,
        // O traço é centrado na linha: sem o recuo, metade dele sairia da peça.
        topLeft = Offset(largura / 2, largura / 2),
        size = Size(size.width - largura, size.height - largura),
        style = Stroke(largura, pathEffect = PathEffect.dashPathEffect(floatArrayOf(traco, traco * 0.75f))),
    )
}

/** [inclinacao] em graus, de 2 a 4 para qualquer um dos lados; negativa sobe para a direita. */
@Composable
fun Etiqueta(
    texto: String,
    modifier: Modifier = Modifier,
    cor: Color = LocalCores.current.tinta,
    corTexto: Color = LocalCores.current.fundo,
    inclinacao: Float = 0f,
) = Texto(
    texto,
    modifier.rotate(inclinacao).background(cor).padding(horizontal = 8.dp, vertical = 3.dp),
    estilo = LocalLetras.current.rotulo,
    cor = corTexto,
    maiusculas = true,
)

/** Sem [aoMudar], é só o desenho, para linhas que já alternam ao toque e se descrevem ao leitor de tela. */
@Composable
fun Chave(ligada: Boolean, aoMudar: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    val cores = LocalCores.current
    val alternavel = if (aoMudar == null) {
        Modifier
    } else {
        Modifier
            .toggleable(
                ligada,
                interactionSource = null,
                indication = null,
                role = Role.Switch,
                onValueChange = aoMudar,
            )
            .defaultMinSize(TOQUE_MINIMO, TOQUE_MINIMO)
    }
    Box(modifier.then(alternavel), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(52.dp, 32.dp)
                .background(if (ligada) cores.verde else cores.fundo)
                .border(BORDA, cores.tinta)
                .padding(BORDA * 2),
            contentAlignment = if (ligada) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            if (ligada) {
                // Desenhado, porque nenhuma das duas fontes tem o "✓".
                Spacer(
                    Modifier.size(20.dp).background(cores.contraste).drawBehind {
                        val marca = Path().apply {
                            moveTo(size.width * 0.22f, size.height * 0.52f)
                            lineTo(size.width * 0.42f, size.height * 0.72f)
                            lineTo(size.width * 0.78f, size.height * 0.30f)
                        }
                        drawPath(marca, cores.verde, style = Stroke(BORDA.toPx()))
                    },
                )
            } else {
                Spacer(Modifier.size(20.dp).border(BORDA, cores.tinta))
            }
        }
    }
}

/** Campo de uma linha. [ajuda] fica abaixo dele e, com [invalido], é a mensagem de erro. */
@Composable
fun Campo(
    rotulo: String,
    texto: TextFieldState,
    modifier: Modifier = Modifier,
    sufixo: String? = null,
    ajuda: String? = null,
    invalido: Boolean = false,
    teclado: KeyboardOptions = KeyboardOptions.Default,
) {
    val cores = LocalCores.current
    val letras = LocalLetras.current
    val interacoes = remember { MutableInteractionSource() }
    val focado by interacoes.collectIsFocusedAsState()
    val corBorda = if (invalido) cores.terracota else cores.tinta
    val borda = if (invalido || focado) BORDA_CARTAO else BORDA
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CompositionLocalProvider(
            LocalTextSelectionColors provides TextSelectionColors(cores.tinta, cores.tinta.copy(alpha = 0.3f)),
        ) {
            BasicTextField(
                texto,
                // Junta rótulo e sufixo ao campo, para o leitor de tela dizer do que ele trata.
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    if (invalido) error(ajuda ?: "Valor inválido")
                },
                textStyle = letras.corpo.merge(color = cores.tinta),
                keyboardOptions = teclado,
                lineLimits = TextFieldLineLimits.SingleLine,
                interactionSource = interacoes,
                cursorBrush = SolidColor(cores.tinta),
                decorator = { digitado ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Texto(rotulo, estilo = letras.rotulo, maiusculas = true)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(cores.fundo)
                                .border(borda, corBorda)
                                .heightIn(min = TOQUE_MINIMO)
                                // Fixo, qualquer que seja a borda: ela muda de espessura sem deslocar o texto.
                                .padding(BORDA_CARTAO + 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f)) { digitado() }
                            sufixo?.let { Texto(it, cor = cores.apagado) }
                        }
                    }
                },
            )
        }
        if (ajuda != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (invalido) {
                    Etiqueta(
                        "!!",
                        Modifier.clearAndSetSemantics {},
                        cor = cores.terracota,
                        corTexto = cores.sobreTerracota,
                    )
                }
                Texto(
                    ajuda,
                    // Anunciada ao aparecer, sem esperar que o usuário volte ao campo.
                    if (invalido) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                    estilo = letras.detalhe,
                    cor = if (invalido) cores.tinta else cores.apagado,
                )
            }
        }
    }
}

/**
 * [parte] vai de 0 a 1 e só é lida ao desenhar, para o avanço não refazer a tela. Sem semântica: o leitor de tela a
 * ignora, porque os textos ao redor já dizem o mesmo.
 */
@Composable
fun Barra(
    parte: () -> Float,
    modifier: Modifier = Modifier,
    altura: Dp = 10.dp,
    cor: Color = LocalCores.current.laranja,
    trilho: Color = LocalCores.current.fundo,
    corBorda: Color = LocalCores.current.tinta,
) = Spacer(
    modifier
        .fillMaxWidth()
        .height(altura)
        .background(trilho)
        .drawBehind {
            val borda = BORDA.toPx()
            drawRect(
                cor,
                Offset(borda, borda),
                Size((size.width - 2 * borda) * parte().coerceIn(0f, 1f), size.height - 2 * borda),
            )
        }
        .border(BORDA, corBorda),
)
