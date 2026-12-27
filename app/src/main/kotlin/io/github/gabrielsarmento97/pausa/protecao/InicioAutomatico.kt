package io.github.gabrielsarmento97.pausa.protecao

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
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

        /** A lista em que o usuário liga o ajuste. Só existe no HyperOS e na MIUI. */
        fun telaDoSistema() = Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT)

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
