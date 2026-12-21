/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.domain.RemoteCommandResult
import com.myai.afterimage.domain.RemoteHostProfile
import com.myai.afterimage.domain.RemoteSshSession
import com.myai.afterimage.domain.RemoteTarget
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.SectionRule
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class TerminalLine(
    val id: Long,
    val command: String,
    val output: String,
    val error: Boolean,
    val exitStatus: Int?,
    val elapsedMs: Long
)

@Composable
fun RemoteScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val session = remember {
        RemoteSshSession(
            fingerprintFor = AppGraph.prefs::sshHostFingerprint,
            rememberFingerprint = AppGraph.prefs::setSshHostFingerprint
        )
    }

    var hosts by remember { mutableStateOf(AppGraph.prefs.remoteHosts()) }
    var activeProfile by remember { mutableStateOf<RemoteHostProfile?>(null) }
    var editingProfile by remember { mutableStateOf<RemoteHostProfile?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<RemoteHostProfile?>(null) }

    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("22") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("") }
    var connecting by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var fingerprint by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var lines by remember { mutableStateOf<List<TerminalLine>>(emptyList()) }
    var commandHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var nextId by remember { mutableIntStateOf(1) }
    var runJob by remember { mutableStateOf<Job?>(null) }
    val terminalState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose {
            runJob?.cancel()
            session.close()
        }
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) terminalState.animateScrollToItem(lines.lastIndex)
    }

    fun resetConnection() {
        session.close()
        connected = false
        password = ""
        fingerprint = null
        running = false
        runJob = null
    }

    fun beginConnect(profile: RemoteHostProfile? = activeProfile) {
        if (connecting) return
        error = null
        connecting = true
        scope.launch {
            runCatching {
                session.connect(
                    RemoteTarget(
                        host = host.trim(),
                        port = port.toIntOrNull() ?: 22,
                        user = user.trim(),
                        password = password
                    )
                )
            }.onSuccess { fp ->
                connected = true
                fingerprint = fp.takeIf(String::isNotBlank)
                val saved = (profile ?: RemoteHostProfile(
                    id = "host_${host.trim()}_${port.toIntOrNull() ?: 22}",
                    label = host.trim(),
                    host = host.trim(),
                    port = port.toIntOrNull() ?: 22,
                    user = user.trim()
                )).copy(
                    host = host.trim(),
                    port = port.toIntOrNull() ?: 22,
                    user = user.trim(),
                    lastUsedAt = System.currentTimeMillis()
                )
                AppGraph.prefs.touchRemoteHost(saved)
                hosts = AppGraph.prefs.remoteHosts()
                activeProfile = saved
                password = ""
            }.onFailure {
                connected = false
                error = context.getString(
                    R.string.remote_error,
                    it.message?.take(180) ?: it.javaClass.simpleName
                )
            }
            connecting = false
        }
    }

    fun runCommand() {
        val text = command.trim()
        if (text.isBlank() || running || !connected) return
        running = true
        error = null
        val startedAt = System.currentTimeMillis()
        runJob = scope.launch {
            runCatching { session.execute(text) }
                .onSuccess { result ->
                    commandHistory = (listOf(text) + commandHistory.filterNot { it == text }).take(8)
                    lines = lines + result.toTerminalLine(nextId++, text, System.currentTimeMillis() - startedAt)
                    command = ""
                }
                .onFailure {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    error = context.getString(
                        R.string.remote_error,
                        it.message?.take(180) ?: it.javaClass.simpleName
                    )
                }
            running = false
            runJob = null
        }
    }

    fun stopCommand() {
        runJob?.cancel()
        runJob = null
        session.close()
        connected = false
        running = false
        error = context.getString(R.string.remote_stopped)
    }

    fun openEditor(profile: RemoteHostProfile?) {
        editingProfile = profile
        host = profile?.host.orEmpty()
        port = (profile?.port ?: 22).toString()
        user = profile?.user.orEmpty()
        password = ""
        showEditor = true
    }

    fun chooseHost(profile: RemoteHostProfile) {
        activeProfile = profile
        host = profile.host
        port = profile.port.toString()
        user = profile.user
        password = ""
        showEditor = false
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            AppTopBarSolid(
                title = stringResource(R.string.remote_workspace_title),
                onBack = {
                    resetConnection()
                    onBack()
                },
                actions = {
                    if (connected) {
                        AppTextButton(
                            text = stringResource(R.string.remote_disconnect),
                            onClick = ::resetConnection
                        )
                    }
                }
            )

            when {
                connected -> TerminalWorkspace(
                    profile = activeProfile,
                    fingerprint = fingerprint,
                    lines = lines,
                    command = command,
                    commandHistory = commandHistory,
                    running = running,
                    terminalState = terminalState,
                    onCommandChange = { command = it },
                    onRun = ::runCommand,
                    onStop = ::stopCommand,
                    onUseHistory = { command = it },
                    onClear = { lines = emptyList() },
                    onCopy = {
                        clipboard.setText(AnnotatedString(lines.joinToString("\n\n") { "${it.command}\n${it.output}" }))
                    }
                )
                showEditor || activeProfile != null -> ConnectionPanel(
                    profile = activeProfile,
                    editing = showEditor,
                    host = host,
                    port = port,
                    user = user,
                    password = password,
                    connecting = connecting,
                    fingerprint = fingerprint,
                    error = error,
                    onHost = { host = it },
                    onPort = { port = it },
                    onUser = { user = it },
                    onPassword = { password = it },
                    onConnect = { beginConnect() },
                    onCancel = {
                        showEditor = false
                        activeProfile = null
                        error = null
                    }
                )
                else -> RemoteLobby(
                    hosts = hosts,
                    error = error,
                    onChoose = ::chooseHost,
                    onAdd = { openEditor(null) },
                    onEdit = { openEditor(it) },
                    onDelete = { pendingDelete = it }
                )
            }
        }

        pendingDelete?.let { profile ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                containerColor = colors.surface,
                titleContentColor = colors.textPrimary,
                textContentColor = colors.textSecondary,
                title = { Text(stringResource(R.string.remote_delete_title)) },
                text = {
                    Text(stringResource(R.string.remote_delete_message, profile.label.ifBlank { profile.host }))
                },
                confirmButton = {
                    TextButton(onClick = {
                        AppGraph.prefs.deleteRemoteHost(profile.id)
                        hosts = AppGraph.prefs.remoteHosts()
                        pendingDelete = null
                    }) {
                        Text(stringResource(R.string.remote_delete_host), color = colors.danger)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) {
                        Text(stringResource(R.string.remote_cancel), color = colors.textTertiary)
                    }
                }
            )
        }

        error?.let { message ->
            if (!connected) {
                LaunchedEffect(message) {
                    kotlinx.coroutines.delay(2600)
                    error = null
                }
                AppToast(
                    text = message,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)
                )
            }
        }
    }
}

