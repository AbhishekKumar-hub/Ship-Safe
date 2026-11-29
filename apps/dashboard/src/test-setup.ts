import "@testing-library/jest-dom/vitest";

// jsdom does not implement this, and the OTP input calls it.
document.elementFromPoint = () => null;
