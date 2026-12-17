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

# Show any failure in a window as well as in the console: the black window alone is easy to miss.
trap {
    [void][Windows.Forms.MessageBox]::Show("التسطيب وقف:`n`n$($_.Exception.Message)", 'سكينة TV')
    break
}

function Invoke-Tv([string]$Command) {
    $ErrorActionPreference = 'Continue'
    $out = & $py -I $tv $Command
    if ($LASTEXITCODE -ne 0) { throw "The TV did not answer: $Command" }
    return @($out)
}

function ConvertTo-B64([string]$Text) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($Text)) }

function New-SetupForm {
    $gold = [Drawing.Color]::FromArgb(243, 227, 176)
    $back = [Drawing.Color]::FromArgb(16, 16, 24)
    $card = [Drawing.Color]::FromArgb(34, 34, 48)
    $muted = [Drawing.Color]::FromArgb(170, 170, 185)

    $f = New-Object Windows.Forms.Form
    $f.Text = 'سكينة TV'
    $screen = [Windows.Forms.Screen]::PrimaryScreen.WorkingArea.Height
    $f.ClientSize = New-Object Drawing.Size(660, [Math]::Min(790, $screen - 60))
    $f.StartPosition = 'CenterScreen'
    $f.AutoScroll = $true
    $f.RightToLeft = 'Yes'
    $f.RightToLeftLayout = $true
    $f.BackColor = $back
    $f.ForeColor = [Drawing.Color]::White
    $f.Font = New-Object Drawing.Font('Segoe UI', 11)

    function Add-Text($text, $y, $h, $color, $size, $style) {
        $l = New-Object Windows.Forms.Label
        $l.Text = $text
        $l.ForeColor = $color
        $l.Font = New-Object Drawing.Font('Segoe UI', [single]$size, [Drawing.FontStyle]$style)
        $l.SetBounds(30, $y, 590, $h)
        $f.Controls.Add($l)
        return $l
    }

    [void](Add-Text 'سكينة TV' 12 46 $gold 22 'Bold')
    [void](Add-Text "قبل ما تبدأ، على التلفزيون:`n١. الإعدادات ← تفضيلات الجهاز ← حول ← اضغط على Build ٧ مرات.`n٢. ارجع وافتح خيارات المطوّر (Developer options) وشغّل USB debugging أو Network debugging.`n٣. خلّي التلفزيون والكمبيوتر على نفس الواي فاي." 60 100 ([Drawing.Color]::White) 10 'Regular')

    $fields = @(
        @('ip', 'عنوان IP للتلفزيون', 'على التلفزيون: الإعدادات ← الشبكة والإنترنت ← اضغط على الشبكة المتصلة. مثال: 192.168.1.50'),
        @('family', 'اسم العيلة', 'هيظهر في الترحيب: "أهلا آل ..."'),
        @('assistant', 'اسم المساعد', 'الاسم اللي المساعد الذكي هيرد بيه'),
        @('city', 'المدينة', 'عشان مواقيت الصلاة والطقس'),
        @('method', 'طريقة حساب الصلاة', 'في مصر سيبها: الهيئة المصرية للمساحة'),
        @('key', 'مفتاح Groq (اختياري)', 'للمساعد الذكي بس. اعمل حساب مجاني، دوس Create API Key، وانسخه هنا.')
    )
    $boxes = @{}
    $y = 170
    foreach ($field in $fields) {
        $name = $field[0]
        [void](Add-Text $field[1] $y 24 $gold 11 'Bold')
        if ($name -eq 'method') {
            $b = New-Object Windows.Forms.ComboBox
            $b.DropDownStyle = 'DropDownList'
            $b.FlatStyle = 'Flat'
            [void]$b.Items.AddRange(@('الهيئة المصرية للمساحة', 'أم القرى (مكة)', 'رابطة العالم الإسلامي', 'أمريكا الشمالية ISNA', 'كراتشي', 'الخليج', 'الكويت', 'قطر'))
            $b.SelectedIndex = 0
        } else {
            $b = New-Object Windows.Forms.TextBox
            $b.BorderStyle = 'FixedSingle'
        }
        $b.BackColor = $card
        $b.ForeColor = [Drawing.Color]::White
        $b.SetBounds(30, $y + 26, 590, 28)
        $f.Controls.Add($b)
        $boxes[$name] = $b
        [void](Add-Text $field[2] ($y + 56) 20 $muted 9 'Regular')
        $y += 84
    }
    $boxes.assistant.Text = 'ونيس'
    $boxes.city.Text = 'القاهرة'
    $boxes.key.UseSystemPasswordChar = $true

    $link = New-Object Windows.Forms.LinkLabel
    $link.Text = 'افتح صفحة المفتاح: console.groq.com/keys'
    $link.LinkColor = $gold
    $link.Font = New-Object Drawing.Font('Segoe UI', 10)
    $link.SetBounds(30, $y - 6, 590, 24)
    $link.Add_LinkClicked({ Start-Process 'https://console.groq.com/keys' })
    $f.Controls.Add($link)

    $ok = New-Object Windows.Forms.Button
    $ok.Text = 'ابدأ التسطيب'
    $ok.FlatStyle = 'Flat'
    $ok.BackColor = $gold
    $ok.ForeColor = $back
    $ok.Font = New-Object Drawing.Font('Segoe UI', [single]13, [Drawing.FontStyle]::Bold)
    $ok.SetBounds(210, $y + 26, 240, 46)
    $ipBox = $boxes.ip
    $ok.Add_Click({
        if ($ipBox.Text.Trim() -notmatch '^[0-9]{1,3}(\.[0-9]{1,3}){3}(:[0-9]+)?$') {
            [void][Windows.Forms.MessageBox]::Show('اكتب عنوان IP بالأرقام، مثال: 192.168.1.50', 'سكينة TV')
            $ipBox.Focus()
        } else {
            $ok.FindForm().DialogResult = 'OK'
        }
    }.GetNewClosure())
    $f.AcceptButton = $ok
    $f.Controls.Add($ok)

    # Always visible: going back to the stock TV home is one click, so nobody has to fear trying Sakina.
    $undo = New-Object Windows.Forms.Button
    $undo.Text = '↩ استرجاع الوضع الأصلي'
    $undo.FlatStyle = 'Flat'
    $undo.BackColor = $card
    $undo.ForeColor = $gold
    $undo.Font = New-Object Drawing.Font('Segoe UI', [single]10, [Drawing.FontStyle]::Bold)
    $undo.SetBounds(400, 14, 220, 36)
    $undo.Add_Click({
        if ($ipBox.Text.Trim() -notmatch '^[0-9]{1,3}(\.[0-9]{1,3}){3}(:[0-9]+)?$') {
            [void][Windows.Forms.MessageBox]::Show('اكتب عنوان IP التلفزيون الأول (في الخانة تحت)، وبعدين دوس استرجاع.', 'سكينة TV')
            $ipBox.Focus(); return
        }
        $ask = 'هيرجّع التلفزيون زي ما كان: الشاشة الأصلية، والتطبيقات اللي اتخفت، ويشيل سكينة. تقدر تسطّبها تاني في أي وقت. نكمّل؟'
        if ([Windows.Forms.MessageBox]::Show($ask, 'سكينة TV', 'YesNo') -ne 'Yes') { return }
        $log = & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'uninstall.ps1') -TvHost $ipBox.Text.Trim() 2>&1 | Out-String
        if ($LASTEXITCODE -eq 0) { [void][Windows.Forms.MessageBox]::Show('تمام، التلفزيون رجع زي ما كان.', 'سكينة TV') }
        else { [void][Windows.Forms.MessageBox]::Show("ما اتمّش الاسترجاع:`n`n$log", 'سكينة TV') }
    }.GetNewClosure())
    $f.Controls.Add($undo)
    [void](Add-Text 'بعد الضغط: لو التلفزيون سأل Allow debugging علّم على Always allow ووافق. التسطيب بياخد كام دقيقة.' ($y + 80) 24 $muted 9 'Regular')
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
    if (-not $python) { Start-Process 'https://www.python.org/downloads/'; throw 'محتاج تسطّب Python الأول (فتحتلك الصفحة). علّم على Add Python to PATH، وبعدين شغّل setup تاني.' }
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
[void][Windows.Forms.MessageBox]::Show('تم التسطيب. دوس زرار Home في الريموت.', 'سكينة TV')
