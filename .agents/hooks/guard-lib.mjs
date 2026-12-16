// SeatOps AI 차단 훅 공용 판정 함수 (도구 중립, Node 18 이상, 외부 패키지 없음)
// 진입점 guard.mjs 가 Claude·Antigravity·Codex 입력을 풀어 이 함수들에 넘긴다.
// 차단 대상: AI의 git commit/push, .env* 쓰기(.env.example 제외), 이미 git에 있는 db/migration 하위 V*.sql 수정.
// 새 V*.sql 파일 만들기와 그 밖의 파일 수정은 막지 않는다.
// 문자열은 모두 \ 를 / 로 바꾼 뒤 비교한다.
import { execFileSync } from 'node:child_process';
import { existsSync, realpathSync, statSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));

export const MSG_GIT = '차단: AI는 git commit / git push 를 실행할 수 없습니다. 변경 내용과 커밋 메시지 초안만 사람에게 알려 주세요. 커밋·푸시는 사람이 diff를 확인한 뒤 직접 합니다.';
export const MSG_ENV = '차단: .env* 파일(.env.example 제외)은 AI가 쓰거나 고칠 수 없습니다(비밀 값 보호). 필요한 변경 내용을 사람에게 알려 주세요.';
export const MSG_MIGRATION = '차단: 이미 git에 있는 Flyway 마이그레이션(db/migration 하위 V*.sql)은 수정할 수 없습니다. 변경이 필요하면 새 버전 번호의 V 파일을 추가하세요.';
export const MSG_BAD_INPUT = '차단: 훅이 입력을 읽지 못해 안전을 확인할 수 없습니다. 같은 작업을 다시 시도하고, 계속 막히면 사람에게 알려 주세요.';

