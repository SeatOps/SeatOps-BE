# Gemini 자동 코드 리뷰

- 워크플로: `.github/workflows/gemini-review.yml`
- 모델 호출·GitHub 댓글: `review.py`
- 기준: `rules/common.md`, `rules/seatops.md`
- Secret: GitHub Actions의 `gemini-review` 환경에만 `GEMINI_REVIEW_API_KEY` 등록

`develop`·`main` 대상 같은 저장소 PR을 열거나 다시 열 때, 커밋을 갱신할 때,
초안을 검토 준비 상태로 바꿀 때 실행한다. 초안과 fork PR은 건너뛴다.

현재 PR 커밋에서 CodeRabbit 앱이 남긴 최신 검사를 최대 5분 기다린다. 완료된
검사 제목이 `Review rate limited`일 때만 Gemini Helium(`gemini-helium`)을 호출한다.
완료된 검사가 없으면 CodeRabbit 봇이 같은 커밋에 남긴 최종 커밋 상태도 확인한다.
리뷰 성공, 체험판 요금 오류, 다른 사유로 건너뜀, 검사 누락, 시간 초과는 Actions 실행
요약에 남긴다. Gemini의 일시적인 5xx 오류는 최대 2회 재시도하며, 429는 실행 실패로
기록한다.

`pull_request_target`에서 대상 브랜치의 워크플로와 리뷰용 코드를 실행한다.
`gemini-review` 환경의 배포 브랜치는 보호된 `main`과 `develop`으로 제한한다. 워크플로 및 검토 코드가
대상 브랜치에 반영되고 환경 Secret이 등록된 뒤 호출할 수 있다. 기존 저장소 수준
`GEMINI_API_KEY`는 전환 검증 뒤 폐기한다.

모델 호출과 댓글 게시 전 PR의 현재 커밋을 확인하고, 이미 리뷰 댓글이 있는 커밋은
건너뛴다. 비밀 파일 경로나 자격 증명 의심 문자열을 발견하면 Gemini 검토를 건너뛰고
값이나 파일명을 기록하지 않는다. 환경 변수 참조 및 예시 값은 허용한다. 패턴 검사는
일반적인 자격 증명을 대상으로 한다.

GitHub Actions는 로컬 옵시디언 볼트에 접근하지 않는다. `rules/seatops.md`는
2026-12-28까지 확정된 기능·API·ERD 결정을 발췌한 기준이다. 팀 결정이 바뀌면
관련 기능·API 명세를 확인하고 이 파일도 갱신한다. 전체 문서 원문을 올리지 않는다.

`src/` 아래 Java·SQL 변경은 최대 20만 자까지 담는다. 테스트와 Flyway 마이그레이션을
포함하고 `src/main/` 파일을 우선한다. 그 외 파일의 텍스트 diff에는 별도로 최대 4만 자를
배정한다. 두 범위의 diff를 한 요청으로 보낸다. PR 파일 목록은 GitHub API 상한인
3,000개까지 조회한다. 삭제됐거나 텍스트 diff가 없거나 한도를 넘긴 파일은 이름
(최대 20개)과 개수를 표시하며, API 상한으로 미조회한 파일도 개수에 포함한다.
모델은 최대 5건의 근거 있는 문제를 제시하며 자동 승인·머지 판정으로 사용하지 않는다.

로컬 검사:

```bash
python3 -m unittest discover -s .github/gemini/tests -v
```
