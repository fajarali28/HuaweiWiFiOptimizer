package id.co.fajarali.huaweiwifioptimizer

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import org.json.JSONObject

class RouterWebActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private val routerUrl = "http://192.168.100.1/"
    private val prefs by lazy {
        val key = MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            this, "router_login_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.loadsImagesAutomatically = true
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                if (url.startsWith(routerUrl)) autofillIfSaved()
            }
        }
        webView.webChromeClient = WebChromeClient()
        setContentView(webView)
        webView.loadUrl(routerUrl)
    }

    private fun autofillIfSaved() {
        val username = prefs.getString("username", null)
        val password = prefs.getString("password", null)
        if (username.isNullOrBlank() || password.isNullOrBlank()) {
            askForCredentials()
            return
        }
        val userJs = JSONObject.quote(username)
        val passJs = JSONObject.quote(password)
        val script = """
            (function() {
              const fields = Array.from(document.querySelectorAll('input')).filter(e => e.type !== 'hidden' && e.type !== 'submit');
              const pass = fields.find(e => e.type === 'password');
              const user = fields.find(e => e.type === 'text' || e.type === 'email' || /user|name|account/i.test((e.name||'')+' '+(e.id||'')+' '+(e.placeholder||'')));
              if (!pass || !user) return 'FORM_NOT_RECOGNIZED';
              const set = (el, value) => {
                const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
                setter.call(el, value);
                el.dispatchEvent(new Event('input', {bubbles:true}));
                el.dispatchEvent(new Event('change', {bubbles:true}));
              };
              set(user, $userJs); set(pass, $passJs);
              return 'FILLED';
            })();
        """.trimIndent()
        webView.evaluateJavascript(script) { result ->
            if (result == "\"FORM_NOT_RECOGNIZED\"") {
                runOnUiThread { Toast.makeText(this, "Form login tidak dikenali. Silakan login manual di halaman router.", Toast.LENGTH_LONG).show() }
            } else if (result == "\"FILLED\"") {
                runOnUiThread { Toast.makeText(this, "Data login terisi. Periksa halaman lalu tekan tombol Masuk.", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun askForCredentials() {
        val username = EditText(this).apply { hint = "Username"; inputType = InputType.TYPE_CLASS_TEXT }
        val password = EditText(this).apply { hint = "Password"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 12, 48, 0)
            addView(username)
            addView(password)
        }
        AlertDialog.Builder(this)
            .setTitle("Simpan login router")
            .setMessage("Masukkan kredensial di perangkat ini satu kali. Data disimpan terenkripsi dan hanya diisi pada halaman router lokal.")
            .setView(layout)
            .setPositiveButton("Simpan") { _, _ ->
                val u = username.text.toString().trim()
                val p = password.text.toString()
                if (u.isNotEmpty() && p.isNotEmpty()) {
                    prefs.edit().putString("username", u).putString("password", p).apply()
                    autofillIfSaved()
                } else Toast.makeText(this, "Username dan password tidak boleh kosong.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Nanti", null)
            .show()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
