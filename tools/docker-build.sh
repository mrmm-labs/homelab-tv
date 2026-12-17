#!/usr/bin/env bash
# Build inside Docker, so this computer needs no JDK or Android SDK.
# Usage: tools/docker-build.sh [gradle task ...]      default: testReleaseUnitTest assembleRelease
# The APK lands in app/build/outputs/apk/release/app-release.apk
# IMAGE and GRADLE_VOLUME override the Docker image and the Gradle cache volume.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
IMAGE="${IMAGE:-homelab-tv-android-build}"
GRADLE_VOLUME="${GRADLE_VOLUME:-homelab-tv-gradle}"
TASKS=("$@")
[ ${#TASKS[@]} -gt 0 ] || TASKS=(testReleaseUnitTest assembleRelease)
command -v docker >/dev/null || { echo "ERROR: docker is not installed or not on PATH." >&2; exit 1; }
# x86-64 always: the Linux AAPT2 the Android Gradle plugin downloads is published for x86-64 only.
if ! docker image inspect "$IMAGE" >/dev/null 2>&1; then
  echo "Building the $IMAGE image once (a few minutes)..."
  docker build --platform linux/amd64 -t "$IMAGE" "$ROOT/tools/docker"
fi
docker run --rm --platform linux/amd64 -u "$(id -u):$(id -g)" \
  -v "$ROOT:/repo" -v "$GRADLE_VOLUME:/gradle" -w /repo \
  -e ANDROID_USER_HOME=/gradle/.android \
  "$IMAGE" sh ./gradlew --no-daemon --console=plain "${TASKS[@]}"
ls -l "$ROOT"/app/build/outputs/apk/release/*.apk 2>/dev/null || true
