package com.matchbottles.game

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom

/**
 * Flutterwave Pro subscription. Cards are entered in [CardSheet];
 * the billing server decides whether this install is entitled.
 */
class BillingManager(
    context: Context,
    private val onEntitlementChanged: (Boolean) -> Unit,
    private val onMessage: (String) -> Unit
) {
    private val base = BuildConfig.BILLING_URL.trimEnd('/')
    private val store = context.getSharedPreferences("billing", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val token: String = store.getString("token", null) ?: ByteArray(32)
        .also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it) }
        .also { store.edit().putString("token", it).commit() }

    fun connect() = restore()

    var sheetOpen by mutableStateOf(false)
        private set
    val returnUrl = "$base/checkout.html"

    fun buy() {
        if (base.startsWith("https://")) sheetOpen = true
        else onMessage("Billing is not set up in this build.")
    }

    fun closeSheet() { sheetOpen = false }

    /** Calls the billing server. A body makes it a POST. */
    suspend fun call(path: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
        val connection = URL("$base/api/$path").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 45_000
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val ok = connection.responseCode in 200..299
            val stream = if (ok) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val result = runCatching { JSONObject(text) }.getOrNull()
            if (!ok || result == null) throw IOException(result?.optString("error")?.ifEmpty { null } ?: "Billing is unavailable. Try again.")
            result
        } finally {
            connection.disconnect()
        }
    }

    fun restore(announce: Boolean = false) {
        if (!base.startsWith("https://")) return
        scope.launch {
            runCatching { call("status") }
                .onSuccess { status ->
                    val active = status.getBoolean("pro")
                    store.edit().putLong("paidUntil", if (active) status.getLong("paidUntil") else 0L).apply()
                    onEntitlementChanged(active)
                    if (announce) onMessage(if (active) "Match Bottles Pro is active." else "No active Pro subscription was found.")
                }.onFailure {
                    // Offline: honour the period already paid for, and no longer.
                    onEntitlementChanged(System.currentTimeMillis() < store.getLong("paidUntil", 0L))
                    if (announce) onMessage("Couldn't reach billing. Check your connection.")
                }
        }
    }

    fun close() = scope.cancel()
}
