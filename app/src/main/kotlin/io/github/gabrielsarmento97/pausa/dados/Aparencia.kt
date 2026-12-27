package io.github.gabrielsarmento97.pausa.dados

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

enum class Tema(val gravado: String) { CLARO("claro"), ESCURO("escuro") }

/** Nulo, ou seja, seguir o celular, para tudo o que não for um dos temas. */
internal fun interpretarTema(gravado: Any?): Tema? = Tema.entries.find { it.gravado == gravado }

/**
 * A escolha de tema, a mesma para as telas e o pop-up, que rodam no mesmo processo. Usar só na thread principal.
 *
 * O arquivo é separado porque [Repositorio.gravarConfiguracao] apaga o da configuração inteiro a cada gravação.
 */
object Aparencia {
    private const val TEMA = "tema"

    /** Nula até o primeiro toque no botão: o tema segue o do celular. */
    var escolha by mutableStateOf<Tema?>(null)
        private set

    /** Uma falha aqui não pode impedir o pop-up: na dúvida, vale o tema do celular. */
    fun carregar(contexto: Context) {
        escolha = try {
            interpretarTema(arquivo(contexto).all[TEMA])
        } catch (e: RuntimeException) {
            Log.e("Pausa", "Escolha de tema ignorada", e)
            null
        }
    }

    fun escolher(contexto: Context, tema: Tema) {
        escolha = tema
        arquivo(contexto).edit { putString(TEMA, tema.gravado) }
    }

    /** O tema a exibir, dado o do celular. */
    fun escuro(celularEscuro: Boolean) = when (escolha) {
        Tema.CLARO -> false
        Tema.ESCURO -> true
        null -> celularEscuro
    }

    private fun arquivo(contexto: Context) = contexto.getSharedPreferences("aparencia", Context.MODE_PRIVATE)
}
