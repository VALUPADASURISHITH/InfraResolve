$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$frontendDir = Join-Path $repoRoot 'frontend'
$backendDir = Join-Path $repoRoot 'backend'
$staticTargetDir = Join-Path $backendDir 'target\classes\static'

Write-Output "=== 1. Building React production bundle ==="
Push-Location $frontendDir
if (-not (Test-Path 'node_modules')) {
    npm ci
    if ($LASTEXITCODE -ne 0) { Pop-Location; exit $LASTEXITCODE }
}
npm run build
if ($LASTEXITCODE -ne 0) { Pop-Location; exit $LASTEXITCODE }
Pop-Location

Write-Output "=== 2. Running backend clean test suite against infraresolve_test ==="
Push-Location $backendDir
.\mvnw.cmd clean test
if ($LASTEXITCODE -ne 0) { Pop-Location; exit $LASTEXITCODE }

Write-Output "=== 3. Copying frontend/dist into backend/target/classes/static ==="
if (Test-Path $staticTargetDir) {
    Remove-Item -Path $staticTargetDir -Recurse -Force
}
New-Item -ItemType Directory -Path $staticTargetDir -Force | Out-Null
Copy-Item -Path (Join-Path $frontendDir 'dist\*') -Destination $staticTargetDir -Recurse -Force

Write-Output "=== 4. Packaging executable Spring Boot JAR ==="
.\mvnw.cmd package -DskipTests
$pkgExit = $LASTEXITCODE
Pop-Location
exit $pkgExit
