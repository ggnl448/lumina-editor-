# Архитектура Lumina

Документ описывает устройство проекта, поток данных и принятые решения. Контракт HTTP-сервиса
вынесен в [API.md](API.md).

## 1. Общая схема

```
┌────────────────────────────── Lumina (Compose Desktop, JVM 17) ─────────────────────────────┐
│                                                                                             │
│  Main.kt ──▶ App.kt (состояние UI, превью, открытие/экспорт, горячие клавиши)               │
│                 │                                                                           │
│                 ├──▶ ui/*            TopBar, ToolRail, EditorCanvas, RightPanel + панели,   │
│                 │                   EmptyState, Dialogs (экспорт, ошибки, блокировка)        │
│                 │                                                                           │
│                 ├──▶ EditorController ──▶ EditorDocument (иммутабельный снимок состояния)    │
│                 │       │                                                                   │
│                 │       ├──▶ ImageTransforms (поворот, отражение, кадрирование)             │
│                 │       └──▶ ImagePipeline.render (тон, цвет, подложка, виньетка, альфа)    │
│                 │                                                                           │
│                 ├──▶ ImageFiles (чтение, EXIF, лимиты, превью, PNG/JPEG, маски)             │
│                 │                                                                           │
│                 └──▶ AiBackgroundRemover ──▶ AiServiceManager ──▶ node ai-service/dist/server.js
│                                                   │                                         │
└───────────────────────────────────────────────────┼─────────────────────────────────────────┘
                                                    │ HTTP 127.0.0.1:3927 (JSON + base64)
┌───────────────────────────────────────────────────▼─────────────────────────────────────────┐
│ ai-service (Node.js 20+, ESM, TypeScript strict)                                            │
│   server.ts (HTTP, валидация, лимиты, ошибки, логи)                                         │
│      └──▶ BackgroundRemover (очередь, ленивая загрузка, кэш моделей)                         │
│               ├── rmbg   : AutoModel + AutoProcessor (briaai/RMBG-1.4)                      │
│               └── modnet : pipeline("background-removal") (Xenova/modnet)                   │
│           sharp: декодирование входа, кодирование PNG-маски/вырезки                           │
└─────────────────────────────────────────────────────────────────────────────────────────────┘
```

## 2. Приложение на Kotlin

### 2.1. Слои и пакеты

| Пакет | Назначение |
|---|---|
| `ru.lumina.photoeditor` | `Main.kt` (окно), `App.kt` (композиция состояния и действий) |
| `model` | `Adjustments` (+ `AdjustmentKey`, `AdjustmentGroup`, `Presets`), `BackgroundStyle` (+ `BackgroundOptions`, `CropRatios`, `ExportFormat`), `EditorDocument`, `LoadedImage`, `ImageBundle` |
| `imaging` | `ImageFiles` (I/O и растеризация), `ImageTransforms` (геометрия), `ImagePipeline` (цвет и композиция) |
| `editor` | `EditorController` — единственный владелец документа и истории |
| `ai` | `AiConfig`, `AiProtocol` (DTO), `AiServiceManager`, `BackgroundRemovalClient`, `AiBackgroundRemover` |
| `ui` | `Theme`, `Components`, `EditorTab`, `FileDialogs`, `TopBar`, `ToolRail`, `EmptyState`, `EditorCanvas`, `RightPanel`, `AdjustPanel`, `PresetsPanel`, `BackgroundPanel`, `GeometryPanel`, `Dialogs` |

### 2.2. Документ и история

`EditorDocument` — иммутабельный data class. В нём хранятся:

- `original` / `originalPreview` — исходник после EXIF-нормализации и ограничения размера;
- `base` / `previewBase` — текущая «запечённая» геометрия и результат удаления фона
  (`previewBase` — уменьшенная копия до 1600 px для быстрого превью);
- `adjustments` и `presetId` — цветовая коррекция (применяется динамически при отрисовке);
- `background` — подложка (имеет смысл только при `cutoutModel != null`, см. `effectiveBackground`);
- `cutoutModel` — имя модели, если фон уже удалён;
- `cropRatioId` — подсветка последнего кадрирования.

Такой подход разделяет «тяжёлые» операции (геометрия, вырезка — требуют нового растра) и
«лёгкие» (свет/цвет/подложка — считаются на лету из `base`). Экспорт всегда заново рендерит
`base` в полном разрешении с актуальными `adjustments` и `effectiveBackground`.

`EditorController` хранит:

- `historyAnchor` — последнее зафиксированное состояние;
- `undoStack` / `redoStack` (до 16 снимков) — зафиксированные состояния.

