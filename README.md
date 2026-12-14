# Tycoon 2.0 — единая точка входа

**Актуальная рабочая ветка:** `feature/core-0.9-native-kotlin`. Automotive Empire first, затем Technology Empire. Main — проверенная основа, не менять.

- [HANDOFF.md](HANDOFF.md) — актуальная точка продолжения, решения, ограничения и следующая задача.
- [Концепция](docs/CONCEPT.md), [принципы UI](docs/UI-PRINCIPLES.md), [Core 0.98](docs/TECHNOLOGY-LICENSING-0.98.md), [Core 0.97](docs/LIFECYCLE-0.97.md), [Core 0.96](docs/AFTER-SALES-0.96.md), [направление Technology](docs/TECHNOLOGY-DIRECTION-0.96.md), [Core 0.95](docs/AUTOMOTIVE-ACCEPTANCE-0.95.md), [Core 0.94](docs/UI-COMPONENTS-0.94.md), [Core 0.93](docs/UI-CAR-VIEWS-0.93.md), [Core 0.92](docs/UI-CAR-PREVIEW-0.92.md), [Core 0.91](docs/UI-COMPACT-0.91.md), [Core 0.90](docs/UI-PRODUCTION-MARKET-0.90.md), [Core 0.89](docs/UI-DESIGNER-0.89.md), [Core 0.88](docs/UI-VISUAL-0.88.md), [Core 0.87](docs/AUTONET-SEARCH-0.87.md), [Core 0.86](docs/AUTONET-REVIEWS-0.86.md), [Core 0.85](docs/WHOLESALE-RESALE-0.85.md), [Core 0.84](docs/WHOLESALE-DEMAND-0.84.md), [Core 0.83](docs/AUTOMAKER-ADAPTATION-0.83.md), [Core 0.82](docs/COMPETITION-0.82.md), [Core 0.81](docs/PRODUCTION-UI-0.81.md), [Core 0.80](docs/PROJECT-CATALOGUE-0.80.md), [Core 0.79](docs/UI-NAVIGATION-0.79.md), [Core 0.78](docs/WHOLESALE-0.78.md), [Core 0.77](docs/PLAYABILITY-0.77.md), [Core 0.76](docs/AUDIENCE-DEVELOPMENT-0.76.md), [Core 0.75](docs/MARKETING-0.75.md), [Core 0.74](docs/MARKETING-0.74.md), [Core 0.73](docs/MODEL-MARKETS-0.73.md).
- [GitHub Actions](https://github.com/LPYURA2/Tycoon-2.0/actions) — фактические результаты проверок.
- [GitHub Releases](https://github.com/LPYURA2/Tycoon-2.0/releases) — проверенные комплекты и APK, публикация по SHA с 0.59.
- [Figma](https://www.figma.com/design/KRUaiy0lVt0pJMOPmTV0SK) — исходный дизайн, дополнять без разрушения утверждённых экранов.

Перед изменениями проверить HEAD рабочей ветки и результаты CI по точному SHA. Не считать непроверенную сборку принятой. Kotlin JVM CI `.github/workflows/native-core.yml`, Android CI `.github/workflows/native-android.yml`, Python — эталон. В каждом отчёте ссылки на комплект, APK, README и HANDOFF; без копирования исходного кода.

## История проекта

Две самостоятельные Android-игры: автомобильный тайкун и империя устройств на общем движке живого мира. Не связаны со StyleOS.

1. Полностью прочитать docs/CONCEPT.md, всю папку docs (особенно UI-PRINCIPLES.md и NATIVE-0.9.md и COMMERCE-0.9.1.md), оригинальный DOCX в архиве, CHANGELOG.md, STATUS.md и HANDOFF.md.
2. Проверить SHA, ветку и GitHub Actions. Изучить исходники и тесты обеих реализаций.
3. Kotlin-проект: android-native/. Сборка Gradle 8.9/JDK 17/Android SDK 35: gradle -p android-native :app:assembleAutomotiveDebug :app:assembleTechnologyDebug. Открывать android-native в Android Studio. Дизайн: app/src/main/res/.
4. Python 0.8.1 сохранён как эталон: python -m unittest discover -v. Kotlin JVM-тест: kotlinc android-native/app/src/main/java/org/tycoon2/nativegame/{Game,Commerce,GameClock,MarketMemory}.kt android-native/tests/*.kt -include-runtime -d native-tests.jar; java -jar native-tests.jar.

Core 0.9.6: 55/55 Kotlin JVM-сценариев, 100/100 Python. APK 0.9.5 собраны; запуск не проверен. Commerce подключён к Game, сохранениям и исходному коду UI рынка; перенос не завершён. См. docs/INTEGRATION-0.9.2.md и последнее уточнение UI-PRINCIPLES.md. Проверка Gradle: `gradle -p android-native :app:testAutomotiveDebugUnitTest`. GitHub — источник истины; main проверенная база, отдельные ветки для разработки. Каждый отчёт — полный комплект, состояние, точка продолжения и сообщение новому чату.

Естественное время без управления скоростью: docs/TIME-0.9.3.md. Это пробный темп, подлежащий игровому тестированию.

Автономный конкурент на реальной экономике: docs/RIVALS-0.9.4.md. Полный паритет ещё не достигнут.

Поколения, исторический реестр и редакционные оценки: docs/MARKET-0.9.5.md.

Новый игровой интерфейс и входящие договоры: docs/INTERFACE-0.9.6.md.


## Design D0.2 (архивная контрольная точка)
См. docs/DESIGN-D0.2.md, HANDOFF.md и DESIGN-CHECKPOINT.txt. Код Core 0.9.6 не менялся, APK 0.9.6 собраны. Figma: 19 экранов/состояний, ещё не перенесены в игру.


## Design D0.3 (локальная сводка)
29 экранов Figma. 10 новых экранов, уточнены старт и права на кузов. Код 0.9.6 неизменён, APK обеих игр собраны ранее. Документ: docs/DESIGN-D0.3.md. Актуальный коммит документации GitHub: 125fe6e4c4cfb978d1e75cf18422309eaa4c161e.

## Design D0.4
35 экранов Figma; глобальные рынки и автоспорт. См. docs/DESIGN-D0.4.md и актуальный HANDOFF.md.

Актуальный дизайн D0.5 — docs/DESIGN-D0.5.md; 41 экран Figma. Следующий блок — Technology Empire, затем интеграция в Kotlin.

## Приоритет Core 0.9.7
Сначала завершить Automotive Empire, потом Technology Empire. См. docs/AUTOMOTIVE-0.9.7.md и HANDOFF.md. 62/62 Kotlin, 100/100 Python локально.

Core 0.9.8 — постепенное развитие каталога, 69/69 Kotlin и 100/100 Python. См. docs/PROGRESSION-0.9.8.md.

Core 0.9.9 — конструктор кузова, 77/77 Kotlin, 100/100 Python. См. docs/BODY-0.9.9.md.

Core 0.10 — независимое производство компонентов, 84/84 Kotlin, 100/100 Python. См. docs/COMPONENTS-0.10.md.

Core 0.11 — инженерные характеристики и позиционирование, 92/92 Kotlin, 100/100 Python. См. docs/ENGINEERING-0.11.md.

Core 0.12 — критический разбор, спрос и дилерские запасы. 100/100 Kotlin, 100/100 Python. См. docs/AUDIT-0.12.md.

Core 0.13 — конкурентный рынок, 110/110 Kotlin, 100/100 Python. См. docs/COMPETITIVE-0.13.md.

Core 0.14 — сеть предприятий и иконка Figma, 118/118 Kotlin, 100/100 Python. См. docs/FACILITIES-0.14.md. Актуальный локальный тест: `kotlinc $(find android-native/app/src/main/java -name '*.kt' ! -name MainActivity.kt) android-native/tests/*.kt -include-runtime -d native-tests.jar && java -jar native-tests.jar`.

Core 0.15 — география и международный сбыт, 125/125 Kotlin, 100/100 Python. См. docs/GEOGRAPHY-0.15.md.

Core 0.16 — исправление интерфейса после проверки владельцем на планшете; 130/130 Kotlin, 100/100 Python. См. docs/UI-0.16.md.

Core 0.17 — оригинальные графические ресурсы и перенос UI. См. docs/UI-0.17.md и assets/figma-resources/PROVENANCE.md.

Core 0.18 — перенос информационных экранов по Figma; 130/130 Kotlin, 100/100 Python. См. docs/UI-0.18.md.

Core 0.19 — перенос основания компании, выбора страны, кузовов, производства и закупок. 130/130 Kotlin, 100/100 Python. См. docs/UI-0.19.md.

Core 0.20 — доллары, выбор первого кузова и освоение технологий. 138/138 Kotlin, 100/100 Python. См. docs/LEARNING-0.20.md.

Core 0.21 (кандидат) — расширенный каталог двигателей и трансмиссий, новые кампании v15. См. docs/CATALOG-0.21.md. CI и устройство проверять отдельно.

Core 0.22 — конструктор I4, освоение инженерных технологий, v16. 151/151 Kotlin, 100/100 Python локально. См. docs/ENGINE-DESIGN-0.22.md.

Core 0.23 — параметрический визуальный конструктор I4, осмотр сохранённого двигателя и реальные названия технологий. См. docs/ENGINE-VISUAL-0.23.md. Сохранения v16.

Core 0.24 — I3/I4/I6, турбонаддув, графики мощности и момента, сохранения v17. См. docs/ENGINE-EXPANSION-0.24.md.

Core 0.25 — компактные V6/B4, SOHC/DOHC/VVT, регулирование наддува, v18. См. docs/ENGINE-VALVES-0.25.md.

Core 0.26 — V8/V10/V12, усиленная платформа и трансмиссия, расширенные семейства, v19. См. docs/ENGINE-HEAVY-0.26.md.

Core 0.27 — турбодизель, ТНВД/Common Rail, Ванкель R2, v20. См. docs/ENGINE-ALTERNATIVE-0.27.md.

Core 0.28 — конструктор трансмиссий, живые схемы автомобиля, сохранения v21. См. docs/TRANSMISSION-0.28.md.

Core 0.29 — каталог кузовов, цвет/фары/спойлер, перенос сохранений, постоянная подпись через GitHub Secrets. См. docs/BODY-CATALOG-0.29.md и docs/ANDROID-UPDATES.md.

Core 0.30 — четыре ракурса, диски, решётки, бамперы, материалы, салон, v23. См. docs/EXTERIOR-0.30.md.

Core 0.31 — сборочные площадки, зарубежные заводы, назначение моделей и отчёты, v24. См. docs/INDUSTRY-0.31.md.

Core 0.32 — раздельные склады, физическая доставка и выпуск на площадках, сохранения v25. См. docs/LOGISTICS-0.32.md.

Core 0.33 — независимые поставщики, ручной и автоматический выбор, автопополнение заводов, v26. См. docs/SUPPLIERS-0.33.md.

Core 0.34 — автономные автопроизводители, исследования и модельные ряды, v27. См. docs/AUTOMAKERS-0.34.md.

Core 0.35 — простой старт, лицензированное производство в мастерской и серийный выпуск, v28. См. docs/STARTER-0.35.md.

Core 0.36 — плавное развитие компании, рекомендации и упрощённые ранние меню, v28 без изменений. См. docs/GROWTH-0.36.md.

Core 0.37 — тираж, настройка продаж и выпуск по моделям, v29. См. docs/SERIES-0.37.md.

Core 0.38 — три стартовые лицензии, единый экран первой модели, исследования и производные модели, v30. См. docs/LICENSED-START-0.38.md.

Core 0.39 — группы покупателей, инженерные компромиссы и единый игровой цикл, v31. См. docs/GAMEPLAY-0.39.md.

Core 0.40 — международная конкуренция, зарубежные сети AI, продажи по странам, v32. См. docs/INTERNATIONAL-0.40.md.

Core 0.41 — исторический мир и экономические последствия, v33. См. docs/HISTORY-0.41.md.

Core 0.42 — требования покупателей, поколения моделей и инженерная конкуренция, v34. См. docs/LIFECYCLE-0.42.md.

Core 0.43 — управление компанией, денежные потоки, запасы и снабжение дилеров, v35. См. docs/OPERATIONS-0.43.md.
