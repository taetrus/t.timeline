<#
.SYNOPSIS
    PLANNING.md dosyasındaki Epic/Story/Subtask/Task yapısını Jira'da otomatik oluşturur.

.DESCRIPTION
    PLANNING.md'yi parse eder ve self-hosted Jira'da hiyerarşik issue'lar yaratır:
      Epic -> Story -> Sub-task
      Standalone Task
    Tüm issue'lara "EATL" label'ı eklenir.

.PARAMETER DiscoverFields
    Jira instance'ındaki custom field ID'lerini listeler. Yapılandırmadan önce çalıştırın.

.PARAMETER DryRun
    API çağrısı yapmadan parse sonuçlarını ve payload'ları ekrana basar.

.PARAMETER PlanningFile
    Okunacak PLANNING.md dosyasının yolu. Varsayılan: "PLANNING.md"

.EXAMPLE
    # Önce field ID'lerini bul:
    .\create-jira-issues.ps1 -DiscoverFields

    # Sonra parse sonuçlarını doğrula:
    .\create-jira-issues.ps1 -DryRun

    # Gerçek oluşturma:
    .\create-jira-issues.ps1
#>

[CmdletBinding()]
param(
    [switch]$DiscoverFields,
    [switch]$DryRun,
    [string]$PlanningFile = "PLANNING.md"
)

# ==============================================================================
#  KONFIGURASYON - Kendi Jira ayarlariniza gore duzenleyin
# ==============================================================================

$JIRA_BASE_URL   = "https://jira.yourcompany.com"   # ← Jira sunucu adresiniz
$JIRA_USER       = "your-username"                   # ← Kullanıcı adınız
$JIRA_TOKEN      = "your-api-token-or-password"      # ← API token veya şifreniz
$PROJECT_KEY     = "PROJ"                            # ← Jira proje anahtarı (ör: TL, PROJ)

# Kimlik doğrulama yöntemi:
#   "Basic"  -> username:token kombinasyonu (tüm Jira Server sürümleri)
#   "Bearer" -> Kişisel Erişim Tokeni (PAT) - Jira 8.14+ gerektirir
$AUTH_METHOD     = "Basic"

$LABEL           = "EATL"   # Tüm issue'lara eklenecek label

# -- Custom Field ID'leri --------------------------------------------------
# Her Jira instance'i farkli ID kullanir. Dogru ID'leri bulmak icin:
#   .\create-jira-issues.ps1 -DiscoverFields
$EPIC_NAME_FIELD = "customfield_10011"   # Epic Name (Epic oluştururken zorunlu)
$EPIC_LINK_FIELD = "customfield_10014"   # Epic Link (Story'yi Epic'e bağlar)
$SP_FIELD        = "customfield_10016"   # Story Points (Story Points / Estimate)

# -- Issue Type İsimleri ------------------------------------------------------
# Jira'nızda farklı isimler varsa buradan değiştirin.
$TYPE_EPIC     = "Epic"
$TYPE_STORY    = "Story"
$TYPE_SUBTASK  = "Sub-task"
$TYPE_TASK     = "Task"

# -- Diğer Ayarlar -------------------------------------------------------------
$DELAY_MS      = 300               # API çağrıları arası bekleme (ms) - rate limiting
$ERROR_LOG     = "jira-import-errors.log"
$SKIP_TLS      = $false            # Self-signed sertifika varsa $true yapın (PS 6+)

# ===============================================================================
#  YARDIMCI FONKSİYONLAR
# ===============================================================================

function Get-AuthHeader {
    if ($AUTH_METHOD -eq "Bearer") {
        return @{ Authorization = "Bearer $JIRA_TOKEN" }
    }
    else {
        $bytes = [System.Text.Encoding]::UTF8.GetBytes("${JIRA_USER}:${JIRA_TOKEN}")
        $b64   = [Convert]::ToBase64String($bytes)
        return @{ Authorization = "Basic $b64" }
    }
}

