import { api } from "@/app/api";
import { signedOut, tokenSet } from "./authSlice";

type AccessTokenResponse = { accessToken: string; expiresInSeconds: number };

export const authApi = api.injectEndpoints({
  endpoints: (build) => ({
    requestOtp: build.mutation<void, { email: string }>({
      query: (body) => ({ url: "/v1/auth/otp/request", method: "POST", body }),
    }),
    verifyOtp: build.mutation<AccessTokenResponse, { email: string; code: string }>({
      query: (body) => ({ url: "/v1/auth/otp/verify", method: "POST", body }),
      async onQueryStarted(_arg, { dispatch, queryFulfilled }) {
        try {
          const { data } = await queryFulfilled;
          dispatch(tokenSet(data.accessToken));
        } catch {
          // a wrong code: the page shows the error from the mutation state
        }
      },
    }),
    logout: build.mutation<void, void>({
      query: () => ({ url: "/v1/auth/refresh", method: "DELETE" }),
      async onQueryStarted(_arg, { dispatch, queryFulfilled }) {
        await queryFulfilled.catch(() => undefined); // sign out locally even if the server call fails
        dispatch(signedOut());
        dispatch(api.util.resetApiState());
      },
    }),
    me: build.query<{ id: number; email: string }, void>({
      query: () => "/v1/me",
    }),
  }),
});

export const { useRequestOtpMutation, useVerifyOtpMutation, useLogoutMutation, useMeQuery } = authApi;
