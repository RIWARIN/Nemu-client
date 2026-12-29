package com.nemu.client

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.app.ActivityManager
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File

private const val MC_PACKAGE = "com.mojang.minecraftpe"

private val Ink = Color(0xFF080D16)
private val Panel = Color(0xFF111B2A)
private val Panel2 = Color(0xFF17263A)
private val Cyan = Color(0xFF59D8FF)
private val Muted = Color(0xFF91A5BC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NemuTheme { NemuApp() } }
    }
}

private enum class Page(val label: String) {
    HOME("Home"), WORLD("World"), PACKS("Packs"), SETTINGS("Settings")
}

@Composable
private fun NemuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan, onPrimary = Color(0xFF00202A),
            secondary = Color(0xFF9AABFF), background = Ink,
            surface = Panel, surfaceVariant = Panel2,
            onBackground = Color(0xFFEAF4FF), onSurface = Color(0xFFEAF4FF)
        ),
        content = content
    )
}

@Composable
private fun NemuApp() {
    val context = LocalContext.current
    var page by remember { mutableStateOf(Page.HOME) }
    var refresh by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("Your packs stay organized in one place.") }
    val preferences = remember { context.getSharedPreferences("nemu_settings", Context.MODE_PRIVATE) }
    var confirmBeforeDelete by remember {
        mutableStateOf(preferences.getBoolean("confirm_before_delete", true))
    }
    val packDir = remember { File(context.filesDir, "packs").apply { mkdirs() } }
    var packs by remember { mutableStateOf(packDir.listFiles()?.filter { it.isFile } ?: emptyList()) }

    fun reload() { packs = packDir.listFiles()?.filter { it.isFile } ?: emptyList() }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val displayName = getDisplayName(context, uri)
                    ?: "nemu_pack_${System.currentTimeMillis()}.mcpack"
                val safeName = displayName.replace(Regex("[^A-Za-z0-9._ -]"), "_")
                val destination = File(packDir, safeName)
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Unable to read selected file" }.use { stream ->
                        destination.outputStream().use(stream::copyTo)
                    }
                }
                reload()
                note = "Imported $safeName. Tap Open to hand it to Minecraft."
            } catch (e: Exception) {
                note = "Import failed: ${e.message ?: "unknown error"}"
            }
        }
    }

    Scaffold(
        containerColor = Ink,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0C1420), tonalElevation = 0.dp) {
                Page.values().forEach { item ->
                    NavigationBarItem(
                        selected = page == item,
                        onClick = { page = item },
                        icon = {
                            Icon(
                                when (item) {
                                    Page.HOME -> Icons.Default.Home
                                    Page.WORLD -> Icons.Default.SportsEsports
                                    Page.PACKS -> Icons.Default.FolderOpen
                                    Page.SETTINGS -> Icons.Default.Settings
                                },
                                contentDescription = item.label
                            )
                        },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            TopBrand()
            Spacer(Modifier.height(18.dp))
            when (page) {
                Page.HOME -> HomePage(
                    installed = isMinecraftInstalled(context),
                    refresh = refresh,
                    onRefresh = { refresh++ },
                    onLaunch = { launchMinecraft(context) },
                    onOpenWorld = { page = Page.WORLD },
                    onOpenPacks = { page = Page.PACKS }
                )
                Page.WORLD -> com.nemu.client.engine.GameScreen(Modifier.weight(1f))
                Page.PACKS -> PacksPage(
                    packs = packs,
                    note = note,
                    confirmBeforeDelete = confirmBeforeDelete,
                    onImport = { importPicker.launch(arrayOf("*/*")) },
                    onOpen = { openPack(context, it) },
                    onDelete = {
                        if (it.delete()) {
                            reload()
                            note = "Pack removed from Nemu storage."
                        }
                    }
                )
                Page.SETTINGS -> SettingsPage(
                    minecraftInstalled = isMinecraftInstalled(context),
                    packCount = packs.size,
                    packBytes = packs.sumOf { it.length() },
                    confirmBeforeDelete = confirmBeforeDelete,
                    onConfirmBeforeDeleteChange = {
                        confirmBeforeDelete = it
                        preferences.edit().putBoolean("confirm_before_delete", it).apply()
                    },
                    onLaunchMinecraft = { launchMinecraft(context) },
                    onImportPack = { importPicker.launch(arrayOf("*/*")) },
                    onClearPacks = {
                        packs.forEach { it.delete() }
                        reload()
                        note = "All imported packs were removed from Nemu storage."
                    }
                )
            }
        }
    }
}

