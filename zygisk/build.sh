#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
: "${SDK:?Android SDK missing}"
NDK="$SDK/ndk/27.0.12077973"
CMAKE="$SDK/cmake/3.22.1/bin/cmake"
NINJA="$SDK/cmake/3.22.1/bin/ninja"
[ -f "$NDK/build/cmake/android.toolchain.cmake" ]
[ -x "$CMAKE" ]
chmod +x gradlew
./gradlew --no-daemon :app:assembleDebug --stacktrace
"$CMAKE" -S zygisk/native -B zygisk/out/arm64 -G Ninja \
  -DCMAKE_MAKE_PROGRAM="$NINJA" -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release
"$CMAKE" --build zygisk/out/arm64 --parallel 2
python3 zygisk/package.py
