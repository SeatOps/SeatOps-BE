// SeatOps AI 차단 훅 진입점 (Node 18 이상, 외부 패키지 없음). Windows·macOS 공용.
// 사용: node .agents/hooks/guard.mjs <claude|antigravity|codex>  (stdin 으로 도구의 PreToolUse JSON)
//
// 도구별 입출력
// - claude:      입력 {tool_name, tool_input:{command|file_path}, cwd}
//                차단 = hookSpecificOutput.permissionDecision "deny" JSON, 허용 = 출력 없음
// - antigravity: 입력 {toolCall:{name, args:{CommandLine | Script | 경로 인자...}}, cwd}. 작업 폴더는 .agents/
//                차단 = {"decision":"deny","reason":...}, 허용 = {} (명시적 "allow" 는 사용자 승인 절차까지 건너뛰므로 쓰지 않는다)
// - codex:       입력 {tool_name: Bash|apply_patch, tool_input:{command}, cwd}. apply_patch 는 패치 본문에서 경로를 뽑는다.
//                차단 = claude 와 같은 형식, 허용 = 출력 없음
//
// 입력을 못 읽거나, 도구 입력 칸(tool_input / toolCall.args)이 없거나, 판정 중 오류가 나면 막는다(fail-closed). 항상 exit 0 으로 끝낸다.
import { readFileSync } from 'node:fs';
import { getCommandArgsVerdict, getCommandVerdict, getPathVerdict, getPatchPaths, getScriptVerdict, MSG_BAD_INPUT } from './guard-lib.mjs';

const tool = process.argv[2];

// 한글이 stdout 인코딩에 깨지지 않도록 ASCII(\uXXXX)로만 JSON 을 만든다.
const asciiJson = (obj) => JSON.stringify(obj).replace(/[\u007f-\uffff]/g, (ch) => '\\u' + ch.charCodeAt(0).toString(16).padStart(4, '0'));
const hookDeny = (reason) => asciiJson({ hookSpecificOutput: { hookEventName: 'PreToolUse', permissionDecision: 'deny', permissionDecisionReason: reason } });

const str = (v) => (typeof v === 'string' ? v : null);

function claudeVerdict(input) {
  const cwd = str(input.cwd) ?? '';
  const ti = input.tool_input;
  if (!ti || typeof ti !== 'object') throw new Error('tool_input 없음');
  let verdict = null;
  if (str(ti.command) !== null) verdict = getCommandVerdict(ti.command, cwd);
  if (!verdict && str(ti.file_path) !== null) verdict = getPathVerdict(ti.file_path, cwd);
  return verdict;
}

function antigravityVerdict(input) {
  const args = input?.toolCall?.args;
  if (!args || typeof args !== 'object') throw new Error('toolCall.args 없음');
  const cwd = str(input.cwd) ?? '';
  const toolName = str(input?.toolCall?.name) ?? '';
  for (const [name, value] of Object.entries(args)) {
    if (typeof value !== 'string') continue;
    let verdict = null;
    if (/command|cmd/i.test(name)) {
      verdict = getCommandVerdict(value, cwd);
    } else if (toolName === 'run_workflow' && /^script$/i.test(name)) {
      verdict = getScriptVerdict(value, cwd);
    } else if (/(path|file|uri)$/i.test(name) && !/[\r\n]/.test(value) && !(toolName === 'run_workflow' && /^scriptpath$/i.test(name))) {
      // 이름이 path/file/uri 로 끝나는 인자만 경로다. edit_file 의 Target(바꿀 본문)은 경로가 아니다.
      verdict = getPathVerdict(value, cwd);
    }
    if (verdict) return verdict;
  }
  return null;
}

function codexVerdict(input) {
  const cwd = str(input.cwd) ?? '';
  const ti = input.tool_input;
  if (!ti || typeof ti !== 'object') throw new Error('tool_input 없음');
  if (/^(apply_patch|Edit|Write)$/.test(String(input.tool_name))) {
    // 패치 본문이 어느 필드로 오든 찾도록 문자열 값 전체에서 파일 머리줄을 찾는다.
    for (const value of Object.values(ti)) {
      if (typeof value !== 'string') continue;
      for (const p of getPatchPaths(value)) {
        const verdict = getPathVerdict(p, cwd);
        if (verdict) return verdict;
      }
    }
    return str(ti.file_path) !== null ? getPathVerdict(ti.file_path, cwd) : null;
  }
  // Codex 셸 명령은 문자열 또는 ["powershell.exe","-NoProfile","-Command","..."] 같은 배열로 올 수 있다.
  if (Array.isArray(ti.command)) return getCommandArgsVerdict(ti.command, cwd);
  const text = str(ti.command);
  return text !== null ? getCommandVerdict(text, cwd) : null;
}

const HANDLERS = {
  claude: { verdict: claudeVerdict, deny: hookDeny, allow: null },
  codex: { verdict: codexVerdict, deny: hookDeny, allow: null },
  antigravity: { verdict: antigravityVerdict, deny: (reason) => asciiJson({ decision: 'deny', reason }), allow: '{}' },
};

// process.exit() 는 파이프 stdout 이 다 비워지기 전에 끝낼 수 있어 쓰지 않는다(exitCode 만 정한다).
const handler = HANDLERS[tool];
if (!handler) {
  // 설정 오류: 0 이 아닌 종료 코드로 알린다(Claude 는 onFailure:block 으로 막는다).
  process.stderr.write('guard.mjs: 도구 이름(claude|antigravity|codex)을 인자로 주세요.\n');
  process.exitCode = 2;
} else {
  let verdict;
  try {
    const raw = readFileSync(0, 'utf8').replace(/^\uFEFF/, '');
    const input = JSON.parse(raw);
    if (!input || typeof input !== 'object' || Array.isArray(input)) throw new Error('not an object');
    verdict = handler.verdict(input);
  } catch {
    verdict = MSG_BAD_INPUT;
  }
  if (verdict) process.stdout.write(handler.deny(verdict));
  else if (handler.allow) process.stdout.write(handler.allow);
}
