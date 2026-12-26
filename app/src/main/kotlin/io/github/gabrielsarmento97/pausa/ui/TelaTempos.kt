package io.github.gabrielsarmento97.pausa.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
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
        titulo = "Tempos gerais",
        explicacao = "Valem para todos os apps sem tempos próprios.",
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
        explicacao = null,
        podeSalvar = usarGerais || campos.tempos != null,
        aoSalvar = { if (usarGerais) aoSalvar(null) else campos.tempos?.let(aoSalvar) },
        aoCancelar = aoCancelar,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(usarGerais, role = Role.Switch) { usarGerais = it }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Usar tempos gerais", style = MaterialTheme.typography.bodyLarge)
                Text(gerais.descricao(), style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = usarGerais, onCheckedChange = null)
        }
        if (!usarGerais) CamposTempos(campos)
    }
}

@Composable
private fun Formulario(
    titulo: String,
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
        Text(titulo, style = MaterialTheme.typography.headlineMedium)
        explicacao?.let { Text(it) }
        campos()
        Text(
            "A mudança vale a partir do próximo ciclo de cada app. O que já começou segue com os tempos antigos.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = aoSalvar, enabled = podeSalvar) { Text("Salvar") }
            OutlinedButton(onClick = aoCancelar) { Text("Cancelar") }
        }
    }
}

/** O texto digitado, que pode estar vazio ou fora da faixa. */
private class Campos(limite: MutableState<String>, cooldown: MutableState<String>) {
    var limite by limite
    var cooldown by cooldown

    val tempos: Tempos?
        get() {
            val limiteMin = Tempos.lerMinutos(limite, Tempos.FAIXA_LIMITE) ?: return null
            val cooldownMin = Tempos.lerMinutos(cooldown, Tempos.FAIXA_COOLDOWN) ?: return null
            return Tempos(limiteMin, cooldownMin)
        }
}

@Composable
private fun rememberCampos(iniciais: Tempos) = Campos(
    limite = rememberSaveable { mutableStateOf(iniciais.limiteMin.toString()) },
    cooldown = rememberSaveable { mutableStateOf(iniciais.cooldownMin.toString()) },
)

@Composable
private fun CamposTempos(campos: Campos) {
    CampoMinutos("Limite de uso", campos.limite, Tempos.FAIXA_LIMITE, ImeAction.Next) { campos.limite = it }
    CampoMinutos("Cooldown", campos.cooldown, Tempos.FAIXA_COOLDOWN, ImeAction.Done) { campos.cooldown = it }
}

@Composable
private fun CampoMinutos(
    nome: String,
    texto: String,
    faixa: IntRange,
    acao: ImeAction,
    aoMudar: (String) -> Unit,
) {
    val invalido = Tempos.lerMinutos(texto, faixa) == null
    OutlinedTextField(
        value = texto,
        onValueChange = aoMudar,
        label = { Text(nome) },
        suffix = { Text("min") },
        supportingText = {
            val limites = "de ${faixa.first} a ${faixa.last} minutos"
            Text(if (invalido) "Digite um número inteiro $limites" else limites.replaceFirstChar(Char::uppercase))
        },
        isError = invalido,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = acao),
        modifier = Modifier.fillMaxWidth(),
    )
}

fun Tempos.descricao() = "Uso de $limiteMin min, cooldown de $cooldownMin min"
