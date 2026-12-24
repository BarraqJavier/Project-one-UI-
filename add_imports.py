with open('C:/Projects/Project-one-UI-/app/src/main/java/com/sukaginting/launcher/MainActivity.kt', 'r', encoding='utf-8') as f:
    code = f.read()

target = 'import androidx.compose.foundation.combinedClickable'
replacement = target + '\nimport androidx.compose.foundation.clickable\nimport androidx.compose.foundation.gestures.detectTapGestures'

if 'import androidx.compose.foundation.clickable' not in code:
    code = code.replace(target, replacement, 1)
    with open('C:/Projects/Project-one-UI-/app/src/main/java/com/sukaginting/launcher/MainActivity.kt', 'w', encoding='utf-8') as f:
        f.write(code)
    print('Successfully added missing clickable and detectTapGestures imports.')
else:
    print('Imports already present.')
