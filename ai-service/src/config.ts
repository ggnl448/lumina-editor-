import path from "node:path";
import { fileURLToPath } from "node:url";

const currentDir = path.dirname(fileURLToPath(import.meta.url));

/**
 * Корень пакета ai-service.
 * Работает и для src/config.ts (tsx), и для dist/config.js (node).
 */
export const SERVICE_ROOT = path.resolve(currentDir, "..");

function readPositiveInt(name: string, fallback: number): number {
  const raw = process.env[name];
  if (!raw) return fallback;
  const value = Number.parseInt(raw, 10);
  return Number.isFinite(value) && value > 0 ? value : fallback;
}

export const config = {
  serviceName: "lumina-ai",
  version: "1.0.0",
  host: process.env.AI_HOST?.trim() || "127.0.0.1",
  port: readPositiveInt("AI_PORT", 3927),
  /** Куда Transformers.js складывает скачанные модели. */
  cacheDir: process.env.AI_CACHE_DIR
    ? path.resolve(process.env.AI_CACHE_DIR)
    : path.join(SERVICE_ROOT, ".cache", "huggingface"),
  /** Модель по умолчанию, если клиент не передал model. */
  defaultModel: process.env.AI_DEFAULT_MODEL?.trim() || "rmbg",
  /** Максимальный размер JSON-запроса. */
  maxBodyBytes: readPositiveInt("AI_MAX_BODY_MB", 96) * 1024 * 1024,
  /** Защита от слишком больших изображений (пикселей). */
  maxImagePixels: readPositiveInt("AI_MAX_IMAGE_PIXELS", 40_000_000),
  /** Максимальная сторона входного изображения для ИИ. */
  maxInputEdge: readPositiveInt("AI_MAX_INPUT_EDGE", 4096),
  /** Подробные логи загрузки модели. */
  logProgress: (process.env.AI_LOG_PROGRESS ?? "1") !== "0",
} as const;
