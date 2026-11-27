param(
    [switch]$Install,
    [switch]$DebugBuild
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$tools = Join-Path $root '.tools'
$jdkDir = Join-Path $tools 'jdk17'
$gradleBat = Join-Path $tools 'gradle\bin\gradle.bat'
$sdkDir = Join-Path $tools 'android-sdk'
$adbExe = Join-Path $sdkDir 'platform-tools\adb.exe'
$androidAppDir = Join-Path $root 'android-app'
$distDir = Join-Path $root 'dist'
$versionName = '2.5.0'

if (-not (Test-Path $gradleBat)) {
    throw '本地构建环境尚未安装，请先运行 scripts/setup-local-android.ps1'
}

$env:JAVA_HOME = $jdkDir
$env:ANDROID_HOME = $sdkDir
$env:ANDROID_SDK_ROOT = $sdkDir
$env:GRADLE_USER_HOME = Join-Path $tools 'gradle-home'
$env:PATH = "$jdkDir\bin;$sdkDir\platform-tools;$env:PATH"

$task = if ($DebugBuild) { 'assembleDebug' } else { 'assembleRelease' }
$modeLabel = if ($DebugBuild) { 'Debug' } else { 'Release (Signed + R8)' }
Write-Output "[Build] Compiling 瑞通知 (RuiNotify) v$versionName [$modeLabel]..."

Push-Location $androidAppDir
try {
    & $gradleBat $task
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed with exit code $LASTEXITCODE" }
} finally {
    Pop-Location
}

$apkSrc = if ($DebugBuild) {
    Join-Path $androidAppDir 'app\build\outputs\apk\debug\app-debug.apk'
} else {
    Join-Path $androidAppDir 'app\build\outputs\apk\release\app-release.apk'
}
if (-not (Test-Path $apkSrc)) {
    throw "未找到编译产物: $apkSrc（请检查 .signing/keystore.properties 是否存在）"
}

New-Item -ItemType Directory -Force -Path $distDir | Out-Null
$apkDest = Join-Path $distDir "RuiNotify-v$versionName.apk"
Copy-Item -Path $apkSrc -Destination $apkDest -Force

$sizeMb = [math]::Round((Get-Item $apkDest).Length / 1MB, 2)
$sha256 = (Get-FileHash $apkDest -Algorithm SHA256).Hash.ToLower()
Write-Output "===================================================="
Write-Output "APK 编译成功: $apkDest ($sizeMb MB)"
Write-Output "SHA-256:     $sha256"
Write-Output "===================================================="

if ($Install) {
    Write-Output '[ADB] Installing APK to connected Android device...'
    & $adbExe install -r $apkDest
    if ($LASTEXITCODE -ne 0) { throw 'ADB install failed. 请确认手机已连接并开启 USB 调试。' }
    Write-Output '[ADB] Launching 瑞通知...'
    & $adbExe shell am start -n com.hookbell.app/.MainActivity
}
