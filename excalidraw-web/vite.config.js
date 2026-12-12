import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Builds straight into the Android app's assets, served offline by WebViewAssetLoader.
export default defineConfig({
  plugins: [react()],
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
