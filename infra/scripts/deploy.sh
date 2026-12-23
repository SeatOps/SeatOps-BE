#!/usr/bin/env bash
# 블루그린 무중단 배포. 서버의 ~/chackong 에서 CD가 실행한다. 손으로 롤백할 때도 같다.
#   사용: ./scripts/deploy.sh sha-abc1234
# 순서: 쉬고 있는 색으로 새 버전 기동 → health UP 확인 → Caddy가 새 색으로 보냄 → 옛 색 종료
# mysql·redis·caddy는 compose 설정이 바뀐 경우가 아니면 다시 띄우지 않는다.
# 실패하면 새 색만 멈추고, 기존 색은 그대로 요청을 받는다.
set -euo pipefail

cd "$(dirname "$0")/.."

# CD와 손 롤백이 겹치지 않게 한 번에 하나만 돈다
exec 9>.deploy.lock
flock -n 9 || { echo "다른 배포가 진행 중입니다" >&2; exit 1; }

TAG="${1:?이미지 태그가 필요합니다. 예: ./scripts/deploy.sh sha-abc1234}"
IMAGE_REPO="${IMAGE_REPO:-$(grep -E '^IMAGE_REPO=' .env 2>/dev/null | tail -n1 | cut -d= -f2- | tr -d "'\"" || true)}"
: "${IMAGE_REPO:?.env 에 IMAGE_REPO 가 없습니다}"
export APP_IMAGE="${IMAGE_REPO}:${TAG}"
# blue·green은 profile "app"에 묶여 있다. stop·logs·exec 에서도 찾을 수 있게 켠다
export COMPOSE_PROFILES=app

# 지금 요청을 받는 색은 Caddy가 실제로 보고 있는 upstream.caddy 하나로만 판단한다
UPSTREAM=caddy/upstream.caddy
current="$(grep -oE 'app-(blue|green)' "$UPSTREAM" 2>/dev/null | head -n1 | sed 's/app-//' || true)"
if [ "$current" = "blue" ]; then next=green; else next=blue; fi
echo "배포: ${APP_IMAGE} (${current:-없음} → ${next})"

# 전환을 마치기 전에 스크립트가 어떤 이유로든 끝나면(실패, SSH 끊김) 새 색을 멈춘다
switched=false
cleanup() {
  if [ "$switched" != true ]; then
    echo "배포 실패. app-${next} 를 멈춥니다. 기존 ${current:-없음} 는 그대로입니다." >&2
    docker compose stop "app-${next}" >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

# 첫 배포에는 Caddy가 import 할 파일이 없으므로 만든다
if [ ! -f "$UPSTREAM" ]; then
  echo "reverse_proxy app-${next}:8080" > "$UPSTREAM"
fi

# MySQL은 누구나 쓸 수 있는 설정 파일을 보안상 무시한다. 복사 과정에서 권한이 넓어져도 적용되게 고정한다
chmod 644 mysql/conf.d/*.cnf
docker compose up -d --wait mysql redis caddy

# 수동 롤백 때 GHCR에서 못 받아도 서버에 남아 있는 이미지로 진행한다
if ! docker compose pull "app-${next}"; then
  docker image inspect "$APP_IMAGE" >/dev/null 2>&1 || { echo "이미지를 받을 수 없습니다: ${APP_IMAGE}" >&2; exit 1; }
  echo "pull 실패. 서버에 있는 ${APP_IMAGE} 로 진행합니다"
fi
docker compose up -d --no-deps "app-${next}"

echo "app-${next} health 확인 중 (최대 180초)"
healthy=false
for _ in $(seq 1 60); do
  resp="$(docker compose exec -T caddy wget -qO- -T 5 "http://app-${next}:8080/actuator/health" 2>/dev/null || true)"
  case "$resp" in
    *'"status":"UP"'*) healthy=true; break ;;
  esac
  sleep 3
done

if [ "$healthy" != true ]; then
  docker compose logs --tail 100 "app-${next}" >&2 || true
  exit 1
fi

# 새 설정을 임시 파일로 바꿔 넣고 reload. 실패하면 이전 설정으로 되돌린다
cp "$UPSTREAM" "${UPSTREAM}.bak"
echo "reverse_proxy app-${next}:8080" > "${UPSTREAM}.tmp"
mv -f "${UPSTREAM}.tmp" "$UPSTREAM"
if ! docker compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile; then
  mv -f "${UPSTREAM}.bak" "$UPSTREAM"
  docker compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile || true
  exit 1
fi
rm -f "${UPSTREAM}.bak"
switched=true
echo "Caddy가 app-${next} 로 전환됨"

if [ -n "$current" ]; then
  docker compose stop "app-${current}"
fi

# 롤백용으로 최근 5개 sha 이미지만 남기고 지운다. 지운 것도 GHCR에는 남아 있다
docker image ls "$IMAGE_REPO" --format '{{.Tag}}' | grep '^sha-' | grep -vx "$TAG" | tail -n +5 \
  | while read -r old; do docker image rm "${IMAGE_REPO}:${old}" >/dev/null 2>&1 || true; done || true
docker image prune -f >/dev/null
echo "배포 완료: ${APP_IMAGE}"
