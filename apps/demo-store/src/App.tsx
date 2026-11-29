import type { ShipSafeClient } from "@shipsafe/sdk";
import { useFlag } from "@shipsafe/sdk/react";
import { useState } from "react";

function Checkout({ client }: { client: ShipSafeClient }) {
  const variant = useFlag("new-checkout"); // changes live when someone flips the flag in the dashboard
  const [userId, setUserId] = useState("user-1");
  const [plan, setPlan] = useState("free");

  function apply(id: string, nextPlan: string) {
    setUserId(id);
    setPlan(nextPlan);
    client.setUser({ id, attributes: { plan: nextPlan } });
  }

  return (
    <>
      <section className="card" aria-live="polite">
        <p className="label">Flag new-checkout</p>
        <p className={`variant ${variant === "off" ? "off" : "on"}`}>{variant}</p>
        <p className="hint">{variant === "off" ? "Showing the old checkout." : "Showing the new checkout."}</p>
      </section>
      <section className="card">
        <p className="label">Pretend to be</p>
        <div className="row">
          <label>User id <input value={userId} onChange={(e) => apply(e.target.value, plan)} /></label>
          <label>Plan
            <select value={plan} onChange={(e) => apply(userId, e.target.value)}>
              <option>free</option>
              <option>premium</option>
            </select>
          </label>
        </div>
        <p className="hint">The same user id always gets the same variant. Try a rule like plan is premium in the dashboard.</p>
      </section>
    </>
  );
}

export function App({ client }: { client: ShipSafeClient | null }) {
  return (
    <main>
      <h1>ShipSafe demo store</h1>
      {client ? (
        <Checkout client={client} />
      ) : (
        <section className="card">
          <p>No API key yet. Copy <code>.env.example</code> to <code>.env.local</code>, paste an environment API key, and restart <code>npm run dev</code>.</p>
        </section>
      )}
    </main>
  );
}