@Composable
private fun RemoteLobby(
    hosts: List<RemoteHostProfile>,
    error: String?,
    onChoose: (RemoteHostProfile) -> Unit,
    onAdd: () -> Unit,
    onEdit: (RemoteHostProfile) -> Unit,
    onDelete: (RemoteHostProfile) -> Unit
) {
    val colors = LocalLiyanColors.current
    LazyColumn(
        Modifier.fillMaxSize().contentMaxWidth(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(colors.surfaceRaised, colors.info.copy(alpha = if (colors.isDark) 0.12f else 0.08f))
                        )
                    )
                    .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Column {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(colors.info.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Computer, contentDescription = null, tint = colors.info, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.remote_lobby_title), color = colors.textPrimary, fontSize = LiyanType.headline.fontSize)
                    Spacer(Modifier.height(5.dp))
                    Text(
                        stringResource(R.string.remote_lobby_subtitle),
                        color = colors.textSecondary,
                        fontSize = LiyanType.body.fontSize,
                        lineHeight = LiyanType.body.lineHeight
                    )
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape)
                    .background(colors.brand)
                    .bounceClick(scaleDown = 0.97f, onClickLabel = stringResource(R.string.remote_add_host), onClick = onAdd)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.bg, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(7.dp))
                Text(stringResource(R.string.remote_add_host), color = colors.bg, fontSize = LiyanType.label.fontSize)
            }
        }
        item { SectionRule(stringResource(R.string.remote_saved_hosts)) }
        if (hosts.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surface)
                        .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(20.dp)).padding(16.dp)
                ) {
                    Text(stringResource(R.string.remote_no_hosts), color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.remote_no_hosts_hint), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                }
            }
        } else {
            items(hosts, key = { it.id }) { profile ->
                HostRow(profile, onChoose = { onChoose(profile) }, onEdit = { onEdit(profile) }, onDelete = { onDelete(profile) })
            }
        }
        error?.let {
            item {
                Text(
                    it,
                    color = colors.danger,
                    fontSize = LiyanType.caption.fontSize,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm))
                        .background(colors.danger.copy(alpha = 0.08f)).padding(12.dp)
                )
            }
        }
        item {
            Text(
                stringResource(R.string.remote_security),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                lineHeight = LiyanType.caption.lineHeight,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun HostRow(
    profile: RemoteHostProfile,
    onChoose: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(18.dp))
            .clickable(onClick = onChoose)
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(colors.info.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Dns, contentDescription = null, tint = colors.info, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(profile.label, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${profile.user}@${profile.host}:${profile.port}",
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (profile.lastUsedAt > 0) {
                Text(
                    stringResource(
                        R.string.remote_last_used,
                        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(profile.lastUsedAt))
                    ),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
            }
        }
        AppIconButton(stringResource(R.string.remote_edit_host), onEdit, visualSize = 34.dp) {
            Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(17.dp))
        }
        AppIconButton(stringResource(R.string.remote_delete_host), onDelete, visualSize = 34.dp) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.danger, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun ConnectionPanel(
    profile: RemoteHostProfile?,
    editing: Boolean,
    host: String,
    port: String,
    user: String,
    password: String,
    connecting: Boolean,
    fingerprint: String?,
    error: String?,
    onHost: (String) -> Unit,
    onPort: (String) -> Unit,
    onUser: (String) -> Unit,
    onPassword: (String) -> Unit,
    onConnect: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = LocalLiyanColors.current
    LazyColumn(
        Modifier.fillMaxSize().contentMaxWidth(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                if (editing) stringResource(R.string.remote_edit_title) else stringResource(R.string.remote_connect_title),
                color = colors.textPrimary,
                fontSize = LiyanType.headline.fontSize
            )
            Text(
                stringResource(R.string.remote_connect_subtitle),
                color = colors.textSecondary,
                fontSize = LiyanType.body.fontSize
            )
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.surface)
                    .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(22.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RemoteField(host, onHost, stringResource(R.string.remote_host), Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RemoteField(port, { onPort(it.filter(Char::isDigit).take(5)) }, stringResource(R.string.remote_port), Modifier.weight(0.7f), numeric = true)
                    RemoteField(user, onUser, stringResource(R.string.remote_user), Modifier.weight(1.3f))
                }
                RemoteField(password, onPassword, stringResource(R.string.remote_password), Modifier.fillMaxWidth(), secret = true)
                Text(
                    stringResource(R.string.remote_password_memory_only),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
            }
        }
        fingerprint?.let {
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
                        .background(colors.success.copy(alpha = 0.08f)).padding(12.dp)
                ) {
                    Text(stringResource(R.string.remote_fingerprint_title), color = colors.success, fontSize = LiyanType.caption.fontSize)
                    Text(it, color = colors.textSecondary, fontFamily = FontFamily.Monospace, fontSize = LiyanType.caption.fontSize)
                }
            }
        }
        error?.let {
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
                        .background(colors.danger.copy(alpha = 0.09f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextButton(stringResource(R.string.remote_cancel), onCancel)
                AppTextButton(
                    text = if (connecting) stringResource(R.string.remote_connecting) else stringResource(R.string.remote_connect),
                    onClick = onConnect,
                    enabled = !connecting && host.isNotBlank() && user.isNotBlank() && password.isNotEmpty(),
                    emphasized = true
                )
            }
        }
    }
}

