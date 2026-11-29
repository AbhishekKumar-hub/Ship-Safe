/** Turns an RTK Query error into one line for the user. The API sends { code, message }. */
export function errorText(error: unknown, fallback: string): string {
  if (typeof error === "object" && error !== null && "data" in error) {
    const data = error.data as { message?: string } | undefined;
    if (data?.message) return data.message;
  }
  return fallback;
}
