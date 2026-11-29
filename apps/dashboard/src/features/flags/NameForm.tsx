import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";

type Props = { label: string; button: string; error?: string | null; busy?: boolean; onSubmit: (name: string) => void };

/** One name box and a button. Used to create the first organization and project. */
export function NameForm({ label, button, error, busy, onSubmit }: Props) {
  const [name, setName] = useState("");
  return (
    <form
      className="grid gap-3"
      onSubmit={(e) => {
        e.preventDefault();
        if (name.trim()) onSubmit(name.trim());
      }}
    >
      <div className="grid gap-2">
        <Label htmlFor="name">{label}</Label>
        <Input id="name" value={name} onChange={(e) => setName(e.target.value)} maxLength={100} autoFocus />
      </div>
      {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
      <Button type="submit" disabled={busy || !name.trim()}>{busy ? "Creating..." : button}</Button>
    </form>
  );
}
