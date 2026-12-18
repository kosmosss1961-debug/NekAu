# NekoAyu — Android 4.4 port

Эта ветка содержит сборку NekoAyu для Android 4.4.4 (API 19).

## Что изменено

- `minSdk = 19`; интерфейс переведён с Jetpack Compose на платформенные `Activity`, `ListView`, `ScrollView` и другие Android View.
- Используются совместимые версии Room, DataStore, Coroutines и OkHttp.
- TDLib содержит нужный TdApi; 32-разрядные native-библиотеки собраны для API 16.
- Telegram API ID и API Hash можно ввести прямо в приложении при первом запуске. Они сохраняются в приватных SharedPreferences и не вшиваются в APK.
- Поддерживаются вход по номеру, коду, паролю и QR, список чатов, сообщения, архив, настройки и прокси Telegram.

## Ограничение Android 4.4

Системный VPN на этом APK отключён: актуальный libbox/sing-box требует более новой версии Android (API 21+). Прокси MTProto/SOCKS для Telegram остаются доступны через TDLib.

## Сборка

Для debug-сборки нужен `debug.keystore` с паролем `android` и псевдонимом `androiddebugkey`:

```bash
./gradlew :app:assembleDebug
```

GitHub Actions workflow `.github/workflows/build-apk.yml` устанавливает JDK 17 и Android SDK 35, создаёт debug keystore, собирает APK и загружает его как артефакт `nekoayu-android-4.4.4`.

Готовый локальный файл для этой сборки: `dist/NekoAyu-android-4.4.4-debug.apk` (debug-подпись, не release).
