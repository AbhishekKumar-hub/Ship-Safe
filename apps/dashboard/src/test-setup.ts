import "@testing-library/jest-dom/vitest";

// jsdom does not implement this, and the OTP input calls it.
document.elementFromPoint = () => null;

// Radix (slider, select) measures elements with these. jsdom has no layout, so a stub is enough.
globalThis.ResizeObserver = class {
  observe() {}
  unobserve() {}
  disconnect() {}
};
Element.prototype.scrollIntoView = () => {};
Element.prototype.hasPointerCapture = () => false;
