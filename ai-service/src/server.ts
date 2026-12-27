import { mkdir } from "node:fs/promises";
import { createServer, type IncomingMessage, type Server, type ServerResponse } from "node:http";
import { BackgroundRemover } from "./backgroundRemover.js";
import { config } from "./config.js";
import { ApiError, errorMessage } from "./errors.js";
import {
  DEFAULT_MODEL,
  MODEL_IDS,
  MODELS,
  isModelId,
  isOutputMode,
  modelList,
  type ModelId,
  type OutputMode,
} from "./models.js";

interface RemoveRequest {
  imageBuffer: Buffer;
  model: ModelId;
  output: OutputMode;
}

const remover = new BackgroundRemover();

function sendJson(res: ServerResponse, statusCode: number, payload: unknown): void {
  if (res.headersSent || res.writableEnded) return;
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
    "Cache-Control": "no-store",
    "X-Content-Type-Options": "nosniff",
  });
  res.end(body);
}

async function readJsonBody(req: IncomingMessage): Promise<unknown> {
  const declaredLength = Number(req.headers["content-length"] ?? "0");
  if (Number.isFinite(declaredLength) && declaredLength > config.maxBodyBytes) {
    req.resume();
    throw new ApiError(
      413,
      "PAYLOAD_TOO_LARGE",
      `Тело запроса слишком большое (максимум ${Math.round(config.maxBodyBytes / 1024 / 1024)} МБ).`,
    );
  }

  const chunks: Buffer[] = [];
  let total = 0;

  for await (const chunk of req) {
    const buffer = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk as Uint8Array);
    total += buffer.length;
    if (total > config.maxBodyBytes) {
      req.resume();
      throw new ApiError(
        413,
        "PAYLOAD_TOO_LARGE",
        `Тело запроса слишком большое (максимум ${Math.round(config.maxBodyBytes / 1024 / 1024)} МБ).`,
      );
    }
    chunks.push(buffer);
  }

  if (total === 0) {
    throw new ApiError(400, "EMPTY_BODY", "Пустое тело запроса.");
  }

  const raw = Buffer.concat(chunks).toString("utf8");
  try {
    return JSON.parse(raw) as unknown;
  } catch {
    throw new ApiError(400, "INVALID_JSON", "Некорректный JSON в теле запроса.");
  }
}

function parseRemoveRequest(body: unknown): RemoveRequest {
  if (typeof body !== "object" || body === null || Array.isArray(body)) {
    throw new ApiError(400, "INVALID_REQUEST", "Ожидался JSON-объект.");
  }

  const record = body as Record<string, unknown>;

  if (typeof record.imageBase64 !== "string" || record.imageBase64.trim().length === 0) {
    throw new ApiError(
      400,
      "MISSING_IMAGE",
      "Поле imageBase64 обязательно: передайте изображение в base64 (PNG, JPEG и т. п.).",
    );
  }

  const model = record.model === undefined ? DEFAULT_MODEL : record.model;
  if (!isModelId(model)) {
    throw new ApiError(
      400,
      "UNKNOWN_MODEL",
      `Неизвестная модель. Доступные значения: ${MODEL_IDS.join(", ")}.`,
    );
  }

  const output = record.output === undefined ? "cutout" : record.output;
  if (!isOutputMode(output)) {
    throw new ApiError(
      400,
      "UNKNOWN_OUTPUT",
      "Поле output должно быть \"cutout\" (PNG с прозрачностью) или \"mask\" (PNG-маска).",
    );
  }

  let base64 = record.imageBase64.trim();
  // Разрешаем data URL: "data:image/png;base64,....".
  if (base64.startsWith("data:")) {
    const comma = base64.indexOf(",");
    if (comma !== -1) base64 = base64.slice(comma + 1);
  }
  base64 = base64.replace(/\s+/g, "");

  if (base64.length < 16 || !/^[A-Za-z0-9+/]+={0,2}$/.test(base64)) {
    throw new ApiError(400, "INVALID_BASE64", "Поле imageBase64 не является корректной base64-строкой.");
  }

  const imageBuffer = Buffer.from(base64, "base64");
  if (imageBuffer.length === 0) {
    throw new ApiError(400, "INVALID_IMAGE_DATA", "Не удалось декодировать base64 изображения.");
  }

  return { imageBuffer, model, output };
}

function healthPayload(): Record<string, unknown> {
  return {
    status: "ok",
    service: config.serviceName,
    version: config.version,
    defaultModel: DEFAULT_MODEL,
    loadedModel: remover.loadedModel,
    models: modelList(),
  };
}

