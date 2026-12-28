#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
NDK="${ANDROID_NDK:-$(ls -d "$SDK"/ndk/* | sort -V | tail -1)}"
COMMIT=252282aaaa6bd9c04b2c07d3c9f6963640cb0643   # b13752
SRC=.llama
OUT=app/src/main/jniLibs/arm64-v8a
[ -d $SRC ] || { git init -q $SRC; git -C $SRC remote add origin https://github.com/ggml-org/llama.cpp; }
git -C $SRC fetch -q --depth 1 origin $COMMIT
git -C $SRC checkout -q $COMMIT
cmake -S $SRC -B $SRC/build -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 -DANDROID_STL=c++_shared \
  -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=ON \
  -DGGML_BACKEND_DL=ON -DGGML_CPU_ALL_VARIANTS=ON -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF \
  -DLLAMA_OPENSSL=OFF -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_EXAMPLES=OFF \
  -DCMAKE_SHARED_LINKER_FLAGS=-Wl,-z,max-page-size=16384 \
  -DCMAKE_EXE_LINKER_FLAGS=-Wl,-z,max-page-size=16384
cmake --build $SRC/build --target llama-server
rm -rf $OUT; mkdir -p $OUT
find $SRC/build -name '*.so' -exec cp {} $OUT/ \;
cp $SRC/build/bin/llama-server $OUT/libllama-server.so
cp "$NDK"/toolchains/llvm/prebuilt/*/sysroot/usr/lib/aarch64-linux-android/libc++_shared.so $OUT/
ls $OUT
ls $OUT/libggml-cpu-* >/dev/null || { echo "GAGAL: varian CPU tidak terbentuk"; exit 1; }
