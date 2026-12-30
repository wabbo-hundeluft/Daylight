#!/bin/bash
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
abi=$1
src=$(realpath "$2")
mkdir -p "$root/build/decoder/$abi"
cd "$root/build/decoder/$abi"
flags=()
out=$root/src/main/jniLibs/$abi
if [[ $abi == host ]]; then
  cc=gcc
  out=$PWD
  flags=(-I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux")
  set -- --disable-x86asm
else
  export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
  case $abi in
    arm64-v8a) arch=aarch64; target=aarch64-linux-android;;
    x86_64) arch=x86_64; target=x86_64-linux-android;;
    armeabi-v7a) arch=arm; target=armv7a-linux-androideabi;;
    x86) arch=x86; target=i686-linux-android;;
    *) exit 1;;
  esac
  cc=${target}29-clang
  flags=(-Wl,-z,max-page-size=16384 -Wl,--exclude-libs,ALL -Wl,-s)
  set -- --enable-cross-compile --target-os=android --arch="$arch" --cc="$cc" --ar=llvm-ar --nm=llvm-nm --ranlib=llvm-ranlib --strip=llvm-strip --disable-x86asm
fi
if [[ ! -f config.h ]]; then
  "$src/configure" "$@" --disable-all --disable-autodetect --enable-avcodec --enable-avutil --enable-decoder=hevc --disable-debug --disable-doc --enable-pic --disable-network --disable-programs --disable-symver --extra-cflags=-O2
fi
if [[ $abi == x86 ]]; then
  rm -f libavcodec/hevc/cabac.o
  make --eval="libavcodec/hevc/cabac.o: CFLAGS += -include $root/native/x86-cabac.h" libavcodec/hevc/cabac.o
fi
make -j2 libavcodec/libavcodec.a libavutil/libavutil.a
mkdir -p "$out"
"$cc" -I. -I"$src" -O2 -fPIC -shared "${flags[@]}" -Wl,--exclude-libs,ALL -Wl,-z,defs "$root/native/tile.c" libavcodec/libavcodec.a libavutil/libavutil.a -lm -pthread -o "$out/libdaytile.so"
