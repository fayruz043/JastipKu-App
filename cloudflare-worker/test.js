import { test, describe } from "node:test";
import assert from "node:assert/strict";
import worker from "./src/index.js";

describe("JastipKu Cloudflare Worker Hardened v2 Tests", () => {
  test("Fail closed when environment variables or KV binding are missing", async () => {
    const req = new Request("https://relay.workers.dev/send-push", { method: "POST" });
    // Empty env without KV_STORE or PROJECT_ID
    const res = await worker.fetch(req, {}, {});
    assert.equal(res.status, 500);
    const body = await res.json();
    assert.match(body.error, /misconfigured/i);
  });

  test("Reject unauthorized request without Bearer token", async () => {
    const env = {
      PROJECT_ID: "proj-123",
      FIRESTORE_DB_ID: "db-123",
      FIREBASE_SERVICE_ACCOUNT_JSON: JSON.stringify({ client_email: "a@b.com", private_key: "key" }),
      KV_STORE: { get: async () => null, put: async () => {} }
    };
    const req = new Request("https://relay.workers.dev/send-push", {
      method: "POST",
      body: JSON.stringify({})
    });
    const res = await worker.fetch(req, env, {});
    assert.equal(res.status, 401);
  });
});
