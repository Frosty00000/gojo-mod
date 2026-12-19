#!/usr/bin/env bash
set -euo pipefail
command -v java >/dev/null || { echo 'Install JDK 21'; exit 1; }
command -v gradle >/dev/null || { echo 'Install Gradle 8.14.3 or use GitHub Actions'; exit 1; }
gradle build --no-daemon
