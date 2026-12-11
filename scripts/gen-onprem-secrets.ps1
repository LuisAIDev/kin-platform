# ============================================================
# gen-onprem-secrets.ps1 — Genera .env.onprem para una instalacion
# on-premise de KIN a partir de .env.onprem.example.
#
# Uso:
#   powershell -ExecutionPolicy Bypass -File scripts/gen-onprem-secrets.ps1
#   powershell -ExecutionPolicy Bypass -File scripts/gen-onprem-secrets.ps1 `
#       -PublicHost kin.hospital.local -AdminEmail admin@hospital.local -Force
#
# Genera:
#   - POSTGRES_PASSWORD                      (40 chars alfanumericos)
#   - JWT_SECRET                             (Base64 de 64 bytes)
#   - KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET  (Base64 de 48 bytes)
#   - KIN_ADMIN_INITIAL_PASSWORD             (20+ chars fuertes)
#
# Nunca imprime los secretos en pantalla: quedan en .env.onprem.
# ============================================================
[CmdletBinding()]
param(
    [string]$PublicHost = "kin.hospital.local",
    [string]$AdminEmail = "admin@hospital.local",
    [switch]$Force
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$template = Join-Path $root ".env.onprem.example"
$output = Join-Path $root ".env.onprem"

if (-not (Test-Path -LiteralPath $template)) {
    throw "No se encontro la plantilla: $template"
}
if ((Test-Path -LiteralPath $output) -and -not $Force) {
    throw "$output ya existe. Usa -Force para sobrescribirlo."
}

function New-RandomBytes([int]$count) {
    $buffer = New-Object byte[] $count
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $rng.GetBytes($buffer)
    }
    finally {
        $rng.Dispose()
    }
    return ,$buffer
}

function New-AlphanumericSecret([int]$length) {
    $chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    $builder = New-Object System.Text.StringBuilder
    $raw = New-RandomBytes ($length * 2)
    foreach ($b in $raw) {
        if ($builder.Length -ge $length) { break }
        [void]$builder.Append($chars[$b % $chars.Length])
    }
    return $builder.ToString()
}

function New-Base64Secret([int]$bytes) {
    return [Convert]::ToBase64String((New-RandomBytes $bytes))
}

$postgresPassword = New-AlphanumericSecret 40
$jwtSecret = New-Base64Secret 64
$cryptoSecret = New-Base64Secret 48
$adminPassword = "Kin-" + (New-AlphanumericSecret 20) + "!Aa1"

$content = Get-Content -LiteralPath $template -Raw
$content = $content.Replace("__POSTGRES_PASSWORD__", $postgresPassword)
$content = $content.Replace("__JWT_SECRET__", $jwtSecret)
$content = $content.Replace("__TELEMEDICINE_CRYPTO_SECRET__", $cryptoSecret)
$content = $content.Replace("__ADMIN_INITIAL_PASSWORD__", $adminPassword)

$content = [regex]::Replace($content, '(?m)^KIN_PUBLIC_HOST=.*$', "KIN_PUBLIC_HOST=$PublicHost")
$content = [regex]::Replace($content, '(?m)^KIN_PUBLIC_URL=.*$', "KIN_PUBLIC_URL=https://$PublicHost")
$content = [regex]::Replace($content, '(?m)^KIN_ADMIN_EMAIL=.*$', "KIN_ADMIN_EMAIL=$AdminEmail")
$content = [regex]::Replace($content, '(?m)^KIN_TLS_EMAIL=.*$', "KIN_TLS_EMAIL=$AdminEmail")

$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($output, $content, $utf8NoBom)

# Restringir permisos al usuario actual (best-effort; no aborta si falla).
try {
    $acl = Get-Acl -LiteralPath $output
    $acl.SetAccessRuleProtection($true, $false)
    $me = [System.Security.Principal.WindowsIdentity]::GetCurrent().Name
    $rule = New-Object System.Security.AccessControl.FileSystemAccessRule(
        $me, "Read,Write", "Allow")
    $acl.SetAccessRule($rule)
    Set-Acl -LiteralPath $output -AclObject $acl
}
catch {
    Write-Warning "No se pudieron restringir los permisos de $output. Ajustalos manualmente."
}

if ($content -match '__[A-Z0-9_]+__') {
    Write-Warning "Quedaron placeholders sin resolver en $output. Revisalo antes de arrancar."
}

$licensePath = Join-Path $root "config\license.key"
if (-not (Test-Path -LiteralPath $licensePath)) {
    Write-Warning "No existe $licensePath. Copia la licencia del hospital antes de arrancar."
}

Write-Host ""
Write-Host "OK: $output generado." -ForegroundColor Green
Write-Host "Revisa antes de arrancar:" -ForegroundColor Yellow
Write-Host "  - KIN_PUBLIC_HOST / KIN_PUBLIC_URL / KIN_TLS_EMAIL"
Write-Host "  - KIN_ADMIN_EMAIL y KIN_ADMIN_INITIAL_PASSWORD (contrasena temporal)"
Write-Host "  - APP_MAIL_* si el hospital usa correo saliente"
Write-Host ""
Write-Host "Arranque:"
Write-Host "  docker compose --env-file .env.onprem -f docker-compose.onpremise.yml up -d --build"
