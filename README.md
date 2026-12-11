# Tycoon 2.0 — единая точка входа

Две самостоятельные Android-игры на общем движке правдоподобного живого промышленного мира: автомобильный тайкун и империя устройств. Проект не связан со StyleOS.

## Начало работы для человека или нового чата
1. Полностью прочитать docs/CONCEPT.md и всю папку docs, включая UI-PRINCIPLES.md и ANDROID-0.8.md и ART-0.8.1.md. Оригинальный DOCX имеется в полном локальном архиве.
2. Прочитать CHANGELOG.md, STATUS.md, HANDOFF.md; сверить историю коммитов, актуальную ветку и результаты Actions.
3. Изучить исходники и тесты; выполнить `python -m unittest discover -v` и `python demo.py`.
4. Продолжить HANDOFF, не ломая согласованные возможности.

Core 0.8.1: первый Android-срез на существующем Core 0.7 и редактируемое оформление. 100 локальных тестов. Kivy UI и конфигурация Android подготовлены, APK/запуск не подтверждены. Python 3.10+ для ядра.

Сборка: `python prepare_android.py automotive android-build` или `python prepare_android.py technology android-build-tech`, затем в соответствующем каталоге `buildozer android debug`. В GitHub Actions есть workflow Android prototype (push в feature/core-0.8-android или ручной запуск). Для локального запуска UI с Kivy — `python main.py` (по умолчанию automotive). Имена приложений рабочие.

GitHub — источник истины: https://github.com/LPYURA2/Tycoon-2.0. Main — проверенная база; отдельные ветки для разработки. Каждый отчёт содержит полный комплект, состояние, точку продолжения и сообщение новому чату.

## Редизайн
См. docs/ART-0.8.1.md: отдельный офис каждой игры в PNG, параметры в assets/theme.json, сцена в office_view.py. Сборка 0.8.1 в новой ветке выполняется вручную после первичной проверки 0.8.