Перетаскивание ползунка вызывает `previewAdjustments` → `previewEdit` (без записи в историю).
Отпускание ползунка вызывает `commitPreview`, который сравнивает текущий документ с якорем и
добавляет один шаг истории. Дискретные действия (`applyPreset`, `setBackground`, поворот,
отражение, кадрирование, `applyAiCutout`, `resetAdjustments`, `resetAll`) идут через
`performEdit`: сначала фиксируется незавершённое превью, затем предыдущее состояние кладётся
в `undoStack`, а `redoStack` очищается. Любой метод контроллера вызывается только из UI-потока.

### 2.3. Загрузка изображения

`ImageFiles.loadBundle(file)`:

1. Проверяет существование файла и лимит 120 МБ.
2. Читает через `ImageIO.read`; ошибка или `null` → `ImageLoadException` с понятным текстом.
3. Читает EXIF-ориентацию (`metadata-extractor`, тег 0x0112) и применяет все 8 ориентаций.
4. Приводит растр к `TYPE_INT_ARGB` (не premultiplied).
5. Ограничивает размер: длинная сторона ≤ 6000 px и площадь ≤ 30 Мп; при уменьшении
   возвращает флаг `downscaled`, о котором UI сообщает пользователю.
6. Строит превью ≤ 1600 px по длинной стороне (если исходник меньше — переиспользует его же).

Чтение и декодирование выполняются в `Dispatchers.IO`; на время загрузки показывается
блокирующая плашка.

### 2.4. Конвейер отрисовки

`ImagePipeline.render(source, adjustments, background, flattenAlpha, flattenColor, checkCancelled)`
работает с копией пикселей `source` (исходный `BufferedImage` не изменяется) в порядке:

1. **Тон-кривая** по 256-значной LUT: экспозиция (±1.5 EV на диапазон −100…+100), светлые
   участки и тени (взвешенные по яркости), контраст, матовость (подъём чёрной точки).
2. **Цвет:** температура (сдвиг R↑/B↓), оттенок (G↓, R/B↑), насыщенность относительно luma.
3. **Подложка:** если фон не `Transparent`, полупрозрачные пиксели композитируются поверх
   цвета/вертикального градиента; при `Transparent` альфа сохраняется. Полностью прозрачные
   пиксели не тонируются (остаются `0`).
4. **Виньетка:** плавное радиальное затемнение (до 72 % на краях при значении 100).
5. **Сплющивание альфы** (для JPEG): полупрозрачные пиксели композитируются на `flattenColor`
   (белый).

`checkCancelled` вызывается перед началом, каждые 64 строки и после этапов — это позволяет
отменять устаревшие рендеры превью при перетаскивании ползунков (кооперативная отмена корутин).

### 2.5. Превью в UI

`App.kt` запускает `LaunchedEffect(document)`: при каждом изменении документа на
`Dispatchers.Default` выполняется `ImagePipeline.render` для `document.previewBase` с текущими
`adjustments` и `effectiveBackground` (`flattenAlpha = false`), результат конвертируется в
`ImageBitmap` через `BufferedImage.toComposeImageBitmap()` и складывается в `PreviewFrame`.
Предыдущий кадр остаётся на экране, пока не готов новый; при смене документа сбрасывается
масштаб/панорама (ключ — `document.previewBase.image`).

### 2.6. Холст (`EditorCanvas`)

- `viewport` измеряется через `onSizeChanged`; `fitScale` вписывает изображение в область
  с отступами (40 dp по бокам, 56 dp сверху под бейдж, 86 dp снизу под панель масштаба).
- Внутренний контейнер размером «изображение × fitScale» центрируется в `Box` и
  трансформируется `graphicsLayer { scaleX = zoom; scaleY = zoom; translationX/Y = pan }`.
  `zoom` относителен вписанному размеру: 1.0 — «По размеру», диапазон 0.25…12.
- Колесо мыши (`onPointerEvent(PointerEventType.Scroll)`) меняет масштаб относительно курсора;
  перетаскивание (`detectDragGestures`) двигает `pan`. `clampPan` не даёт увести изображение
  за пределы вьюпорта (если изображение больше вьюпорта).
- Шахматная подложка и мягкая тень рисуются под изображением; прозрачные пиксели показывают
  шахматку.
- Экран ожидания ИИ (`AiBusyOverlay`) перехватывает клики внутри холста и показывает стадию
  обработки, выбранную модель и пояснение про первую загрузку.

### 2.7. Удаление фона: поток

1. Пользователь на вкладке «Фон» выбирает модель и нажимает «Удалить фон».
2. `App.kt` запоминает ссылку `target = controller.document`, включает `aiBusy` (блокирует
   редактирование, но не переключение вкладок) и запускает корутину.
