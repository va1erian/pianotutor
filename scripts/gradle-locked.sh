#!/usr/bin/env bash
# Serialises gradle runs across parallel agents. Usage: scripts/gradle-locked.sh <gradle args>
cd "$(dirname "$0")/.."
LOCK=.gradle-agent.lock
while ! mkdir "$LOCK" 2>/dev/null; do
  # break stale locks older than 15 min
  if [ -n "$(find "$LOCK" -maxdepth 0 -mmin +15 2>/dev/null)" ]; then rmdir "$LOCK" 2>/dev/null; fi
  sleep 3
done
trap 'rmdir "$LOCK" 2>/dev/null' EXIT
./gradlew --no-daemon "$@"
