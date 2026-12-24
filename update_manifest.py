with open('C:/Projects/Project-one-UI-/app/src/main/AndroidManifest.xml', 'r', encoding='utf-8') as f:
    manifest = f.read()

perm = '<uses-permission android:name="android.permission.WRITE_SETTINGS" tools:ignore="ProtectedPermissions" />'
if 'WRITE_SETTINGS' not in manifest:
    manifest = manifest.replace('<uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />', '<uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />\n    <uses-permission android:name="android.permission.WRITE_SETTINGS" />')
    with open('C:/Projects/Project-one-UI-/app/src/main/AndroidManifest.xml', 'w', encoding='utf-8') as f:
        f.write(manifest)
    print('Manifest updated with WRITE_SETTINGS permission.')
else:
    print('Permission already present in manifest.')
