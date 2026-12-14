param(
    [string]$BackendPath = (Join-Path $PSScriptRoot '..\..\..\Desktop\Medicion\medicion-cloro-api'),
    [string]$DatabaseContainer = 'cloro-mariadb-eft-qa-20261213',
    [int]$DatabasePort = 3308,
    [string]$CertificateDirectory = (Join-Path $PSScriptRoot '..\.local-certs'),
    [switch]$NoDemoSeed
)

$ErrorActionPreference = 'Stop'
$certificatePath = Join-Path $CertificateDirectory 'cloro-pwa-server-30d.pfx'
if (-not (Test-Path -LiteralPath $certificatePath)) {
    throw 'Falta el PFX local. Ejecuta primero New-LocalHttpsCertificate.ps1.'
}
if (-not (Test-Path -LiteralPath (Join-Path $BackendPath 'mvnw.cmd'))) {
    throw "No encontré mvnw.cmd en $BackendPath. Pasa la ruta del backend con -BackendPath."
}

$inspectJson = docker inspect $DatabaseContainer
if ($LASTEXITCODE -ne 0) { throw 'No se pudo leer el contenedor MariaDB de pruebas.' }
$container = $inspectJson | ConvertFrom-Json
$running = docker inspect --format '{{.State.Running}}' $DatabaseContainer
if ($LASTEXITCODE -ne 0 -or $running -ne 'true') { throw 'El contenedor MariaDB de prueba no está activo.' }
$databasePassword = ($container.Config.Env | Where-Object { $_ -like 'MARIADB_ROOT_PASSWORD=*' }).Substring(22)
if (-not $databasePassword) { throw 'El contenedor no tiene la contraseña aleatoria esperada.' }

$protectedPasswordPath = Join-Path $CertificateDirectory 'pfx-password-30d.dpapi'
if (-not (Test-Path -LiteralPath $protectedPasswordPath)) { throw 'Falta la contraseña PFX protegida localmente.' }
$protectedPassphrase = (Get-Content -LiteralPath $protectedPasswordPath -Raw).Trim()
$securePassphrase = ConvertTo-SecureString -String $protectedPassphrase
$pfxPassphrase = [System.Net.NetworkCredential]::new('', $securePassphrase).Password
$bytes = [byte[]]::new(48)
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $random.GetBytes($bytes) } finally { $random.Dispose() }
$apiSecret = [Convert]::ToBase64String($bytes)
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

$env:DB_URL = "jdbc:mariadb://127.0.0.1:${DatabasePort}/medicion_cloro_qa?serverTimezone=UTC"
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = $databasePassword
$env:JWT_SECRET = $apiSecret
$env:APP_CORS_ALLOWED_ORIGINS = "https://${lanAddress}:4173"
$env:SERVER_ADDRESS = $lanAddress
$env:SERVER_PORT = '8443'
$env:SERVER_SSL_ENABLED = 'true'
$env:SERVER_SSL_KEY_STORE = ([Uri]::new((Resolve-Path $certificatePath).Path)).AbsoluteUri
$env:SERVER_SSL_KEY_STORE_PASSWORD = $pfxPassphrase
$env:SERVER_SSL_KEY_STORE_TYPE = 'PKCS12'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'validate'
$env:SPRING_PROFILES_ACTIVE = if ($NoDemoSeed) { 'default' } else { 'dev' }

Write-Output "API de pruebas en https://${lanAddress}:8443, ligada a medicion_cloro_qa."
Set-Location -LiteralPath $BackendPath
& .\mvnw.cmd spring-boot:run
