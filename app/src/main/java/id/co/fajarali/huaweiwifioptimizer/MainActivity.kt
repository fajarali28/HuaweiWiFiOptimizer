package id.co.fajarali.huaweiwifioptimizer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val Navy = Color(0xFF0B1220)
private val Panel = Color(0xFF151F31)
private val Cyan = Color(0xFF38BDF8)
private val Muted = Color(0xFF9AA9BD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OptimizerScreen(
                onOpenAdmin = { startActivity(Intent(this, RouterWebActivity::class.java)) },
                onOpenAnalyzer = { startActivity(Intent(this, WifiAnalyzerActivity::class.java)) },
                onOpenOptimize = { startActivity(Intent(this, WifiAnalyzerActivity::class.java).putExtra("AUTO_OPTIMIZE", true)) },
                onOpenDiagnostics = { startActivity(Intent(this, NetworkDiagnosticsActivity::class.java)) },
                onCheck = { checkRouter() }
            )
        }
    }

    private suspend fun checkRouter(): Boolean = withContext(Dispatchers.IO) {
        try {
            val connection = URL("http://192.168.100.1/").openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 2500
            connection.readTimeout = 2500
            connection.instanceFollowRedirects = true
            val result = connection.responseCode in 200..399
            connection.disconnect()
            result
        } catch (_: Exception) { false }
    }
}

@Composable
private fun OptimizerScreen(
    onOpenAdmin: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenOptimize: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onCheck: suspend () -> Boolean
) {
    var checking by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Cyan, background = Navy, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Router, null, tint = Cyan, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("HUAWEI", fontSize = 12.sp, color = Muted, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text("WiFi Optimizer", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(color = Panel, shape = RoundedCornerShape(50)) {
                        Text("v0.3.0", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = Muted, fontSize = 11.sp)
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("ROUTER ANDA", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Huawei HG8145V5", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val statusColor = when (connected) { true -> Color(0xFF4ADE80); false -> Color(0xFFFBBF24); null -> Muted }
                        Surface(color = statusColor.copy(alpha = .14f), shape = RoundedCornerShape(50)) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Circle, null, tint = statusColor, modifier = Modifier.size(8.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(when (connected) { true -> "Router terhubung"; false -> "Belum terjangkau"; null -> "Belum diperiksa" }, color = statusColor, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("192.168.100.1", color = Muted, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                checking = true
                                connected = onCheck()
                                checking = false
                            }
                        },
                        enabled = !checking,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (checking) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Wifi, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (checking) "Memeriksa..." else "Periksa Koneksi Router")
                    }
                }

                Text("AKSES & OPTIMASI", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                ActionTile(Icons.Default.Language, "Admin Router", "Buka admin lokal; login dapat diingat aman", onOpenAdmin)
                ActionTile(Icons.Default.GraphicEq, "Analisis WiFi", "Pindai jaringan sekitar dan rekomendasi kanal", onOpenAnalyzer)
                ActionTile(Icons.Default.AutoAwesome, "Optimasi Sekali Sentuh", "Pindai 2.4/5 GHz lalu siapkan rekomendasi terbaik", onOpenOptimize)
                ActionTile(Icons.Default.Speed, "Speed Test & Ping", "Ukur kecepatan dan respons sosmed, game, streaming", onOpenDiagnostics)

                Spacer(Modifier.weight(1f))
                Text(
                    "Pemindaian memerlukan izin lokasi Android. Data scan diproses di perangkat. Perubahan router akan meminta konfirmasi.",
                    color = Muted, fontSize = 11.sp, lineHeight = 16.sp
                )
                Text("HUAWEI WIFI OPTIMIZER  •  PROJECT PREVIEW", color = Muted.copy(alpha = .65f), fontSize = 9.sp, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun ActionTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: (() -> Unit)?) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        color = Panel,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Cyan.copy(alpha = .13f), shape = RoundedCornerShape(12.dp)) {
                Icon(icon, null, tint = Cyan, modifier = Modifier.padding(11.dp).size(22.dp))
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, color = Muted, fontSize = 11.sp)
            }
            Icon(Icons.Default.ChevronRight, null, tint = Muted)
        }
    }
}
