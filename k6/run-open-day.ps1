<#
  "예약 오픈 날" 시나리오(06)를 한 번에 실행하고 결과를 k6\REPORT.md에 한 줄로 쌓습니다.
    1) 시드 재생성 (좌석 Seats개, 오픈 시각 = 지금 + 로그인 구간 + 20초)
    2) InnoDB 락 지표 (전)
    3) k6 06-open-day-scenario 실행
    4) InnoDB 락 지표 (후) + DB 정합성 검증(verify.sql)
    5) REPORT.md에 결과 한 줄 추가

  예)
    .\k6\run-open-day.ps1 -Students 60 -Seats 120 -SqlLabel on
    .\k6\run-open-day.ps1 -Students 200 -Seats 400 -SqlLabel off

  전제: 앱이 local 프로필로 떠 있어야 합니다.
  SqlLabel은 기록용 표시일 뿐입니다. 실제 SQL 출력 on/off는 앱을 띄울 때 정합니다.
    켬:  .\gradlew bootRun
    끔:  .\gradlew bootRun --args='--spring.jpa.show-sql=false'
#>
param(
    [int]$Students = 60,
    [int]$Seats = 120,
    [string]$SqlLabel = 'on',
    [int]$LoginWindowSec = 180,
    [int]$Contested = 10,
    [string]$ResultName = '',
    [switch]$NoReport
)

$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $projectRoot

if (-not $ResultName) {
    $ResultName = "open-day-${Students}s-${Seats}seat-sql${SqlLabel}-" + (Get-Date -Format 'MMdd-HHmm')
}
$resultDir = Join-Path $projectRoot 'k6\results'
New-Item -ItemType Directory -Force $resultDir | Out-Null
$runSql = Join-Path $PSScriptRoot 'seed\run-sql.ps1'
$openDelay = $LoginWindowSec + 20

Write-Host "== [1/5] 시드 재생성 (좌석 ${Seats}석, ${openDelay}초 뒤 오픈)" -ForegroundColor Cyan
& $runSql seed.sql -SeatCount $Seats -UserCount 300 -OpenDelaySec $openDelay | Out-Host

Write-Host "== [2/5] InnoDB 락 지표 (전)" -ForegroundColor Cyan
$before = & $runSql lock-stats.sql
$before | Out-File -Encoding utf8 (Join-Path $resultDir "$ResultName-lockstats-before.txt")

Write-Host "== [3/5] k6 실행 (학생 ${Students}명, SQL 출력 $SqlLabel, 결과: $ResultName)" -ForegroundColor Cyan
$env:STUDENTS = "$Students"
$env:SEATS = "$Seats"
$env:SQL_LABEL = $SqlLabel
$env:LOGIN_WINDOW_SECONDS = "$LoginWindowSec"
$env:CONTESTED_COUNT = "$Contested"
$env:RESULT_NAME = $ResultName
# k6는 경고/threshold 실패를 stderr로 낸다. 5.1에서 'Stop'이면 그 한 줄로 중단되므로 이 구간만 Continue.
$ErrorActionPreference = 'Continue'
try {
    k6 run --quiet (Join-Path $PSScriptRoot 'scripts\06-open-day-scenario.js') 2>&1 | ForEach-Object { "$_" }
    $k6Exit = $LASTEXITCODE
}
finally {
    $ErrorActionPreference = 'Stop'
    Remove-Item Env:STUDENTS, Env:SEATS, Env:SQL_LABEL, Env:LOGIN_WINDOW_SECONDS, Env:CONTESTED_COUNT, Env:RESULT_NAME -ErrorAction SilentlyContinue
}

Write-Host "== [4/5] InnoDB 락 지표 (후) + DB 정합성 검증" -ForegroundColor Cyan
$after = & $runSql lock-stats.sql
$after | Out-File -Encoding utf8 (Join-Path $resultDir "$ResultName-lockstats-after.txt")
$verify = & $runSql verify.sql
$verify | Out-File -Encoding utf8 (Join-Path $resultDir "$ResultName-verify.txt")
$verify | Out-Host

function Get-Stat($lines, $name) {
    $line = $lines | Where-Object { $_ -match "^$name\s" } | Select-Object -First 1
    if ($line) { [double](($line -split "\s+")[1]) } else { $null }
}
$lockWaits = (Get-Stat $after 'Innodb_row_lock_waits') - (Get-Stat $before 'Innodb_row_lock_waits')
$lockTimeMs = (Get-Stat $after 'Innodb_row_lock_time') - (Get-Stat $before 'Innodb_row_lock_time')

