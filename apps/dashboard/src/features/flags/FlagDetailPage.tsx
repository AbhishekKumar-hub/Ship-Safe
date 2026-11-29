import { ArrowLeft } from "lucide-react";
import { Link, useParams } from "react-router-dom";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { EnvEditor } from "./EnvEditor";
import { useListConfigsQuery, useListFlagsQuery, useListOrgsQuery, useListProjectsQuery } from "./flagsApi";

export default function FlagDetailPage() {
  const { orgId: o, projectId: p, flagId: f } = useParams();
  const orgId = Number(o), projectId = Number(p), flagId = Number(f);

  const orgs = useListOrgsQuery();
  const projects = useListProjectsQuery(orgId);
  const flags = useListFlagsQuery({ orgId, projectId });
  const configs = useListConfigsQuery({ orgId, flagId });

  const flag = flags.data?.find((x) => x.id === flagId);
  const environments = projects.data?.find((x) => x.id === projectId)?.environments ?? [];
  const canEdit = orgs.data?.find((x) => x.id === orgId)?.role !== "VIEWER";
  const back = (
    <Link to={`/orgs/${orgId}/projects/${projectId}/flags`} className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:underline">
      <ArrowLeft className="size-4" /> All flags
    </Link>
  );

  if (flags.isError || configs.isError || projects.isError) {
    return (
      <div className="mx-auto grid max-w-3xl gap-4">
        {back}
        <div className="grid justify-items-start gap-3 rounded-lg border p-6">
          <p className="text-sm">Could not load the flag.</p>
          <Button variant="outline" onClick={() => { flags.refetch(); configs.refetch(); projects.refetch(); }}>Retry</Button>
        </div>
      </div>
    );
  }
  if (flags.isLoading || configs.isLoading || projects.isLoading || !orgs.data) {
    return <div className="mx-auto grid max-w-3xl gap-3" aria-label="Loading flag"><Skeleton className="h-8 w-64" /><Skeleton className="h-64 w-full" /></div>;
  }
  if (!flag) {
    return <div className="mx-auto grid max-w-3xl gap-4">{back}<p className="rounded-lg border p-6 text-sm text-muted-foreground">This flag does not exist.</p></div>;
  }

  return (
    <div className="mx-auto grid max-w-3xl gap-6">
      {back}
      <div className="grid gap-2">
        <h1 className="text-xl font-semibold">{flag.name}</h1>
        <div className="flex flex-wrap items-center gap-2">
          <code className="text-sm text-muted-foreground">{flag.key}</code>
          {flag.variants.map((v) => <Badge key={v} variant="secondary">{v}</Badge>)}
        </div>
        {flag.description && <p className="text-sm text-muted-foreground">{flag.description}</p>}
      </div>
      <Tabs defaultValue={String(environments[0]?.id)}>
        <TabsList>
          {environments.map((e) => <TabsTrigger key={e.id} value={String(e.id)}>{e.name}</TabsTrigger>)}
        </TabsList>
        {environments.map((e) => {
          const config = configs.data?.find((c) => c.environmentId === e.id);
          return (
            <TabsContent key={e.id} value={String(e.id)}>
              {config ? (
                <EnvEditor key={config.version} orgId={orgId} flag={flag} config={config} canEdit={canEdit} onReload={() => configs.refetch()} />
              ) : (
                <p className="rounded-lg border p-6 text-sm text-muted-foreground">No settings for this environment.</p>
              )}
            </TabsContent>
          );
        })}
      </Tabs>
    </div>
  );
}
