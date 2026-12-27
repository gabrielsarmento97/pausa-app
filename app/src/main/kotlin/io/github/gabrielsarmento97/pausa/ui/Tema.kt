package io.github.gabrielsarmento97.pausa.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.gabrielsarmento97.pausa.R

/** O papel de cada cor está em contracts/interface.md da feature 003; os contrastes, em CoresTest. */
@Immutable
class Cores private constructor(
    val fundo: Color,
    val tinta: Color,
    val apagado: Color,
    val rosado: Color,
    val terracota: Color,
    val laranja: Color,
    val sobreTerracota: Color,
) {
    val areia = Color(0xFFEECD86)
    val verde = Color(0xFF79AD8C)

    /** Texto e desenhos sobre areia e verde, e fundo do alerta. */
    val contraste = Color(0xFF0A0A0A)
    val sobreContraste = Color(0xFFEDE8DC)

    companion object {
        /** A cor `fundo` se repete em res/values/colors.xml e res/values-night/colors.xml. */
        val Claras = Cores(
            fundo = Color(0xFFEDE8DC),
            tinta = Color(0xFF0A0A0A),
            apagado = Color(0xFF5A554A),
            rosado = Color(0xFFF6DDD0),
            terracota = Color(0xFFB95835),
            laranja = Color(0xFFB8621B),
            sobreTerracota = Color(0xFFFFFFFF),
        )
        val Escuras = Cores(
            fundo = Color(0xFF141310),
            tinta = Color(0xFFEDE8DC),
            apagado = Color(0xFFB8B2A4),
            rosado = Color(0xFF4A252B),
            terracota = Color(0xFFD06A45),
            laranja = Color(0xFFE18942),
            sobreTerracota = Color(0xFF0A0A0A),
        )
    }
}

val LocalCores = staticCompositionLocalOf { Cores.Claras }

/** Os estilos não trazem cor: quem a escolhe é [Texto]. */
@Immutable
class Letras {
    private val archivoBlack = FontFamily(Font(R.font.archivo_black))
    private val spaceGrotesk = FontFamily(
        Font(
            R.font.space_grotesk,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        ),
    )

    private fun forte(tamanho: Int) = TextStyle(fontFamily = archivoBlack, fontSize = tamanho.sp)

    private fun comum(tamanho: Int) =
        TextStyle(fontFamily = spaceGrotesk, fontWeight = FontWeight.Bold, fontSize = tamanho.sp)

    val logo = forte(28)
    val tituloTela = forte(28)
    val titulo = forte(18)
    val botao = forte(13)

    /** Espaçamento de -3 em 64, em `em` para acompanhar o tamanho quando o número precisa diminuir. */
    val numero = forte(64).copy(letterSpacing = (-3f / 64).em, fontFeatureSettings = TABULARES)

    val corpo = comum(16)
    val detalhe = comum(13)
    val rotulo = comum(12).copy(letterSpacing = 1.sp)

    /** Algarismos de mesma largura: na Space Grotesk comum, o texto andaria a cada segundo. */
    val tempo = detalhe.copy(fontFeatureSettings = TABULARES)

    private companion object {
        const val TABULARES = "tnum"
    }
}

/** As mesmas nos dois temas, então o valor inicial basta. */
val LocalLetras = staticCompositionLocalOf { Letras() }

private val MaterialClaro = lightColorScheme(primary = Color(0xFF1F5F5B))
private val MaterialEscuro = darkColorScheme(primary = Color(0xFF8AD0CA), onPrimary = Color(0xFF003734))

@Composable
fun TemaPausa(escuro: Boolean = isSystemInDarkTheme(), conteudo: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCores provides if (escuro) Cores.Escuras else Cores.Claras) {
        // Só até as telas antigas serem refeitas (T018 da feature 003).
        MaterialTheme(colorScheme = if (escuro) MaterialEscuro else MaterialClaro, content = conteudo)
    }
}
