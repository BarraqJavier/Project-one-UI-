with open('C:/Projects/Project-one-UI-/app/src/main/java/com/sukaginting/launcher/MainActivity.kt', 'r', encoding='utf-8') as f:
    code = f.read()

new_composables = """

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
                .clip(RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xEE1E1E2C))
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
                            audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, it.toInt(), 0)
                        },
                        valueRange = 0f..15f
                    )
                }

                Column {
                    Text(text = "☀️ Kecerahan: ${"$"}{brightness.toInt()}", color = Color.White, fontSize = 12.sp)
                    Slider(
                        value = brightness,
                        onValueChange = { brightness = it },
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
"""

if 'QuickEdgePanel' not in code:
    code = code + new_composables
    with open('C:/Projects/Project-one-UI-/app/src/main/java/com/sukaginting/launcher/MainActivity.kt', 'w', encoding='utf-8') as f:
        f.write(code)
    print('QuickEdgePanel and Widgets added successfully!')
else:
    print('QuickEdgePanel already present.')
