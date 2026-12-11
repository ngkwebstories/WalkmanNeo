# Walkman Neo — offline MP3 player (Nothing Phone (3a) Pro)

Local build (needs JDK 17 + Android SDK 35; Android Studio Ladybug+ sets this up):

    chmod +x gradlew
    ./gradlew assembleDebug            # app/build/outputs/apk/debug/app-debug.apk
    ./gradlew assembleRelease          # app/build/outputs/apk/release/app-release-unsigned.apk
    adb install -r app/build/outputs/apk/debug/app-debug.apk

GitHub: push to `main`; download both APKs from Actions → latest run → Artifacts.
