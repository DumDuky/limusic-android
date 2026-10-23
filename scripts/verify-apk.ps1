<#
Checks a built APK without a device: signature, manifest identity, ABI, native libraries and the
JNI entry points the Kotlin media bridge calls.

    .\scripts\verify-apk.ps1 -Apk src-tauri\gen\android\app\build\outputs\apk\arm64\release\app-arm64-release.apk
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$Apk
)

$ErrorActionPreference = 'Stop'
$tools = 'C:\Users\kreso\android-tools'

if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = "$tools\sdk" }
if (-not $env:ANDROID_NDK_HOME) { $env:ANDROID_NDK_HOME = "$env:ANDROID_HOME\ndk\27.2.12479018" }

$buildTools = Get-ChildItem "$env:ANDROID_HOME\build-tools" -Directory | Sort-Object Name -Descending | Select-Object -First 1
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'
$aapt2 = Join-Path $buildTools.FullName 'aapt2.exe'
$llvm = Join-Path $env:ANDROID_NDK_HOME 'toolchains\llvm\prebuilt\windows-x86_64\bin'

if (-not (Test-Path $Apk)) { throw "APK not found: $Apk" }
Add-Type -AssemblyName System.IO.Compression.FileSystem

Write-Host "==> $Apk" -ForegroundColor Cyan

Write-Host '--- signature' -ForegroundColor Cyan
& $apksigner verify --print-certs $Apk

Write-Host '--- manifest' -ForegroundColor Cyan
& $aapt2 dump badging $Apk | Select-String 'package:|sdkVersion|targetSdkVersion|application-label|native-code'

Write-Host '--- archive' -ForegroundColor Cyan
$zip = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path $Apk))
try {
    $libs = @($zip.Entries | Where-Object { $_.FullName -like 'lib/arm64-v8a/*.so' })
    if ($libs.Count -eq 0) { throw 'no arm64-v8a native libraries in the APK' }
    $libs | ForEach-Object { '  {0,-24} {1,10:N0} bytes' -f $_.Name, $_.Length }

    # extractNativeLibs=false means the loader maps these straight out of the APK: they must be
    # stored (not deflated) and page-aligned.
    $compressed = @($libs | Where-Object { $_.CompressedLength -ne $_.Length })
    if ($compressed.Count -gt 0) {
        Write-Host "  WARNING: deflated native libs (load may fail): $($compressed.Name -join ', ')" -ForegroundColor Yellow
    } else {
        Write-Host '  native libs are stored uncompressed (extractNativeLibs=false)' -ForegroundColor Green
    }

    $tmp = Join-Path $env:TEMP "limusic-apk-$([guid]::NewGuid())"
    New-Item -ItemType Directory -Force -Path $tmp | Out-Null
    try {
        foreach ($entry in $libs) {
            $out = Join-Path $tmp $entry.Name
            [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $out, $true)
        }

        Write-Host '--- DT_NEEDED closure' -ForegroundColor Cyan
        $system = @('libc.so', 'libm.so', 'libdl.so', 'libz.so', 'liblog.so', 'libandroid.so',
            'libOpenSLES.so', 'libEGL.so', 'libGLESv1_CM.so', 'libGLESv2.so', 'libnativewindow.so',
            'libaaudio.so', 'libvulkan.so', 'libjnigraphics.so', 'libmediandk.so', 'libcamera2ndk.so',
            'libsync.so', 'libui.so', 'libcutils.so', 'libutils.so', 'libbinder.so', 'libunwind.so')
        $present = @($libs | ForEach-Object Name)
        $missing = @()
        foreach ($lib in $libs) {
            $path = Join-Path $tmp $lib.Name
            $needed = & (Join-Path $llvm 'llvm-readelf.exe') -d $path |
                Select-String 'Shared library: \[(.+?)\]' |
                ForEach-Object { $_.Matches[0].Groups[1].Value }
            foreach ($n in $needed) {
                if ($n -notin $present -and $n -notin $system) {
                    $missing += "$($lib.Name) -> $n"
                }
            }
        }
        if ($missing.Count) {
            Write-Host "  MISSING: $($missing -join '; ')" -ForegroundColor Red
            exit 1
        }
        Write-Host '  every DT_NEEDED library is packaged or a platform library' -ForegroundColor Green

        $appLib = Join-Path $tmp 'libapp_lib.so'
        if (-not (Test-Path $appLib)) { throw 'libapp_lib.so is missing from the APK' }
        Write-Host '--- JNI exports' -ForegroundColor Cyan
        $symbols = & (Join-Path $llvm 'llvm-nm.exe') -D --defined-only $appLib
        $required = @(
            'JNI_OnLoad',
            'Java_com_limusic_desktop_MediaBridgeNative_nativeInit',
            'Java_com_limusic_desktop_MediaBridgeNative_nativeCommand'
        )
        foreach ($sym in $required) {
            if ($symbols -match "\b$sym\b") {
                Write-Host "  $sym OK" -ForegroundColor Green
            } else {
                Write-Host "  $sym MISSING" -ForegroundColor Red
                exit 1
            }
        }
    } finally {
        Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
    }
} finally {
    $zip.Dispose()
}

Write-Host '==> APK looks structurally installable' -ForegroundColor Green
