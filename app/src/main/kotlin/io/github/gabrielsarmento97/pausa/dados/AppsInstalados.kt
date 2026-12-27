package io.github.gabrielsarmento97.pausa.dados

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.text.Collator

class AppInstalado(val pacote: String, val nome: String, val icone: ImageBitmap)

class AppsInstalados(private val contexto: Context) {

    private val pacotes = contexto.packageManager

    /** Demorado: carrega os ícones. Não chamar na thread principal. */
    fun listar(): List<AppInstalado> {
        val excluidos = excluidos()
        val lado = (48 * contexto.resources.displayMetrics.density).toInt()
        return pacotes.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName !in excluidos }
            .map { info ->
                val icone = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
                info.loadIcon(pacotes).run {
                    setBounds(0, 0, lado, lado)
                    draw(Canvas(icone))
                }
                AppInstalado(info.packageName, info.loadLabel(pacotes).toString(), icone.asImageBitmap())
            }
            .sortedWith(compareBy(Collator.getInstance()) { it.nome })
    }

    fun nome(pacote: String): String = try {
        pacotes.getApplicationInfo(pacote, 0).loadLabel(pacotes).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        pacote
    }

    fun instalado(pacote: String): Boolean = try {
        pacotes.getPackageInfo(pacote, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Sem o microfone, um app não pode ser a tela de uma chamada. */
    fun usaMicrofone(pacote: String): Boolean = try {
        pacotes.getPackageInfo(pacote, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().contains(Manifest.permission.RECORD_AUDIO)
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Apps que não podem ser limitados, para nunca faltar acesso a ligações e às permissões (FR-002). */
    private fun excluidos(): Set<String> {
        val inicio = pacotes.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            0,
        ).map { it.activityInfo.packageName }
        val telefone = contexto.getSystemService(TelecomManager::class.java)
        val ajustes = Intent(Settings.ACTION_SETTINGS).resolveActivity(pacotes)?.packageName
        return buildSet {
            add(contexto.packageName)
            addAll(inicio)
            add(SEGURANCA_HYPEROS)
            listOfNotNull(telefone.defaultDialerPackage, telefone.systemDialerPackage, ajustes).forEach(::add)
        }
    }

    private companion object {
        /** Onde fica o "Início automático". */
        const val SEGURANCA_HYPEROS = "com.miui.securitycenter"
    }
}
