# Optional LAN discovery; no installation or external Internet required.
$ErrorActionPreference = 'Stop'
$udp = New-Object System.Net.Sockets.UdpClient
$udp.EnableBroadcast = $true
$udp.Client.ReceiveTimeout = 300
$payload = [Text.Encoding]::ASCII.GetBytes('HACHIHI_CAST_DISCOVER_V1')
$found = @{}
try {
    $targets = @('255.255.255.255')
    try {
        foreach ($addr in Get-NetIPAddress -AddressFamily IPv4 -ErrorAction Stop) {
            if ($addr.IPAddress -like '127.*' -or $addr.IPAddress -like '169.254.*' -or $addr.PrefixLength -lt 1 -or $addr.PrefixLength -gt 30) { continue }
            $bytes = ([System.Net.IPAddress]::Parse($addr.IPAddress)).GetAddressBytes()
            for ($i=0; $i -lt 4; $i++) {
                $bits = [Math]::Min(8,[Math]::Max(0,($addr.PrefixLength-8*$i)))
                $hostmask = [int]([Math]::Pow(2,8-$bits)-1)
                $bytes[$i] = [byte]($bytes[$i] -bor $hostmask)
            }
            $targets += ([System.Net.IPAddress]::new($bytes)).ToString()
        }
    } catch {}
    Write-Host 'Finding HACHIHI Cast phones on LAN...'
    foreach ($target in ($targets | Select-Object -Unique)) {
        try { [void]$udp.Send($payload,$payload.Length,$target,8766) } catch {}
    }
    $clock = [Diagnostics.Stopwatch]::StartNew()
    while ($clock.ElapsedMilliseconds -lt 3500) {
        $remote = New-Object System.Net.IPEndPoint ([System.Net.IPAddress]::Any), 0
        try {
            $response = [Text.Encoding]::ASCII.GetString($udp.Receive([ref]$remote))
            if ($response -match '^HACHIHI_CAST_V1 ([0-9.]+):8765$' -and $Matches[1] -eq $remote.Address.ToString()) {
                $ip = $remote.Address.ToString()
                $found[$ip] = "http://${ip}:8765"
            }
        } catch [System.Net.Sockets.SocketException] {}
    }
} finally { $udp.Close() }
$urls = @($found.Values | Sort-Object)
if ($urls.Count -eq 0) {
    Write-Host 'No phone found. Start sharing on Android; confirm both devices use the same LAN.'
    Write-Host 'You can still open the URL shown on the phone in Chrome or Edge.'
    [void](Read-Host 'Press Enter to close')
    exit 1
}
if ($urls.Count -eq 1) {
    Write-Host "Opening $($urls[0])"
    Start-Process $urls[0]
    exit 0
}
for ($i=0; $i -lt $urls.Count; $i++) { Write-Host ("{0}. {1}" -f ($i+1),$urls[$i]) }
$choice = 0
if ([int]::TryParse((Read-Host 'Choose phone'),[ref]$choice) -and $choice -ge 1 -and $choice -le $urls.Count) {
    Start-Process $urls[$choice-1]
}
