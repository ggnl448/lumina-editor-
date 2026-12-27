# HTTP API сервиса `lumina-ai`

Локальный TypeScript-сервис для удаления фона. По умолчанию слушает `http://127.0.0.1:3927`.
Приложение Lumina запускает его автоматически, но сервис можно использовать и отдельно
(`cd ai-service && npm start` после `npm run build` или `npm run dev` без сборки).

- Формат обмена: JSON в UTF-8.
- Аутентификации нет: сервис рассчитан на петлевой интерфейс и не должен публиковаться в сеть.
- Ошибки: HTTP-статус ≠ 2xx и тело `{ "error": "<КОД>", "message": "<текст на русском>" }`.

## Переменные окружения

| Переменная | По умолчанию | Описание |
|---|---|---|
| `AI_HOST` | `127.0.0.1` | Адрес прослушивания |
| `AI_PORT` | `3927` | Порт |
| `AI_DEFAULT_MODEL` | `rmbg` | Модель, если `model` не передан (`rmbg` или `modnet`; неизвестное значение → `rmbg`) |
| `AI_CACHE_DIR` | `<ai-service>/.cache/huggingface` | Каталог кэша моделей |
| `AI_MAX_BODY_MB` | `96` | Лимит размера JSON-тела запроса (МБ) |
| `AI_MAX_IMAGE_PIXELS` | `40000000` | Лимит числа пикселей входного изображения |
| `AI_MAX_INPUT_EDGE` | `4096` | Лимит длинной стороны входного изображения (px) |
| `AI_LOG_PROGRESS` | `1` | `0` — отключить логи прогресса загрузки моделей |

При автозапуске из Kotlin сервис получает `AI_HOST=127.0.0.1` и
`AI_PORT=<LUMINA_AI_PORT или 3927>`.

---

## `GET /health`

Проверка готовности. Также поддерживается `HEAD /health` (200 без тела).

**Ответ `200 OK`:**

```json
{
  "status": "ok",
  "service": "lumina-ai",
  "version": "1.0.0",
  "defaultModel": "rmbg",
  "loadedModel": null,
  "models": [
    {
      "id": "rmbg",
      "name": "RMBG-1.4",
      "repoId": "briaai/RMBG-1.4",
      "task": "universal-background-removal",
      "description": "Универсальная модель BRIA AI для предметов, сцен, животных и людей. Лучшее качество на сложных изображениях.",
      "sizeHint": "≈ 168 МБ",
      "recommendedFor": ["предметы", "сцены", "животные", "люди"]
    },
    {
      "id": "modnet",
      "name": "MODNet",
      "repoId": "Xenova/modnet",
      "task": "portrait-matting",
      "description": "Компактная и быстрая модель для портретов и селфи. Хорошо сохраняет мягкие края волос.",
      "sizeHint": "≈ 25 МБ",
      "recommendedFor": ["портреты", "селфи"]
    }
  ]
}
```

- `loadedModel` — `null` до первого инференса или `"rmbg"` / `"modnet"` — модель, последней
  использованная для инференса.
- Kotlin-клиент считает сервис «своим», только если `status == "ok"` и `service == "lumina-ai"`.

Другие методы для `/health` → `405 METHOD_NOT_ALLOWED`.

---

## `GET /api/v1/models`

**Ответ `200 OK`:**

```json
{
  "defaultModel": "rmbg",
  "loadedModel": "modnet",
  "models": [ /* те же дескрипторы, что в /health */ ]
}
```

Другие методы → `405 METHOD_NOT_ALLOWED`.

---

## `POST /api/v1/remove-background`

Удаляет фон и возвращает либо PNG-вырезку с прозрачностью (`cutout`), либо одноканальную
8-битную PNG-маску (`mask`).

### Заголовки

```
Content-Type: application/json
Accept: application/json
```

Если `Content-Type` не содержит `application/json` → `415 UNSUPPORTED_MEDIA_TYPE`.

### Тело запроса

```json
{
  "imageBase64": "iVBORw0KGgoAAAANSUhEUgAA...",
  "mimeType": "image/png",
  "model": "rmbg",
  "output": "mask"
}
```

| Поле | Тип | Обязательное | По умолчанию | Описание |
|---|---|---|---|---|
| `imageBase64` | string | да | — | Изображение в base64 (PNG, JPEG, WebP, TIFF, GIF, AVIF). Допускается префикс `data:<mime>;base64,`; пробелы и переводы строк вырезаются. Минимум 16 символов после очистки |
| `mimeType` | string | нет | — | Принимается для совместимости и не используется: формат определяется по содержимому (`sharp`) |
| `model` | string | нет | значение `AI_DEFAULT_MODEL` (обычно `rmbg`) | `rmbg` — RMBG-1.4; `modnet` — MODNet |
| `output` | string | нет | `cutout` | `cutout` — RGBA PNG; `mask` — 8-битный grayscale PNG, где значение пикселя = альфа-канал |

Ограничения на входное изображение:

- размер JSON-тела ≤ `AI_MAX_BODY_MB` (96 МБ по умолчанию);
- число пикселей ≤ `AI_MAX_IMAGE_PIXELS` (40 000 000);
- длинная сторона ≤ `AI_MAX_INPUT_EDGE` (4096 px);
- EXIF-ориентация не применяется (декодирование идёт без `rotate()`).

