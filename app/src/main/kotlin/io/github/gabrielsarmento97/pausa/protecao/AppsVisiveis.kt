package io.github.gabrielsarmento97.pausa.protecao

import android.view.accessibility.AccessibilityWindowInfo

/** O que as janelas permitem concluir sobre os apps na tela (research.md, R1). */
sealed interface AppsVisiveis {
    data class Conhecidos(val pacotes: Set<String>) : AppsVisiveis

    /** Nenhuma janela de app, como no painel de notificações: vale o que se sabia antes. */
    data object SemApps : AppsVisiveis

    /** Há uma janela que o sistema ainda não identificou: vale o que se sabia antes, e é preciso ler de novo. */
    data object EmTransicao : AppsVisiveis

    companion object {
        /** Lê só o tipo e o pacote de cada janela, nunca o conteúdo dela. */
        fun ler(janelas: List<AccessibilityWindowInfo>): AppsVisiveis {
            val apps = janelas.filter {
                it.type == AccessibilityWindowInfo.TYPE_APPLICATION && !it.isInPictureInPictureMode
            }
            if (apps.isEmpty()) return SemApps
            val pacotes = apps.map { it.root?.packageName?.toString() ?: return EmTransicao }
            return Conhecidos(pacotes.toSet())
        }
    }
}
