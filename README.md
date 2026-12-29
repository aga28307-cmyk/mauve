# Mauve Cinema (Android & Windows)

Кинотеатр и медиатека в едином дизайне **Mauve (Native iOS Inset Grouped + Tinted Dark)** для **Android** (Jetpack Compose) и **Windows** (WebView2 + Node.js Desktop App).

## Основные возможности
- **Внутренний каталог и встроенный плеер** с выбором качества, озвучки, скорости, зеркал и мини-плеером.
- **Облачная синхронизация (Firebase Auth + Cloud Firestore + Room offline-first)** между Android и ПК: избранное, просмотренные, личные оценки 1–10, список желаний и прогресс воспроизведения.
- **Список желаний** с импортом из текста и распознаванием скриншотов (OCR).
- **Персональные рекомендации и AI-подбор** (встроенный KinoAI + опциональный Gemini).
- **Встроенная система обновлений** (GitHub Releases / Firebase Firestore / `update.json`):
  - Android: скачивание и установка APK прямо из приложения.
  - Windows: скачивание и запуск `Mauve-Setup-*.exe`.

## Скачать последнюю версию
Перейдите в раздел **[Releases](https://github.com/aga28307-cmyk/mauve/releases/latest)**:
- Android: `mauve-*-release.apk`
- Windows: `Mauve-Setup-*.exe`

## Публикация новой версии
```powershell
powershell -ExecutionPolicy Bypass -File scripts/publish-release.ps1 -Notes "Описание изменений"
```
