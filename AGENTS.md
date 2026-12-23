# Aturan Kerja Hermes — Project-one-UI-
- Hanya baca dan edit file yang relevan dengan permintaan user (jangan scan seluruh repo).
- Dilarang mengubah `signingConfigs`, keystore, GitHub Secrets, atau `.github/workflows/` kecuali diminta tegas.
- Dilarang menjalankan `git push --force`.
- Setelah selesai mengedit kode, jalankan `.\deploy.ps1 "<pesan commit singkat>"`.
- Jika build GitHub Actions gagal, ambil log error singkat (`gh run view --log-failed`) lalu perbaiki maksimal 2 kali percobaan sebelum melapor.
