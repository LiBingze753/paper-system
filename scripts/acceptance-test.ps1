param(
    [string]$BaseUrl = 'http://127.0.0.1:8080/api/v1',
    [string]$AdminUsername = $env:ACCEPTANCE_ADMIN_USERNAME,
    [string]$AdminPassword = $env:ACCEPTANCE_ADMIN_PASSWORD,
    [string]$StudentUsername = $env:ACCEPTANCE_STUDENT_USERNAME,
    [string]$StudentPassword = $env:ACCEPTANCE_STUDENT_PASSWORD,
    [string]$TeacherUsername = $env:ACCEPTANCE_TEACHER_USERNAME,
    [string]$TeacherPassword = $env:ACCEPTANCE_TEACHER_PASSWORD,
    [switch]$ExerciseWrites
)

$ErrorActionPreference = 'Stop'

function Assert-True([bool]$Condition, [string]$Message) {
    if (-not $Condition) {
        throw $Message
    }
}

function ConvertTo-RequestJson($Value) {
    return $Value | ConvertTo-Json -Depth 30 -Compress
}

function Invoke-Api(
    [string]$Method,
    [string]$Path,
    [hashtable]$Headers,
    $Body = $null
) {
    $arguments = @{
        Uri = "$BaseUrl$Path"
        Method = $Method
        Headers = $Headers
        TimeoutSec = 20
    }
    if ($null -ne $Body) {
        $arguments.ContentType = 'application/json'
        $arguments.Body = ConvertTo-RequestJson $Body
    }
    $response = Invoke-RestMethod @arguments
    if ($response.code -ne 0) {
        throw "$Method $Path returned application code $($response.code)"
    }
    return $response
}

function New-LoginHeaders([string]$Username, [string]$Password) {
    $response = Invoke-RestMethod -Uri "$BaseUrl/auth/login" -Method Post `
        -ContentType 'application/json' `
        -Body (ConvertTo-RequestJson @{ username = $Username; password = $Password })
    if ($response.code -ne 0 -or [string]::IsNullOrWhiteSpace($response.data.token)) {
        throw "Login failed for $Username"
    }
    return @{ Authorization = "Bearer $($response.data.token)" }
}

function Assert-Forbidden([scriptblock]$Request, [string]$Message) {
    try {
        & $Request | Out-Null
    }
    catch {
        $statusCode = [int]$_.Exception.Response.StatusCode
        if ($statusCode -eq 403) {
            return
        }
        throw "$Message Expected HTTP 403, got $statusCode."
    }
    throw "$Message Request unexpectedly succeeded."
}

if (-not $ExerciseWrites) {
    throw 'Acceptance testing creates users, a paper, snapshots and reviews. Pass -ExerciseWrites to confirm.'
}

$requiredCredentials = @(
    $AdminUsername, $AdminPassword,
    $StudentUsername, $StudentPassword,
    $TeacherUsername, $TeacherPassword
)
if ($requiredCredentials | Where-Object { [string]::IsNullOrWhiteSpace($_) }) {
    throw 'Set all ACCEPTANCE_* username and password environment variables or pass explicit parameters.'
}

$adminHeaders = New-LoginHeaders $AdminUsername $AdminPassword
$studentHeaders = New-LoginHeaders $StudentUsername $StudentPassword
$teacherHeaders = New-LoginHeaders $TeacherUsername $TeacherPassword
Write-Host 'STEP 1: admin, student and teacher logins passed'

$students = (Invoke-Api 'Get' '/users?role=student' $adminHeaders).data
$demoStudent = $students | Where-Object { $_.username -eq $StudentUsername } | Select-Object -First 1
Assert-True ($null -ne $demoStudent) 'Configured student is missing from the admin user list.'
$collegeId = [long]$demoStudent.collegeId
$suffix = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$temporaryPassword = "Accept-$suffix"
$otherStudentName = "accept_student_$suffix"
$otherTeacherName = "accept_teacher_$suffix"

