param([Parameter(Mandatory = $true)][string]$CertificatePath)

$ErrorActionPreference = 'Stop'
$certificate = (Resolve-Path -LiteralPath $CertificatePath).Path
$root = [Security.Cryptography.X509Certificates.X509Certificate2]::new($certificate)
$basic = $root.Extensions | Where-Object { $_ -is [Security.Cryptography.X509Certificates.X509BasicConstraintsExtension] } | Select-Object -First 1
if (!$basic.CertificateAuthority -or $root.Subject -ne $root.Issuer) {
    throw 'El perfil requiere la CA raíz del entorno Wi-Fi.'
}
$bytes = $root.Export([Security.Cryptography.X509Certificates.X509ContentType]::Cert)
$sha = [Security.Cryptography.SHA256]::Create()
try { $fingerprint = [BitConverter]::ToString($sha.ComputeHash($bytes)).Replace('-','') } finally { $sha.Dispose() }
$short = $fingerprint.Substring(0,8)
$identifier = "cl.medicioncloro.wifi.$($short.ToLowerInvariant())"
$profileName = "Cloro Wi-Fi de Omar - $short"

function Get-ProfileUuid([string]$Label) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try {
        $digest = $sha.ComputeHash([Text.Encoding]::UTF8.GetBytes("$Label/$fingerprint"))
        return [Guid]::new([byte[]]($digest[0..15])).ToString().ToUpperInvariant()
    } finally { $sha.Dispose() }
}

$profileUuid = Get-ProfileUuid 'profile'
$certUuid = Get-ProfileUuid 'certificate'
$contents = [Convert]::ToBase64String($bytes)
$target = Join-Path (Split-Path -Parent $certificate) 'cloro-wifi.mobileconfig'
@"
<?xml version="1.0" encoding="UTF-8"?>
<plist version="1.0">
<dict>
  <key>PayloadType</key><string>Configuration</string>
  <key>PayloadVersion</key><integer>1</integer>
  <key>PayloadIdentifier</key><string>$identifier</string>
  <key>PayloadUUID</key><string>$profileUuid</string>
  <key>PayloadDisplayName</key><string>$profileName</string>
  <key>PayloadDescription</key><string>CA local. SHA-256 $fingerprint</string>
  <key>PayloadRemovalDisallowed</key><false/>
  <key>PayloadContent</key>
  <array><dict>
    <key>PayloadType</key><string>com.apple.security.root</string>
    <key>PayloadVersion</key><integer>1</integer>
    <key>PayloadIdentifier</key><string>$identifier.root</string>
    <key>PayloadUUID</key><string>$certUuid</string>
    <key>PayloadDisplayName</key><string>CA Cloro Wi-Fi - $short</string>
    <key>PayloadCertificateFileName</key><string>cloro-wifi-$short.cer</string>
    <key>PayloadContent</key><data>$contents</data>
  </dict></array>
</dict>
</plist>
"@ | Set-Content -LiteralPath $target -Encoding ascii
