with open('C:/Projects/Project-one-UI-/app/src/main/java/com/sukaginting/launcher/MainActivity.kt', 'r', encoding='utf-8') as f:
    code = f.read()

old_block = '''                Column {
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
                }'''

new_block = '''                Column {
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
                }'''

if old_block in code:
    code = code.replace(old_block, new_block, 1)
    with open('C:/Projects/Project-one-UI-/app/src/main/java/com/sukaginting/launcher/MainActivity.kt', 'w', encoding='utf-8') as f:
        f.write(code)
    print('QuickEdgePanel safely updated with try-catch blocks.')
else:
    print('Old block not found.')
