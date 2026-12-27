import { mkdir } from "node:fs/promises";
import {
  AutoModel,
  AutoProcessor,
  RawImage,
  env,
  pipeline,
  type BackgroundRemovalPipelineType,
  type PretrainedConfig,
  type Tensor,
} from "@huggingface/transformers";
import sharp from "sharp";
import { config } from "./config.js";
import { ApiError, errorMessage } from "./errors.js";
import {
  DEFAULT_MODEL,
  MODELS,
  type ModelDescriptor,
  type ModelId,
  type OutputMode,
} from "./models.js";

export type ProgressListener = (message: string) => void;

export interface RemoveBackgroundOptions {
  model?: ModelId;
  output?: OutputMode;
  onProgress?: ProgressListener;
}

export interface RemoveBackgroundResult {
  /** PNG: 8-битная маска (output=mask) или RGBA-вырезка (output=cutout). */
  image: Buffer;
  output: OutputMode;
  width: number;
  height: number;
  model: ModelId;
  modelName: string;
  durationMs: number;
  loadDurationMs: number;
}

type RmbgModel = Awaited<ReturnType<typeof AutoModel.from_pretrained>>;
type RmbgProcessor = Awaited<ReturnType<typeof AutoProcessor.from_pretrained>>;

/**
 * Информация о прогрессе из Transformers.js.
 * Поля необязательны, потому что события загрузки бывают разных видов.
 */
interface RawProgressInfo {
  status?: string;
  name?: string;
  file?: string;
  progress?: number;
  loaded?: number;
  total?: number;
  task?: string;
  model?: string;
}

interface DecodedImage {
  image: RawImage;
  width: number;
  height: number;
}

/**
 * Обёртка над Transformers.js.
 *
 * - RMBG-1.4 запускается через AutoModel + AutoProcessor (универсальная модель).
 * - MODNet запускается через готовый pipeline("background-removal").
 * - Запросы выполняются последовательно, чтобы не перегружать память ONNX Runtime.
 * - Модель загружается лениво при первом запросе и кэшируется на диске.
 */
export class BackgroundRemover {
  private modnet: BackgroundRemovalPipelineType | null = null;
  private rmbgModel: RmbgModel | null = null;
  private rmbgProcessor: RmbgProcessor | null = null;
  private loadedModelId: ModelId | null = null;

  private readonly loading = new Map<ModelId, Promise<void>>();
  private queue: Promise<void> = Promise.resolve();

  constructor(private readonly cacheDir: string = config.cacheDir) {
    env.cacheDir = cacheDir;
    env.allowLocalModels = false;
    env.allowRemoteModels = true;
    env.useFSCache = true;
  }

  /** Модель, которая последней была использована для инференса. */
  get loadedModel(): ModelId | null {
    return this.loadedModelId;
  }

  async removeBackground(
    input: Buffer,
    options: RemoveBackgroundOptions = {},
  ): Promise<RemoveBackgroundResult> {
    const modelId = options.model ?? DEFAULT_MODEL;
    const output = options.output ?? "cutout";
    const descriptor = MODELS[modelId];
    const notify = (message: string): void => {
      if (config.logProgress) console.log(`[ai] ${message}`);
      options.onProgress?.(message);
    };

    return this.enqueue(async () => {
      const startedAt = Date.now();

      // Сначала декодируем изображение: при ошибке не тратим время на загрузку модели.
      let decoded: DecodedImage;
      try {
        decoded = await decodeImage(input);
      } catch (error) {
        if (error instanceof ApiError) throw error;
        throw new ApiError(
          400,
          "INVALID_IMAGE",
          "Не удалось декодировать изображение. Поддерживаются PNG, JPEG, WebP, TIFF, GIF и AVIF.",
        );
      }

      const loadStartedAt = Date.now();
      await this.ensureModel(modelId, notify);
      const loadDurationMs = Date.now() - loadStartedAt;

      notify(`Модель ${descriptor.name} готова. Анализирую изображение…`);
      const inferenceStartedAt = Date.now();
      const cutout = await this.runInference(modelId, decoded.image);
      const encoded = await encodeResult(cutout, output);
      const durationMs = Date.now() - startedAt;

      notify(
        `Готово: ${encoded.width}×${encoded.height}, ${(durationMs / 1000).toFixed(1)} с ` +
          `(инференс ${((Date.now() - inferenceStartedAt) / 1000).toFixed(1)} с).`,
      );

      return {
        image: encoded.image,
        output,
        width: encoded.width,
        height: encoded.height,
        model: modelId,
        modelName: descriptor.name,
        durationMs,
        loadDurationMs,
      };
    });
  }

