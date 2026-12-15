param(
    [string]$BackendJar = (Join-Path $PSScriptRoot '../../../entrega-rama-backend/target/medicion-cloro-api-0.0.1-SNAPSHOT.jar'),
    [ValidateRange(1024, 65535)][int]$HttpsPort = 18443,
    [ValidateRange(1024, 65535)][int]$CertificatePort = 18765,
    [switch]$UseFirewallProxy
)

$ErrorActionPreference = 'Stop'
$isAdministrator = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
if ($UseFirewallProxy -and !$isAdministrator) {
    $elevatedArgs = '-NoProfile -ExecutionPolicy Bypass -File "{0}" -UseFirewallProxy -HttpsPort {1} -CertificatePort {2} -BackendJar "{3}"' -f `
        $PSCommandPath, $HttpsPort, $CertificatePort, $BackendJar
    Start-Process -FilePath 'powershell.exe' -Verb RunAs -ArgumentList $elevatedArgs | Out-Null
    exit 0
}
$infra = $PSScriptRoot
$pwa = (Resolve-Path (Join-Path $infra '../../pwa')).Path
$runtime = (New-Item -ItemType Directory -Force -Path (Join-Path $infra 'runtime')).FullName
$downloads = (New-Item -ItemType Directory -Force -Path (Join-Path $runtime 'public-downloads')).FullName
$envFile = Join-Path $runtime 'wifi.env'
$credentials = Join-Path $runtime 'wifi-test-credentials.json'
$ca = Join-Path $runtime 'wifi-ca.pem'

$wifi = @(
    [Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() |
        Where-Object { $_.NetworkInterfaceType -eq 'Wireless80211' -and $_.OperationalStatus -eq 'Up' } |
        ForEach-Object {
            $adapter = $_
            $_.GetIPProperties().UnicastAddresses |
                Where-Object { $_.Address.AddressFamily -eq 'InterNetwork' -and $_.Address.ToString() -notlike '169.254.*' } |
                ForEach-Object { [pscustomobject]@{ Address = $_.Address.ToString(); PrefixLength = $_.PrefixLength; Adapter = $adapter } }
        }
)
if ($wifi.Count -ne 1) { throw 'Conecta el computador a una sola red Wi-Fi IPv4 para iniciar Cloro.' }
$ip = $wifi[0].Address
$prefixLength = [int]$wifi[0].PrefixLength
if ($HttpsPort -eq $CertificatePort) { throw 'Usa un puerto distinto para la aplicación y el certificado público.' }
$safeComputerName = ([string]$env:COMPUTERNAME).ToLowerInvariant() -replace '[^a-z0-9-]', '-'
$safeComputerName = $safeComputerName.Trim('-')
if (!$safeComputerName) { throw 'Windows no informó un nombre de equipo válido para anunciar la conexión local.' }
$hostName = "cloro-$safeComputerName.local"
$url = "https://$($hostName):$HttpsPort"

function Get-IPv4Network([string]$Address, [int]$Prefix) {
    $ipBytes = [Net.IPAddress]::Parse($Address).GetAddressBytes()
    for ($index = 0; $index -lt 4; $index++) {
        $bits = $Prefix - ($index * 8)
        if ($bits -lt 0) { $bits = 0 }
        if ($bits -gt 8) { $bits = 8 }
        $mask = if ($bits -eq 0) { 0 } else { (0xff -shl (8 - $bits)) -band 0xff }
        $ipBytes[$index] = $ipBytes[$index] -band $mask
    }
    return "$( [Net.IPAddress]::new($ipBytes) )/$Prefix"
}

if ($UseFirewallProxy) {
    if ($HttpsPort -ne 18443 -or $CertificatePort -ne 18765) {
        throw 'El reenvío protegido de Windows usa los puertos 18443 y 18765.'
    }
    $subnet = Get-IPv4Network $ip $prefixLength
    foreach ($rule in @(
        @{ Name = 'Omar Cloro Wi-Fi HTTPS'; Port = $HttpsPort; Protocol = 'TCP' },
        @{ Name = 'Omar Cloro Wi-Fi perfil'; Port = $CertificatePort; Protocol = 'TCP' },
        @{ Name = 'Omar Cloro Wi-Fi mDNS'; Port = 5353; Protocol = 'UDP' }
    )) {
        $existingRule = Get-NetFirewallRule -DisplayName $rule.Name -ErrorAction SilentlyContinue
        if (!$existingRule) {
            New-NetFirewallRule -DisplayName $rule.Name -Direction Inbound -Action Allow -Enabled True `
                -Profile Any -Protocol $rule.Protocol -LocalPort $rule.Port -LocalAddress $ip -RemoteAddress $subnet | Out-Null
        } else {
            $portFilter = $existingRule | Get-NetFirewallPortFilter
            if ($existingRule.Direction -ne 'Inbound' -or $existingRule.Action -ne 'Allow' -or
                $portFilter.Protocol -ne $rule.Protocol -or [string]$portFilter.LocalPort -ne [string]$rule.Port) {
                throw "La regla local '$($rule.Name)' existe con un alcance distinto; no se modificó."
            }
            $existingRule | Set-NetFirewallRule -Enabled True -Profile Any | Out-Null
            $existingRule | Get-NetFirewallAddressFilter | Set-NetFirewallAddressFilter -LocalAddress $ip -RemoteAddress $subnet | Out-Null
        }
    }

    $portProxy = netsh interface portproxy show v4tov4
    $rows = [regex]::Matches(($portProxy -join "`n"), '(?m)^\s*(\d{1,3}(?:\.\d{1,3}){3})\s+(\d{1,5})\s+(\d{1,3}(?:\.\d{1,3}){3})\s+(\d{1,5})\s*$')
    foreach ($port in @(@{ Listen = $HttpsPort; Connect = 28443 }, @{ Listen = $CertificatePort; Connect = 28765 })) {
        $matching = @($rows | Where-Object { [int]$_.Groups[2].Value -eq $port.Listen })
        foreach ($row in $matching) {
            $sameTarget = $row.Groups[3].Value -eq '127.0.0.1' -and [int]$row.Groups[4].Value -eq $port.Connect
            if (!$sameTarget) { throw "El puerto local $($port.Listen) ya pertenece a otro reenvío; no se modificó." }
            if ($row.Groups[1].Value -ne $ip) {
                netsh interface portproxy delete v4tov4 listenaddress=$($row.Groups[1].Value) listenport=$($port.Listen) | Out-Null
                if ($LASTEXITCODE -ne 0) { throw "No se pudo renovar únicamente el reenvío Cloro antiguo del puerto $($port.Listen)." }
            }
        }
        if (!(@($matching | Where-Object { $_.Groups[1].Value -eq $ip }).Count)) {
            netsh interface portproxy add v4tov4 listenaddress=$ip listenport=$($port.Listen) connectaddress=127.0.0.1 connectport=$($port.Connect) | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "No se pudo publicar el puerto local $($port.Listen)." }
        }
    }
}

