#!/usr/bin/env sh
set -eu

if [ $# -lt 1 ] || [ $# -gt 2 ]; then
    echo "Usage: update.sh <image> [registry user, token on standard input]" >&2
    exit 2
fi

image=$1
repository=${image%:*}
cd "$(dirname "$0")"

if [ ! -f .env ]; then
    echo "No .env in $(pwd): set up the stack first, see docs/DEPLOY.md." >&2
    exit 1
fi

if [ $# -eq 2 ]; then
    registry=${image%%/*}
    docker login "$registry" --username "$2" --password-stdin >/dev/null
    trap 'docker logout "$registry" >/dev/null 2>&1 || true' EXIT
fi

MNEMA_VAULT_IMAGE=$image docker compose pull vault
docker image inspect "$image" >/dev/null

umask 077
grep -v '^MNEMA_VAULT_IMAGE=' .env > .env.next || true
printf 'MNEMA_VAULT_IMAGE=%s\n' "$image" >> .env.next
mv .env.next .env

docker compose up -d --no-build --remove-orphans --wait --wait-timeout 180

docker image ls --format '{{.Repository}}:{{.Tag}}' "$repository" \
    | grep -vxF "$image" \
    | tail -n +4 \
    | xargs -r docker image rm >/dev/null 2>&1 || true

echo "The vault server runs $image."
