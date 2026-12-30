# HEVC-Kacheldecoder

Die APK enthält libdaytile.so. Die Bibliothek verbindet den JNI-Adapter in tile.c mit libavcodec und libavutil aus [FFmpeg 8.1.4](https://ffmpeg.org/releases/ffmpeg-8.1.4.tar.xz). Für diesen Adapter und FFmpeg gilt die LGPL 2.1 oder neuer. Der Lizenztext liegt in src/main/assets/LGPL-2.1.txt. Das unveränderte Quellarchiv liegt bei. Für die Verteilung der APK das Quellarchiv von Daylight inklusive native/ am selben Ort anbieten.

Die Binärdateien in src/main/jniLibs werden von Gradle ohne NDK verpackt. Zum Austausch oder erneuten Linken mit einer modifizierten FFmpeg-Version unter Linux sind JDK 17, GNU make und NDK r27d erforderlich. Im Projektstamm ausführen.

```bash
export ANDROID_NDK_HOME=/pfad/zum/android-ndk-r27d
echo '8155bdaf6640bfcec206d543a152832d1737a225eb64edf7d9e4f912f0f04bac  native/ffmpeg-8.1.4.tar.xz' | sha256sum -c -
mkdir -p build
tar xf native/ffmpeg-8.1.4.tar.xz -C build
# Bei Bedarf den ausgepackten Quelltext ändern.
for abi in arm64-v8a x86_64 armeabi-v7a x86; do
  bash native/decoder.sh "$abi" build/ffmpeg-8.1.4
done
./gradlew assembleDebug
```

Für eine geänderte Konfiguration zuerst das jeweilige build/decoder/ABI-Verzeichnis entfernen. Zur Neuinstallation mit eigener Signatur die Test-APK auf einem separaten Gerät installieren. Android akzeptiert bei einem direkten Update nur die bisherige Signatur.

Die Konfiguration aktiviert nur den HEVC-Decoder, keine Netzwerkprotokolle, externen Codecs oder GPL-Optionen. Die JNI-Schnittstelle erhält die hvcC-Konfiguration und eine einzelne komprimierte Kachel. Android oder der aufrufende Kotlin-Code verwaltet die Bilddatei. Die Softwaredekodierung unterstützt planare YUV-Bilder mit 8, 10 oder 12 Bit. Die Farbwandlung nähert BT.601 und BT.709 an. HDR-Tonemapping ist nicht Teil dieses Pfades.

Der optionale Integrationstest benötigt unter Linux GCC und ein JDK mit gesetztem JAVA_HOME. Mit `bash native/decoder.sh host build/ffmpeg-8.1.4` die Host-Bibliothek bauen. DAYLIGHT_SAMPLES auf den Ordner mit den privaten Testdateien block.heic und large.heic setzen. Dann mit LD_LIBRARY_PATH auf build/decoder/host den Gradle-Test GridTest starten. Die HEIC-Dateien sind nicht im Quellpaket enthalten.
