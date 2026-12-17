# Maintainer script: packs dist\sakina-tv.zip, the download that needs nothing installed on the user's computer.
# Needs sakina-tv.apk next to this script, a Python with pip, and internet access.
$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = 'Tls12'
$root = $PSScriptRoot
$version = '3.13.17'
$dist = Join-Path $root 'dist'
$stage = Join-Path $dist 'sakina-tv'
$apk = Join-Path $root 'sakina-tv.apk'
if (-not (Test-Path -LiteralPath $apk)) { throw 'Build the app first and copy it to sakina-tv.apk' }
if (Test-Path -LiteralPath $dist) { Remove-Item -LiteralPath $dist -Recurse -Force }
New-Item -ItemType Directory -Force $stage | Out-Null

Push-Location $root
try {
    $files = git ls-files setup.cmd setup.ps1 uninstall.ps1 restore.cmd README.md LICENSE NOTICE.md tools/tv.py tools/b64push.py tools/recovery.py tools/disable.ps1 tools/restore.ps1 tools/requirements.txt launcher/build-and-install.ps1 launcher/app/build.gradle launcher/FONT-LICENSE-OFL.txt launcher/ICONS-LICENSE-FLUENT-EMOJI.txt
    foreach ($file in $files) {
        $target = Join-Path $stage $file
        New-Item -ItemType Directory -Force (Split-Path $target) | Out-Null
        Copy-Item -LiteralPath $file $target
    }
} finally { Pop-Location }
Copy-Item -LiteralPath $apk $stage

# Portable Python sits where the scripts already look for their virtual environment.
$scripts = Join-Path $stage 'tools\venv\Scripts'
$packages = Join-Path $stage 'tools\venv\Lib\site-packages'
$zip = Join-Path $dist 'python-embed.zip'
Invoke-WebRequest "https://www.python.org/ftp/python/$version/python-$version-embed-amd64.zip" -OutFile $zip -UseBasicParsing
Expand-Archive -LiteralPath $zip -DestinationPath $scripts
Remove-Item -LiteralPath $zip
$signature = Get-AuthenticodeSignature (Join-Path $scripts 'python.exe')
if ($signature.Status -ne 'Valid' -or $signature.SignerCertificate.Subject -notmatch 'Python Software Foundation') {
    throw 'python.exe is not validly signed by the Python Software Foundation.'
}
# With a ._pth file Python searches only these folders; "..\.." is tools\, so its scripts can import each other.
$pth = Get-ChildItem $scripts -Filter 'python*._pth' | Select-Object -First 1
Add-Content -LiteralPath $pth.FullName -Value '..\Lib\site-packages', '..\..' -Encoding ascii
$short = ($version -split '\.')[0..1] -join '.'
# cryptography is compiled, so it is fetched for the bundled Python; adb-shell is pure Python and only ships as source.
$requirements = Get-Content (Join-Path $root 'tools\requirements.txt') | Where-Object { $_ -match '\S' }
$compiled = @($requirements | Where-Object { $_ -notmatch '^adb-shell' }) + 'pyasn1'
python -m pip install -q --target $packages --only-binary=:all: --platform win_amd64 --implementation cp --python-version $short $compiled
if ($LASTEXITCODE -ne 0) { throw 'pip could not fetch the libraries.' }
python -m pip install -q --upgrade --target $packages --no-deps @($requirements | Where-Object { $_ -match '^adb-shell' })
if ($LASTEXITCODE -ne 0) { throw 'pip could not fetch adb-shell.' }

Compress-Archive -Path $stage -DestinationPath (Join-Path $dist 'sakina-tv.zip') -Force
Get-Item (Join-Path $dist 'sakina-tv.zip') | ForEach-Object { '{0} ({1:N1} MB)' -f $_.FullName, ($_.Length / 1MB) }


