<div align="center">

# ✍️ Pen to Text

**Handwriting → editable text, right on the Excalidraw canvas. On any Android tablet. Fully offline.**

Write with your stylus, tap **Convert to text**, and your scribbles turn into clean, editable
Excalidraw text in the hand-drawn Excalifont, in the same spot and at the same size you wrote them.

[![Android 11+](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)](#-requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white)](#-how-it-works)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&logoColor=white)](#-how-it-works)
[![Excalidraw built in](https://img.shields.io/badge/Excalidraw-built%20in-6965DB)](#-excalidraw-is-built-in)
[![Works offline](https://img.shields.io/badge/works-100%25%20offline-success)](#-privacy)
[![MIT licence](https://img.shields.io/badge/licence-MIT-blue)](LICENSE)

[**⬇️ Download the APK**](https://github.com/SundownRises/PenToText/releases/latest) · [Quick start](#-quick-start) · [How it works](#-how-it-works) · [Build from source](#-build-from-source)

</div>

---

```mermaid
flowchart LR
    A["✍️ Write on the canvas<br/>with your stylus"] --> B["🧠 On-device recognition<br/>(Google ML Kit)"]
    B --> C["🔤 Editable Excalifont text<br/>exactly where you wrote"]
    C --> D["↩️ Not right? Tap a suggestion<br/>or Undo"]
```

## 💡 Why?

Excalidraw is the best whiteboard there is, but on a tablet you're stuck choosing between messy handwriting and
fiddly on-screen typing. **Pen to Text gives you both:** sketch and write naturally with your pen, then turn the
writing into real text with one tap. It stays editable, searchable and tidy, and it keeps the hand-drawn look.

## ✨ Highlights

- 🎨 **Excalidraw built in.** A complete, offline copy of Excalidraw lives inside the app. Nothing else to install.
- 🪄 **In-place conversion.** Strokes are replaced by text at the same position and size. Several lines become one multi-line text element.
- 🔤 **Excalifont everywhere.** Converted text uses Excalidraw's own hand-drawn font, so it matches your sketch.
- 🤔 **"Did you mean…?"** Pick from alternative readings with one tap, or hit Undo to get your ink back.
- 🖼️ **Your drawings stay drawings.** Sketches already on the canvas, or from a file you open, are never converted unless you select them.
- 🖋️ **Fine pen widths.** Three extra-thin stroke widths for neat, notebook-like handwriting.
- 🎯 **Convert selection.** Select any strokes with the arrow tool and convert just those.
- ✈️ **100% offline and private.** Recognition runs on the device. No account, no cloud, no tracking.
- 🪟 **Floating pad for every other app.** Write into notes, documents or chat via a draggable pad that floats over any app.
- 🖐️ **Palm rejection.** Only the stylus draws, so rest your hand on the screen.
- 💾 **Autosave + `.excalidraw` files.** Your canvas is saved automatically; save or open `.excalidraw` files that also work on excalidraw.com.

## 🎨 Excalidraw is built in

**You don't need the Excalidraw app, the Excalidraw website or Chrome.** Pen to Text ships its own copy of
Excalidraw, built from the official open-source [`@excalidraw/excalidraw`](https://github.com/excalidraw/excalidraw)
editor, the same editor that powers excalidraw.com. It runs entirely inside the app and works whether or not
Excalidraw is installed on your tablet.

Why a built-in copy? Android doesn't let one app reach into another app's canvas, so in-place conversion is only
possible in an Excalidraw the app runs itself. A few things follow from that:

- **Separate storage.** The built-in canvas has its own drawings. It doesn't see (or touch) drawings you made on excalidraw.com.
- **Easy to move drawings across.** In excalidraw.com, use ☰ → *Save to…*; in Pen to Text, use ☰ → *Open*. It works the other way round with ☰ → *Save to tablet…*.
- **Offline-only features.** Live collaboration, share links, Excalidraw+ and the online library need excalidraw.com's servers, so they aren't included. Adding images is also turned off.

## 📱 Requirements

Pen to Text isn't tied to any brand. It's made for **any Android tablet** with:

| | |
|---|---|
| **Android** | 11 or newer |
| **Stylus** | Any active pen the tablet recognises as a stylus: Samsung S Pen, Lenovo Tab Pen, Xiaomi Smart Pen, OnePlus Stylo, USI pens and others |
| **Internet** | Once, to download the ~20 MB English handwriting model |
| **Chip** | 64-bit ARM (almost every modern tablet). x86_64 is included for the Android emulator |

> **No stylus?** In the built-in Excalidraw, tap the pen-mode button at the far left of the toolbar to turn
> pen mode off, then draw with your finger. The floating pad is stylus-only by design, for palm rejection.

## 🚀 Quick start

1. **Download** [`PenToText.apk`](https://github.com/SundownRises/PenToText/releases/latest) on your tablet.
2. **Install it.** Tap the downloaded file. If Android asks, allow installing apps from your browser or file manager. If Play Protect warns about an unknown app, choose *More details → Install anyway* (it warns because the app isn't from the Play Store).
3. **Open Pen to Text** and tap **Download** to fetch the handwriting model (once, on Wi-Fi).
4. **Tap Write in Excalidraw**, or open the **Pen Excalidraw** icon from your app list.
5. **Write something** with your stylus and tap **Convert to text**. 🎉

Two icons appear on your tablet: **Pen to Text** (setup and floating pad) and **Pen Excalidraw** (the canvas).

## 🖊️ Using Pen Excalidraw

It's the Excalidraw you know, plus a purple **Convert to text** button and three extra menu items.

| Action | How |
|---|---|
| **Write** | The pencil is selected on launch, in pen mode. Write anywhere, at any size. |
| **Pen thickness** | Six stroke widths: Excalidraw's three plus three finer ones (*Hairline*, *Extra thin*, *Very thin*) on the first row. Your choice is remembered. |
| **Convert** | Tap **Convert to text**. Everything written since you opened the canvas becomes text, in place. Separate patches of writing become separate text elements. |
| **Fix a word** | After converting a single line, a **Did you mean** bar appears. Tap a suggestion, or double-tap the text to edit it. |
| **Get your ink back** | Press **Undo**. |
| **Convert old writing** | Select strokes with the arrow tool; the button becomes **Convert selection**. |
| **Line breaks** | ☰ → **Keep line breaks**. Off joins several lines into one. |
| **Save / open files** | ☰ → **Save to tablet…** and ☰ → **Open** (`.excalidraw` files). |

Pen Excalidraw has its own icon and Recents card, so it works great in split screen next to a PDF, a browser or your notes.

## 🪟 Using the floating pad (for any other app)

Want text in Google Keep, Samsung Notes, Docs, Word or a chat? Use the floating pad.

1. On the setup screen, allow **Display over other apps** and **Notifications**, then tap **Open floating pad**.
2. **Write** on the ruled lines. Only the stylus draws, so rest your palm freely.
3. Tap **Convert**. The result appears below the pad. **Tap any word** to pick an alternative, retype it or delete it.
4. Tap **Copy text** and paste anywhere. It's plain text in the target app's own font. The pad clears itself.

Drag the top bar to move the pad, drag **◢** to resize it, and **Minimise** it to a small bubble. The notification
has **Show pad**, **Hide pad** and **Quit** buttons.

> **Copy for Excalidraw** copies an Excalidraw text element in Excalifont for pasting into excalidraw.com. In
> testing, plain **Copy text** pasted more reliably there: it lands where you long-press. Chrome won't show its
> "allow clipboard" prompt while any overlay is visible, so tap **Hide pad** the first time.

### Keep the pad from being closed in the background

Many tablet brands close background apps aggressively. On the setup screen, tap **Battery → Allow**, then:

- **Lenovo (ZUI):** App info → Battery → *Unrestricted*, and lock the app in Recents.
- **Samsung (One UI):** Settings → Battery → *Background usage limits* → add Pen to Text to *Never auto sleeping apps*.
- **Xiaomi / Redmi / POCO:** App info → *Autostart* on, and Battery saver → *No restrictions*.
- **Anything else:** see [dontkillmyapp.com](https://dontkillmyapp.com) for your brand.

Pen Excalidraw doesn't need any of this. It's a normal app.

## 🔒 Privacy

- Handwriting is recognised **on your device** with Google ML Kit Digital Ink Recognition.
- The internet is used **once**, to download the language model. After that you can switch on airplane mode.
- No account, no analytics, no ads, no cloud sync. Your drawings never leave the tablet unless you save a file somewhere yourself.
- Links in Excalidraw's help open in your browser, never inside the app.

## 🧠 How it works

```mermaid
flowchart TB
    subgraph WebView["Built-in Excalidraw (React, served offline from app assets)"]
        S[Freedraw strokes] -->|"JS bridge: stroke points"| K
        R -->|"text blocks: position, size, alternatives"| T[Excalifont text elements<br/>replace the strokes, undoable]
    end
    subgraph Native["Android (Kotlin)"]
        K[CanvasInk: group strokes into lines and blocks] --> M[ML Kit Digital Ink<br/>line by line, with context]
        M --> R[Size + place text to match the ink]
    end
```

- **Excalidraw** (`@excalidraw/excalidraw` 0.18) is bundled with Vite and served from the APK's assets through `WebViewAssetLoader`, fonts included, so it loads with no network.
- **The bridge:** the page sends the new strokes (absolute canvas coordinates) to Kotlin through a `@JavascriptInterface`. Kotlin replies asynchronously with text blocks.
- **Layout analysis** (`CanvasInk.kt`) groups strokes into lines using their height and horizontal gaps, merges lines into paragraphs, recognises each line with the previous text as context, and picks a font size and position so the text sits where the ink was.
- **Replacement** marks the strokes deleted and inserts the text in one scene update, so a single **Undo** brings the ink back.
- **The floating pad** is a `TYPE_APPLICATION_OVERLAY` window hosted by a foreground service, using Jetpack Compose and a low-latency `CanvasFrontBufferedRenderer` ink surface that accepts only `TOOL_TYPE_STYLUS` input.

## 🛠️ Build from source

You'll need **Android Studio** (or JDK 17 + the Android SDK) and **Node.js 22 or newer**.

```bash
git clone https://github.com/SundownRises/PenToText.git
cd PenToText

# 1. Build the built-in Excalidraw into app/src/main/assets/excalidraw
cd excalidraw-web
npm install
npm run build
cd ..

# 2. Build the APK
./gradlew assembleRelease        # Windows: .\gradlew.bat assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. The release build is signed with your local debug key, which is
fine for sideloading. If you skip step 1, the Android build stops with a message telling you to run it.

## 📂 Project structure

```
PenToText/
├── excalidraw-web/                 Built-in Excalidraw page (React + Vite)
│   └── src/App.jsx                 Convert button, suggestions bar, menu items, autosave
├── app/src/main/java/app/pentotext/
│   ├── ExcalidrawActivity.kt       WebView host, JS bridge, file open/save
│   ├── CanvasInk.kt                Stroke → line → block layout analysis and text placement
│   ├── Recognizer.kt               ML Kit Digital Ink wrapper
│   ├── PadService.kt / PadUi.kt    Floating pad window and UI
│   ├── InkSurfaceView.kt           Low-latency, stylus-only ink surface
│   ├── ClipboardExport.kt          Plain-text and Excalidraw clipboard formats
│   └── MainActivity.kt             Setup screen
└── licenses/                       Third-party licences
```

## 🗺️ Limitations and roadmap

- **English only** for now. ML Kit supports 300+ languages, so a language picker is an obvious next step.
- **Suggestions** appear for single-line conversions only.
- **Very small writing** can be hard to read. If you see *"Couldn't read that"*, zoom in or write a little larger.
- **Tested** in the Android emulator with a tablet profile and a simulated stylus. Reports from real tablets and pens are very welcome!

Ideas on the list: more languages, shape recognition (rough circle → perfect ellipse), math → LaTeX, and
converting handwriting inside shapes and arrows.

## 🤝 Contributing

Issues and pull requests are welcome. Especially useful:

- **Device reports:** your tablet, your pen, and what worked or didn't.
- **Recognition samples** where the layout analysis grouped lines or words badly.
- **New languages**, by adding a language picker for the ML Kit model.

## 🙏 Credits

- [**Excalidraw**](https://github.com/excalidraw/excalidraw): the virtual whiteboard, MIT licence ([`licenses/Excalidraw-MIT.txt`](licenses/Excalidraw-MIT.txt)).
- [**Excalifont**](https://github.com/excalidraw/excalidraw): Excalidraw's hand-drawn font, SIL Open Font License 1.1 ([`licenses/Excalifont-OFL.txt`](licenses/Excalifont-OFL.txt)).
- [**Google ML Kit Digital Ink Recognition**](https://developers.google.com/ml-kit/vision/digital-ink-recognition): on-device handwriting recognition.
- [**AndroidX Graphics**](https://developer.android.com/jetpack/androidx/releases/graphics): low-latency front-buffered rendering.

Pen to Text is an independent project and isn't affiliated with Excalidraw.

## 📄 Licence

Pen to Text is released under the [MIT licence](LICENSE). The bundled Excalidraw, Excalifont and other fonts keep
their own licences, listed above and in [`licenses/`](licenses/).

---

<div align="center">

**If Pen to Text saves you some typing, consider giving it a ⭐. It helps other tablet users find it.**

</div>
