package com.tembed.remote.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tembed.remote.ConnStatus
import com.tembed.remote.DeviceState
import com.tembed.remote.RemoteController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- entry point

@Composable
fun TembedApp(controller: RemoteController, onOpenWifiSettings: () -> Unit) {
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { controller.connect() }

    LaunchedEffect(controller.message) {
        if (controller.message != null) {
            delay(3200)
            controller.clearMessage()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2500)
            if (controller.status == ConnStatus.ONLINE && !controller.busy) {
                controller.refresh()
            }
        }
    }

    Backdrop {
        val state = controller.state
        when {
            state == null -> ConnectScreen(controller, scope, onOpenWifiSettings)
            !state.mob -> MobileOffScreen(controller, state, scope)
            else -> Dashboard(controller, state, scope)
        }

        controller.message?.let { text ->
            MessagePill(text, Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp))
        }

        if (controller.busy) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Brush.horizontalGradient(listOf(Cyan, Violet)))
            )
        }
    }
}

@Composable
private fun Backdrop(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF08101D), Color(0xFF05070E), Color(0xFF070611))
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Cyan.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.9f, size.height * 0.02f),
                    radius = size.width * 0.85f,
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.9f, size.height * 0.02f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Violet.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.02f, size.height * 0.62f),
                    radius = size.width * 0.75f,
                ),
                radius = size.width * 0.75f,
                center = Offset(size.width * 0.02f, size.height * 0.62f),
            )
        }
        content()
    }
}

// ---------------------------------------------------------------- connect

