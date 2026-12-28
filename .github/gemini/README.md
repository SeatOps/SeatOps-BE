# Gemini 자동 코드 리뷰

- 워크플로: `.github/workflows/gemini-review.yml`
- 모델 호출·GitHub 댓글: `review.py`
- 기준: `rules/common.md`, `rules/seatops.md`
- Secret: 저장소 Actions의 `GEMINI_API_KEY`

모든 브랜치 push와 `develop`·`main` 대상 PR을 검토한다. 새 브랜치의 첫 push는
`develop`과 갈라진 지점부터 비교한다. `develop`·`main` 대상 열린 PR의 브랜치 push는
PR 이벤트에서 처리해 Gemini 호출을 중복하지 않는다. PR 댓글은 같은 커밋에 한 번만
남기며, PR이 없는 push의 결과는 Actions 실행 요약에 남긴다. Draft PR은 건너뛴다.

PR에서 변경된 코드를 실행하지 않는다. 리뷰 스크립트는 PR의 보호된 대상 커밋에서,
push에서는 보호된 `develop`에서 체크아웃한다. 첫 도입 PR은 대상 브랜치에
스크립트가 아직 없으므로 검토를 건너뛰고, 병합 후부터 실행한다.

GitHub Actions는 로컬 옵시디언 볼트에 접근하지 않는다. `rules/seatops.md`는
2026-12-28까지 확정된 기능·API·ERD 결정을 발췌한 기준이다. 팀 결정이 바뀌면
관련 기능·API 명세를 확인하고 이 파일도 갱신한다. 전체 문서 원문을 올리지 않는다.
CodeRabbit과 Gemini는 각각 별도로 PR을 검토하므로 두 결과가 함께 표시된다.

변경 텍스트 diff는 `src/main`, 그 밖의 `src`, 나머지 순서로 최대 40개 파일·4만 자를
보낸다. 바이너리·삭제 파일과 한도를 넘긴 파일은 이름(최대 20개)과 개수를 표시한다. 모델은 최대 5건의 근거 있는 문제를
제시하며 자동 승인·머지 판정으로 사용하지 않는다.

로컬 검사:

```bash
python3 -m unittest discover -s .github/gemini/tests -v
```
