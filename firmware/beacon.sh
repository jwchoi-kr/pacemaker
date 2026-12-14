#!/bin/bash
set -euo pipefail
firmware_dir="$(cd "$(dirname "$0")" && pwd)"
project_dir="$(dirname "$firmware_dir")"
export PLATFORMIO_CORE_DIR="$project_dir/.tools/platformio"
pio="$project_dir/.tools/venv/bin/pio"

usage() {
  echo 'Usage: bash firmware/beacon.sh {setup|test|build|ports|upload PORT|monitor PORT}'
}

case "${1:-}" in
  setup)
    python3 -m venv "$project_dir/.tools/venv"
    "$project_dir/.tools/venv/bin/python" -m pip install --no-cache-dir platformio==6.1.18
    ;;
  test)
    test_bin="$(mktemp /tmp/shower-beacon-test.XXXXXX)"
    trap 'rm -f "$test_bin"' EXIT
    c++ -std=c++11 -Wall -Wextra -Werror -I"$firmware_dir/include" \
      "$firmware_dir/tests/test_payload.cpp" -o "$test_bin"
    "$test_bin"
    echo 'iBeacon payload tests passed.'
    ;;
  build|ports|upload|monitor)
    if [[ ! -x "$pio" ]]; then
      echo 'Run: bash firmware/beacon.sh setup' >&2
      exit 1
    fi
    case "$1" in
      build) "$pio" run -d "$firmware_dir" -e wm9002 ;;
      ports) "$pio" device list ;;
      upload|monitor)
        if [[ $# -ne 2 || "$2" != /dev/cu.* || ! -c "$2" ]]; then
          echo 'Specify an existing board port, e.g. /dev/cu.SLAB_USBtoUART (see ports).' >&2
          exit 2
        fi
        if [[ "$1" == upload ]]; then
          "$pio" run -d "$firmware_dir" -e wm9002 -t upload --upload-port "$2"
        else
          "$pio" device monitor --port "$2" --baud 115200
        fi
        ;;
    esac
    ;;
  *) usage; exit 2 ;;
esac
