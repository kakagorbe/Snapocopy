#!/bin/sh
# SnapCopy CI provides Gradle 8.9 on PATH (gradle/actions/setup-gradle),
# and the wrapper jar is not committed to this repo. Delegate to that
# Gradle instead of regenerating the wrapper on every build, which
# tested the distribution URL over the network and could fail the
# build before any code was compiled.
if command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
fi
echo "Gradle 8.9 was not found on PATH. Install Gradle 8.9 and try again." >&2
exit 1
