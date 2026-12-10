# Setează locația GPS a emulatorului (pentru demo / teste).
#
# Folosire (din folderul proiectului, cu emulatorul pornit):
#   .\tools\emulator-location.ps1 chengdu          # oraș din listă
#   .\tools\emulator-location.ps1 30.57 104.07     # latitudine longitudine
#   .\tools\emulator-location.ps1 list             # arată orașele
#   .\tools\emulator-location.ps1 off              # revine la GPS-ul normal al emulatorului
#
# După comandă: atinge bara de locație din ecranul Scan; dacă nu se schimbă, rulează comanda din nou.

param(
    [Parameter(Position = 0)] [string] $Place = "list",
    [Parameter(Position = 1)] [string] $Longitude
)

$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
if (-not (Test-Path $adb)) { Write-Error "adb nu a fost găsit la $adb"; exit 1 }

$cities = [ordered]@{
    chengdu   = @{ lat = 30.5728; lon = 104.0665; province = "Sichuan" }
    chongqing = @{ lat = 29.5630; lon = 106.5516; province = "Chongqing" }
    guangzhou = @{ lat = 23.1291; lon = 113.2644; province = "Guangdong" }
    shenzhen  = @{ lat = 22.5431; lon = 114.0579; province = "Guangdong" }
    beijing   = @{ lat = 39.9042; lon = 116.4074; province = "Beijing" }
    shanghai  = @{ lat = 31.2304; lon = 121.4737; province = "Shanghai" }
    hangzhou  = @{ lat = 30.2741; lon = 120.1551; province = "Zhejiang" }
    xian      = @{ lat = 34.3416; lon = 108.9398; province = "Shaanxi" }
    changsha  = @{ lat = 28.2282; lon = 112.9388; province = "Hunan" }
    kunming   = @{ lat = 25.0389; lon = 102.7183; province = "Yunnan" }
    lanzhou   = @{ lat = 36.0611; lon = 103.8343; province = "Gansu" }
    urumqi    = @{ lat = 43.8256; lon = 87.6168;  province = "Xinjiang" }
    hongkong  = @{ lat = 22.3193; lon = 114.1694; province = "Hong Kong" }
    timisoara = @{ lat = 45.7489; lon = 21.2087;  province = "(în afara Chinei)" }
}

function Invoke-Adb { & $adb shell @args }

switch ($Place.ToLower()) {
    "list" {
        Write-Host "Orașe disponibile:"
        foreach ($k in $cities.Keys) { Write-Host ("  {0,-10} {1}" -f $k, $cities[$k].province) }
        exit 0
    }
    "off" {
        Invoke-Adb cmd location providers remove-test-provider gps
        Write-Host "Locația de test a fost ștearsă; emulatorul folosește din nou GPS-ul lui."
        exit 0
    }
}

if ($Longitude) {
    $lat = [double]::Parse($Place, [Globalization.CultureInfo]::InvariantCulture)
    $lon = [double]::Parse($Longitude, [Globalization.CultureInfo]::InvariantCulture)
    $label = "$lat, $lon"
} elseif ($cities.Contains($Place.ToLower())) {
    $c = $cities[$Place.ToLower()]
    $lat = $c.lat; $lon = $c.lon; $label = "$Place ($($c.province))"
} else {
    Write-Error "Nu cunosc '$Place'. Rulează: .\tools\emulator-location.ps1 list"
    exit 1
}

# Pregătire (sigur de repetat): permite locația de test și pornește furnizorul "gps" de test.
Invoke-Adb appops set com.android.shell android:mock_location allow
Invoke-Adb cmd location providers add-test-provider gps 2>$null
Invoke-Adb cmd location providers set-test-provider-enabled gps true

$loc = [string]::Format([Globalization.CultureInfo]::InvariantCulture, "{0},{1}", $lat, $lon)
Invoke-Adb cmd location providers set-test-provider-location gps --location $loc --accuracy 8
Write-Host "Locația emulatorului: $label"
