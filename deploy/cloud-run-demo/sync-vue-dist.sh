#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT_DIR/frontend"
npm ci
VITE_DEMO_MODE=true npm run build
rm -rf "$ROOT_DIR/deploy/cloud-run-demo/public"
cp -r dist "$ROOT_DIR/deploy/cloud-run-demo/public"
echo "Synced compiled Vue 3 demo bundle into deploy/cloud-run-demo/public"
