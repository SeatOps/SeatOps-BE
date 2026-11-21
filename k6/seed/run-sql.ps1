<#
  로컬 seatops_db에 k6용 SQL을 실행합니다. (.env의 LOCAL_DB_USERNAME / LOCAL_DB_PASSWORD 사용)

  예)
    .\k6\seed\run-sql.ps1 seed.sql                            # LT 데이터 전체 재생성 (즉시 오픈)
    .\k6\seed\run-sql.ps1 seed.sql -SeatCount 120             # 좌석 수를 바꿔서 재생성
    .\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 60     # 예약 비우고 60초 뒤 오픈으로 재설정
    .\k6\seed\run-sql.ps1 lock-stats.sql                      # InnoDB 락 대기 누적 지표

  필요: MySQL Shell(mysqlsh)이 PATH에 있어야 합니다.
#>
param(
    [Parameter(Mandatory = $true)][string]$SqlFile,
    [int]$OpenDelaySec = 0,
    [int]$SeatCount = 60,
    [int]$UserCount = 300
)

$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$sqlPath = if (Test-Path $SqlFile) { (Resolve-Path $SqlFile).Path } else { Join-Path $PSScriptRoot $SqlFile }
if (-not (Test-Path $sqlPath)) { throw "SQL 파일을 찾을 수 없습니다: $SqlFile" }

$envValues = @{}
Get-Content (Join-Path $projectRoot '.env') -Encoding UTF8 | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        $envValues[$Matches[1]] = $Matches[2].Trim()
    }
}
$dbUser = $envValues['LOCAL_DB_USERNAME']
$dbPassword = $envValues['LOCAL_DB_PASSWORD']
if (-not $dbUser -or -not $dbPassword) { throw '.env에 LOCAL_DB_USERNAME / LOCAL_DB_PASSWORD 값이 없습니다.' }

# mysqlsh에는 SQL 파일로 세션 변수를 넘기는 옵션이 없어서, SET 구문을 앞에 붙인 임시 파일로 실행한다.
$header = "SET @OPEN_DELAY_SEC = $OpenDelaySec; SET @SEAT_COUNT = $SeatCount; SET @USER_COUNT = $UserCount;`n"
$body = [System.IO.File]::ReadAllText($sqlPath, [System.Text.Encoding]::UTF8)
$tmp = Join-Path $env:TEMP ("k6-sql-" + [guid]::NewGuid().ToString() + ".sql")
[System.IO.File]::WriteAllText($tmp, $header + $body, (New-Object System.Text.UTF8Encoding($false)))

try {
    # Windows PowerShell 5.1은 stdin 파이프에 CRLF를 붙여 --passwords-from-stdin이 인증에 실패한다.
    # 로컬 전용 DB라 인자로 넘긴다 (mysqlsh가 출력하는 "password on the command line" 경고는 무시해도 됨).
    # 5.1에서는 네이티브 프로그램의 stderr가 에러 레코드로 바뀌어 'Stop' 설정 시 경고만으로도 중단되므로,
    # 실행 구간만 Continue로 두고 경고 한 줄은 걸러낸다. 실제 실패 여부는 exit code로 판단한다.
    $ErrorActionPreference = 'Continue'
    mysqlsh --sql --uri "$dbUser@localhost:3306/seatops_db" --password="$dbPassword" --file $tmp 2>&1 |
        ForEach-Object {
            if ($_ -is [System.Management.Automation.ErrorRecord]) {
                if ($_.ToString() -notmatch 'password on the command line') { Write-Host $_.ToString() -ForegroundColor Red }
            }
            else { $_ }
        }
    $exitCode = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($exitCode -ne 0) { throw "mysqlsh 실행 실패 (exit $exitCode)" }
}
finally {
    Remove-Item $tmp -ErrorAction SilentlyContinue
}
