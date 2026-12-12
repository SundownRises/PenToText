// Copies Excalidraw's fonts next to the build so nothing loads from the internet.
// Xiaolai (Chinese/Japanese, 13 MB) is left out: recognition is English only.
import { cpSync } from "node:fs";

cpSync(
  "node_modules/@excalidraw/excalidraw/dist/prod/fonts",
  "../app/src/main/assets/excalidraw/fonts",
  { recursive: true, filter: (src) => !src.includes("Xiaolai") },
);