@Composable
private fun TopBrand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(42.dp).background(
                Brush.linearGradient(listOf(Color(0xFF1C6684), Color(0xFF17263B))),
                RoundedCornerShape(14.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Text("N", color = Cyan, fontWeight = FontWeight.Black, fontSize = 23.sp)
        }
        Column(Modifier.padding(start = 11.dp)) {
            Text("NEMU CLIENT", fontWeight = FontWeight.Black, letterSpacing = 2.sp, fontSize = 14.sp)
            Text("VOXEL GAME CLIENT", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp)
        }
        Spacer(Modifier.weight(1f))
        Surface(color = Color(0xFF142B35), shape = CircleShape) {
            Text("0.3.0", color = Cyan, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }
}

@Composable
private fun HomePage(
    installed: Boolean,
    refresh: Int,
    onRefresh: () -> Unit,
    onLaunch: () -> Unit,
    onOpenWorld: () -> Unit,
    onOpenPacks: () -> Unit
) {
    val context = LocalContext.current
    val memory = remember(refresh) {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        info
    }
    val totalRam = memory.totalMem / 1073741824.0
    val freeRam = memory.availMem / 1073741824.0

    Text("YOUR GAME SPACE", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
    Text("Ready when you are.", fontSize = 28.sp, fontWeight = FontWeight.Bold)
    Text("A voxel game world built by Nemu.", color = Muted, fontSize = 12.sp)
    Spacer(Modifier.height(18.dp))

    Surface(
        onClick = onOpenWorld,
        color = Panel,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Color(0xFF24536A), shape = RoundedCornerShape(13.dp)) {
                Icon(Icons.Default.SportsEsports, null, tint = Cyan, modifier = Modifier.padding(11.dp).size(25.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("NEMU VOXEL WORLD", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Enter your world", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Build, break and explore", color = Muted, fontSize = 11.sp)
            }
            Icon(Icons.Default.ChevronRight, null, tint = Muted)
        }
    }
    Spacer(Modifier.height(14.dp))

    Box(
        Modifier.fillMaxWidth().background(
            Brush.linearGradient(listOf(Color(0xFF153B51), Color(0xFF14243A), Color(0xFF111B2A))),
            RoundedCornerShape(23.dp)
        ).padding(19.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color(0xFF24536A), shape = RoundedCornerShape(11.dp)) {
                    Icon(Icons.Default.SportsEsports, null, tint = Cyan, modifier = Modifier.padding(9.dp).size(23.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column {
                    Text("OPTIONAL EXTERNAL GAME", fontSize = 10.sp, color = Color(0xFFB8D6E6), letterSpacing = 1.sp)
                    Text(if (installed) "Minecraft installed" else "Minecraft not detected", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(9.dp).background(if (installed) Color(0xFF67E6A5) else Color(0xFFFFB86B), CircleShape))
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onLaunch,
                enabled = installed,
                modifier = Modifier.fillMaxWidth().height(49.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Cyan)
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text(if (installed) "OPEN MINECRAFT BEDROCK" else "MINECRAFT NOT INSTALLED", fontWeight = FontWeight.Bold)
            }
        }
    }

    Spacer(Modifier.height(15.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("DEVICE OVERVIEW", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onRefresh) { Text("Refresh", color = Cyan, fontSize = 11.sp) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InfoTile("TOTAL MEMORY", "%.1f GB".format(totalRam), Modifier.weight(1f))
        InfoTile("AVAILABLE", "%.1f GB".format(freeRam), Modifier.weight(1f))
    }
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("QUICK ACCESS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
    }
    Spacer(Modifier.height(9.dp))
    Surface(
        onClick = onOpenPacks,
        color = Panel,
        shape = RoundedCornerShape(17.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.FolderOpen, null, tint = Cyan, modifier = Modifier.size(24.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Resource Pack Library", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Import and organize your packs", color = Muted, fontSize = 11.sp)
            }
            Icon(Icons.Default.ChevronRight, null, tint = Muted)
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        "Nemu Voxel Engine is an independent block-world prototype. It does not load Minecraft worlds or use Minecraft's game engine.",
        color = Muted, fontSize = 10.sp
    )
}

@Composable
private fun InfoTile(label: String, value: String, modifier: Modifier) {
    Surface(modifier, color = Panel, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PacksPage(
    packs: List<File>,
    note: String,
    confirmBeforeDelete: Boolean,
    onImport: () -> Unit,
    onOpen: (File) -> Unit,
    onDelete: (File) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<File?>(null) }
    Text("YOUR LIBRARY", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
    Text("Resource Packs", fontSize = 27.sp, fontWeight = FontWeight.Bold)
    Text("Keep your Bedrock add-ons and packs together.", color = Muted, fontSize = 12.sp)
    Spacer(Modifier.height(15.dp))
    Button(onClick = onImport, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
        Icon(Icons.Default.Add, null)
        Spacer(Modifier.width(7.dp))
        Text("IMPORT PACK")
    }
    Spacer(Modifier.height(9.dp))
    Text(note, color = Muted, fontSize = 10.sp)
    Spacer(Modifier.height(10.dp))
    if (packs.isEmpty()) {
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Inventory2, null, tint = Cyan, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(9.dp))
                Text("Your library is empty", fontWeight = FontWeight.Bold)
                Text("Imported .mcpack and .mcaddon files will appear here.", color = Muted, fontSize = 11.sp)
            }
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(packs, key = { it.absolutePath }) { file ->
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(13.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.InsertDriveFile, null, tint = Cyan)
                            Text(file.name, modifier = Modifier.padding(start = 9.dp).weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                        Text("${file.extension.uppercase()} • ${file.length() / 1024} KB", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp, start = 30.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            Button(onClick = { onOpen(file) }, modifier = Modifier.weight(1f)) { Text("OPEN WITH MINECRAFT", fontSize = 10.sp) }
                            OutlinedButton(onClick = {
                                if (confirmBeforeDelete) pendingDelete = file else onDelete(file)
                            }) { Text("Delete", fontSize = 10.sp) }
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete resource pack?") },
            text = { Text("Remove ${file.name} from Nemu's private storage?") },
            confirmButton = {
                TextButton(onClick = { pendingDelete = null; onDelete(file) }) { Text("DELETE") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("CANCEL") } }
        )
    }
}

@Composable
private fun SettingsPage(
    minecraftInstalled: Boolean,
    packCount: Int,
    packBytes: Long,
    confirmBeforeDelete: Boolean,
    onConfirmBeforeDeleteChange: (Boolean) -> Unit,
    onLaunchMinecraft: () -> Unit,
    onImportPack: () -> Unit,
    onClearPacks: () -> Unit
) {
    var showClearDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("PREFERENCES", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("Settings", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Manage the voxel client and imported pack files.", color = Muted, fontSize = 12.sp)

        Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Palette, null, tint = Cyan)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text("Appearance", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Nemu dark theme with cyan accents", color = Muted, fontSize = 11.sp)
                    }
                    Surface(color = Color(0xFF142B35), shape = CircleShape) {
                        Text("DARK", color = Cyan, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
                Text("The current release uses the dark Nemu theme.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }

        Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Link, null, tint = Cyan)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text("External Minecraft app", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(if (minecraftInstalled) "Minecraft Bedrock detected" else "Minecraft Bedrock not detected", color = Muted, fontSize = 11.sp)
                    }
                }
                Button(
                    onClick = onLaunchMinecraft,
                    enabled = minecraftInstalled,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text("OPEN MINECRAFT")
                }
            }
        }

        Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Folder, null, tint = Cyan)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text("Pack storage", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("$packCount files • ${formatBytes(packBytes)} used", color = Muted, fontSize = 11.sp)
                    }
                }
                Button(onClick = onImportPack, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("IMPORT RESOURCE PACK")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Confirm before deleting", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Ask before removing a pack", fontSize = 10.sp, color = Muted)
                    }
                    Switch(checked = confirmBeforeDelete, onCheckedChange = onConfirmBeforeDeleteChange)
                }
                OutlinedButton(
                    onClick = { showClearDialog = true },
                    enabled = packCount > 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Delete, null)
                    Spacer(Modifier.width(6.dp))
                    Text("CLEAR ALL IMPORTED PACKS")
                }
            }
        }

        Surface(
            onClick = { showAboutDialog = true },
            color = Panel,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, null, tint = Cyan)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("About Nemu", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Version 0.3.0 • Custom Voxel Engine", color = Muted, fontSize = 11.sp)
                }
                Icon(Icons.Default.ChevronRight, null, tint = Muted)
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear imported packs?") },
            text = { Text("This removes all ${packCount} imported file(s) from Nemu's private storage. It does not uninstall Minecraft or delete packs already imported into Minecraft.") },
            confirmButton = {
                TextButton(onClick = { showClearDialog = false; onClearPacks() }) { Text("CLEAR") }
            },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("CANCEL") } }
        )
    }
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Nemu Client 0.3.0") },
            text = { Text("Nemu 0.3.0 includes an independent experimental voxel engine with a locally saved test world. It is not Minecraft Bedrock-compatible and does not load Minecraft worlds or connect to Minecraft servers.") },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("OK") } }
        )
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    else -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
}

private fun getDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) return it.getString(0)
    }
    return uri.lastPathSegment
}

private fun isMinecraftInstalled(context: Context): Boolean = try {
    if (Build.VERSION.SDK_INT >= 33) {
        context.packageManager.getPackageInfo(MC_PACKAGE, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(MC_PACKAGE, 0)
    }
    true
} catch (_: Exception) { false }

private fun launchMinecraft(context: Context) {
    context.packageManager.getLaunchIntentForPackage(MC_PACKAGE)?.let(context::startActivity)
}

private fun openPack(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/zip")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try { context.startActivity(Intent.createChooser(intent, "Open resource pack")) } catch (_: Exception) { }
}