$otherStudent = (Invoke-Api 'Post' '/users' $adminHeaders @{
    username = $otherStudentName
    password = $temporaryPassword
    name = 'Acceptance Student B'
    role = 'student'
    collegeId = $collegeId
    status = 'enabled'
}).data
$otherTeacher = (Invoke-Api 'Post' '/users' $adminHeaders @{
    username = $otherTeacherName
    password = $temporaryPassword
    name = 'Acceptance Teacher B'
    role = 'teacher'
    collegeId = $collegeId
    status = 'enabled'
}).data
$otherStudentHeaders = New-LoginHeaders $otherStudentName $temporaryPassword
$otherTeacherHeaders = New-LoginHeaders $otherTeacherName $temporaryPassword
Write-Host 'STEP 2: isolation accounts were created and authenticated'

$templates = (Invoke-Api 'Get' '/templates' $studentHeaders).data
$courseTemplate = $templates |
    Where-Object {
        $_.paperType -eq 'course' -and
        $_.status -eq 'enabled' -and
        $_.currentVersion -eq 'swufe-course-2026.1'
    } |
    Select-Object -First 1
Assert-True ($null -ne $courseTemplate) 'No enabled formal SWUFE course template is visible to the student.'

$teachers = (Invoke-Api 'Get' '/papers/teachers' $studentHeaders).data
$configuredTeacher = (Invoke-Api 'Get' '/users?role=teacher' $adminHeaders).data |
    Where-Object { $_.username -eq $TeacherUsername } |
    Select-Object -First 1
Assert-True ($null -ne $configuredTeacher) 'Configured teacher is missing from the admin user list.'
$assignedTeacher = $teachers |
    Where-Object { [long]$_.id -eq [long]$configuredTeacher.id } |
    Select-Object -First 1
Assert-True ($null -ne $assignedTeacher) 'No assignable teacher is visible to the student.'

$paper = (Invoke-Api 'Post' '/papers' $studentHeaders @{
    title = "Formal course acceptance paper $suffix"
    templateId = [long]$courseTemplate.id
    teacherId = [long]$assignedTeacher.id
    studentNumber = "ACCEPT-$suffix"
    gradeName = 'Grade 2024'
    majorName = 'Computer Science and Technology'
    courseName = 'Machine Learning and Data Analysis'
    academicYear = '2025-2026'
    semester = 'Semester 2'
}).data
$paperId = [long]$paper.id
Assert-True ($paper.status -in @('draft', 'editing')) 'The new paper did not start in an editable status.'
Write-Host "STEP 3: course paper $paperId was created from an enabled template"

$detail = (Invoke-Api 'Get' "/papers/$paperId" $studentHeaders).data
$requiredSectionContent = [ordered]@{
    summary_methods = 'Support vector machine and random forest'
    summary_best_performance = 'Test accuracy 98.7 percent'
    summary_word_count = '8240 words'
    summary_code_lines = '486 lines'
    report_body = 'Acceptance body version one'
}
$requiredChapters = @($detail.chapters | Where-Object {
    $_.editable -eq $true -and $requiredSectionContent.Contains($_.sectionKey)
})
Assert-True ($requiredChapters.Count -eq 5) 'The formal course template did not produce all five required editable sections.'

$chapter = $null
foreach ($entry in $requiredSectionContent.GetEnumerator()) {
    $requiredChapter = $requiredChapters |
        Where-Object { $_.sectionKey -eq $entry.Key } |
        Select-Object -First 1
    Assert-True ($null -ne $requiredChapter) "Required formal course section $($entry.Key) is missing."
    if ($entry.Key -eq 'report_body') {
        $richContent = @{
            type = 'doc'
            content = @(
                @{
                    type = 'heading'
                    attrs = @{ level = 1 }
                    content = @(@{ type = 'text'; text = 'Student-defined first-level heading' })
                },
                @{
                    type = 'heading'
                    attrs = @{ level = 2 }
                    content = @(@{ type = 'text'; text = 'Student-defined second-level heading' })
                },
                @{
                    type = 'heading'
                    attrs = @{ level = 3 }
                    content = @(@{ type = 'text'; text = 'Student-defined third-level heading' })
                },
                @{
                    type = 'paragraph'
                    content = @(@{ type = 'text'; text = [string]$entry.Value })
                }
            )
        }
    }
    else {
        $richContent = @{
            type = 'doc'
            content = @(@{
                type = 'paragraph'
                content = @(@{ type = 'text'; text = [string]$entry.Value })
            })
        }
    }
    $savedChapter = (Invoke-Api 'Put' "/papers/$paperId/chapters/$($requiredChapter.id)" $studentHeaders @{
        content = [string]$entry.Value
        contentJson = ConvertTo-RequestJson $richContent
        lockVersion = [int]$requiredChapter.lockVersion
    }).data
    Assert-True (
        [int]$savedChapter.lockVersion -gt [int]$requiredChapter.lockVersion
    ) "Chapter lockVersion did not advance for $($entry.Key)."
    if ($entry.Key -eq 'report_body') {
        $chapter = $savedChapter
    }
}
Assert-True ($null -ne $chapter) 'The report body chapter was not saved.'
$chapterId = [long]$chapter.id