function New-WifiSecret {
    [byte[]]$bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [BitConverter]::ToString($bytes).Replace('-','').ToLowerInvariant()
}

if (!(Test-Path -LiteralPath $envFile)) {
    @(
        "EFT_DB_PASSWORD=$(New-WifiSecret)"
        "EFT_DB_ROOT_PASSWORD=$(New-WifiSecret)"
        "EFT_JWT_SECRET=$(New-WifiSecret)"
        'EFT_SCHEMA_ACTION=update'
    ) | Set-Content -LiteralPath $envFile -Encoding ascii
}

$testData = @{admin='admin.wifi@example.invalid'; operator='operario.wifi@example.invalid'}
if (!(Test-Path -LiteralPath $credentials)) {
    $access = @{
        admin = (ConvertTo-SecureString (New-WifiSecret) -AsPlainText -Force | ConvertFrom-SecureString)
        operator = (ConvertTo-SecureString (New-WifiSecret) -AsPlainText -Force | ConvertFrom-SecureString)
    }
    $access | ConvertTo-Json | Set-Content -LiteralPath $credentials -Encoding ascii
}
$access = Get-Content -LiteralPath $credentials -Raw | ConvertFrom-Json
$adminPassword = [Net.NetworkCredential]::new('', (ConvertTo-SecureString $access.admin)).Password
$operatorPassword = [Net.NetworkCredential]::new('', (ConvertTo-SecureString $access.operator)).Password