function Invoke-JiraApi {
    param(
        [string]$Method,
        [string]$Endpoint,
        [hashtable]$Body = $null
    )

    $uri     = "$JIRA_BASE_URL/rest/api/2/$Endpoint"
    $headers = Get-AuthHeader
    $headers["Content-Type"] = "application/json"
    $headers["Accept"]       = "application/json"

    $params = @{
        Method  = $Method
        Uri     = $uri
        Headers = $headers
    }

    if ($Body) {
        $params["Body"] = ($Body | ConvertTo-Json -Depth 10 -Compress)
    }

    if ($SKIP_TLS -and $PSVersionTable.PSVersion.Major -ge 6) {
        $params["SkipCertificateCheck"] = $true
    }

    try {
        $response = Invoke-RestMethod @params
        return $response
    }
    catch {
        $statusCode = $_.Exception.Response.StatusCode.value__
        $errorBody  = $null
        try {
            $reader    = [System.IO.StreamReader]::new($_.Exception.Response.GetResponseStream())
            $errorBody = $reader.ReadToEnd()
        } catch {}
        throw "HTTP $statusCode | $($_.Exception.Message) | $errorBody"
    }
}

function Write-Log {
    param(
        [string]$Status,   # OK, ERR, DRY, INFO, SKIP
        [string]$Message
    )
    $timestamp = Get-Date -Format "HH:mm:ss"
    switch ($Status) {
        "OK"   { Write-Host "[$timestamp] " -NoNewline; Write-Host "[OK]  " -ForegroundColor Green  -NoNewline; Write-Host $Message }
        "ERR"  { Write-Host "[$timestamp] " -NoNewline; Write-Host "[ERR] " -ForegroundColor Red    -NoNewline; Write-Host $Message }
        "DRY"  { Write-Host "[$timestamp] " -NoNewline; Write-Host "[DRY] " -ForegroundColor Cyan   -NoNewline; Write-Host $Message }
        "INFO" { Write-Host "[$timestamp] " -NoNewline; Write-Host "[---] " -ForegroundColor Gray   -NoNewline; Write-Host $Message }
        "SKIP" { Write-Host "[$timestamp] " -NoNewline; Write-Host "[SKP] " -ForegroundColor Yellow -NoNewline; Write-Host $Message }
    }
}

function Write-ErrorLog {
    param([string]$Context, [string]$ErrorMessage)
    $line = "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') | $Context | $ErrorMessage"
    Add-Content -Path $ERROR_LOG -Value $line -Encoding UTF8
}

function New-JiraIssue {
    param(
        [string]$IssueType,
        [string]$Summary,
        [string]$Description  = "",
        [int]   $StoryPoints  = 0,
        [string]$EpicKey      = "",    # Story için Epic bağlantısı
        [string]$ParentKey    = "",    # Sub-task için parent Story
        [string]$EpicName     = ""     # Epic oluştururken Epic Name alanı
    )

    $fields = @{
        project   = @{ key = $PROJECT_KEY }
        summary   = $Summary
        issuetype = @{ name = $IssueType }
        labels    = @($LABEL)
    }

    if ($Description) {
        $fields["description"] = $Description
    }

    if ($StoryPoints -gt 0) {
        $fields[$SP_FIELD] = $StoryPoints
    }

    # Epic Name alanı (Epic issue type için Jira Server'da zorunlu)
    if ($IssueType -eq $TYPE_EPIC -and $EpicName) {
        $fields[$EPIC_NAME_FIELD] = $EpicName
    }

    # Story -> Epic bağlantısı
    if ($IssueType -eq $TYPE_STORY -and $EpicKey) {
        $fields[$EPIC_LINK_FIELD] = $EpicKey
    }

    # Sub-task -> Story bağlantısı (parent field)
    if ($IssueType -eq $TYPE_SUBTASK -and $ParentKey) {
        $fields["parent"] = @{ key = $ParentKey }
    }

    $payload = @{ fields = $fields }

    if ($DryRun) {
        Write-Log "DRY" "[$IssueType] $Summary $(if($StoryPoints -gt 0){"(${StoryPoints}SP)"})"
        if ($EpicKey)   { Write-Log "DRY" "  |- Epic Link: $EpicKey" }
        if ($ParentKey) { Write-Log "DRY" "  |- Parent:    $ParentKey" }
        return @{ key = "DRY-RUN-KEY" }
    }

    $result = Invoke-JiraApi -Method "POST" -Endpoint "issue" -Body $payload
    Start-Sleep -Milliseconds $DELAY_MS
    return $result
}

