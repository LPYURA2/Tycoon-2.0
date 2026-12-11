# Tycoon 2.0 — единая точка входа
Две самостоятельные Android-игры: автомобильный тайкун и империя устройств на общем движке живого мира. Не связаны со StyleOS.

1. Полностью прочитать docs/CONCEPT.md, всю папку docs (особенно UI-PRINCIPLES.md и NATIVE-0.9.md и COMMERCE-0.9.1.md), оригинальный DOCX в архиве, CHANGELOG.md, STATUS.md и HANDOFF.md.
2. Проверить SHA, ветку и GitHub Actions. Изучить исходники и тесты обеих реализаций.
3. Kotlin-проект: android-native/. Сборка Gradle 8.9/JDK 17/Android SDK 35: gradle -p android-native :app:assembleAutomotiveDebug :app:assembleTechnologyDebug. Открывать android-native в Android Studio. Дизайн: app/src/main/res/.
4. Python 0.8.1 сохранён как эталон: python -m unittest discover -v. Kotlin JVM-тест: kotlinc android-native/app/src/main/java/org/tycoon2/nativegame/{Game,Commerce}.kt android-native/tests/*.kt -include-runtime -d native-tests.jar; java -jar native-tests.jar.

Core 0.9.1: 22/22 Kotlin JVM-сценария, 100/100 Python. APK 0.9 собраны; запуск не проверен. Commerce ещё не подключён к игровой логике и сохранениям. Перенос не завершён. Проверка Gradle: `gradle -p android-native :app:testAutomotiveDebugUnitTest`. GitHub — источник истины; main проверенная база, отдельные ветки для разработки. Каждый отчёт — полный комплект, состояние, точка продолжения и сообщение новому чату.
