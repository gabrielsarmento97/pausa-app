package io.github.gabrielsarmento97.pausa.protecao

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import android.util.Log

/** Ajuste "Início automático" do HyperOS, sem o qual o serviço não volta após uma queda (research.md, R3). */
enum class InicioAutomatico {
    LIGADO,
    DESLIGADO,

    /** O aparelho não tem o ajuste ou não permite lê-lo. */
    DESCONHECIDO;

    companion object {
        private const val OPERACAO = 10008

        /** Não há API oficial: a operação só existe no HyperOS e o método que a consulta é interno do Android. */
        fun ler(contexto: Context): InicioAutomatico = try {
            val modo = AppOpsManager::class.java
                .getMethod("checkOpNoThrow", Int::class.java, Int::class.java, String::class.java)
                .invoke(
                    contexto.getSystemService(AppOpsManager::class.java),
                    OPERACAO,
                    Process.myUid(),
                    contexto.packageName,
                )
            when (modo) {
                AppOpsManager.MODE_ALLOWED -> LIGADO
                AppOpsManager.MODE_IGNORED, AppOpsManager.MODE_ERRORED -> DESLIGADO
                else -> DESCONHECIDO
            }
        } catch (e: ReflectiveOperationException) {
            Log.w("Pausa", "Início automático não pôde ser lido", e)
            DESCONHECIDO
        }
    }
}
