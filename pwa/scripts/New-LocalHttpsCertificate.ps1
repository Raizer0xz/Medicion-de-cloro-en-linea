param(
    [string]$CertificateDirectory = (Join-Path $PSScriptRoot '..\.local-certs'),
    [switch]$ReuseAuthority
)

$ErrorActionPreference = 'Stop'

New-Item -ItemType Directory -Force -Path $certificateDirectory | Out-Null
$rootPath = Join-Path $certificateDirectory 'cloro-pwa-root-30d.cer'
$pfxPath = Join-Path $certificateDirectory 'cloro-pwa-server-30d.pfx'
$passwordPath = Join-Path $certificateDirectory 'pfx-password-30d.dpapi'
$manifestPath = Join-Path $certificateDirectory 'certificates-30d.json'
foreach ($managedFile in @($rootPath, $pfxPath, $passwordPath, $manifestPath)) {
    if (Test-Path -LiteralPath $managedFile) {
        throw 'Ya existen artefactos HTTPS locales de 30 días; revísalos o retíralos antes de regenerar.'
    }
}
if (-not $ReuseAuthority -and (Get-ChildItem Cert:\CurrentUser\My | Where-Object { $_.Subject -eq 'CN=Medicion Cloro PWA QA CA' })) {
    throw 'Ya existe una CA PWA de QA en el almacén My; no se creará otra automáticamente.'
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

$activeAddressEntry = Get-ActiveLanIPv4
$activeAddress = $activeAddressEntry.IPAddress
if (-not $activeAddress) {
    throw 'No encontré una dirección IPv4 activa. Conecta el PC a la misma red Wi-Fi del iPhone y vuelve a intentarlo.'
}

$expires = (Get-Date).AddDays(30)
if ($ReuseAuthority) {
    $originalManifest = Join-Path $PSScriptRoot '..\.local-certs\certificates-30d.json'
    $original = Get-Content -LiteralPath $originalManifest -Raw | ConvertFrom-Json
    if ($original.rootThumbprint -notmatch '^[a-fA-F0-9]{40}$') {
        throw 'La huella de la CA original no es válida.'
    }
    $root = Get-Item -LiteralPath "Cert:\CurrentUser\My\$($original.rootThumbprint)"
    if (-not $root.HasPrivateKey -or $root.NotAfter -le (Get-Date) -or
        -not (Test-Path -LiteralPath "Cert:\CurrentUser\Root\$($root.Thumbprint)")) {
        throw 'La CA original debe estar vigente, ser de este usuario y conservar su confianza local.'
    }
    if ($root.NotAfter -lt $expires) {
        $expires = $root.NotAfter
    }
} else {
    $root = New-SelfSignedCertificate `
        -Subject 'CN=Medicion Cloro PWA QA CA' `
        -Type Custom `
        -KeyAlgorithm RSA `
        -KeyLength 3072 `
        -HashAlgorithm SHA256 `
        -KeyUsage CertSign, CRLSign, DigitalSignature `
        -KeyExportPolicy NonExportable `
        -NotAfter $expires `
        -TextExtension @('2.5.29.19={critical}{text}ca=1') `
        -CertStoreLocation 'Cert:\CurrentUser\My'
}

$server = New-SelfSignedCertificate `
    -Subject "CN=$activeAddress" `
    -Signer $root `
    -Type Custom `
    -KeyAlgorithm RSA `
    -KeyLength 2048 `
    -HashAlgorithm SHA256 `
    -KeyUsage DigitalSignature, KeyEncipherment `
    -TextExtension @("2.5.29.17={text}IPAddress=$activeAddress", '2.5.29.37={text}1.3.6.1.5.5.7.3.1') `
    -KeyExportPolicy Exportable `
    -NotAfter $expires `
    -CertStoreLocation 'Cert:\CurrentUser\My'

$passwordBytes = [byte[]]::new(32)
$passwordGenerator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $passwordGenerator.GetBytes($passwordBytes) } finally { $passwordGenerator.Dispose() }
$passwordText = [Convert]::ToBase64String($passwordBytes)
$password = ConvertTo-SecureString -String $passwordText -AsPlainText -Force
$protectedPassword = ConvertFrom-SecureString -SecureString $password
$protectedPassword | Set-Content -LiteralPath $passwordPath -Encoding ASCII
Export-PfxCertificate -Cert $server -FilePath $pfxPath -Password $password | Out-Null
Export-Certificate -Cert $root -FilePath $rootPath | Out-Null
if (-not $ReuseAuthority) {
    & certutil.exe -user -addstore -f Root $rootPath | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw 'No se pudo instalar el certificado público de la CA en CurrentUser\Root.'
    }
}
$installedRoot = Get-ChildItem Cert:\CurrentUser\Root | Where-Object Thumbprint -eq $root.Thumbprint
if (-not $installedRoot) {
    throw 'La CA pública no aparece en CurrentUser\Root después de la instalación.'
}
$manifest = [ordered]@{
    rootThumbprint = $root.Thumbprint
    serverThumbprint = $server.Thumbprint
    rootSubject = $root.Subject
    serverSubject = $server.Subject
    notAfterUtc = $expires.ToUniversalTime().ToString('o')
    caPrivateKeyExportPolicy = 'NonExportable'
    rootFile = [IO.Path]::GetFileName($rootPath)
    serverPfxFile = [IO.Path]::GetFileName($pfxPath)
    pfxPasswordFile = [IO.Path]::GetFileName($passwordPath)
}
$manifest | ConvertTo-Json | Set-Content -LiteralPath $manifestPath -Encoding UTF8

Write-Output "LAN IPv4: $activeAddress"
Write-Output "Network adapter: $($activeAddressEntry.InterfaceAlias)"
Write-Output "PFX local privado: $pfxPath"
Write-Output "Certificado raíz público para instalar manualmente en iPhone: $rootPath"
Write-Output "Raíz SHA-256: $((Get-FileHash -LiteralPath $rootPath -Algorithm SHA256).Hash)"
Write-Output "Vigencia del certificado servidor: $($expires.ToString('yyyy-MM-dd')); clave privada de CA no exportable."
Write-Output 'La contraseña aleatoria del PFX queda protegida por DPAPI para este usuario de Windows.'
Write-Output 'No copies la carpeta .local-certs al repositorio ni a los ZIP.'
