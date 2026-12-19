# NekoAyu — Android 4.4 port

Эта ветка содержит сборку NekoAyu для Android 4.4.4 (API 19).

## Возможности и ограничения

- `minSdk = 19`; интерфейс использует платформенные `Activity`, `ListView`, `ScrollView` и другие Android View.
- Используются совместимые версии Room, DataStore, Coroutines и OkHttp; версии централизованы в `gradle/libs.versions.toml`.
- TDLib 1.8.6 содержит native-библиотеки для API-19 сборки.
- Telegram API ID и API Hash можно ввести прямо в приложении. Они сохраняются на устройстве и не вшиваются в APK.
- Backup отключён (`allowBackup=false`): на Android 4.4 modern backup rules не применяются, а `adb backup` мог бы экспортировать credentials и private databases. Правила для новых версий Android сохранены как дополнительная защита.
- Поддерживаются вход по номеру, коду, паролю и QR, список чатов, сообщения, архив, настройки и прокси Telegram.
- Для старого устройства обновления списка и чатов объединяются в один кадр, строки `ListView` переиспользуются, QR генерируется вне главного потока и кэшируется. Инициализация TDLib не блокирует главный поток.
- Фото выбираются через Storage Access Framework (API 19), копируются с лимитом 20 МБ и имеют тайм-аут отправки. Черновики хранятся отдельно для каждого чата и очищаются только после успешной отправки неизменённого текста.
- Системный VPN-движок в этой сборке недоступен: актуальный libbox/sing-box требует более новой версии Android (API 21+). Прокси MTProto/SOCKS для Telegram остаются доступны через TDLib.
- API-19 emulator smoke-тесты не заменяют проверку на физическом Lenovo P70; отсутствие задержек на реальном устройстве нужно измерять отдельно.

## Локальная сборка и проверки

Для debug-сборки нужен `debug.keystore` с паролем `android` и псевдонимом `androiddebugkey`.

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

GitHub Actions workflow `.github/workflows/build-apk.yml` устанавливает JDK 17 и Android SDK 35, создаёт debug keystore, выполняет сборку, unit-тесты, Android Lint и API-19 instrumentation smoke-тесты. APK и отчёты загружаются как workflow artifacts.

Для публикации релиза после всех успешных проверок запустите workflow вручную с заполненным `release_tag`. Job `release` создаст или обновит релиз только после успешного завершения `build` и `emulator`.

Файл `.env` игнорируется Git. Не коммитьте реальные Telegram API ключи, keystore или другие секреты.
