param(
    [Parameter(Mandatory = $false)]
    [string]$Version = "",
    [Parameter(Mandatory = $false)]
    [string]$Notes = "",
    [switch]$SkipBuild,
    [switch]$SkipCydia
)

$ErrorActionPreference = "Stop"
$env:PATH = "C:\Program Files\Git\cmd;C:\Program Files\GitHub CLI;$env:PATH"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $ProjectRoot

if (-not $Version) {
    $pkg = Get-Content (Join-Path $ProjectRoot "pc-mauve\package.json") -Raw | ConvertFrom-Json
    $Version = $pkg.version
}
$Tag = "v$Version"
if (-not $Notes) {
    $Notes = "Mauve $Tag — релиз для Android (APK) и Windows (Setup EXE)."
}

Write-Host "=== Publishing Mauve $Tag to GitHub ===" -ForegroundColor Cyan

if (-not $SkipBuild) {
    Write-Host "[1/4] Building Android Release APK..." -ForegroundColor Yellow
    & "$ProjectRoot\gradlew.bat" :app:testDebugUnitTest :app:assembleRelease
    if ($LASTEXITCODE -ne 0) { throw "Android release build failed" }

    Write-Host "[2/4] Building Windows Setup EXE..." -ForegroundColor Yellow
    & powershell -NoProfile -ExecutionPolicy Bypass -File "$ProjectRoot\pc-mauve\installer\build-installer.ps1"
    if ($LASTEXITCODE -ne 0) { throw "Windows installer build failed" }
}

$ApkSource = Join-Path $ProjectRoot "app\build\outputs\apk\release\app-release.apk"
$ApkNamed = Join-Path $ProjectRoot "app\build\outputs\apk\release\mauve-$Version-release.apk"
$ExePath = Join-Path $ProjectRoot "pc-mauve\dist\Mauve-Setup-$Version.exe"

if (-not (Test-Path $ApkSource)) { throw "APK not found: $ApkSource" }
if (-not (Test-Path $ExePath)) { throw "EXE not found: $ExePath" }
Copy-Item $ApkSource $ApkNamed -Force

Write-Host "[3/4] Committing & pushing main branch + tag $Tag..." -ForegroundColor Yellow
git add -A
$status = git status --porcelain
if ($status) {
    git commit -m "Release $Tag"
}
git push -u origin main

$existingTag = git tag -l $Tag
if (-not $existingTag) {
    git tag -a $Tag -m "Mauve $Tag"
    git push origin $Tag
}

Write-Host "[4/4] Creating/updating GitHub Release $Tag with APK + EXE..." -ForegroundColor Yellow
$relExists = $false
try {
    gh release view $Tag *> $null
    if ($LASTEXITCODE -eq 0) { $relExists = $true }
} catch { $relExists = $false }

if ($relExists) {
    gh release upload $Tag $ApkNamed $ExePath --clobber
    gh release edit $Tag --notes $Notes
} else {
    gh release create $Tag $ApkNamed $ExePath --title "Mauve $Tag" --notes $Notes
}

if (-not $SkipCydia) {
    Write-Host "[+] Building iOS 9 .deb and publishing Cydia repo..." -ForegroundColor Yellow
    & (Join-Path $PSScriptRoot "publish-cydia.ps1")
    $debFile = Get-ChildItem (Join-Path (Split-Path -Parent $PSScriptRoot) "ios9-mauve\repo\debs") -Filter *.deb -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($debFile) { gh release upload $Tag $debFile.FullName --clobber }
}

Write-Host "SUCCESS! Published https://github.com/aga28307-cmyk/mauve/releases/tag/$Tag" -ForegroundColor Green