$sourceJar = (Resolve-Path $BackendJar).Path
$runtimeJar = Join-Path $runtime 'cloro.jar'
if (!(Test-Path -LiteralPath $runtimeJar) -or (Get-FileHash $sourceJar).Hash -ne (Get-FileHash $runtimeJar).Hash) {
    Copy-Item -LiteralPath $sourceJar -Destination $runtimeJar
}
$env:EFT_FQDN = $hostName
$env:EFT_HTTPS_PORT = "$HttpsPort"
$env:EFT_CERT_PORT = "$CertificatePort"
if ($UseFirewallProxy -and ($HttpsPort -ne 18443 -or $CertificatePort -ne 18765)) {
    throw 'El reenvío de Windows de esta guía usa los puertos 18443 y 18765.'
}
$env:EFT_PUBLISH_IPV4 = if ($UseFirewallProxy) { '127.0.0.1' } else { $ip }
$env:EFT_PUBLISH_HTTPS_PORT = if ($UseFirewallProxy) { '28443' } else { "$HttpsPort" }
$env:EFT_PUBLISH_CERT_PORT = if ($UseFirewallProxy) { '28765' } else { "$CertificatePort" }
$env:VITE_API_BASE_URL = $url
$env:VITE_ACCESS_URL = "$url/"

# Mantiene el mismo origen HTTPS aunque cambie la IP al pasar entre Wi-Fi y el
# hotspot del iPhone. El QR usa este nombre; mDNS publica su IP actual.
$mdnsScript = Join-Path $infra 'LocalWifiMdns.cjs'
$mdnsPidFile = Join-Path $runtime 'wifi-mdns.pid'
$mdnsOut = Join-Path $runtime 'wifi-mdns.out.log'
$mdnsErr = Join-Path $runtime 'wifi-mdns.err.log'
if (Test-Path -LiteralPath $mdnsPidFile) {
    $oldPid = 0
    [void][int]::TryParse((Get-Content -LiteralPath $mdnsPidFile -Raw).Trim(), [ref]$oldPid)
    if ($oldPid -gt 0) {
        $oldProcess = Get-CimInstance Win32_Process -Filter "ProcessId=$oldPid" -ErrorAction SilentlyContinue
        if ($oldProcess -and $oldProcess.CommandLine -like "*$mdnsScript*") {
            Stop-Process -Id $oldPid -Force -ErrorAction SilentlyContinue
        }
    }
}
$env:EFT_MDNS_HOST = $hostName
$env:EFT_MDNS_IPV4 = $ip
$env:EFT_MDNS_INTERFACE_IPV4 = $ip
$mdns = Start-Process -FilePath 'node.exe' -ArgumentList @('"' + $mdnsScript + '"') -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput $mdnsOut -RedirectStandardError $mdnsErr
Set-Content -LiteralPath $mdnsPidFile -Value $mdns.Id -Encoding ascii
Start-Sleep -Milliseconds 700
if ($mdns.HasExited) {
    Remove-Item -LiteralPath $mdnsPidFile -Force -ErrorAction SilentlyContinue
    $cause = if (Test-Path -LiteralPath $mdnsErr) { (Get-Content -LiteralPath $mdnsErr -Raw).Trim() } else { 'No fue posible iniciar el anuncio mDNS.' }
    throw "No se pudo anunciar $hostName en Wi-Fi: $cause"
}

$pwaOutput = (New-Item -ItemType Directory -Force -Path (Join-Path $runtime 'pwa')).FullName
$stage = Join-Path $runtime ('pwa-stage-' + [guid]::NewGuid().ToString('N').Substring(0,8))
npm.cmd --prefix $pwa run build -- --outDir $stage
if ($LASTEXITCODE -ne 0) { throw 'La PWA no pudo compilarse para la IP actual.' }
Get-ChildItem -LiteralPath $stage | Where-Object Name -ne 'index.html' | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination $pwaOutput -Recurse -Force
}
Copy-Item -LiteralPath (Join-Path $stage 'index.html') -Destination $pwaOutput -Force
$qrPath = Join-Path $pwaOutput 'cloro-wifi-qr.svg'
node (Join-Path $pwa 'scripts/generate-wifi-qr.mjs') $url $qrPath
if ($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath $qrPath)) { throw 'No se pudo generar el QR local.' }

