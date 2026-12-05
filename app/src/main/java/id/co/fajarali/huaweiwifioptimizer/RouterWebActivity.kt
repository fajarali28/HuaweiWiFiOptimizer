package id.co.fajarali.huaweiwifioptimizer

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject

class RouterWebActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private var credentialsDialogVisible = false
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
        webView.settings.javaScriptCanOpenWindowsAutomatically = false
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                if (url.startsWith(routerUrl)) {
                    // Huawei pages sometimes render the login form after the first page-finished callback.
                    webView.postDelayed({ autofillIfSaved() }, 500)
                    webView.postDelayed({ autofillIfSaved() }, 1400)
                }
            }
        }
        webView.webChromeClient = WebChromeClient()

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(webView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val editLogin = Button(this).apply {
            text = "Ganti / Simpan Login Router"
            setOnClickListener { askForCredentials() }
        }
        root.addView(editLogin, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)
        webView.loadUrl(routerUrl)
    }

    private fun autofillIfSaved() {
        if (!::webView.isInitialized || isFinishing) return
        val username = prefs.getString("username", null)
        val password = prefs.getString("password", null)
        if (username.isNullOrBlank() || password.isNullOrBlank()) {
            if (!isFinishing && !credentialsDialogVisible) askForCredentials()
            return
        }
        val userJs = JSONObject.quote(username)
        val passJs = JSONObject.quote(password)
        val script = """
            (function() {
              const visible = e => !!(e.offsetWidth || e.offsetHeight || e.getClientRects().length);
              const fields = Array.from(document.querySelectorAll('input'))
                .filter(e => visible(e) && !['hidden','submit','button','checkbox','radio'].includes((e.type||'').toLowerCase()) && !e.disabled);
              const pass = fields.find(e => (e.type||'').toLowerCase() === 'password' || /pass(word)?/i.test((e.name||'')+' '+(e.id||'')+' '+(e.autocomplete||'')));
              const user = fields.find(e => e !== pass && /user|login|account|email/i.test((e.name||'')+' '+(e.id||'')+' '+(e.placeholder||'')+' '+(e.autocomplete||'')))
                || fields.find(e => e !== pass && ['text','email','tel','number'].includes((e.type||'').toLowerCase()));
              if (!pass || !user) return 'FORM_NOT_RECOGNIZED';
              const set = (el, value) => {
                const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
                setter.call(el, value);
                el.dispatchEvent(new Event('input', {bubbles:true}));
                el.dispatchEvent(new Event('change', {bubbles:true}));
                el.dispatchEvent(new Event('blur', {bubbles:true}));
              };
              set(user, $userJs); set(pass, $passJs);
              return 'FILLED';
            })();
        """.trimIndent()
        webView.evaluateJavascript(script) { result ->
            when (result) {
                "\"FORM_NOT_RECOGNIZED\"" -> Toast.makeText(this, "Kolom login Huawei tidak terdeteksi. Isi manual pada halaman router atau perbarui data login.", Toast.LENGTH_LONG).show()
                "\"FILLED\"" -> Toast.makeText(this, "Login terisi. Tekan tombol Masuk pada halaman router. Jika ditolak, pilih Ganti / Simpan Login Router.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun askForCredentials() {
        if (credentialsDialogVisible || isFinishing) return
        credentialsDialogVisible = true
        val username = EditText(this).apply {
            hint = "Username router"
            inputType = InputType.TYPE_CLASS_TEXT
            setText(prefs.getString("username", ""))
        }
        val password = EditText(this).apply {
            hint = "Password router"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 12, 48, 0)
            addView(username); addView(password)
        }
        AlertDialog.Builder(this)
            .setTitle("Simpan login router")
            .setMessage("Data hanya disimpan terenkripsi di perangkat ini. Jika login sebelumnya ditolak, masukkan ulang data yang benar. Aplikasi tidak mengirimkannya ke server lain.")
            .setView(layout)
            .setPositiveButton("Simpan") { _, _ ->
                val u = username.text.toString().trim()
                val p = password.text.toString()
                if (u.isNotEmpty() && p.isNotEmpty()) {
                    prefs.edit().putString("username", u).putString("password", p).apply()
                    webView.postDelayed({ autofillIfSaved() }, 250)
                } else Toast.makeText(this, "Username dan password tidak boleh kosong.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .create().also { dialog ->
                dialog.setOnDismissListener { credentialsDialogVisible = false }
                dialog.show()
            }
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
