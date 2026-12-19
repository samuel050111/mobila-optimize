
package com.mobila.optimize

import android.content.Context
import java.security.MessageDigest

private const val SALT = "mobila-v3:"
private const val KEY_HASH = "478bb1dad62c223c3067487bfe08aeae47be4ac8384fa5a915a245b980a29c90"
private const val PASS_HASH = "1c21ecca48c43214fb20f5c772479c1a8fe5595009af2a184b6b74450963a9f1"

private fun sha256(s: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest((SALT + s).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

fun checkLogin(key: String, pass: String): Boolean {
    val k = key.trim().uppercase().replace(" ", "")
    val p = pass.trim().uppercase().replace(" ", "")
    return sha256(k) == KEY_HASH && sha256(p) == PASS_HASH
}

fun isUnlocked(ctx: Context): Boolean =
    ctx.getSharedPreferences("mobila_auth", Context.MODE_PRIVATE).getBoolean("ok", false)

fun setUnlocked(ctx: Context, value: Boolean) {
    ctx.getSharedPreferences("mobila_auth", Context.MODE_PRIVATE).edit().putBoolean("ok", value).apply()
}