@Composable
internal fun TerminalWorkspace(
    profile: RemoteHostProfile?,
    fingerprint: String?,
    lines: List<TerminalLine>,
    command: String,
    commandHistory: List<String>,
    running: Boolean,
    terminalState: androidx.compose.foundation.lazy.LazyListState,
    onCommandChange: (String) -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onUseHistory: (String) -> Unit,
    onClear: () -> Unit,
    onCopy: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Column(Modifier.fillMaxSize().contentMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.clip(CircleShape).background(colors.success.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.success, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        stringResource(R.string.remote_connected_to, profile?.host ?: ""),
                        color = colors.success,
                        fontSize = LiyanType.caption.fontSize
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (lines.isNotEmpty()) {
                AppIconButton(stringResource(R.string.remote_copy_output), onCopy, visualSize = 34.dp) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                }
                AppIconButton(stringResource(R.string.remote_clear_output), onClear, visualSize = 34.dp) {
                    Icon(Icons.Rounded.ClearAll, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(18.dp)).background(colors.surfaceSunken)
                .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(18.dp))
        ) {
            if (lines.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = colors.info, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.remote_terminal_ready), color = colors.textPrimary, fontSize = LiyanType.title.fontSize)
                    Text(stringResource(R.string.remote_terminal_ready_hint), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                }
            } else {
                LazyColumn(
                    state = terminalState,
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(lines, key = { it.id }) { line ->
                        TerminalBlock(line)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = commandHistory.isNotEmpty() && !running,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                commandHistory.take(3).forEach { previous ->
                    Text(
                        previous.lineSequence().first().take(18),
                        color = colors.textTertiary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier.clip(CircleShape).background(colors.surface)
                            .clickable { onUseHistory(previous) }.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(20.dp))
                .background(colors.surface).border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(20.dp))
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = command,
                onValueChange = onCommandChange,
                placeholder = { Text(stringResource(R.string.remote_command_hint), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize) },
                minLines = 1,
                maxLines = 5,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = colors.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = LiyanType.label.fontSize
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    cursorColor = colors.brand
                ),
                modifier = Modifier.weight(1f)
            )
            if (running) {
                AppIconButton(stringResource(R.string.remote_stop_command), { onStop() }, visualSize = 40.dp, background = colors.danger.copy(alpha = 0.12f)) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = colors.danger, modifier = Modifier.size(19.dp))
                }
            } else {
                AppIconButton(
                    stringResource(R.string.remote_run_command),
                    onRun,
                    enabled = command.isNotBlank(),
                    visualSize = 40.dp,
                    background = colors.brand
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.bg, modifier = Modifier.size(21.dp))
                }
            }
        }

        fingerprint?.let {
            Text(
                stringResource(R.string.remote_fingerprint_short, it),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun TerminalBlock(line: TerminalLine) {
    val colors = LocalLiyanColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$", color = colors.brand, fontFamily = FontFamily.Monospace, fontSize = LiyanType.caption.fontSize)
            Spacer(Modifier.width(7.dp))
            Text(
                line.command,
                color = colors.textPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${line.elapsedMs} ms",
                color = colors.textTertiary,
                fontFamily = FontFamily.Monospace,
                fontSize = LiyanType.caption.fontSize
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            line.output,
            color = if (line.error) colors.danger else colors.textSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = LiyanType.caption.fontSize,
            lineHeight = 18.sp
        )
        line.exitStatus?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.remote_exit_code, it),
                color = if (it == 0) colors.success else colors.danger,
                fontSize = LiyanType.caption.fontSize
            )
        }
    }
}

