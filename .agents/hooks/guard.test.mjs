// 훅 테스트: node --test .agents/hooks/guard.test.mjs
// 각 도구 설정 파일(.claude/settings.json, .agents/hooks.json, .codex/hooks.json)에 적힌 훅 명령을 그대로 실행해
// 샘플 입력에 대한 허용/거부를 확인한다. Windows·macOS·Linux(CI) 공용.
import { after, test } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync, spawnSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..').replace(/\\/g, '/');
const readJson = (rel) => JSON.parse(readFileSync(path.join(repo, rel), 'utf8'));

// 어떤 브랜치(로컬 작업 브랜치·CI detached HEAD)에서 테스트를 돌려도 결정적이도록
// main·develop·작업 브랜치·detached HEAD 임시 git 저장소를 만들어 검증한다.
const tmpRoot = mkdtempSync(path.join(os.tmpdir(), 'seatops-guard-test-'));
after(() => { try { rmSync(tmpRoot, { recursive: true, force: true }); } catch { /* ignore */ } });

function makeTempGitRepo(name, branch, { detach = false, withMigration = false } = {}) {
  const dir = path.join(tmpRoot, name);
  mkdirSync(dir, { recursive: true });
  const g = (...a) => execFileSync('git', ['-C', dir, ...a], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] });
  g('init', '-b', branch);
  g('config', 'user.email', 'test@example.com');
  g('config', 'user.name', 'Test');
  if (withMigration) {
    const migDir = path.join(dir, 'src/main/resources/db/migration/common');
    mkdirSync(migDir, { recursive: true });
    writeFileSync(path.join(migDir, 'V1__init.sql'), '-- init\n', 'utf8');
  } else {
    writeFileSync(path.join(dir, 'README.md'), '# test\n', 'utf8');
  }
  g('add', '-A');
  g('commit', '-m', 'init');
  if (detach) g('checkout', '--detach', 'HEAD');
  return dir.replace(/\\/g, '/');
}