3. `AiBackgroundRemover.removeBackground(target, model, onStage)`:
   - `AiServiceManager.ensureServiceUrl()` — health-check или запуск сервиса (см. 2.10);
   - готовит вход: `ImageFiles.fitWithin(target.base.image, 2048)`, применяет текущую коррекцию
     через `ImagePipeline.render` (если она не нейтральна) и кодирует PNG;
   - `BackgroundRemovalClient.removeBackgroundMask(...)` отправляет JSON
     `{ imageBase64, mimeType: "image/png", model, output: "mask" }` и получает PNG-маску;
   - декодирует маску (`ImageFiles.decodeMask`), рендерит полноразмерный передний план с той же
     коррекцией, билинейно масштабирует маску к полному размеру (`resizeMask`), мультипликативно
     применяет её к альфе (`applyAlphaMask`) и строит превью (`makePreview`).
4. UI вызывает `controller.applyAiCutout(target, outcome)`. Метод проверяет, что документ всё ещё
   тот же объект (`===`), иначе результат отбрасывается. При успехе:
   - `base = outcome.full` (полное разрешение), `previewBase = outcome.preview`;
   - `adjustments` сбрасываются в нейтральные, `presetId = "original"` — коррекция уже «запечена»
     в пиксели вырезки;
   - `background = Transparent`, `cutoutModel = "<имя модели>"`, `cropRatioId` сохраняется.
5. Снэкбар показывает модель и длительность обработки; при ошибке открывается `ErrorDialog`
   с подсказкой (Node.js/npm/журнал сервиса).

Исходный объект сохраняет детализацию полного разрешения, потому что маска — единственное, что
возвращается из нейросети в уменьшенном разрешении; альфа применяется к полноразмерному растру.

### 2.8. Геометрия

`ImageTransforms` реализует поворот на 90° в обе стороны, отражения и прямоугольное
кадрирование. `cropToAspectRatio` обрезает по центру; если соотношение уже совпадает с точностью
0.4 %, возвращает `null` (UI показывает уведомление). Каждая операция создаёт новый растр
`TYPE_INT_ARGB`, поэтому шаги независимо отменяются. После поворота на 90° отметка `1:1`
сохраняется (квадрат остаётся квадратом), остальные пропорции сбрасываются; отражения сохраняют
`cropRatioId`.

### 2.9. Экспорт

1. Кнопка «Экспорт» или Ctrl/⌘+S открывает оверлей `ExportOverlay`: PNG / JPEG, для JPEG —
   качество 60–100 (по умолчанию 92), пояснение о прозрачности.
2. После выбора формата открывается системный `JFileChooser` (`FileDialogs.chooseSaveFile`):
   подставляется имя `<имя>_lumina.<ext>`, проверяется/дописывается расширение, при
   существующем файле запрашивается подтверждение замены. Если пользователь отменил диалог,
   оверлей остаётся открытым.
3. В `Dispatchers.Default` выполняется `ImagePipeline.render(base, adjustments,
   effectiveBackground, flattenAlpha = (format == JPEG), flattenColor = белый)` и кодирование:
   PNG — `ImageIO.write("png")`; JPEG — `ImageWriteParam` с явным качеством, предварительно
   растр переводится в `TYPE_INT_RGB` на белом фоне.
4. Запись файла — в `Dispatchers.IO`; на время рендера и записи показывается блокирующая плашка.
   Успех — снэкбар с именем файла и размером; ошибка — `ErrorDialog`.

### 2.10. Автозапуск и жизненный цикл ИИ-сервиса

`AiServiceManager`:

- `baseUrl = http://127.0.0.1:<порт>` (`LUMINA_AI_PORT`, по умолчанию 3927);
- `ensureServiceUrl()` — `withContext(Dispatchers.IO) { mutex.withLock { ... } }`: повторные
  запросы сериализуются, блокировки не происходят в UI-потоке;
- `isHealthy()` — `GET /health` с таймаутом 2 с; проверяет `status == "ok"` и
  `service == "lumina-ai"`;
- `startService()` — ищет `ai-service` (`LUMINA_AI_DIR`, `-Dlumina.ai.dir`, затем `user.dir`
  и до 6 родительских каталогов), проверяет наличие `dist/server.js`, создаёт каталог
  `.cache`, запускает `node dist/server.js` в каталоге сервиса с перенаправлением
  stdout/stderr в `.cache/ai-service.log`, передаёт `AI_HOST`/`AI_PORT`, ждёт `isHealthy()`
  до 45 с (при падении процесса показывает хвост журнала);
