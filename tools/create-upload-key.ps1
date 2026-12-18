# DJ Rahat first-release upload key helper
# Run from the repository root in Windows PowerShell.
# The private keystore is created locally and is never uploaded by this script.

param(
    [string]$Alias = "djrahat-upload",
    [string]$KeyStorePath = ".\djrahat-upload-key.jks"
)

$ErrorActionPreference = "Stop"

$keytoolCommand = Get-Command "keytool" -ErrorAction SilentlyContinue
if (-not $keytoolCommand) {
    throw "keytool was not found. Install a JDK (17 recommended) and add its bin folder to PATH."
}

if ([string]::IsNullOrWhiteSpace($Alias)) {
    throw "The key alias cannot be empty."
}

$fullPath = [System.IO.Path]::GetFullPath($KeyStorePath)
if (Test-Path -LiteralPath $fullPath) {
    throw "Refusing to overwrite an existing keystore: $fullPath. Back up and protect your existing key."
}

$parent = Split-Path -Parent $fullPath
if (-not (Test-Path -LiteralPath $parent)) {
    New-Item -ItemType Directory -Path $parent -Force | Out-Null
}

Write-Host ""
Write-Host "Creating a new DJ Rahat Google Play upload key." -ForegroundColor Cyan
Write-Host "Keystore: $fullPath"
Write-Host "Alias:    $Alias"
Write-Host ""
Write-Host "When keytool prompts for the keystore password, choose a strong password and save it securely."
Write-Host "When prompted for the key password, press ENTER to use the same password."
Write-Host "Do not send the keystore or password to anyone."
Write-Host ""

$keytoolArgs = @(
    "-genkeypair", "-v",
    "-keystore", $fullPath,
    "-storetype", "JKS",
    "-keyalg", "RSA",
    "-keysize", "2048",
    "-validity", "10000",
    "-alias", $Alias
)
& $keytoolCommand.Source @keytoolArgs

if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $fullPath)) {
    throw "keytool failed. No GitHub secret was created."
}

$fileInfo = Get-Item -LiteralPath $fullPath
if ($fileInfo.Length -lt 1000) {
    throw "The generated keystore is unexpectedly small. Check the keytool output before continuing."
}

$clipboardCommand = Get-Command "Set-Clipboard" -ErrorAction SilentlyContinue
if (-not $clipboardCommand) {
    throw "Keystore created at $fullPath, but Set-Clipboard is unavailable. Use PowerShell on Windows to copy its Base64 form."
}

$base64 = [Convert]::ToBase64String([System.IO.File]::ReadAllBytes($fullPath))
Set-Clipboard -Value $base64

Write-Host ""
Write-Host "SUCCESS: Local upload keystore created." -ForegroundColor Green
Write-Host "The Base64 keystore text has been copied to your clipboard."
Write-Host ""
Write-Host "Now add these GitHub repository Actions secrets:"
Write-Host "  DJRAHAT_UPLOAD_KEY_BASE64       = paste the clipboard contents"
Write-Host "  DJRAHAT_UPLOAD_KEY_ALIAS        = $Alias"
Write-Host "  DJRAHAT_UPLOAD_STORE_PASSWORD   = the keystore password you entered"
Write-Host "  DJRAHAT_UPLOAD_KEY_PASSWORD     = the same password (you pressed ENTER)"
Write-Host ""
Write-Host "Repository: https://github.com/rsimominur/djrahat-android"
Write-Host "Settings > Secrets and variables > Actions > New repository secret"
Write-Host ""
Write-Host "BACKUP: Copy $fullPath to two secure offline locations."
Write-Host "Never commit this .jks file. The repository .gitignore excludes it."