# ===============================================================================
#  KEŞİF MODU: -DiscoverFields
# ===============================================================================

if ($DiscoverFields) {
    Write-Host ""
    Write-Host "==========================================" -ForegroundColor Cyan
    Write-Host "  Jira Field Keşif Modu" -ForegroundColor Cyan
    Write-Host "==========================================" -ForegroundColor Cyan
    Write-Host ""
    Write-Log "INFO" "GET $JIRA_BASE_URL/rest/api/2/field"
    Write-Host ""

    try {
        $fields = Invoke-JiraApi -Method "GET" -Endpoint "field"

        $keywords = @("epic", "story", "point", "estimate", "sprint", "rank", "parent")
        $relevant = $fields | Where-Object {
            $name = $_.name.ToLower()
            $keywords | Where-Object { $name -like "*$_*" }
        }

        Write-Host "--- İlgili Custom Field'lar -------------------------------" -ForegroundColor Yellow
        Write-Host ("{0,-40} {1,-30} {2}" -f "İsim", "ID", "Tür") -ForegroundColor White
        Write-Host ("{0,-40} {1,-30} {2}" -f "----------------------------------------", "------------------------------", "--------------------")
        foreach ($f in $relevant | Sort-Object name) {
            $typeStr = if ($f.schema) { $f.schema.type } else { "?" }
            Write-Host ("{0,-40} {1,-30} {2}" -f $f.name, $f.id, $typeStr)
        }

        Write-Host ""
        Write-Host "--- Konfigürasyon Önerisi ----------------------------------" -ForegroundColor Yellow
        $epicName  = $relevant | Where-Object { $_.name -like "*Epic Name*"  } | Select-Object -First 1
        $epicLink  = $relevant | Where-Object { $_.name -like "*Epic Link*"  } | Select-Object -First 1
        $spField   = $relevant | Where-Object { $_.name -like "*Story Points*" -or $_.name -like "*Estimate*" } | Select-Object -First 1

        if ($epicName)  { Write-Host "`$EPIC_NAME_FIELD = `"$($epicName.id)`"  # $($epicName.name)" -ForegroundColor Green }
        if ($epicLink)  { Write-Host "`$EPIC_LINK_FIELD = `"$($epicLink.id)`"  # $($epicLink.name)" -ForegroundColor Green }
        if ($spField)   { Write-Host "`$SP_FIELD        = `"$($spField.id)`"  # $($spField.name)"  -ForegroundColor Green }
    }
    catch {
        Write-Log "ERR" "Field listesi alınamadı: $_"
        Write-Host ""
        Write-Host "Kontrol edin: Jira URL, kullanıcı adı ve token doğru mu?" -ForegroundColor Red
    }

    Write-Host ""
    exit 0
}

# ===============================================================================
#  PLANNING.MD PARSER
# ===============================================================================

if (-not (Test-Path $PlanningFile)) {
    Write-Log "ERR" "Dosya bulunamadı: $PlanningFile"
    exit 1
}

Write-Host ""
Write-Host "==================================================" -ForegroundColor Cyan
if ($DryRun) {
    Write-Host "  PLANNING.md -> Jira  [DRY RUN - API çağrısı yok]" -ForegroundColor Cyan
} else {
    Write-Host "  PLANNING.md -> Jira  [$JIRA_BASE_URL]" -ForegroundColor Cyan
}
Write-Host "==================================================" -ForegroundColor Cyan
Write-Host ""
Write-Log "INFO" "PLANNING.md okunuyor: $PlanningFile"

$lines = Get-Content $PlanningFile -Encoding UTF8

# Veri yapıları
$epics   = [System.Collections.Generic.List[hashtable]]::new()
$tasks   = [System.Collections.Generic.List[hashtable]]::new()

$currentEpic       = $null
$currentStory      = $null
$inTasksSection    = $false
$stopParsing       = $false

foreach ($line in $lines) {

    if ($stopParsing) { break }

    # -- Parse durdurma sinyalleri ----------------------------------
    if ($line -match '^## Özet Tablo' -or $line -match '^## Önerilen Sprint') {
        $stopParsing = $true
        break
    }

    # -- EPIC başlığı  ## 🟣 EPIC-X · Başlık ----------------------
    if ($line -match '^## .* (EPIC-\d+) . (.+)$') {
        $epicId    = $Matches[1]
        $epicTitle = $Matches[2].Trim()
        $currentEpic  = @{
            Id          = $epicId
            Title       = $epicTitle
            Description = ""
            StoryPoints = 0
            Stories     = [System.Collections.Generic.List[hashtable]]::new()
            JiraKey     = $null
        }
        $epics.Add($currentEpic)
        $currentStory   = $null
        $inTasksSection = $false
        Write-Log "INFO" "Epic bulundu: $epicId - $epicTitle"
        continue
    }

    # -- Epic açıklama satırı  > *Açıklama* ------------------------
    if ($currentEpic -and -not $currentStory -and $line -match '^> \*(.+)\*$') {
        $currentEpic.Description = $Matches[1].Trim()
        continue
    }

    # -- Tasks bölümü başlığı  ## 🟡 TASK'LAR ---------------------
    if ($line -match '^## .* TASK') {
        $inTasksSection = $true
        $currentStory   = $null
        Write-Log "INFO" "Tasks bölümü başladı"
        continue
    }

    # -- STORY başlığı  ### 🔵 STORY-X.Y · Başlık -----------------
    if (-not $inTasksSection -and $line -match '^### .* (STORY-(\d+)\.\d+) . (.+)$') {
        $storyId    = $Matches[1]
        $epicNum    = $Matches[2]
        $storyTitle = $Matches[3].Trim()

        # Parent Epic'i bul (STORY-1.x -> EPIC-1)
        $parentEpic = $epics | Where-Object { $_.Id -eq "EPIC-$epicNum" } | Select-Object -Last 1

        $currentStory = @{
            Id          = $storyId
            Title       = $storyTitle
            Description = ""
            StoryPoints = 0
            ParentEpic  = $parentEpic
            Subtasks    = [System.Collections.Generic.List[hashtable]]::new()
            JiraKey     = $null
        }

        if ($parentEpic) {
            $parentEpic.Stories.Add($currentStory)
        }
        Write-Log "INFO" "  Story bulundu: $storyId - $storyTitle"
        continue
    }

    # -- Story user story açıklaması  **"Kullanıcı olarak..."** ----
    if ($currentStory -and $line -match '^\*\*"(.+)"\*\*$') {
        $currentStory.Description = $Matches[1].Trim()
        continue
    }

    # -- Subtask satırı  | [ ] Açıklama | SP | ---------------------
    if ($currentStory -and -not $inTasksSection) {
        # Özet / Toplam satırını atla
        if ($line -match '\*\*Toplam\*\*') { continue }
        # Başlık ve divider satırlarını atla
        if ($line -match '^\|[- ]+\|') { continue }
        if ($line -match '^\| Subtask') { continue }

        if ($line -match '^\| [ ] (.+?) \| (\d+) \|') {
            $subtaskTitle  = $Matches[1].Trim()
            # Markdown backtick'lerini temizle (Jira summary olarak uygun)
            $subtaskTitle  = $subtaskTitle -replace '`', ''
            $subtaskSP     = [int]$Matches[2]

            $currentStory.Subtasks.Add(@{
                Title       = $subtaskTitle
                StoryPoints = $subtaskSP
                JiraKey     = $null
            })
            continue
        }

        # Story Toplam SP'yi yakala  | **Toplam** | **12** |
        if ($line -match '\*\*(\d+)\*\*\s*\|?\s*$') {
            $currentStory.StoryPoints = [int]$Matches[1]
            continue
        }
    }

    # -- Standalone Task satırı  | TASK-X | Başlık | SP | Notlar | -
    if ($inTasksSection -and $line -match '^\| (TASK-\d+) \| (.+?) \| (\d+) \|(.*)') {
        $taskId    = $Matches[1].Trim()
        $taskTitle = $Matches[2].Trim()
        $taskSP    = [int]$Matches[3]
        $taskNotes = $Matches[4].Trim().Trim('|').Trim()

        $tasks.Add(@{
            Id          = $taskId
            Title       = "$taskId: $taskTitle"
            Description = if ($taskNotes) { "Notlar: $taskNotes" } else { "" }
            StoryPoints = $taskSP
            JiraKey     = $null
        })
    }
}

