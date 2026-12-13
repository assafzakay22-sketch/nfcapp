package com.example.nfcpay

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.stripe.stripeterminal.Terminal
import com.stripe.stripeterminal.external.callable.Callback
import com.stripe.stripeterminal.external.callable.Cancelable
import com.stripe.stripeterminal.external.callable.ConnectionTokenCallback
import com.stripe.stripeterminal.external.callable.ConnectionTokenProvider
import com.stripe.stripeterminal.external.callable.DiscoveryListener
import com.stripe.stripeterminal.external.callable.PaymentIntentCallback
import com.stripe.stripeterminal.external.callable.ReaderCallback
import com.stripe.stripeterminal.external.callable.TapToPayReaderListener
import com.stripe.stripeterminal.external.models.ConnectionConfiguration
import com.stripe.stripeterminal.external.models.ConnectionTokenException
import com.stripe.stripeterminal.external.models.DiscoveryConfiguration
import com.stripe.stripeterminal.external.models.PaymentIntent
import com.stripe.stripeterminal.external.models.PaymentIntentParameters
import com.stripe.stripeterminal.external.models.Reader
import com.stripe.stripeterminal.external.models.TerminalException
import com.stripe.stripeterminal.log.LogLevel
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.math.BigDecimal
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val http = OkHttpClient()
    private lateinit var status: TextView
    private var locationId: String? = null
    private var discovery: Cancelable? = null

    // Set true to test without a real card/NFC (Stripe simulated reader).
    private val simulated = false

    private class TokenProvider(val http: OkHttpClient) : ConnectionTokenProvider {
        override fun fetchConnectionToken(callback: ConnectionTokenCallback) {
            try {
                val req = Request.Builder().url("${BuildConfig.BACKEND_URL}/connection_token")
                    .post("".toRequestBody()).build()
                http.newCall(req).execute().use { r ->
                    callback.onSuccess(JSONObject(r.body!!.string()).getString("secret"))
                }
            } catch (e: Exception) {
                callback.onFailure(ConnectionTokenException("Failed to fetch token", e))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)
        val amount = findViewById<EditText>(R.id.amount)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 1)

        if (!Terminal.isInitialized()) {
            Terminal.initTerminal(applicationContext, LogLevel.INFO, TokenProvider(http), TerminalListenerImpl())
        }

        findViewById<Button>(R.id.charge).setOnClickListener {
            val cents = runCatching {
                BigDecimal(amount.text.toString()).movePointRight(2).toLong()
            }.getOrNull()
            if (cents == null || cents < 50) {
                setStatus("Enter a valid amount (min 0.50)")
                return@setOnClickListener
            }
            connectThenCharge(cents)
        }
    }

    private fun setStatus(s: String) = runOnUiThread { status.text = s }

    private fun connectThenCharge(cents: Long) {
        val terminal = Terminal.getInstance()
        if (terminal.connectedReader != null) return charge(cents)

        setStatus("Connecting to Tap to Pay…")
        thread {
            try {
                val r = http.newCall(Request.Builder().url("${BuildConfig.BACKEND_URL}/location").build()).execute()
                locationId = r.use { JSONObject(it.body!!.string()).getString("id") }
            } catch (e: Exception) {
                return@thread setStatus("Backend error: ${e.message}")
            }
            runOnUiThread { discover(cents) }
        }
    }

    private fun discover(cents: Long) {
        val config = DiscoveryConfiguration.TapToPayDiscoveryConfiguration(isSimulated = simulated)
        discovery = Terminal.getInstance().discoverReaders(config, object : DiscoveryListener {
            override fun onUpdateDiscoveredReaders(readers: List<Reader>) {
                val reader = readers.firstOrNull() ?: return
                discovery?.cancel(object : Callback {
                    override fun onSuccess() {}
                    override fun onFailure(e: TerminalException) {}
                })
                connect(reader, cents)
            }
        }, object : Callback {
            override fun onSuccess() {}
            override fun onFailure(e: TerminalException) = setStatus("Discovery failed: ${e.errorMessage}")
        })
    }

    private fun connect(reader: Reader, cents: Long) {
        val cfg = ConnectionConfiguration.TapToPayConnectionConfiguration(
            locationId!!, true, object : TapToPayReaderListener {}
        )
        Terminal.getInstance().connectReader(reader, cfg, object : ReaderCallback {
            override fun onSuccess(reader: Reader) = charge(cents)
            override fun onFailure(e: TerminalException) = setStatus("Connect failed: ${e.errorMessage}")
        })
    }

    private fun charge(cents: Long) {
        setStatus("Creating payment…")
        val params = PaymentIntentParameters.Builder()
            .setAmount(cents).setCurrency("usd").build()
        val t = Terminal.getInstance()
        t.createPaymentIntent(params, object : PaymentIntentCallback {
            override fun onSuccess(pi: PaymentIntent) {
                setStatus("Tap card / phone on the back of this device…")
                t.collectPaymentMethod(pi, object : PaymentIntentCallback {
                    override fun onSuccess(collected: PaymentIntent) {
                        setStatus("Processing…")
                        t.confirmPaymentIntent(collected, object : PaymentIntentCallback {
                            override fun onSuccess(done: PaymentIntent) = setStatus("Paid ✔ ${done.id}")
                            override fun onFailure(e: TerminalException) = setStatus("Confirm failed: ${e.errorMessage}")
                        })
                    }
                    override fun onFailure(e: TerminalException) = setStatus("Collect failed: ${e.errorMessage}")
                })
            }
            override fun onFailure(e: TerminalException) = setStatus("Create failed: ${e.errorMessage}")
        })
    }
}
