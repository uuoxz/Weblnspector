<p align="center">
  <img src="docs/release-ui/hero.svg" width="760" alt="WebInspector — Android DevTools">
</p>

<p align="center">
<a href="https://github.com/uuoxz/WebInspector-release/releases/download/v0.26.0/WebInspector.apk"><img src="docs/release-ui/apk.svg" width="320" alt="Download APK / Скачать APK"></a> &nbsp; <a href="https://github.com/uuoxz/WebInspector-release/releases/download/v0.26.0/WebInspector.zip"><img src="docs/release-ui/source.svg" width="320" alt="Source ZIP / Скачать исходники"></a>
</p>

![Android](https://img.shields.io/badge/Android-API%2026%2B-6750A4?style=flat-square) [![License](https://img.shields.io/badge/License-MIT-625B71?style=flat-square)](LICENSE)

Native Android developer toolkit for web debugging, API testing, code and plugins.

Нативный Android-инструментарий для веб-отладки, тестирования API, кода и плагинов.

[Latest release / Последний релиз](https://github.com/uuoxz/WebInspector-release/releases/latest) · [SHA-256](https://github.com/uuoxz/WebInspector-release/releases/download/v0.26.0/SHA256SUMS.txt) · [Report an issue / Сообщить о проблеме](https://github.com/uuoxz/WebInspector-release/issues/new)

## Toolkit / Инструменты

<details>
<summary><b>DevTools & Network / Отладка и сеть</b></summary>

- Chrome DevTools Protocol
- HTTP, HAR and network inspection — HTTP, HAR и анализ сети
- HTTP/3 diagnostics — Диагностика HTTP/3
- Lighthouse integration — Интеграция Lighthouse

</details>

<details>
<summary><b>API Studio / API-инструменты</b></summary>

- Postman collections and scripts — Коллекции и скрипты Postman
- Original Postman SDK integration — Интеграция оригинального Postman SDK

</details>

<details>
<summary><b>Code Studio / Редактор кода</b></summary>

- JS/TS editor and language tools — Редактор JS/TS и языковые инструменты
- Prettier, Emmet, Tree-sitter integration — Prettier, Emmet, Tree-sitter — интеграция

</details>

<details>
<summary><b>Workspace / Рабочее пространство</b></summary>

- JavaScript plugins and signed updates — JavaScript-плагины и подписанные обновления
- Offline archives and encrypted backups — Офлайн-архивы и шифрованные копии
- Material 3 Expressive / Jetpack Compose
- Optional Shizuku diagnostics — Опциональная диагностика Shizuku
- English and Russian UI resources — Ресурсы интерфейса EN/RU

</details>

<details>
<summary><b>Installation / Установка</b></summary>

1. [Download APK / Скачать APK](https://github.com/uuoxz/WebInspector-release/releases/download/v0.26.0/WebInspector.apk).
2. Allow installation from your file manager if Android prompts. / При запросе Android разреши установку из файлового менеджера.
3. Open WebInspector. / Открой WebInspector.

APK is debug-signed. / APK подписан отладочным ключом.

</details>

<details>
<summary><b>Source & documentation / Исходники и документация</b></summary>

[Build / Сборка](BUILDING.md) · [License / Лицензия](LICENSE) · [Changelog / Изменения](CHANGELOG.md) · [Plugin API](plugin-store/PLUGIN-API.md) · [Technical notes / Технические заметки](STABLE-RELEASE-CANDIDATE.md)

</details>

> [!NOTE]
> CDP requires a compatible debugging target. Full device testing is not confirmed.
>
> CDP требует совместимую цель отладки. Полное тестирование на устройстве не подтверждено.