@Composable
private fun ConnectScreen(
    c: RemoteController,
    scope: CoroutineScope,
    onOpenWifiSettings: () -> Unit,
) {
    var manual by remember { mutableStateOf("192.168.4.1") }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoBadge()
            Spacer(Modifier.width(14.dp))
            Column {
                MonoLabel("T-EMBED", Cyan)
                Text(
                    "Remote",
                    style = TextStyle(
                        color = TextMain,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                    ),
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(SurfaceDark)
                .border(1.dp, Line, RoundedCornerShape(26.dp))
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Radar()
                Spacer(Modifier.height(6.dp))
                Text(
                    when (c.status) {
                        ConnStatus.SCANNING -> "Looking for your repeater"
                        ConnStatus.ERROR -> "No device found"
                        else -> "Connecting"
                    },
                    style = TextStyle(color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    c.error ?: "Scanning this Wi-Fi and 192.168.4.1",
                    style = TextStyle(color = TextDim, fontSize = 12.sp, textAlign = TextAlign.Center),
                    modifier = Modifier.padding(horizontal = 28.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        GradientButton(
            text = "SCAN AGAIN",
            enabled = c.status != ConnStatus.SCANNING,
        ) { scope.launch { c.connect() } }

        Spacer(Modifier.height(10.dp))

        GhostButton("OPEN WI-FI SETTINGS", onOpenWifiSettings)

        Spacer(Modifier.height(18.dp))

        CardBox {
            MonoLabel("MANUAL ADDRESS", TextDim)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = manual,
                    onValueChange = { manual = it },
                    singleLine = true,
                    label = { Text("Device IP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceHi)
                        .border(1.dp, Line, RoundedCornerShape(14.dp))
                        .clickable(enabled = !c.busy) { scope.launch { c.connectTo(manual) } }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("GO", style = TextStyle(color = Cyan, fontWeight = FontWeight.Bold, letterSpacing = 2.sp))
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        CardBox {
            MonoLabel("AFTER A FACTORY RESET", Warn)
            Spacer(Modifier.height(8.dp))
            HintRow("Hotspot", "T-Embed-Net")
            HintRow("Password", "wifishare")
            HintRow("Address", "192.168.4.1")
            Spacer(Modifier.height(8.dp))
            Text(
                "Join that Wi-Fi on your phone, then scan again. The app finds the device on whatever subnet it uses.",
                style = TextStyle(color = TextDim, fontSize = 12.sp, lineHeight = 17.sp),
            )
        }
    }
}

// ---------------------------------------------------------------- mobile off

@Composable
private fun MobileOffScreen(c: RemoteController, s: DeviceState, scope: CoroutineScope) {
    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoBadge()
            Spacer(Modifier.width(14.dp))
            Column {
                MonoLabel("CONNECTED", Good)
                Text(
                    s.apSsid.ifBlank { "T-Embed" },
                    style = TextStyle(color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Warn.copy(alpha = 0.16f), SurfaceDark)))
                .border(1.dp, Warn.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
                .padding(22.dp)
        ) {
            Column {
                Text("🔒", style = TextStyle(fontSize = 26.sp))
                Spacer(Modifier.height(10.dp))
                Text(
                    "Mobile control is off",
                    style = TextStyle(color = TextMain, fontSize = 21.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "The device is answering but the app is not allowed to change anything yet. Turn it on here, or on the device under Settings → Mobile ctl.",
                    style = TextStyle(color = TextDim, fontSize = 13.sp, lineHeight = 19.sp),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        CardBox {
            SwitchRow(
                title = "Allow mobile app control",
                sub = "Reads status and changes settings over Wi-Fi",
                checked = false,
                onChange = { on -> scope.launch { c.setMobile(on) } },
            )
        }

        Spacer(Modifier.height(18.dp))
        GhostButton("SCAN AGAIN") { scope.launch { c.connect() } }
    }
}

// ---------------------------------------------------------------- dashboard

@Composable
private fun Dashboard(c: RemoteController, s: DeviceState, scope: CoroutineScope) {
    var confirmIp by remember { mutableStateOf(false) }

    var formReady by remember { mutableStateOf(false) }
    var apSsid by remember { mutableStateOf("") }
    var apPass by remember { mutableStateOf("") }
    var chan by remember { mutableStateOf("6") }
    var lan by remember { mutableStateOf("4") }
    var upSsid by remember { mutableStateOf("") }
    var upPass by remember { mutableStateOf("") }
    var repeater by remember { mutableStateOf(false) }
    var macMode by remember { mutableStateOf(1) }
    var clone by remember { mutableStateOf("") }

    LaunchedEffect(s.apSsid, s.apPass, s.upSsid, s.lan, s.chan, s.repeater, s.macMode, s.clone) {
        if (!formReady) {
            apSsid = s.apSsid
            apPass = s.apPass
            upSsid = s.upSsid
            upPass = ""
            chan = s.chan.toString()
            lan = s.lan.toString()
            repeater = s.repeater
            macMode = s.macMode
            clone = s.clone
            formReady = true
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = 30.dp)
    ) {
        DashboardHeader(c, s, scope)
        Spacer(Modifier.height(14.dp))
        HeroCard(s)
        Spacer(Modifier.height(12.dp))
        StatGrid(s)
        Spacer(Modifier.height(14.dp))
        GradientButton("CHANGE IP  →", enabled = !c.busy) { confirmIp = true }
        Spacer(Modifier.height(14.dp))

        CardBox {
            MonoLabel("CONTROLS")
            Spacer(Modifier.height(4.dp))
            SwitchRow(
                title = "Radio",
                sub = if (s.radio) "Hotspot and repeater are on" else "Everything is off",
                checked = s.radio,
                enabled = !c.busy,
            ) { on ->
                scope.launch { c.set(mapOf("radio" to if (on) "1" else "0"), waitMs = 3200) }
            }
            DividerLine()
            SwitchRow(
                title = "Hidden Wi-Fi",
                sub = "Stop broadcasting the hotspot name",
                checked = s.hidden,
                enabled = !c.busy,
            ) { on ->
                scope.launch { c.set(mapOf("hidden" to if (on) "1" else "0"), waitMs = 3200) }
            }
            DividerLine()
            SwitchRow(
                title = "Auto change IP",
                sub = "New identity after repeated upstream failures",
                checked = s.auto,
                enabled = !c.busy,
            ) { on ->
                scope.launch { c.set(mapOf("autorot" to if (on) "1" else "0"), waitMs = 900) }
            }
            DividerLine()
            SwitchRow(
                title = "Move hotspot subnet too",
                sub = "Also change 192.168.x.1 on every IP change",
                checked = s.rotLan,
                enabled = !c.busy,
            ) { on ->
                scope.launch { c.set(mapOf("rotlan" to if (on) "1" else "0"), waitMs = 900) }
            }
            DividerLine()
            SwitchRow(
                title = "Mobile control",
                sub = "Allow this app to talk to the device",
                checked = s.mob,
                enabled = !c.busy,
            ) { on ->
                scope.launch { c.setMobile(on) }
            }
        }

        Spacer(Modifier.height(14.dp))

        CardBox {
            MonoLabel("MODE")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Segment("HOTSPOT", !repeater, Modifier.weight(1f)) { repeater = false }
                Segment("REPEATER", repeater, Modifier.weight(1f)) { repeater = true }
            }
            Spacer(Modifier.height(14.dp))
            MonoLabel("HOTSPOT")
            Spacer(Modifier.height(10.dp))
            Field("Name", apSsid, { apSsid = it })
            Field("Password (8-63)", apPass, { apPass = it }, password = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Channel", chan, { chan = it }, number = true, modifier = Modifier.weight(1f))
                Field("Subnet (2-254)", lan, { lan = it }, number = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            MonoLabel("UPSTREAM")
            Spacer(Modifier.height(10.dp))
            Field("Network name", upSsid, { upSsid = it })
            Field("Password", upPass, { upPass = it }, password = true)

            Spacer(Modifier.height(14.dp))
            MonoLabel("IDENTITY")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Segment("FACTORY", macMode == 0, Modifier.weight(1f)) { macMode = 0 }
                Segment("RANDOM", macMode == 1, Modifier.weight(1f)) { macMode = 1 }
                Segment("CLONED", macMode == 2, Modifier.weight(1f)) { macMode = 2 }
            }
            if (macMode == 2) {
                Spacer(Modifier.height(10.dp))
                Field("Cloned MAC", clone, { clone = it })
            }
            Spacer(Modifier.height(16.dp))
            GradientButton("SAVE AND APPLY", enabled = !c.busy) {
                scope.launch {
                    c.set(
                        mapOf(
                            "mode" to if (repeater) "1" else "0",
                            "assid" to apSsid.trim(),
                            "apass" to apPass,
                            "chan" to chan.trim(),
                            "lan" to lan.trim(),
                            "ussid" to upSsid.trim(),
                            "upass" to upPass,
                            "macmode" to macMode.toString(),
                        ) + if (macMode == 2 && clone.isNotBlank()) mapOf("macclone" to clone.trim()) else emptyMap(),
                        waitMs = 3600,
                    )
                    formReady = false
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Changing the hotspot name, password or subnet disconnects this app for a moment. Reconnect to the new network and scan again.",
                style = TextStyle(color = TextDim, fontSize = 11.sp, lineHeight = 16.sp),
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            "Factory reset stays on the device. Screen brightness and the LED are device-only too.",
            style = TextStyle(color = TextDim, fontSize = 11.5.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Firmware ${s.fw.ifBlank { "?" }} · ${c.host} · pulled ${s.uptime}",
            style = TextStyle(color = TextDim.copy(alpha = 0.7f), fontSize = 10.5.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        GhostButton("DISCONNECT") {
            scope.launch { c.connect() }
        }
    }

    if (confirmIp) {
        AlertDialog(
            onDismissRequest = { confirmIp = false },
            containerColor = SurfaceHi,
            title = { Text("Change IP?", color = TextMain, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "The repeater takes a new MAC address and DHCP hostname and asks your router for a fresh lease. The hotspot name and password stay the same.",
                    color = TextDim,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmIp = false
                    scope.launch { c.changeIp() }
                }) { Text("CHANGE", color = Cyan, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmIp = false }) { Text("CANCEL", color = TextDim) }
            },
        )
    }
}

@Composable
private fun DashboardHeader(c: RemoteController, s: DeviceState, scope: CoroutineScope) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            MonoLabel("T-EMBED REMOTE", Cyan)
            Spacer(Modifier.height(3.dp))
            Text(
                s.apSsid.ifBlank { "Repeater" },
                style = TextStyle(color = TextMain, fontSize = 23.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
        StatusPill(s, c.status) { scope.launch { c.refresh() } }
    }
}

@Composable
private fun StatusPill(s: DeviceState, status: ConnStatus, onTap: () -> Unit) {
    val online = status == ConnStatus.ONLINE
    val dot = when {
        !online -> Bad
        !s.radio -> Warn
        s.repeater && !s.connected -> Warn
        else -> Good
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(SurfaceDark)
            .border(1.dp, Line, RoundedCornerShape(50))
            .clickable { onTap() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(7.dp))
        Text(
            when {
                !online -> "OFFLINE"
                !s.radio -> "RADIO OFF"
                s.repeater && !s.connected -> "NO UPSTREAM"
                else -> "ONLINE"
            },
            style = TextStyle(color = TextMain, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
        )
    }
}

@Composable
private fun HeroCard(s: DeviceState) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Cyan.copy(alpha = 0.20f), Violet.copy(alpha = 0.14f), SurfaceDark)
                )
            )
            .border(1.dp, Cyan.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
            .padding(18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonoLabel(if (s.repeater) "REPEATER" else "HOTSPOT", Cyan)
                Spacer(Modifier.weight(1f))
                MonoLabel(if (s.radio) "RUNNING" else "STOPPED", if (s.radio) Good else Bad)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    s.clients.toString(),
                    style = TextStyle(
                        color = TextMain,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1).sp,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (s.clients == 1) "client" else "clients",
                    style = TextStyle(color = TextDim, fontSize = 14.sp),
                    modifier = Modifier.padding(bottom = 9.dp),
                )
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        if (s.battery >= 0) "${s.battery}%" else "--",
                        style = TextStyle(
                            color = if (s.battery in 0..20) Bad else TextMain,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text("battery", style = TextStyle(color = TextDim, fontSize = 11.sp))
                }
            }
            Spacer(Modifier.height(12.dp))
            BatteryBar(s.battery)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                MiniStat("SIGNAL", if (s.repeater && s.connected) "${s.rssi} dBm" else "—")
                MiniStat("UPSTREAM", if (s.repeater && s.connected) s.upIp else "offline")
                MiniStat("IP CHANGES", s.rot.toString())
            }
        }
    }
}

@Composable
private fun BatteryBar(pct: Int) {
    val value = if (pct < 0) 0f else (pct.coerceIn(0, 100) / 100f)
    val color = when {
        pct < 0 -> Line
        pct <= 20 -> Bad
        pct <= 45 -> Warn
        else -> Good
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(CircleShape)
            .background(Line.copy(alpha = 0.6f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(if (pct < 0) 0.02f else value)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.6f), color)))
        )
    }
}

@Composable
private fun StatGrid(s: DeviceState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("HOTSPOT IP", if (s.radio) s.apIp else "off", Modifier.weight(1f))
            StatTile("UPSTREAM IP", if (s.connected) s.upIp else "—", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("IDENTITY", s.identity.replaceFirstChar { it.uppercase() }, Modifier.weight(1f))
            StatTile("MAC", if (s.upMac == "factory") "factory" else shortMac(s.upMac), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("WIFI", s.apSsid, Modifier.weight(1f))
            StatTile("SUBNET", "192.168.${s.lan}.1", Modifier.weight(1f))
        }
    }
}

private fun shortMac(mac: String): String =
    if (mac.length >= 17) "…${mac.substring(9)}" else mac

// ---------------------------------------------------------------- pieces

@Composable
private fun Radar() {
    val transition = rememberInfiniteTransition(label = "radar")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Restart),
        label = "pulse",
    )
    Canvas(Modifier.fillMaxWidth().height(168.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val base = size.minDimension * 0.17f

        for (i in 0..2) {
            val p = (pulse + i / 3f) % 1f
            drawCircle(
                color = Cyan.copy(alpha = (1f - p) * 0.30f),
                radius = base + p * size.minDimension * 0.34f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Cyan.copy(alpha = 0.30f), Violet.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(cx, cy),
                radius = base * 1.5f,
            ),
            radius = base * 1.5f,
            center = Offset(cx, cy),
        )

        for (i in 0..2) {
            val r = base * (0.55f + i * 0.45f)
            drawArc(
                color = if (i == 2) Violet else Cyan,
                startAngle = 215f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        drawCircle(color = TextMain, radius = 4.dp.toPx(), center = Offset(cx, cy + base * 0.2f))
    }
}

@Composable
private fun LogoBadge() {
    Box(
        Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Cyan, Violet))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "TE",
            style = TextStyle(color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp),
        )
    }
}

@Composable
private fun CardBox(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(SurfaceDark)
            .border(1.dp, Line, RoundedCornerShape(24.dp))
            .padding(16.dp),
        content = content,
    )
}

@Composable
private fun SwitchRow(
    title: String,
    sub: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Medium))
            Spacer(Modifier.height(2.dp))
            Text(sub, style = TextStyle(color = TextDim, fontSize = 11.5.sp))
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Cyan,
                checkedBorderColor = Cyan,
                uncheckedThumbColor = TextDim,
                uncheckedTrackColor = SurfaceHi,
                uncheckedBorderColor = Line,
            ),
        )
    }
}