- `ownedProcess` — процесс, запущенный приложением; `close()` (вызывается из
  `DisposableEffect.onDispose` при закрытии окна и из shutdown-hook) завершает только его:
  `destroy()`, ожидание 2 с, при необходимости `destroyForcibly()`.

`BackgroundRemovalClient` использует `java.net.http.HttpClient` с таймаутом соединения 5 с и
таймаутом запроса 15 минут (первая загрузка модели может быть долгой). Ошибки сервиса
декодируются из `{ error, message }` и пробрасываются как `AiServiceException` с текстом
сообщения сервиса.

### 2.11. UI-композиция

- `Main.kt` — окно 1440×920 dp по центру, минимум 1180×760 px.
- `LuminaTheme` — тёмная палитра `LuminaColors` (фон `#0B0E13`, панели `#12171F/#19212C`,
  акцент `#FFB454 → #FF8748`, успех `#63D6A2`, ошибка `#FF7B7B`).
- `TopBar` — логотип, имя файла, размеры/формат, индикатор изменений, Undo/Redo, «Открыть»,
  «Экспорт».
- `ToolRail` — 4 вкладки: «Правка», «Фильтры», «Фон», «Кадр»; переключение доступно и во время
  работы ИИ.
- `RightPanel` — заголовок активной вкладки и прокручиваемое содержимое:
  - `AdjustPanel` — 3 группы ползунков (Свет, Цвет, Эффекты) с целочисленным шагом, сброс
    коррекции и «Сбросить всё к оригиналу»;
  - `PresetsPanel` — сетка 2×5 карточек с градиентными образцами и отметкой активного пресета;
  - `BackgroundPanel` — выбор модели, кнопка запуска, статус, 12 образцов подложки (до вырезки
    заблокированы и приглушены);
  - `GeometryPanel` — 4 плитки трансформаций, 8 кнопок пропорций, сводка о размере.
- `EmptyState` — стартовый экран с описанием возможностей и кнопкой открытия.
- `Dialogs.kt` — `ErrorDialog` (Material3 `AlertDialog`), `ExportOverlay` (собственная
  модальная карточка поверх окна), `BlockingOverlay` (открытие/сохранение).
- `SnackbarHost` в `App.kt` — всплывающие уведомления о результате операций.

### 2.12. Корутины и потоки

| Работа | Поток / диспетчер |
|---|---|
| Композиция, состояние, ввод | UI-поток Compose (Swing EDT через `kotlinx-coroutines-swing`) |
| Рендер превью | `Dispatchers.Default`, отмена при смене документа |
| Чтение файла, запись экспорта | `Dispatchers.IO` |
| HTTP к сервису, health-check, запуск процесса | `Dispatchers.IO` |
| Финальный рендер и кодирование экспорта | `Dispatchers.Default` |
| Обновление стадий ИИ в UI | `withContext(Dispatchers.Main.immediate)` в `AiBackgroundRemover` |

## 3. TypeScript-сервис

### 3.1. HTTP-слой (`server.ts`)

- `node:http`, без фреймворков. Маршруты: `GET/HEAD /health`, `GET /api/v1/models`,
  `POST /api/v1/remove-background`, `GET /` (справка).
- Валидация: `Content-Type` должен содержать `application/json`; тело читается потоково с
  ограничением `AI_MAX_BODY_MB` (по умолчанию 96 МБ); `imageBase64` — непустая строка,
  поддерживается префикс `data:...;base64,`, пробелы вырезаются, проверяется алфавит base64;
  `model` ∈ {`rmbg`, `modnet`}; `output` ∈ {`cutout`, `mask`}.
