#!/usr/bin/env bash
# 기존 Flyway 마이그레이션(V*.sql)이 수정·삭제·이름변경됐는지 검사한다.
# 사용법: .github/scripts/check-migrations.sh <base-ref>   (예: origin/develop)
# - base-ref와의 분기점(merge-base) 이후 변경만 본다. 새 V 파일 추가(A)만 있으면 통과한다.
# - 이름변경은 --no-renames로 "옛 파일 삭제(D) + 새 파일 추가(A)"로 보기 때문에 삭제로 걸린다.
set -euo pipefail

BASE_REF="${1:?사용법: $0 <base-ref> (예: origin/develop)}"
MIGRATION_PATTERN='^src/main/resources/db/migration/(.+/)?V[^/]*\.sql$'

if ! git rev-parse --verify --quiet "${BASE_REF}^{commit}" > /dev/null; then
  echo "기준 브랜치 '${BASE_REF}'를 찾을 수 없습니다. fetch-depth: 0 으로 체크아웃했는지 확인하세요." >&2
  exit 2
fi

# 상태(A/M/D)와 경로를 탭으로 구분해 한 줄씩 출력. 한글 경로가 깨지지 않게 quotepath를 끈다.
changes="$(git -c core.quotepath=false diff --no-renames --name-status "${BASE_REF}...HEAD" || true)"

violations=""
while IFS=$'\t' read -r status path; do
  [[ -z "${status}" ]] && continue
  [[ "${path}" =~ ${MIGRATION_PATTERN} ]] || continue
  [[ "${status}" == "A" ]] && continue
  violations+="  ${status}  ${path}"$'\n'
done <<< "${changes}"

if [[ -n "${violations}" ]]; then
  echo "::error::기존 마이그레이션 파일은 수정할 수 없습니다. 새 V 파일을 추가하세요."
  echo "기존 마이그레이션 파일은 수정할 수 없습니다. 새 V 파일을 추가하세요."
  echo "(M=수정, D=삭제 또는 이름변경) 문제가 된 파일:"
  printf '%s' "${violations}"
  exit 1
fi

echo "통과: ${BASE_REF} 대비 기존 마이그레이션 변경 없음 (새 V 파일 추가만 허용)."