private fun RemoteCommandResult.toTerminalLine(id: Int, command: String, elapsed: Long): TerminalLine {
    val body = buildString {
        if (output.isNotBlank()) append(output.trimEnd())
        if (error.isNotBlank()) {
            if (isNotEmpty()) append("\n")
            append(error.trimEnd())
        }
        if (isEmpty()) append("—")
    }
    return TerminalLine(
        id = id.toLong(),
        command = command,
        output = body,
        error = exitStatus != null && exitStatus != 0,
        exitStatus = exitStatus,
        elapsedMs = elapsed
    )
}

@Composable
private fun RemoteField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    enabled: Boolean = true,
    secret: Boolean = false,
    numeric: Boolean = false,
    minLines: Int = 1
) {
    val colors = LocalLiyanColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier,
        enabled = enabled,
        label = { Text(label, fontSize = LiyanType.caption.fontSize) },
        placeholder = hint?.let { { Text(it, color = colors.textTertiary) } },
        singleLine = minLines == 1,
        minLines = minLines,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.brand,
            unfocusedBorderColor = colors.outlineSubtle,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedContainerColor = colors.bg.copy(alpha = 0.35f),
            unfocusedContainerColor = colors.bg.copy(alpha = 0.2f),
            disabledContainerColor = colors.surfaceRaised.copy(alpha = 0.5f),
            disabledTextColor = colors.textTertiary
        )
    )
}