$compose = @('compose','--project-name','cloro-wifi-omar','--env-file',$envFile,
    '-f',(Join-Path $infra 'compose.yaml'),'-f',(Join-Path $infra 'compose.wifi.yaml'))
docker @compose config --quiet
if ($LASTEXITCODE -ne 0) { throw 'No se pudo validar Compose para Wi-Fi.' }

function Invoke-WifiApi {
    param([string]$Path,[string]$Method = 'GET',[hashtable]$Data,[string]$Token,[int[]]$Expected = @(200,201))
    $argsCurl = @('--silent','--show-error','--max-time','12','--noproxy','*','--resolve',"${hostName}:${HttpsPort}:${ip}",'--cacert',$ca,
        '--ssl-revoke-best-effort','--request',$Method,'--write-out','\n%{http_code}')
    if ($Token) { $argsCurl += @('--header',"Authorization: Bearer $Token") }
    if ($Data) {
        $json = ConvertTo-Json -InputObject $Data -Depth 8 -Compress
        $out = @($json | curl.exe @argsCurl --header 'Content-Type: application/json' --data-binary '@-' "$url$Path")
    } else {
        $out = @(curl.exe @argsCurl "$url$Path")
    }
    if ($LASTEXITCODE -ne 0 -or !$out.Count -or [int]$out[-1] -notin $Expected) {
        $code = if ($out.Count) { $out[-1] } else { 'sin respuesta' }
        throw "No pudo completarse $Method $Path ($code)."
    }
    if ($out.Count -gt 1) { return ConvertFrom-Json (($out | Select-Object -SkipLast 1) -join [Environment]::NewLine) }
}

function Wait-WifiApi {
    $deadline = (Get-Date).AddMinutes(6)
    while ((Get-Date) -lt $deadline) {
        try {
            $cert = @(docker @compose exec -T gateway cat /data/caddy/pki/authorities/local/root.crt 2>$null)
            if ($LASTEXITCODE -eq 0 -and $cert -contains '-----BEGIN CERTIFICATE-----') {
                if (!(Test-Path -LiteralPath $ca) -or (Get-Content -LiteralPath $ca -Raw).Trim() -ne ($cert -join [Environment]::NewLine)) {
                    $cert | Set-Content -LiteralPath $ca -Encoding ascii
                }
                $body = ($cert | Where-Object { $_ -notmatch '^-----' }) -join ''
                [IO.File]::WriteAllBytes((Join-Path $downloads 'cloro-wifi-ca.cer'), [Convert]::FromBase64String($body))
                if ((Invoke-WifiApi '/actuator/health').status -eq 'UP') { return }
            }
        } catch {}
        Start-Sleep -Seconds 4
    }
    throw 'La API Wi-Fi no devolvió UP por HTTPS dentro del plazo.'
}

docker @compose up -d
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron iniciar los contenedores Wi-Fi.' }
Wait-WifiApi

