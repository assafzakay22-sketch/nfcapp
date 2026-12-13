// Minimal backend: keeps the Stripe secret key off the device.
const express = require("express");
const Stripe = require("stripe");

const stripe = new Stripe(process.env.STRIPE_SECRET_KEY);
const app = express();

app.post("/connection_token", async (_req, res) => {
  try {
    const token = await stripe.terminal.connectionTokens.create();
    res.json({ secret: token.secret });
  } catch (e) {
    res.status(500).json({ error: e.message });
  }
});

// Returns the first Terminal Location (creates one if none exists).
app.get("/location", async (_req, res) => {
  try {
    const list = await stripe.terminal.locations.list({ limit: 1 });
    const loc =
      list.data[0] ||
      (await stripe.terminal.locations.create({
        display_name: "Main",
        address: { line1: "1 Main St", city: "San Francisco", state: "CA", country: "US", postal_code: "94111" },
      }));
    res.json({ id: loc.id });
  } catch (e) {
    res.status(500).json({ error: e.message });
  }
});

app.listen(process.env.PORT || 4242, () => console.log("listening"));
