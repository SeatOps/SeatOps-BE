# SeatOps AI 차단 훅 공용 판정 함수 (도구 중립)
# Claude 훅(.claude/hooks/guard.ps1)과 Antigravity 훅(.agents/hooks/guard.ps1)이 함께 불러 쓴다.
# 차단 대상: AI의 git commit/push, .env* 쓰기(.env.example 제외), 이미 git에 있는 db/migration 하위 V*.sql 수정.
# 새 V*.sql 파일 만들기와 그 밖의 파일 수정은 막지 않는다.
# 문자열은 모두 \ 를 / 로 바꾼 뒤 비교한다.

$script:MsgGit = '차단: AI는 git commit / git push 를 실행할 수 없습니다. 변경 내용과 커밋 메시지 초안만 사람에게 알려 주세요. 커밋·푸시는 사람이 diff를 확인한 뒤 직접 합니다.'
$script:MsgEnv = '차단: .env* 파일(.env.example 제외)은 AI가 쓰거나 고칠 수 없습니다(비밀 값 보호). 필요한 변경 내용을 사람에게 알려 주세요.'
$script:MsgMigration = '차단: 이미 git에 있는 Flyway 마이그레이션(db/migration 하위 V*.sql)은 수정할 수 없습니다. 변경이 필요하면 새 버전 번호의 V 파일을 추가하세요.'

# 실제로 실행되는 git [전역옵션...] commit|push 만 잡는다.
# 명령 위치 = 줄 시작, 또는 ; & && | || ( 뒤. 그 앞의 공백과 VAR=값 대입은 허용한다.
# 따옴표 안 문자열이나 다른 명령의 인자(echo git push, --grep="git push")에 든 표현은 막지 않는다.
$script:GitPattern = '(?im)(^|[;&|(])[ \t]*(?:\w+=\S*[ \t]+)*git(\.exe)?\s+(?:(?:-C\s+(?:"[^"]*"|''[^'']*''|\S+)|-c\s+\S+|--[\w-]+(?:=\S+)?|-[pP])\s+)*(commit|push)(?![\w-])'
# 명령 문장 안의 .env* 파일 이름 / db/migration 하위 V*.sql 경로
$script:EnvTokenPattern = '(?i)(^|[\s/"''=:<>|(])\.env(?!\.example(?![\w.-]))(\.[\w.-]*)?(?=$|[\s"'';|&)<>])'
$script:MigrationTokenPattern = '(?i)db/migration/[^\s"'';|&)<>]*?V[^/\s"'';|&)<>]*\.sql'
# 파일을 쓰거나 바꾸거나 지우는 명령 표지 (읽기 전용 cat/type/ls 는 해당 없음)
$script:WritePattern = '(?i)(>|\btee\b|\bset-content\b|\badd-content\b|\bclear-content\b|\bout-file\b|\bsed\b[^|;&]*\s-\w*i|\bperl\b[^|;&]*\s-\w*i|\bcp\b|\bmv\b|\bcopy(-item)?\b|\bmove(-item)?\b|\brm\b|\bdel\b|\berase\b|\bremove-item\b|\bren\b|\brename-item\b|\bnew-item\b|\btruncate\b|\bdd\b)'

function ConvertTo-Slash([string]$text) {
    if ($null -eq $text) { return '' }
    return $text.Replace('\', '/')
}

# 한글이 stdout 인코딩에 깨지지 않도록 ASCII(\uXXXX)로만 JSON 을 만든다.
function ConvertTo-AsciiJson($obj) {
    $json = $obj | ConvertTo-Json -Depth 6 -Compress
    $sb = New-Object System.Text.StringBuilder
    foreach ($ch in $json.ToCharArray()) {
        if ([int]$ch -gt 126) { [void]$sb.AppendFormat('\u{0:x4}', [int]$ch) } else { [void]$sb.Append($ch) }
    }
    return $sb.ToString()
}

function Read-StdinJson {
    try {
        $reader = New-Object System.IO.StreamReader([Console]::OpenStandardInput(), (New-Object System.Text.UTF8Encoding($false)))
        $raw = $reader.ReadToEnd()
        if ([string]::IsNullOrWhiteSpace($raw)) { return $null }
        return ($raw | ConvertFrom-Json -ErrorAction Stop)
    } catch { return $null }
}

# 경로가 이미 git에 추적 중인지: 가장 가까운 기존 폴더에서 git ls-files 로 확인한다.
# git 을 쓸 수 없으면(종료 코드 1 이외) 파일이 있으면 추적 중으로 본다(안전한 쪽).
function Test-GitTracked([string]$absPath) {
    $dir = Split-Path -Parent $absPath
    while ($dir -and -not (Test-Path -LiteralPath $dir -PathType Container)) { $dir = Split-Path -Parent $dir }
    if (-not $dir) { return $false }
    & git -C $dir ls-files --error-unmatch -- $absPath 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { return $true }
    if ($LASTEXITCODE -eq 1) { return $false }
    return (Test-Path -LiteralPath $absPath -PathType Leaf)
}

# 파일 경로 하나를 검사한다. 막아야 하면 사유 문장, 아니면 $null.
function Get-PathVerdict([string]$path, [string]$cwd) {
    if ([string]::IsNullOrWhiteSpace($path)) { return $null }
    $p = ConvertTo-Slash $path
    $p = $p -replace '^file:///?', ''
    if ($p -notmatch '^([A-Za-z]:)?/' -and $cwd) { $p = (ConvertTo-Slash $cwd).TrimEnd('/') + '/' + $p }
    $leaf = $p.Substring($p.LastIndexOf('/') + 1)
    # .env.example 은 비밀 값이 없는 예시 파일이라 AI가 고칠 수 있다.
    if ($leaf -match '^\.env($|\.)' -and $leaf -ne '.env.example') { return $script:MsgEnv }
    if ($p -match '(?i)/db/migration/' -and $leaf -match '(?i)^V.*\.sql$' -and (Test-GitTracked $p)) { return $script:MsgMigration }
    return $null
}

# Bash/PowerShell/run_command 명령 문장을 검사한다. 막아야 하면 사유 문장, 아니면 $null.
function Get-CommandVerdict([string]$command, [string]$cwd) {
    if ([string]::IsNullOrWhiteSpace($command)) { return $null }
    $c = ConvertTo-Slash $command
    # 따옴표 안 문자열(&&, ; 가 들어 있어도)은 실행되는 명령이 아니므로 비운 뒤 명령 위치를 본다.
    $unquoted = [regex]::Replace($c, '"(?:[^"\\]|\\.)*"|''[^'']*''', '""')
    if ($unquoted -match $script:GitPattern) { return $script:MsgGit }
    if ($c -notmatch $script:WritePattern) { return $null }
    if ($c -match $script:EnvTokenPattern) { return $script:MsgEnv }
    $m = [regex]::Match($c, $script:MigrationTokenPattern)
    if ($m.Success) {
        $root = (& git -C $(if ($cwd -and (Test-Path -LiteralPath $cwd -PathType Container)) { $cwd } else { $PSScriptRoot }) rev-parse --show-toplevel 2>$null)
        if ($LASTEXITCODE -ne 0 -or -not $root) { return $script:MsgMigration }
        $tail = $m.Value.ToLowerInvariant()
        foreach ($f in (& git -C $root ls-files -- '*db/migration/*' 2>$null)) {
            if ((ConvertTo-Slash $f).ToLowerInvariant().EndsWith($tail)) { return $script:MsgMigration }
        }
    }
    return $null
}
