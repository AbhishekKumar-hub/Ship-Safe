import { Navigate, useParams } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { errorText } from "./errors";
import { NameForm } from "./NameForm";
import { useCreateOrgMutation, useCreateProjectMutation, useListOrgsQuery, useListProjectsQuery } from "./flagsApi";
import { slug } from "@/lib/slug";

function Step({ title, description, children }: { title: string; description: string; children: React.ReactNode }) {
  return (
    <Card className="mx-auto mt-16 w-full max-w-sm">
      <CardHeader>
        <CardTitle className="text-xl">{title}</CardTitle>
        <CardDescription>{description}</CardDescription>
      </CardHeader>
      <CardContent>{children}</CardContent>
    </Card>
  );
}

/** "/" and "/orgs/:orgId" send you to the first project's flags. A new account is walked through: organization, then project. */
export default function HomeRedirect() {
  const wanted = Number(useParams().orgId); // set when the user picked an organization
  const orgs = useListOrgsQuery();
  const org = orgs.data?.find((o) => o.id === wanted) ?? orgs.data?.[0];
  const projects = useListProjectsQuery(org?.id ?? 0, { skip: !org });
  const [createOrg, createOrgState] = useCreateOrgMutation();
  const [createProject, createProjectState] = useCreateProjectMutation();

  if (orgs.isError || projects.isError) {
    return (
      <Step title="Could not load your workspace" description="Check your connection and try again.">
        <Button onClick={() => { orgs.refetch(); if (org) projects.refetch(); }}>Retry</Button>
      </Step>
    );
  }
  if (orgs.isLoading || (org && projects.isLoading)) return <Skeleton className="mx-auto mt-16 h-40 w-full max-w-sm" />;

  if (!org) {
    return (
      <Step title="Create your organization" description="An organization holds your projects and your team.">
        <NameForm label="Organization name" button="Create organization" busy={createOrgState.isLoading}
          error={createOrgState.isError ? errorText(createOrgState.error, "Could not create the organization.") : null}
          onSubmit={(name) => createOrg({ name })} />
      </Step>
    );
  }
  const project = projects.data?.[0];
  if (!project) {
    return (
      <Step title="Create your first project" description="A project has three environments: development, staging and production.">
        <NameForm label="Project name" button="Create project" busy={createProjectState.isLoading}
          error={createProjectState.isError ? errorText(createProjectState.error, "Could not create the project.") : null}
          onSubmit={(name) => createProject({ orgId: org.id, name, key: slug(name) })} />
      </Step>
    );
  }
  return <Navigate to={`/orgs/${org.id}/projects/${project.id}/flags`} replace />;
}
