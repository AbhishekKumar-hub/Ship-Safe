/** "New Checkout!" -> "new-checkout". Matches the key rules of the API. */
export function slug(text: string): string {
  return text.toLowerCase().trim().replace(/[^a-z0-9]+/g, "-").replace(/^-+|-+$/g, "").slice(0, 40);
}