// 실제로 실행되는 git [전역옵션...] commit|push 만 잡는다 (따옴표를 비운 문장에 적용).
// 명령 위치 = 줄 시작, 또는 ; & && | || ( { 뒤. 그 앞의 공백, VAR=값 대입, 셸 키워드(then, do, env, sudo, cmd /c ...)는 허용한다.
// 경로가 붙은 git(/usr/bin/git)과 값을 따로 받는 전역옵션(--git-dir .git, -C .)도 본다.
// 따옴표 안 문자열이나 다른 명령의 인자(echo git push, --grep="git push")에 든 표현은 막지 않는다.
const GIT_PATTERN = /(^|[;&|({])[ \t]*(?:(?:then|do|else|elif|if|while|until|time|exec|command|nohup|sudo|env|call|!)[ \t]+|cmd(?:\.exe)?[ \t]+\/\w[ \t]+|\w+=\S*[ \t]+)*(?:\S*\/)?git(\.exe)?\s+(?:(?:-C\s*\S+|-c\s*\S+|--(?:git-dir|work-tree|namespace|exec-path|config-env|super-prefix)(?:=\S+|\s+\S+)|--[\w-]+(?:=\S+)?|-[pP])\s+)*(commit|push)(?![\w-])/im;
// 명령 문장 안의 .env* 파일 이름(.env.example 은 제외) / V*.sql 이름
const ENV_TOKEN_PATTERN = /(^|[\s/"'=:<>|(])\.env(?!\.example(?![\w.-]))(\.[\w.-]*)?(?=$|[\s"';|&)<>])/i;
const MIGRATION_LEAF_PATTERN = /(?<![\w.-])V[\w.-]*\.sql(?![\w.-])/gi;
// 파일을 쓰거나 바꾸거나 지우는 명령 표지 (읽기 전용 cat/type/ls 는 해당 없음)
const WRITE_PATTERN = /(>|\btee\b|\bset-content\b|\badd-content\b|\bclear-content\b|\bout-file\b|\bsed\b[^|;&]*\s-\w*i|\bperl\b[^|;&]*\s-\w*i|\bcp\b|\bmv\b|\bcopy(-item)?\b|\bmove(-item)?\b|\brm\b|\bdel\b|\berase\b|\bremove-item\b|\bren\b|\brename-item\b|\bnew-item\b|\btruncate\b|\bdd\b)/i;

const toSlash = (text) => (text == null ? '' : String(text).replace(/\\/g, '/'));
const sameName = (a, b) => a.toLowerCase() === b.toLowerCase();
const isDir = (p) => { try { return statSync(p).isDirectory(); } catch { return false; } };

function git(dir, args) {
  return execFileSync('git', ['-C', dir, ...args], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] });
}

// 가장 가까운 기존 폴더에서 git 이 추적 중인 파일 목록(전체 경로, / 구분)을 돌려준다. git 을 못 쓰면 null.
function getTrackedFiles(dir, pathspec = '.') {
  try {
    const top = toSlash(git(dir, ['rev-parse', '--show-toplevel']).trim()).replace(/\/+$/, '');
    if (!top) return null;
    const out = git(dir, ['-c', 'core.quotepath=false', 'ls-files', '--full-name', '--', pathspec]);
    return out.split(/\r?\n/).filter(Boolean).map((f) => `${top}/${f}`);
  } catch {
    return null;
  }
}

function getExistingParent(absPath) {
  let dir = path.dirname(absPath);
  while (dir && !isDir(dir)) {
    const up = path.dirname(dir);
    if (up === dir) return null;
    dir = up;
  }
  return dir;
}

// 경로가 이미 git에 있는지. NTFS·APFS 기본값은 대소문자를 구분하지 않으므로 대소문자 무시로 비교한다(v1__init.sql 도 V1__init.sql).
// macOS 의 /tmp → /private/tmp 같은 심볼릭 링크는 git 이 실제 경로를 돌려주므로, 기존 폴더 부분을 실제 경로로 바꿔 비교한다.
// git 을 쓸 수 없으면 파일이 있으면 추적 중으로 본다(안전한 쪽).
function isGitTracked(absPath) {
  const dir = getExistingParent(absPath);
  if (!dir) return false;
  const tracked = getTrackedFiles(dir);
  if (tracked === null) return existsSync(absPath);
  let want = toSlash(absPath);
  try {
    const real = toSlash(realpathSync(dir)).replace(/\/+$/, '');
    want = real + toSlash(absPath).slice(toSlash(dir).replace(/\/+$/, '').length);
  } catch { /* 실제 경로를 못 구하면 원래 경로로 비교 */ }
  return tracked.some((t) => sameName(t, want));
}

// 파일 경로 하나를 검사한다. 막아야 하면 사유 문장, 아니면 null.
export function getPathVerdict(rawPath, cwd) {
  if (rawPath == null || String(rawPath).trim() === '') return null;
  // file:///D:/x → D:/x, file:///Users/x → /Users/x (macOS·Linux 는 맨 앞 / 를 남긴다)
  let p = toSlash(rawPath).replace(/^file:\/\/(\/(?=[A-Za-z]:))?/i, '');
  if (!/^([A-Za-z]:)?\//.test(p) && cwd) p = toSlash(cwd).replace(/\/+$/, '') + '/' + p;
  try { p = toSlash(path.resolve(p)); } catch { /* 그대로 둔다 */ }
  const leaf = p.slice(p.lastIndexOf('/') + 1);
  // .env.example 은 비밀 값이 없는 예시 파일이라 AI가 고칠 수 있다.
  if (/^\.env($|\.)/i.test(leaf) && !sameName(leaf, '.env.example')) return MSG_ENV;
  if (/\/db\/migration\//i.test(p) && /^V.*\.sql$/i.test(leaf) && isGitTracked(p)) return MSG_MIGRATION;
  return null;
}

// Bash/PowerShell/run_command 명령 문장을 검사한다. 막아야 하면 사유 문장, 아니면 null.
export function getCommandVerdict(command, cwd) {
  if (command == null || String(command).trim() === '') return null;
  let c = toSlash(command);
  // 따옴표로 감싼 git 실행 파일 경로("C:/Program Files/Git/cmd/git.exe")는 git 으로 본다.
  c = c.replace(/["'](?:[^"']*\/)?git(?:\.exe)?["']/gi, 'git');
  // 따옴표 안 문자열(&&, ;, > 가 들어 있어도)은 실행되는 명령이 아니므로 비운 문장으로 판정한다.
  const unquoted = c.replace(/"(?:[^"\\]|\\.)*"|'[^']*'/g, '""');
  if (GIT_PATTERN.test(unquoted)) return MSG_GIT;

  // 쓰기 표지: 2>&1, 2>$null, >/dev/null 같은 리다이렉트는 쓰기가 아니다.
  const w = unquoted.replace(/(\d*|&)>>?\s*(&\d+|\$null|\/dev\/null|nul\b)/gi, '');
  if (!WRITE_PATTERN.test(w)) return null;
  if (ENV_TOKEN_PATTERN.test(c)) return MSG_ENV;

  // 명령에 나온 V*.sql 이름이 하나라도 git 에 있는 마이그레이션 파일 이름이면 막는다(모든 경로 검사).
  const leaves = c.match(MIGRATION_LEAF_PATTERN) || [];
  if (leaves.length > 0) {
    const dir = cwd && isDir(cwd) ? cwd : HERE;
    const tracked = getTrackedFiles(dir, ':(top)*db/migration/*');
    if (tracked === null) return MSG_MIGRATION;
    for (const t of tracked) {
      if (!/\/db\/migration\//i.test(t)) continue;
      const name = t.slice(t.lastIndexOf('/') + 1);
      if (leaves.some((l) => sameName(name, l))) return MSG_MIGRATION;
    }
  }
  return null;
}

// Codex apply_patch 본문에서 바뀌는 파일 경로를 뽑는다(*** Add/Update/Delete File:, *** Move to:).
export function getPatchPaths(patchText) {
  const paths = [];
  for (const m of String(patchText).matchAll(/^\*\*\* (?:(?:Add|Update|Delete) File|Move to): (.+)$/gm)) {
    paths.push(m[1].trim());
  }
  return paths;
}
