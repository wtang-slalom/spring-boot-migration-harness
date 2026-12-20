#!/usr/bin/env bash
set -euo pipefail
export JAVA_HOME="${JAVA_21_HOME:-$HOME/.sdkman/candidates/java/21.0.13.1+2-tem}"
export PATH="${JAVA_HOME}/bin:${PATH}"
exec mvn "$@"
