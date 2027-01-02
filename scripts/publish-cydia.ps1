<#
.SYNOPSIS
  Builds the iOS 9 Mauve .deb (WSL + Theos) and publishes the Cydia repo to the
  `cydia` branch of GitHub Pages (clean URL without `@` for legacy Cydia APT):

    https://aga28307-cmyk.github.io/mauve/

.PARAMETER SkipBuild
  Publish the existing ios9-mauve/repo without rebuilding.
#>
param(
  [switch]$SkipBuild,
  [string]$Repo = "aga28307-cmyk/mauve",
  [string]$Branch = "cydia",
  [string]$WslDistro = "Ubuntu"
)

$ErrorActionPreference = "Stop"
$env:PATH = "C:\Program Files\Git\cmd;C:\Program Files\GitHub CLI;$env:PATH"

$root = Split-Path -Parent $PSScriptRoot
$iosDir = Join-Path $root "ios9-mauve"
$repoDir = Join-Path $iosDir "repo"
$cdnBase = "https://cdn.jsdelivr.net/gh/$Repo@$Branch"

if (-not $SkipBuild) {
  Write-Host "==> Building .deb in WSL ($WslDistro)..."
  $wslPath = (wsl -d $WslDistro -- wslpath -a ($iosDir -replace '\\', '/')).Trim()
  wsl -d $WslDistro -- bash -lc "bash '$wslPath/build.sh'"
  if ($LASTEXITCODE -ne 0) { throw "build.sh failed ($LASTEXITCODE)" }
}

foreach ($f in "Packages", "Release", "CydiaIcon.png") {
  if (-not (Test-Path (Join-Path $repoDir $f))) { throw "Missing $f in $repoDir - run without -SkipBuild" }
}
$deb = Get-ChildItem (Join-Path $repoDir "debs") -Filter *.deb | Select-Object -First 1
if (-not $deb) { throw "No .deb in $repoDir\debs" }
Write-Host "==> Package: $($deb.Name)"

# Publish as a single orphan commit (keeps the branch tiny; only the latest .deb is served)
$tmp = Join-Path ([IO.Path]::GetTempPath()) ("mauve-cydia-" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $tmp | Out-Null
try {
  Copy-Item -Path (Join-Path $repoDir "*") -Destination $tmp -Recurse -Force
  Set-Content -Path (Join-Path $tmp ".nojekyll") -Value "" -NoNewline
  $remote = (git -C $root remote get-url origin).Trim()
  Push-Location $tmp
  try {
    git init -q
    git checkout -q -b $Branch
    git -c core.autocrlf=false add -A
    git -c user.name="Mauve Release" -c user.email="release@mauve.local" commit -q -m "Cydia repo: $($deb.Name)"
    git push -f $remote "${Branch}:${Branch}"
    if ($LASTEXITCODE -ne 0) { throw "git push failed" }
  } finally { Pop-Location }
} finally {
  Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
}

Write-Host "==> Purging jsDelivr cache..."
$paths = @("/", "/Release", "/Packages", "/Packages.bz2", "/Packages.gz", "/CydiaIcon.png", "/index.html",
           "/depictions/com.alex.mauve.html", "/debs/$($deb.Name)")
foreach ($p in $paths) {
  try { Invoke-RestMethod -Uri "https://purge.jsdelivr.net/gh/$Repo@$Branch$p" -TimeoutSec 20 | Out-Null } catch { Write-Warning "purge $p : $($_.Exception.Message)" }
}

Write-Host "==> Verifying..."
Start-Sleep -Seconds 3
$packages = (& curl.exe -s "$cdnBase/Packages") -join "`n"
if ($packages -notmatch [regex]::Escape($deb.Name)) { Write-Warning "CDN still serves an older Packages (cache). Retry purge in a minute." }
Write-Host ($packages -split "`n" | Select-String "^(Package|Version|Filename):" | Out-String)

Write-Host ""
Write-Host "Cydia source for iPad (GitHub Pages - recommended, use https://):" -ForegroundColor Green
Write-Host "  https://aga28307-cmyk.github.io/mauve/" -ForegroundColor Green
Write-Host "Fallback CDN mirror:" -ForegroundColor DarkGray
Write-Host "  $cdnBase/" -ForegroundColor DarkGray
