param(
    [string]$CertificateDirectory = (Join-Path $PSScriptRoot '..\.local-certs'),
    [switch]$IsolatedOutput
)

$ErrorActionPreference = 'Stop'
$certificatePath = Join-Path $CertificateDirectory 'cloro-pwa-server-30d.pfx'
if (-not (Test-Path -LiteralPath $certificatePath)) {
    throw 'Falta el PFX local. Ejecuta primero New-LocalHttpsCertificate.ps1.'
}

function Get-ActiveLanIPv4 {
    $addresses = foreach ($interface in [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces()) {
        if ($interface.OperationalStatus -ne [System.Net.NetworkInformation.OperationalStatus]::Up -or
            $interface.NetworkInterfaceType -in @(
                [System.Net.NetworkInformation.NetworkInterfaceType]::Loopback,
                [System.Net.NetworkInformation.NetworkInterfaceType]::Tunnel
            ) -or $interface.Name -match 'VPN|Radmin|vEthernet|Virtual|Loopback') { continue }
        $priority = if ($interface.Name -match 'Wi-Fi|Wireless|WLAN') { 0 } elseif ($interface.Name -match 'Ethernet') { 1 } else { 2 }
        foreach ($unicast in $interface.GetIPProperties().UnicastAddresses) {
            $address = $unicast.Address
            if ($address.AddressFamily -eq [System.Net.Sockets.AddressFamily]::InterNetwork -and
                -not [System.Net.IPAddress]::IsLoopback($address) -and -not $address.ToString().StartsWith('169.254.')) {
                [pscustomobject]@{ IPAddress = $address.ToString(); InterfaceAlias = $interface.Name; Priority = $priority }
            }
        }
    }
    $addresses | Sort-Object Priority, InterfaceAlias | Select-Object -First 1
}
$lanAddress = (Get-ActiveLanIPv4).IPAddress
if (-not $lanAddress) { throw 'No se encontró una IPv4 LAN activa.' }

$protectedPasswordPath = Join-Path $CertificateDirectory 'pfx-password-30d.dpapi'
if (-not (Test-Path -LiteralPath $protectedPasswordPath)) { throw 'Falta la contraseña PFX protegida localmente.' }
$protectedPassphrase = (Get-Content -LiteralPath $protectedPasswordPath -Raw).Trim()
$securePassphrase = ConvertTo-SecureString -String $protectedPassphrase
$env:DEV_HTTPS_PFX_PATH = (Resolve-Path $certificatePath).Path
$env:DEV_HTTPS_PASSPHRASE = [System.Net.NetworkCredential]::new('', $securePassphrase).Password
$env:VITE_API_BASE_URL = "https://${lanAddress}:8443"
$env:PWA_LAN_HOST = $lanAddress

Write-Output "PWA local en https://${lanAddress}:4173. No se publica fuera de la red local."
Set-Location -LiteralPath (Join-Path $PSScriptRoot '..')
$buildArguments = @('--', '--mode', 'preview-lan')
$previewArguments = @()
if ($IsolatedOutput) {
    $outputDirectory = Join-Path (Resolve-Path -LiteralPath $CertificateDirectory).Path 'pwa-dist'
    $buildArguments += @('--outDir', $outputDirectory, '--no-emptyOutDir')
    $previewArguments = @('--', '--outDir', $outputDirectory, '--bypass-lock')
}
npm.cmd run build @buildArguments
if ($LASTEXITCODE -ne 0) { throw 'La compilación PWA falló.' }
npm.cmd run preview @previewArguments
