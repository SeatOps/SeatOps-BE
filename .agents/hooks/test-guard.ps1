# Antigravity 훅 테스트: powershell.exe -NoProfile -ExecutionPolicy Bypass -File .agents/hooks/test-guard.ps1
# hooks.json 에 적힌 command 를 Antigravity와 같은 방식(cmd /c, 작업 폴더 .agents/)으로 실행해 허용/거부를 확인한다.
. (Join-Path $PSScriptRoot 'test-lib.ps1')

$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path.Replace('\', '/')
$agentsDir = Join-Path $repo '.agents'
$groups = (Get-Content -Raw -Encoding UTF8 (Join-Path $agentsDir 'hooks.json') | ConvertFrom-Json).'seatops-guard'.PreToolUse
$cmdLine = $groups[0].hooks[0].command

function Test-One([string]$label, [string]$stdin, [bool]$expectDeny) {
    $r = Invoke-Hook 'cmd.exe' "/c $cmdLine" $agentsDir $stdin
    $denied = $false
    try {
        $o = $r.Out | ConvertFrom-Json
        $denied = ($o.decision -eq 'deny' -and $o.reason -like '*차단*')
    } catch { $denied = $false }
    $validJson = $true
    try { $null = $r.Out | ConvertFrom-Json } catch { $validJson = $false }
    Assert-Case $label (($r.ExitCode -eq 0) -and $validJson -and ($denied -eq $expectDeny) -and ($r.Err -eq '')) "exit=$($r.ExitCode) out=$($r.Out) err=$($r.Err)"
}

Write-Host "Antigravity 훅 테스트 (repo: $repo)"
foreach ($c in (Get-GuardCases $repo)) {
    $kind, $value, $deny = $c
    if ($kind -eq 'cmd') { $payload = @{ toolCall = @{ id = 't1'; name = 'run_command'; args = @{ CommandLine = $value; Cwd = $repo } }; cwd = $repo } }
    else { $payload = @{ toolCall = @{ id = 't1'; name = 'write_to_file'; args = @{ TargetFile = $value; CodeContent = 'GIT_PUSH .env' } }; cwd = $repo } }
    $label = $(if ($deny) { '거부 ' } else { '허용 ' }) + "$kind $value"
    Test-One $label ($payload | ConvertTo-Json -Depth 6 -Compress) $deny
}

# edit_file 의 Target(바꿀 본문 검색 인자)은 경로가 아니다: Path 만 검사한다.
$ef = @{ toolCall = @{ id = 't2'; name = 'edit_file'; args = @{ Path = "$repo/.gitignore"; Target = '.env'; Replacement = 'x' } }; cwd = $repo }
Test-One '허용 edit_file Path=.gitignore Target=.env' ($ef | ConvertTo-Json -Depth 6 -Compress) $false
$ef2 = @{ toolCall = @{ id = 't3'; name = 'edit_file'; args = @{ Path = "$repo/.env"; Target = 'a'; Replacement = 'x' } }; cwd = $repo }
Test-One '거부 edit_file Path=.env' ($ef2 | ConvertTo-Json -Depth 6 -Compress) $true

# 훅이 두 매처 모두에 걸려 있는지, 깨진 입력이 통과하는지 확인한다.
Assert-Case 'hooks.json 에 run_command 와 파일 쓰기 매처가 모두 있다' (($groups.Count -ge 2) -and ($groups[0].matcher -eq 'run_command') -and ($groups[1].matcher -match 'write_file') -and ($groups[1].matcher -match 'edit_file')) ($groups | ConvertTo-Json -Compress)
Test-One '허용 깨진 입력(통과)' 'not json' $false

Assert-SingleBom $repo
Complete-Tests