  /**
   * Последовательная очередь: одновременно выполняется только один тяжёлый запрос.
   */
  private enqueue<T>(task: () => Promise<T>): Promise<T> {
    const run = this.queue.then(task, task);
    this.queue = run.then(
      () => undefined,
      () => undefined,
    );
    return run;
  }

  private isLoaded(modelId: ModelId): boolean {
    if (modelId === "modnet") return this.modnet !== null;
    return this.rmbgModel !== null && this.rmbgProcessor !== null;
  }

  private async ensureModel(
    modelId: ModelId,
    notify: (message: string) => void,
  ): Promise<void> {
    if (this.isLoaded(modelId)) return;

    let pending = this.loading.get(modelId);
    if (!pending) {
      pending = this.loadModel(modelId, notify).finally(() => {
        this.loading.delete(modelId);
      });
      this.loading.set(modelId, pending);
    } else {
      notify("Модель уже загружается, ожидаю завершения…");
    }

    try {
      await pending;
    } catch (error) {
      if (error instanceof ApiError) throw error;
      const descriptor = MODELS[modelId];
      throw new ApiError(
        502,
        "MODEL_LOAD_FAILED",
        `Не удалось загрузить ИИ-модель ${descriptor.name} (${descriptor.repoId}): ${errorMessage(error)}. ` +
          "Проверьте подключение к интернету и свободное место на диске. " +
          "Модель скачивается один раз и кэшируется в ai-service/.cache/huggingface.",
      );
    }
  }

  private async loadModel(
    modelId: ModelId,
    notify: (message: string) => void,
  ): Promise<void> {
    const descriptor = MODELS[modelId];
    await mkdir(this.cacheDir, { recursive: true });

    if (modelId === "modnet") {
      if (!this.modnet) {
        notify(`Загружаю модель ${descriptor.name} (${descriptor.repoId}, ${descriptor.sizeHint})…`);
        const segmenter = await pipeline("background-removal", descriptor.repoId, {
          progress_callback: createProgressLogger(descriptor, notify),
        });
        this.modnet = segmenter;
      }
    } else {
      if (!this.rmbgModel || !this.rmbgProcessor) {
        notify(`Загружаю модель ${descriptor.name} (${descriptor.repoId}, ${descriptor.sizeHint})…`);
        const progressLogger = createProgressLogger(descriptor, notify);

        const model = await AutoModel.from_pretrained(descriptor.repoId, {
          // У репозитория RMBG-1.4 нестандартный config, поэтому используем
          // универсальный PreTrainedModel (как в официальном примере Transformers.js).
          config: { model_type: "custom" } as unknown as PretrainedConfig,
          progress_callback: progressLogger,
        });

        const processor = await AutoProcessor.from_pretrained(descriptor.repoId, {
          progress_callback: progressLogger,
          config: {
            do_normalize: true,
            do_pad: false,
            do_rescale: true,
            do_resize: true,
            image_mean: [0.5, 0.5, 0.5],
            feature_extractor_type: "ImageFeatureExtractor",
            image_std: [1, 1, 1],
            resample: 2,
            rescale_factor: 0.00392156862745098,
            size: { width: 1024, height: 1024 },
          },
        });

        this.rmbgModel = model;
        this.rmbgProcessor = processor;
      }
    }

    this.loadedModelId = modelId;
    notify(`Модель ${descriptor.name} загружена и готова к работе.`);
  }

  private async runInference(modelId: ModelId, image: RawImage): Promise<RawImage> {
    if (modelId === "modnet") {
      if (!this.modnet) {
        throw new ApiError(500, "MODEL_NOT_LOADED", "Модель MODNet не загружена.");
      }
      const results = await this.modnet(image);
      const result = results[0];
      if (!result) {
        throw new Error("MODNet не вернула результат инференса.");
      }
      return ensureRgba(result);
    }

    if (!this.rmbgModel || !this.rmbgProcessor) {
      throw new ApiError(500, "MODEL_NOT_LOADED", "Модель RMBG-1.4 не загружена.");
    }

    const processed = (await this.rmbgProcessor(image)) as { pixel_values: Tensor };
    const modelOutput = (await this.rmbgModel({ input: processed.pixel_values })) as {
      output: Tensor;
    };

    if (!modelOutput?.output) {
      throw new Error("RMBG-1.4 не вернула маску.");
    }

    // output имеет форму [batch, 1, H, W]. Берём первый элемент батча и
    // приводим маску к 8-битному изображению, затем масштабируем под вход.
    const logits = modelOutput.output as unknown as Tensor[];
    const first = logits[0];
    if (!first) {
      throw new Error("RMBG-1.4 вернула пустой тензор.");
    }

    const maskTensor = first.mul(255).to("uint8");
    let mask = RawImage.fromTensor(maskTensor);
    if (mask.width !== image.width || mask.height !== image.height) {
      mask = await mask.resize(image.width, image.height, { resample: 2 });
    }

    const cutout = ensureRgba(image.clone());
    cutout.putAlpha(mask);
    return cutout;
  }
}

