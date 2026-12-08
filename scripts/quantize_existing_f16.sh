#!/usr/bin/env bash
# New helper using the quantization-report commit, not a recovered original script.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SOURCE="$ROOT/.local/llama.cpp-quantization"
INPUT="${1:?Usage: bash scripts/quantize_existing_f16.sh INPUT.gguf OUTPUT.gguf Q8_0|Q4_K_M|Q5_K_M}"
OUTPUT="${2:?Output GGUF required}"
TYPE="${3:-Q8_0}"
case "$TYPE" in Q8_0|Q4_K_M|Q5_K_M) ;; *) echo 'Unsupported quantization type' >&2; exit 2 ;; esac
if [[ ! -x "$SOURCE/build/bin/llama-quantize" ]]; then
  mkdir -p "$SOURCE"
  ARCHIVE="$(find "$ROOT/third_party" -maxdepth 1 -name 'llama.cpp-quantization-*.tar.gz' -print -quit)"
  test -n "$ARCHIVE"
  tar -xzf "$ARCHIVE" -C "$SOURCE" --strip-components=1
  cmake -S "$SOURCE" -B "$SOURCE/build" -DCMAKE_BUILD_TYPE=Release -DGGML_CUDA=OFF
  cmake --build "$SOURCE/build" --target llama-quantize -j "${THREADS:-4}"
fi
exec "$SOURCE/build/bin/llama-quantize" "$INPUT" "$OUTPUT" "$TYPE" "${THREADS:-4}"