$headerIndex = [Array]::FindIndex([string[]]$verify, [Predicate[string]] { param($l) $l -match '^total_reservations' })
$values = ($verify[$headerIndex + 1] -split "`t") | ForEach-Object { [int]$_ }
$v = @{ total = $values[0]; contested = $values[1]; maxSeat = $values[2]; maxUser = $values[3]; mismatch = $values[4] }
$dbOk = ($v.total -eq $Students) -and ($v.contested -eq 1) -and ($v.maxSeat -eq 1) -and ($v.maxUser -eq 1) -and ($v.mismatch -eq 0)
$dbText = if ($dbOk) { "통과 (예약 $($v.total)건, LT-001 $($v.contested)건)" } else {
    "**실패** (예약 $($v.total)/$Students, LT-001 $($v.contested), 좌석당최대 $($v.maxSeat), 학생당최대 $($v.maxUser), 번호불일치 $($v.mismatch))"
}
Write-Host "DB 정합성: $dbText" -ForegroundColor $(if ($dbOk) { 'Green' } else { 'Red' })

if ($NoReport) { exit $k6Exit }

Write-Host "== [5/5] REPORT.md 기록" -ForegroundColor Cyan
$json = Get-Content (Join-Path $resultDir "$ResultName-summary.json") -Raw -Encoding UTF8 | ConvertFrom-Json

function M($name, $key) {
    $metric = $json.metrics.PSObject.Properties[$name]
    if (-not $metric) { return '-' }
    $value = $metric.Value.values.PSObject.Properties[$key]
    if (-not $value) { return '-' }
    return [string][math]::Round([double]$value.Value)
}
function C($name) { $c = M $name 'count'; if ($c -eq '-') { 0 } else { [int]$c } }

$infra = (C 'reserve_infra_error') + (C 'home_infra_error') + (C 'seat_read_infra_error') + (C 'login_failed')
$poolMax = if ($json.setup_data -and $json.setup_data.poolMax) { $json.setup_data.poolMax } else { '?' }
$thresholdText = if ($k6Exit -eq 0) { '통과' } elseif ($k6Exit -eq 99) { '미달' } else { "오류($k6Exit)" }

$reportPath = Join-Path $PSScriptRoot 'REPORT.md'
if (-not (Test-Path $reportPath)) {
    $header = @(
        '# 예약 오픈 날 시나리오 결과 비교'
        ''
        '`.\k6\run-open-day.ps1` 실행 1회 = 1줄. 시간 단위는 ms, 값은 p95 / max. 원본은 `k6/results/<실행명>-*`.'
        ''
        '- 시나리오: 학생들이 오픈 3분 전부터 로그인 → 1~3초마다 홈 새로고침(강의 목록 + 내 예약) → 오픈 시각에 동시에 새로고침 → 좌석 조회 → 예약 → 홈에서 내 좌석 확인'
        '- 10명은 같은 좌석(LT-001)을 노림 → 첫 시도 1명 성공 / 9명 실패 후 빈 좌석으로 재시도, 나머지는 서로 겹치지 않는 좌석'
        '- 판정 기준: 로그인 p95 < 1000, 오픈→좌석 확정 p95 < 3000, 예약 API p95 < 1000, 인프라 오류 0, DB 정합성 통과'
        ''
        '| 실행 | SQL 출력 | 풀 | 학생/좌석 | 로그인 | 오픈 전 새로고침(목록) | 오픈 순간 새로고침(목록) | 좌석 조회 | 예약 API | 오픈→좌석 확정 | 오픈→내 좌석 확인 | 풀 대기 최대 (오픈 전/후) | 획득 대기 최대 (오픈 전/후) | 락 대기 Δ | 10명 첫 시도 성공/실패 | 인프라 오류 | DB 정합성 | threshold |'
        '| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |'
    )
    [System.IO.File]::WriteAllText($reportPath, ($header -join "`n") + "`n", (New-Object System.Text.UTF8Encoding($false)))
}

function P($name) { "$(M $name 'p(95)') / $(M $name 'max')" }
$row = "| $ResultName | $SqlLabel | $poolMax | $Students/$Seats | " +
    "$(P 'http_req_duration{type:login}') | " +
    "$(P 'http_req_duration{type:home-list,phase:preopen}') | " +
    "$(P 'http_req_duration{type:home-list,phase:open}') | " +
    "$(P 'http_req_duration{type:seat-status}') | " +
    "$(P 'http_req_duration{type:reserve}') | " +
    "$(P 'time_to_seat_ms') | " +
    "$(P 'time_to_confirm_ms') | " +
    "$(M 'hikari_pending_preopen' 'max') / $(M 'hikari_pending_open' 'max') | " +
    "$(M 'hikari_acquire_max_ms_preopen' 'max') / $(M 'hikari_acquire_max_ms_open' 'max') | " +
    "${lockWaits}회 / ${lockTimeMs}ms | " +
    "$(C 'contested_first_success')/$(C 'contested_first_conflict') | $infra | $dbText | $thresholdText |"
[System.IO.File]::AppendAllText($reportPath, $row + "`n", (New-Object System.Text.UTF8Encoding($false)))
Write-Host "REPORT.md에 기록했습니다: $ResultName"

exit $k6Exit
