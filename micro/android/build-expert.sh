#!/bin/sh
# From repo root with a Dory-capable llama.cpp source tree and Android NDK r27d.
set -eu
: "${ANDROID_NDK_ROOT:?Set ANDROID_NDK_ROOT}" "${LLAMA_SRC:?Set LLAMA_SRC}"
dir=$PWD/micro/android
b=$dir/out/arm64
src=$(cd "$LLAMA_SRC" && pwd)
ndk=$(cd "$ANDROID_NDK_ROOT" && pwd)
cmake -S "$src" -B "$b" -GNinja \
    -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static \
    -DBUILD_SHARED_LIBS=OFF -DGGML_CPU_ARM_ARCH=armv8.2-a+dotprod+i8mm+fp16 \
    -DCMAKE_BUILD_TYPE=Release -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DGGML_CPU_KLEIDIAI=OFF \
    -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_TOOLS=OFF -DLLAMA_BUILD_EXAMPLES=OFF \
    -DLLAMA_BUILD_SERVER=OFF -DLLAMA_CURL=OFF -DLLAMA_OPENSSL=OFF
cmake --build "$b" --parallel 8 --target llama
export POCKET_ARM64_EXPERT="$b/expert-android" POCKET_LLAMA_LICENSE="$src/LICENSE"
"$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android28-clang++" \
    -std=c++17 -O2 -fPIE -pie -Wl,-z,max-page-size=16384 -s -static-libstdc++ \
    -I"$src/include" -I"$src/ggml/include" "$dir/expert.cpp" "$b/src/libllama.a" \
    "$b/ggml/src/libggml.a" "$b/ggml/src/libggml-cpu.a" "$b/ggml/src/libggml-base.a" \
    -lm -ldl -llog -o "$POCKET_ARM64_EXPERT"
sh "$dir/build.sh"
