#!/usr/bin/env bash
set -euo pipefail

if [[ "${GITHUB_ACTIONS:-}" != true || ! "${GITHUB_RUN_ID:-}" =~ ^[0-9]+$ ||
      ! "${GITHUB_RUN_ATTEMPT:-}" =~ ^[0-9]+$ ]]; then
  echo "Este ensayo solo se ejecuta en un runner de GitHub Actions aislado." >&2
  exit 1
fi

root="$(pwd)"
infra="$root/infra/eft"
tmp="$(mktemp -d)"
project="cloro-ci-${GITHUB_RUN_ID}-${GITHUB_RUN_ATTEMPT}"
compose=(docker compose --project-name "$project" --env-file "$tmp/compose.env"
  -f "$infra/compose.yaml" -f "$infra/compose.ci.yaml")
cleanup() {
  "${compose[@]}" down --volumes --remove-orphans >/dev/null 2>&1 || true
  rm -rf "$tmp"
}
trap cleanup EXIT

password="$(openssl rand -hex 24)"
db_password="$(openssl rand -hex 24)"
root_password="$(openssl rand -hex 24)"
jwt_secret="$(openssl rand -base64 48 | tr -d '\n')"
for secret in "$password" "$db_password" "$root_password" "$jwt_secret"; do
  echo "::add-mask::$secret"
done
umask 077
cat > "$tmp/compose.env" <<EOF
EFT_FQDN=localhost
EFT_DB_PASSWORD=$db_password
EFT_DB_ROOT_PASSWORD=$root_password
EFT_JWT_SECRET=$jwt_secret
EFT_SCHEMA_ACTION=update
CLORO_CI_PASSWORD=$password
EOF

mkdir -p "$infra/runtime"
cp "$root/backend/target/medicion-cloro-api-0.0.1-SNAPSHOT.jar" "$infra/runtime/cloro.jar"
cp -a "$root/pwa/dist" "$infra/runtime/pwa"

"${compose[@]}" config --quiet
"${compose[@]}" up -d
ready=false
for attempt in $(seq 1 120); do
  if curl --fail --silent --insecure https://localhost:18443/actuator/health |
      grep -q '"status":"UP"'; then
    ready=true
    break
  fi
  sleep 3
done
if [[ "$ready" != true ]]; then
  "${compose[@]}" ps
  echo "La API o el gateway no alcanzaron el estado saludable." >&2
  exit 1
fi
curl --fail --silent --insecure https://localhost:18443/ | grep -q 'id="root"'
export CLORO_E2E_URL=https://localhost:18443
export CLORO_E2E_PASSWORD="$password"
export CLORO_E2E_ALLOW_WRITES=synthetic-local
export CLORO_E2E_INSECURE_LOCAL_CERT=1
python "$root/pwa/scripts/e2e-browser.py"
echo "Compose, MySQL, API, gateway y PWA verificados con datos sintéticos."
