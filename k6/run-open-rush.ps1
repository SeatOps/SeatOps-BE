<#
  "예약 오픈 순간" 실험을 한 번에 실행합니다.
    1) InnoDB 락 지표 기록 (전)
    2) LT 강의 예약 비우고 OpenDelaySec 뒤 오픈으로 리셋
    3) k6 05-reservation-open-rush 실행
    4) InnoDB 락 지표 기록 (후)

  예)
    .\k6\run-open-rush.ps1                       # 학생 50명
    .\k6\run-open-rush.ps1 -RushVus 100          # 학생 100명
    .\k6\run-open-rush.ps1 -RushVus 200 -ResultName open-rush-200vu-after-fix

  전제: 앱이 local 프로필로 떠 있고, seed.sql을 한 번 실행해둔 상태.
  좌석 수를 바꾸려면 먼저 .\k6\seed\run-sql.ps1 seed.sql -SeatCount 120
#>
param(
    [int]$RushVus = 50,
    [int]$OpenDelaySec = 60,
    [string]$ResultName = ''
)

$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $projectRoot

if (-not $ResultName) {
    $ResultName = "open-rush-${RushVus}vu-" + (Get-Date -Format 'MMdd-HHmm')
}
$resultDir = Join-Path $projectRoot 'k6\results'
New-Item -ItemType Directory -Force $resultDir | Out-Null

Write-Host "== [1/4] InnoDB 락 지표 (전)" -ForegroundColor Cyan
$before = & (Join-Path $PSScriptRoot 'seed\run-sql.ps1') lock-stats.sql
$before | Out-File -Encoding utf8 (Join-Path $resultDir "$ResultName-lockstats-before.txt")
$before

Write-Host "== [2/4] 예약 비우고 ${OpenDelaySec}초 뒤 오픈으로 리셋" -ForegroundColor Cyan
& (Join-Path $PSScriptRoot 'seed\run-sql.ps1') reset-open.sql -OpenDelaySec $OpenDelaySec

Write-Host "== [3/4] k6 실행 (학생 ${RushVus}명, 결과: $ResultName)" -ForegroundColor Cyan
$env:RUSH_VUS = "$RushVus"
$env:RESULT_NAME = $ResultName
# k6는 경고/threshold 실패 로그를 stderr로 낸다. 5.1에서 'Stop'이면 그 한 줄로 스크립트가 중단되므로
# k6 실행 구간만 Continue로 둔다. 성공/실패 판단은 exit code로 한다.
$ErrorActionPreference = 'Continue'
try {
    k6 run (Join-Path $PSScriptRoot 'scripts\05-reservation-open-rush.js') 2>&1 | ForEach-Object { "$_" }
    $k6Exit = $LASTEXITCODE
}
finally {
    $ErrorActionPreference = 'Stop'
    Remove-Item Env:RUSH_VUS, Env:RESULT_NAME -ErrorAction SilentlyContinue
}

Write-Host "== [4/4] InnoDB 락 지표 (후)" -ForegroundColor Cyan
$after = & (Join-Path $PSScriptRoot 'seed\run-sql.ps1') lock-stats.sql
$after | Out-File -Encoding utf8 (Join-Path $resultDir "$ResultName-lockstats-after.txt")
$after

# k6는 threshold를 하나라도 못 넘으면 exit 99를 낸다. 개선 전 측정에서는 정상적인 결과일 수 있다.
if ($k6Exit -eq 99) {
    Write-Host "threshold 미달 (개선 목표 대비). 결과: k6\results\$ResultName-summary.md" -ForegroundColor Yellow
}
exit $k6Exit
