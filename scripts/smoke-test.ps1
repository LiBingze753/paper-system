param(
    [string]$BaseUrl = 'http://127.0.0.1:8080/api/v1',
    [string]$Username = $env:SMOKE_USERNAME,
    [string]$Password = $env:SMOKE_PASSWORD,
    [long]$PaperId = 0,
    [switch]$ExerciseWrites,
    [switch]$ContractOnly
)

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path

function Assert-SourceContract([string]$Path, [string[]]$Patterns) {
    $absolute = Join-Path $repoRoot $Path
    if (-not (Test-Path -LiteralPath $absolute)) { throw "Missing contract file: $Path" }
    $content = Get-Content -LiteralPath $absolute -Raw -Encoding UTF8
    foreach ($pattern in $Patterns) {
        if ($content -notmatch $pattern) { throw "Missing contract '$pattern' in $Path" }
    }
}

Assert-SourceContract 'backend/src/main/java/com/papergen/controller/PreviewController.java' @('preview')
Assert-SourceContract 'backend/src/main/java/com/papergen/controller/PdfExportController.java' @('/pdf', 'APPLICATION_PDF')
Assert-SourceContract 'backend/src/main/java/com/papergen/dto/ChapterUpdateRequest.java' @('contentJson', 'lockVersion')
Assert-SourceContract 'backend/src/main/java/com/papergen/dto/AnnotationCreateRequest.java' @('selectedText', 'rangeStart', 'rangeEnd')
Assert-SourceContract 'backend/src/main/resources/db/migration/V4__rich_document_and_annotations.sql' @('content_json', 'selected_text', 'anchor_json')
Write-Host 'Source/API contracts passed'

if ($ContractOnly) { exit 0 }

try {
    Invoke-RestMethod -Uri "$BaseUrl/auth/me" -Method Get | Out-Null
    throw 'Anonymous auth smoke unexpectedly succeeded'
} catch {
    $status = $_.Exception.Response.StatusCode.value__
    if ($status -ne 401) { throw "Expected anonymous /auth/me to return 401, got $status" }
}

if ([string]::IsNullOrWhiteSpace($Username) -or [string]::IsNullOrWhiteSpace($Password)) {
    throw 'Set SMOKE_USERNAME and SMOKE_PASSWORD (or pass -Username/-Password) for live smoke tests.'
}

$login = Invoke-RestMethod -Uri "$BaseUrl/auth/login" -Method Post -ContentType 'application/json' `
    -Body (@{ username = $Username; password = $Password } | ConvertTo-Json)
$headers = @{ Authorization = "Bearer $($login.data.token)" }
$me = Invoke-RestMethod -Uri "$BaseUrl/auth/me" -Headers $headers
if ($me.code -ne 0) { throw 'Authenticated /auth/me smoke failed' }

if ($PaperId -gt 0) {
    $paper = Invoke-RestMethod -Uri "$BaseUrl/papers/$PaperId" -Headers $headers
    $preview = Invoke-RestMethod -Uri "$BaseUrl/papers/$PaperId/preview" -Headers $headers
    if ($preview.data.xhtml -notmatch '<!DOCTYPE html>') { throw 'Paper preview did not return XHTML' }

    $pdf = [System.IO.Path]::GetTempFileName()
    $docx = [System.IO.Path]::GetTempFileName()
    try {
        Invoke-WebRequest -UseBasicParsing -Uri "$BaseUrl/papers/$PaperId/export/pdf" -Headers $headers -OutFile $pdf | Out-Null
        Invoke-WebRequest -UseBasicParsing -Uri "$BaseUrl/papers/$PaperId/export/docx" -Headers $headers -OutFile $docx | Out-Null
        $pdfMagic = [System.Text.Encoding]::ASCII.GetString([System.IO.File]::ReadAllBytes($pdf), 0, 4)
        $docxMagic = [System.IO.File]::ReadAllBytes($docx)[0..1]
        if ($pdfMagic -ne '%PDF') { throw 'PDF export magic mismatch' }
        if ($docxMagic[0] -ne 0x50 -or $docxMagic[1] -ne 0x4B) { throw 'DOCX export magic mismatch' }

        if ($ExerciseWrites) {
            $chapter = $paper.data.chapters | Where-Object { $_.editable } | Select-Object -First 1
            if (-not $chapter) { throw 'No editable chapter available for structured-save smoke' }
            $body = @{ content = $chapter.content; contentJson = $chapter.contentJson; lockVersion = $chapter.lockVersion } | ConvertTo-Json
            $saved = Invoke-RestMethod -Uri "$BaseUrl/papers/$PaperId/chapters/$($chapter.id)" -Method Put `
                -Headers $headers -ContentType 'application/json' -Body $body
            if ($saved.code -ne 0) { throw 'Structured chapter save smoke failed' }
        }
    } finally {
        Remove-Item -LiteralPath $pdf, $docx -Force -ErrorAction SilentlyContinue
    }
}

Write-Host 'Live smoke tests passed'
