import { useCallback, useRef, useState } from "react";
import {
  CaptureUpdateAction,
  Excalidraw,
  FONT_FAMILY,
  MainMenu,
  convertToExcalidrawElements,
  newElementWith,
  serializeAsJSON,
} from "@excalidraw/excalidraw";
import "@excalidraw/excalidraw/index.css";
import "./app.css";
import "./strokeWidths.jsx";

const STORAGE_KEY = "pentotext.scene";
const STROKE_WIDTH_KEY = "pentotext.strokeWidth";

/** Native side (Kotlin). Missing when the page is opened in an ordinary browser. */
const bridge = window.PenBridge;

// Kotlin answers asynchronously by calling window.__penReply(id, json).
const pending = new Map();
let nextRequest = 1;
window.__penReply = (id, json) => {
  const resolve = pending.get(id);
  pending.delete(id);
  resolve?.(JSON.parse(json));
};
function ask(method, payload) {
  return new Promise((resolve) => {
    const id = nextRequest++;
    pending.set(id, resolve);
    bridge[method](id, JSON.stringify(payload));
  });
}

function loadSaved() {
  let scene = null;
  try {
    const data = JSON.parse(localStorage.getItem(STORAGE_KEY));
    if (data) scene = { elements: data.elements ?? [], appState: data.appState ?? {}, files: data.files ?? {} };
  } catch {
    // Unreadable save: start with an empty canvas.
  }
  // Excalidraw's saved scene doesn't include tool settings, so the chosen stroke width is kept apart.
  const strokeWidth = Number(localStorage.getItem(STROKE_WIDTH_KEY));
  if (strokeWidth > 0) {
    scene ??= { elements: [], appState: {}, files: {} };
    scene.appState = { ...scene.appState, currentItemStrokeWidth: strokeWidth };
  }
  return scene;
}

const isInk = (el) => el.type === "freedraw" && !el.isDeleted;

