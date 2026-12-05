package id.co.fajarali.huaweiwifioptimizer

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.widget.Toast
import kotlin.math.abs

private data class NetworkRow(val ssid: String, val band: String, val channel: Int, val rssi: Int, val frequency: Int)

class WifiAnalyzerActivity : ComponentActivity() {
    private lateinit var wifi: WifiManager
    private var receiverRegistered = false
    private var autoOptimize = false
    private var scanRequested = false
    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { renderResults() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        autoOptimize = intent.getBooleanExtra("AUTO_OPTIMIZE", false)
        wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        showScreen(emptyList(), "Tekan Pindai untuk membaca jaringan 2.4 GHz dan 5 GHz di sekitar.")
        if (autoOptimize) window.decorView.postDelayed({ requestAndScan() }, 450)
    }

    private fun showScreen(rows: List<NetworkRow>, message: String) {
        val two = recommend24(rows.filter { it.band == "2.4 GHz" })
        val five = recommend5(rows.filter { it.band == "5 GHz" })
        setContent {
            var currentRows by remember(rows) { mutableStateOf(rows) }
            var info by remember(message) { mutableStateOf(message) }
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF38BDF8), background = Color(0xFF0B1220), surface = Color(0xFF151F31))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1220)) {
                    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row {
                            IconButton(onClick = { finish() }) { Icon(Icons.Default.ArrowBack, "Kembali") }
                            Text(if (autoOptimize) "Optimasi WiFi" else "Analisis WiFi", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 10.dp))
                        }
                        Text(info, color = Color.LightGray)
                        Button(onClick = { requestAndScan() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Pindai Jaringan")
                        }
                        if (two != null || five != null) {
                            Card {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("REKOMENDASI KANAL", style = MaterialTheme.typography.titleMedium)
                                    if (two != null) {
                                        Text("2.4 GHz: Kanal $two")
                                        Text("Gunakan lebar kanal 20 MHz bila tersedia. Kanal 1, 6, atau 11 dipilih berdasarkan interferensi terukur.", style = MaterialTheme.typography.bodySmall)
                                    } else Text("2.4 GHz: data pemindaian belum cukup.")
                                    if (five != null) {
                                        HorizontalDivider()
                                        Text("5 GHz: Kanal $five")
                                        Text("Skor dihitung dari jaringan 5 GHz yang terdeteksi. Pastikan kanal ini tersedia pada daftar kanal router; hindari mengubah kanal DFS tanpa memastikan dukungan perangkat.", style = MaterialTheme.typography.bodySmall)
                                    } else Text("5 GHz: belum ada jaringan 5 GHz yang terdeteksi; pindai ulang di dekat router.")
                                    Button(onClick = {
                                        startActivity(Intent(this@WifiAnalyzerActivity, RouterWebActivity::class.java))
                                    }, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Default.Settings, null); Spacer(Modifier.width(8.dp)); Text("Buka Admin untuk Terapkan")
                                    }
                                    Text("Perubahan belum diterapkan otomatis. Periksa rekomendasi dan konfirmasi di admin router agar koneksi tidak terputus.", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFD180))
                                }
                            }
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(currentRows) { row ->
                                Card {
                                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                        Text(if (row.ssid.isBlank()) "(SSID disembunyikan)" else row.ssid, style = MaterialTheme.typography.titleSmall)
                                        Text("${row.band} • Kanal ${row.channel} • ${row.rssi} dBm", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun requestAndScan() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 41); return
        }
        val location = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= 28 && !location.isLocationEnabled) {
            Toast.makeText(this, "Aktifkan layanan Lokasi Android agar hasil scan WiFi tersedia.", Toast.LENGTH_LONG).show(); return
        }
        if (!receiverRegistered) {
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(scanReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else { @Suppress("DEPRECATION") registerReceiver(scanReceiver, filter) }
            receiverRegistered = true
        }
        Toast.makeText(this, "Memindai jaringan...", Toast.LENGTH_SHORT).show()
        val started = try { wifi.startScan() } catch (_: SecurityException) { false }
        if (!started) renderResults()
        scanRequested = true
    }

    private fun renderResults() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val rows = try {
            wifi.scanResults.map {
                val f = it.frequency
                val channel = when {
                    f == 2484 -> 14
                    f in 2412..2472 -> (f - 2407) / 5
                    f in 5000..5895 -> (f - 5000) / 5
                    f in 5955..7115 -> (f - 5950) / 5
                    else -> 0
                }
                NetworkRow(it.SSID ?: "", if (f < 3000) "2.4 GHz" else if (f < 5925) "5 GHz" else "6 GHz", channel, it.level, f)
            }.filter { it.channel > 0 && (it.band == "2.4 GHz" || it.band == "5 GHz") }.sortedByDescending { it.rssi }
        } catch (_: SecurityException) { emptyList() }
        val msg = if (rows.isEmpty()) "Belum ada hasil. Coba pindai ulang; Android dapat membatasi frekuensi pemindaian." else "Ditemukan ${rows.size} jaringan 2.4/5 GHz. Data scan diproses hanya di perangkat."
        showScreen(rows, msg)
    }

    private fun recommend24(rows: List<NetworkRow>): Int? {
        if (rows.isEmpty()) return null
        val candidates = listOf(1, 6, 11)
        fun score(ch: Int) = rows.sumOf { row ->
            val d = abs(row.channel - ch)
            val overlap = when { d == 0 -> 1.0; d == 1 -> .72; d == 2 -> .42; d == 3 -> .18; else -> .04 }
            overlap * Math.pow(10.0, (row.rssi.coerceIn(-100, -30) + 100) / 20.0)
        }
        return candidates.minByOrNull { score(it) }
    }

    private fun recommend5(rows: List<NetworkRow>): Int? {
        if (rows.isEmpty()) return null
        // Restrict defaults to common non-DFS channels. Also consider channels actually observed nearby.
        val candidates = (listOf(36, 40, 44, 48) + rows.map { it.channel }).distinct()
        fun frequency(ch: Int) = 5000 + ch * 5
        fun score(ch: Int): Double {
            val center = frequency(ch)
            return rows.sumOf { row ->
                val distance = abs(row.frequency - center)
                val overlap = when {
                    distance <= 10 -> 1.0
                    distance <= 20 -> .65
                    distance <= 30 -> .25
                    distance <= 40 -> .08
                    else -> 0.0
                }
                overlap * Math.pow(10.0, (row.rssi.coerceIn(-100, -30) + 100) / 20.0)
            }
        }
        return candidates.minByOrNull { score(it) }
    }

    @Deprecated("Deprecated Android callback")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) requestAndScan()
        else Toast.makeText(this, "Izin lokasi diperlukan Android untuk pemindaian WiFi.", Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        if (receiverRegistered) unregisterReceiver(scanReceiver)
        super.onDestroy()
    }
}