$reference = (Invoke-Api 'Post' "/papers/$paperId/references" $studentHeaders @{
    authors = 'Acceptance Author'
    title = 'Online Paper System Acceptance Reference'
    source = 'Summer Practical Training'
    publicationYear = 2026
    volume = '1'
    issueNo = '1'
    pages = '1-5'
    doi = '10.0000/acceptance'
}).data
Assert-True ($null -ne $reference.id) 'Reference creation did not return an ID.'
Write-Host 'STEP 4: all formal course sections and reference creation passed'

$docxPath = [System.IO.Path]::GetTempFileName()
$pdfPath = [System.IO.Path]::GetTempFileName()
try {
    Invoke-WebRequest -UseBasicParsing -Uri "$BaseUrl/papers/$paperId/export/docx" `
        -Headers $studentHeaders -OutFile $docxPath | Out-Null
    $docxBytes = [System.IO.File]::ReadAllBytes($docxPath)
    Assert-True (
        $docxBytes.Length -gt 1000 -and $docxBytes[0] -eq 0x50 -and $docxBytes[1] -eq 0x4B
    ) 'DOCX export is not a valid ZIP container.'
    Invoke-WebRequest -UseBasicParsing -Uri "$BaseUrl/papers/$paperId/export/pdf" `
        -Headers $studentHeaders -OutFile $pdfPath | Out-Null
    $pdfBytes = [System.IO.File]::ReadAllBytes($pdfPath)
    Assert-True (
        $pdfBytes.Length -gt 1000 -and
        $pdfBytes[0] -eq 0x25 -and
        $pdfBytes[1] -eq 0x50 -and
        $pdfBytes[2] -eq 0x44 -and
        $pdfBytes[3] -eq 0x46
    ) 'PDF export does not have a valid PDF signature.'
}
finally {
    Remove-Item -LiteralPath $docxPath -Force -ErrorAction SilentlyContinue
    Remove-Item -LiteralPath $pdfPath -Force -ErrorAction SilentlyContinue
}
Write-Host 'STEP 5: real DOCX and PDF exports passed'

$firstSubmission = (Invoke-Api 'Post' '/papers/submit' $studentHeaders @{ paperId = $paperId }).data
$firstSnapshotId = [long]$firstSubmission.id
Assert-True ($firstSnapshotId -gt 0) 'The first submission did not create a snapshot.'
$submittedPaper = (Invoke-Api 'Get' "/papers/$paperId" $studentHeaders).data
Assert-True (
    $submittedPaper.paper.status -eq 'submitted' -and $submittedPaper.paper.locked -eq $true
) 'The submitted paper was not locked.'
Write-Host 'STEP 6: first submission and read-only lock passed'

Assert-Forbidden {
    Invoke-Api 'Get' "/papers/$paperId" $otherStudentHeaders
} 'Another student accessed the paper.'

