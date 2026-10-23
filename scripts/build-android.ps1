<#
Builds the arm64-v8a release APK without going through `tauri android build`'s symlink step.

The Tauri CLI symlinks libapp_lib.so into jniLibs; Windows only allows that with Developer Mode.
The Gradle build task in this project copies it instead, so this script does the frontend build once
and then drives Gradle directly. Run from anywhere:

    .\scripts\build-android.ps1

Output: src-tauri/gen/android/app/build/outputs/apk/arm64/release/app-arm64-release.apk
#>
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$tools = 'C:\Users\kreso\android-tools'

# Toolchain: environment if already set, otherwise this machine's user-space install.
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = "$tools\jdk17\jdk-17.0.20.1+1" }
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = "$tools\sdk" }
if (-not $env:ANDROID_NDK_HOME) { $env:ANDROID_NDK_HOME = "$env:ANDROID_HOME\ndk\27.2.12479018" }
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$ndkbin = "$env:ANDROID_NDK_HOME\toolchains\llvm\prebuilt\windows-x86_64\bin"
$env:PATH = "$env:USERPROFILE\.cargo\bin;$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\cmdline-tools\latest\bin;$ndkbin;$tools\mingw\mingw64\bin;$env:PATH"

# Host linker for build scripts (GNU Rust host). Harmless with an MSVC host.
if (-not $env:CC -and (Test-Path "$tools\mingw\mingw64\bin\gcc.exe")) {
    $env:CC = "$tools\mingw\mingw64\bin\gcc.exe"
    $env:CXX = "$tools\mingw\mingw64\bin\g++.exe"
    $env:AR = "$tools\mingw\mingw64\bin\ar.exe"
}
$env:CC_aarch64_linux_android = "$ndkbin\aarch64-linux-android27-clang.cmd"
$env:CXX_aarch64_linux_android = "$ndkbin\aarch64-linux-android27-clang++.cmd"
$env:AR_aarch64_linux_android = "$ndkbin\llvm-ar.exe"
$env:CARGO_BUILD_JOBS = '12'

Write-Host '==> frontend' -ForegroundColor Cyan
Push-Location "$root\ui"
try {
    pnpm install
    pnpm build
} finally { Pop-Location }

Write-Host '==> gradle (builds Rust + APK)' -ForegroundColor Cyan
Push-Location "$root\src-tauri\gen\android"
try {
    .\gradlew.bat assembleArm64Release --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "gradle failed with $LASTEXITCODE" }
} finally { Pop-Location }

$apk = "$root\src-tauri\gen\android\app\build\outputs\apk\arm64\release\app-arm64-release.apk"
if (-not (Test-Path $apk)) { throw "APK not found at $apk" }
Write-Host "==> APK: $apk" -ForegroundColor Green
