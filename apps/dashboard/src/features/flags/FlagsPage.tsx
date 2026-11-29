import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { useDebounced } from "@/lib/useDebounced";
import { CreateFlagDialog } from "./CreateFlagDialog";
import { useListFlagsQuery, useListOrgsQuery, useListProjectsQuery } from "./flagsApi";

export default function FlagsPage() {
  const params = useParams();
  const orgId = Number(params.orgId);
  const projectId = Number(params.projectId);
  const navigate = useNavigate();

  const orgs = useListOrgsQuery();
  const projects = useListProjectsQuery(orgId);
  const flags = useListFlagsQuery({ orgId, projectId });
  const role = orgs.data?.find((o) => o.id === orgId)?.role;

  const [search, setSearch] = useState("");
  const query = useDebounced(search, 300).trim().toLowerCase();
  const shown = (flags.data ?? []).filter((f) => f.key.includes(query) || f.name.toLowerCase().includes(query));

  return (
    <div className="mx-auto grid max-w-5xl gap-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          {(orgs.data?.length ?? 0) > 1 ? (
            <Select value={String(orgId)} onValueChange={(id) => navigate(`/orgs/${id}`)}>
              <SelectTrigger className="w-44" aria-label="Organization"><SelectValue /></SelectTrigger>
              <SelectContent>
                {orgs.data?.map((o) => <SelectItem key={o.id} value={String(o.id)}>{o.name}</SelectItem>)}
              </SelectContent>
            </Select>
          ) : (
            <span className="text-sm text-muted-foreground">{orgs.data?.find((o) => o.id === orgId)?.name}</span>
          )}
          <span className="text-muted-foreground">/</span>
          <Select value={String(projectId)} onValueChange={(id) => navigate(`/orgs/${orgId}/projects/${id}/flags`)}>
            <SelectTrigger className="w-44" aria-label="Project"><SelectValue /></SelectTrigger>
            <SelectContent>
              {projects.data?.map((p) => <SelectItem key={p.id} value={String(p.id)}>{p.name}</SelectItem>)}
            </SelectContent>
          </Select>
        </div>
        {role && role !== "VIEWER" && <CreateFlagDialog orgId={orgId} projectId={projectId} />}
      </div>

      <div className="flex items-center justify-between gap-3">
        <h1 className="text-lg font-semibold">Flags</h1>
        <Input className="max-w-xs" placeholder="Search flags" aria-label="Search flags" value={search} onChange={(e) => setSearch(e.target.value)} />
      </div>

      {flags.isLoading ? (
        <div className="grid gap-2" aria-label="Loading flags">
          {[0, 1, 2].map((i) => <Skeleton key={i} className="h-10 w-full" />)}
        </div>
      ) : flags.isError ? (
        <div className="grid justify-items-start gap-3 rounded-lg border p-6">
          <p className="text-sm">Could not load the flags.</p>
          <Button variant="outline" onClick={() => flags.refetch()}>Retry</Button>
        </div>
      ) : shown.length === 0 ? (
        <p className="rounded-lg border p-6 text-sm text-muted-foreground">
          {flags.data?.length === 0
            ? "No flags yet. Create the first one with New flag."
            : `No flag matches "${search.trim()}".`}
        </p>
      ) : (
        <div className="rounded-lg border">
          <Table>
            <TableHeader>
              <TableRow><TableHead>Name</TableHead><TableHead>Key</TableHead><TableHead>Variants</TableHead></TableRow>
            </TableHeader>
            <TableBody>
              {shown.map((f) => (
                <TableRow key={f.id}>
                  <TableCell className="font-medium">
                    <Link className="hover:underline focus-visible:underline" to={`/orgs/${orgId}/projects/${projectId}/flags/${f.id}`}>{f.name}</Link>
                  </TableCell>
                  <TableCell className="font-mono text-sm text-muted-foreground">{f.key}</TableCell>
                  <TableCell className="flex gap-1">{f.variants.map((v) => <Badge key={v} variant="secondary">{v}</Badge>)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </div>
      )}
    </div>
  );
}