@Composable
private fun DividerLine() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Line.copy(alpha = 0.6f)))
}

@Composable
private fun Segment(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Cyan.copy(alpha = 0.16f) else SurfaceHi)
            .border(1.dp, if (selected) Cyan else Line, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = TextStyle(
                color = if (selected) Cyan else TextDim,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            ),
        )
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    password: Boolean = false,
    number: Boolean = false,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        colors = fieldColors(),
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextMain,
    unfocusedTextColor = TextMain,
    focusedBorderColor = Cyan,
    unfocusedBorderColor = Line,
    focusedLabelColor = Cyan,
    unfocusedLabelColor = TextDim,
    cursorColor = Cyan,
    focusedContainerColor = SurfaceHi.copy(alpha = 0.5f),
    unfocusedContainerColor = SurfaceHi.copy(alpha = 0.3f),
)

@Composable
private fun GradientButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (enabled) Brush.horizontalGradient(listOf(Cyan, Violet))
                else Brush.horizontalGradient(listOf(Line, Line))
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = TextStyle(
                color = if (enabled) Ink else TextDim,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            ),
        )
    }
}

@Composable
private fun GhostButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, Line, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = TextStyle(color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp),
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceDark)
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .padding(13.dp)
    ) {
        MonoLabel(label)
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            style = TextStyle(color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        MonoLabel(label, TextDim)
        Spacer(Modifier.height(2.dp))
        Text(value, style = TextStyle(color = TextMain, fontSize = 12.5.sp, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun HintRow(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(key, style = TextStyle(color = TextDim, fontSize = 12.5.sp), modifier = Modifier.weight(1f))
        Text(value, style = TextStyle(color = TextMain, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = Mono))
    }
}

@Composable
private fun MonoLabel(text: String, color: Color = TextDim) {
    Text(
        text.uppercase(),
        style = TextStyle(color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp),
    )
}

@Composable
private fun MessagePill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(50))
            .background(SurfaceHi)
            .border(1.dp, Line, RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(text, style = TextStyle(color = TextMain, fontSize = 12.5.sp), textAlign = TextAlign.Center)
    }
}
