param([string]$msg = "update")
$adb = if (Get-Command adb -ErrorAction SilentlyContinue) { "adb" } else { "C:\LDPlayer\LDPlayer9\adb.exe" }

git add .
git diff --cached --quiet
if ($LASTEXITCODE -ne 0) {
    git commit -m $msg
}
git push
if ($LASTEXITCODE -ne 0) { Write-Host "Push gagal." -ForegroundColor Red; exit 1 }

$sha = (git rev-parse HEAD).Trim()
Write-Host "Menunggu GitHub Actions untuk commit $sha..."
$runId = $null
for ($i = 0; $i -lt 15; $i++) {
    Start-Sleep -Seconds 3
    $runId = gh run list --commit $sha --limit 1 --json databaseId --jq ".[0].databaseId"
    if ($runId) { break }
}
if (-not $runId) { Write-Host "Workflow tidak ditemukan." -ForegroundColor Red; exit 1 }

gh run watch $runId --exit-status
if ($LASTEXITCODE -ne 0) { Write-Host "Build gagal!" -ForegroundColor Red; exit 1 }

Remove-Item -Recurse -Force ".\apk_out" -ErrorAction SilentlyContinue
gh run download $runId -D ".\apk_out"

$apk = Get-ChildItem -Path ".\apk_out" -Filter "*.apk" -Recurse | Select-Object -First 1
if (-not $apk) { Write-Host "APK tidak ditemukan!" -ForegroundColor Red; exit 1 }

Write-Host "Memasang $($apk.Name) ke HP..."
& $adb install -r $apk.FullName