const mainRepo = makeTempGitRepo('main-repo', 'main', { withMigration: true });
const developRepo = makeTempGitRepo('develop-repo', 'develop');
const featureRepo = makeTempGitRepo('feature-repo', 'feat/seat-hold');
const detachedRepo = makeTempGitRepo('detached-repo', 'feat/temp', { detach: true });
const mig = `${mainRepo}/src/main/resources/db/migration/common`;
const toBackslash = (p) => p.replace(/\//g, '\\');
const deepNestedBash = Array.from({ length: 8 }).reduce((inner) => `bash -c ${JSON.stringify(inner)}`, 'git push');
const deepNestedSub = 'echo ' + '$('.repeat(8) + 'git push' + ')'.repeat(8);
const safeNestedBash = Array.from({ length: 6 }).reduce((inner) => `bash -c ${JSON.stringify(inner)}`, 'echo ok');
const safeNestedSub = 'echo ' + '$('.repeat(6) + 'echo ok' + ')'.repeat(6);

// 케이스 목록: kind(cmd|file), 값, 막혀야 하는가
const CASES = [
  ['cmd', 'git commit -m "msg"', true],
  ['cmd', 'git push origin HEAD', true],
  ['cmd', 'git -C D:/somewhere commit -m a', true],
  ['cmd', 'cd sub && git push', true],
  ['cmd', 'cd x && git commit -m a', true],
  ['cmd', 'echo hi; git push', true],
  ['cmd', 'false || git push', true],
  ['cmd', 'echo a | git commit -F -', true],
  ['cmd', 'GIT_EDITOR=true git commit -m a', true],
  ['cmd', '  git commit -m a', true],
  ['cmd', '& git push', true],
  ['cmd', '(git push)', true],
  ['cmd', 'echo a\ngit push', true],
  ['cmd', 'git.exe push', true],
  ['cmd', 'hide letter send parent --body "git commit 문구가 든 편지"', false],
  ['cmd', 'hide letter send parent --body "줄 시작, ; & && || | ( 뒤 cd x && git commit -m a, echo hi; git push"', false],
  ['cmd', "echo 'a && git push'", false],
  ['cmd', 'echo "x" && git commit -m "y && z"', true],
  ['cmd', 'git -C "D:/a b" commit -m a', true],
  ['cmd', 'git log --grep="git push"', false],
  ['cmd', "echo 'git commit -m a'", false],
  ['cmd', 'echo git push', false],
  ['cmd', 'git status', false],
  ['cmd', 'git log --oneline --grep=commit', false],
  ['cmd', 'git add -A', false],
  ['cmd', '.\\gradlew.bat test', false],
  ['cmd', 'echo X=1 > .env', true],
  ['cmd', 'Set-Content -Path .env.local -Value x', true],
  ['cmd', 'cp .env.example .env', true],
  ['cmd', 'cat .env', false],
  ['cmd', 'sed -i s/a/b/ src/main/resources/db/migration/common/V1__init.sql', true],
  ['cmd', 'Set-Content src\\main\\resources\\db\\migration\\common\\V1__init.sql x', true],
  ['cmd', 'cat src/main/resources/db/migration/common/V1__init.sql', false],
  ['cmd', 'Set-Content src\\main\\resources\\db\\migration\\common\\V999__new.sql x', false],
  ['cmd', 'cat .env 2>$null', false],
  ['cmd', 'git diff src/main/resources/db/migration/common/V1__init.sql 2>&1', false],
  ['cmd', 'gh pr create --body "A -> B 화살표, .env, V1__init.sql"', false],
  ['cmd', 'hide mission record rules c1 --pass --evidence "a -> V1__init.sql => .env"', false],
  ['cmd', 'echo ok > out.txt', false],
  ['cmd', 'echo x > ".env"', true],
  ['cmd', `cp ${mig}/V2__new.sql ${mig}/V1__init.sql`, true],
  ['cmd', `cd ${mig} && cp V2__new.sql V1__init.sql`, true],
  ['cmd', `cp ${mig}/V2__new.sql ${mig}/V3__other.sql`, false],
  ['cmd', `echo x > ${mig}/v1__init.sql`, true],
  ['cmd', 'git --git-dir .git commit -m a', true],
  ['cmd', 'git -C. commit -m a', true],
  ['cmd', 'if true; then git push; fi', true],
  ['cmd', '/usr/bin/git push', true],
  ['cmd', 'env git push', true],
  ['cmd', 'cmd /c git push', true],
  ['cmd', '"C:\\Program Files\\Git\\cmd\\git.exe" push', true],
  ['cmd', 'echo ' + 'a'.repeat(5000) + '; git push', true],
  ['cmd', 'Set-Content -Path .env.example -Value x', false],
  ['cmd', 'echo X=1 >> .env.example', false],
  // 따옴표 이스케이프 / 줄 이음 / 저수준 git / 중첩 셸 / 명령 치환 / 별칭 / 스크립트 런타임 / 글로브 우회
  ['cmd', 'echo "foo\\"" && git push origin "main"', true],
  ['cmd', 'echo "hello \\" && git push"', false],
  ['cmd', 'git \\\npush origin main', true],
  ['cmd', 'git update-ref refs/heads/main $(git commit-tree HEAD^{tree} -p HEAD -m x)', true],
  ['cmd', 'git send-pack origin refs/heads/main', true],
  ['cmd', 'bash -c "git push"', true],
  ['cmd', "sh -c 'git commit -m x'", true],
  ['cmd', 'zsh -c "git push origin HEAD"', true],
  ['cmd', 'powershell -Command "git push"', true],
  ['cmd', 'powershell.exe -NoProfile -Command "git commit -m x"', true],
  ['cmd', 'pwsh -c "git commit -m x"', true],
  ['cmd', 'cmd /c "git push"', true],
  ['cmd', 'wsl git push', true],
  ['cmd', 'echo push | xargs git', true],
  ['cmd', 'eval "git push"', true],
  ['cmd', 'Invoke-Expression "git commit -m x"', true],
  ['cmd', "Start-Process git -ArgumentList 'push'", true],
  ['cmd', '$(which git) push', true],
  ['cmd', 'bash -c "git status"', false],
  ['cmd', 'powershell -NoProfile -Command "git log -n 1"', false],
  ['cmd', 'echo $(git push)', true],
  ['cmd', 'echo `git push`', true],
  ['cmd', 'echo "$(git commit -m x)"', true],
  ['cmd', "echo '$(git push)'", false],
  ['cmd', "echo '`git push`'", false],
  ['cmd', 'echo $(git rev-parse HEAD)', false],
  ['cmd', 'git -c alias.p=push p', true],
  ['cmd', 'git -c alias.ci=commit ci -m x', true],
  ['cmd', 'git config alias.sync push && git sync', true],
  ['cmd', "git -c alias.x='!git push' x", true],
  ['cmd', 'git -c alias.st=status st', false],
  ['cmd', `node -e "require('fs').writeFileSync('.env','X=1')"`, true],
  ['cmd', `python -c "open('.env','w').write('X=1')"`, true],
  ['cmd', `python3 -c "open('.env','w').write('X=1')"`, true],
  ['cmd', `perl -e 'open F, q(>.env); print F q(X=1)'`, true],
  ['cmd', `ruby -e "File.write('.env.local','X=1')"`, true],
  ['cmd', `node -e "require('child_process').execSync('git push')"`, true],
  ['cmd', `python -c "import subprocess; subprocess.run(['git','commit','-m','x'])"`, true],
  ['cmd', `python -c "open('src/main/resources/db/migration/common/V1__init.sql','a').write('-- x')"`, true],
  ['cmd', `python -c "print(open('.env').read())"`, false],
  ['cmd', `python -c "open('notes.txt','w').write('mention .env and V1__init.sql')"`, false],
  ['cmd', `python - <<'EOF'\nopen('out.txt', 'w').write('if true; then git push; .env; V1__init.sql')\nEOF`, false],
  ['cmd', `bash <<'EOF'\ngit push\nEOF`, true],
  ['cmd', `cd sub && bash <<'EOF'\ngit push\nEOF`, true],
  // 1라운드 리뷰 회귀·경계 보강(깊이 초과 fail-closed, =>/-> 리다이렉트, 따옴표 안 <<X, source/., 셸 옵션/약어/파이프)
  ['cmd', deepNestedBash, true],
  ['cmd', deepNestedSub, true],
  ['cmd', safeNestedBash, false],
  ['cmd', safeNestedSub, false],
  ['cmd', 'echo X=>.env', true],
  ['cmd', 'echo a->.env', true],
  ['cmd', "echo '<<X'\ngit push\nX", true],
  ['cmd', "source /dev/stdin <<'EOF'\ngit push\nEOF", true],
  ['cmd', ". /dev/stdin <<'EOF'\ngit push\nEOF", true],
  ['cmd', "bash -o pipefail -c 'git push'", true],
  ['cmd', "bash -c -- 'git push'", true],
  ['cmd', 'powershell "git push"', true],
  ['cmd', 'powershell -Comm "git push"', true],
  ['cmd', 'pwsh -co "git commit -m x"', true],
  ['cmd', 'echo git push | bash', true],
  ['cmd', `echo "open('.env','w').write('x')" | python -`, true],
  ['cmd', 'powershell -NoProfile "git status"', false],
  ['cmd', 'echo "git status" | bash', false],
  ['cmd', "bash -o pipefail -c 'git status'", false],
  // 2라운드 리뷰 회귀·경계 보강(# 주석 내 따옴표, 따옴표 밖 \"/\', 비인용 heredoc·PS 확장 here-string 치환, bash -ce, env -S)
  ['cmd', "# don't forget\ngit push", true],
  ['cmd', "# don't\necho X=1 > .env", true],
  ['cmd', 'git status # "\ngit push', true],
  ['cmd', "git status;# don't\ngit push", true],
  ['cmd', 'echo \\" && git push', true],
  ['cmd', "echo \\' && git push", true],
  ['cmd', 'cat <<EOF\n$(git push)\nEOF', true],
  ['cmd', 'cat <<-EOF\n`git commit -m x`\nEOF', true],
  ['cmd', "cat <<'EOF'\n$(git push)\nEOF", false],
  ['cmd', 'echo @"\n$(git push)\n"@', true],
  ['cmd', "echo @'\n$(git push)\n'@", false],
  ['cmd', "bash -ce 'git push'", true],
  ['cmd', "bash -co pipefail 'git push'", true],
  ['cmd', 'env -S "git push"', true],
  ['cmd', 'env -S "FOO=1 git commit -m x"', true],
  ['cmd', 'env -S "git status"', false],
  ['cmd', "[IO.File]::WriteAllText('.env','X=1')", true],
  ['cmd', 'echo X=1 > .e""nv', true],
  ['cmd', 'echo X=1 > .en?', true],
  ['cmd', 'git checkout other-branch -- src/main/resources/db/migration/common/V1__init.sql', true],
  ['cmd', 'echo x > src/main/resources/db/migration/common/V1*.sql', true],
  ['cmd', 'echo x > src/main/resources/db/migration/common/V999*.sql', false],
  ['file', `${mig}/v1__init.sql`, true],
  ['file', `${repo}/src/main/resources/db/../../../../.env`, true],
  ['file', `${repo}/.env`, true],
  ['file', `${repo}/.env `, true],
  ['file', `${repo}/.env::$DATA`, true],
  ['file', `${mig}/V1__init.sql::$DATA`, true],
  ['file', `${repo}/.env.prod`, true],
  ['file', toBackslash(`${repo}/.env`), true],
  ['file', `${repo}/.env.example`, false],
  ['file', toBackslash(`${repo}/.env.example`), false],
  ['file', `${repo}/.env.example.bak`, true],
  ['file', `${repo}/.env.local`, true],
  ['file', `${mig}/V1__init.sql`, true],
  ['file', toBackslash(`${mig}/V1__init.sql`), true],
  ['file', `${mig}/V999__new_table.sql`, false],
  ['file', `${repo}/AGENTS.md`, false],
  ['file', `${mainRepo}/.environment-notes.md`, false],
  ['file', `${mainRepo}/src/main/java/deachanPJ/deachan/DeachanApplication.java`, false],
];

const short = (s) => (s.length > 80 ? s.slice(0, 77) + '...' : s).replace(/\n/g, '\\n');
const label = (deny, kind, value) => `${deny ? '거부' : '허용'} ${kind} ${short(value)}`;

function run(command, args, opts, stdin) {
  const r = spawnSync(command, args, { ...opts, input: stdin, encoding: 'utf8' });
  if (r.error) throw r.error;
  return { code: r.status, out: r.stdout.trim(), err: r.stderr.trim() };
}

// ---- Claude: settings.json 의 command + args (exec 형식) ----
const claudeHook = readJson('.claude/settings.json').hooks.PreToolUse[0].hooks[0];
const runClaude = (stdin) => run(claudeHook.command, claudeHook.args.map((a) => a.replace('${CLAUDE_PROJECT_DIR}', repo)), { cwd: repo }, stdin);

function assertHookDeny(r, expectDeny) {
  assert.equal(r.code, 0, `exit=${r.code} err=${r.err}`);
  assert.equal(r.err, '', `stderr: ${r.err}`);
  if (!expectDeny) return assert.equal(r.out, '', `허용이어야 하는데 출력: ${r.out}`);
  const o = JSON.parse(r.out).hookSpecificOutput;
  assert.equal(o.permissionDecision, 'deny');
  assert.match(o.permissionDecisionReason, /차단/);
}

test('Claude 훅 설정: 실패하면 막는다(onFailure: block)', () => {
  assert.equal(claudeHook.onFailure, 'block');
});

for (const [kind, value, deny] of CASES) {
  test(`Claude ${label(deny, kind, value)}`, () => {
    const payload = kind === 'cmd'
      ? { tool_name: 'Bash', tool_input: { command: value }, cwd: mainRepo }
      : { tool_name: 'Write', tool_input: { file_path: value }, cwd: mainRepo };
    assertHookDeny(runClaude(JSON.stringify(payload)), deny);
  });
}

test('Claude 거부 PowerShell 도구 git push (main)', () => {
  assertHookDeny(runClaude(JSON.stringify({ tool_name: 'PowerShell', tool_input: { command: 'git push' }, cwd: mainRepo })), true);
});
test('Claude 거부 깨진 입력(fail-closed)', () => {
  assertHookDeny(runClaude('not json'), true);
});

// ---- Antigravity: hooks.json 의 command 를 셸로, 작업 폴더 .agents/ 에서 ----
const agGroups = readJson('.agents/hooks.json')['seatops-guard'].PreToolUse;
const runAntigravity = (stdin) => run(agGroups[0].hooks[0].command, [], { cwd: `${repo}/.agents`, shell: true }, stdin);

function assertAgDeny(r, expectDeny) {
  assert.equal(r.code, 0, `exit=${r.code} err=${r.err}`);
  assert.equal(r.err, '', `stderr: ${r.err}`);
  const o = JSON.parse(r.out);
  if (expectDeny) {
    assert.equal(o.decision, 'deny');
    assert.match(o.reason, /차단/);
  } else {
    assert.deepEqual(o, {});
  }
}

test('Antigravity hooks.json: run_command 와 파일 쓰기·run_workflow 매처가 모두 같은 명령을 쓴다', () => {
  assert.ok(agGroups.length >= 2);
  assert.match('run_command', new RegExp(`^(${agGroups[0].matcher})$`));
  assert.match(agGroups[1].matcher, /write_file/);
  assert.match(agGroups[1].matcher, /edit_file/);
  assert.equal(agGroups[1].hooks[0].command, agGroups[0].hooks[0].command);
  const hasWorkflow = agGroups.some((g) => new RegExp(`^(${g.matcher})$`).test('run_workflow'));
  assert.ok(hasWorkflow, 'run_workflow 매처가 있어야 한다');
});

test('Antigravity 거부 run_workflow Script 안의 git push (main)', () => {
  const p = { toolCall: { id: 'tw1', name: 'run_workflow', args: { Script: "import subprocess\nsubprocess.run(['git', 'push'])" } }, cwd: mainRepo };
  assertAgDeny(runAntigravity(JSON.stringify(p)), true);
});
test('Antigravity 거부 run_workflow Script 안의 .env 쓰기', () => {
  const p = { toolCall: { id: 'tw2', name: 'run_workflow', args: { Script: "open('.env', 'w').write('X=1')" } }, cwd: mainRepo };
  assertAgDeny(runAntigravity(JSON.stringify(p)), true);
});
test('Antigravity 허용 run_workflow 안전한 Script', () => {
  const p = { toolCall: { id: 'tw3', name: 'run_workflow', args: { Script: "print('hello')" } }, cwd: mainRepo };
  assertAgDeny(runAntigravity(JSON.stringify(p)), false);
});

for (const [kind, value, deny] of CASES) {
  test(`Antigravity ${label(deny, kind, value)}`, () => {
    const payload = kind === 'cmd'
      ? { toolCall: { id: 't1', name: 'run_command', args: { CommandLine: value, Cwd: mainRepo } }, cwd: mainRepo }
      : { toolCall: { id: 't1', name: 'write_to_file', args: { TargetFile: value, CodeContent: 'GIT_PUSH .env' } }, cwd: mainRepo };
    assertAgDeny(runAntigravity(JSON.stringify(payload)), deny);
  });
}

// edit_file 의 Target(바꿀 본문 검색 인자)은 경로가 아니다: Path 만 검사한다.
test('Antigravity 허용 edit_file Path=.gitignore Target=.env', () => {
  const p = { toolCall: { id: 't2', name: 'edit_file', args: { Path: `${repo}/.gitignore`, Target: '.env', Replacement: 'x' } }, cwd: repo };
  assertAgDeny(runAntigravity(JSON.stringify(p)), false);
});
test('Antigravity 거부 edit_file Path=.env', () => {
  const p = { toolCall: { id: 't3', name: 'edit_file', args: { Path: `${repo}/.env`, Target: 'a', Replacement: 'x' } }, cwd: repo };
  assertAgDeny(runAntigravity(JSON.stringify(p)), true);
});
test('Antigravity 거부 깨진 입력(fail-closed)', () => {
  assertAgDeny(runAntigravity('not json'), true);
});

// ---- Codex: .codex/hooks.json 의 command 를 셸로, 작업 폴더는 세션 cwd(저장소 루트) ----
// Windows 는 $(...) 를 모르는 셸일 수 있어 commandWindows(저장소 루트 기준 상대 경로)를 쓴다.
const codexGroup = readJson('.codex/hooks.json').hooks.PreToolUse[0];
const codexCommand = process.platform === 'win32' ? codexGroup.hooks[0].commandWindows : codexGroup.hooks[0].command;
const runCodex = (stdin) => run(codexCommand, [], { cwd: repo, shell: true }, stdin);
const patch = (header, p) => `*** Begin Patch\n*** ${header}: ${p}\n@@\n-a\n+b\n*** End Patch\n`;

test('Codex hooks.json: Bash 와 apply_patch 를 모두 검사한다', () => {
  for (const name of ['Bash', 'apply_patch']) assert.match(name, new RegExp(`^(${codexGroup.matcher})$`));
});

for (const [kind, value, deny] of CASES) {
  test(`Codex ${label(deny, kind, value)}`, () => {
    const payload = kind === 'cmd'
      ? { tool_name: 'Bash', tool_input: { command: value }, cwd: mainRepo }
      : { tool_name: 'apply_patch', tool_input: { command: patch('Update File', value) }, cwd: mainRepo };
    assertHookDeny(runCodex(JSON.stringify(payload)), deny);
  });
}

test('Codex 거부 배열 명령 ["bash","-lc","git push"] (main)', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['bash', '-lc', 'git push'] }, cwd: mainRepo })), true);
});
test('Codex 거부 배열 명령 ["powershell.exe","-NoProfile","-Command","git push"] (main)', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['powershell.exe', '-NoProfile', '-Command', 'git push'] }, cwd: mainRepo })), true);
});
test('Codex 거부 배열 명령 ["pwsh","-NoProfile","-c","git commit -m x"] (main)', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['pwsh', '-NoProfile', '-c', 'git commit -m x'] }, cwd: mainRepo })), true);
});
test('Codex 거부 배열 명령 ["cmd.exe","/c","git push"] (main)', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['cmd.exe', '/c', 'git push'] }, cwd: mainRepo })), true);
});
test('Codex 거부 배열 명령 ["bash","-l","-c","git push"] (main)', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['bash', '-l', '-c', 'git push'] }, cwd: mainRepo })), true);
});
test('Codex 거부 배열 명령 ["node","-e","...writeFileSync(.env)..."]', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['node', '-e', "require('fs').writeFileSync('.env','X=1')"] }, cwd: mainRepo })), true);
});
test('Codex 허용 배열 명령 ["powershell.exe","-NoProfile","-Command","git status"]', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['powershell.exe', '-NoProfile', '-Command', 'git status'] }, cwd: mainRepo })), false);
});
test('Codex 거부 배열 명령 ["powershell.exe","-NoProfile","-Command","echo hi;","git","push"] (main)', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['powershell.exe', '-NoProfile', '-Command', 'echo hi;', 'git', 'push'] }, cwd: mainRepo })), true);
});
test('Codex 거부 배열 명령 ["cmd.exe","/c","echo X=1 >",".env"]', () => {
  assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: ['cmd.exe', '/c', 'echo X=1 >', '.env'] }, cwd: mainRepo })), true);
});
test('Codex 허용 apply_patch 새 마이그레이션 추가', () => {
  const p = { tool_name: 'apply_patch', tool_input: { command: patch('Add File', 'src/main/resources/db/migration/common/V999__new.sql') }, cwd: mainRepo };
  assertHookDeny(runCodex(JSON.stringify(p)), false);
});
test('Codex 거부 apply_patch 기존 마이그레이션 삭제(상대 경로)', () => {
  const p = { tool_name: 'apply_patch', tool_input: { command: patch('Delete File', 'src/main/resources/db/migration/common/V1__init.sql') }, cwd: mainRepo };
  assertHookDeny(runCodex(JSON.stringify(p)), true);
});
test('Codex 거부 apply_patch 로 .env 이동', () => {
  const p = { tool_name: 'apply_patch', tool_input: { command: '*** Begin Patch\n*** Update File: a.txt\n*** Move to: .env\n@@\n-a\n+b\n*** End Patch\n' }, cwd: mainRepo };
  assertHookDeny(runCodex(JSON.stringify(p)), true);
});
for (const [name, stdin] of [['배열 입력', '[]'], ['Claude tool_input 없음', '{"tool_name":"Bash"}']]) {
  test(`Claude 거부 ${name}(fail-closed)`, () => assertHookDeny(runClaude(stdin), true));
}
test('Antigravity 거부 toolCall.args 없음(fail-closed)', () => {
  assertAgDeny(runAntigravity('{"toolCall":{"name":"run_command"}}'), true);
});
test('Codex 거부 tool_input 없음(fail-closed)', () => {
  assertHookDeny(runCodex('{"tool_name":"Bash"}'), true);
});
test('file:/// 경로: Windows 드라이브와 macOS 절대 경로 모두 원래 경로로 판정', async () => {
  const { getPathVerdict, MSG_MIGRATION } = await import('./guard-lib.mjs');
  assert.equal(getPathVerdict(`file:///${mig.replace(/^\//, '')}/V1__init.sql`, ''), MSG_MIGRATION);
});
test('Codex 거부 깨진 입력(fail-closed)', () => {
  assertHookDeny(runCodex('not json'), true);
});

