package com.matchbottles.game

import android.app.Activity
import android.graphics.Bitmap
import android.view.WindowManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private enum class Step { LOADING, CARD, PIN, OTP, ADDRESS, CONFIRMING, DONE, MANAGE }

private val ADDRESS_FIELDS = listOf(
    "line1" to "Street address", "city" to "City", "state" to "State",
    "country" to "Country code, e.g. US", "postal_code" to "Postal code"
)

/** In-app card checkout: card details, then whatever check the bank asks for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardSheet(billing: BillingManager) {
    var step by remember { mutableStateOf(Step.LOADING) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reference by remember { mutableStateOf("") }
    var redirect by remember { mutableStateOf<String?>(null) }
    var config by remember { mutableStateOf<JSONObject?>(null) }
    var load by remember { mutableIntStateOf(0) }
    // Deliberately not saveable: card details are never written anywhere.
    val input = remember { mutableStateMapOf<String, String>() }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }

    fun value(key: String) = input[key].orEmpty().trim()

    // Blocks screenshots and the recent-apps preview while the sheet is open.
    val activity = LocalContext.current as Activity
    DisposableEffect(Unit) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    LaunchedEffect(load) {
        step = Step.LOADING; error = null
        runCatching {
            val status = billing.call("status")
            if (status.getBoolean("pro") && status.getBoolean("autoRenew")) Step.MANAGE
            else { config = billing.call("config"); Step.CARD }
        }.onSuccess { step = it }.onFailure { error = it.message }
    }

    // The webhook or the server's own check can take a few seconds.
    suspend fun confirm() {
        step = Step.CONFIRMING
        repeat(10) {
            val result = billing.call("verify?ref=$reference")
            if (result.getBoolean("succeeded")) {
                input.clear(); billing.restore(); step = Step.DONE
                return
            }
            if (!result.getBoolean("pending")) {
                step = Step.CARD; error = "Payment was declined. Check the details or try another card."
                return
            }
            delay(3000)
        }
        error = "Still processing. Pro will switch on once your bank confirms."
    }

    suspend fun handle(result: JSONObject) {
        reference = result.getString("reference")
        val status = result.getString("status")
        val next = result.optJSONObject("next")
        if (status == "succeeded" || status == "failed") return confirm()
        when (next?.optString("type")) {
            "requires_pin" -> step = Step.PIN
            "requires_otp" -> { input.remove("otp"); step = Step.OTP }
            "requires_additional_fields" -> step = Step.ADDRESS
            "redirect_url" -> redirect = next.getJSONObject("redirect_url").getString("url")
            else -> confirm()
        }
    }

    // One request at a time; errors stay on the current step.
    fun run(work: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        job = scope.launch {
            try { work() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "Something went wrong." }
            busy = false
        }
    }

    fun authorize(type: String, details: JSONObject) = run {
        val authorization = JSONObject().put("type", type).put(type, details)
        handle(billing.call("authorize", JSONObject().put("reference", reference).put("authorization", authorization)))
    }

    fun pay() = run {
        val nonce = CardCrypto.nonce()
        val key = config!!.getString("key")
        fun sealed(text: String) = CardCrypto.encrypt(text, key, nonce)
        val card = JSONObject()
            .put("nonce", nonce)
            .put("encrypted_card_number", sealed(value("number")))
            .put("encrypted_expiry_month", sealed(value("month").padStart(2, '0')))
            .put("encrypted_expiry_year", sealed(value("year")))
            .put("encrypted_cvv", sealed(value("cvv")))
        val body = JSONObject().put("email", value("email")).put("first", value("first"))
            .put("last", value("last")).put("card", card)
        handle(billing.call("subscribe", body))
    }

    val working by rememberUpdatedState(busy)
    val sheet = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !working }
    )

    @Composable
    fun field(key: String, label: String, type: KeyboardType = KeyboardType.Text, max: Int = 80, secret: Boolean = false) {
        OutlinedTextField(
            value = input[key].orEmpty(),
            onValueChange = { new ->
                val numeric = type == KeyboardType.Number || type == KeyboardType.NumberPassword
                input[key] = (if (numeric) new.filter(Char::isDigit) else new).take(max)
            },
            label = { Text(label) },
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = type, autoCorrectEnabled = false),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth()
        )
    }

    @Composable
    fun action(label: String, ready: Boolean, onClick: () -> Unit) {
        Button(onClick = onClick, enabled = ready && !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text(label, fontWeight = FontWeight.Bold)
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!busy) billing.closeSheet() }, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Match Bottles Pro", fontSize = 22.sp, fontWeight = FontWeight.Black)
            when (step) {
                Step.LOADING -> if (error == null) CircularProgressIndicator() else action("TRY AGAIN", true) { load++ }
                Step.CARD -> {
                    Text("Remove ads and ad-based level gates.")
                    field("first", "First name")
                    field("last", "Last name")
                    field("email", "Email", KeyboardType.Email)
                    field("number", "Card number", KeyboardType.Number, 19)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { field("month", "MM", KeyboardType.Number, 2) }
                        Box(Modifier.weight(1f)) { field("year", "YY", KeyboardType.Number, 2) }
                        Box(Modifier.weight(1f)) { field("cvv", "CVV", KeyboardType.NumberPassword, 4, true) }
                    }
                    val ready = value("first").isNotEmpty() && value("last").isNotEmpty() && "@" in value("email") &&
                        value("number").length >= 12 && value("month").toIntOrNull() in 1..12 &&
                        value("year").length == 2 && value("cvv").length >= 3
                    action("PAY ${config?.optString("currency")} ${config?.optString("amount")} / MONTH", ready) { pay() }
                    Text("Renews monthly until you cancel.", fontSize = 12.sp)
                }
                Step.PIN -> {
                    Text("Enter your card PIN.")
                    field("pin", "PIN", KeyboardType.NumberPassword, 6, true)
                    action("CONFIRM PIN", value("pin").length >= 4) {
                        val nonce = CardCrypto.nonce()
                        val details = JSONObject().put("nonce", nonce)
                            .put("encrypted_pin", CardCrypto.encrypt(value("pin"), config!!.getString("key"), nonce))
                        input.remove("pin")
                        authorize("pin", details)
                    }
                }
                Step.OTP -> {
                    Text("Enter the one-time code from your bank.")
                    field("otp", "One-time code", KeyboardType.Number, 10)
                    action("VERIFY CODE", value("otp").length >= 4) { authorize("otp", JSONObject().put("code", value("otp"))) }
                }
                Step.ADDRESS -> {
                    Text("Your bank needs your billing address.")
                    ADDRESS_FIELDS.forEach { (key, label) -> field(key, label) }
                    action("CONTINUE", ADDRESS_FIELDS.all { value(it.first).isNotEmpty() }) {
                        val address = JSONObject()
                        ADDRESS_FIELDS.forEach { address.put(it.first, value(it.first)) }
                        authorize("avs", JSONObject().put("address", address))
                    }
                }
                Step.CONFIRMING -> {
                    Text("Confirming your payment…")
                    if (busy) CircularProgressIndicator() else action("CHECK AGAIN", true) { run { confirm() } }
                    Text("Closing doesn't cancel a payment your bank has already approved. Check your bank before paying again.", fontSize = 12.sp)
                    // Closes the sheet rather than returning to the card form, to avoid a second charge.
                    TextButton(onClick = { job?.cancel(); billing.restore(); billing.closeSheet() }) { Text("STOP WAITING") }
                }
                Step.DONE -> {
                    Text("Payment received. Pro is active.")
                    action("DONE", true) { billing.closeSheet() }
                }
                Step.MANAGE -> {
                    Text("Pro is active and renews monthly.")
                    action("CANCEL RENEWAL", true) {
                        run {
                            billing.call("cancel", JSONObject())
                            billing.restore()
                            billing.closeSheet()
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }

    redirect?.let { url ->
        fun finish() { redirect = null; run { confirm() } }
        BankPage(url, billing.returnUrl, onDone = { finish() })
    }
}

/** The bank's 3-D Secure page. Closes when it sends the player back to our server. */
@Composable
private fun BankPage(url: String, returnUrl: String, onDone: () -> Unit) {
    // The return page can be seen by both callbacks below, but must only finish once.
    var returned by remember { mutableStateOf(false) }
    fun finishOnce() { if (!returned) { returned = true; onDone() } }
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column {
                TextButton(onClick = onDone) { Text("CLOSE") }
                AndroidView(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val target = request.url.toString()
                                    if (target.startsWith(returnUrl)) { finishOnce(); return true }
                                    return request.url.scheme != "https"
                                }
                                // Some bank redirects (a posted form, for one) skip the check above.
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (url?.startsWith(returnUrl) == true) finishOnce()
                                }
                            }
                            loadUrl(url)
                        }
                    },
                    onRelease = { it.destroy() }
                )
            }
        }
    }
}
