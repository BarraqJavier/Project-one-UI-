import os
import subprocess
import zipfile

apk_path = r"C:\Projects\Project-one-UI-\apk_release_out\app-release.apk"
if os.path.exists(apk_path):
    size = os.path.getsize(apk_path)
    print(f"APK Size: {size} bytes ({size / 1024 / 1024:.2f} MB)")

    with zipfile.ZipFile(apk_path, "r") as z:
        for name in z.namelist():
            if name.startswith("META-INF/") and (name.endswith(".RSA") or name.endswith(".DSA") or name.endswith(".EC")):
                cert_data = z.read(name)
                cert_file = "temp_cert.rsa"
                with open(cert_file, "wb") as f:
                    f.write(cert_data)
                
                keytool_path = r"C:\Program Files\Java\jdk-23\bin\keytool.exe"
                res = subprocess.run([keytool_path, "-printcert", "-file", cert_file], capture_output=True, text=True)
                print("--- Certificate Info ---")
                print(res.stdout)
                break
else:
    print("APK not found at:", apk_path)
