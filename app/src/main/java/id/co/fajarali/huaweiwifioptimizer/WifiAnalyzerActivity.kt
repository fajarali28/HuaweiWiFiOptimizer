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
    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            renderResults()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        showScreen(emptyList(), "Tekan Pindai untuk membaca jaringan di sekitar.")
    }

    private fun showScreen(rows: List<NetworkRow>, message: String) {
        setContent {
            var currentRows by remember(rows) { mutableStateOf(rows) }
            var info by remember(message) { mutableStateOf(message) }
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF38BDF8), background = Color(0xFF0B1220), surface = Color(0xFF151F31))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1220)) {
                    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row {
                            IconButton(onClick = { finish() }) { Icon(Icons.Default.ArrowBack, "Kembali") }
                            Text("Analisis WiFi", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 10.dp))
                        }
                        Text(info, color = Color.LightGray)
                        Button(onClick = { requestAndScan() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Refresh, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Pindai Jaringan")
                        }
                        val recommendation = recommend(currentRows.filter { it.band == "2.4 GHz" })
                        if (recommendation != null) {
                            Card {
                                Column(Modifier.padding(14.dp)) {
                                    Text("Rekomendasi 2.4 GHz", style = MaterialTheme.typography.titleMedium)
                                    Text("Kanal $recommendation (pilihan umum 1, 6, atau 11)")
                                    Text("Berdasarkan kekuatan sinyal jaringan sekitar; periksa juga lebar kanal 20 MHz di router.", style = MaterialTheme.typography.bodySmall)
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
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 41)
            return
        }
        val location = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= 28 && !location.isLocationEnabled) {
            Toast.makeText(this, "Aktifkan layanan Lokasi Android agar hasil scan WiFi tersedia.", Toast.LENGTH_LONG).show()
            return
        }
        if (!receiverRegistered) {
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(scanReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(scanReceiver, filter)
            }
            receiverRegistered = true
        }
        Toast.makeText(this, "Memindai jaringan...", Toast.LENGTH_SHORT).show()
        val started = try { wifi.startScan() } catch (_: SecurityException) { false }
        if (!started) renderResults()
    }

    private fun renderResults() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val rows = try {
            wifi.scanResults.map {
                val freq = it.frequency
                val channel = when {
                    freq == 2484 -> 14
                    freq in 2412..2472 -> (freq - 2407) / 5
                    freq in 5000..5895 -> (freq - 5000) / 5
                    freq in 5955..7115 -> (freq - 5950) / 5
                    else -> 0
                }
                NetworkRow(it.SSID ?: "", if (freq < 3000) "2.4 GHz" else if (freq < 5925) "5 GHz" else "6 GHz", channel, it.level, freq)
            }.sortedByDescending { it.rssi }
        } catch (_: SecurityException) { emptyList() }
        val msg = if (rows.isEmpty()) "Belum ada hasil. Coba lagi; Android dapat membatasi frekuensi pemindaian." else "Ditemukan ${rows.size} jaringan. Hasil diproses hanya di perangkat."
        showScreen(rows, msg)
    }

    private fun recommend(rows: List<NetworkRow>): Int? {
        if (rows.isEmpty()) return null
        val candidates = listOf(1, 6, 11)
        fun score(channel: Int): Double = rows.sumOf { row ->
            val distance = abs(row.channel - channel)
            val overlap = when {
                distance == 0 -> 1.0
                distance == 1 -> 0.72
                distance == 2 -> 0.42
                distance == 3 -> 0.18
                else -> 0.04
            }
            val signalWeight = Math.pow(10.0, (row.rssi.coerceIn(-100, -30) + 100) / 20.0)
            overlap * signalWeight
        }
        return candidates.minByOrNull { score(it) }
    }

    @Deprecated("Deprecated Android callback")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) requestAndScan()
        else Toast.makeText(this, "Izin lokasi diperlukan oleh Android untuk hasil pemindaian WiFi.", Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        if (receiverRegistered) unregisterReceiver(scanReceiver)
        super.onDestroy()
    }
}
