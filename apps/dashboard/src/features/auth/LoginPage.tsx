import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { InputOTP, InputOTPGroup, InputOTPSlot } from "@/components/ui/input-otp";
import { Label } from "@/components/ui/label";
import { useRequestOtpMutation, useVerifyOtpMutation } from "./authApi";

const emailSchema = z.object({ email: z.email("Enter a valid email") });

function errorStatus(error: unknown): number | undefined {
  return typeof error === "object" && error !== null && "status" in error ? (error.status as number) : undefined;
}

export default function LoginPage() {
  const [email, setEmail] = useState<string | null>(null); // null = step 1 (email), set = step 2 (code)
  const [requestOtp, request] = useRequestOtpMutation();
  const [verifyOtp, verify] = useVerifyOtpMutation();
  const [code, setCode] = useState("");

  const form = useForm<{ email: string }>({ resolver: zodResolver(emailSchema), defaultValues: { email: "" } });

  async function sendCode(values: { email: string }) {
    const result = await requestOtp(values);
    if (!("error" in result)) {
      setEmail(values.email);
      setCode("");
    }
  }

  async function submitCode(value: string) {
    if (email) await verifyOtp({ email, code: value }); // on success the router moves us to the app
  }

  const requestMessage =
    errorStatus(request.error) === 429
      ? "Too many codes requested. Try again in a few minutes."
      : request.isError
        ? "Could not send the code. Try again."
        : null;
  const verifyMessage =
    errorStatus(verify.error) === 401 || errorStatus(verify.error) === 400
      ? "That code is wrong or expired."
      : errorStatus(verify.error) === 429
        ? "Too many wrong tries. Ask for a new code."
        : verify.isError
          ? "Could not check the code. Try again."
          : null;

  return (
    <main className="flex min-h-screen items-center justify-center bg-muted/40 p-4">
      <Card className="w-full max-w-sm">
        <CardHeader>
          <CardTitle className="text-xl">Sign in to ShipSafe</CardTitle>
          <CardDescription>
            {email ? `We sent a 6-digit code to ${email}.` : "We will email you a one-time code."}
          </CardDescription>
        </CardHeader>
        <CardContent>
          {email === null ? (
            <form onSubmit={form.handleSubmit(sendCode)} className="grid gap-4" noValidate>
              <div className="grid gap-2">
                <Label htmlFor="email">Email</Label>
                <Input id="email" type="email" autoComplete="email" autoFocus {...form.register("email")} />
                {form.formState.errors.email && (
                  <p role="alert" className="text-sm text-destructive">{form.formState.errors.email.message}</p>
                )}
              </div>
              {requestMessage && <p role="alert" className="text-sm text-destructive">{requestMessage}</p>}
              <Button type="submit" disabled={request.isLoading}>
                {request.isLoading ? "Sending..." : "Send code"}
              </Button>
            </form>
          ) : (
            <div className="grid gap-4">
              <div className="grid gap-2">
                <Label htmlFor="code">Code</Label>
                <InputOTP id="code" maxLength={6} value={code} onChange={setCode} onComplete={submitCode} autoFocus disabled={verify.isLoading}>
                  <InputOTPGroup>
                    {[0, 1, 2, 3, 4, 5].map((i) => (
                      <InputOTPSlot key={i} index={i} />
                    ))}
                  </InputOTPGroup>
                </InputOTP>
              </div>
              {verifyMessage && <p role="alert" className="text-sm text-destructive">{verifyMessage}</p>}
              <Button onClick={() => submitCode(code)} disabled={code.length < 6 || verify.isLoading}>
                {verify.isLoading ? "Checking..." : "Sign in"}
              </Button>
              <Button variant="ghost" onClick={() => { setEmail(null); verify.reset(); request.reset(); }}>
                Use a different email
              </Button>
            </div>
          )}
        </CardContent>
      </Card>
    </main>
  );
}
