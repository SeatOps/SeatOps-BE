# Claude 훅 테스트: powershell.exe -NoProfile -ExecutionPolicy Bypass -File .claude/hooks/test-guard.ps1
# settings.json 에 적힌 훅 명령(command + args)을 그대로 실행해 허용/거부를 확인한다.
. (Join-Path $PSScriptRoot '..\..\.agents\hooks\test-lib.ps1')

$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path.Replace('\', '/')
$hook = (Get-Content -Raw -Encoding UTF8 (Join-Path $repo '.claude/settings.json') | ConvertFrom-Json).hooks.PreToolUse[0].hooks[0]
$argString = ($hook.args | ForEach-Object { '"' + $_.Replace('${CLAUDE_PROJECT_DIR}', $repo) + '"' }) -join ' '

function Test-One([string]$label, [string]$stdin, [bool]$expectDeny, [bool]$allowStderr = $false) {
    $r = Invoke-Hook $hook.command $argString $repo $stdin
    $denied = $false
    if ($r.Out) {
        $o = ($r.Out | ConvertFrom-Json).hookSpecificOutput
        $denied = ($o.permissionDecision -eq 'deny' -and $o.permissionDecisionReason -like '*차단*')
    }
    Assert-Case $label (($r.ExitCode -eq 0) -and ($denied -eq $expectDeny) -and ($allowStderr -or $r.Err -eq '')) "exit=$($r.ExitCode) out=$($r.Out) err=$($r.Err)"
}

Write-Host "Claude 훅 테스트 (repo: $repo)"
foreach ($c in (Get-GuardCases $repo)) {
    $kind, $value, $deny = $c
    if ($kind -eq 'cmd') { $payload = @{ tool_name = 'Bash'; tool_input = @{ command = $value }; cwd = $repo } }
    else { $payload = @{ tool_name = 'Write'; tool_input = @{ file_path = $value }; cwd = $repo } }
    $label = $(if ($deny) { '거부 ' } else { '허용 ' }) + "$kind $value"
    Test-One $label ($payload | ConvertTo-Json -Depth 5 -Compress) $deny
}

# PowerShell 도구도 같은 명령 검사를 받는다.
Test-One '거부 PowerShell 도구 git push' (@{ tool_name = 'PowerShell'; tool_input = @{ command = 'git push' }; cwd = $repo } | ConvertTo-Json -Depth 5 -Compress) $true
# 입력이 깨져도 작업을 막지 않는다.
Test-One '허용 깨진 입력(통과, 안내 메시지는 stderr 허용)' 'not json' $false $true

Assert-SingleBom $repo
Complete-Tests
