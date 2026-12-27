package io.github.gabrielsarmento97.pausa.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.gabrielsarmento97.pausa.R
import io.github.gabrielsarmento97.pausa.dados.AppInstalado
import io.github.gabrielsarmento97.pausa.dominio.AppLimitado
import io.github.gabrielsarmento97.pausa.dominio.Estado
import io.github.gabrielsarmento97.pausa.dominio.Momento
import io.github.gabrielsarmento97.pausa.dominio.Motor
import io.github.gabrielsarmento97.pausa.dominio.Situacao
import io.github.gabrielsarmento97.pausa.dominio.ateMudarSegundo
import io.github.gabrielsarmento97.pausa.dominio.descreverRestante
import io.github.gabrielsarmento97.pausa.dominio.formatarRestante
import io.github.gabrielsarmento97.pausa.protecao.EstadoProtecao
import java.text.Normalizer
import kotlinx.coroutines.delay

/** [apps] é nulo enquanto a lista carrega e já vem na ordem em que deve aparecer. */
@Composable
fun TelaPrincipal(
    protecao: EstadoProtecao,
    verificando: Boolean,
    apps: List<AppInstalado>?,
    estado: Estado,
    agora: () -> Momento,
    aoAlternar: (pacote: String, ligado: Boolean) -> Unit,
    aoAbrirPermissoes: () -> Unit,
    aoAbrirGerais: () -> Unit,
    aoAbrirApp: (pacote: String) -> Unit,
) {
    var busca by rememberSaveable { mutableStateOf("") }
    Column(Modifier.safeDrawingPadding().fillMaxSize()) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            SituacaoProtecao(protecao, verificando, aoAbrirPermissoes)
            OutlinedCard(onClick = aoAbrirGerais, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Tempos gerais", style = MaterialTheme.typography.bodyLarge)
                    Text(estado.configuracao.gerais.descricao(), style = MaterialTheme.typography.bodySmall)
                }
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
            val encontrados = apps.filter { busca.simplificada() in it.nome.simplificada() }
            LazyColumn(Modifier.fillMaxSize()) {
                items(encontrados, key = { it.pacote }) { app ->
                    LinhaApp(app, estado, agora, aoAlternar, aoAbrirApp)
                }
            }
        }
    }
}

@Composable
private fun SituacaoProtecao(protecao: EstadoProtecao, verificando: Boolean, aoCorrigir: () -> Unit) {
    when {
        protecao.ativa -> Text("Proteção ativa", color = MaterialTheme.colorScheme.primary)
        verificando -> Text("Verificando a proteção…")
        else -> Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(MaterialTheme.colorScheme.errorContainer),
        ) {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                Text("Proteção inativa", style = MaterialTheme.typography.titleMedium)
                Text("Falta: ${protecao.faltam.joinToString { it.nome }}")
                Button(onClick = aoCorrigir) { Text("Corrigir") }
            }
        }
    }
}

@Composable
private fun LinhaApp(
    app: AppInstalado,
    estado: Estado,
    agora: () -> Momento,
    aoAlternar: (String, Boolean) -> Unit,
    aoAbrir: (String) -> Unit,
) {
    val configuracao = estado.configuracao
    val limitado = configuracao.apps[app.pacote]
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Ajustar os tempos") { aoAbrir(app.pacote) }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(app.icone, contentDescription = null, Modifier.size(40.dp))
        Column(Modifier.weight(1f)) {
            Text(app.nome, style = MaterialTheme.typography.bodyLarge)
            Text(
                configuracao.temposDe(app.pacote).descricao() + if (limitado?.tempos != null) " (próprios)" else "",
                style = MaterialTheme.typography.bodySmall,
            )
            if (limitado?.ligado == true) SituacaoDoApp(limitado, estado, agora)
        }
        Switch(
            checked = limitado.marcado,
            onCheckedChange = { aoAlternar(app.pacote, it) },
            Modifier.semantics { contentDescription = "Limitar ${app.nome}" },
        )
    }
}

/** Guarda o próprio instante, para só este trecho ser redesenhado a cada segundo. */
@Composable
private fun SituacaoDoApp(app: AppLimitado, estado: Estado, agora: () -> Momento) {
    var instante by remember(estado) { mutableStateOf(agora()) }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(ciclo, estado, app.pacote) {
        // Para com a lista fora da vista ou a tela apagada e relê assim que ela volta.
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                instante = agora()
                val correndoMs = Motor.situacao(estado, app.pacote, instante)?.correndoMs ?: break
                delay(ateMudarSegundo(correndoMs))
            }
        }
    }
    val situacao = Motor.situacao(estado, app.pacote, instante)
    when (situacao) {
        is Situacao.SemUso -> {
            LinhaTempo("Uso restante:", situacao.restanteMs)
            LinhaTexto("Sem uso contado")
        }
        is Situacao.EmUso -> {
            LinhaTempo("Uso restante:", situacao.restanteMs)
            LinhaTexto("Em uso agora")
        }
        is Situacao.Pausado -> {
            LinhaTempo("Uso restante:", situacao.restanteMs)
            LinhaTempo("Uso se renovará em", situacao.zeraEmMs)
        }
        is Situacao.EmCooldown -> {
            LinhaTexto("Em pausa")
            LinhaTempo("Liberado em", situacao.liberaEmMs)
        }
        null -> Unit
    }
    // Sem o serviço, ninguém desmarca `desligarAoFim` quando o cooldown termina.
    if (app.desligarAoFim && situacao is Situacao.EmCooldown) {
        Text(
            "Será desligado ao fim da pausa",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun LinhaTexto(texto: String) = Text(texto, style = MaterialTheme.typography.bodySmall)

@Composable
private fun LinhaTempo(rotulo: String, ms: Long) = Text(
    "$rotulo ${formatarRestante(ms)}",
    // Troca o texto lido, e não a descrição: ela esconderia do leitor os outros textos da linha.
    Modifier.clearAndSetSemantics { text = AnnotatedString("$rotulo ${descreverRestante(ms)}") },
    style = MaterialTheme.typography.bodySmall,
)

/** O que a chave mostra: desligar durante o cooldown já aparece como desligado. */
val AppLimitado?.marcado get() = this != null && ligado && !desligarAoFim

private fun String.simplificada() =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
