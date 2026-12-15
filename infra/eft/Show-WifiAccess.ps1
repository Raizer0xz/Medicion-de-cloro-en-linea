param([switch]$Administrador)

$ErrorActionPreference = 'Stop'
$path = Join-Path $PSScriptRoot 'runtime/wifi-test-credentials.json'
if (!(Test-Path -LiteralPath $path)) { throw 'Inicia Cloro por Wi-Fi antes de consultar la cuenta ficticia.' }
$access = Get-Content -Raw -LiteralPath $path | ConvertFrom-Json
$role = if ($Administrador) { 'administrador de plataforma' } else { 'operario' }
$user = if ($Administrador) { 'admin' } else { 'operario' }
$encrypted = if ($Administrador) { $access.admin } else { $access.operator }
$secret = ConvertTo-SecureString $encrypted
$password = [Net.NetworkCredential]::new('', $secret).Password
Write-Output "Cuenta ficticia de $role para la prueba local"
Write-Output "$user.wifi@example.invalid"
Write-Output $password