# ===============================================================================
#  PARSE SONUÇLARINI GÖSTER
# ===============================================================================

$totalSubtasks = ($epics | ForEach-Object { $_.Stories | ForEach-Object { $_.Subtasks.Count } } | Measure-Object -Sum).Sum
$totalStories  = ($epics | ForEach-Object { $_.Stories.Count } | Measure-Object -Sum).Sum

Write-Host ""
Write-Host "--- Parse Sonucu --------------------------------------" -ForegroundColor Yellow
Write-Host ("  Epic    : {0,4}" -f $epics.Count)
Write-Host ("  Story   : {0,4}" -f $totalStories)
Write-Host ("  Subtask : {0,4}" -f $totalSubtasks)
Write-Host ("  Task    : {0,4}" -f $tasks.Count)
Write-Host ("  TOPLAM  : {0,4}" -f ($epics.Count + $totalStories + $totalSubtasks + $tasks.Count))
Write-Host ""

if ($DryRun) {
    Write-Host "--- Dry Run - Issue Listesi ---------------------------" -ForegroundColor Yellow
    Write-Host ""
}

# ===============================================================================
#  ISSUE OLUŞTURMA PİPELİNE
# ===============================================================================

$counters = @{ Epic=0; Story=0; Subtask=0; Task=0; Error=0 }

