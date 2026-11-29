import { createSlice, type PayloadAction } from "@reduxjs/toolkit";

/** The access token lives only in memory. The refresh token is an httpOnly cookie the page cannot read. */
export type AuthState = {
  status: "unknown" | "signedIn" | "signedOut"; // "unknown" until the first refresh attempt finishes
  accessToken: string | null;
};

const authSlice = createSlice({
  name: "auth",
  initialState: { status: "unknown", accessToken: null } as AuthState,
  reducers: {
    tokenSet: (_state, action: PayloadAction<string>): AuthState => ({ status: "signedIn", accessToken: action.payload }),
    signedOut: (): AuthState => ({ status: "signedOut", accessToken: null }),
  },
});

export const { tokenSet, signedOut } = authSlice.actions;
export default authSlice.reducer;