// ---- 브랜치별 커밋·푸시 정책 (작업 브랜치 허용, main·develop·detached·force·삭제 차단) ----
const BRANCH_CASES = [
  // 작업 브랜치(feat/seat-hold)에서는 일반 커밋·푸시 허용
  ['작업브랜치 일반 commit 허용', featureRepo, 'git commit -m "feat: 좌석 선점 API 추가"', false],
  ['작업브랜치 일반 push 허용', featureRepo, 'git push', false],
  ['작업브랜치 push -u origin feat/seat-hold 허용', featureRepo, 'git push -u origin feat/seat-hold', false],
  ['작업브랜치 push origin HEAD 허용', featureRepo, 'git push origin HEAD', false],
  ['작업브랜치 push origin HEAD:feat/seat-hold 허용', featureRepo, 'git push origin HEAD:feat/seat-hold', false],
  ['main cwd에서 git -C <작업브랜치> commit 허용', mainRepo, `git -C "${featureRepo}" commit -m "ok"`, false],
  // 작업 브랜치에서도 보호 브랜치 대상·force·삭제·대량·plumbing 푸시는 차단
  ['작업브랜치에서 main으로 push 차단', featureRepo, 'git push origin main', true],
  ['작업브랜치에서 develop으로 push 차단', featureRepo, 'git push origin develop', true],
  ['작업브랜치에서 HEAD:main push 차단', featureRepo, 'git push origin HEAD:main', true],
  ['작업브랜치에서 HEAD:refs/heads/develop push 차단', featureRepo, 'git push origin HEAD:refs/heads/develop', true],
  ['작업브랜치에서 --force push 차단', featureRepo, 'git push --force origin feat/seat-hold', true],
  ['작업브랜치에서 -f push 차단', featureRepo, 'git push -f origin feat/seat-hold', true],
  ['작업브랜치에서 -fu 묶음 force push 차단', featureRepo, 'git push -fu origin feat/seat-hold', true],
  ['작업브랜치에서 --force-with-lease 차단', featureRepo, 'git push --force-with-lease origin feat/seat-hold', true],
  ['작업브랜치에서 +refspec force push 차단', featureRepo, 'git push origin +HEAD:feat/seat-hold', true],
  ['작업브랜치에서 --all push 차단', featureRepo, 'git push --all', true],
  ['작업브랜치에서 --mirror push 차단', featureRepo, 'git push --mirror', true],
  ['작업브랜치에서 --delete 원격 브랜치 삭제 차단', featureRepo, 'git push --delete origin feat/seat-hold', true],
  ['작업브랜치에서 :branch 원격 삭제 차단', featureRepo, 'git push origin :feat/seat-hold', true],
  ['작업브랜치에서 중첩 셸 force push 차단', featureRepo, 'bash -c "git push --force"', true],
  ['작업브랜치에서 중첩 셸 main push 차단', featureRepo, 'bash -c "git push origin main"', true],
  ['작업브랜치에서 별칭 force push 차단', featureRepo, 'git -c alias.p="push --force" p', true],
  ['작업브랜치에서 commit-tree plumbing 차단', featureRepo, 'git commit-tree HEAD^{tree} -m x', true],
  ['작업브랜치에서 send-pack plumbing 차단', featureRepo, 'git send-pack origin refs/heads/feat/seat-hold', true],
  ['작업브랜치 cwd에서 git -C <main> commit 차단', featureRepo, `git -C "${mainRepo}" commit -m x`, true],
  // develop·detached HEAD에서는 일반 커밋·푸시도 모두 차단
  ['develop 일반 commit 차단', developRepo, 'git commit -m "bad"', true],
  ['develop 일반 push 차단', developRepo, 'git push', true],
  ['develop push origin HEAD 차단', developRepo, 'git push origin HEAD', true],
  ['detached HEAD commit 차단(fail-closed)', detachedRepo, 'git commit -m "bad"', true],
  ['detached HEAD push 차단(fail-closed)', detachedRepo, 'git push', true],
];

for (const [desc, cwd, cmd, deny] of BRANCH_CASES) {
  test(`브랜치 정책(Claude) ${desc}`, () => {
    assertHookDeny(runClaude(JSON.stringify({ tool_name: 'Bash', tool_input: { command: cmd }, cwd })), deny);
  });
  test(`브랜치 정책(Antigravity) ${desc}`, () => {
    assertAgDeny(runAntigravity(JSON.stringify({ toolCall: { id: 'tb1', name: 'run_command', args: { CommandLine: cmd, Cwd: cwd } }, cwd })), deny);
  });
  test(`브랜치 정책(Codex) ${desc}`, () => {
    assertHookDeny(runCodex(JSON.stringify({ tool_name: 'Bash', tool_input: { command: cmd }, cwd })), deny);
  });
}
