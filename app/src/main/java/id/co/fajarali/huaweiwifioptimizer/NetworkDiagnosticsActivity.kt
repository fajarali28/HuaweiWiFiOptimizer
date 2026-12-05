package id.co.fajarali.huaweiwifioptimizer

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.system.measureTimeMillis

private data class PingTarget(val group: String, val name: String, val host: String)
private data class PingResult(val target: PingTarget, val averageMs: Long?, val status: String)

class NetworkDiagnosticsActivity : ComponentActivity() {
    private val targets = listOf(
        PingTarget("MEDIA SOSIAL", "Instagram", "instagram.com"),
        PingTarget("MEDIA SOSIAL", "TikTok", "tiktok.com"),
        PingTarget("MEDIA SOSIAL", "Facebook", "facebook.com"),
        PingTarget("MEDIA SOSIAL", "X", "x.com"),
        PingTarget("GAME", "Roblox", "roblox.com"),
        PingTarget("GAME", "Steam", "steampowered.com"),
        PingTarget("GAME", "Mobile Legends", "mobilelegends.com"),
        PingTarget("TONTONAN", "YouTube", "youtube.com"),
        PingTarget("TONTONAN", "Netflix", "netflix.com"),
        PingTarget("TONTONAN", "Disney+", "disneyplus.com"),
        PingTarget("TONTONAN", "Spotify", "spotify.com")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DiagnosticsScreen() }
    }

    @Composable
    private fun DiagnosticsScreen() {
        var results by remember { mutableStateOf<List<PingResult>>(emptyList()) }
        var running by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("Tes ping mengukur waktu koneksi TCP ke domain layanan.") }
        val scope = rememberCoroutineScope()

        MaterialTheme(colorScheme = darkColorScheme(
            primary = Color(0xFF38BDF8),
            background = Color(0xFF0B1220),
            surface = Color(0xFF151F31),
            onSurface = Color.White
        )) {
            Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1220)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            IconButton(onClick = { finish() }) { Icon(Icons.Default.ArrowBack, "Kembali") }
                            Text("Speed Test & Ping", style = MaterialTheme.typography.headlineSmall)
                        }
                        Text("Uji kecepatan internet dan respons beberapa layanan populer.", color = Color.LightGray)
                    }
                    item {
                        Card {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("SPEED TEST", style = MaterialTheme.typography.titleMedium)
                                Text("Tes kecepatan dibuka melalui OpenSpeedTest. Hasilnya bergantung pada server pengujian dan rute jaringan.", style = MaterialTheme.typography.bodySmall)
                                AndroidView(
                                    modifier = Modifier.fillMaxWidth().height(460.dp),
                                    factory = { context ->
                                        WebView(context).apply {
                                            settings.javaScriptEnabled = true
                                            settings.domStorageEnabled = true
                                            settings.loadsImagesAutomatically = true
                                            webViewClient = WebViewClient()
                                            webChromeClient = WebChromeClient()
                                            loadUrl("https://openspeedtest.com/")
                                        }
                                    }
                                )
                                Text("Tes dapat menggunakan kuota internet cukup besar. Jalankan saat terhubung ke WiFi dan hentikan jika tidak diperlukan.", color = Color(0xFFFFD180), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item {
                        Card {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("PING LAYANAN", style = MaterialTheme.typography.titleMedium)
                                Text(status, style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                                Button(
                                    onClick = {
                                        scope.launch {
                                            running = true
                                            status = "Menguji DNS dan koneksi ke port HTTPS..."
                                            results = emptyList()
                                            results = withContext(Dispatchers.IO) { pingAll() }
                                            status = "Selesai. Angka adalah waktu TCP connect, bukan ping ICMP dalam aplikasi."
                                            running = false
                                        }
                                    },
                                    enabled = !running,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (running) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    else Icon(Icons.Default.Refresh, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (running) "Sedang menguji..." else "Cek Ping Semua Layanan")
                                }
                            }
                        }
                    }
                    val groups = listOf("MEDIA SOSIAL", "GAME", "TONTONAN")
                    items(groups) { group ->
                        val groupResults = results.filter { it.target.group == group }
                        if (groupResults.isNotEmpty()) {
                            Text(group, color = Color(0xFF38BDF8), style = MaterialTheme.typography.labelLarge)
                            groupResults.forEach { result ->
                                Card {
                                    Row(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(result.target.name, style = MaterialTheme.typography.titleSmall)
                                            Text(result.target.host, style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                                        }
                                        Text(
                                            result.averageMs?.let { "${it} ms" } ?: result.status,
                                            color = if (result.averageMs == null) Color(0xFFFFB86B) else if (result.averageMs < 100) Color(0xFF4ADE80) else Color(0xFFFFD180),
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "Catatan: domain layanan hanya mewakili koneksi ke situsnya. Server game, CDN video, lokasi server, dan kondisi jaringan saat bermain/menonton bisa berbeda. Nilai tinggi atau gagal tidak selalu berarti layanan sedang bermasalah.",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private suspend fun pingAll(): List<PingResult> = coroutineScope {
        targets.map { target ->
            async {
                val samples = mutableListOf<Long>()
                var failure = "Tidak terjangkau"
                repeat(2) {
                    try {
                        val address = InetAddress.getAllByName(target.host).first()
                        val elapsed = measureTimeMillis {
                            Socket().use { socket ->
                                socket.connect(InetSocketAddress(address, 443), 2200)
                            }
                        }
                        samples.add(elapsed)
                    } catch (e: Exception) {
                        failure = when (e) {
                            is java.net.UnknownHostException -> "DNS gagal"
                            is java.net.SocketTimeoutException -> "Timeout"
                            else -> "Gagal terhubung"
                        }
                    }
                }
                PingResult(target, samples.takeIf { it.isNotEmpty() }?.average()?.toLong(), failure)
            }
        }.awaitAll()
    }
}
