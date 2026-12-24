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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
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

        // Crash Handler (Requirement 10)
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

    var allApps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }

    fun saveFavorites(newFavs: Set<String>) {
        favoritePackages = newFavs
        prefs.edit().putStringSet("favorites", newFavs).apply()
    }

    fun loadApps() {
        try {
            val user = Process.myUserHandle()
            val list = launcherApps.getActivityList(null, user)
            val favs = prefs.getStringSet("favorites", emptySet()) ?: emptySet()
            val appItems = list.map { info ->
                AppItem(
                    label = info.label.toString(),
                    packageName = info.applicationInfo.packageName,
                    componentName = info.componentName.className,
                    icon = info.getBadgedIcon(0),
                    userHandle = info.user,
                    isFavorite = favs.contains(info.applicationInfo.packageName)
                )
            }.sortedWith(compareBy({ !it.isFavorite }, { it.label.lowercase(Locale.getDefault()) }))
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
                it.label.contains(searchQuery, ignoreCase = true) ||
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
            val letter = app.sectionLetter
            if (!map.containsKey(letter)) {
                map[letter] = index
            }
        }
        map
    }

    val listState = rememberLazyListState()

    // Conflated channel for 60/120fps smooth scrubbing (Requirement 10)
    val scrollChannel = remember { Channel<Int>(capacity = Channel.CONFLATED) }
    LaunchedEffect(scrollChannel) {
        scrollChannel.receiveAsFlow().collectLatest { targetIndex ->
            listState.scrollToItem(targetIndex)
        }
    }

    // 1 Animatable for Wave alphabet scrubber (Requirement 10)
    val waveAnimatable = remember { Animatable(0f) }
    var activeScrubLetter by remember { mutableStateOf<String?>(null) }
    var selectedAppForMenu by remember { mutableStateOf<AppItem?>(null) }

    BackHandler(enabled = isSearching) {
        isSearching = false
        searchQuery = ""
    }

    // Home launcher transparan dengan scrim lembut (0.14 -> 0.24 -> 0.40) (Requirement 10)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.14f),
                        Color.Black.copy(alpha = 0.24f),
                        Color.Black.copy(alpha = 0.40f)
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
            // Main App List & Header
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 20.dp, end = 8.dp, top = 48.dp, bottom = 16.dp)
            ) {
                // Header Jam & Tanggal (Requirement 10)
                HeaderClockAndDate(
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
                    }
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Search Bar jika aktif
                AnimatedVisibility(visible = isSearching) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        placeholder = { Text("Cari aplikasi...", color = Color.White.copy(alpha = 0.6f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White.copy(alpha = 0.8f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
                }

                // Lazy Column Apps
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
                            onClick = {
                                try {
                                    val comp = ComponentName(app.packageName, app.componentName)
                                    launcherApps.startMainActivity(comp, app.userHandle, null, null)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Gagal membuka ${app.label}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onLongClick = {
                                selectedAppForMenu = app
                            }
                        )
                    }
                }
            }

            // Wave Alphabet Scrubber (Requirement 10)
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

                // Tombol Search kecil di bawah A-Z Rail (Requirement 10)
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

        // Floating Bubble untuk Alphabet Scrubber di kiri jempol (Requirement 10)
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

        // Context Menu App (Favorite, Info, Uninstall) (Requirement 10)
        selectedAppForMenu?.let { app ->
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
                            text = app.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                text = {
                    Column {
                        // Sematkan / Hapus Favorit
                        TextButton(
                            onClick = {
                                val currentSet = prefs.getStringSet("favorites", emptySet()) ?: emptySet()
                                val updated = currentSet.toMutableSet()
                                if (app.isFavorite) {
                                    updated.remove(app.packageName)
                                } else {
                                    updated.add(app.packageName)
                                }
                                saveFavorites(updated)
                                loadApps()
                                selectedAppForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (app.isFavorite) Icons.Outlined.Star else Icons.Default.Star,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(if (app.isFavorite) "Hapus dari Favorit" else "Sematkan ke Favorit")
                            }
                        }

                        // Info Aplikasi
                        TextButton(
                            onClick = {
                                try {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", app.packageName, null)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Gagal membuka Info Aplikasi", Toast.LENGTH_SHORT).show()
                                }
                                selectedAppForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.Info, contentDescription = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Info Aplikasi")
                            }
                        }

                        // Uninstall
                        TextButton(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_DELETE).apply {
                                        data = Uri.fromParts("package", app.packageName, null)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Gagal uninstall", Toast.LENGTH_SHORT).show()
                                }
                                selectedAppForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = Color.Red)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Uninstall Aplikasi", color = Color.Red)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { selectedAppForMenu = null }) {
                        Text("Batal")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderClockAndDate(
    onClockClick: () -> Unit,
    onDateClick: () -> Unit
) {
    var currentTime by remember { mutableStateOf("") }
    var currentDate by remember { mutableStateOf("") }
    var greeting by remember { mutableStateOf("Halo, Daryl") }

    LaunchedEffect(Unit) {
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFormat = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
        while (true) {
            val now = Date()
            currentTime = timeFormat.format(now)
            currentDate = dateFormat.format(now)
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            greeting = when (hour) {
                in 4..10 -> "Selamat Pagi, Daryl ☀️"
                in 11..14 -> "Selamat Siang, Daryl 🌤️"
                in 15..18 -> "Selamat Sore, Daryl 🌇"
                else -> "Selamat Malam, Daryl 🌙"
            }
            kotlinx.coroutines.delay(1000)
        }
    }

    Column {
        Text(
            text = greeting,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.9f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = currentTime.ifEmpty { "12:00" },
            fontSize = 58.sp,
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRowItem(
    app: AppItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(
            bitmap = app.icon.toBitmap().asImageBitmap(),
            contentDescription = app.label,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = app.label,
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