$settings = Get-Content -LiteralPath $envFile
if ($settings -contains 'EFT_SCHEMA_ACTION=update') {
    $toolDir = (New-Item -ItemType Directory -Force -Path (Join-Path $runtime 'qa-tools')).FullName
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $crypto = Join-Path $toolDir 'spring-security-crypto.jar'
    if (!(Test-Path -LiteralPath $crypto)) {
        $archive = [IO.Compression.ZipFile]::OpenRead((Join-Path $runtime 'cloro.jar'))
        try {
            $entry = $archive.Entries | Where-Object { $_.FullName -match '^BOOT-INF/lib/spring-security-crypto-[^/]+\.jar$' } | Select-Object -First 1
            if (!$entry) { throw 'El JAR no contiene Spring Security Crypto.' }
            [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $crypto)
        } finally { $archive.Dispose() }
    }
    $program = Join-Path $toolDir 'WifiPasswordHash.java'
    @'
import java.io.BufferedReader;
import java.io.InputStreamReader;
import org.springframework.security.crypto.bcrypt.BCrypt;
class WifiPasswordHash {
    public static void main(String[] args) throws Exception {
        var input = new BufferedReader(new InputStreamReader(System.in)).readLine();
        System.out.print(BCrypt.hashpw(input, BCrypt.gensalt()));
    }
}
'@ | Set-Content -LiteralPath $program -Encoding ascii
    $java = if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin/java.exe'))) { Join-Path $env:JAVA_HOME 'bin/java.exe' }
        elseif (Test-Path 'C:/Program Files/Java/jdk-21/bin/java.exe') { 'C:/Program Files/Java/jdk-21/bin/java.exe' }
        else { 'java.exe' }
    $hash = $adminPassword | & $java --class-path $crypto $program
    if ($LASTEXITCODE -ne 0 -or $hash -notmatch '^\$2[aby]?\$\d{2}\$[./A-Za-z0-9]{53}$') { throw 'No se pudo preparar la cuenta ficticia.' }
    $email = $testData.admin
    "INSERT INTO usuarios(nombre,correo,direccion,clave_hash,version_credenciales,rol) SELECT 'Admin WiFi QA','$email','Direccion ficticia','$hash',0,'ADMINISTRADOR_PLATAFORMA' WHERE NOT EXISTS (SELECT 1 FROM usuarios WHERE correo='$email');" |
        docker @compose exec -T db sh -c 'MYSQL_PWD=$MYSQL_PASSWORD exec mysql --user=cloro cloro_eft'
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo iniciar la cuenta de Wi-Fi.' }

    $token = (Invoke-WifiApi '/api/v1/auth/login' POST @{correo=$testData.admin;clave=$adminPassword}).token
    $companyName = 'Empresa Wi-Fi ficticia'
    $farmName = 'Granja Wi-Fi ficticia'
    $company = Invoke-WifiApi '/api/v1/empresas' GET $null $token | Where-Object nombre -eq $companyName | Select-Object -First 1
    if (!$company) { $company = Invoke-WifiApi '/api/v1/empresas' POST @{nombre=$companyName} $token }
    $farm = Invoke-WifiApi '/api/v1/granjas' GET $null $token | Where-Object nombre -eq $farmName | Select-Object -First 1
    if (!$farm) { $farm = Invoke-WifiApi '/api/v1/granjas' POST @{nombre=$farmName;empresaId=$company.id} $token }
    $point = Invoke-WifiApi '/api/v1/puntos' GET $null $token | Where-Object codigo -eq 'WIFI-01' | Select-Object -First 1
    if (!$point) {
        Invoke-WifiApi '/api/v1/puntos' POST @{
            granjaId=$farm.id; nombre='Punto Wi-Fi'; ubicacion='Ficticia'; densidad='Media'; codigo='WIFI-01'
            galpon='Galpon QA'; tipo='Manual'; criticoBajo=1; normalBajo=2; normalAlto=4; criticoAlto=5
        } $token | Out-Null
    }
    $existing = Invoke-WifiApi '/api/v1/auth/login' POST @{correo=$testData.operator;clave=$operatorPassword} $null @(200,401)
    if (!$existing.token) {
        Invoke-WifiApi '/api/v1/auth/registro' POST @{
            nombre='Operario Wi-Fi QA'; correo=$testData.operator; direccion='Direccion ficticia'
            clave=$operatorPassword; rol='OPERARIO'; granjasIds=@($farm.id)
        } $token | Out-Null
    }
    $settings -replace '^EFT_SCHEMA_ACTION=update$', 'EFT_SCHEMA_ACTION=validate' |
        Set-Content -LiteralPath $envFile -Encoding ascii
    docker @compose up -d api
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo reiniciar la API con el esquema validado.' }
    Wait-WifiApi
}

$login = Invoke-WifiApi '/api/v1/auth/login' POST @{correo=$testData.operator;clave=$operatorPassword}
if (!$login.token) { throw 'La prueba de acceso de operario no obtuvo token.' }
& (Join-Path $infra 'New-WifiAppleProfile.ps1') -CertificatePath (Join-Path $downloads 'cloro-wifi-ca.cer')
Write-Output "Aplicacion Wi-Fi (direccion estable): $url/"
Write-Output "IP Wi-Fi actual: $ip (mDNS $hostName -> $ip)"
Write-Output "Certificado raiz publico: http://$($ip):$CertificatePort/cloro-wifi-ca.cer"
Write-Output "Perfil para iPhone y iPad: http://$($ip):$CertificatePort/cloro-wifi.mobileconfig"
Write-Output 'MySQL privado, API lista y acceso de operario verificado.'
