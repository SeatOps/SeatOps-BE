// SeatOps AI 차단 훅 공용 판정 함수 (도구 중립, Node 18 이상, 외부 패키지 없음)
// 진입점 guard.mjs 가 Claude·Antigravity·Codex 입력을 풀어 이 함수들에 넘긴다.
// 차단 대상: AI의 main/develop 커밋·푸시 및 force/삭제 푸시, .env* 쓰기(.env.example 제외), 이미 git에 있는 db/migration 하위 V*.sql 수정.
// 작업 브랜치(feat/fix/chore 등)의 일반 git commit/push, 새 V*.sql 파일 만들기와 그 밖의 파일 수정은 막지 않는다.
import { execFileSync } from 'node:child_process';
import { existsSync, realpathSync, statSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const MAX_DEPTH = 6;

export const MSG_GIT = '차단: AI는 main/develop 브랜치 커밋·푸시와 force/삭제 푸시(--force, -f, --all, --mirror, --delete)를 실행할 수 없습니다. 작업 브랜치에서 커밋·푸시한 뒤 PR로 올려 주세요.';
export const MSG_ENV = '차단: .env* 파일(.env.example 제외)은 AI가 쓰거나 고칠 수 없습니다(비밀 값 보호). 필요한 변경 내용을 사람에게 알려 주세요.';
export const MSG_MIGRATION = '차단: 이미 git에 있는 Flyway 마이그레이션(db/migration 하위 V*.sql)은 수정할 수 없습니다. 변경이 필요하면 새 버전 번호의 V 파일을 추가하세요.';
export const MSG_BAD_INPUT = '차단: 훅이 입력을 읽지 못해 안전을 확인할 수 없습니다. 같은 작업을 다시 시도하고, 계속 막히면 사람에게 알려 주세요.';

// 명령 문장 안의 .env* 파일 이름(.env.example 은 제외) / V*.sql 이름
const ENV_TOKEN_PATTERN = /(^|[\s/"'=:<>|(,])\.env(?!\.example(?![\w.-]))(\.[\w.-]*)?(?=$|[\s"';|&)<>:,])/i;
const MIGRATION_LEAF_PATTERN = /(?<![\w.-])V[\w.-]*\.sql(?![\w.-])/gi;
const MIGRATION_GLOB_PATTERN = /^V[\w.*?[\]-]*\.sql$/i;
// 파일을 쓰거나 바꾸거나 지우는 명령 표지 (읽기 전용 cat/type/ls 는 해당 없음)
const WRITE_PATTERN = /(>|\btee\b|\bset-content\b|\badd-content\b|\bclear-content\b|\bout-file\b|\bsed\b[^|;&\n]*\s-\w*i|\bperl\b[^|;&\n]*\s-\w*i|\bcp\b|\bmv\b|\bcopy(-item)?\b|\bmove(-item)?\b|\brm\b|\bdel\b|\berase\b|\bremove-item\b|\bren\b|\brename-item\b|\bnew-item\b|\btruncate\b|\bdd\b|::(?:WriteAllText|WriteAllLines|WriteAllBytes|AppendAllText|AppendAllLines|Create|Delete|Move|Copy|Replace)\b|\bStreamWriter\b|\bgit(?:\.exe)?\b[^|;&\n]*\b(?:checkout|restore|apply)\b)/i;

const ALWAYS_BLOCKED_GIT_SUBCMDS = new Set(['commit-tree', 'send-pack']);
const PROTECTED_BRANCHES = new Set(['main', 'develop']);
const GIT_OPTS_WITH_ARG = new Set(['--git-dir', '--work-tree', '--namespace', '--exec-path', '--config-env', '--super-prefix']);
const PUSH_OPTS_WITH_ARG = new Set(['--repo', '--receive-pack', '--exec', '--push-option', '-o', '--signed', '--force-with-lease']);
const SHELL_PREFIX_KEYWORDS = new Set(['then', 'do', 'else', 'elif', 'if', 'while', 'until', 'time', 'exec', 'command', 'nohup', 'call', '!']);
const POSIX_SHELLS = new Set(['sh', 'bash', 'zsh', 'dash', 'ksh', 'ash', 'fish']);
const PS_SHELLS = new Set(['powershell', 'pwsh']);
const HEREDOC_SHELL_CMDS = new Set([...POSIX_SHELLS, ...PS_SHELLS, 'source', '.', 'eval', 'invoke-expression', 'iex']);
const SCRIPT_RUNTIMES = new Set(['node', 'nodejs', 'python', 'python3', 'py', 'perl', 'ruby']);
const ENV_PROBE_NAMES = ['.env', '.env.local', '.env.prod'];

const toSlash = (text) => (text == null ? '' : String(text).replace(/\\/g, '/'));
const sameName = (a, b) => a.toLowerCase() === b.toLowerCase();
const isDir = (p) => { try { return statSync(p).isDirectory(); } catch { return false; } };
const cmdBaseName = (raw) => {
  const s = toSlash(raw).replace(/\/+$/, '');
  const base = s.slice(s.lastIndexOf('/') + 1).toLowerCase();
  return base.endsWith('.exe') ? base.slice(0, -4) : base;
};
const isPythonName = (name) => name === 'python' || name === 'py' || /^python3(\.\d+)?$/.test(name);

function git(dir, args) {
  return execFileSync('git', ['-C', dir, ...args], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] });
}

// 현재 체크아웃된 브랜치 이름을 돌려준다. detached HEAD 이거나 git 조회 실패 시 null(안전한 쪽: 차단).
function getCurrentBranch(dir) {
  if (!dir || !isDir(dir)) return null;
  try {
    const branch = git(dir, ['branch', '--show-current']).trim();
    return branch || null;
  } catch {
    return null;
  }
}

const isProtectedBranch = (name) => !name || PROTECTED_BRANCHES.has(String(name).toLowerCase());

function normalizeRefTarget(refspec) {
  const s = String(refspec ?? '').trim();
  const colon = s.indexOf(':');
  const dest = (colon >= 0 ? s.slice(colon + 1) : s).replace(/^\+/, '');
  return dest.replace(/^refs\/heads\//i, '');
}

function checkGitPushArgs(subArgs, gitDir, hasExplicitGitDir) {
  const pos = [];
  let afterDoubleDash = false;

  for (let i = 0; i < subArgs.length; i++) {
    const a = subArgs[i].value;
    if (!afterDoubleDash && a === '--') { afterDoubleDash = true; continue; }
    if (!afterDoubleDash && a.startsWith('-')) {
      const low = a.toLowerCase();
      if (
        low === '-f' || low === '--force' ||
        low === '--force-with-lease' || low.startsWith('--force-with-lease=') ||
        low === '--force-if-includes' ||
        low === '--all' || low === '--mirror' ||
        low === '-d' || low === '--delete' || low === '--prune'
      ) {
        return MSG_GIT;
      }
      // 단축 플래그 묶음(-fu, -uf, -df 등)에 f 또는 d 가 포함되면 차단
      if (/^-[a-z]+$/i.test(a) && /[fd]/i.test(a.slice(1))) {
        return MSG_GIT;
      }
      if (PUSH_OPTS_WITH_ARG.has(low) && !low.includes('=') && i + 1 < subArgs.length) {
        i++;
      }
      continue;
    }
    pos.push(a);
  }

  // refspec 이 명시된 경우(git push <remote> <refspec>...) 각 refspec 검사
  if (pos.length >= 2) {
    for (let k = 1; k < pos.length; k++) {
      const ref = pos[k];
      if (ref.startsWith('+') || ref.startsWith(':')) return MSG_GIT;
      const target = normalizeRefTarget(ref);
      if (!target) return MSG_GIT;
      if (target.toUpperCase() === 'HEAD') {
        if (hasExplicitGitDir || isProtectedBranch(getCurrentBranch(gitDir))) return MSG_GIT;
      } else if (isProtectedBranch(target)) {
        return MSG_GIT;
      }
    }
    return null;
  }

  // refspec 생략(git push / git push origin): 현재 브랜치가 main·develop·detached 이면 차단
  if (hasExplicitGitDir) return MSG_GIT;
  if (isProtectedBranch(getCurrentBranch(gitDir))) return MSG_GIT;
  return null;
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

// Windows NTFS 대체 데이터 스트림(:$DATA 등)과 Win32 끝 공백·끝 마침표를 제거한 파일 이름
function normalizeLeaf(leaf) {
  return leaf.replace(/:.*$/, '').replace(/[\s.]+$/, '');
}

// 파일 경로 하나를 검사한다. 막아야 하면 사유 문장, 아니면 null.
export function getPathVerdict(rawPath, cwd) {
  if (rawPath == null || String(rawPath).trim() === '') return null;
  let raw = String(rawPath);
  // file:///D:/x → D:/x, file:///Users/x → /Users/x (macOS·Linux 는 맨 앞 / 를 남긴다)
  if (/^file:\/\//i.test(raw)) {
    raw = toSlash(raw).replace(/^file:\/\/(\/(?=[A-Za-z]:))?/i, '');
    try { raw = decodeURIComponent(raw); } catch { /* 디코딩 실패 시 원문 유지 */ }
  }
  let p = toSlash(raw).replace(/^\/\/\?\//, '');
  if (!/^([A-Za-z]:)?\//.test(p) && cwd) p = toSlash(cwd).replace(/\/+$/, '') + '/' + p;
  try { p = toSlash(path.resolve(p)); } catch { /* 그대로 둔다 */ }
  const slashIdx = p.lastIndexOf('/');
  const rawLeaf = p.slice(slashIdx + 1);
  const leaf = normalizeLeaf(rawLeaf);
  const cleanPath = slashIdx >= 0 ? p.slice(0, slashIdx + 1) + leaf : leaf;
  // .env.example 은 비밀 값이 없는 예시 파일이라 AI가 고칠 수 있다.
  if (/^\.env($|\.)/i.test(leaf) && !sameName(leaf, '.env.example')) return MSG_ENV;
  if (/\/db\/migration\//i.test(cleanPath) && /^V.*\.sql$/i.test(leaf) && isGitTracked(cleanPath)) return MSG_MIGRATION;
  return null;
}

// ---- 셸 구문 분석: heredoc 분리 + 따옴표·치환·토큰 스캐너 (toSlash 보다 먼저 원본에서 실행) ----

// 따옴표·주석 밖의 진짜 heredoc(<<DELIM, <<-DELIM, <<'DELIM', <<"DELIM", <<\DELIM)만 찾는다(<<< 제외).
function findUnquotedHeredoc(line) {
  let inS = false;
  let inD = false;
  for (let i = 0; i < line.length; i++) {
    const c = line[i];
    if (inS) {
      if (c === "'") inS = false;
      continue;
    }
    if (inD) {
      if (c === '\\' && i + 1 < line.length) { i++; continue; }
      if (c === '"') inD = false;
      continue;
    }
    if (c === '\\' && line[i + 1] === '\\' && (line[i + 2] === '"' || line[i + 2] === "'")) { i++; continue; }
    if (c === '\\' && (line[i + 1] === '"' || line[i + 1] === "'")) { i++; continue; }
    if (c === "'") { inS = true; continue; }
    if (c === '"') { inD = true; continue; }
    if (c === '#' && (i === 0 || /[\s;|&({]/.test(line[i - 1]))) break;
    if (c === '<' && line[i + 1] === '<' && line[i + 2] !== '<' && line[i - 1] !== '<') {
      const m = line.slice(i).match(/^<<(-)?\s*((?:'[^']+'|"[^"]+"|\\?[A-Za-z_][\w-]*))/);
      if (m) {
        const rawDelim = m[2];
        const quoted = /['"\\]/.test(rawDelim);
        const delim = rawDelim.replace(/['"\\]/g, '');
        if (delim) return { stripTabs: Boolean(m[1]), delim, quoted };
      }
    }
  }
  return null;
}

function extractHeredocs(raw) {
  const lines = String(raw).split(/\r?\n/);
  const outer = [];
  const heredocs = [];
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    outer.push(line);
    const hd = findUnquotedHeredoc(line);
    if (!hd) continue;
    const { stripTabs, delim, quoted } = hd;
    const body = [];
    let closed = false;
    for (let j = i + 1; j < lines.length; j++) {
      const candidate = stripTabs ? lines[j].replace(/^\t+/, '') : lines[j];
      if (candidate === delim) {
        i = j;
        closed = true;
        break;
      }
      body.push(lines[j]);
    }
    if (closed) {
      heredocs.push({ header: line, body: body.join('\n'), quoted });
    } else {
      // 닫히지 않은 heredoc 은 일반 본문으로 남겨 둔다.
      outer.push(...body);
      break;
    }
  }
  return { outer: outer.join('\n'), heredocs };
}

// 비인용 heredoc(<<EOF) 및 PowerShell 확장 here-string(@"..."@) 본문 안의 명령 치환($(..), `..`)을 추출한다.
function extractExpandableSubstitutions(body, includeBackticks = true) {
  const subs = [];
  for (let i = 0; i < body.length; i++) {
    const c = body[i];
    if (includeBackticks && c === '\\' && i + 1 < body.length && (body[i + 1] === '\\' || body[i + 1] === '$' || body[i + 1] === '`')) {
      i++;
      continue;
    }
    if (!includeBackticks && c === '`' && i + 1 < body.length && (body[i + 1] === '`' || body[i + 1] === '$')) {
      i++;
      continue;
    }
    if (c === '$' && body[i + 1] === '(') {
      const end = findMatchingParen(body, i + 1);
      if (end > 0) {
        subs.push(body.slice(i + 2, end));
        i = end;
        continue;
      }
    }
    if (includeBackticks && c === '`') {
      const end = findClosingBacktick(body, i);
      if (end > 0) {
        subs.push(body.slice(i + 1, end));
        i = end;
        continue;
      }
    }
  }
  return subs;
}

function isGitResolver(expr) {
  return /^\s*(?:which|where(?:\.exe)?|command\s+-v|type\s+-p|get-command|gcm)\s+(?:['"])?git(?:\.exe)?(?:['"])?\s*$/i.test(expr);
}

function isQuotedGitPath(text) {
  return /^(?:[^"']*[/\\])?git(?:\.exe)?$/i.test(text);
}

// $( ... ) 의 닫는 괄호 위치를 찾는다(중첩 $(...)·따옴표·주석·이스케이프 존중).
function findMatchingParen(s, openIdx) {
  let depth = 1;
  let inS = false;
  let inD = false;
  for (let i = openIdx + 1; i < s.length; i++) {
    const ch = s[i];
    if (inS) {
      if (ch === "'") inS = false;
    } else if (inD) {
      if (ch === '\\' && i + 1 < s.length) { i++; continue; }
      if (ch === '"') inD = false;
    } else {
      if (ch === '\\' && s[i + 1] === '\\' && (s[i + 2] === '"' || s[i + 2] === "'")) { i++; continue; }
      if (ch === '\\' && (s[i + 1] === '"' || s[i + 1] === "'")) { i++; continue; }
      if (ch === '#' && (i === openIdx + 1 || /[\s;|&({]/.test(s[i - 1]))) {
        while (i + 1 < s.length && s[i + 1] !== '\n' && s[i + 1] !== '\r') i++;
        continue;
      }
      if (ch === "'") inS = true;
      else if (ch === '"') inD = true;
      else if (ch === '(') depth++;
      else if (ch === ')') {
        depth--;
        if (depth === 0) return i;
      }
    }
  }
  return -1;
}

// 원본 셸 명령을 한 번 훑어 (1) 따옴표를 비운 문장 unquoted, (2) 명령 치환 substitutions, (3) 세그먼트별 단어 토큰을 만든다.
function scanShell(raw) {
  const segments = [];
  let curSeg = { prevSep: '', words: [] };
  let curTok = null;
  const unquoted = [];
  const substitutions = [];

  const ensureTok = () => {
    if (!curTok) curTok = { value: '', raw: '', quoted: false };
    return curTok;
  };
  const flushTok = () => {
    if (curTok) {
      curSeg.words.push(curTok);
      curTok = null;
    }
  };
  const flushSeg = (sep) => {
    flushTok();
    if (curSeg.words.length > 0) segments.push(curSeg);
    curSeg = { prevSep: sep, words: [] };
  };

  const n = raw.length;
  for (let i = 0; i < n; i++) {
    const ch = raw[i];
    const next = raw[i + 1];

    // 줄 이음: \ + 줄바꿈(POSIX) 또는 ` + 줄바꿈(PowerShell)
    if ((ch === '\\' || ch === '`') && (next === '\n' || (next === '\r' && raw[i + 2] === '\n'))) {
      i += next === '\r' ? 2 : 1;
      continue;
    }

    // 주석: 단어 시작(줄 시작·공백·구분자 ; | & ( { 뒤)에서 줄 끝까지 건너뛴다(\n 자체는 소비하지 않아 세그먼트를 분리한다).
    if (ch === '#' && !curTok) {
      while (i + 1 < n && raw[i + 1] !== '\n' && raw[i + 1] !== '\r') i++;
      continue;
    }

    // 따옴표 밖 \" / \' 이스케이프: 리터럴 문자로 처리해 따옴표 열림으로 삼켜지지 않게 한다(Windows 경로 역슬래시는 유지).
    if (ch === '\\' && next === '\\' && (raw[i + 2] === '"' || raw[i + 2] === "'")) {
      const tok = ensureTok();
      tok.value += '\\\\';
      tok.raw += '\\\\';
      unquoted.push('\\\\');
      i++;
      continue;
    }
    if (ch === '\\' && (next === '"' || next === "'")) {
      const tok = ensureTok();
      tok.value += next;
      tok.raw += ch + next;
      unquoted.push(next);
      i++;
      continue;
    }

    // PowerShell here-string: @'\n...\n'@ (리터럴) 또는 @"\n...\n"@ (확장: 내부 $(...) 검사)
    if (ch === '@' && (next === "'" || next === '"') && (raw[i + 2] === '\n' || (raw[i + 2] === '\r' && raw[i + 3] === '\n'))) {
      const q = next;
      const start = i;
      const bodyStart = i + (raw[i + 2] === '\r' ? 4 : 3);
      const closeRe = new RegExp(`\\r?\\n${q}@`, 'g');
      closeRe.lastIndex = bodyStart - 1;
      const m = closeRe.exec(raw);
      if (m) {
        const body = raw.slice(bodyStart, m.index);
        if (q === '"') {
          for (const sub of extractExpandableSubstitutions(body, false)) substitutions.push(sub);
        }
        const tok = ensureTok();
        tok.value += body;
        tok.raw += raw.slice(start, m.index + m[0].length);
        tok.quoted = true;
        unquoted.push('""');
        i = m.index + m[0].length - 1;
        continue;
      }
    }

    // 작은따옴표: 내부 치환·이스케이프 없음
    if (ch === "'") {
      const start = i;
      let val = '';
      i++;
      while (i < n && raw[i] !== "'") {
        val += raw[i];
        i++;
      }
      const tok = ensureTok();
      tok.value += val;
      tok.raw += raw.slice(start, Math.min(n, i + 1));
      tok.quoted = true;
      unquoted.push(isQuotedGitPath(val) ? 'git' : '""');
      continue;
    }

    // 큰따옴표: \" 와 \\ 를 원본 역슬래시 상태에서 처리하고, 내부 $(...) / `...` 치환도 추출한다.
    if (ch === '"') {
      const start = i;
      let val = '';
      i++;
      while (i < n && raw[i] !== '"') {
        const c = raw[i];
        if (c === '\\' && i + 1 < n) {
          const nc = raw[i + 1];
          if (nc === '\n' || (nc === '\r' && raw[i + 2] === '\n')) {
            i += nc === '\r' ? 3 : 2;
            continue;
          }
          if (nc === '"' || nc === '\\' || nc === '$' || nc === '`') {
            val += nc;
            i += 2;
            continue;
          }
        }
        if (c === '$' && raw[i + 1] === '(') {
          const end = findMatchingParen(raw, i + 1);
          if (end > 0) {
            const inner = raw.slice(i + 2, end);
            substitutions.push(inner);
            val += raw.slice(i, end + 1);
            i = end + 1;
            continue;
          }
        }
        if (c === '`') {
          const end = findClosingBacktick(raw, i);
          if (end > 0) {
            const inner = raw.slice(i + 1, end);
            substitutions.push(inner);
            val += raw.slice(i, end + 1);
            i = end + 1;
            continue;
          }
        }
        val += c;
        i++;
      }
      const tok = ensureTok();
      tok.value += val;
      tok.raw += raw.slice(start, Math.min(n, i + 1));
      tok.quoted = true;
      unquoted.push(isQuotedGitPath(val) ? 'git' : '""');
      continue;
    }

    // 따옴표 밖 $( ... ) 명령 치환
    if (ch === '$' && next === '(') {
      const end = findMatchingParen(raw, i + 1);
      if (end > 0) {
        const inner = raw.slice(i + 2, end);
        substitutions.push(inner);
        const rawSlice = raw.slice(i, end + 1);
        const tok = ensureTok();
        if (isGitResolver(inner)) {
          tok.value += 'git';
          unquoted.push('git');
        } else {
          tok.value += rawSlice;
          unquoted.push('""');
        }
        tok.raw += rawSlice;
        i = end;
        continue;
      }
    }

    // 따옴표 밖 백틱 `...` 명령 치환 (같은 줄에 닫는 백틱이 있을 때만)
    if (ch === '`') {
      const end = findClosingBacktick(raw, i);
      if (end > 0) {
        const inner = raw.slice(i + 1, end);
        substitutions.push(inner);
        const rawSlice = raw.slice(i, end + 1);
        const tok = ensureTok();
        if (isGitResolver(inner)) {
          tok.value += 'git';
          unquoted.push('git');
        } else {
          tok.value += rawSlice;
          unquoted.push('""');
        }
        tok.raw += rawSlice;
        i = end;
        continue;
      }
    }

    // 공백
    if (ch === ' ' || ch === '\t') {
      flushTok();
      unquoted.push(ch);
      continue;
    }

    // 명령 구분자
    if (ch === '\n' || ch === '\r') {
      flushSeg('\n');
      unquoted.push('\n');
      continue;
    }
    if ((ch === '&' && next === '&') || (ch === '|' && next === '|')) {
      const op = ch + next;
      flushSeg(op);
      unquoted.push(op);
      i++;
      continue;
    }
    if (ch === ';' || ch === '|' || ch === '&' || ch === '(' || ch === ')' || ch === '{' || ch === '}') {
      // PowerShell 2>&1 / >&1 은 구분자가 아니라 리다이렉션이다.
      if (ch === '&' && (unquoted[unquoted.length - 1] === '>' || raw[i - 1] === '>')) {
        const tok = ensureTok();
        tok.value += ch;
        tok.raw += ch;
        unquoted.push(ch);
        continue;
      }
      flushSeg(ch);
      unquoted.push(ch);
      continue;
    }

    // 리다이렉션 경계: `>.env` 처럼 붙여 쓴 경우에도 `.env` 를 별도 토큰으로 분리한다.
    if (ch === '>' || ch === '<') {
      flushTok();
      unquoted.push(ch);
      if (next === ch) {
        unquoted.push(next);
        i++;
      }
      continue;
    }

    const tok = ensureTok();
    tok.value += ch;
    tok.raw += ch;
    unquoted.push(ch);
  }

  flushSeg('');
  return { unquoted: unquoted.join(''), substitutions, segments };
}

function findClosingBacktick(s, openIdx) {
  for (let i = openIdx + 1; i < s.length; i++) {
    const c = s[i];
    if (c === '\n' || c === '\r') return -1;
    if (c === '\\' && i + 1 < s.length) { i++; continue; }
    if (c === '`') return i;
  }
  return -1;
}

// ---- 글로브 / 대상 파일 판정 도우미 ----

function globToRegex(glob) {
  let out = '^';
  for (let i = 0; i < glob.length; i++) {
    const c = glob[i];
    if (c === '*') out += '.*';
    else if (c === '?') out += '.';
    else if (c === '[') {
      const end = glob.indexOf(']', i + 1);
      if (end > i + 1) {
        const body = glob.slice(i + 1, end).replace(/^!/, '^');
        out += `[${body}]`;
        i = end;
      } else {
        out += '\\[';
      }
    } else {
      out += c.replace(/[.+^${}()|\\]/g, '\\$&');
    }
  }
  out += '$';
  try { return new RegExp(out, 'i'); } catch { return null; }
}

function getTrackedMigrationNames(cwd) {
  const dir = cwd && isDir(cwd) ? cwd : HERE;
  const tracked = getTrackedFiles(dir, ':(top)*db/migration/*');
  if (tracked === null) return null;
  const names = [];
  for (const t of tracked) {
    if (!/\/db\/migration\//i.test(t)) continue;
    names.push(t.slice(t.lastIndexOf('/') + 1));
  }
  return names;
}

function checkMigrationNames(leaves, globs, cwd) {
  if (leaves.length === 0 && globs.length === 0) return null;
  const names = getTrackedMigrationNames(cwd);
  if (names === null) return MSG_MIGRATION;
  for (const name of names) {
    if (leaves.some((l) => sameName(name, l))) return MSG_MIGRATION;
    if (globs.some((re) => re.test(name))) return MSG_MIGRATION;
  }
  return null;
}

function checkProtectedTargetString(rawTarget, cwd) {
  if (!rawTarget) return null;
  // Perl open 표기(>.env, >>.env, +>.env)의 앞쪽 리다이렉션 기호 제거
  const cleaned = toSlash(String(rawTarget).trim()).replace(/^(?:\+?[<>]+|[<>]+)/, '').trim();
  if (!cleaned) return null;
  const leaf = normalizeLeaf(cleaned.slice(cleaned.lastIndexOf('/') + 1));
  if (/^\.env($|\.)/i.test(leaf) && !sameName(leaf, '.env.example')) return MSG_ENV;
  if (/^V[\w.-]*\.sql$/i.test(leaf)) {
    return checkMigrationNames([leaf], [], cwd);
  }
  return null;
}

// ---- git 별칭·플러밍, 중첩 셸, xargs, Start-Process 세그먼트 판정 ----

function checkGitAliasValue(val, cwd, depth) {
  const trimmed = String(val ?? '').trim();
  if (!trimmed) return null;
  if (trimmed.startsWith('!')) return getCommandVerdict(trimmed.slice(1), cwd, depth + 1);
  return getCommandVerdict(`git ${trimmed}`, cwd, depth + 1);
}

function evalGitWords(args, cwd, depth) {
  let i = 0;
  let gitDir = cwd && isDir(cwd) ? cwd : null;
  let hasExplicitGitDir = false;
  while (i < args.length) {
    const w = args[i].value;
    if (w === '-C' && i + 1 < args.length) {
      const target = args[i + 1].value;
      gitDir = gitDir ? path.resolve(gitDir, target) : path.resolve(target);
      i += 2;
      continue;
    }
    if (w.startsWith('-C') && w.length > 2) {
      const target = w.slice(2);
      gitDir = gitDir ? path.resolve(gitDir, target) : path.resolve(target);
      i++;
      continue;
    }
    if (w === '-c' && i + 1 < args.length) {
      const pair = args[i + 1].value;
      const eq = pair.indexOf('=');
      if (eq > 0 && /^alias\./i.test(pair.slice(0, eq))) {
        const v = checkGitAliasValue(pair.slice(eq + 1), gitDir || cwd, depth);
        if (v) return v;
      }
      i += 2;
      continue;
    }
    if (w.startsWith('-c') && w.length > 2) {
      const pair = w.slice(2);
      const eq = pair.indexOf('=');
      if (eq > 0 && /^alias\./i.test(pair.slice(0, eq))) {
        const v = checkGitAliasValue(pair.slice(eq + 1), gitDir || cwd, depth);
        if (v) return v;
      }
      i++;
      continue;
    }
    if (w === '--git-dir' || w.startsWith('--git-dir=')) hasExplicitGitDir = true;
    if (GIT_OPTS_WITH_ARG.has(w) && i + 1 < args.length) { i += 2; continue; }
    if (w.startsWith('-')) { i++; continue; }
    break;
  }

  if (i >= args.length) return null;
  const sub = args[i].value.toLowerCase();
  if (ALWAYS_BLOCKED_GIT_SUBCMDS.has(sub)) return MSG_GIT;
  if (sub === 'commit') {
    if (hasExplicitGitDir) return MSG_GIT;
    return isProtectedBranch(getCurrentBranch(gitDir)) ? MSG_GIT : null;
  }
  if (sub === 'push') {
    return checkGitPushArgs(args.slice(i + 1), gitDir, hasExplicitGitDir);
  }

  if (sub === 'config') {
    const pos = [];
    for (let j = i + 1; j < args.length; j++) {
      const a = args[j].value;
      if (a === '--') {
        for (let k = j + 1; k < args.length; k++) pos.push(args[k].value);
        break;
      }
      if (/^-(?:f|c)$|^--(?:file|blob|type|default)$/.test(a)) { j++; continue; }
      if (a.startsWith('-')) continue;
      pos.push(a);
    }
    if (pos.length >= 2 && /^alias\./i.test(pos[0])) {
      return checkGitAliasValue(pos[1], gitDir || cwd, depth);
    }
  }
  return null;
}

function evalChildCommand(restWords, fromArray, cwd, depth) {
  if (restWords.length === 0) return null;
  if (restWords.length === 1) return getCommandVerdict(restWords[0].value, cwd, depth + 1);
  if (fromArray) {
    const asArgs = getCommandArgsVerdict(restWords.map((w) => w.value), cwd, depth + 1);
    if (asArgs) return asArgs;
    // PowerShell -Command / cmd /c 는 다중 배열 인자를 공백으로 이어 셸 구문으로 재파싱한다.
    return getCommandVerdict(restWords.map((w) => w.value).join(' '), cwd, depth + 1);
  }
  return getCommandVerdict(restWords.map((w) => w.raw).join(' '), cwd, depth + 1);
}

function evalStartProcess(args, cwd, depth) {
  let filePath = null;
  const argList = [];
  let inArgList = false;
  for (let i = 0; i < args.length; i++) {
    const val = args[i].value;
    const low = val.toLowerCase();
    if (low === '-filepath' && i + 1 < args.length) {
      filePath = args[++i].value;
      inArgList = false;
      continue;
    }
    if ((low === '-argumentlist' || low === '-args') && i + 1 < args.length) {
      inArgList = true;
      continue;
    }
    if (val.startsWith('-') && !inArgList) {
      // 다른 스위치 옵션(-NoNewWindow, -Wait 등) 또는 값 옵션(-WorkingDirectory 등)
      if (/^-(?:workingdirectory|verb|windowstyle|credential|redirectstandard)/i.test(low)) i++;
      continue;
    }
    if (inArgList) {
      if (val.startsWith('-') && /^-(?:workingdirectory|verb|windowstyle|wait|nonewwindow|passthru|filepath)/i.test(low)) {
        inArgList = false;
        if (/^-(?:workingdirectory|verb|windowstyle|filepath)/i.test(low)) i++;
        continue;
      }
      for (const piece of val.split(',')) {
        const t = piece.trim();
        if (t) argList.push(t);
      }
    } else if (!filePath) {
      filePath = val;
    } else {
      argList.push(val);
    }
  }
  if (!filePath) return null;
  // 단일 ArgumentList 문자열이 여러 인자를 담을 수 있으므로 공백 분리 버전도 함께 검사한다.
  const direct = getCommandArgsVerdict([filePath, ...argList], cwd, depth + 1);
  if (direct) return direct;
  if (argList.length > 0) {
    return getCommandVerdict(`${filePath} ${argList.join(' ')}`, cwd, depth + 1);
  }
  return null;
}

function stripLeadingPrefixes(words) {
  let idx = 0;
  // 선행 환경 변수 대입 및 셸 키워드·래퍼(env, sudo, wsl 등) 벗기기
  while (idx < words.length) {
    const w = words[idx].value;
    const low = w.toLowerCase();
    if (/^[A-Za-z_]\w*=/.test(w) && !words[idx].quoted) { idx++; continue; }
    if (SHELL_PREFIX_KEYWORDS.has(low)) { idx++; continue; }
    const base = cmdBaseName(w);
    if (base === 'env') {
      // -S / --split-string 은 문자열을 명령으로 분할 실행하므로 evalSegment 에서 직접 검사한다.
      let hasSplitString = false;
      for (let k = idx + 1; k < words.length; k++) {
        const ew = words[k].value;
        if (ew === '-S' || ew === '--split-string' || /^--split-string=/.test(ew)) { hasSplitString = true; break; }
        if (ew === '-u' || ew === '-C') { k++; continue; }
        if (!ew.startsWith('-') && !/^[A-Za-z_]\w*=/.test(ew)) break;
      }
      if (hasSplitString) break;
      idx++;
      while (idx < words.length) {
        const ew = words[idx].value;
        if (ew === '-u' || ew === '-C') { idx += 2; continue; }
        if (ew.startsWith('-') || /^[A-Za-z_]\w*=/.test(ew)) { idx++; continue; }
        break;
      }
      continue;
    }
    if (base === 'sudo') {
      idx++;
      while (idx < words.length) {
        const sw = words[idx].value;
        if (sw === '--') { idx++; break; }
        if (/^-(?:u|g|C|D|h|p|r|t|T|U)$/.test(sw)) { idx += 2; continue; }
        if (sw.startsWith('-')) { idx++; continue; }
        break;
      }
      continue;
    }
    if (base === 'wsl') {
      idx++;
      while (idx < words.length) {
        const ww = words[idx].value;
        const wlow = ww.toLowerCase();
        if (ww === '--' || ww === '-e' || wlow === '--exec') { idx++; break; }
        if (/^-(?:d|u)$|^--(?:distribution|user|cd|shell-type)$/i.test(wlow)) { idx += 2; continue; }
        if (ww.startsWith('-')) { idx++; continue; }
        break;
      }
      continue;
    }
    break;
  }
  return idx;
}

function evalSegment(seg, prevSeg, fromArray, cwd, depth) {
  const words = seg.words;
  const idx = stripLeadingPrefixes(words);

  if (idx >= words.length) return null;
  const cmdName = cmdBaseName(words[idx].value);
  const args = words.slice(idx + 1);

  // 1) 직접 git 호출 (플러밍·별칭 포함)
  if (cmdName === 'git') return evalGitWords(args, cwd, depth);

  // 1b) env -S / --split-string <string> [rest...]
  if (cmdName === 'env') {
    for (let i = 0; i < args.length; i++) {
      const a = args[i].value;
      let splitStr = null;
      let restStart = i + 1;
      if ((a === '-S' || a === '--split-string') && i + 1 < args.length) {
        splitStr = args[i + 1].value;
        restStart = i + 2;
      } else if (/^--split-string=/.test(a)) {
        splitStr = a.slice(a.indexOf('=') + 1);
        restStart = i + 1;
      }
      if (splitStr !== null) {
        const rest = args.slice(restStart).map((w) => w.raw).join(' ');
        const combined = rest ? `${splitStr} ${rest}` : splitStr;
        return getCommandVerdict(combined, cwd, depth + 1);
      }
    }
    return null;
  }

  // 2) POSIX 중첩 셸: bash/sh/zsh/dash/ksh/fish ... -c/-ce/-lc [--] <cmd>, -o <opt> -c <cmd>, 파이프 입력
  if (POSIX_SHELLS.has(cmdName)) {
    for (let i = 0; i < args.length; i++) {
      const a = args[i].value;
      if (a === '--') break;
      if (/^[-+][oO]$|^--(?:rcfile|init-file)$/.test(a)) { i++; continue; }
      if (/^-[a-zA-Z]*c[a-zA-Z]*$/.test(a)) {
        let nextIdx = i + 1;
        if (/[oO]/.test(a)) nextIdx++;
        if (args[nextIdx]?.value === '--') nextIdx++;
        if (nextIdx < args.length) return getCommandVerdict(args[nextIdx].value, cwd, depth + 1);
        break;
      }
      if (/^[-+]/.test(a)) continue;
      break;
    }
    if (seg.prevSep === '|' && prevSeg) {
      const piped = extractPipedText(prevSeg);
      if (piped) return getCommandVerdict(piped, cwd, depth + 1);
    }
    return null;
  }

  // 3) PowerShell 중첩 셸: powershell/pwsh ... -Command(약어 포함) / -EncodedCommand / 위치 인자 / 파이프 입력
  if (PS_SHELLS.has(cmdName)) {
    for (let i = 0; i < args.length; i++) {
      const low = args[i].value.toLowerCase();
      if (/^-(?:c|co|com|comm|comma|comman|command|cmd)$/.test(low)) {
        const rest = args.slice(i + 1);
        if (rest.length === 1 && rest[0].value === '-' && seg.prevSep === '|' && prevSeg) {
          const piped = extractPipedText(prevSeg);
          if (piped) return getCommandVerdict(piped, cwd, depth + 1);
        }
        return evalChildCommand(rest, fromArray, cwd, depth);
      }
      if (/^-(?:e|ec|en|enc|enco|encod|encode|encoded|encodedc|encodedco|encodedcom|encodedcomm|encodedcomma|encodedcomman|encodedcommand)$/.test(low) && i + 1 < args.length) {
        try {
          const decoded = Buffer.from(args[i + 1].value, 'base64').toString('utf16le');
          if (decoded.trim()) return getCommandVerdict(decoded, cwd, depth + 1);
        } catch { /* 디코딩 실패 시 무시 */ }
        return null;
      }
      if (/^-(?:f|fi|fil|file)$/.test(low)) return null;
      if (/^-(?:executionpolicy|ep|windowstyle|w|inputformat|if|outputformat|of|workingdirectory|wd|version|v|settingsfile|configurationname|custompipename)$/.test(low)) {
        i++;
        continue;
      }
      if (low.startsWith('-')) continue;
      // 옵션 없이 첫 위치 인자로 명령 문자열을 넘기는 형태: powershell "git push"
      return evalChildCommand(args.slice(i), fromArray, cwd, depth);
    }
    if (seg.prevSep === '|' && prevSeg) {
      const piped = extractPipedText(prevSeg);
      if (piped) return getCommandVerdict(piped, cwd, depth + 1);
    }
    return null;
  }

  // 4) Windows cmd /c 또는 /k
  if (cmdName === 'cmd') {
    for (let i = 0; i < args.length; i++) {
      const low = args[i].value.toLowerCase();
      if (low === '/c' || low === '/k' || low === '-c') {
        return evalChildCommand(args.slice(i + 1), fromArray, cwd, depth);
      }
    }
    return null;
  }

  // 5) eval / Invoke-Expression / iex
  if (cmdName === 'eval' || cmdName === 'invoke-expression' || cmdName === 'iex') {
    const rest = args[0]?.value.toLowerCase() === '-command' ? args.slice(1) : args;
    if (rest.length > 0) {
      return getCommandVerdict(rest.map((w) => w.value).join(' '), cwd, depth + 1);
    }
    if (seg.prevSep === '|' && prevSeg) {
      const piped = extractPipedText(prevSeg);
      if (piped) return getCommandVerdict(piped, cwd, depth + 1);
    }
    return null;
  }

  // 6) PowerShell Start-Process / saps
  if (cmdName === 'start-process' || cmdName === 'saps') {
    return evalStartProcess(args, cwd, depth);
  }

  // 7) xargs 파이프라인: echo push | xargs git 등
  if (cmdName === 'xargs') {
    let i = 0;
    while (i < args.length) {
      const a = args[i].value;
      if (a === '--') { i++; break; }
      if (/^-(?:I|L|n|P|s|d|E|a)$/.test(a)) { i += 2; continue; }
      if (a.startsWith('-')) { i++; continue; }
      break;
    }
    const target = args.slice(i);
    if (target.length > 0) {
      const direct = getCommandArgsVerdict(target.map((w) => w.value), cwd, depth + 1);
      if (direct) return direct;
      if (seg.prevSep === '|' && prevSeg) {
        const piped = extractPipedPayload(prevSeg);
        if (piped.length > 0) {
          return getCommandArgsVerdict([...target.map((w) => w.value), ...piped], cwd, depth + 1);
        }
      }
    }
    return null;
  }

  // 8) 스크립트 런타임 인라인 실행 및 파이프 입력: node -e, python -c, perl -e, ruby -e, echo ... | python -
  if (SCRIPT_RUNTIMES.has(cmdName) || isPythonName(cmdName)) {
    const snippets = [];
    for (let i = 0; i < args.length; i++) {
      const a = args[i].value;
      if (cmdName === 'node' || cmdName === 'nodejs') {
        if ((a === '-e' || a === '-p' || a === '--eval' || a === '--print') && i + 1 < args.length) {
          snippets.push(args[++i].value);
        } else if (/^--(?:eval|print)=/.test(a)) {
          snippets.push(a.slice(a.indexOf('=') + 1));
        }
      } else if (isPythonName(cmdName)) {
        if (a === '-c' && i + 1 < args.length) {
          snippets.push(args[++i].value);
          break;
        }
      } else if (cmdName === 'perl') {
        if ((a === '-e' || a === '-E') && i + 1 < args.length) snippets.push(args[++i].value);
      } else if (cmdName === 'ruby') {
        if (a === '-e' && i + 1 < args.length) snippets.push(args[++i].value);
      }
    }
    if (snippets.length > 0) {
      return getScriptVerdict(snippets.join('\n'), cwd, depth + 1);
    }
    if (seg.prevSep === '|' && prevSeg) {
      const piped = extractPipedText(prevSeg);
      if (piped) return getScriptVerdict(piped, cwd, depth + 1);
    }
  }

  return null;
}

function extractPipedText(prevSeg) {
  if (!prevSeg || prevSeg.words.length === 0) return '';
  const idx = stripLeadingPrefixes(prevSeg.words);
  if (idx >= prevSeg.words.length) return '';
  const cmd = cmdBaseName(prevSeg.words[idx].value);
  if (cmd === 'echo' || cmd === 'printf' || cmd === 'write-output') {
    const out = [];
    for (let i = idx + 1; i < prevSeg.words.length; i++) {
      const v = prevSeg.words[i].value;
      if (cmd === 'echo' && /^-[neE]+$/.test(v) && out.length === 0) continue;
      out.push(v);
    }
    return out.join(' ').trim();
  }
  return '';
}

function extractPipedPayload(prevSeg) {
  const text = extractPipedText(prevSeg);
  return text ? text.split(/\s+/).filter(Boolean) : [];
}

// ---- 스크립트 런타임(node/python/perl/ruby/run_workflow) 정적 검사 ----

// 함수 호출의 최상위 쉼표 인자 분리 (괄호·따옴표 존중)
function splitTopArgs(argText) {
  const parts = [];
  let cur = '';
  let depth = 0;
  let q = null;
  for (let i = 0; i < argText.length; i++) {
    const c = argText[i];
    if (q) {
      cur += c;
      if (c === '\\' && i + 1 < argText.length) { cur += argText[++i]; continue; }
      if (c === q) q = null;
      continue;
    }
    if (c === "'" || c === '"' || c === '`') { q = c; cur += c; continue; }
    if (c === '(' || c === '[' || c === '{') { depth++; cur += c; continue; }
    if (c === ')' || c === ']' || c === '}') { depth = Math.max(0, depth - 1); cur += c; continue; }
    if (c === ',' && depth === 0) {
      parts.push(cur.trim());
      cur = '';
      continue;
    }
    cur += c;
  }
  if (cur.trim()) parts.push(cur.trim());
  return parts;
}

function extractStringLiterals(expr) {
  const out = [];
  // 일반 따옴표 문자열 + Perl q(...)/qq(...)
  const re = /(['"`])((?:\\.|(?!\1)[^\\])*)\1|\bqq?\s*\(([^)]*)\)/g;
  let m;
  while ((m = re.exec(expr)) !== null) {
    out.push(m[2] ?? m[3] ?? '');
  }
  return out;
}

function collectSimpleVarAssignments(code) {
  const vars = new Map();
  const re = /(?:^|[;\n])\s*(?:(?:const|let|var|my)\s+)?(\$?[A-Za-z_]\w*)\s*=\s*([^\n;]+)/g;
  let m;
  while ((m = re.exec(code)) !== null) {
    const lits = extractStringLiterals(m[2]);
    if (lits.length > 0) vars.set(m[1], lits);
  }
  return vars;
}

function resolveArgStrings(argExpr, vars) {
  const direct = extractStringLiterals(argExpr);
  if (direct.length > 0) return direct;
  const id = argExpr.trim().replace(/^Path\s*\(\s*([^)]+)\s*\)$/, '$1').trim();
  if (/^\$?[A-Za-z_]\w*$/.test(id) && vars.has(id)) return vars.get(id);
  return [];
}

function iterCallArgs(code, nameRe) {
  const calls = [];
  const re = new RegExp(nameRe.source, nameRe.flags.includes('g') ? nameRe.flags : nameRe.flags + 'g');
  let m;
  while ((m = re.exec(code)) !== null) {
    const openIdx = m.index + m[0].length - 1;
    const closeIdx = findMatchingParen(code, openIdx);
    if (closeIdx > openIdx) {
      calls.push({ match: m, argText: code.slice(openIdx + 1, closeIdx) });
    }
  }
  return calls;
}

export function getScriptVerdict(code, cwd, depth = 0) {
  if (depth > MAX_DEPTH) return MSG_BAD_INPUT;
  if (code == null || String(code).trim() === '') return null;
  const text = String(code);
  const vars = collectSimpleVarAssignments(text);

  // 1) 스크립트 안의 프로세스 실행 API (git commit/push 또는 셸 우회)
  const procRe = /\b(?:execSync|execFileSync|spawnSync|execFile|exec|spawn|subprocess\.(?:run|call|Popen|check_call|check_output)|os\.(?:system|popen)|system|Open3\.(?:capture\w*|popen\w*)|Process\.spawn|IO\.popen)\s*\(/g;
  for (const { argText } of iterCallArgs(text, procRe)) {
    const args = splitTopArgs(argText);
    // 배열 인자: subprocess.run(['git','commit','-m','x']) 또는 execFileSync('git', ['push'])
    for (const a of args) {
      const arrMatch = a.match(/^\[([\s\S]*)\]$/);
      if (arrMatch) {
        const items = extractStringLiterals(arrMatch[1]);
        if (items.length > 0) {
          const v = getCommandArgsVerdict(items, cwd, depth + 1);
          if (v) return v;
        }
      }
    }
    if (args.length >= 2) {
      const firstLits = resolveArgStrings(args[0], vars);
      const arrMatch = args[1].match(/^\[([\s\S]*)\]$/);
      if (firstLits.length === 1 && arrMatch) {
        const v = getCommandArgsVerdict([firstLits[0], ...extractStringLiterals(arrMatch[1])], cwd, depth + 1);
        if (v) return v;
      }
    }
    // 문자열 명령: execSync('git push'), os.system("git commit -m x")
    if (args.length >= 1) {
      for (const s of resolveArgStrings(args[0], vars)) {
        const v = getCommandVerdict(s, cwd, depth + 1);
        if (v) return v;
      }
    }
  }
  // 괄호 없는 Ruby/Perl system 'git', 'push' 또는 qx(...)
  for (const m of text.matchAll(/\b(?:system|exec)\s+([^;\n]+)/g)) {
    const lits = extractStringLiterals(m[1]);
    if (lits.length === 1) {
      const v = getCommandVerdict(lits[0], cwd, depth + 1);
      if (v) return v;
    } else if (lits.length > 1) {
      const v = getCommandArgsVerdict(lits, cwd, depth + 1);
      if (v) return v;
    }
  }
  for (const m of text.matchAll(/\bqx\s*\(([^)]+)\)/g)) {
    const v = getCommandVerdict(m[1], cwd, depth + 1);
    if (v) return v;
  }

  // 2) 단일 경로 쓰기·삭제 API: 첫 번째 인자만 경로로 검사 (본문에 적힌 .env 문자열 오탐 방지)
  const singlePathWriteRe = /\b(?:writeFileSync|writeFile|appendFileSync|appendFile|createWriteStream|rmSync|rm|unlinkSync|unlink|truncateSync|truncate|remove|File\.write|IO\.write|File\.binwrite|File\.delete|File\.unlink|File\.truncate|FileUtils\.(?:rm|rm_f|rm_rf|touch)|spew(?:_utf8|_raw)?)\s*\(/g;
  for (const { argText } of iterCallArgs(text, singlePathWriteRe)) {
    const args = splitTopArgs(argText);
    if (args.length === 0) continue;
    for (const target of resolveArgStrings(args[0], vars)) {
      const v = checkProtectedTargetString(target, cwd);
      if (v) return v;
    }
  }

  // 3) 두 경로 이동·복사 API: 첫째·둘째 인자 모두 경로로 검사
  const twoPathWriteRe = /\b(?:renameSync|rename|replace|copyFileSync|copyFile|cpSync|copyfile|copy2|copy|move|File\.rename|FileUtils\.(?:cp|mv|install))\s*\(/g;
  for (const { argText } of iterCallArgs(text, twoPathWriteRe)) {
    const args = splitTopArgs(argText);
    for (const a of args.slice(0, 2)) {
      for (const target of resolveArgStrings(a, vars)) {
        const v = checkProtectedTargetString(target, cwd);
        if (v) return v;
      }
    }
  }

  // 4) open / openSync / File.open: 쓰기·추가·생성 모드일 때만 첫 번째 경로 인자 검사
  const openCallRe = /\b(?:File\.open|openSync|open)\s*\(/g;
  for (const { argText } of iterCallArgs(text, openCallRe)) {
    const args = splitTopArgs(argText);
    if (args.length < 2) continue;
    const modeArgs = args.slice(1).join(',');
    const isWriteMode = /['"][^'"]*[wax+][^'"]*['"]|\bO_(?:WRONLY|RDWR|CREAT|TRUNC|APPEND)\b/.test(modeArgs);
    if (!isWriteMode) continue;
    for (const target of resolveArgStrings(args[0], vars)) {
      const v = checkProtectedTargetString(target, cwd);
      if (v) return v;
    }
  }

  // 5) Python Path(...).write_text / write_bytes / unlink / rename / replace
  for (const m of text.matchAll(/\bPath\s*\(([^)]+)\)\s*\.(write_text|write_bytes|unlink|rename|replace|open)\s*\(/g)) {
    if (m[2] === 'open') {
      const openIdx = m.index + m[0].length - 1;
      const closeIdx = findMatchingParen(text, openIdx);
      const inner = closeIdx > openIdx ? text.slice(openIdx + 1, closeIdx) : '';
      if (!/['"][^'"]*[wax+][^'"]*['"]/.test(inner)) continue;
    }
    for (const target of resolveArgStrings(m[1], vars)) {
      const v = checkProtectedTargetString(target, cwd);
      if (v) return v;
    }
  }
  // 변수.write_text(...) / 변수.unlink(...)
  for (const m of text.matchAll(/\b([A-Za-z_]\w*)\s*\.(?:write_text|write_bytes|unlink|rename|replace)\s*\(/g)) {
    if (vars.has(m[1])) {
      for (const target of vars.get(m[1])) {
        const v = checkProtectedTargetString(target, cwd);
        if (v) return v;
      }
    }
  }

  // 6) Perl 괄호 없는 open F, q(>.env) / open my $fh, '>', '.env'
  for (const m of text.matchAll(/\bopen\s+([^;\n]+)/g)) {
    const clause = m[1];
    if (!/(?:>>?|\+[<>])/.test(clause)) continue;
    for (const target of extractStringLiterals(clause)) {
      const v = checkProtectedTargetString(target, cwd);
      if (v) return v;
    }
  }

  return null;
}

// ---- 명령어 배열 판정 (Codex ["powershell.exe","-NoProfile","-Command","..."] 등) ----

export function getCommandArgsVerdict(args, cwd, depth = 0) {
  if (depth > MAX_DEPTH) return MSG_BAD_INPUT;
  if (!Array.isArray(args) || args.length === 0) return null;
  const words = args.map((a) => {
    const s = String(a);
    return { value: s, raw: s, quoted: true };
  });
  const seg = { prevSep: '', words };
  const segVerdict = evalSegment(seg, null, true, cwd, depth);
  if (segVerdict) return segVerdict;

  // 직접 쓰기 명령 배열(["rm", ".env"], ["cp", "a", "V1__init.sql"]) 검사
  const cmdLine = words.map((w) => w.value).join(' ');
  const wText = cmdLine.replace(/(\d*|&)>>?\s*(&\d+|\$null|\/dev\/null|nul\b)/gi, '');
  if (!WRITE_PATTERN.test(wText)) return null;
  return checkWriteTargets(words, cmdLine, cwd);
}

function checkWriteTargets(words, fullText, cwd) {
  const slashFull = toSlash(fullText);
  if (ENV_TOKEN_PATTERN.test(slashFull)) return MSG_ENV;

  const exactMigLeaves = new Set(slashFull.match(MIGRATION_LEAF_PATTERN) || []);
  const globMigRegexes = [];

  for (const tok of words) {
    const val = toSlash(tok.value);
    if (ENV_TOKEN_PATTERN.test(val)) return MSG_ENV;

    // .env 글로브 검사 (.en?, .env*, .[e]nv 등 — 점으로 시작하는 글로브만)
    const leaf = normalizeLeaf(val.slice(val.lastIndexOf('/') + 1));
    if (leaf.startsWith('.') && /[*?[]/.test(leaf)) {
      const re = globToRegex(leaf);
      if (re && ENV_PROBE_NAMES.some((probe) => re.test(probe))) return MSG_ENV;
    }

    // 마이그레이션 파일명(정확 이름 + V1*.sql 같은 글로브)
    for (const m of val.match(MIGRATION_LEAF_PATTERN) || []) exactMigLeaves.add(m);
    if (/[*?[]/.test(leaf) && MIGRATION_GLOB_PATTERN.test(leaf)) {
      const re = globToRegex(leaf);
      if (re) globMigRegexes.push(re);
    }
  }

  return checkMigrationNames([...exactMigLeaves], globMigRegexes, cwd);
}

// Bash/PowerShell/run_command 명령 문장을 검사한다. 막아야 하면 사유 문장, 아니면 null.
export function getCommandVerdict(command, cwd, depth = 0) {
  if (depth > MAX_DEPTH) return MSG_BAD_INPUT;
  if (command == null) return null;
  if (Array.isArray(command)) return getCommandArgsVerdict(command, cwd, depth);
  if (String(command).trim() === '') return null;

  // 1) heredoc 본문을 분리해 본문 텍스트가 바깥 셸 명령으로 오탐되지 않게 한다.
  //    단, bash/sh/python/node 등 실행기에 넘겨지는 heredoc 본문은 직접 검사한다.
  const { outer, heredocs } = extractHeredocs(String(command));
  for (const h of heredocs) {
    // 비인용 heredoc(<<EOF/<<-EOF)은 일반 명령(cat 등)에서도 POSIX 셸이 본문의 $(...)·백틱 치환을 실행한다.
    if (!h.quoted) {
      for (const sub of extractExpandableSubstitutions(h.body, true)) {
        const v = getCommandVerdict(sub, cwd, depth + 1);
        if (v) return v;
      }
    }
    const headerScan = scanShell(h.header);
    for (const seg of headerScan.segments) {
      const idx = stripLeadingPrefixes(seg.words);
      if (idx >= seg.words.length) continue;
      const cmdName = cmdBaseName(seg.words[idx].value);
      if (HEREDOC_SHELL_CMDS.has(cmdName)) {
        const v = getCommandVerdict(h.body, cwd, depth + 1);
        if (v) return v;
      } else if (SCRIPT_RUNTIMES.has(cmdName) || isPythonName(cmdName)) {
        const v = getScriptVerdict(h.body, cwd, depth + 1);
        if (v) return v;
      }
    }
  }

  // 2) 원본 문자열에서 따옴표·이스케이프(\")·줄이음(\+줄바꿈)·명령 치환($(..), `..`)을 먼저 파싱한다.
  const { unquoted, substitutions, segments } = scanShell(outer);

  // 3) 명령 치환($(..), `..`) 내부를 재귀 검사한다.
  for (const sub of substitutions) {
    const v = getCommandVerdict(sub, cwd, depth + 1);
    if (v) return v;
  }

  // 4) 세그먼트별 실행 명령 검사(git commit/push/plumbing/alias, 중첩 셸, eval, Start-Process, xargs, 스크립트 런타임)
  for (let i = 0; i < segments.length; i++) {
    const v = evalSegment(segments[i], i > 0 ? segments[i - 1] : null, false, cwd, depth);
    if (v) return v;
  }

  // 5) 쓰기 표지: 2>&1, 2>$null, >/dev/null 같은 리다이렉트는 쓰기가 아니다.
  const w = unquoted.replace(/(\d*|&)>>?\s*(&\d+|\$null|\/dev\/null|nul\b)/gi, '');
  if (!WRITE_PATTERN.test(w)) return null;

  const allWords = segments.flatMap((s) => s.words);
  return checkWriteTargets(allWords, outer, cwd);
}

// Codex apply_patch 본문에서 바뀌는 파일 경로를 뽑는다(*** Add/Update/Delete File:, *** Move to:).
export function getPatchPaths(patchText) {
  const paths = [];
  for (const m of String(patchText).matchAll(/^\*\*\* (?:(?:Add|Update|Delete) File|Move to): (.+)$/gm)) {
    paths.push(m[1].trim());
  }
  return paths;
}
