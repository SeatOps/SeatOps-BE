# Gemini 자동 코드 리뷰

- 워크플로: `.github/workflows/gemini-review.yml`
- 모델 호출·GitHub 댓글: `review.py`
- 기준: `rules/common.md`, `rules/seatops.md`
- Secret: 저장소 Actions의 `GEMINI_API_KEY`

`develop`·`main` 대상 같은 저장소 PR을 열거나 다시 열 때, 커밋을 갱신할 때,
초안을 검토 준비 상태로 바꿀 때 실행한다. 초안과 fork PR은 건너뛴다.

현재 PR 커밋에서 CodeRabbit 앱이 남긴 최신 검사를 최대 15분 기다린다. 완료된
검사 제목이 `Review rate limited`일 때만 Gemini Helium(`gemini-helium`)을 호출한다.
리뷰 성공, 체험판 요금 오류, 다른 사유로 건너뜀, 검사 누락, 시간 초과는 Actions 실행
요약에 남긴다. Gemini의 일시적인 5xx 오류는 최대 2회 재시도하며, 429는 실행 실패로
기록한다.

리뷰 스크립트는 PR 대상 커밋에서 체크아웃하고 PR에서 변경된 코드는 실행하지 않는다.
대체 리뷰가 대상 브랜치에 병합된 뒤부터 호출한다. 모델 호출과 댓글 게시 전 PR의
현재 커밋을 확인하고, 이미 리뷰 댓글이 있는 커밋은 건너뛴다.

GitHub Actions는 로컬 옵시디언 볼트에 접근하지 않는다. `rules/seatops.md`는
2026-12-28까지 확정된 기능·API·ERD 결정을 발췌한 기준이다. 팀 결정이 바뀌면
관련 기능·API 명세를 확인하고 이 파일도 갱신한다. 전체 문서 원문을 올리지 않는다.

`src/` 아래 Java·SQL 변경은 최대 20만 자까지 담는다. 테스트와 Flyway 마이그레이션을
포함하고 `src/main/` 파일을 우선한다. 그 외 파일의 텍스트 diff에는 별도로 최대 4만 자를
배정한다. 두 범위의 diff를 한 요청으로 보낸다. 삭제됐거나 텍스트 diff가 없거나
한도를 넘긴 파일은 이름(최대 20개)과 개수를 표시한다.
모델은 최대 5건의 근거 있는 문제를 제시하며 자동 승인·머지 판정으로 사용하지 않는다.

로컬 검사:

```bash
python3 -m unittest discover -s .github/gemini/tests -v
```