- Ответы — JSON с `Content-Length`, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`.
- Ошибки — `ApiError(statusCode, code, message)`; клиенту отдаётся `{ error, message }` с
  русскоязычным пояснением, в лог пишется строка запроса и (для 5xx) сообщение.
- `server.on("error")`: при `EADDRINUSE` выводит понятное сообщение и завершает процесс.
- Graceful shutdown по `SIGINT`/`SIGTERM`: `server.close()`, принудительный выход через 4 с.

### 3.2. `BackgroundRemover` (`backgroundRemover.ts`)

- Конструктор задаёт `env.cacheDir`, `env.allowLocalModels = false`, `env.allowRemoteModels = true`,
  `env.useFSCache = true`.
- **Очередь:** `enqueue` выстраивает задачи цепочкой промисов — одновременно выполняется только
  один тяжёлый инференс.
- **Ленивая загрузка и дедупликация:** `ensureModel` загружает выбранную модель при первом
  запросе; параллельные запросы одной модели ждут один и тот же промис (`loading: Map`).
  Загруженные модели остаются в памяти до завершения процесса; переключение между `rmbg` и
  `modnet` возможно без выгрузки предыдущей.
- **Декодирование входа:** `sharp(input, { limitInputPixels, sequentialRead: true })`,
  `.ensureAlpha().raw().toBuffer({ resolveWithObject: true })` → `Uint8ClampedArray` →
  `RawImage(pixels, width, height, 4)`. EXIF-поворот намеренно не применяется: Kotlin уже
  присылает нормализованный PNG, и координаты маски должны совпадать с пикселями.
- **RMBG-1.4:** `AutoModel.from_pretrained("briaai/RMBG-1.4", { config: { model_type: "custom" },
  progress_callback })` и `AutoProcessor.from_pretrained(...)` с конфигурацией из официального
  примера (нормализация, ресайз 1024×1024, mean 0.5, std 1, rescale 1/255, resample 2).
  Инференс: `processor(image)` → `pixel_values`; `model({ input: pixel_values })` → `output`
  формы `[batch, 1, H, W]`; берётся `output[0]`, `×255`, `uint8`, `RawImage.fromTensor`,
  при необходимости `resize` к размеру входа; результат — `cutout.putAlpha(mask)`.
- **MODNet:** `pipeline("background-removal", "Xenova/modnet", { progress_callback })`;
  вызов `segmenter(image)` возвращает `RawImage[]`; берётся первый элемент и при необходимости
  приводится к RGBA.
- **Кодирование результата:** `output = "mask"` — из альфа-канала собирается одноканальный
  буфер width×height и кодируется `sharp(..., { raw: { width, height, channels: 1 } }).png()`;
  `output = "cutout"` — `RawImage.toSharp().png()`. Kotlin запрашивает `mask`.
- **Прогресс:** `progress_callback` Transformers.js преобразуется в строки вида
  «RMBG-1.4: загрузка model.onnx — 40 %» (шаг 10 %), которые пишутся в лог сервиса
  (`AI_LOG_PROGRESS != 0`).
- **Ошибки загрузки модели** оборачиваются в `ApiError(502, "MODEL_LOAD_FAILED", ...)` с
  подсказкой про интернет и кэш; ошибки декодирования — `400 INVALID_IMAGE` /
  `413 IMAGE_TOO_LARGE`.

### 3.3. Конфигурация (`config.ts`, `models.ts`)

- `SERVICE_ROOT` вычисляется от `import.meta.url` и работает и для `src/` (tsx), и для `dist/`.
- `config`: имя сервиса `lumina-ai`, версия `1.0.0`, `host`, `port`, `cacheDir`, `defaultModel`,
  лимиты тела/пикселей/стороны, `logProgress`.
- `MODELS` — реестр из двух моделей; `DEFAULT_MODEL` выбирается из `AI_DEFAULT_MODEL`
  с откатом на `rmbg`, если значение неизвестно.
- `MODEL_IDS` экспортируется как `readonly ModelId[]`; `isModelId`/`isOutputMode` — тайп-гарды
  для входящего JSON.

## 4. Ключевые компромиссы

| Решение | Причина | Следствие |
|---|---|---|
| Запрос к ИИ в уменьшении до 2048 px, маска масштабируется к полному кадру | Инференс на CPU в высоком разрешении слишком медленный и требовательный к памяти | Края маски чуть мягче, чем при инференсе в полном разрешении; детали исходника сохраняются |
| Хранить `base` и `previewBase` раздельно | Превью до 1600 px позволяет плавно двигать ползунки | Дополнительная память под уменьшенную копию |
| Тяжёлые операции «запекаются» в растр, лёгкие — нет | Простая и предсказуемая история без хранения стека операций | После удаления фона коррекция сбрасывается, так как уже вошла в пиксели вырезки |
| Свой ZIP-контейнер истории (снимки document) | Снимки дёшевы (растры общие по ссылке, новые создаются только при геометрии/вырезке) | Лимит 16 шагов |
| Кадрирование по центру | Не требуется интерактивная рамка и сложная координация с зумом | Нельзя выбрать произвольную область |
| Сервис на «сыром» `node:http` | Нет лишних зависимостей, полный контроль над лимитами и ошибками | Валидация запросов написана вручную |
| Очередь запросов в сервисе | ONNX Runtime плохо переносит параллельные тяжёлые инференсы | Второй запрос ждёт первый (в UI это не проявляется: приложение шлёт по одному запросу) |
| `withContext(Dispatchers.IO)` снаружи `mutex.withLock` | Захват мьютекса не блокирует UI-поток | — |
