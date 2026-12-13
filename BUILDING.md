# Build / Сборка

Android SDK: 36 · JDK 21 · Node.js/npm · Python 3.

```bash
bash tools/prepare-embedded.sh
bash gradlew --no-daemon :app:assembleDebug
```

Termux: `bash build-termux.sh debug` with native Android tools installed. / Нужны нативные Android-инструменты.

CI and clean rebuild have not been verified for this publication. / CI и чистая сборка этой публикации не проверены.