function ensureRgba(image: RawImage): RawImage {
  return image.channels === 4 ? image : image.rgba();
}

/**
 * Декодирует байты изображения в RGBA RawImage без изменения размеров.
 * EXIF-ориентация намеренно не применяется: приложение Lumina присылает
 * уже нормализованный PNG, а координаты маски должны совпадать с пикселями.
 */
async function decodeImage(input: Buffer): Promise<DecodedImage> {
  if (input.length === 0) {
    throw new ApiError(400, "EMPTY_IMAGE", "Пустые данные изображения.");
  }

  let decoded: sharp.Sharp;
  try {
    decoded = sharp(input, {
      limitInputPixels: config.maxImagePixels,
      sequentialRead: true,
    });
  } catch (error) {
    throw new ApiError(
      400,
      "INVALID_IMAGE",
      `Не удалось открыть изображение: ${errorMessage(error)}`,
    );
  }

  let result: { data: Buffer; info: sharp.OutputInfo };
  try {
    result = await decoded.ensureAlpha().raw().toBuffer({ resolveWithObject: true });
  } catch (error) {
    const message = errorMessage(error);
    if (/pixel limit/i.test(message)) {
      throw new ApiError(
        413,
        "IMAGE_TOO_LARGE",
        `Изображение слишком большое: максимум ${config.maxImagePixels.toLocaleString("ru-RU")} пикселей.`,
      );
    }
    throw new ApiError(400, "INVALID_IMAGE", `Не удалось декодировать изображение: ${message}`);
  }

  const { data, info } = result;
  if (info.width <= 0 || info.height <= 0 || info.channels !== 4) {
    throw new ApiError(400, "INVALID_IMAGE", "Не удалось получить RGBA-пиксели изображения.");
  }
  if (info.width > config.maxInputEdge || info.height > config.maxInputEdge) {
    throw new ApiError(
      413,
      "IMAGE_TOO_LARGE",
      `Слишком большое изображение для ИИ: максимум ${config.maxInputEdge} px по длинной стороне.`,
    );
  }

  const pixels = new Uint8ClampedArray(data);
  return {
    image: new RawImage(pixels, info.width, info.height, 4),
    width: info.width,
    height: info.height,
  };
}

async function encodeResult(
  cutout: RawImage,
  output: OutputMode,
): Promise<{ image: Buffer; width: number; height: number }> {
  const rgba = ensureRgba(cutout);
  const { width, height, data } = rgba;

  if (output === "mask") {
    // Достаём альфа-канал и сохраняем его как одноканальный PNG.
    const alpha = Buffer.allocUnsafe(width * height);
    for (let i = 0, pixel = 3; i < alpha.length; i += 1, pixel += 4) {
      alpha[i] = data[pixel] ?? 0;
    }
    const image = await sharp(alpha, {
      raw: { width, height, channels: 1 },
    })
      .png({ compressionLevel: 6 })
      .toBuffer();
    return { image, width, height };
  }

  const image = await rgba.toSharp().png({ compressionLevel: 6 }).toBuffer();
  return { image, width, height };
}

function createProgressLogger(
  descriptor: ModelDescriptor,
  notify: (message: string) => void,
): (info: RawProgressInfo) => void {
  let lastBucket = -1;
  let lastFile = "";
  let lastStatus = "";

  return (info: RawProgressInfo): void => {
    const file = info.file ?? "model";
    if (info.status === "progress" && typeof info.progress === "number") {
      const bucket = Math.min(100, Math.max(0, Math.floor(info.progress / 10) * 10));
      if (bucket !== lastBucket || file !== lastFile) {
        lastBucket = bucket;
        lastFile = file;
        notify(`${descriptor.name}: загрузка ${file} — ${bucket}%`);
      }
      return;
    }

    if (info.status === "done" && file) {
      const key = `done:${file}`;
      if (key !== lastStatus) {
        lastStatus = key;
        notify(`${descriptor.name}: файл ${file} загружен`);
      }
    }
  };
}
