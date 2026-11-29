import type { ThunkDispatch, UnknownAction } from "@reduxjs/toolkit";
import { api } from "@/app/api";

export type Role = "OWNER" | "ADMIN" | "DEVELOPER" | "VIEWER";
export type Org = { id: number; name: string; role: Role };
export type Environment = { id: number; name: string };
export type Project = { id: number; name: string; key: string; environments: Environment[] };
export type Flag = { id: number; projectId: number; key: string; name: string; description?: string; variants: string[] };
export type NewFlag = { key: string; name: string; description?: string; variants?: string[] };

export type Operator = "EQ" | "NEQ" | "IN" | "NOT_IN" | "CONTAINS" | "GT" | "LT";
export type Condition = { type: "attribute" | "all" | "any"; name?: string; op?: Operator; value?: unknown; children?: Condition[] };
export type Rule = { when: Condition; serve: { variant?: string; split?: { variant: string; percent: number }[] } };
/** One environment's settings for a flag. `version` goes back in the If-Match header when saving. */
export type FlagConfig = {
  id: number; environmentId: number; enabled: boolean; defaultVariant: string; offVariant: string;
  allowList?: Record<string, string>; rules?: Rule[]; version: number; updatedAt: string;
};
export type UpdateConfigBody = Pick<FlagConfig, "enabled" | "defaultVariant" | "offVariant"> & {
  allowList: Record<string, string>; rules: Rule[];
};

// After a save or a kill the server sends back the new config. Put it into the cached list, so no extra request is needed.
async function replaceConfigInCache(
  arg: { orgId: number; flagId: number },
  { dispatch, queryFulfilled }: { dispatch: ThunkDispatch<any, unknown, UnknownAction>; queryFulfilled: Promise<{ data: FlagConfig }> },
) {
  try {
    const { data } = await queryFulfilled;
    dispatch(
      flagsApi.util.updateQueryData("listConfigs", { orgId: arg.orgId, flagId: arg.flagId }, (list) => {
        const i = list.findIndex((c) => c.id === data.id);
        if (i >= 0) list[i] = data;
      }),
    );
  } catch {
    // the page shows the error from the mutation state
  }
}

export const flagsApi = api.injectEndpoints({
  endpoints: (build) => ({
    listOrgs: build.query<Org[], void>({
      query: () => "/v1/orgs",
      providesTags: ["Org"],
    }),
    createOrg: build.mutation<Org, { name: string }>({
      query: (body) => ({ url: "/v1/orgs", method: "POST", body }),
      invalidatesTags: ["Org"],
    }),
    listProjects: build.query<Project[], number>({
      query: (orgId) => `/v1/orgs/${orgId}/projects`,
      providesTags: ["Project"],
    }),
    createProject: build.mutation<Project, { orgId: number; name: string; key: string }>({
      query: ({ orgId, ...body }) => ({ url: `/v1/orgs/${orgId}/projects`, method: "POST", body }),
      invalidatesTags: ["Project"],
    }),
    listFlags: build.query<Flag[], { orgId: number; projectId: number }>({
      query: ({ orgId, projectId }) => `/v1/orgs/${orgId}/projects/${projectId}/flags`,
      providesTags: ["Flag"],
    }),
    createFlag: build.mutation<Flag, { orgId: number; projectId: number; flag: NewFlag }>({
      query: ({ orgId, projectId, flag }) => ({ url: `/v1/orgs/${orgId}/projects/${projectId}/flags`, method: "POST", body: flag }),
      invalidatesTags: ["Flag"],
    }),
    listConfigs: build.query<FlagConfig[], { orgId: number; flagId: number }>({
      query: ({ orgId, flagId }) => `/v1/orgs/${orgId}/flags/${flagId}/configs`,
    }),
    updateConfig: build.mutation<FlagConfig, { orgId: number; flagId: number; config: FlagConfig; body: UpdateConfigBody }>({
      query: ({ orgId, flagId, config, body }) => ({
        url: `/v1/orgs/${orgId}/flags/${flagId}/configs/${config.id}`,
        method: "PUT",
        headers: { "If-Match": String(config.version) },
        body,
      }),
      onQueryStarted: replaceConfigInCache,
    }),
    killFlag: build.mutation<FlagConfig, { orgId: number; flagId: number; configId: number }>({
      query: ({ orgId, flagId, configId }) => ({ url: `/v1/orgs/${orgId}/flags/${flagId}/configs/${configId}/kill`, method: "POST" }),
      onQueryStarted: replaceConfigInCache,
    }),
  }),
});

export const {
  useListOrgsQuery, useCreateOrgMutation, useListProjectsQuery, useCreateProjectMutation,
  useListFlagsQuery, useCreateFlagMutation, useListConfigsQuery, useUpdateConfigMutation, useKillFlagMutation,
} = flagsApi;
