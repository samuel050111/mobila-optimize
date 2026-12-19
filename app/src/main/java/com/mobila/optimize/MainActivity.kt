package com.mobila.optimize

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BgColor = Color(0xFF100B19)
private val CardColor = Color(0xFF1D1429)
private val CardColor2 = Color(0xFF291B39)
private val PurpleColor = Color(0xFF8D55D8)
private val LilacColor = Color(0xFFC9A5F4)
private val MutedColor = Color(0xFFB8A9C8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(16, 11, 25)
        window.navigationBarColor = android.graphics.Color.rgb(16, 11, 25)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = LilacColor, secondary = PurpleColor, background = BgColor,
                    surface = CardColor, onPrimary = Color.White, onBackground = Color.White,
                    onSurface = Color.White
                )
            ) { MobilaApp() }
        }
    }
}

private class ToolAction(
    val title: String,
    val subtitle: String,
    val explain: String,
    val icon: ImageVector,
    val run: suspend (Context) -> String
)

private fun buildActions(): List<ToolAction> = listOf(
    ToolAction(
        "Liberar apps em segundo plano",
        "Encerra processos em segundo plano dos apps instalados",
        "O app vai pedir ao Android para encerrar os processos em segundo plano dos seus aplicativos (menos este e a tela inicial). Apps que estiverem abertos na tela não são fechados e o Android pode reabrir alguns sozinho.",
        Icons.Default.Memory
    ) { c ->
        val before = readStatus(c).ramFreeMb
        val n = freeBackgroundApps(c)
        delay(1500)
        val after = readStatus(c).ramFreeMb
        "Pedido de encerramento enviado a $n apps.\nRAM livre: $before MB → $after MB."
    },
    ToolAction(
        "Modo Jogo",
        "Libera segundo plano e mede o ping antes de jogar",
        "Vai encerrar processos em segundo plano e depois testar a latência da sua conexão.",
        Icons.Default.SportsEsports
    ) { c ->
        val before = readStatus(c).ramFreeMb
        val n = freeBackgroundApps(c)
        delay(1500)
        val after = readStatus(c).ramFreeMb
        val ping = measurePing()
        val pingTxt = if (ping.isEmpty()) "Sem conexão para medir ping." else "Ping médio: ${ping.average().toLong()} ms."
        "Modo Jogo aplicado em $n apps.\nRAM livre: $before MB → $after MB.\n$pingTxt"
    },
    ToolAction(
        "Teste de ping",
        "Mede a latência real da sua internet",
        "O app fará 5 conexões rápidas ao servidor 1.1.1.1 (Cloudflare) para medir a latência. Nenhum dado seu é enviado.",
        Icons.Default.Wifi
    ) { _ ->
        val ping = measurePing()
        if (ping.isEmpty()) "Sem conexão com a internet."
        else "Média: ${ping.average().toLong()} ms\nMenor: ${ping.min()} ms\nMaior: ${ping.max()} ms\n(${ping.size} de 5 tentativas)"
    },
    ToolAction(
        "Limpar cache do Mobila",
        "Apaga os arquivos temporários deste aplicativo",
        "Apaga apenas o cache do próprio Mobila Optimize. O Android não permite que um app comum limpe o cache de outros apps.",
        Icons.Default.DeleteSweep
    ) { c ->
        val bytes = clearOwnCache(c)
        "Cache apagado: ${bytes / 1024} KB."
    },
    ToolAction(
        "Armazenamento do aparelho",
        "Abre a tela oficial para limpar cache e arquivos",
        "Vai abrir a tela de armazenamento do Android, onde você mesmo escolhe o que limpar.",
        Icons.Default.Storage
    ) { c ->
        if (c.openSettings(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) "Tela de armazenamento aberta."
        else "Não foi possível abrir essa tela; abri os Ajustes."
    },
    ToolAction(
        "Gerenciar aplicativos",
        "Ver, parar ou desativar apps",
        "Vai abrir a lista de aplicativos do Android, onde você pode forçar parada, limpar cache de cada app ou desativar.",
        Icons.Default.Apps
    ) { c ->
        if (c.openSettings(android.provider.Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)) "Lista de aplicativos aberta."
        else "Não foi possível abrir essa tela; abri os Ajustes."
    },
    ToolAction(
        "Animações do sistema",
        "Reduzir ou desligar animações para ganhar fluidez",
        "Vai abrir as Opções do desenvolvedor. Lá, ponha \"Escala de animação de janela\", \"Escala de transição\" e \"Escala de duração do animador\" em 0,5x ou desativada. O Android não permite que apps comuns mudem isso sozinhos.",
        Icons.Default.Tune
    ) { c ->
        if (c.openSettings(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            "Opções do desenvolvedor abertas. Se estiver desativada, ative em Ajustes > Sobre o telefone > toque 7 vezes em Número da versão."
        else "Opções do desenvolvedor indisponíveis. Abri os Ajustes: ative em Sobre o telefone > toque 7 vezes em Número da versão."
    },
    ToolAction(
        "Economia de bateria",
        "Abre as opções de economia do Android",
        "Vai abrir a tela de economia de bateria do Android, onde você decide ativar ou não.",
        Icons.Default.BatteryFull
    ) { c ->
        if (c.openSettings(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)) "Tela de economia de bateria aberta."
        else "Não foi possível abrir essa tela; abri os Ajustes."
    }
)

@Composable
private fun MobilaApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val actions = remember { buildActions() }
    var tab by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf(readStatus(ctx)) }
    var pending by remember { mutableStateOf<ToolAction?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf(readHistory(ctx)) }

    fun execute(a: ToolAction) {
        scope.launch {
            busy = true
            val msg = try {
                a.run(ctx)
            } catch (e: Exception) {
                "Não foi possível concluir: ${e.message}"
            }
            addHistory(ctx, a.title + " — " + msg.lines().first())
            history = readHistory(ctx)
            status = readStatus(ctx)
            busy = false
            result = msg
        }
    }

    Scaffold(
        containerColor = BgColor,
        bottomBar = {
            NavigationBar(containerColor = CardColor) {
                NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Início") })
                NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.History, null) }, label = { Text("Histórico") })
                NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.Info, null) }, label = { Text("Sobre") })
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp)
        ) {
            Text("MOBILA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 23.sp)
            Text("OPTIMIZE", color = LilacColor, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = LilacColor, trackColor = CardColor2)
                Spacer(Modifier.height(12.dp))
            }
            when (tab) {
                0 -> {
                    StatusCard(status) { status = readStatus(ctx) }
                    Spacer(Modifier.height(16.dp))
                    Text("FERRAMENTAS", color = MutedColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(9.dp))
                    actions.forEach { a ->
                        FeatureTile(a.title, a.subtitle, a.icon) { if (!busy) pending = a }
                    }
                }
                1 -> {
                    Text("HISTÓRICO", color = MutedColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(9.dp))
                    if (history.isEmpty()) {
                        Text("Nenhuma ação realizada ainda.", color = MutedColor, fontSize = 13.sp)
                    } else {
                        history.forEach {
                            Card(
                                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                colors = CardDefaults.cardColors(containerColor = CardColor),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text(it, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(12.dp)) }
                        }
                    }
                }
                else -> {
                    Text("SOBRE", color = MutedColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(9.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(18.dp)) {
                        Text(
                            "Mobila Optimize 2.0.0\n\n" +
                                "Toda ação pede a sua permissão antes de ser executada.\n\n" +
                                "Limites do Android: um app comum não consegue limpar o cache de outros apps, " +
                                "aumentar a RAM, nem alterar animações do sistema sozinho. Para isso o app abre " +
                                "as telas oficiais, onde você confirma.\n\n" +
                                "Liberar segundo plano pede ao Android para encerrar processos; o sistema pode reabri-los.",
                            color = MutedColor, fontSize = 13.sp, modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }

    pending?.let { a ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(a.title) },
            text = { Text(a.explain) },
            confirmButton = { TextButton(onClick = { pending = null; execute(a) }) { Text("PERMITIR") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("CANCELAR") } },
            containerColor = CardColor, titleContentColor = Color.White, textContentColor = MutedColor
        )
    }
    result?.let { r ->
        AlertDialog(
            onDismissRequest = { result = null },
            title = { Text("Resultado") },
            text = { Text(r) },
            confirmButton = { TextButton(onClick = { result = null }) { Text("OK") } },
            containerColor = CardColor, titleContentColor = Color.White, textContentColor = MutedColor
        )
    }
}

@Composable
private fun StatusCard(s: DeviceStatus, onRefresh: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("STATUS DO APARELHO", color = LilacColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, null, tint = LilacColor) }
            }
            StatusLine("RAM livre", "${s.ramFreeMb} MB de ${s.ramTotalMb} MB")
            StatusLine("Armazenamento livre", "%.1f GB de %.1f GB".format(s.storageFreeGb, s.storageTotalGb))
            StatusLine("Bateria", if (s.batteryPct >= 0) "${s.batteryPct}%" else "indisponível")
            StatusLine("Temperatura da bateria", if (s.tempC > 0) "%.1f °C".format(s.tempC) else "indisponível")
            StatusLine("Escala de animação", "${s.animScale}x")
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = MutedColor, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FeatureTile(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp).clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = CardColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(CardColor2, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = LilacColor)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, color = MutedColor, fontSize = 11.sp)
            }
            Icon(Icons.Default.ChevronRight, null, tint = LilacColor)
        }
    }
}
