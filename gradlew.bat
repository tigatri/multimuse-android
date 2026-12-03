@rem Gradlew minimal untuk MultiMuse (Windows).
@rem Membutuhkan Gradle terinstal dan ada di PATH, atau jalankan lewat Android Studio.
@echo off
where gradle >nul 2>&1
if %ERRORLEVEL%==0 (
  gradle %*
) else (
  echo Gradle tidak ditemukan di PATH. Buka proyek ini di Android Studio.
  exit /b 1
)
