$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$tools = Join-Path $root '.tools'
$jdkDir = Join-Path $tools 'jdk17'
$gradleDir = Join-Path $tools 'gradle'
$sdkDir = Join-Path $tools 'android-sdk'
$dlDir = Join-Path $tools 'downloads'

New-Item -ItemType Directory -Force -Path $tools, $dlDir, $sdkDir | Out-Null

function Download-File($url, $dest, $label) {
    if (Test-Path $dest) {
        Write-Output "[Skip] $label already downloaded"
        return
    }
    Write-Output "[Download] $label ..."
    & curl.exe -fL --retry 3 --silent --show-error -o $dest $url
    if ($LASTEXITCODE -ne 0) { throw "Failed to download $label from $url" }
    $sizeMb = [math]::Round((Get-Item $dest).Length / 1MB, 1)
    Write-Output "[Done] $label ($sizeMb MB)"
}

# 1. JDK 17 (Adoptium Temurin)
$jdkZip = Join-Path $dlDir 'temurin17.zip'
if (-not (Test-Path (Join-Path $jdkDir 'bin\java.exe'))) {
    Download-File 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' $jdkZip 'JDK 17 (Temurin)'
    Write-Output '[Extract] JDK 17 ...'
    $tmpJdk = Join-Path $tools '_tmp_jdk'
    Remove-Item -Recurse -Force -ErrorAction SilentlyContinue $tmpJdk, $jdkDir
    New-Item -ItemType Directory -Force -Path $tmpJdk | Out-Null
    & tar.exe -xf $jdkZip -C $tmpJdk
    $inner = Get-ChildItem -Directory $tmpJdk | Select-Object -First 1
    Move-Item -Path $inner.FullName -Destination $jdkDir
    Remove-Item -Recurse -Force $tmpJdk
}

# 2. Gradle 8.10.2
$gradleZip = Join-Path $dlDir 'gradle-8.10.2-bin.zip'
if (-not (Test-Path (Join-Path $gradleDir 'bin\gradle.bat'))) {
    Download-File 'https://services.gradle.org/distributions/gradle-8.10.2-bin.zip' $gradleZip 'Gradle 8.10.2'
    Write-Output '[Extract] Gradle 8.10.2 ...'
    $tmpGradle = Join-Path $tools '_tmp_gradle'
    Remove-Item -Recurse -Force -ErrorAction SilentlyContinue $tmpGradle, $gradleDir
    New-Item -ItemType Directory -Force -Path $tmpGradle | Out-Null
    & tar.exe -xf $gradleZip -C $tmpGradle
    $inner = Get-ChildItem -Directory $tmpGradle | Select-Object -First 1
    Move-Item -Path $inner.FullName -Destination $gradleDir
    Remove-Item -Recurse -Force $tmpGradle
}

# 3. Android Command-Line Tools
$cmdZip = Join-Path $dlDir 'cmdline-tools.zip'
$cmdLatest = Join-Path $sdkDir 'cmdline-tools\latest'
if (-not (Test-Path (Join-Path $cmdLatest 'bin\sdkmanager.bat'))) {
    Download-File 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip' $cmdZip 'Android Command-line Tools'
    Write-Output '[Extract] Android Command-line Tools ...'
    $tmpCmd = Join-Path $tools '_tmp_cmd'
    Remove-Item -Recurse -Force -ErrorAction SilentlyContinue $tmpCmd, $cmdLatest
    New-Item -ItemType Directory -Force -Path $tmpCmd, (Join-Path $sdkDir 'cmdline-tools') | Out-Null
    & tar.exe -xf $cmdZip -C $tmpCmd
    Move-Item -Path (Join-Path $tmpCmd 'cmdline-tools') -Destination $cmdLatest
    Remove-Item -Recurse -Force $tmpCmd
}

# 4. Install Android SDK components (platform-tools / adb, android-35, build-tools 35.0.0)
$env:JAVA_HOME = $jdkDir
$env:ANDROID_HOME = $sdkDir
$env:ANDROID_SDK_ROOT = $sdkDir
$env:PATH = "$jdkDir\bin;$gradleDir\bin;$sdkDir\platform-tools;$env:PATH"

$sdkManager = Join-Path $cmdLatest 'bin\sdkmanager.bat'
Write-Output '[SDK] Accepting Android SDK licenses...'
$yesInput = ("y`n" * 30)
$yesInput | & $sdkManager --sdk_root="$sdkDir" --licenses | Out-Null

Write-Output '[SDK] Installing platform-tools (adb), platforms;android-35, build-tools;35.0.0 ...'
$yesInput | & $sdkManager --sdk_root="$sdkDir" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
if ($LASTEXITCODE -ne 0) { throw "sdkmanager install failed with exit code $LASTEXITCODE" }

# 5. Write android-app/local.properties
$escapedSdk = $sdkDir -replace '\\', '\\\\'
$localProps = Join-Path $root 'android-app\local.properties'
Set-Content -Path $localProps -Value "sdk.dir=$escapedSdk" -Encoding ASCII

# Clean up downloaded zip archives to save ~450MB disk space
Remove-Item -Recurse -Force -ErrorAction SilentlyContinue $dlDir

Write-Output '===================================================='
Write-Output 'Local Android build toolchain is ready!'
Write-Output "JAVA_HOME:    $jdkDir"
Write-Output "ANDROID_HOME: $sdkDir"
Write-Output "GRADLE_BIN:   $gradleDir\bin\gradle.bat"
$ErrorActionPreference = 'Continue'
& (Join-Path $jdkDir 'bin\java.exe') -version 2>&1
& (Join-Path $sdkDir 'platform-tools\adb.exe') version
Write-Output '===================================================='
