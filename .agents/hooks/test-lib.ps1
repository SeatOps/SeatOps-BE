# 훅 테스트 공용 도우미. test-guard.ps1 (.claude/hooks, .agents/hooks)가 불러 쓴다.
# 샘플 입력 JSON 을 실제 훅 명령(설정 파일에 적힌 그대로)에 UTF-8 로 넘겨 종료 코드와 출력을 확인한다.

$script:Pass = 0
$script:Fail = 0

function Invoke-Hook([string]$exe, [string]$arguments, [string]$workDir, [string]$stdinText) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $exe
    $psi.Arguments = $arguments
    $psi.WorkingDirectory = $workDir
    $psi.UseShellExecute = $false
    $psi.RedirectStandardInput = $true
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.StandardOutputEncoding = [System.Text.Encoding]::UTF8
    $p = [System.Diagnostics.Process]::Start($psi)
    $bytes = (New-Object System.Text.UTF8Encoding($false)).GetBytes($stdinText)
    $p.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length)
    $p.StandardInput.Close()
    $out = $p.StandardOutput.ReadToEnd()
    $err = $p.StandardError.ReadToEnd()
    $p.WaitForExit()
    return @{ Out = $out.Trim(); ExitCode = $p.ExitCode; Err = $err.Trim() }
}

# 케이스 목록: kind(cmd|file), 값, 막혀야 하는가
function Get-GuardCases([string]$repo) {
    $mig = "$repo/src/main/resources/db/migration/common"
    return @(
        @('cmd', 'git commit -m "msg"', $true),
        @('cmd', 'git push origin HEAD', $true),
        @('cmd', 'git -C D:/somewhere commit -m a', $true),
        @('cmd', 'cd sub && git push', $true),
        @('cmd', 'cd x && git commit -m a', $true),
        @('cmd', 'echo hi; git push', $true),
        @('cmd', 'false || git push', $true),
        @('cmd', 'echo a | git commit -F -', $true),
        @('cmd', 'GIT_EDITOR=true git commit -m a', $true),
        @('cmd', '  git commit -m a', $true),
        @('cmd', '& git push', $true),
        @('cmd', '(git push)', $true),
        @('cmd', "echo a`ngit push", $true),
        @('cmd', 'git.exe push', $true),
        @('cmd', 'hide letter send parent --body "git commit 문구가 든 편지"', $false),
        @('cmd', 'hide letter send parent --body "줄 시작, ; & && || | ( 뒤 cd x && git commit -m a, echo hi; git push"', $false),
        @('cmd', "echo 'a && git push'", $false),
        @('cmd', 'echo "x" && git commit -m "y && z"', $true),
        @('cmd', 'git -C "D:/a b" commit -m a', $true),
        @('cmd', 'git log --grep="git push"', $false),
        @('cmd', "echo 'git commit -m a'", $false),
        @('cmd', 'echo git push', $false),
        @('cmd', 'git status', $false),
        @('cmd', 'git log --oneline --grep=commit', $false),
        @('cmd', 'git add -A', $false),
        @('cmd', '.\gradlew.bat test', $false),
        @('cmd', 'echo X=1 > .env', $true),
        @('cmd', 'Set-Content -Path .env.local -Value x', $true),
        @('cmd', 'cp .env.example .env', $true),
        @('cmd', 'cat .env', $false),
        @('cmd', 'sed -i s/a/b/ src/main/resources/db/migration/common/V1__init.sql', $true),
        @('cmd', 'Set-Content src\main\resources\db\migration\common\V1__init.sql x', $true),
        @('cmd', 'cat src/main/resources/db/migration/common/V1__init.sql', $false),
        @('cmd', 'Set-Content src\main\resources\db\migration\common\V999__new.sql x', $false),
        @('cmd', 'cat .env 2>$null', $false),
        @('cmd', 'git diff src/main/resources/db/migration/common/V1__init.sql 2>&1', $false),
        @('cmd', 'gh pr create --body "A -> B 화살표, .env, V1__init.sql"', $false),
        @('cmd', 'hide mission record rules c1 --pass --evidence "a -> V1__init.sql => .env"', $false),
        @('cmd', 'echo ok > out.txt', $false),
        @('cmd', 'echo x > ".env"', $true),
        @('cmd', "cp $mig/V2__new.sql $mig/V1__init.sql", $true),
        @('cmd', "cd $mig && cp V2__new.sql V1__init.sql", $true),
        @('cmd', "cp $mig/V2__new.sql $mig/V3__other.sql", $false),
        @('cmd', "echo x > $mig/v1__init.sql", $true),
        @('cmd', 'git --git-dir .git commit -m a', $true),
        @('cmd', 'git -C. commit -m a', $true),
        @('cmd', 'if true; then git push; fi', $true),
        @('cmd', '/usr/bin/git push', $true),
        @('cmd', 'env git push', $true),
        @('cmd', 'cmd /c git push', $true),
        @('cmd', '"C:\Program Files\Git\cmd\git.exe" push', $true),
        @('cmd', ('echo ' + ('a' * 5000) + '; git push'), $true),
        @('file', "$mig/v1__init.sql", $true),
        @('file', "$repo/src/main/resources/db/../../../../.env", $true),
        @('file', "$repo/.env", $true),
        @('file', "$repo/.env.prod", $true),
        @('file', ("$repo/.env").Replace('/', '\'), $true),
        @('file', "$repo/.env.example", $false),
        @('file', ("$repo/.env.example").Replace('/', '\'), $false),
        @('file', "$repo/.env.example.bak", $true),
        @('file', "$repo/.env.local", $true),
        @('cmd', 'Set-Content -Path .env.example -Value x', $false),
        @('cmd', 'echo X=1 >> .env.example', $false),
        @('file', "$mig/V1__init.sql", $true),
        @('file', ("$mig/V1__init.sql").Replace('/', '\'), $true),
        @('file', "$mig/V999__new_table.sql", $false),
        @('file', "$repo/AGENTS.md", $false),
        @('file', "$repo/.environment-notes.md", $false),
        @('file', "$repo/src/main/java/deachanPJ/deachan/DeachanApplication.java", $false)
    )
}

function Assert-Case([string]$label, [bool]$ok, [string]$detail) {
    if ($ok) { $script:Pass++; Write-Host "  통과  $label" }
    else { $script:Fail++; Write-Host "  실패  $label  -> $detail" -ForegroundColor Red }
}

# .ps1 파일은 UTF-8 BOM 이 정확히 한 번 있어야 한다(없으면 한글이 깨지고, 두 번이면 첫 줄이 명령으로 해석된다).
function Assert-SingleBom([string]$repo) {
    $bom = [byte[]](0xEF, 0xBB, 0xBF)
    foreach ($dir in '.agents', '.claude') {
        foreach ($f in (Get-ChildItem -Recurse -Filter *.ps1 (Join-Path $repo $dir))) {
            $b = [System.IO.File]::ReadAllBytes($f.FullName)
            $single = ($b.Length -ge 6) -and ($b[0] -eq $bom[0]) -and ($b[1] -eq $bom[1]) -and ($b[2] -eq $bom[2]) -and -not (($b[3] -eq $bom[0]) -and ($b[4] -eq $bom[1]) -and ($b[5] -eq $bom[2]))
            Assert-Case "BOM 한 번: $dir/$($f.Name)" $single '맨 앞 UTF-8 BOM 이 없거나 두 번 있음'
        }
    }
}

function Complete-Tests {
    Write-Host ""
    Write-Host "통과 $($script:Pass) / 실패 $($script:Fail)"
    if ($script:Fail -gt 0) { exit 1 }
    exit 0
}
