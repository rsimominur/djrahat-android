$ErrorActionPreference = "Stop"

Write-Host ""
Write-Host "DJ Rahat - first Google Play upload key" -ForegroundColor Cyan
Write-Host "This script creates a new local JKS key. It never uploads the key."
Write-Host ""

$keytool = Get-Command "keytool.exe" -ErrorAction SilentlyContinue
if (-not $keytool) {
    $keytool = Get-Command "keytool" -ErrorAction SilentlyContinue
}
if (-not $keytool) {
    throw "keytool was not found. Install JDK 17 or run this from a terminal where the JDK bin folder is on PATH."
}

$directory = Join-Path ([Environment]::GetFolderPath("MyDocuments")) "DJRahatSigning"
New-Item -ItemType Directory -Path $directory -Force | Out-Null
$keystorePath = Join-Path $directory "djrahat-upload-key.jks"
$alias = "djrahat-upload"

if (Test-Path $keystorePath) {
    throw "A keystore already exists at $keystorePath. The script will not overwrite it. Back it up or choose a different safe location before proceeding."
}

Write-Host "The new keystore will be saved here:"
Write-Host $keystorePath -ForegroundColor Yellow
Write-Host ""
Write-Host "When keytool asks for passwords, enter a strong password and use the SAME password for the key when prompted (press ENTER at the key-password prompt)."
Write-Host "Keep this password safe. Do not send it to anyone."
Write-Host ""

& $keytool.Source -genkeypair -v -keystore $keystorePath -storetype JKS -keyalg RSA -keysize 2048 -validity 10000 -alias $alias
if ($LASTEXITCODE -ne 0 -or -not (Test-Path $keystorePath)) {
    throw "Key generation failed. No GitHub secret was prepared."
}

Write-Host ""
Write-Host "Verifying the new key. Enter the same keystore password when prompted." -ForegroundColor Cyan
& $keytool.Source -list -keystore $keystorePath -alias $alias
if ($LASTEXITCODE -ne 0) {
    throw "The keystore could not be verified. Keep the file safe and resolve the password/keytool issue before continuing."
}

$base64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($keystorePath))
Set-Clipboard -Value $base64

Write-Host ""
Write-Host "SUCCESS: the Base64 keystore value is now in your clipboard." -ForegroundColor Green
Write-Host "Create these four GitHub Actions repository secrets:"
Write-Host "  DJRAHAT_UPLOAD_KEY_BASE64       = paste the clipboard value"
Write-Host "  DJRAHAT_UPLOAD_KEY_ALIAS        = djrahat-upload"
Write-Host "  DJRAHAT_UPLOAD_STORE_PASSWORD   = the keystore password you entered"
Write-Host "  DJRAHAT_UPLOAD_KEY_PASSWORD     = the SAME password (you pressed ENTER at the key-password prompt)"
Write-Host ""
Write-Host "IMPORTANT:"
Write-Host "  1. Keep the JKS file and password in separate secure backups."
Write-Host "  2. Do not commit the JKS file to Git or send the file/password in chat."
Write-Host "  3. Paste the clipboard value only into the DJRAHAT_UPLOAD_KEY_BASE64 GitHub secret."
Write-Host "  4. Clear your clipboard after creating the secret."
Write-Host ""
Write-Host "Keystore path: $keystorePath"
