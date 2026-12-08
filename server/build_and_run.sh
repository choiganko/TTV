#!/usr/bin/env bash
# Added for repository reproducibility; not the original build-session script.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODE="${1:-serve}"
SOURCE="$ROOT/.local/llama.cpp-server"
BUILD="$SOURCE/build"
MODEL="${MODEL:-$HOME/ttv/ttv-hospital-sonnet-1b-Q8_0.gguf}"
THREADS="${THREADS:-4}"
PORT="${PORT:-8080}"
HOST="${HOST:-0.0.0.0}"
case "$MODE" in
  build)
    command -v cmake >/dev/null
    command -v c++ >/dev/null
    mkdir -p "$SOURCE"
    tar -xzf "$ROOT/third_party/llama.cpp-server-0fc7e1716f.tar.gz" -C "$SOURCE" --strip-components=1
    cmake -S "$SOURCE" -B "$BUILD" -DCMAKE_BUILD_TYPE=Release -DGGML_CUDA=OFF
    cmake --build "$BUILD" --config Release --target llama-server llama-bench llama-quantize -j "$THREADS"
    ;;
  serve)
    test -x "$BUILD/bin/llama-server" || { echo 'Run: bash server/build_and_run.sh build' >&2; exit 1; }
    test -f "$MODEL" || { echo 'Download model with scripts/download_models.py first.' >&2; exit 1; }
    exec "$BUILD/bin/llama-server" -m "$MODEL" --host "$HOST" --port "$PORT" --jinja --ctx-size 2048 --threads "$THREADS" --parallel 1 -ngl 0
    ;;
  bench)
    exec "$BUILD/bin/llama-bench" -m "$MODEL" -t "$THREADS" -ngl 0
    ;;
  *) echo 'Usage: bash server/build_and_run.sh build|serve|bench' >&2; exit 2 ;;
esac
