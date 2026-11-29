import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { slug } from "@/lib/slug";
import { errorText } from "./errors";
import { useCreateFlagMutation } from "./flagsApi";

const schema = z.object({
  name: z.string().trim().min(1, "Enter a name").max(100),
  key: z.string().regex(/^[a-z0-9][a-z0-9_-]{1,99}$/, "Use 2-100 lowercase letters, digits, dashes or underscores"),
  description: z.string().max(500),
  variants: z.string().refine(
    (v) => v.trim() === "" || v.split(",").filter((x) => x.trim()).length >= 2,
    "Give at least two variants, or leave empty for on / off",
  ),
});
type Values = z.infer<typeof schema>;

export function CreateFlagDialog({ orgId, projectId }: { orgId: number; projectId: number }) {
  const [open, setOpen] = useState(false);
  const [keyEdited, setKeyEdited] = useState(false);
  const [createFlag, state] = useCreateFlagMutation();
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { name: "", key: "", description: "", variants: "" },
  });
  const { errors } = form.formState;

  async function submit(values: Values) {
    const variants = values.variants.split(",").map((v) => v.trim()).filter(Boolean);
    const result = await createFlag({
      orgId, projectId,
      flag: { key: values.key, name: values.name, description: values.description || undefined, variants: variants.length ? variants : undefined },
    });
    if (!("error" in result)) {
      setOpen(false);
      form.reset();
      setKeyEdited(false);
      state.reset();
    }
  }

  const nameField = form.register("name");
  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild><Button>New flag</Button></DialogTrigger>
      <DialogContent>
        <form onSubmit={form.handleSubmit(submit)} className="grid gap-4" noValidate>
          <DialogHeader>
            <DialogTitle>New flag</DialogTitle>
            <DialogDescription>It starts switched off in all three environments.</DialogDescription>
          </DialogHeader>
          <div className="grid gap-2">
            <Label htmlFor="flag-name">Name</Label>
            <Input id="flag-name" {...nameField} onChange={(e) => {
              nameField.onChange(e);
              if (!keyEdited) form.setValue("key", slug(e.target.value), { shouldValidate: form.formState.isSubmitted });
            }} />
            {errors.name && <p role="alert" className="text-sm text-destructive">{errors.name.message}</p>}
          </div>
          <div className="grid gap-2">
            <Label htmlFor="flag-key">Key</Label>
            <Input id="flag-key" className="font-mono" {...form.register("key", { onChange: () => setKeyEdited(true) })} />
            {errors.key && <p role="alert" className="text-sm text-destructive">{errors.key.message}</p>}
          </div>
          <div className="grid gap-2">
            <Label htmlFor="flag-description">Description (optional)</Label>
            <Input id="flag-description" {...form.register("description")} />
          </div>
          <div className="grid gap-2">
            <Label htmlFor="flag-variants">Variants (optional, comma separated)</Label>
            <Input id="flag-variants" placeholder="off, on" {...form.register("variants")} />
            {errors.variants && <p role="alert" className="text-sm text-destructive">{errors.variants.message}</p>}
          </div>
          {state.isError && <p role="alert" className="text-sm text-destructive">{errorText(state.error, "Could not create the flag.")}</p>}
          <DialogFooter>
            <Button type="submit" disabled={state.isLoading}>{state.isLoading ? "Creating..." : "Create flag"}</Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
