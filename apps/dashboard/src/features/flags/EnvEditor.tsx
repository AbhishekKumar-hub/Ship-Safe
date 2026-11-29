import { Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Slider } from "@/components/ui/slider";
import { Switch } from "@/components/ui/switch";
import { OPERATORS, toDraft, toRequest, validate, type Draft, type DraftRule } from "./configDraft";
import { errorText } from "./errors";
import { useKillFlagMutation, useUpdateConfigMutation, type Flag, type FlagConfig, type Operator } from "./flagsApi";

type Props = { orgId: number; flag: Flag; config: FlagConfig; canEdit: boolean; onReload: () => void };

function VariantSelect({ label, value, options, disabled, onChange }: {
  label: string; value: string; options: string[]; disabled: boolean; onChange: (v: string) => void;
}) {
  return (
    <Select value={value} onValueChange={onChange} disabled={disabled}>
      <SelectTrigger className="w-40" aria-label={label}><SelectValue /></SelectTrigger>
      <SelectContent>{options.map((v) => <SelectItem key={v} value={v}>{v}</SelectItem>)}</SelectContent>
    </Select>
  );
}

/**
 * Edits one environment of a flag. The parent gives it key={config.version}, so a new version from
 * the server (after a save, a kill or "Reload latest") starts a fresh draft.
 */
