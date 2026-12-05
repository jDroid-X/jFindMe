<#
.SYNOPSIS
    OS-Aware Installer for jFindMe (Android & iOS).
    Detects the connected mobile device OS at installation time and routes
    to the appropriate platform installer.
#>

param(
    [string]$ApkPath = "jButterFly\build\outputs\apk\debug\jButterFly-debug.apk",
    [string]$IpaPath = "ios\build\jFindMe.ipa"
)

Write-Host "=== jFindMe OS-Aware Installer ===" -ForegroundColor Cyan

# 1. Check for connected Android device via ADB
$adb = Get-Command adb -ErrorAction SilentlyContinue
if ($adb) {
    $androidDevices = & adb devices | Select-String -Pattern "\tdevice$"
    if ($androidDevices) {
        Write-Host "[OS DETECTED] Android device(s) connected via ADB." -ForegroundColor Green
        if (-not (Test-Path $ApkPath)) {
            Write-Host "[BUILD] APK not found at $ApkPath. Building debug APK..." -ForegroundColor Yellow
            & .\gradlew.bat :jButterFly:assembleDebug
            if ($LASTEXITCODE -ne 0) {
                Write-Error "Android Gradle build failed."
                exit 1
            }
        }
        Write-Host "[INSTALL] Installing $ApkPath to Android device..." -ForegroundColor Cyan
        & adb install -r $ApkPath
        exit $LASTEXITCODE
    }
}

# 2. Check for connected iOS device (libimobiledevice / idevice_id)
$idevice = Get-Command idevice_id -ErrorAction SilentlyContinue
if ($idevice) {
    $iosDevices = & idevice_id -l
    if ($iosDevices) {
        Write-Host "[OS DETECTED] iOS device connected ($($iosDevices[0]))." -ForegroundColor Green
        if (Test-Path $IpaPath) {
            $ideviceInstaller = Get-Command ideviceinstaller -ErrorAction SilentlyContinue
            if ($ideviceInstaller) {
                Write-Host "[INSTALL] Installing $IpaPath to iOS device..." -ForegroundColor Cyan
                & ideviceinstaller -i $IpaPath
                exit $LASTEXITCODE
            } else {
                Write-Error "ideviceinstaller not found. Install libimobiledevice/ideviceinstaller to deploy .ipa."
                exit 1
            }
        } else {
            Write-Warning "No iOS .ipa found at $IpaPath. This repository currently contains the native Android module (jButterFly). Add a KMP/Flutter/iOS target to generate $IpaPath."
            exit 1
        }
    }
}

Write-Warning "No connected Android (adb) or iOS (idevice_id) device detected. Connect a device with USB debugging / Trust enabled and retry."
exit 1
