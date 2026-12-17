# Puts the TV back: re-enables hidden apps and the stock launcher, then removes Sakina TV.
param([Parameter(Mandatory = $true)][string]$TvHost)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$env:TV_HOST = $TvHost
$py = Join-Path $root 'tools\venv\Scripts\python.exe'
$tv = Join-Path $root 'tools\tv.py'

$stockFile = Join-Path $root 'backup\stock-launcher.txt'
if (Test-Path -LiteralPath $stockFile) {
    $stock = (Get-Content -LiteralPath $stockFile -TotalCount 1).Trim()
} else {
    # No backup (for example this is a fresh copy of the ZIP): look for a known stock launcher on the TV.
    $stock = $null
    foreach ($candidate in 'com.google.android.tvlauncher', 'com.google.android.apps.tv.launcherx', 'com.google.android.leanbacklauncher', 'com.amazon.tv.launcher') {
        if (@(& $py -I $tv "pm list packages $candidate") -contains "package:$candidate") { $stock = $candidate; break }
    }
    if (-not $stock) { throw 'No stock launcher was found on the TV. Enable it by hand in Settings > Apps before removing Sakina TV.' }
}
if ($stock -notmatch '^[A-Za-z0-9_.]+$') { throw 'The stock launcher name is not a package name.' }
foreach ($list in Get-ChildItem (Join-Path $root 'backup') -Filter 'debloat-*.txt' -ErrorAction SilentlyContinue) {
    powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'tools\restore.ps1') -TvHost $TvHost -Stock $stock $list.FullName
    if ($LASTEXITCODE -ne 0) { throw "Could not restore the apps in $($list.Name); nothing was uninstalled." }
}
& $py -I $tv "pm enable --user 0 $stock"
$enabled = & $py -I $tv "pm list packages -e $stock"
if ("$enabled" -notmatch [regex]::Escape($stock)) { throw "$stock is not enabled; Sakina TV was left installed." }
& $py -I $tv 'pm uninstall com.gathin.tvhome'
& $py -I $tv 'input keyevent KEYCODE_HOME'
