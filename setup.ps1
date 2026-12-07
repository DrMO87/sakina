# Sakina TV setup wizard (Windows). Installs the launcher on an Android TV and sends it the family's choices.
# Run setup.cmd, or: powershell -ExecutionPolicy Bypass -File setup.ps1
param([switch]$SelfTest)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$py = Join-Path $root 'tools\venv\Scripts\python.exe'
$tv = Join-Path $root 'tools\tv.py'
$backup = Join-Path $root 'backup'
$appId = 'com.gathin.tvhome'
Add-Type -AssemblyName System.Windows.Forms, System.Drawing

function Invoke-Tv([string]$Command) {
    $ErrorActionPreference = 'Continue'
    $out = & $py -I $tv $Command
    if ($LASTEXITCODE -ne 0) { throw "The TV did not answer: $Command" }
    return @($out)
}

function ConvertTo-B64([string]$Text) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($Text)) }

function New-SetupForm {
    $f = New-Object Windows.Forms.Form
    $f.Text = 'Sakina TV'
    $f.ClientSize = New-Object Drawing.Size(520, 400)
    $f.StartPosition = 'CenterScreen'
    $f.RightToLeft = 'Yes'
    $f.RightToLeftLayout = $true
    $f.Font = New-Object Drawing.Font('Segoe UI', 11)
    $fields = [ordered]@{
        ip        = 'عنوان IP للتلفزيون'
        family    = 'اسم العيلة'
        assistant = 'اسم المساعد'
        city      = 'المدينة'
        method    = 'طريقة حساب الصلاة'
        key       = 'مفتاح Groq (اختياري)'
    }
    $boxes = @{}
    $y = 20
    foreach ($name in $fields.Keys) {
        $l = New-Object Windows.Forms.Label
        $l.Text = $fields[$name]
        $l.SetBounds(20, $y + 3, 180, 28)
        if ($name -eq 'method') {
            $b = New-Object Windows.Forms.ComboBox
            $b.DropDownStyle = 'DropDownList'
            [void]$b.Items.AddRange(@('الهيئة المصرية للمساحة', 'أم القرى (مكة)', 'رابطة العالم الإسلامي', 'أمريكا الشمالية ISNA', 'كراتشي', 'الخليج', 'الكويت', 'قطر'))
            $b.SelectedIndex = 0
        } else {
            $b = New-Object Windows.Forms.TextBox
        }
        $b.SetBounds(210, $y, 290, 30)
        $f.Controls.Add($l)
        $f.Controls.Add($b)
        $boxes[$name] = $b
        $y += 48
    }
    $boxes.assistant.Text = 'ونيس'
    $boxes.city.Text = 'القاهرة'
    $boxes.key.UseSystemPasswordChar = $true
    $ok = New-Object Windows.Forms.Button
    $ok.Text = 'ابدأ التسطيب'
    $ok.SetBounds(160, $y + 20, 200, 44)
    $ok.DialogResult = 'OK'
    $f.AcceptButton = $ok
    $f.Controls.Add($ok)
    return @{ Form = $f; Boxes = $boxes }
}

# Apps the picker never offers: hiding any of these can leave the TV unusable.
$protected = 'settings|systemui|com\.google\.android\.gms|\.gsf|inputmethod|keyboard|tvinput|tvcenter|livetv|setupwraith|packageinstaller|com\.android\.vending|com\.gathin\.tvhome|launcher|bluetooth|remote|provider'

if ($SelfTest) {
    $null = New-SetupForm
    'com.android.tv.settings', 'com.netflix.ninja' | ForEach-Object { "$_ protected=$($_ -match $protected)" }
    return
}

# 1. Python environment for the ADB client
if (-not (Test-Path -LiteralPath $py)) {
    $python = Get-Command py, python -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $python) { throw 'Install Python 3 from https://www.python.org/downloads/ and run setup again.' }
    & $python.Source -m venv (Join-Path $root 'tools\venv')
    & $py -m pip install -q -r (Join-Path $root 'tools\requirements.txt')
    if ($LASTEXITCODE -ne 0) { throw 'Could not install the Python packages.' }
}

# 2. The APK: the one downloaded from the Releases page, or built here
$apkTarget = Join-Path $root 'launcher\app\build\outputs\apk\release\app-release.apk'
$apkShipped = Join-Path $root 'sakina-tv.apk'
if (Test-Path -LiteralPath $apkShipped) {
    New-Item -ItemType Directory -Force (Split-Path $apkTarget) | Out-Null
    Copy-Item -LiteralPath $apkShipped $apkTarget -Force
    $env:SKIP_BUILD = '1'
} else {
    Write-Host 'sakina-tv.apk is not next to setup.ps1: building it (needs JDK 17 and the Android SDK).'
}