if (-not $DryRun) {
    # Error log dosyasını sıfırla
    if (Test-Path $ERROR_LOG) { Remove-Item $ERROR_LOG }
    Write-Log "INFO" "Bağlantı test ediliyor..."
    try {
        $myself = Invoke-JiraApi -Method "GET" -Endpoint "myself"
        Write-Log "OK" "Jira bağlantısı başarılı - Hoşgeldin, $($myself.displayName)"
    }
    catch {
        Write-Log "ERR" "Jira'ya bağlanılamadı: $_"
        Write-Host ""
        Write-Host "Kontrol edin:" -ForegroundColor Red
        Write-Host "  • `$JIRA_BASE_URL doğru mu? ($JIRA_BASE_URL)" -ForegroundColor Red
        Write-Host "  • `$JIRA_USER ve `$JIRA_TOKEN doğru mu?" -ForegroundColor Red
        Write-Host "  • `$AUTH_METHOD uygun mu? (Basic / Bearer)" -ForegroundColor Red
        exit 1
    }
    Write-Host ""
}

# -- Aşama 1: Epics ----------------------------------------------------------
Write-Host "--- Aşama 1/4: Epics ----------------------------------" -ForegroundColor Yellow

foreach ($epic in $epics) {
    try {
        $result = New-JiraIssue `
            -IssueType   $TYPE_EPIC `
            -Summary     "$($epic.Id): $($epic.Title)" `
            -Description $epic.Description `
            -EpicName    "$($epic.Id): $($epic.Title)"

        $epic.JiraKey = $result.key
        Write-Log "OK" "Epic -> $($result.key)  [$($epic.Id)] $($epic.Title)"
        $counters.Epic++
    }
    catch {
        Write-Log "ERR" "Epic oluşturulamadı [$($epic.Id)]: $_"
        Write-ErrorLog "Epic:$($epic.Id)" "$_"
        $counters.Error++
    }
}

Write-Host ""

# -- Aşama 2: Stories --------------------------------------------------------
Write-Host "--- Aşama 2/4: Stories ---------------------------------" -ForegroundColor Yellow

