# Antigravity PreToolUse 차단 훅 (Windows PowerShell 5.1 이상, 추가 설치 없음)
# 실행: hooks.json 의 command 가 cmd /c 로 실행하며 작업 폴더는 .agents/ 이다.
# 입력: stdin JSON {toolCall:{name, args:{CommandLine | 경로 인자...}}, cwd}
# 차단: stdout 에 {"decision":"deny","reason":"..."} 를 내고 exit 0.
# 허용: {} 를 내고 exit 0 (decision 생략 = 기본 allow. 명시적 "allow" 는 사용자 승인 절차까지 건너뛰므로 쓰지 않는다).
# Antigravity 워크스페이스 훅은 오류가 나면 통과(fail-open)하므로, 이 스크립트는 오류가 나도 exit 0 만 낸다.
. (Join-Path $PSScriptRoot 'guard-lib.ps1')

$in = Read-StdinJson
$verdict = $null
if ($null -ne $in -and $null -ne $in.toolCall -and $null -ne $in.toolCall.args) {
    $cwd = [string]$in.cwd
    foreach ($prop in $in.toolCall.args.PSObject.Properties) {
        if ($prop.Value -isnot [string]) { continue }
        if ($prop.Name -match '(?i)command|cmd') {
            $verdict = Get-CommandVerdict $prop.Value $cwd
        } elseif ($prop.Name -match '(?i)(path|file|uri)$' -and $prop.Value -notmatch "[\r\n]") {
            # 이름이 path/file/uri 로 끝나는 인자만 경로다. edit_file 의 Target(바꿀 본문)은 경로가 아니다.
            $verdict = Get-PathVerdict $prop.Value $cwd
        }
        if ($verdict) { break }
    }
}

if ($verdict) { ConvertTo-AsciiJson @{ decision = 'deny'; reason = $verdict } } else { '{}' }
exit 0