# 3. Questions
$ui = New-SetupForm
if ($ui.Form.ShowDialog() -ne 'OK') { return }
$b = $ui.Boxes
$ip = $b.ip.Text.Trim()
if ($ip -notmatch '^[0-9]{1,3}(\.[0-9]{1,3}){3}(:[0-9]+)?$') { throw 'The TV address must look like 192.168.1.50' }
$key = $b.key.Text.Trim()
if ($key -and $key -notmatch '^[A-Za-z0-9_-]+$') { throw 'The API key has unexpected characters; copy it again.' }
$env:TV_HOST = $ip

Write-Host 'Connecting. If the TV asks "Allow debugging?", choose Always allow.'
& $py -I $tv --probe
if ($LASTEXITCODE -ne 0) { throw 'Could not connect. Turn on Developer options > Network debugging on the TV.' }

$extras = "--es family_b64 '$(ConvertTo-B64 $b.family.Text.Trim())' --es assistant_b64 '$(ConvertTo-B64 $b.assistant.Text.Trim())' --es city_b64 '$(ConvertTo-B64 $b.city.Text.Trim())' --es method '$(@(5,4,3,2,1,8,9,10)[$b.method.SelectedIndex])'"
try {
    $q = [Uri]::EscapeDataString($b.city.Text.Trim())
    $geo = Invoke-RestMethod "https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=ar"
    if ($geo.results) {
        $inv = [Globalization.CultureInfo]::InvariantCulture
        $extras += " --es lat '$($geo.results[0].latitude.ToString($inv))' --es lon '$($geo.results[0].longitude.ToString($inv))'"
    } else {
        Write-Warning 'City not found; the TV will use its own location.'
    }
} catch {
    Write-Warning 'Could not look the city up; the TV will use its own location.'
}

# 4. Remember the stock launcher for uninstall.ps1, then install
New-Item -ItemType Directory -Force $backup | Out-Null
$stockFile = Join-Path $backup 'stock-launcher.txt'
$homePkg = "$(Invoke-Tv 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' | Select-Object -Last 1)".Split('/')[0].Trim()
if ($homePkg -and $homePkg -ne $appId -and $homePkg -ne 'android') { Set-Content -LiteralPath $stockFile $homePkg -Encoding ascii }

# Put Settings in front first: on a re-run this makes the launcher release its background video before it is
# stopped. A player killed mid-playback can hold the TV's video decoder until a reboot.
Invoke-Tv 'am start -a android.settings.SETTINGS' | Out-Null
Start-Sleep -Seconds 3

powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'launcher\build-and-install.ps1') -TvHost $ip -HomeKeyService
if ($LASTEXITCODE -ne 0) { throw 'Install failed (see the message above).' }
Invoke-Tv "pm grant $appId android.permission.RECORD_AUDIO" | Out-Null

# 5. Send the choices (and the key, which is not written to any file here)
if ($key) { $extras += " --es api_key '$key' --es base_url 'https://api.groq.com/openai/v1' --es model 'openai/gpt-oss-120b'" }
Invoke-Tv "am start -n $appId/.SetupActivity $extras" | Out-Null
Start-Sleep -Seconds 3
Invoke-Tv 'input keyevent KEYCODE_HOME' | Out-Null

# 6. Optional: hide unwanted apps (disabled, never deleted; uninstall.ps1 brings them back)
$apps = Invoke-Tv 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER' |
    ForEach-Object { if ($_ -match '^\s*([A-Za-z0-9_.]+)/') { $Matches[1] } } |
    Sort-Object -Unique | Where-Object { $_ -notmatch $protected }
if ($apps) {
    $f = New-Object Windows.Forms.Form
    $f.Text = 'اختار البرامج اللي مش محتاجها'
    $f.ClientSize = New-Object Drawing.Size(520, 520)
    $f.StartPosition = 'CenterScreen'
    $f.Font = New-Object Drawing.Font('Segoe UI', 11)
    $list = New-Object Windows.Forms.CheckedListBox
    $list.SetBounds(10, 10, 500, 450)
    $list.CheckOnClick = $true
    [void]$list.Items.AddRange([object[]]@($apps))
    $ok = New-Object Windows.Forms.Button
    $ok.Text = 'إخفاء المحدد'
    $ok.SetBounds(160, 470, 200, 40)
    $ok.DialogResult = 'OK'
    $f.Controls.AddRange(@($list, $ok))
    if ($f.ShowDialog() -eq 'OK' -and $list.CheckedItems.Count -gt 0) {
        $file = Join-Path $backup ("debloat-{0:yyyyMMdd-HHmmss}.txt" -f (Get-Date))
        Set-Content -LiteralPath $file @($list.CheckedItems) -Encoding ascii
        powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'tools\disable.ps1') -TvHost $ip $file
        if ($LASTEXITCODE -ne 0) { Write-Warning 'Some apps were not hidden (see above).' }
    }
}

Write-Host 'Done. Press Home on the remote.'