export function EnvEditor({ orgId, flag, config, canEdit, onReload }: Props) {
  const [draft, setDraft] = useState<Draft>(() => toDraft(config, flag.variants));
  const [problem, setProblem] = useState<string | null>(null);
  const [update, updateState] = useUpdateConfigMutation();
  const [kill, killState] = useKillFlagMutation();
  const [killOpen, setKillOpen] = useState(false);

  const saved = toDraft(config, flag.variants);
  const dirty = JSON.stringify(draft) !== JSON.stringify(saved);
  const change = (patch: Partial<Draft>) => { setDraft({ ...draft, ...patch }); setProblem(null); };
  const setRule = (i: number, rule: DraftRule) => change({ rules: draft.rules.map((r, j) => (j === i ? rule : r)) });
  const stale = updateState.isError && (updateState.error as { status?: number }).status === 409;

  async function save() {
    const error = validate(draft);
    if (error) return setProblem(error);
    const result = await update({ orgId, flagId: flag.id, config, body: toRequest(draft) });
    if (!("error" in result)) toast.success("Saved");
  }

  async function confirmKill() {
    const result = await kill({ orgId, flagId: flag.id, configId: config.id });
    setKillOpen(false);
    if (!("error" in result)) toast.success("Flag turned off");
  }

  return (
    <div className="grid gap-6 rounded-lg border p-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <Switch id="enabled" checked={draft.enabled} onCheckedChange={(enabled) => change({ enabled })} disabled={!canEdit} />
          <Label htmlFor="enabled">Enabled</Label>
          {/* colour is never the only signal: the text says it too */}
          <Badge className={draft.enabled ? "bg-on text-white" : "bg-destructive text-white"}>{draft.enabled ? "On" : "Off"}</Badge>
        </div>
        {canEdit && (
          <Dialog open={killOpen} onOpenChange={setKillOpen}>
            <DialogTrigger asChild>
              <Button variant="outline" className="border-destructive text-destructive" disabled={!config.enabled}>Kill switch</Button>
            </DialogTrigger>
            <DialogContent>
              <DialogHeader>
                <DialogTitle>Turn off "{flag.name}" now?</DialogTitle>
                <DialogDescription>
                  Everyone gets the off variant ("{config.offVariant}") in this environment. It skips the version check, so it works even if the page is out of date.
                </DialogDescription>
              </DialogHeader>
              {killState.isError && <p role="alert" className="text-sm text-destructive">{errorText(killState.error, "Could not turn the flag off.")}</p>}
              <DialogFooter>
                <Button variant="destructive" onClick={confirmKill} disabled={killState.isLoading}>Turn off now</Button>
              </DialogFooter>
            </DialogContent>
          </Dialog>
        )}
      </div>

      <section className="grid gap-3">
        <h2 className="text-sm font-semibold">Variants</h2>
        <div className="flex flex-wrap gap-6">
          <div className="grid gap-1.5">
            <Label>Default variant</Label>
            <VariantSelect label="Default variant" value={draft.defaultVariant} options={flag.variants} disabled={!canEdit}
              onChange={(v) => change({ defaultVariant: v })} />
          </div>
          <div className="grid gap-1.5">
            <Label>Off variant</Label>
            <VariantSelect label="Off variant" value={draft.offVariant} options={flag.variants} disabled={!canEdit} onChange={(v) => change({ offVariant: v })} />
          </div>
        </div>
      </section>

      <section className="grid gap-3">
        <h2 className="text-sm font-semibold">Rollout</h2>
        <p className="text-sm text-muted-foreground">Users who match none of the rules below get the default variant. This gives the chosen variant to a share of them.</p>
        <div className="flex flex-wrap items-center gap-4">
          <VariantSelect label="Rollout variant" value={draft.rolloutVariant} options={flag.variants} disabled={!canEdit} onChange={(v) => change({ rolloutVariant: v })} />
          <Slider className="max-w-xs" aria-label="Rollout percent" min={0} max={100} step={1} value={[draft.rolloutPercent]}
            disabled={!canEdit} onValueChange={([p]) => change({ rolloutPercent: p })} />
          <span className="w-12 text-sm tabular-nums">{draft.rolloutPercent}%</span>
        </div>
      </section>

      <section className="grid gap-3">
        <h2 className="text-sm font-semibold">Targeting rules</h2>
        <p className="text-sm text-muted-foreground">Rules run top to bottom. The first rule that matches decides. All conditions in a rule must match.</p>
        {draft.rules.length === 0 && <p className="text-sm text-muted-foreground">No rules yet.</p>}
        {draft.rules.map((rule, i) =>
          rule.kind === "custom" ? (
            <div key={i} className="rounded-md border bg-muted/40 p-3 text-sm">
              <p className="mb-2 font-medium">Rule {i + 1} (custom, read-only)</p>
              <pre className="overflow-x-auto font-mono text-xs">{JSON.stringify(rule.raw, null, 2)}</pre>
            </div>
          ) : (
            <div key={i} className="grid gap-2 rounded-md border p-3">
              <div className="flex items-center justify-between">
                <span className="text-sm font-medium">Rule {i + 1}</span>
                {canEdit && (
                  <Button variant="ghost" size="icon" aria-label={`Remove rule ${i + 1}`} onClick={() => change({ rules: draft.rules.filter((_, j) => j !== i) })}>
                    <Trash2 className="size-4" />
                  </Button>
                )}
              </div>
              {rule.conditions.map((c, k) => (
                <div key={k} className="flex flex-wrap items-center gap-2">
                  <span className="w-8 text-xs text-muted-foreground">{k === 0 ? "If" : "and"}</span>
                  <Input className="w-36" aria-label={`Rule ${i + 1} attribute ${k + 1}`} placeholder="attribute" value={c.name} disabled={!canEdit}
                    onChange={(e) => setRule(i, { ...rule, conditions: rule.conditions.map((x, j) => (j === k ? { ...x, name: e.target.value } : x)) })} />
                  <Select value={c.op} disabled={!canEdit}
                    onValueChange={(op) => setRule(i, { ...rule, conditions: rule.conditions.map((x, j) => (j === k ? { ...x, op: op as Operator } : x)) })}>
                    <SelectTrigger className="w-40" aria-label={`Rule ${i + 1} operator ${k + 1}`}><SelectValue /></SelectTrigger>
                    <SelectContent>{OPERATORS.map((o) => <SelectItem key={o.op} value={o.op}>{o.label}</SelectItem>)}</SelectContent>
                  </Select>
                  <Input className="w-44" aria-label={`Rule ${i + 1} value ${k + 1}`} placeholder={c.op === "IN" || c.op === "NOT_IN" ? "a, b, c" : "value"} value={c.value} disabled={!canEdit}
                    onChange={(e) => setRule(i, { ...rule, conditions: rule.conditions.map((x, j) => (j === k ? { ...x, value: e.target.value } : x)) })} />
                  {canEdit && rule.conditions.length > 1 && (
                    <Button variant="ghost" size="icon" aria-label={`Remove condition ${k + 1} of rule ${i + 1}`}
                      onClick={() => setRule(i, { ...rule, conditions: rule.conditions.filter((_, j) => j !== k) })}>
                      <Trash2 className="size-4" />
                    </Button>
                  )}
                </div>
              ))}
              <div className="flex flex-wrap items-center gap-2">
                <span className="w-8 text-xs text-muted-foreground">then</span>
                <VariantSelect label={`Rule ${i + 1} serves`} value={rule.variant} options={flag.variants} disabled={!canEdit} onChange={(v) => setRule(i, { ...rule, variant: v })} />
                {canEdit && (
                  <Button variant="ghost" size="sm" onClick={() => setRule(i, { ...rule, conditions: [...rule.conditions, { name: "", op: "EQ", value: "" }] })}>
                    Add condition
                  </Button>
                )}
              </div>
            </div>
          ),
        )}
        {canEdit && (
          <Button variant="outline" size="sm" className="justify-self-start"
            onClick={() => change({ rules: [...draft.rules, { kind: "targeting", conditions: [{ name: "", op: "EQ", value: "" }], variant: draft.rolloutVariant }] })}>
            <Plus className="size-4" /> Add rule
          </Button>
        )}
      </section>

      {problem && <p role="alert" className="text-sm text-destructive">{problem}</p>}
      {stale && (
        <div role="alert" className="flex flex-wrap items-center gap-3 rounded-md border border-destructive p-3 text-sm">
          <span>Someone else changed this flag. Your edits are still here and were not saved.</span>
          <Button variant="outline" size="sm" onClick={onReload}>Reload latest (drops your edits)</Button>
        </div>
      )}
      {updateState.isError && !stale && <p role="alert" className="text-sm text-destructive">{errorText(updateState.error, "Could not save.")}</p>}
      {canEdit && (
        <div className="flex items-center gap-3">
          <Button onClick={save} disabled={!dirty || updateState.isLoading}>{updateState.isLoading ? "Saving..." : "Save"}</Button>
          {dirty && <span className="text-sm text-muted-foreground">Unsaved changes</span>}
        </div>
      )}
    </div>
  );
}
