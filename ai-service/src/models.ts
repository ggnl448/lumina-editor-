import { config } from "./config.js";

export type ModelId = "rmbg" | "modnet";
export type OutputMode = "cutout" | "mask";

export interface ModelDescriptor {
  id: ModelId;
  name: string;
  repoId: string;
  task: string;
  description: string;
  sizeHint: string;
  recommendedFor: string[];
}

export const MODELS: Record<ModelId, ModelDescriptor> = {
  rmbg: {
    id: "rmbg",
    name: "RMBG-1.4",
    repoId: "briaai/RMBG-1.4",
    task: "universal-background-removal",
    description:
      "Универсальная модель BRIA AI для предметов, сцен, животных и людей. Лучшее качество на сложных изображениях.",
    sizeHint: "≈ 168 МБ",
    recommendedFor: ["предметы", "сцены", "животные", "люди"],
  },
  modnet: {
    id: "modnet",
    name: "MODNet",
    repoId: "Xenova/modnet",
    task: "portrait-matting",
    description:
      "Компактная и быстрая модель для портретов и селфи. Хорошо сохраняет мягкие края волос.",
    sizeHint: "≈ 25 МБ",
    recommendedFor: ["портреты", "селфи"],
  },
};

export const MODEL_IDS: readonly ModelId[] = ["rmbg", "modnet"];

export function isModelId(value: unknown): value is ModelId {
  return typeof value === "string" && (MODEL_IDS as readonly string[]).includes(value);
}

export function isOutputMode(value: unknown): value is OutputMode {
  return value === "cutout" || value === "mask";
}

export const DEFAULT_MODEL: ModelId = isModelId(config.defaultModel)
  ? config.defaultModel
  : "rmbg";

export function modelList(): ModelDescriptor[] {
  return MODEL_IDS.map((id) => MODELS[id]);
}
