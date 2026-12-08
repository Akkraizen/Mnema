#!/usr/bin/env sh
set -eu

release=${1:-build/release}
signers="$(cd "$(dirname "$0")/.." && pwd)/release/allowed_signers"

ssh-keygen -Y verify -f "$signers" -I release@mnema -n mnema-release -s "$release/SHA256SUMS.sig" < "$release/SHA256SUMS"
(cd "$release" && sha256sum -c SHA256SUMS)
