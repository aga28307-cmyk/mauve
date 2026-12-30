#Requires -Version 5.1
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$InstallerDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ProjectDir   = Split-Path -Parent $InstallerDir
$CacheDir     = Join-Path $InstallerDir '.cache'
$AssetsDir    = Join-Path $InstallerDir 'assets'
$StagingDir   = Join-Path $InstallerDir 'staging'
$DistDir      = Join-Path $ProjectDir 'dist'

New-Item -ItemType Directory -Force -Path $CacheDir, $AssetsDir, $DistDir | Out-Null

# 1. Read app version from package.json
$Pkg = Get-Content (Join-Path $ProjectDir 'package.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$AppVersion = [string]$Pkg.version
if (-not $AppVersion) { $AppVersion = '1.2.0' }
Write-Host "=== Building Mauve Windows Installer v$AppVersion ===" -ForegroundColor Cyan

# 2. Ensure UTF-8 BOM on Mauve.iss (required by Inno Setup for Cyrillic text)
$IssPath = Join-Path $InstallerDir 'Mauve.iss'
$IssBytes = [System.IO.File]::ReadAllBytes($IssPath)
if ($IssBytes.Length -lt 3 -or $IssBytes[0] -ne 0xEF -or $IssBytes[1] -ne 0xBB -or $IssBytes[2] -ne 0xBF) {
    $IssText = [System.Text.Encoding]::UTF8.GetString($IssBytes)
    [System.IO.File]::WriteAllText($IssPath, $IssText, (New-Object System.Text.UTF8Encoding($true)))
}

# 3. Locate Inno Setup 6 compiler (ISCC.exe)
$IsccPath = @(
    "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe",
    'C:\Program Files (x86)\Inno Setup 6\ISCC.exe',
    'C:\Program Files\Inno Setup 6\ISCC.exe'
) | Where-Object { Test-Path $_ } | Select-Object -First 1

if (-not $IsccPath) {
    $cmd = Get-Command ISCC.exe -ErrorAction SilentlyContinue
    if ($cmd) { $IsccPath = $cmd.Source }
}
if (-not $IsccPath) {
    throw "Inno Setup 6 (ISCC.exe) not found. Install it via: winget install --id JRSoftware.InnoSetup --scope user"
}
Write-Host "[1/6] Found Inno Setup: $IsccPath"

# 4. Ensure WebView2 SDK and Evergreen Bootstrapper are cached
$Wv2Version = '1.0.2903.40'
$Wv2Extract = Join-Path $CacheDir "webview2-$Wv2Version"
$Wv2Nupkg   = Join-Path $CacheDir "Microsoft.Web.WebView2.$Wv2Version.nupkg"
if (-not (Test-Path (Join-Path $Wv2Extract 'lib\net462\Microsoft.Web.WebView2.Core.dll'))) {
    Write-Host "[2/6] Downloading Microsoft.Web.WebView2 $Wv2Version..."
    Invoke-WebRequest -Uri "https://www.nuget.org/api/v2/package/Microsoft.Web.WebView2/$Wv2Version" -OutFile $Wv2Nupkg -UseBasicParsing
    if (Test-Path $Wv2Extract) { Remove-Item $Wv2Extract -Recurse -Force }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::ExtractToDirectory($Wv2Nupkg, $Wv2Extract)
} else {
    Write-Host "[2/6] Using cached Microsoft.Web.WebView2 $Wv2Version"
}

$BootstrapperPath = Join-Path $CacheDir 'MicrosoftEdgeWebview2Setup.exe'
if (-not (Test-Path $BootstrapperPath)) {
    Write-Host "      Downloading WebView2 Evergreen Bootstrapper..."
    Invoke-WebRequest -Uri 'https://go.microsoft.com/fwlink/p/?LinkId=2124703' -OutFile $BootstrapperPath -UseBasicParsing
}

# 5. Generate icon & wizard artwork if missing (or SVG updated)
$SvgPath = Join-Path $ProjectDir 'public\mauve-icon.svg'
$IcoPath = Join-Path $AssetsDir 'mauve.ico'
$NeedsAssets = (-not (Test-Path $IcoPath)) -or
               (-not (Test-Path (Join-Path $AssetsDir 'wizard-sidebar.bmp'))) -or
               (-not (Test-Path (Join-Path $AssetsDir 'wizard-small.bmp'))) -or
               ((Get-Item $SvgPath).LastWriteTimeUtc -gt (Get-Item $IcoPath).LastWriteTimeUtc)

if ($NeedsAssets) {
    Write-Host "[3/6] Generating app icon and wizard graphics from mauve-icon.svg..."
    & python (Join-Path $InstallerDir 'generate-assets.py')
    if ($LASTEXITCODE -ne 0) { throw "Asset generation failed (exit code $LASTEXITCODE)" }
} else {
    Write-Host "[3/6] Using up-to-date icon and wizard assets"
}

# 6. Clean and populate staging directory + compile Mauve.exe
Write-Host "[4/6] Compiling native Mauve.exe (x64, .NET Framework 4.8 + WebView2)..."
if (Test-Path $StagingDir) { Remove-Item $StagingDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $StagingDir, (Join-Path $StagingDir 'runtime'), (Join-Path $StagingDir 'app') | Out-Null

$AsmInfoPath = Join-Path $CacheDir 'AssemblyInfo.cs'
@"
using System.Reflection;
[assembly: AssemblyTitle("Mauve")]
[assembly: AssemblyDescription("Mauve — Desktop Cinema App")]
[assembly: AssemblyCompany("Mauve")]
[assembly: AssemblyProduct("Mauve")]
[assembly: AssemblyCopyright("Copyright (c) Mauve")]
[assembly: AssemblyVersion("$AppVersion.0")]
[assembly: AssemblyFileVersion("$AppVersion.0")]
"@ | Set-Content -Path $AsmInfoPath -Encoding UTF8

$CscPath = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe'
if (-not (Test-Path $CscPath)) {
    throw "C# compiler not found at $CscPath"
}

$WvCoreDll     = Join-Path $Wv2Extract 'lib\net462\Microsoft.Web.WebView2.Core.dll'
$WvWinFormsDll = Join-Path $Wv2Extract 'lib\net462\Microsoft.Web.WebView2.WinForms.dll'
$WvLoaderDll   = Join-Path $Wv2Extract 'runtimes\win-x64\native\WebView2Loader.dll'
$ManifestPath  = Join-Path $InstallerDir 'host\Mauve.exe.manifest'
$OutExePath    = Join-Path $StagingDir 'Mauve.exe'

& $CscPath /nologo /target:winexe /platform:x64 /optimize+ `
    "/out:$OutExePath" `
    "/win32icon:$IcoPath" `
    "/win32manifest:$ManifestPath" `
    "/reference:$WvCoreDll" `
    "/reference:$WvWinFormsDll" `
    /reference:System.dll `
    /reference:System.Drawing.dll `
    /reference:System.Windows.Forms.dll `
    (Join-Path $InstallerDir 'host\MauveHost.cs') `
    $AsmInfoPath

if ($LASTEXITCODE -ne 0) { throw "Compilation of Mauve.exe failed (exit code $LASTEXITCODE)" }

# 7. Stage WebView2 DLLs, portable Node.js runtime, and Mauve app files
Write-Host "[5/6] Staging runtime and application files..."
Copy-Item $WvCoreDll $StagingDir -Force
Copy-Item $WvWinFormsDll $StagingDir -Force
Copy-Item $WvLoaderDll $StagingDir -Force
Copy-Item (Join-Path $InstallerDir 'host\Mauve.exe.config') $StagingDir -Force

$NodeCmd = Get-Command node.exe -ErrorAction SilentlyContinue
if (-not $NodeCmd) { throw "node.exe not found in PATH" }
$NodeArch = (& $NodeCmd.Source -p "process.arch").Trim()
if ($NodeArch -ne 'x64') {
    throw "Expected 64-bit node.exe (x64), found '$NodeArch' at $($NodeCmd.Source)"
}
Copy-Item $NodeCmd.Source (Join-Path $StagingDir 'runtime\node.exe') -Force

Copy-Item (Join-Path $ProjectDir 'server.mjs') (Join-Path $StagingDir 'app\') -Force
Copy-Item (Join-Path $ProjectDir 'firebase-cloud.mjs') (Join-Path $StagingDir 'app\') -Force
Copy-Item (Join-Path $ProjectDir 'updater.mjs') (Join-Path $StagingDir 'app\') -Force
Copy-Item (Join-Path $ProjectDir 'package.json') (Join-Path $StagingDir 'app\') -Force
Copy-Item (Join-Path $ProjectDir 'public') (Join-Path $StagingDir 'app\public') -Recurse -Force

# 8. Build Windows installer via Inno Setup
Write-Host "[6/6] Compiling Windows Setup installer with Inno Setup..."
& $IsccPath "/DAppVersion=$AppVersion" $IssPath
if ($LASTEXITCODE -ne 0) { throw "Inno Setup compilation failed (exit code $LASTEXITCODE)" }

$OutInstaller = Join-Path $DistDir "Mauve-Setup-$AppVersion.exe"
$Info = Get-Item $OutInstaller
$SizeMB = [Math]::Round($Info.Length / 1MB, 2)
Write-Host ""
Write-Host "SUCCESS! Installer created:" -ForegroundColor Green
Write-Host "  $($Info.FullName) ($SizeMB MB)" -ForegroundColor Green