Тело обрабатывается последовательно: пока идёт один инференс, следующий запрос ждёт в очереди.

### Ответ `200 OK`

```json
{
  "imageBase64": "iVBORw0KGgoAAAANSUhEUgAA...",
  "output": "mask",
  "width": 1024,
  "height": 1024,
  "model": "rmbg",
  "modelName": "RMBG-1.4",
  "durationMs": 1840,
  "loadDurationMs": 0
}
```

| Поле | Тип | Описание |
|---|---|---|
| `imageBase64` | string | base64 PNG-результата: `mask` — один канал (значение = непрозрачность), `cutout` — RGBA |
| `output` | string | `cutout` или `mask` — совпадает с запрошенным режимом |
| `width`, `height` | number | Размеры результата (совпадают с размерами входного изображения) |
| `model` | string | `rmbg` или `modnet` |
| `modelName` | string | `RMBG-1.4` или `MODNet` |
| `durationMs` | number | Полное время обработки запроса (включая загрузку модели, если она была), мс |
| `loadDurationMs` | number | Время загрузки/инициализации модели в этом запросе, мс (`0`, если модель уже была в памяти) |

### Примеры

Вырезка в PNG (jq + base64):

```bash
curl -s http://127.0.0.1:3927/api/v1/remove-background \
  -H 'Content-Type: application/json' \
  -d "$(jq -n --rawfile b <(base64 -w0 photo.jpg) \
        '{imageBase64: $b, model: "rmbg", output: "cutout"}')" \
  | jq -r '.imageBase64' | base64 -d > cutout.png
```

Только маска (так делает приложение Lumina):

```bash
curl -s http://127.0.0.1:3927/api/v1/remove-background \
  -H 'Content-Type: application/json' \
  -d '{"imageBase64":"'"$(base64 -w0 photo.jpg)"'","model":"modnet","output":"mask"}' \
  | jq -r '.imageBase64' | base64 -d > mask.png
```

Проверка здоровья:

```bash
curl -s http://127.0.0.1:3927/health | jq '{status, service, version, loadedModel}'
```

### Как это работает внутри

- **RMBG-1.4** (`rmbg`): `AutoModel` + `AutoProcessor` из `@huggingface/transformers`
  (`briaai/RMBG-1.4`). Вход ресайзится процессором до 1024×1024, выходной тензор `[1,1,H,W]`
  переводится в 8-битную маску и масштабируется к размеру исходного входа.
- **MODNet** (`modnet`): `pipeline("background-removal", "Xenova/modnet")`, результат —
  `RawImage` с альфа-каналом.
- **Результат:** для `mask` из RGBA берётся только альфа-канал и кодируется одноканальным PNG;
  для `cutout` RGBA-изображение кодируется PNG через `sharp`.
- **Модели** загружаются лениво при первом запросе и кэшируются на диске
  (`ai-service/.cache/huggingface`). Без интернета первый запрос завершится ошибкой
  `MODEL_LOAD_FAILED`; после успешной загрузки сеть не требуется.

---

## Ошибки

Формат тела:

```json
{
  "error": "UNKNOWN_MODEL",
  "message": "Неизвестная модель. Доступные значения: rmbg, modnet."
}
```

| HTTP | `error` | Когда возникает |
|---|---|---|
| 400 | `EMPTY_BODY` | Тело запроса пустое |
| 400 | `INVALID_JSON` | Тело не является корректным JSON |
| 400 | `INVALID_REQUEST` | Тело — не JSON-объект (массив, строка, `null`) |
| 400 | `MISSING_IMAGE` | Поле `imageBase64` отсутствует, не строка или пустое |
| 400 | `UNKNOWN_MODEL` | `model` не `rmbg` и не `modnet` |
| 400 | `UNKNOWN_OUTPUT` | `output` не `cutout` и не `mask` |
| 400 | `INVALID_BASE64` | `imageBase64` не проходит проверку base64 |
| 400 | `INVALID_IMAGE_DATA` | Из base64 не удалось получить байты |
| 400 | `EMPTY_IMAGE` | Байты изображения пустые (на уровне декодера) |
| 400 | `INVALID_IMAGE` | `sharp` не смог декодировать изображение (или не получилось получить RGBA-пиксели) |
| 404 | `NOT_FOUND` | Неизвестный маршрут |
| 405 | `METHOD_NOT_ALLOWED` | Неподдерживаемый метод для существующего маршрута |
| 413 | `PAYLOAD_TOO_LARGE` | `Content-Length` или фактический объём тела больше `AI_MAX_BODY_MB` |
| 413 | `IMAGE_TOO_LARGE` | Изображение превышает `AI_MAX_IMAGE_PIXELS` или `AI_MAX_INPUT_EDGE` |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | `Content-Type` не содержит `application/json` |
| 500 | `MODEL_NOT_LOADED` | Внутренняя несогласованность: инференс вызван без загруженной модели |
| 500 | `INTERNAL_ERROR` | Любая необработанная ошибка (подробности — в журнале сервиса) |
| 502 | `MODEL_LOAD_FAILED` | Не удалось скачать/загрузить веса модели (нет сети, нет места, ошибка Hugging Face) |

Журнал сервиса при автозапуске из приложения: `ai-service/.cache/ai-service.log`.
