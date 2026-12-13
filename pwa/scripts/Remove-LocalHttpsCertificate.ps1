[CmdletBinding(SupportsShouldProcess = $true, ConfirmImpact = 'High')]
param(
    [switch]$RemoveLegacyArtifacts
)

$ErrorActionPreference = 'Stop'
$certificateDirectory = Join-Path $PSScriptRoot '..\.local-certs'
$manifestPath = Join-Path $certificateDirectory 'certificates-30d.json'

if (-not (Test-Path -LiteralPath $manifestPath)) {
    throw 'No hay manifiesto de certificados de 30 días; no se retiró nada.'
}

$manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
if ($manifest.rootSubject -ne 'CN=Medicion Cloro PWA QA CA' -or
    $manifest.caPrivateKeyExportPolicy -ne 'NonExportable' -or
    $manifest.rootThumbprint -notmatch '^[A-Fa-f0-9]{40}$' -or
    $manifest.serverThumbprint -notmatch '^[A-Fa-f0-9]{40}$' -or
    $manifest.serverSubject -notmatch '^CN=\d{1,3}(\.\d{1,3}){3}$') {
    throw 'El manifiesto no coincide con el formato esperado; no se retiró nada.'
}

$rootThumbprint = $manifest.rootThumbprint.ToUpperInvariant()
$serverThumbprint = $manifest.serverThumbprint.ToUpperInvariant()
$rootInMy = Get-ChildItem Cert:\CurrentUser\My | Where-Object Thumbprint -eq $rootThumbprint
$rootInRoot = Get-ChildItem Cert:\CurrentUser\Root | Where-Object Thumbprint -eq $rootThumbprint
$serverInMy = Get-ChildItem Cert:\CurrentUser\My | Where-Object Thumbprint -eq $serverThumbprint

if ($rootInMy -and $rootInMy.Subject -ne $manifest.rootSubject) {
    throw 'La huella de CA coincide con un certificado de sujeto distinto; no se retiró nada.'
}
if ($rootInRoot -and $rootInRoot.Subject -ne $manifest.rootSubject) {
    throw 'La huella de confianza coincide con un certificado de sujeto distinto; no se retiró nada.'
}
if ($serverInMy -and $serverInMy.Subject -ne $manifest.serverSubject) {
    throw 'La huella del servidor coincide con un certificado de sujeto distinto; no se retiró nada.'
}

$certificateTargets = @(
    @{ Certificate = $rootInMy; StorePath = 'Cert:\CurrentUser\My' },
    @{ Certificate = $serverInMy; StorePath = 'Cert:\CurrentUser\My' },
    @{ Certificate = $rootInRoot; StorePath = 'Cert:\CurrentUser\Root' }
)
foreach ($target in $certificateTargets) {
    $certificate = $target.Certificate
    if ($null -ne $certificate) {
        $certificatePath = Join-Path $target.StorePath $certificate.Thumbprint
        if ($PSCmdlet.ShouldProcess($certificatePath, 'Quitar certificado local de pruebas')) {
            Remove-Item -LiteralPath $certificatePath
        }
    }
}

$managedFiles = @(
    'cloro-pwa-root-30d.cer',
    'cloro-pwa-server-30d.pfx',
    'pfx-password-30d.dpapi',
    'certificates-30d.json'
)
if ($RemoveLegacyArtifacts) {
    $managedFiles += @('cloro-local-server.pfx', 'cloro-local-root.cer', 'pfx-password.dpapi')
}

$resolvedDirectory = [IO.Path]::GetFullPath((Resolve-Path $certificateDirectory).Path)
foreach ($fileName in $managedFiles) {
    $filePath = [IO.Path]::GetFullPath((Join-Path $resolvedDirectory $fileName))
    if (-not $filePath.StartsWith($resolvedDirectory + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
        throw 'Ruta de certificado fuera de .local-certs; no se retiraron más archivos.'
    }
    if ((Test-Path -LiteralPath $filePath -PathType Leaf) -and
        $PSCmdlet.ShouldProcess($filePath, 'Eliminar archivo local de certificado de pruebas')) {
        Remove-Item -LiteralPath $filePath
    }
}

Write-Output 'Finalizó la retirada de certificados locales de prueba seleccionados.'
