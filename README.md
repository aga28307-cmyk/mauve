# Mauve Cinema (Android, Windows & iPad iOS 9)

Кинотеатр и медиатека в едином дизайне **Mauve (Native iOS Inset Grouped + Tinted Dark)** для **Android** (Jetpack Compose), **Windows** (WebView2 + Node.js Desktop App) и **iPad mini 1 / iOS 9 Jailbreak** (автономное нативное Objective-C / UIKit приложение в `ios9-mauve/`).

## Основные возможности
- **Внутренний каталог и встроенный плеер** с выбором качества, озвучки, скорости, зеркал и мини-плеером.
- **Облачная синхронизация (Firebase Auth + Cloud Firestore + Room offline-first)** между Android и ПК: избранное, просмотренные, личные оценки 1–10, список желаний и прогресс воспроизведения.
- **Список желаний** с импортом из текста и распознаванием скриншотов (OCR).
- **Персональные рекомендации и AI-подбор** (встроенный KinoAI + опциональный Gemini).
- **Упрощённая автономная версия для iPad mini 1 (iOS 9.3.x, armv7, Jailbreak)** в [`ios9-mauve/`](ios9-mauve/README.md): прямой поиск на Кинопоиске, парсер Collaps HLS, встроенный локальный прокси (`GCDWebServer`) для обхода старых TLS-сертификатов iOS 9 и воспроизведение в `AVPlayer` без ПК.
- **Встроенная система обновлений** (GitHub Releases / Firebase Firestore / `update.json`):
  - Android: скачивание и установка APK прямо из приложения.
  - Windows: скачивание и запуск `Mauve-Setup-*.exe`.

## Матрица возможностей по платформам

| Возможность | Android | Windows PC | iPad mini 1 (iOS 9 Lite) |
| --- | :---: | :---: | :---: |
| Поиск и каталог Кинопоиска | ✅ | ✅ | ✅ |
| Встроенный плеер (качество, озвучка, прогресс) | ✅ | ✅ | ✅ (`AVPlayer` + локальный HLS-прокси) |
| Избранное и продолжение просмотра | ✅ | ✅ | ✅ (локально на iPad) |
| Облачная синхронизация (Firebase Auth + Firestore) | ✅ | ✅ | — *(автономная Lite-версия)* |
| Список желаний + импорт из текста и скриншотов (OCR) | ✅ | ✅ | — |
| Личные оценки 1–10, «Просмотрено» и AI-подбор | ✅ | ✅ | — |
| Автообновление внутри приложения | ✅ | ✅ | ✅ *(репозиторий Cydia)* |

> **Примечание по iOS 9:** версия [`ios9-mauve/`](ios9-mauve/README.md) сознательно выполнена как автономный облегчённый клиент под ограничения iPad mini 1 (512 МБ ОЗУ, iOS 9.3.x, armv7) — все данные хранятся локально в `NSUserDefaults` без Firebase/AI/OCR.

## Репозиторий Cydia для iPad (iOS 9 Jailbreak)
Добавьте источник в Cydia (**Источники → Правка → Добавить**):
```
https://cdn.jsdelivr.net/gh/aga28307-cmyk/mauve@cydia/
```
После добавления откройте **Mauve → Multimedia → Mauve Cinema → Установить**. Все последующие обновления будут приходить прямо в Cydia (**Изменения → Обновить**).

## Скачать последнюю версию
Перейдите в раздел **[Releases](https://github.com/aga28307-cmyk/mauve/releases/latest)**:
- Android: `mauve-*-release.apk`
- Windows: `Mauve-Setup-*.exe`
- iPad mini 1 (iOS 9 Jailbreak, `armv7`): `com.alex.mauve_*_iphoneos-arm.deb`

## Публикация новой версии
```powershell
powershell -ExecutionPolicy Bypass -File scripts/publish-release.ps1 -Notes "Описание изменений"
```
