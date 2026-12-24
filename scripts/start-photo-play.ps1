param(
    [ValidateRange(1, 200)][int]$Limit = 5,
    [switch]$Usb,
    [string]$Cert,
    [string]$Key
)
$ErrorActionPreference = "Stop"
if ([bool]$Cert -ne [bool]$Key -or ($Usb -and $Cert)) { throw "請選 USB 或同時提供 HTTPS 憑證與私鑰。" }
$node = (Get-Command node).Source
$options = @((Join-Path $PSScriptRoot "play-server.js"), "--port", "4173")
if ($Cert) {
    $options += @("--lan","--cert",(Resolve-Path $Cert).Path,"--key",(Resolve-Path $Key).Path)
} elseif ($Usb) {
    $adb = Join-Path $PSScriptRoot "..\android\.tooling\android-sdk\platform-tools\adb.exe"
    if (!(Test-Path $adb)) { $adb = (Get-Command adb).Source }
    if ((& $adb get-state 2>$null) -ne "device") { throw "請只連接一台已授權 USB 偵錯的 Android 裝置。" }
} else {
    Write-Host "請用 Chrome 開啟 http://127.0.0.1:4173/play.html"
}
$original = @($env:GEMINI_API_KEY,$env:POCKETKB_PHOTO_LIMIT,$env:POCKETKB_PHOTO_CODE)
$mapped = $false
try {
    if (!$env:GEMINI_API_KEY) {
        $secret = Read-Host "貼上 Gemini API 金鑰（隱藏輸入，只在本次使用）" -AsSecureString
        $env:GEMINI_API_KEY = [Net.NetworkCredential]::new("",$secret).Password.Trim()
        $secret.Dispose()
    }
    if (!$env:GEMINI_API_KEY) { throw "未設定 Gemini 金鑰。" }
    $env:POCKETKB_PHOTO_LIMIT = "$Limit"
    $env:POCKETKB_PHOTO_CODE = [Guid]::NewGuid().ToString("N").Substring(0,16)
    if ($Usb) {
        & $adb reverse --no-rebind tcp:4173 tcp:4173
        if ($LASTEXITCODE) { throw "USB 轉送設定失敗，請檢查裝置與連接埠。" }
        $mapped = $true
        Write-Host "App 內請選 USB 本機試玩。"
    }
    Write-Host "本次試玩配對碼 $env:POCKETKB_PHOTO_CODE（限本人或試玩組員使用）"
    Write-Host "本次最多送出 $Limit 次生成請求，重新啟動會重新計算。按 Ctrl+C 結束。"
    & $node @options
} finally {
    $env:GEMINI_API_KEY,$env:POCKETKB_PHOTO_LIMIT,$env:POCKETKB_PHOTO_CODE = $original
    if ($mapped) { & $adb reverse --remove tcp:4173 }
}
