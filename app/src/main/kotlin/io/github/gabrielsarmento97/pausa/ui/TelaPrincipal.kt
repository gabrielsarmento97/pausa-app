package io.github.gabrielsarmento97.pausa.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.gabrielsarmento97.pausa.R
import io.github.gabrielsarmento97.pausa.dados.AppInstalado
import io.github.gabrielsarmento97.pausa.dominio.AppLimitado
import io.github.gabrielsarmento97.pausa.dominio.Configuracao
import java.text.Normalizer

/** [apps] é nulo enquanto a lista carrega. */
@Composable
fun TelaPrincipal(
    servicoConectado: Boolean,
    apps: List<AppInstalado>?,
    configuracao: Configuracao,
    aoAlternar: (pacote: String, ligado: Boolean) -> Unit,
) {
    var busca by rememberSaveable { mutableStateOf("") }
    Column(Modifier.safeDrawingPadding().fillMaxSize()) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            if (!servicoConectado) {
                Text(
                    "Proteção inativa: ligue o Pausa nas configurações de acessibilidade.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            OutlinedTextField(
                value = busca,
                onValueChange = { busca = it },
                label = { Text("Buscar app") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (apps == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        } else {
            // A ordem só muda quando a lista é recarregada, para a linha não fugir do dedo ao ser ligada.
            val ordenados = remember(apps) { apps.sortedByDescending { configuracao.apps[it.pacote].marcado } }
            val encontrados = ordenados.filter { busca.simplificada() in it.nome.simplificada() }
            LazyColumn(Modifier.fillMaxSize()) {
                items(encontrados, key = { it.pacote }) { app ->
                    LinhaApp(app, configuracao.apps[app.pacote], aoAlternar)
                }
            }
        }
    }
}

@Composable
private fun LinhaApp(app: AppInstalado, limitado: AppLimitado?, aoAlternar: (String, Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(limitado.marcado, role = Role.Switch) { aoAlternar(app.pacote, it) }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(app.icone, contentDescription = null, Modifier.size(40.dp))
        Column(Modifier.weight(1f)) {
            Text(app.nome, style = MaterialTheme.typography.bodyLarge)
            if (limitado?.desligarAoFim == true) {
                Text(
                    "Será desligado ao fim do cooldown",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Switch(checked = limitado.marcado, onCheckedChange = null)
    }
}

/** O que a chave mostra: desligar durante o cooldown já aparece como desligado. */
private val AppLimitado?.marcado get() = this != null && ligado && !desligarAoFim

private fun String.simplificada() =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