$assignedPending = (Invoke-Api 'Get' '/reviews/pending' $teacherHeaders).data
Assert-True (
    @($assignedPending | Where-Object { [long]$_.id -eq $paperId }).Count -eq 1
) 'The assigned teacher cannot see the pending paper.'
$otherPending = (Invoke-Api 'Get' '/reviews/pending' $otherTeacherHeaders).data
Assert-True (
    @($otherPending | Where-Object { [long]$_.id -eq $paperId }).Count -eq 0
) 'An unassigned teacher can see the pending paper.'
$firstSnapshot = (Invoke-Api 'Get' "/reviews/snapshots/$firstSnapshotId" $teacherHeaders).data
Assert-True (
    [long]$firstSnapshot.id -eq $firstSnapshotId -and
    [long]$firstSnapshot.content.paper.id -eq $paperId
) 'The snapshot query returned the wrong paper.'
Write-Host 'STEP 7: student ownership and teacher assignment isolation passed'

$annotation = (Invoke-Api 'Post' '/papers/annotation' $teacherHeaders @{
    paperId = $paperId
    chapterId = "$chapterId"
    rangeStart = 0
    rangeEnd = 0
    content = 'Please add experiment details.'
}).data
Assert-True ($null -ne $annotation.id) 'The teacher annotation did not return an ID.'
Invoke-Api 'Post' '/reviews' $teacherHeaders @{
    paperId = $paperId
    action = 'RETURN'
    comment = 'Revision required.'
    returnReason = 'Please add experiment details.'
} | Out-Null
$returnedPaper = (Invoke-Api 'Get' "/papers/$paperId" $studentHeaders).data
Assert-True (
    $returnedPaper.paper.status -eq 'returned' -and $returnedPaper.paper.locked -eq $false
) 'The returned paper was not unlocked for editing.'
Write-Host 'STEP 8: annotation and return passed'

$returnedChapter = $returnedPaper.chapters |
    Where-Object { [long]$_.id -eq $chapterId } |
    Select-Object -First 1
$richContentV2 = @{
    type = 'doc'
    content = @(@{
        type = 'paragraph'
        content = @(@{ type = 'text'; text = 'Acceptance body version two with experiment details' })
    })
}
Invoke-Api 'Put' "/papers/$paperId/chapters/$chapterId" $studentHeaders @{
    content = 'Acceptance body version two with experiment details'
    contentJson = ConvertTo-RequestJson $richContentV2
    lockVersion = [int]$returnedChapter.lockVersion
} | Out-Null
$secondSubmission = (Invoke-Api 'Post' '/papers/submit' $studentHeaders @{ paperId = $paperId }).data
Assert-True ([int]$secondSubmission.version -eq 2) 'Resubmission did not create snapshot version 2.'

$originalSnapshot = (Invoke-Api 'Get' "/reviews/snapshots/$firstSnapshotId" $teacherHeaders).data
$originalSnapshotJson = ConvertTo-RequestJson $originalSnapshot.content
Assert-True (
    $originalSnapshotJson -match 'Acceptance body version one' -and
    $originalSnapshotJson -notmatch 'Acceptance body version two'
) 'The first submission snapshot was mutated after resubmission.'
Write-Host 'STEP 9: edit, resubmit and snapshot immutability passed'

Invoke-Api 'Post' '/reviews' $teacherHeaders @{
    paperId = $paperId
    action = 'PASS'
    comment = 'Acceptance passed.'
    score = 92
    grade = 'EXCELLENT'
} | Out-Null
$completedPaper = (Invoke-Api 'Get' "/papers/$paperId" $studentHeaders).data
Assert-True (
    $completedPaper.paper.status -eq 'completed' -and $completedPaper.paper.locked -eq $true
) 'The passed paper was not completed and locked.'
$timeline = (Invoke-Api 'Get' "/papers/history/$paperId" $studentHeaders).data
Assert-True ($timeline.Count -ge 6) 'The paper history timeline is incomplete.'
$annotations = (Invoke-Api 'Get' "/papers/annotation/$paperId" $studentHeaders).data
Assert-True ($annotations.Count -ge 1) 'The student cannot see annotation history.'
Write-Host 'STEP 10: pass, final lock and history visibility passed'

Invoke-Api 'Delete' "/users/$($otherStudent.id)" $adminHeaders | Out-Null
Invoke-Api 'Delete' "/users/$($otherTeacher.id)" $adminHeaders | Out-Null
Write-Host "Acceptance passed: paper=$paperId snapshots=$firstSnapshotId,$($secondSubmission.id) timeline=$($timeline.Count)"