async function handleRequest(req: IncomingMessage, res: ServerResponse): Promise<void> {
  const method = req.method ?? "GET";
  const url = new URL(req.url ?? "/", `http://${config.host}:${config.port}`);
  const pathname = url.pathname.replace(/\/+$/, "") || "/";

  if (pathname === "/health") {
    if (method !== "GET" && method !== "HEAD") {
      throw new ApiError(405, "METHOD_NOT_ALLOWED", "Используйте GET /health.");
    }
    if (method === "HEAD") {
      res.writeHead(200, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
      res.end();
      return;
    }
    sendJson(res, 200, healthPayload());
    return;
  }

  if (pathname === "/api/v1/models") {
    if (method !== "GET") {
      throw new ApiError(405, "METHOD_NOT_ALLOWED", "Используйте GET /api/v1/models.");
    }
    sendJson(res, 200, {
      defaultModel: DEFAULT_MODEL,
      loadedModel: remover.loadedModel,
      models: modelList(),
    });
    return;
  }

  if (pathname === "/api/v1/remove-background") {
    if (method !== "POST") {
      throw new ApiError(405, "METHOD_NOT_ALLOWED", "Используйте POST /api/v1/remove-background.");
    }
    const contentType = req.headers["content-type"] ?? "";
    if (!contentType.toLowerCase().includes("application/json")) {
      throw new ApiError(415, "UNSUPPORTED_MEDIA_TYPE", "Ожидается Content-Type: application/json.");
    }

    const body = await readJsonBody(req);
    const parsed = parseRemoveRequest(body);
    const result = await remover.removeBackground(parsed.imageBuffer, {
      model: parsed.model,
      output: parsed.output,
    });

    sendJson(res, 200, {
      imageBase64: result.image.toString("base64"),
      output: result.output,
      width: result.width,
      height: result.height,
      model: result.model,
      modelName: result.modelName,
      durationMs: result.durationMs,
      loadDurationMs: result.loadDurationMs,
    });
    return;
  }

  if (pathname === "/") {
    sendJson(res, 200, {
      service: config.serviceName,
      version: config.version,
      message: "Lumina AI service. Доступные маршруты: GET /health, GET /api/v1/models, POST /api/v1/remove-background.",
    });
    return;
  }

  throw new ApiError(404, "NOT_FOUND", `Маршрут ${method} ${pathname} не найден.`);
}

function logRequest(method: string, pathname: string, statusCode: number, startedAt: number, error?: unknown): void {
  const ms = Date.now() - startedAt;
  const suffix = error ? ` — ${errorMessage(error)}` : "";
  const line = `[ai] ${method} ${pathname} → ${statusCode} (${ms} мс)${suffix}`;
  if (statusCode >= 500) console.error(line);
  else console.log(line);
}

export function createLuminaServer(): Server {
  return createServer((req, res) => {
    const startedAt = Date.now();
    const method = req.method ?? "GET";
    const pathname = (req.url ?? "/").split("?")[0] ?? "/";

    void handleRequest(req, res)
      .then(() => {
        logRequest(method, pathname, res.statusCode || 200, startedAt);
      })
      .catch((error: unknown) => {
        let statusCode = 500;
        let code = "INTERNAL_ERROR";
        let message = "Внутренняя ошибка ИИ-сервиса. Подробности смотрите в журнале.";

        if (error instanceof ApiError) {
          statusCode = error.statusCode;
          code = error.code;
          message = error.message;
        } else {
          console.error("[ai] Необработанная ошибка:", error);
        }

        if (!res.headersSent) {
          sendJson(res, statusCode, { error: code, message });
        } else if (!res.writableEnded) {
          res.end();
        }
        logRequest(method, pathname, statusCode, startedAt, error);
      });
  });
}

async function main(): Promise<void> {
  await mkdir(config.cacheDir, { recursive: true });

  const server = createLuminaServer();

  server.on("error", (error: NodeJS.ErrnoException) => {
    if (error.code === "EADDRINUSE") {
      console.error(
        `[ai] Порт ${config.port} уже занят. Остановите другой экземпляр сервиса или задайте другой AI_PORT.`,
      );
    } else {
      console.error("[ai] Ошибка HTTP-сервера:", error);
    }
    process.exit(1);
  });

  server.listen(config.port, config.host, () => {
    console.log(`[ai] Lumina AI service v${config.version} запущен: http://${config.host}:${config.port}`);
    console.log(`[ai] Модель по умолчанию: ${DEFAULT_MODEL} (${MODELS[DEFAULT_MODEL].repoId})`);
    console.log(`[ai] Кэш моделей: ${config.cacheDir}`);
    console.log("[ai] Доступно: RMBG-1.4 (rmbg) и MODNet (modnet).");
  });

  let shuttingDown = false;
  const shutdown = (signal: string): void => {
    if (shuttingDown) return;
    shuttingDown = true;
    console.log(`[ai] Получен ${signal}, завершаю работу…`);
    server.close(() => process.exit(0));
    setTimeout(() => process.exit(1), 4000).unref();
  };

  process.on("SIGINT", () => shutdown("SIGINT"));
  process.on("SIGTERM", () => shutdown("SIGTERM"));

  process.on("unhandledRejection", (reason) => {
    console.error("[ai] Необработанный reject:", reason);
  });
}

main().catch((error: unknown) => {
  console.error("[ai] Не удалось запустить сервис:", error);
  process.exit(1);
});
