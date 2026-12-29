package io.github.gabrielsarmento97.pausa.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.gabrielsarmento97.pausa.protecao.EstadoProtecao
import io.github.gabrielsarmento97.pausa.protecao.Exigencia

/** Espaço da sombra, para o que vem abaixo não encostar nela. */
private val FOLGA_BOTAO = Modifier.padding(bottom = 4.dp)

@Composable
fun TelaPermissoes(
    protecao: EstadoProtecao,
    verificando: Boolean,
    aoAbrirAjuste: (Exigencia) -> Unit,
    aoAbrirInformacoes: () -> Unit,
    aoConfirmar: (Exigencia) -> Unit,
    aoFechar: () -> Unit,
) {
    val cores = LocalCores.current
    Column(
        Modifier
            .safeDrawingPadding()
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        // Inclui a folga das sombras dos cartões.
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Texto("Permissões", estilo = LocalLetras.current.tituloTela, maiusculas = true)
        Texto(
            if (protecao.ativa) {
                "Tudo pronto. A proteção está ativa."
            } else {
                "O Pausa precisa destes itens para limitar os apps sem falhar."
            },
        )
        protecao.exigencias.forEach { item ->
            val falta = item in protecao.faltam
            val conferindo = item == Exigencia.ACESSIBILIDADE && verificando
            Item(
                nome = item.nome,
                motivo = item.motivo(),
                situacao = when {
                    !falta -> "Concedido"
                    conferindo -> "Verificando…"
                    item == Exigencia.ACESSIBILIDADE && protecao.ligadoSemConectar -> "Ligado, mas parado"
                    item in protecao.ilegiveis -> "Não foi possível verificar"
                    else -> "Falta conceder"
                },
                corSituacao = when {
                    !falta -> cores.verde
                    conferindo -> cores.tinta
                    else -> cores.terracota
                },
                corTextoSituacao = when {
                    !falta -> cores.contraste
                    conferindo -> cores.fundo
                    else -> cores.sobreTerracota
                },
                falta = falta,
            ) {
                when (item) {
                    Exigencia.ACESSIBILIDADE -> if (!verificando) {
                        AjudaAcessibilidade(protecao.ligadoSemConectar, aoAbrirInformacoes)
                    }
                    Exigencia.INICIO_AUTOMATICO -> Texto("Na lista que abrir, ligue o Pausa.")
                    Exigencia.CADEADO -> Texto("Nos recentes, segure o cartão do Pausa e toque no cadeado.")
                    Exigencia.BATERIA -> Texto("Se abrir uma lista de opções, escolha \"Nenhuma restrição\".")
                    Exigencia.TELEFONE -> Texto(
                        "O sistema vai falar em gerenciar e fazer chamadas, mas o Pausa só verifica se há uma ligação.",
                    )
                    Exigencia.NOTIFICACOES -> Unit
                }
                // É o serviço que abre os recentes.
                if (item != Exigencia.CADEADO || Exigencia.ACESSIBILIDADE !in protecao.faltam) {
                    BotaoPrincipal(item.acao(), { aoAbrirAjuste(item) }, FOLGA_BOTAO)
                }
                if (item in protecao.ilegiveis) {
                    BotaoSecundario("Já liguei", { aoConfirmar(item) }, FOLGA_BOTAO)
                }
            }
        }
        if (protecao.ativa) BotaoPrincipal("Continuar", aoFechar) else BotaoSecundario("Agora não", aoFechar)
    }
}

/** [corrigir] só aparece enquanto o item falta. */
@Composable
private fun Item(
    nome: String,
    motivo: String,
    situacao: String,
    corSituacao: Color,
    corTextoSituacao: Color,
    falta: Boolean,
    corrigir: @Composable () -> Unit,
) {
    Cartao(Modifier.fillMaxWidth()) {
        Texto(nome, estilo = LocalLetras.current.titulo, maiusculas = true)
        Texto(motivo)
        Etiqueta(situacao, cor = corSituacao, corTexto = corTextoSituacao)
        if (falta) corrigir()
    }
}

@Composable
private fun AjudaAcessibilidade(ligadoSemConectar: Boolean, aoAbrirInformacoes: () -> Unit) {
    if (ligadoSemConectar) {
        Texto("O sistema encerrou o Pausa e não o religou. Desligue e ligue o Pausa na acessibilidade.")
        return
    }
    Texto("Procure o Pausa entre os apps instalados ou baixados e ligue-o.")
    // Desde o Android 13, apps instalados por arquivo começam com a acessibilidade bloqueada (research.md, R8).
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Texto(
            "Se o sistema disser que a configuração é restrita, abra as informações do app, permita as " +
                "configurações restritas (pode estar no menu de três pontos) e tente de novo.",
            estilo = LocalLetras.current.detalhe,
        )
        BotaoSecundario("Abrir informações do app", aoAbrirInformacoes, FOLGA_BOTAO)
    }
}

private fun Exigencia.motivo() = when (this) {
    Exigencia.ACESSIBILIDADE ->
        "Para saber qual app está aberto e mostrar o aviso quando o tempo acabar. O conteúdo das telas não é lido."
    Exigencia.INICIO_AUTOMATICO -> "Para o Pausa voltar sozinho se o sistema o encerrar."
    Exigencia.CADEADO -> "Para a proteção não parar quando você limpar os apps recentes."
    Exigencia.BATERIA -> "Para o Pausa não ser encerrado em segundo plano."
    Exigencia.TELEFONE ->
        "Para o Pausa sair da frente quando você receber uma ligação. O número e o contato não são lidos."
    Exigencia.NOTIFICACOES -> "Para avisar se a proteção parar."
}

private fun Exigencia.acao() = when (this) {
    Exigencia.ACESSIBILIDADE -> "Abrir acessibilidade"
    Exigencia.INICIO_AUTOMATICO -> "Abrir início automático"
    Exigencia.CADEADO -> "Abrir recentes"
    Exigencia.BATERIA -> "Liberar bateria"
    Exigencia.TELEFONE -> "Permitir telefone"
    Exigencia.NOTIFICACOES -> "Permitir notificações"
}
