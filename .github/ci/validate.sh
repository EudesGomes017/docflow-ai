#!/usr/bin/env bash
set -euo pipefail

for path in AGENTS.md backend/gradlew backend/gradlew.bat backend/build.gradle.kts \
  backend/settings.gradle.kts backend/gradle.properties backend/gradle/wrapper/gradle-wrapper.jar \
  backend/gradle/wrapper/gradle-wrapper.properties backend/infra/compose.yaml; do
  test -f "$path" || { printf 'Arquivo ausente: %s\n' "$path" >&2; exit 1; }
done

if grep -q $'\r' backend/gradlew; then
  echo 'O wrapper Linux deve usar LF.' >&2
  exit 1
fi
bash -n backend/gradlew
bash -n backend/infra/postgres/10-docflow-bootstrap.sh
grep -Eq '^distributionUrl=https\\://services\.gradle\.org/distributions/gradle-[0-9.]+-bin\.zip$' backend/gradle/wrapper/gradle-wrapper.properties
grep -Eq '^distributionSha256Sum=[[:xdigit:]]{64}$' backend/gradle/wrapper/gradle-wrapper.properties
test -z "$(git ls-files -- ':(glob)**/pom.xml')"
python3 .github/ci/check-docs.py

docker compose -f backend/infra/compose.yaml config --quiet
docker compose -f backend/infra/compose.yaml --profile backend config --format json \
  | python3 .github/ci/check-compose.py
docker compose -f backend/infra/compose.yaml -f backend/infra/compose.traefik.yaml \
  --profile proxy config --format json | python3 .github/ci/check-compose.py
