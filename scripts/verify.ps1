$ErrorActionPreference = 'Stop'

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path

Write-Host '==> Backend tests'
Push-Location (Join-Path $repoRoot 'backend')
try {
    & .\mvnw.cmd -B test
    if ($LASTEXITCODE -ne 0) {
        throw "Backend tests failed with exit code $LASTEXITCODE"
    }
}
finally {
    Pop-Location
}

Write-Host '==> Frontend clean install, tests and production build'
Push-Location (Join-Path $repoRoot 'admin-web')
try {
    & npm.cmd ci
    if ($LASTEXITCODE -ne 0) {
        throw "npm ci failed with exit code $LASTEXITCODE"
    }

    & npm.cmd test -- --run
    if ($LASTEXITCODE -ne 0) {
        throw "Frontend tests failed with exit code $LASTEXITCODE"
    }

    & npm.cmd run build
    if ($LASTEXITCODE -ne 0) {
        throw "Frontend build failed with exit code $LASTEXITCODE"
    }
}
finally {
    Pop-Location
}

Write-Host '==> Source/API smoke contracts'
& (Join-Path $PSScriptRoot 'smoke-test.ps1') -ContractOnly
if ($LASTEXITCODE -ne 0) {
    throw "Smoke contracts failed with exit code $LASTEXITCODE"
}

Write-Host '==> Git whitespace validation'
& git -C $repoRoot diff --check
if ($LASTEXITCODE -ne 0) {
    throw "git diff --check failed with exit code $LASTEXITCODE"
}

Write-Host '==> Verification passed'