foreach ($epic in $epics) {
    foreach ($story in $epic.Stories) {
        $epicKey = if ($epic.JiraKey) { $epic.JiraKey } else { "" }
        try {
            $result = New-JiraIssue `
                -IssueType   $TYPE_STORY `
                -Summary     "$($story.Id): $($story.Title)" `
                -Description $story.Description `
                -StoryPoints $story.StoryPoints `
                -EpicKey     $epicKey

            $story.JiraKey = $result.key
            Write-Log "OK" "Story -> $($result.key)  [$($story.Id)] $($story.Title) (Epic: $epicKey)"
            $counters.Story++
        }
        catch {
            Write-Log "ERR" "Story oluşturulamadı [$($story.Id)]: $_"
            Write-ErrorLog "Story:$($story.Id)" "$_"
            $counters.Error++
        }
    }
}

Write-Host ""

# -- Aşama 3: Subtasks --------------------------------------------------------
Write-Host "--- Aşama 3/4: Sub-tasks -------------------------------" -ForegroundColor Yellow

foreach ($epic in $epics) {
    foreach ($story in $epic.Stories) {
        $parentKey = if ($story.JiraKey) { $story.JiraKey } else { "" }
        if (-not $parentKey -and -not $DryRun) {
            Write-Log "SKIP" "[$($story.Id)] Story key yok - Subtask'lar atlanıyor"
            continue
        }
        foreach ($subtask in $story.Subtasks) {
            try {
                $result = New-JiraIssue `
                    -IssueType   $TYPE_SUBTASK `
                    -Summary     $subtask.Title `
                    -StoryPoints $subtask.StoryPoints `
                    -ParentKey   $parentKey

                $subtask.JiraKey = $result.key
                Write-Log "OK" "  Sub-task -> $($result.key)  $($subtask.Title) ($($subtask.StoryPoints)SP)"
                $counters.Subtask++
            }
            catch {
                Write-Log "ERR" "Sub-task oluşturulamadı [$($subtask.Title)]: $_"
                Write-ErrorLog "Subtask:$($story.Id):$($subtask.Title)" "$_"
                $counters.Error++
            }
        }
    }
}

Write-Host ""

# -- Aşama 4: Standalone Tasks ------------------------------------------------
Write-Host "--- Aşama 4/4: Tasks (Altyapı) -------------------------" -ForegroundColor Yellow

foreach ($task in $tasks) {
    try {
        $result = New-JiraIssue `
            -IssueType   $TYPE_TASK `
            -Summary     $task.Title `
            -Description $task.Description `
            -StoryPoints $task.StoryPoints

        $task.JiraKey = $result.key
        Write-Log "OK" "Task -> $($result.key)  $($task.Title) ($($task.StoryPoints)SP)"
        $counters.Task++
    }
    catch {
        Write-Log "ERR" "Task oluşturulamadı [$($task.Id)]: $_"
        Write-ErrorLog "Task:$($task.Id)" "$_"
        $counters.Error++
    }
}

# ===============================================================================
#  ÖZET RAPOR
# ===============================================================================

$totalCreated = $counters.Epic + $counters.Story + $counters.Subtask + $counters.Task

Write-Host ""
Write-Host "==========================================================" -ForegroundColor Cyan
if ($DryRun) {
    Write-Host "  ÖZET - DRY RUN (hiçbir issue oluşturulmadı)" -ForegroundColor Cyan
} else {
    Write-Host "  ÖZET" -ForegroundColor Cyan
}
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host ""

$icon = if ($DryRun) { "~" } else { "OK" }
Write-Host ("  {0} {1,3} Epic oluşturuldu"    -f $icon, $counters.Epic)    -ForegroundColor Green
Write-Host ("  {0} {1,3} Story oluşturuldu"   -f $icon, $counters.Story)   -ForegroundColor Green
Write-Host ("  {0} {1,3} Sub-task oluşturuldu" -f $icon, $counters.Subtask) -ForegroundColor Green
Write-Host ("  {0} {1,3} Task oluşturuldu"    -f $icon, $counters.Task)    -ForegroundColor Green
Write-Host ""
if ($counters.Error -gt 0) {
    Write-Host ("  [!]  {0,3} hata - bkz: $ERROR_LOG" -f $counters.Error)   -ForegroundColor Red
    Write-Host ""
}
Write-Host ("  Toplam: $totalCreated issue  |  Label: $LABEL") -ForegroundColor White

if (-not $DryRun) {
    Write-Host ""
    Write-Host "  Projeye göz at: $JIRA_BASE_URL/browse/$PROJECT_KEY" -ForegroundColor Cyan
}

Write-Host ""
