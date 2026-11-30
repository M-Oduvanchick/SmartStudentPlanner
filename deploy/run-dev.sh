#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
sha=${1:-}
if [[ ! $sha =~ ^[0-9a-f]{40}$ || $sha != "$(git rev-parse HEAD)" ]]; then
  echo 'Pass the full SHA of the published dev commit and check out that commit first.' >&2
  exit 2
fi

image_repository=${PLANNER_IMAGE_REPOSITORY:-ghcr.io/m-oduvanchick/smartstudentplanner}
export BACKEND_IMAGE="${image_repository}-backend:${sha}"
export LINUX_IMAGE="${image_repository}-linux:${sha}"
export COMPOSE_PROJECT_NAME="${COMPOSE_PROJECT_NAME:-smart-student-dev}"

compose=(docker compose -f compose.yaml -f deploy/compose.demo.yaml --profile demo)
shift
if (( $# )); then
  exec "${compose[@]}" "$@"
fi

"${compose[@]}" pull postgres backend linux
"${compose[@]}" up --detach --no-build --pull never --wait --wait-timeout 120 \
  postgres backend schedule-refresh schedule-source
printf 'Deployed commit %s\n' "$sha"
