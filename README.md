# WebInspector for Android

![Material 3](https://img.shields.io/badge/Material_3-Expressive-D0BCFF?style=flat-square&logo=materialdesign)
![Compose](https://img.shields.io/badge/Jetpack-Compose-A8C7FA?style=flat-square&logo=jetpackcompose)
![Kotlin](https://img.shields.io/badge/Kotlin-D0BCFF?style=flat-square&logo=kotlin)
![Android](https://img.shields.io/badge/Android-8.0%2B-C4E8B4?style=flat-square&logo=android)

## English

WebInspector is an open-source Android application for web debugging, API testing and code development.

### Features

- Native Kotlin and Jetpack Compose interface.
- Material 3 Expressive components and animations.
- Chrome DevTools Protocol integration.
- Network inspection and HTTP requests.
- HAR import, export and replay.
- Postman collections and script execution.
- JavaScript and TypeScript editor.
- Multi-file language server tools.
- Tree-sitter with 14 language grammars.
- Prettier and Emmet integration.
- Lighthouse integration.
- HTTP/3 and QUIC diagnostics.
- JavaScript plugins and signed plugin updates.
- Offline website archives.
- Encrypted backup and restore.
- Optional Shizuku integration.
- English and Russian localization.

> [!NOTE]
> WebInspector is an independent application. Full compatibility with desktop Chrome DevTools and Postman is not guaranteed.

## Русский

WebInspector — приложение с открытым исходным кодом для веб-отладки, тестирования API и разработки на Android.

### Возможности

- Нативный интерфейс Kotlin и Jetpack Compose.
- Компоненты и анимации Material 3 Expressive.
- Интеграция Chrome DevTools Protocol.
- Анализ сети и HTTP-запросы.
- Импорт, экспорт и повторное выполнение HAR.
- Коллекции Postman и выполнение скриптов.
- Редактор JavaScript и TypeScript.
- Многофайловые инструменты LSP.
- Tree-sitter с 14 языковыми грамматиками.
- Интеграция Prettier и Emmet.
- Интеграция Lighthouse.
- Диагностика HTTP/3 и QUIC.
- JavaScript-плагины и подписанные обновления.
- Офлайн-архивирование сайтов.
- Зашифрованное резервное копирование.
- Опциональная интеграция Shizuku.
- Русский и английский языки.

## Compatibility / Совместимость

| Component | Requirement |
| --- | --- |
| Android | 8.0+ |
| Root | Not required |
| Shizuku | Optional |
| Interface | Material 3 Expressive |
| License | MIT |

> [!IMPORTANT]
> CDP requires a compatible debugging target. Some integrations require additional permissions.
>
> Для CDP необходима совместимая цель отладки. Некоторые функции требуют дополнительных разрешений.

## Download / Скачать

[Latest release / Последний релиз](https://github.com/uuoxz/Weblnspector/releases/latest)

> [!NOTE]
> The current APK is debug-signed.
>
> Текущий APK подписан отладочным ключом.

## Documentation / Документация

<details>
<summary>DevTools and API Studio</summary>

- Chrome DevTools Protocol
- Network inspection
- HTTP requests
- HAR archives
- Postman collections
- Lighthouse integration

</details>

<details>
<summary>Code Studio</summary>

- JavaScript and TypeScript
- Language server tools
- Tree-sitter
- Prettier
- Emmet

</details>

<details>
<summary>Plugin API</summary>

[Plugin API documentation](plugin-store/PLUGIN-API.md)

</details>

<details>
<summary>Build from source / Сборка</summary>

[Build instructions](BUILDING.md)

Termux:

    bash build-termux.sh debug

</details>

<details>
<summary>Development and testing / Разработка</summary>

    bash smoke-all.sh

[Technical notes](STABLE-RELEASE-CANDIDATE.md)

</details>

## Credits

Maintained by [uuoxz](https://github.com/uuoxz).

Third-party projects:

- [Tree-sitter](https://github.com/tree-sitter/tree-sitter)
- [Prettier](https://github.com/prettier/prettier)
- [Emmet](https://github.com/emmetio/emmet)
- [Postman Runtime](https://github.com/postmanlabs/postman-runtime)
- [Lighthouse](https://github.com/GoogleChrome/lighthouse)
- [Javet](https://github.com/caoccao/Javet)

## License

[MIT License](LICENSE) · [Changelog](CHANGELOG.md) · [Issues](https://github.com/uuoxz/Weblnspector/issues)
