package com.mobila.optimize

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val BgColor = Color(0xFF100B19)
private val CardColor = Color(0xFF1D1429)
private val CardColor2 = Color(0xFF291B39)
private val PurpleColor = Color(0xFF8D55D8)
private val LilacColor = Color(0xFFC9A5F4)
private val MutedColor = Color(0xFFB8A9C8)
private val WarnColor = Color(0xFFFFB74D)

private val resumeTick = mutableStateOf(0)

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
            ) { Root() }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.value = resumeTick.value + 1
    }
}

private class ToolAction(
    val title: String,
    val explain: String,
    val run: suspend (Context) -> String
)

private class PermReq(val title: String, val message: String, val open: () -> Unit)

private suspend fun runFreeFire(c: Context): String {
    val pkg = freeFirePackage(c)
        ?: return "Free Fire não encontrado neste aparelho. Instale o jogo e tente de novo."
    val before = readStatus(c).ramFreeMb
    freeBackgroundApps(c, setOf(pkg))
    delay(1200)
    val after = readStatus(c).ramFreeMb
    val dnd: String
    if (hasDndAccess(c)) {
        setDnd(c, true)
        dnd = "Não perturbar: ligado (só alarmes). Desligue em Ajustes quando terminar."
    } else {
        dnd = "Não perturbar: não ligado (sem autorização; você pode autorizar em Ajustes)."
    }
    Toast.makeText(c, "RAM livre: $before → $after MB. Abrindo o Free Fire...", Toast.LENGTH_LONG).show()
    launchApp(c, pkg)
    return "RAM livre: $before MB → $after MB.\n$dnd\nFree Fire aberto."
}

private val FreeFireAction = ToolAction(
    "Otimizar e abrir Free Fire",
    "Vai encerrar processos em segundo plano (menos o jogo, o sistema e apps de segurança), ligar o modo Não perturbar só se você já autorizou, e abrir o Free Fire. A RAM liberada fica disponível para o jogo, mas o Android não permite reservar RAM só para um app.",
    { c -> runFreeFire(c) }
)

private val RamAction = ToolAction(
    "Liberar RAM",
    "Encerra processos em segundo plano para liberar memória. Apps de segurança e do sistema não são tocados, e o Android pode reabrir alguns apps sozinho.",
    { c ->
        val before = readStatus(c).ramFreeMb
        freeBackgroundApps(c)
        delay(1500)
        val after = readStatus(c).ramFreeMb
        "RAM livre: $before MB → $after MB."
    }
)

@Composable
private fun Root() {
    val ctx = LocalContext.current
    var stage by remember { mutableStateOf(0) }
    when (stage) {
        0 -> SplashScreen { stage = if (isUnlocked(ctx)) 2 else 1 }
        1 -> LoginScreen { stage = 2 }
        else -> MobilaApp { setUnlocked(ctx, false); stage = 1 }
    }
}