export default function App() {
  const [api, setApi] = useState(null);
  const initialData = useRef(loadSaved());
  // Pen strokes that were already on the canvas when it opened count as drawings, not writing,
  // so "Convert to text" never turns an old sketch into text.
  const oldInk = useRef(new Set((initialData.current?.elements ?? []).filter(isInk).map((e) => e.id)));
  const knownInk = useRef(new Set(oldInk.current));
  const [busy, setBusy] = useState(false);
  const [selectedInk, setSelectedInk] = useState(0);
  const [alternatives, setAlternatives] = useState(null);
  const [keepLineBreaks, setKeepLineBreaks] = useState(() => bridge?.keepLineBreaks() ?? true);
  const saveTimer = useRef(0);
  const apiRef = useRef(null);
  const prepared = useRef(false);

  const onApi = useCallback((a) => {
    apiRef.current = a;
    setApi(a);
  }, []);

  const onChange = useCallback((elements, appState, files) => {
    // Excalidraw has no "ready" callback: start in pen mode with the pencil once loading ends.
    if (!prepared.current && !appState.isLoading && apiRef.current) {
      prepared.current = true;
      setTimeout(() => {
        apiRef.current.updateScene({
          appState: { penMode: true, penDetected: true },
          captureUpdate: CaptureUpdateAction.NEVER,
        });
        apiRef.current.setActiveTool({ type: "freedraw" });
      }, 0);
    }

    // Strokes drawn here with the pencil are writing: Excalidraw reports them as the element being
    // drawn. Strokes that arrive any other way (opening a file, pasting) are drawings, like the
    // ones present at start.
    const drawing = appState.newElement;
    if (drawing?.type === "freedraw") knownInk.current.add(drawing.id);
    for (const el of elements) {
      if (isInk(el) && !knownInk.current.has(el.id)) {
        knownInk.current.add(el.id);
        oldInk.current.add(el.id);
      }
    }

    const selected = appState.selectedElementIds;
    let count = 0;
    for (const el of elements) if (selected[el.id] && isInk(el)) count++;
    setSelectedInk(count);

    clearTimeout(saveTimer.current);
    saveTimer.current = setTimeout(() => {
      try {
        localStorage.setItem(STROKE_WIDTH_KEY, String(appState.currentItemStrokeWidth));
        localStorage.setItem(STORAGE_KEY, serializeAsJSON(elements, appState, files, "local"));
      } catch {
        // Storage full: the drawing stays on screen; "Save to tablet" still works.
      }
    }, 400);
  }, []);

  const toast = (message, duration = 3500) => api.setToast({ message, duration, closable: true });

  const convert = useCallback(async () => {
    if (!api || busy) return;
    if (!bridge) return toast("Open this inside the Pen to Text app.");

    const appState = api.getAppState();
    const all = api.getSceneElements();
    const selected = all.filter((e) => isInk(e) && appState.selectedElementIds[e.id]);
    const strokes = selected.length ? selected : all.filter((e) => isInk(e) && !oldInk.current.has(e.id));
    if (!strokes.length) return toast("Write with the pen first, or select the writing you want to convert.");

    setBusy(true);
    setAlternatives(null);
    try {
      const reply = await ask("recognize", {
        keepLineBreaks,
        strokes: strokes.map((e) => ({
          id: e.id,
          points: e.points.flatMap(([px, py]) => [e.x + px, e.y + py]),
        })),
      });
      if (reply.error) return toast(reply.error);

      const byId = new Map(strokes.map((e) => [e.id, e]));
      const converted = new Set();
      const skeletons = reply.blocks.map((b) => {
        b.ids.forEach((id) => converted.add(id));
        const first = byId.get(b.ids[0]);
        return {
          type: "text",
          x: b.x,
          y: b.y,
          text: b.text,
          fontSize: b.fontSize,
          fontFamily: FONT_FAMILY.Excalifont,
          strokeColor: first?.strokeColor ?? "#1e1e1e",
          opacity: first?.opacity ?? 100,
        };
      });
      const created = convertToExcalidrawElements(skeletons);
      api.updateScene({
        elements: [
          ...api
            .getSceneElementsIncludingDeleted()
            .map((e) => (converted.has(e.id) ? newElementWith(e, { isDeleted: true }) : e)),
          ...created,
        ],
        captureUpdate: CaptureUpdateAction.IMMEDIATELY,
      });

      if (reply.blocks.length === 1 && reply.blocks[0].alternatives.length) {
        setAlternatives({ id: created[0].id, skeleton: skeletons[0], options: reply.blocks[0].alternatives });
      }
      if (converted.size < strokes.length) toast("Some strokes couldn't be read and were left as drawing.");
    } finally {
      setBusy(false);
    }
  }, [api, busy, keepLineBreaks]);

  const pickAlternative = (text) => {
    const { id, skeleton } = alternatives;
    const [replacement] = convertToExcalidrawElements([{ ...skeleton, text }]);
    api.updateScene({
      elements: [
        ...api.getSceneElementsIncludingDeleted().map((e) => (e.id === id ? newElementWith(e, { isDeleted: true }) : e)),
        replacement,
      ],
      captureUpdate: CaptureUpdateAction.IMMEDIATELY,
    });
    setAlternatives(null);
  };

  const saveToTablet = async () => {
    if (!bridge) return;
    const json = serializeAsJSON(api.getSceneElements(), api.getAppState(), api.getFiles(), "local");
    const reply = await ask("saveFile", { json });
    if (reply.saved) toast("Saved.");
  };

  const toggleLineBreaks = () => {
    const next = !keepLineBreaks;
    setKeepLineBreaks(next);
    bridge?.setKeepLineBreaks(next);
  };

  return (
    <>
      <Excalidraw
        excalidrawAPI={onApi}
        initialData={initialData.current}
        onChange={onChange}
        onPointerDown={() => setAlternatives(null)}
        UIOptions={{
          canvasActions: { export: false, saveAsImage: false, saveToActiveFile: false },
          tools: { image: false },
        }}
        renderTopRightUI={() => (
          <button className="pt-convert" onClick={convert} disabled={busy}>
            {busy ? "Reading…" : selectedInk ? "Convert selection" : "Convert to text"}
          </button>
        )}
      >
        <MainMenu>
          <MainMenu.DefaultItems.LoadScene />
          <MainMenu.Item onSelect={saveToTablet}>Save to tablet…</MainMenu.Item>
          <MainMenu.Item onSelect={toggleLineBreaks}>
            {keepLineBreaks ? "☑" : "☐"} Keep line breaks
          </MainMenu.Item>
          <MainMenu.Separator />
          <MainMenu.DefaultItems.ClearCanvas />
          <MainMenu.DefaultItems.ToggleTheme />
          <MainMenu.DefaultItems.ChangeCanvasBackground />
          <MainMenu.DefaultItems.Help />
        </MainMenu>
      </Excalidraw>

      {alternatives && (
        <div className="pt-alts">
          Did you mean:
          {alternatives.options.map((option) => (
            <button key={option} onClick={() => pickAlternative(option)}>
              {option}
            </button>
          ))}
          <button className="pt-close" onClick={() => setAlternatives(null)} aria-label="Close">
            ✕
          </button>
        </div>
      )}
    </>
  );
}
