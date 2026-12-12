// Three thinner stroke widths, shown before Excalidraw's own Thin (1), Bold (2) and Extra bold (4).
// Excalidraw has no API for extra options; vite.config.js splices this list into its stroke width
// picker at build time, so these buttons behave exactly like the built-in ones.

const icon = (lineWidth) => (
  <svg aria-hidden="true" focusable="false" role="img" viewBox="0 0 20 20" width="20" height="20" fill="none">
    <path d="M4.167 10h11.666" stroke="currentColor" strokeWidth={lineWidth} strokeLinecap="round" />
  </svg>
);

globalThis.__penToTextStrokeWidths = [
  { value: 0.25, text: "Hairline", icon: icon(0.6), testId: "strokeWidth-hairline" },
  { value: 0.5, text: "Extra thin", icon: icon(0.85), testId: "strokeWidth-extraThin" },
  { value: 0.75, text: "Very thin", icon: icon(1.05), testId: "strokeWidth-veryThin" },
];