@Composable
private fun SplashScreen(onDone: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    val appear by animateFloatAsState(targetValue = if (started) 1f else 0f, animationSpec = tween(900), label = "appear")
    val progress by animateFloatAsState(targetValue = if (started) 1f else 0f, animationSpec = tween(2200), label = "progress")
    val infinite = rememberInfiniteTransition(label = "pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(animation = tween(800), repeatMode = RepeatMode.Reverse),
        label = "pulseValue"
    )
    LaunchedEffect(Unit) {
        started = true
        delay(2500)
        onDone()
    }
    Column(
        Modifier.fillMaxSize().background(BgColor).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(110.dp)
                .graphicsLayer {
                    scaleX = pulse * (0.6f + 0.4f * appear)
                    scaleY = pulse * (0.6f + 0.4f * appear)
                    alpha = appear
                }
                .background(PurpleColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text(
            "MOBILA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 30.sp,
            modifier = Modifier.graphicsLayer { alpha = appear }
        )
        Text(
            "OPTIMIZE", color = LilacColor, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, fontSize = 14.sp,
            modifier = Modifier.graphicsLayer { alpha = appear }
        )
        Spacer(Modifier.height(36.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(0.6f),
            color = LilacColor,
            trackColor = CardColor2
        )
        Spacer(Modifier.height(10.dp))
        Text("Carregando...", color = MutedColor, fontSize = 12.sp)
    }
}

@Composable
private fun LoginScreen(onOk: () -> Unit) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().background(BgColor).padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("MOBILA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 28.sp)
        Text("OPTIMIZE", color = LilacColor, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text("Acesso restrito", color = MutedColor, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = key, onValueChange = { key = it },
            label = { Text("Key") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = pass, onValueChange = { pass = it },
            label = { Text("Senha") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = WarnColor, fontSize = 13.sp)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                if (checkLogin(key, pass)) {
                    setUnlocked(ctx, true)
                    onOk()
                } else {
                    error = "Key ou senha inválida."
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PurpleColor, contentColor = Color.White)
        ) { Text("ENTRAR", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun MobilaApp(onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf(readStatus(ctx)) }
    var pending by remember { mutableStateOf<ToolAction?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf(readHistory(ctx)) }
    var permReq by remember { mutableStateOf<PermReq?>(null) }
    var dndOn by remember { mutableStateOf(false) }
    var rotateOn by remember { mutableStateOf(false) }
    var brightPct by remember { mutableStateOf(0) }
    var timeoutSec by remember { mutableStateOf(0) }
    var showDisabled by remember { mutableStateOf(false) }
    var appList by remember { mutableStateOf<List<AppRow>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(false) }
    val tick = resumeTick.value
    val ffPkg = remember(tick) { freeFirePackage(ctx) }
    val usageOk = remember(tick) { hasUsageAccess(ctx) }

    LaunchedEffect(Unit) {
        while (true) {
            status = readStatus(ctx)
            delay(2000)
        }
    }
    LaunchedEffect(tick) {
        dndOn = isDndOn(ctx)
        rotateOn = isAutoRotate(ctx)
        brightPct = brightnessPct(ctx)
        timeoutSec = screenTimeoutSec(ctx)
    }
    LaunchedEffect(tab, showDisabled, tick) {
        if (tab == 2) {
            loadingApps = true
            appList = withContext(Dispatchers.IO) {
                try {
                    if (showDisabled) disabledApps(ctx)
                    else if (hasUsageAccess(ctx)) unusedApps(ctx)
                    else emptyList()
                } catch (e: Exception) {
                    emptyList()
                }
            }
            loadingApps = false
        }
    }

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

    fun logAndToast(msg: String) {
        addHistory(ctx, msg)
        history = readHistory(ctx)
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    fun askWrite() {
        permReq = PermReq(
            "Autorização necessária",
            "Para mudar essa configuração o Android pede uma autorização única. Toque em PERMITIR, ative a chave do Mobila Optimize e volte ao app."
        ) { requestWriteSettings(ctx) }
    }

    fun askDnd() {
        permReq = PermReq(
            "Autorização necessária",
            "Para ligar o Não perturbar o Android pede uma autorização única. Toque em PERMITIR, ative o Mobila Optimize na lista e volte ao app."
        ) { requestDndAccess(ctx) }
    }

    fun askUsage() {
        permReq = PermReq(
            "Autorização necessária",
            "Para saber quais apps você não usa, o Android pede a permissão de acesso ao uso. Toque em PERMITIR, ative o Mobila Optimize na lista e volte ao app. O app só lê quando cada um foi aberto pela última vez."
        ) { ctx.openSettings(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS) }
    }

    Scaffold(
        containerColor = BgColor,
        bottomBar = {
            NavigationBar(containerColor = CardColor) {
                NavTab(tab == 0, Icons.Default.Home, "Início") { tab = 0 }
                NavTab(tab == 1, Icons.Default.Tune, "Ajustes") { tab = 1 }
                NavTab(tab == 2, Icons.Default.Apps, "Apps") { tab = 2 }
                NavTab(tab == 3, Icons.Default.History, "Histórico") { tab = 3 }
                NavTab(tab == 4, Icons.Default.Info, "Sobre") { tab = 4 }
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
                    FreeFireCard(ffPkg != null) { if (!busy) pending = FreeFireAction }
                    Spacer(Modifier.height(14.dp))
                    StatusCard(status)
                    Spacer(Modifier.height(14.dp))
                    FeatureTile("Liberar RAM", "Encerra processos em segundo plano", Icons.Default.Memory) {
                        if (!busy) pending = RamAction
                    }
                }
                1 -> {
                    SectionLabel("AJUSTES RÁPIDOS")
                    SwitchRow("Não perturbar (só alarmes)", "Silencia notificações para jogar", dndOn) { want ->
                        if (hasDndAccess(ctx)) {
                            setDnd(ctx, want)
                            dndOn = want
                            logAndToast(if (want) "Não perturbar ligado" else "Não perturbar desligado")
                        } else {
                            askDnd()
                        }
                    }
                    SwitchRow("Rotação automática", "Gira a tela sozinha", rotateOn) { want ->
                        if (canWriteSettings(ctx)) {
                            setAutoRotate(ctx, want)
                            rotateOn = want
                            logAndToast(if (want) "Rotação automática ligada" else "Rotação automática desligada")
                        } else {
                            askWrite()
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Brilho da tela", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(20, 50, 80, 100).forEach { p ->
                            OptionChip("$p%", abs(brightPct - p) <= 10) {
                                if (canWriteSettings(ctx)) {
                                    setBrightness(ctx, p)
                                    brightPct = p
                                    logAndToast("Brilho em $p%")
                                } else {
                                    askWrite()
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Tempo para a tela apagar", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "30 s", 60 to "1 min", 120 to "2 min", 300 to "5 min").forEach { (sec, label) ->
                            OptionChip(label, timeoutSec == sec) {
                                if (canWriteSettings(ctx)) {
                                    setScreenTimeout(ctx, sec)
                                    timeoutSec = sec
                                    logAndToast("Tela apaga em $label")
                                } else {
                                    askWrite()
                                }
                            }
                        }
                    }
                }
                2 -> {
                    SectionLabel("APPS")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionChip("Sem uso (30 dias)", !showDisabled) { showDisabled = false }
                        OptionChip("Desativados", showDisabled) { showDisabled = true }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Apps de segurança, do sistema e do fabricante ficam protegidos e não aparecem aqui. Toque em um app para abrir a tela dele no Android, onde ficam os botões Desativar, Ativar e Desinstalar.",
                        color = MutedColor, fontSize = 12.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    if (!showDisabled && !usageOk) {
                        Button(
                            onClick = { askUsage() },
                            colors = ButtonDefaults.buttonColors(containerColor = PurpleColor, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("DAR PERMISSÃO PARA VER APPS SEM USO") }
                    } else if (loadingApps) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = LilacColor, trackColor = CardColor2)
                    } else if (appList.isEmpty()) {
                        Text(
                            if (showDisabled) "Nenhum app desativado." else "Nenhum app sem uso encontrado.",
                            color = MutedColor, fontSize = 13.sp
                        )
                    } else {
                        appList.forEach { row ->
                            AppRowItem(row, showDisabled) { openAppDetails(ctx, row.pkg) }
                        }
                    }
                }
                3 -> {
                    SectionLabel("HISTÓRICO")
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
                    SectionLabel("SOBRE")
                    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(18.dp)) {
                        Text(
                            "Mobila Optimize 3.0.0\n\n" +
                                "Toda ação pede a sua autorização antes.\n\n" +
                                "Limites do Android: um app comum não limpa o cache de outros apps, não reserva RAM para um único app e não desativa apps sozinho. Por isso o app encerra processos em segundo plano e abre a tela oficial de cada app para você confirmar.\n\n" +
                                "Nenhum app garante FPS: o que ajuda de verdade é liberar RAM, silenciar notificações e deixar o aparelho frio.",
                            color = MutedColor, fontSize = 13.sp, modifier = Modifier.padding(16.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { onLogout() },
                        colors = ButtonDefaults.buttonColors(containerColor = CardColor2, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("BLOQUEAR O APP") }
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
    permReq?.let { p ->
        AlertDialog(
            onDismissRequest = { permReq = null },
            title = { Text(p.title) },
            text = { Text(p.message) },
            confirmButton = { TextButton(onClick = { permReq = null; p.open() }) { Text("PERMITIR") } },
            dismissButton = { TextButton(onClick = { permReq = null }) { Text("CANCELAR") } },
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
private fun RowScope.NavTab(selected: Boolean, icon: ImageVector, label: String, onClick: () -> Unit) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(label, fontSize = 10.sp, maxLines = 1) }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = MutedColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(9.dp))
}

@Composable
private fun FreeFireCard(installed: Boolean, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardColor2), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SportsEsports, contentDescription = null, tint = LilacColor)
                Spacer(Modifier.width(10.dp))
                Text("MODO FREE FIRE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Libera RAM, silencia notificações (se autorizado) e abre o jogo.",
                color = MutedColor, fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (installed) "Free Fire encontrado neste aparelho." else "Free Fire não encontrado neste aparelho.",
                color = if (installed) LilacColor else WarnColor, fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PurpleColor, contentColor = Color.White)
            ) { Text("OTIMIZAR E ABRIR", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun StatusCard(s: DeviceStatus) {
    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("MONITOR EM TEMPO REAL", color = LilacColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            StatusLine("RAM livre", "${s.ramFreeMb} MB de ${s.ramTotalMb} MB")
            StatusLine("Armazenamento livre", "%.1f GB de %.1f GB".format(s.storageFreeGb, s.storageTotalGb))
            StatusLine("Bateria", if (s.batteryPct >= 0) "${s.batteryPct}%" else "indisponível")
            StatusLine("Temperatura", if (s.tempC > 0) "%.1f °C".format(s.tempC) else "indisponível")
            if (s.tempC >= 42f) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Aparelho quente: pode reduzir o FPS. Deixe esfriar um pouco.",
                    color = WarnColor, fontSize = 12.sp
                )
            }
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
                Icon(icon, contentDescription = null, tint = LilacColor)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, color = MutedColor, fontSize = 11.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = LilacColor)
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
        colors = CardDefaults.cardColors(containerColor = CardColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, color = MutedColor, fontSize = 11.sp)
            }
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun OptionChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (selected) PurpleColor else CardColor2, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AppRowItem(row: AppRow, showDisabled: Boolean, onClick: () -> Unit) {
    val tag = if (row.system) " • sistema" else ""
    val sub = if (showDisabled) {
        "Desativado$tag • toque para ativar"
    } else if (row.days >= 9999) {
        "Sem registro de uso$tag • toque para abrir"
    } else {
        "Sem uso há ${row.days} dias$tag • toque para abrir"
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = CardColor),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(row.label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(sub, color = MutedColor, fontSize = 11.sp)
        }
    }
}
