# Claude Code PreToolUse 차단 훅 (Windows PowerShell 5.1 이상, 추가 설치 없음)
# 입력: stdin JSON {tool_name, tool_input:{command|file_path}, cwd}
# 차단: permissionDecision=deny JSON 을 stdout 에 내고 exit 0. 허용: 아무것도 내지 않고 exit 0.
# 판정 로직은 .agents/hooks/guard-lib.ps1 (도구 중립)과 공유한다.
. (Join-Path $PSScriptRoot '..\..\.agents\hooks\guard-lib.ps1')

function Write-Deny([string]$reason) {
    ConvertTo-AsciiJson @{ hookSpecificOutput = @{ hookEventName = 'PreToolUse'; permissionDecision = 'deny'; permissionDecisionReason = $reason } }
}

$in = Read-StdinJson
if ($null -eq $in) {
    # 입력을 못 읽으면 막지 않는다(작업이 멈추는 것보다 규칙·CI 방어선에 맡긴다).
    [Console]::Error.WriteLine('guard.ps1: 입력 JSON을 읽지 못해 검사를 건너뜁니다.')
    exit 0
}

$cwd = [string]$in.cwd
$ti = $in.tool_input
$verdict = $null
if ($null -ne $ti) {
    if ($ti.PSObject.Properties['command']) { $verdict = Get-CommandVerdict ([string]$ti.command) $cwd }
    if (-not $verdict -and $ti.PSObject.Properties['file_path']) { $verdict = Get-PathVerdict ([string]$ti.file_path) $cwd }
}

if ($verdict) { Write-Deny $verdict }
exit 0
