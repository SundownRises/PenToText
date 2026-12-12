import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Excalidraw's stroke width picker is a fixed list of three options (Thin, Bold, Extra bold).
// This inserts the thinner widths from src/strokeWidths.jsx in front of them. If Excalidraw's code
// changes so the list can't be found, the build fails instead of silently dropping the options.
function thinnerStrokeWidths() {
  const thinOption =
    /\{\s*value:\s*[\w$]+\.thin,\s*text:\s*[\w$]+\("labels\.thin"\),\s*icon:\s*[\w$]+,\s*testId:\s*"strokeWidth-thin"\s*\}/;
  let patched = false;
  return {
    name: "pentotext-thinner-stroke-widths",
    transform(code, id) {
      if (!id.includes("@excalidraw") || !code.includes('"strokeWidth-thin"')) return null;
      if (!thinOption.test(code)) this.error("Couldn't find Excalidraw's stroke width options to extend.");
      patched = true;
      return { code: code.replace(thinOption, (thin) => `...globalThis.__penToTextStrokeWidths,${thin}`), map: null };
    },
    buildEnd(error) {
      if (!error && !patched) this.error("Excalidraw's stroke width picker wasn't found, so the thinner widths weren't added.");
    },
  };
}

// Builds straight into the Android app's assets, served offline by WebViewAssetLoader.
export default defineConfig({
  plugins: [react(), thinnerStrokeWidths()],
  base: "./",
  define: {
    "process.env.IS_PREACT": JSON.stringify("false"),
  },
  build: {
    outDir: "../app/src/main/assets/excalidraw",
    emptyOutDir: true,
    chunkSizeWarningLimit: 8000,
  },
});
