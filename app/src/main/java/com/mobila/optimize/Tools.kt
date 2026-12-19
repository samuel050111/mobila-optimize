package com.mobila.optimize

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

data class DeviceStatus(
    val ramFreeMb: Long,
    val ramTotalMb: Long,
    val storageFreeGb: Double,
    val storageTotalGb: Double,
    val batteryPct: Int,
    val tempC: Float,
    val animScale: Float
)

fun readStatus(ctx: Context): DeviceStatus {
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    val st = StatFs(Environment.getDataDirectory().path)
    val gb = 1024.0 * 1024.0 * 1024.0
    val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
    val temp = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1) / 10f
    val anim = Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    return DeviceStatus(
        ramFreeMb = mi.availMem / 1048576L,
        ramTotalMb = mi.totalMem / 1048576L,
        storageFreeGb = st.availableBytes / gb,
        storageTotalGb = st.totalBytes / gb,
        batteryPct = pct,
        tempC = temp,
        animScale = anim
    )
}

/** Pede ao Android para encerrar os processos em segundo plano dos apps instalados (exceto este e a tela inicial). */
fun freeBackgroundApps(ctx: Context): Int {
    val pm = ctx.packageManager
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
        ?.activityInfo?.packageName
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val pkgs = pm.queryIntentActivities(launcher, 0)
        .map { it.activityInfo.packageName }
        .distinct()
        .filter { it != ctx.packageName && it != home }
    pkgs.forEach {
        try { am.killBackgroundProcesses(it) } catch (_: Exception) { }
    }
    return pkgs.size
}

/** Apaga o cache deste aplicativo. Retorna bytes liberados. */
fun clearOwnCache(ctx: Context): Long {
    var total = 0L
    listOfNotNull(ctx.cacheDir, ctx.externalCacheDir).forEach { dir ->
        dir.walkBottomUp().forEach { f ->
            if (f != dir) {
                if (f.isFile) total += f.length()
                f.delete()
            }
        }
    }
    return total
}

/** Mede a latência (TCP) até 1.1.1.1:443. Retorna lista de milissegundos das tentativas que funcionaram. */
suspend fun measurePing(): List<Long> = withContext(Dispatchers.IO) {
    val res = mutableListOf<Long>()
    repeat(5) {
        val t0 = System.nanoTime()
        try {
            Socket().use { it.connect(InetSocketAddress("1.1.1.1", 443), 2000) }
            res.add((System.nanoTime() - t0) / 1_000_000L)
        } catch (_: Exception) { }
    }
    res
}

/** Abre uma tela oficial de configurações. Retorna true se a tela pedida abriu. */
fun Context.openSettings(action: String): Boolean {
    return try {
        startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) { }
        false
    }
}

private const val PREFS = "mobila_history"

fun addHistory(ctx: Context, text: String) {
    val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val stamp = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
    val old = sp.getString("items", "") ?: ""
    val list = (listOf("$stamp • $text") + old.split("\n").filter { it.isNotBlank() }).take(40)
    sp.edit().putString("items", list.joinToString("\n")).apply()
}

fun readHistory(ctx: Context): List<String> {
    val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    return (sp.getString("items", "") ?: "").split("\n").filter { it.isNotBlank() }
}
