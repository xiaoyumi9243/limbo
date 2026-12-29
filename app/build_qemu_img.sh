#!/usr/bin/env bash
# Kept for compatibility. The full build logic lives in the package scripts.
exec "$(dirname "$0")/../scripts/build-qemu-img.sh" "$@"
