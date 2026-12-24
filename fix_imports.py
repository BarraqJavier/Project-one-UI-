with open('C:/Projects/Project-one-UI-/app/src/main/java/com/sukaginting/launcher/MainActivity.kt', 'r', encoding='utf-8') as f:
    code = f.read()

target_import = 'import androidx.compose.foundation.combinedClickable'
new_imports = 'import androidx.compose.foundation.combinedClickable\nimport androidx.compose.foundation.clickable\nimport androidx.compose.foundation.gestures.detectTapGestures'

if target_import in code and 'detectTapGestures' not in code:
    code = code.replace(target_import, new_imports, 1)
    with open('C:/Projects/Project-one-UI-/app/src/main/java/com/sukaginting/launcher/MainActivity.kt', 'w', encoding='utf-8') as f:
        f.write(code)
    print('Imports added successfully!')
else:
    print('Imports already present or target not found.')
