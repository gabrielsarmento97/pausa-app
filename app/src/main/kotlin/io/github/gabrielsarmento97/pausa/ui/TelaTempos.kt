package io.github.gabrielsarmento97.pausa.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.gabrielsarmento97.pausa.dominio.Tempos

@Composable
fun TelaTemposGerais(gerais: Tempos, aoSalvar: (Tempos) -> Unit, aoCancelar: () -> Unit) {
    val campos = rememberCampos(gerais)
    Formulario(
        titulo = "Configuração global",
        tituloEmMaiusculas = true,
        explicacao = "Vale para todos os apps sem configuração própria.",
        podeSalvar = campos.tempos != null,
        aoSalvar = { campos.tempos?.let(aoSalvar) },
        aoCancelar = aoCancelar,
    ) {
        CamposTempos(campos)
    }
}

/** [proprios] é nulo quando o app segue os gerais; [aoSalvar] recebe nulo para voltar a segui-los. */
@Composable
fun TelaTemposDoApp(
    nome: String,
    gerais: Tempos,
    proprios: Tempos?,
    aoSalvar: (Tempos?) -> Unit,
    aoCancelar: () -> Unit,
) {
    var usarGerais by rememberSaveable { mutableStateOf(proprios == null) }
    val campos = rememberCampos(proprios ?: gerais)
    Formulario(
        titulo = nome,
        tituloEmMaiusculas = false,
        explicacao = null,
        podeSalvar = usarGerais || campos.tempos != null,
        aoSalvar = { if (usarGerais) aoSalvar(null) else campos.tempos?.let(aoSalvar) },
        aoCancelar = aoCancelar,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(
                    usarGerais,
                    interactionSource = null,
                    indication = null,
                    role = Role.Switch,
                    onValueChange = { usarGerais = it },
                )
                .heightIn(min = 48.dp)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Texto("Usar configuração global")
                Texto(gerais.descricao(), estilo = LocalLetras.current.detalhe, cor = LocalCores.current.apagado)
            }
            Chave(ligada = usarGerais, aoMudar = null)
        }
        if (!usarGerais) CamposTempos(campos)
    }
}

@Composable
private fun Formulario(
    titulo: String,
    tituloEmMaiusculas: Boolean,
    explicacao: String?,
    podeSalvar: Boolean,
    aoSalvar: () -> Unit,
    aoCancelar: () -> Unit,
    campos: @Composable () -> Unit,
) {
    Column(
        Modifier
            .safeDrawingPadding()
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Texto(titulo, estilo = LocalLetras.current.tituloTela, maiusculas = tituloEmMaiusculas)
        explicacao?.let { Texto(it) }
        campos()
        Texto(
            "A mudança vale a partir do próximo ciclo de cada app. O que já começou segue com os tempos antigos.",
            estilo = LocalLetras.current.detalhe,
        )
        // Com a fonte do sistema grande, os dois podem não caber lado a lado.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BotaoPrincipal("Salvar", aoSalvar, habilitado = podeSalvar)
            BotaoSecundario("Cancelar", aoCancelar)
        }
    }
}

/** O texto digitado, que pode estar vazio ou fora da faixa. */
private class Campos(val limite: TextFieldState, val cooldown: TextFieldState) {
    val tempos: Tempos?
        get() {
            val limiteMin = Tempos.lerMinutos(limite.text.toString(), Tempos.FAIXA_LIMITE) ?: return null
            val cooldownMin = Tempos.lerMinutos(cooldown.text.toString(), Tempos.FAIXA_COOLDOWN) ?: return null
            return Tempos(limiteMin, cooldownMin)
        }
}

@Composable
private fun rememberCampos(iniciais: Tempos) = Campos(
    limite = rememberTextFieldState(iniciais.limiteMin.toString()),
    cooldown = rememberTextFieldState(iniciais.cooldownMin.toString()),
)

@Composable
private fun CamposTempos(campos: Campos) {
    CampoMinutos("Limite de uso", campos.limite, Tempos.FAIXA_LIMITE, ImeAction.Next)
    CampoMinutos("Pausa", campos.cooldown, Tempos.FAIXA_COOLDOWN, ImeAction.Done)
}

@Composable
private fun CampoMinutos(nome: String, texto: TextFieldState, faixa: IntRange, acao: ImeAction) {
    val invalido = Tempos.lerMinutos(texto.text.toString(), faixa) == null
    val limites = "de ${faixa.first} a ${faixa.last} minutos"
    Campo(
        nome,
        texto,
        Modifier.fillMaxWidth(),
        sufixo = "min",
        ajuda = if (invalido) "Digite um número inteiro $limites" else limites.replaceFirstChar(Char::uppercase),
        invalido = invalido,
        teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = acao),
    )
}

fun Tempos.descricao() = "Uso de $limiteMin min, pausa de $cooldownMin min"
