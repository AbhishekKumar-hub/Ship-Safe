import { api } from "@/app/api";

export type Role = "OWNER" | "ADMIN" | "DEVELOPER" | "VIEWER";
export type Org = { id: number; name: string; role: Role };
export type Environment = { id: number; name: string };
export type Project = { id: number; name: string; key: string; environments: Environment[] };
export type Flag = { id: number; projectId: number; key: string; name: string; description?: string; variants: string[] };
export type NewFlag = { key: string; name: string; description?: string; variants?: string[] };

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
  }),
});

export const {
  useListOrgsQuery, useCreateOrgMutation, useListProjectsQuery, useCreateProjectMutation,
  useListFlagsQuery, useCreateFlagMutation,
} = flagsApi;
