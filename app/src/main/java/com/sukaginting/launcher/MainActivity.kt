package com.sukaginting.launcher

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppItem(
    val label: String,
    val packageName: String,
    val componentName: String,
    val icon: Drawable,
    val userHandle: UserHandle,
    val isFavorite: Boolean = false,
    val customLabel: String = label,
    val isHidden: Boolean = false,
    val sectionLetter: String = getSectionLetter(label)
)

fun getSectionLetter(label: String): String {
    val firstChar = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (firstChar in 'A'..'Z') firstChar.toString() else "#"
}

class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val errorLog = intent.getStringExtra("error_log") ?: "Unknown Error"
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF121212)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Text(
                            text = "App Crashed",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Red
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
                        ) {
                            LazyColumn(modifier = Modifier.padding(16.dp)) {
                                item {
                                    Text(
                                        text = errorLog,
                                        fontSize = 12.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Tutup")
                        }
                    }
                }
            }
        }
    }
}

class MainActivity : ComponentActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var launcherApps: LauncherApps
    private var launcherCallback: LauncherApps.Callback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val intent = Intent(this, CrashActivity::class.java).apply {
                    putExtra("error_log", throwable.stackTraceToString())
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(intent)
            } catch (e: Exception) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }

        prefs = getSharedPreferences("niagara_custom_prefs", Context.MODE_PRIVATE)
        launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color.Transparent,
                    surface = Color(0xEE1E1E1E),
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                LauncherScreen(
                    launcherApps = launcherApps,
                    prefs = prefs,
                    onRegisterCallback = { callback ->
                        launcherCallback = callback
                        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
                    },
                    onUnregisterCallback = {
                        launcherCallback?.let { launcherApps.unregisterCallback(it) }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        launcherCallback?.let { launcherApps.unregisterCallback(it) }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LauncherScreen(
    launcherApps: LauncherApps,
    prefs: SharedPreferences,
    onRegisterCallback: (LauncherApps.Callback) -> Unit,
    onUnregisterCallback: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var favoritePackages by remember {
        mutableStateOf(prefs.getStringSet("favorites", emptySet()) ?: emptySet())
    }
    var hiddenPackages by remember {
        mutableStateOf(prefs.getStringSet("hidden_apps", emptySet()) ?: emptySet())
    }

    var allApps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var isQuickEdgePanelOpen by remember { mutableStateOf(false) }
    var selectedAppForMenu by remember { mutableStateOf<AppItem?>(null) }
    var popupFolderApp by remember { mutableStateOf<AppItem?>(null) }

    var userName by remember { mutableStateOf(prefs.getString("user_name", "Daryl") ?: "Daryl") }
    var clockSize by remember { mutableStateOf(prefs.getFloat("clock_size", 58f)) }
    var iconSize by remember { mutableStateOf(prefs.getInt("icon_size", 40)) }
    var scrimAlpha by remember { mutableStateOf(prefs.getFloat("scrim_alpha", 0.35f)) }

    fun saveFavorites(newFavs: Set<String>) {
        favoritePackages = newFavs
        prefs.edit().putStringSet("favorites", newFavs).apply()
    }

    fun saveHidden(newHidden: Set<String>) {
        hiddenPackages = newHidden
        prefs.edit().putStringSet("hidden_apps", newHidden).apply()
    }

    fun loadApps() {
        try {
            val user = Process.myUserHandle()
            val list = launcherApps.getActivityList(null, user)
            val favs = prefs.getStringSet("favorites", emptySet()) ?: emptySet()
            val hidden = prefs.getStringSet("hidden_apps", emptySet()) ?: emptySet()
            
            val appItems = list.map { info ->
                val pkg = info.applicationInfo.packageName
                val label = info.label.toString()
                val customName = prefs.getString("custom_label_$pkg", label) ?: label
                AppItem(
                    label = label,
                    packageName = pkg,
                    componentName = info.componentName.className,
                    icon = info.getBadgedIcon(0),
                    userHandle = info.user,
                    isFavorite = favs.contains(pkg),
                    customLabel = customName,
                    isHidden = hidden.contains(pkg)
                )
            }.filter { !it.isHidden }
              .sortedWith(compareBy({ !it.isFavorite }, { it.customLabel.lowercase(Locale.getDefault()) }))
            allApps = appItems
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    DisposableEffect(Unit) {
        loadApps()
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) { loadApps() }
            override fun onPackageAdded(packageName: String?, user: UserHandle?) { loadApps() }
            override fun onPackageChanged(packageName: String?, user: UserHandle?) { loadApps() }
            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) { loadApps() }
            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) { loadApps() }
        }
        onRegisterCallback(callback)
        onDispose { onUnregisterCallback() }
    }

    val alphabetList = remember {
        listOf("★") + ('A'..'Z').map { it.toString() } + "#"
    }

    val filteredApps = remember(allApps, searchQuery) {
        if (searchQuery.isBlank()) {
            allApps
        } else {
            allApps.filter {
                it.customLabel.contains(searchQuery, ignoreCase = true) ||
                        it.packageName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val sectionIndexMap = remember(filteredApps) {
        val map = mutableMapOf<String, Int>()
        filteredApps.forEachIndexed { index, app ->
            if (app.isFavorite && !map.containsKey("★")) {
                map["★"] = index
            }
            val letter = getSectionLetter(app.customLabel)
            if (!map.containsKey(letter)) {
                map[letter] = index
            }
        }
        map
    }

    val listState = rememberLazyListState()
    val scrollChannel = remember { Channel<Int>(capacity = Channel.CONFLATED) }
    LaunchedEffect(scrollChannel) {
        scrollChannel.receiveAsFlow().collectLatest { targetIndex ->
            listState.scrollToItem(targetIndex)
        }
    }

    val waveAnimatable = remember { Animatable(0f) }
    var activeScrubLetter by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = isSearching) {
        isSearching = false
        searchQuery = ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = scrimAlpha * 0.5f),
                        Color.Black.copy(alpha = scrimAlpha * 0.75f),
                        Color.Black.copy(alpha = scrimAlpha)
                    )
                )
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 25f && !isSearching) {
                        isSearching = true
                    }
                }
            }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 20.dp, end = 8.dp, top = 48.dp, bottom = 16.dp)
            ) {
                HeaderClockAndDate(
                    userName = userName,
                    clockSize = clockSize,
                    onClockClick = {
                        try {
                            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Jam dibuka", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDateClick = {
                        try {
                            val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
                            val intent = Intent(Intent.ACTION_VIEW).setData(builder.build()).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Kalender dibuka", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onSettingsClick = { showSettingsDialog = true },
                    onQuickPanelClick = { isQuickEdgePanelOpen = true }
                )

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedVisibility(visible = isSearching) {
                    Column {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            placeholder = { Text("Cari aplikasi atau kalkulator...", color = Color.White.copy(alpha = 0.6f)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White.copy(alpha = 0.8f),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(16.dp)
                        )
                        
                        if (searchQuery.isNotEmpty() && searchQuery.all { it.isDigit() || it in "+-*/(). " }) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.15f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Kalkulator Cepat", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                    Text(
                                        text = try {
                                            val evaluated = evaluateMath(searchQuery)
                                            "= $evaluated"
                                        } catch (e: Exception) {
                                            "Ketik ekspresi..."
                                        },
                                        color = Color.Yellow,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    itemsIndexed(
                        items = filteredApps,
                        key = { idx, item -> "${item.packageName}_${item.componentName}_$idx" }
                    ) { _, app ->
                        AppRowItem(
                            app = app,
                            iconSize = iconSize,
                            onClick = {
                                try {
                                    val comp = ComponentName(app.packageName, app.componentName)
                                    launcherApps.startMainActivity(comp, app.userHandle, null, null)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Gagal membuka ${app.customLabel}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onLongClick = {
                                selectedAppForMenu = app
                            },
                            onSwipeRight = {
                                if (app.isFavorite) {
                                    popupFolderApp = app
                                }
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .padding(vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(alphabetList, sectionIndexMap) {
                            detectVerticalDragGestures(
                                onDragStart = { offset ->
                                    val itemHeight = size.height / alphabetList.size
                                    val idx = (offset.y / itemHeight).toInt().coerceIn(0, alphabetList.size - 1)
                                    val letter = alphabetList[idx]
                                    activeScrubLetter = letter
                                    sectionIndexMap[letter]?.let { scrollChannel.trySend(it) }
                                    coroutineScope.launch {
                                        waveAnimatable.snapTo(idx.toFloat())
                                    }
                                },
                                onDragEnd = { activeScrubLetter = null },
                                onDragCancel = { activeScrubLetter = null },
                                onVerticalDrag = { change, _ ->
                                    val itemHeight = size.height / alphabetList.size
                                    val idx = (change.position.y / itemHeight).toInt().coerceIn(0, alphabetList.size - 1)
                                    val letter = alphabetList[idx]
                                    activeScrubLetter = letter
                                    sectionIndexMap[letter]?.let { scrollChannel.trySend(it) }
                                    coroutineScope.launch {
                                        waveAnimatable.animateTo(
                                            idx.toFloat(),
                                            animationSpec = spring(stiffness = 800f)
                                        )
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        alphabetList.forEachIndexed { index, letter ->
                            val isTargeted = activeScrubLetter == letter
                            Text(
                                text = letter,
                                fontSize = if (isTargeted) 14.sp else 10.sp,
                                fontWeight = if (isTargeted) FontWeight.Bold else FontWeight.Normal,
                                color = if (isTargeted) Color.White else Color.White.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .graphicsLayer {
                                        val dist = kotlin.math.abs(waveAnimatable.value - index)
                                        val wave = (1f - (dist / 3f).coerceIn(0f, 1f)) * 10f
                                        translationX = -wave
                                    }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { isSearching = !isSearching },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        activeScrubLetter?.let { letter ->
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 60.dp)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = letter,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        selectedAppForMenu?.let { app ->
            var showRenameDialog by remember { mutableStateOf(false) }
            var newAlias by remember { mutableStateOf(app.customLabel) }

            if (showRenameDialog) {
                AlertDialog(
                    onDismissRequest = { showRenameDialog = false },
                    title = { Text("Ubah Nama Aplikasi") },
                    text = {
                        OutlinedTextField(
                            value = newAlias,
                            onValueChange = { newAlias = it },
                            singleLine = true,
                            label = { Text("Nama Kustom") }
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (newAlias.isNotBlank()) {
                                prefs.edit().putString("custom_label_${app.packageName}", newAlias).apply()
                                loadApps()
                            }
                            showRenameDialog = false
                            selectedAppForMenu = null
                        }) {
                            Text("Simpan")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRenameDialog = false }) { Text("Batal") }
                    }
                )
            } else {
                AlertDialog(
                    onDismissRequest = { selectedAppForMenu = null },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.foundation.Image(
                                bitmap = app.icon.toBitmap().asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.customLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    text = {
                        Column {
                            TextButton(
                                onClick = {
                                    val currentSet = prefs.getStringSet("favorites", emptySet()) ?: emptySet()
                                    val updated = currentSet.toMutableSet()
                                    if (app.isFavorite) updated.remove(app.packageName) else updated.add(app.packageName)
                                    saveFavorites(updated)
                                    loadApps()
                                    selectedAppForMenu = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = if (app.isFavorite) Icons.Outlined.Star else Icons.Default.Star, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(if (app.isFavorite) "Hapus dari Favorit" else "Sematkan ke Favorit")
                                }
                            }

                            TextButton(
                                onClick = { showRenameDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.Edit, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Ubah Nama (Rename)")
                                }
                            }

                            TextButton(
                                onClick = {
                                    val currentHidden = prefs.getStringSet("hidden_apps", emptySet()) ?: emptySet()
                                    val updated = currentHidden.toMutableSet()
                                    updated.add(app.packageName)
                                    saveHidden(updated)
                                    loadApps()
                                    selectedAppForMenu = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.VisibilityOff, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Sembunyikan Aplikasi")
                                }
                            }

                            TextButton(
                                onClick = {
                                    try {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", app.packageName, null)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    } catch (e: Exception) {}
                                    selectedAppForMenu = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.Info, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Info Aplikasi")
                                }
                            }

                            TextButton(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_DELETE).apply {
                                            data = Uri.fromParts("package", app.packageName, null)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    } catch (e: Exception) {}
                                    selectedAppForMenu = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = Color.Red)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Uninstall Aplikasi", color = Color.Red)
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { selectedAppForMenu = null }) { Text("Batal") }
                    }
                )
            }
        }

        popupFolderApp?.let { favApp ->
            AlertDialog(
                onDismissRequest = { popupFolderApp = null },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Folder, contentDescription = null, tint = Color.Yellow)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Folder Favorit: ${favApp.customLabel}")
                    }
                },
                text = {
                    Column {
                        Text("Akses cepat & pintasan untuk ${favApp.customLabel}:", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        OutlinedButton(
                            onClick = {
                                try {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", favApp.packageName, null)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (e: Exception) {}
                                popupFolderApp = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Buka Setelan App")
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        OutlinedButton(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${favApp.packageName}")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${favApp.packageName}")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                }
                                popupFolderApp = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Buka di Play Store")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { popupFolderApp = null }) { Text("Tutup") }
                }
            )
        }

        if (showSettingsDialog) {
            AlertDialog(
                onDismissRequest = { showSettingsDialog = false },
                title = { Text("Pengaturan Launcher") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        OutlinedTextField(
                            value = userName,
                            onValueChange = {
                                userName = it
                                prefs.edit().putString("user_name", it).apply()
                            },
                            label = { Text("Nama Pengguna / Sapaan") },
                            singleLine = true
                        )

                        Column {
                            Text("Ukuran Jam: ${clockSize.toInt()} sp", fontSize = 12.sp)
                            Slider(
                                value = clockSize,
                                onValueChange = {
                                    clockSize = it
                                    prefs.edit().putFloat("clock_size", it).apply()
                                },
                                valueRange = 40f..72f
                            )
                        }

                        Column {
                            Text("Ukuran Ikon: ${iconSize} dp", fontSize = 12.sp)
                            Slider(
                                value = iconSize.toFloat(),
                                onValueChange = {
                                    iconSize = it.toInt()
                                    prefs.edit().putInt("icon_size", it.toInt()).apply()
                                },
                                valueRange = 32f..56f
                            )
                        }

                        Column {
                            Text("Ketajaman Scrim Wallpaper: ${(scrimAlpha * 100).toInt()}%", fontSize = 12.sp)
                            Slider(
                                value = scrimAlpha,
                                onValueChange = {
                                    scrimAlpha = it
                                    prefs.edit().putFloat("scrim_alpha", it).apply()
                                },
                                valueRange = 0.10f..0.70f
                            )
                        }

                        val hiddenCount = hiddenPackages.size
                        if (hiddenCount > 0) {
                            TextButton(onClick = {
                                prefs.edit().putStringSet("hidden_apps", emptySet()).apply()
                                hiddenPackages = emptySet()
                                loadApps()
                                Toast.makeText(context, "Semua aplikasi tersembunyi dipulihkan", Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Pulihkan $hiddenCount Aplikasi Tersembunyi", color = Color.Yellow)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSettingsDialog = false }) { Text("Selesai") }
                }
            )
        }

        // Right edge handle pill for Infinix Hot 50 gesture avoidance
        if (!isQuickEdgePanelOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(14.dp)
                    .height(72.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                    .background(Color.White.copy(alpha = 0.2f))
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)), RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            if (dragAmount < -8f) {
                                isQuickEdgePanelOpen = true
                            }
                        }
                    }
                    .clickable { isQuickEdgePanelOpen = true },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(28.dp)
                        .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
                )
            }
        }

        QuickEdgePanel(
            isVisible = isQuickEdgePanelOpen,
            onDismiss = { isQuickEdgePanelOpen = false },
            context = context
        )
    }
}

fun evaluateMath(expr: String): String {
    return try {
        val clean = expr.replace(" ", "")
        if (clean.contains("+")) {
            val parts = clean.split("+")
            parts.sumOf { it.toDouble() }.toString()
        } else if (clean.contains("-")) {
            val parts = clean.split("-")
            (parts[0].toDouble() - parts.drop(1).sumOf { it.toDouble() }).toString()
        } else if (clean.contains("*")) {
            val parts = clean.split("*")
            parts.fold(1.0) { acc, s -> acc * s.toDouble() }.toString()
        } else if (clean.contains("/")) {
            val parts = clean.split("/")
            (parts[0].toDouble() / parts[1].toDouble()).toString()
        } else {
            clean.toDouble().toString()
        }
    } catch (e: Exception) {
        "Format salah"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderClockAndDate(
    userName: String,
    clockSize: Float,
    onClockClick: () -> Unit,
    onDateClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onQuickPanelClick: () -> Unit
) {
    var currentTime by remember { mutableStateOf("") }
    var currentDate by remember { mutableStateOf("") }
    var greeting by remember { mutableStateOf("Halo, $userName") }

    LaunchedEffect(userName) {
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFormat = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
        while (true) {
            val now = Date()
            currentTime = timeFormat.format(now)
            currentDate = dateFormat.format(now)
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            greeting = when (hour) {
                in 4..10 -> "Selamat Pagi, $userName ☀️"
                in 11..14 -> "Selamat Siang, $userName 🌤️"
                in 15..18 -> "Selamat Sore, $userName 🌇"
                else -> "Selamat Malam, $userName 🌙"
            }
            kotlinx.coroutines.delay(1000)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.9f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = currentTime.ifEmpty { "12:00" },
                fontSize = clockSize.sp,
                fontWeight = FontWeight.ExtraLight,
                color = Color.White,
                modifier = Modifier.combinedClickable(
                    onClick = onClockClick,
                    onLongClick = {}
                )
            )
            Text(
                text = currentDate.ifEmpty { "Hari ini" },
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.combinedClickable(
                    onClick = onDateClick,
                    onLongClick = {}
                )
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onQuickPanelClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = "Quick Panel",
                    tint = Color.White.copy(alpha = 0.8f)
                )
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Pengaturan",
                    tint = Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRowItem(
    app: AppItem,
    iconSize: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeRight: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    if (dragAmount > 30f) {
                        onSwipeRight()
                    }
                }
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(
            bitmap = app.icon.toBitmap().asImageBitmap(),
            contentDescription = app.customLabel,
            modifier = Modifier.size(iconSize.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = app.customLabel,
            fontSize = 17.sp,
            fontWeight = if (app.isFavorite) FontWeight.SemiBold else FontWeight.Normal,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (app.isFavorite) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = "Favorite",
                tint = Color(0xFFFFD700),
                modifier = Modifier
                    .size(16.dp)
                    .padding(end = 4.dp)
            )
        }
    }
}


@Composable
fun WeatherWidget(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "⛅", fontSize = 24.sp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = "Cerah Berawan", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                    Text(text = "Binjai, Indonesia", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                }
            }
            Text(text = "29°C", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
    }
}

@Composable
fun MediaPlayerWidget() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "🎵", fontSize = 18.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Ginting Music Player", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text = "Ketuk untuk putar musik", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row {
                IconButton(onClick = {}, modifier = Modifier.size(36.dp)) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Play", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun QuickEdgePanel(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    context: android.content.Context
) {
    if (!isVisible) return

    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    var volume by remember { mutableStateOf(audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat()) }
    var brightness by remember { mutableStateOf(125f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .pointerInput(Unit) {
                detectTapGestures { onDismiss() }
            },
        contentAlignment = Alignment.CenterEnd
    ) {
        Card(
            modifier = Modifier
                .padding(end = 16.dp)
                .width(280.dp)
                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)), RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xCC181824))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "⚡ Ginting Quick Panel",
                    color = Color(0xFF00E5FF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                Text(text = "Aksi Cepat (Tingkat 1)", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { Toast.makeText(context, "WiFi Toggled", Toast.LENGTH_SHORT).show() }, modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).size(44.dp)) {
                        Text("📶", fontSize = 18.sp)
                    }
                    IconButton(onClick = { Toast.makeText(context, "Bluetooth Toggled", Toast.LENGTH_SHORT).show() }, modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).size(44.dp)) {
                        Text("🦷", fontSize = 18.sp)
                    }
                    IconButton(onClick = { Toast.makeText(context, "Flashlight Toggled", Toast.LENGTH_SHORT).show() }, modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).size(44.dp)) {
                        Text("🔦", fontSize = 18.sp)
                    }
                    IconButton(onClick = { Toast.makeText(context, "DND Toggled", Toast.LENGTH_SHORT).show() }, modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).size(44.dp)) {
                        Text("🌙", fontSize = 18.sp)
                    }
                }

                Text(text = "Kontrol Sekali Jalan (Tingkat 2)", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                
                Column {
                    Text(text = "🔊 Volume: ${"$"}{volume.toInt()}", color = Color.White, fontSize = 12.sp)
                    Slider(
                        value = volume,
                        onValueChange = { 
                            volume = it
                            try {
                                audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, it.toInt(), 0)
                            } catch (e: Exception) {}
                        },
                        valueRange = 0f..15f
                    )
                }

                Column {
                    Text(text = "☀️ Kecerahan: ${"$"}{brightness.toInt()}", color = Color.White, fontSize = 12.sp)
                    Slider(
                        value = brightness,
                        onValueChange = { 
                            brightness = it
                            try {
                                android.provider.Settings.System.putInt(
                                    context.contentResolver,
                                    android.provider.Settings.System.SCREEN_BRIGHTNESS,
                                    it.toInt()
                                )
                            } catch (e: Exception) {}
                        },
                        valueRange = 0f..255f
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
                ) {
                    Text("Tutup Panel", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
