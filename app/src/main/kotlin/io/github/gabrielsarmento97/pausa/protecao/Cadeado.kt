package io.github.gabrielsarmento97.pausa.protecao

import android.content.Context
import android.os.Process
import android.provider.Settings
import android.util.Log
import org.json.JSONArray
import org.json.JSONException

/** Cadeado dos recentes do HyperOS, sem o qual limpar os recentes encerra o Pausa (research.md, R3). */
object Cadeado {
    private const val AJUSTE = "locked_apps"
    private const val UIDS_POR_USUARIO = 100_000

    /** Nulo se o ajuste não existir ou não puder ser lido: não há API oficial. */
    fun ligado(contexto: Context): Boolean? = try {
        Settings.System.getString(contexto.contentResolver, AJUSTE)?.let { constaEm(JSONArray(it), contexto.packageName) }
    } catch (e: SecurityException) {
        Log.w("Pausa", "Cadeado não pôde ser lido", e)
        null
    } catch (e: JSONException) {
        Log.w("Pausa", "Cadeado em formato desconhecido", e)
        null
    }

    /** O formato é `[{"u":<usuário>,"pkgs":["<pacote>"]}]`. */
    private fun constaEm(usuarios: JSONArray, pacote: String): Boolean {
        val usuario = Process.myUid() / UIDS_POR_USUARIO
        return (0 until usuarios.length())
            .map(usuarios::getJSONObject)
            .filter { it.getInt("u") == usuario }
            .map { it.getJSONArray("pkgs") }
            .any { pacotes -> (0 until pacotes.length()).any { pacotes.getString(it) == pacote } }
    }
}
