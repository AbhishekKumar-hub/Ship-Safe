import { createApi, fetchBaseQuery, type BaseQueryFn, type FetchArgs, type FetchBaseQueryError } from "@reduxjs/toolkit/query/react";
import { signedOut, tokenSet, type AuthState } from "@/features/auth/authSlice";

export const API_URL = import.meta.env.VITE_API_URL ?? "http://localhost:8080";

type AccessTokenResponse = { accessToken: string; expiresInSeconds: number };

// The refresh token rotates: it works once. So two refreshes at the same time would break each other.
// Everyone who needs a new access token shares one request.
let refreshing: Promise<string | null> | null = null;

export function refreshAccessToken(): Promise<string | null> {
  refreshing ??= fetch(`${API_URL}/v1/auth/refresh`, { method: "POST", credentials: "include" })
    .then(async (res) => (res.ok ? ((await res.json()) as AccessTokenResponse).accessToken : null))
    .catch(() => null)
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

const rawBaseQuery = fetchBaseQuery({
  baseUrl: API_URL,
  credentials: "include", // sends the refresh cookie on the refresh and logout calls
  prepareHeaders: (headers, { getState }) => {
    const token = (getState() as { auth: AuthState }).auth.accessToken;
    if (token) headers.set("Authorization", `Bearer ${token}`);
    return headers;
  },
});

const baseQueryWithRefresh: BaseQueryFn<string | FetchArgs, unknown, FetchBaseQueryError> = async (args, api, extra) => {
  let result = await rawBaseQuery(args, api, extra);
  const url = typeof args === "string" ? args : args.url;
  // A 401 from a login call means "wrong code", not "token expired".
  if (result.error?.status === 401 && !url.startsWith("/v1/auth/")) {
    const token = await refreshAccessToken();
    if (token) {
      api.dispatch(tokenSet(token));
      result = await rawBaseQuery(args, api, extra);
    } else {
      api.dispatch(signedOut());
    }
  }
  return result;
};

export const api = createApi({
  reducerPath: "api",
  baseQuery: baseQueryWithRefresh,
  tagTypes: ["Org", "Project", "Flag"],
  endpoints: () => ({}),
});
