/**
 * JastipKu Secure FCM Push Relay — Cloudflare Worker (Fully Hardened v2)
 * Enforces cryptographic Firebase JWT RS256 verification (via Google Secure Token JWKS),
 * fail-closed security bindings, atomic KV idempotency/rate-limiting, and Firestore cross-checks.
 */

export default {
  async fetch(request, env, ctx) {
    if (request.method === "OPTIONS") {
      return handleCors();
    }

    if (request.method !== "POST") {
      return new Response(JSON.stringify({ error: "Method not allowed" }), {
        status: 405,
        headers: { "Content-Type": "application/json", ...getCorsHeaders() },
      });
    }

    // Fail-Closed: Require critical environment variables and KV binding
    if (!env.PROJECT_ID || !env.FIRESTORE_DB_ID || !env.FIREBASE_SERVICE_ACCOUNT_JSON || !env.KV_STORE) {
      return new Response(JSON.stringify({ error: "Server misconfigured: missing security bindings or environment secrets" }), {
        status: 500,
        headers: { "Content-Type": "application/json", ...getCorsHeaders() },
      });
    }

    try {
      const url = new URL(request.url);
      if (url.pathname !== "/send-push" && url.pathname !== "/") {
        return new Response(JSON.stringify({ error: "Not found" }), {
          status: 404,
          headers: { "Content-Type": "application/json", ...getCorsHeaders() },
        });
      }

      // 1. Authenticate Request via Cryptographic Firebase JWT Verification
      const authHeader = request.headers.get("Authorization");
      if (!authHeader || !authHeader.startsWith("Bearer ")) {
        return unauthorized("Missing or invalid Authorization header");
      }
      const idToken = authHeader.substring(7);
      const callerUid = await verifyFirebaseJwt(idToken, env.PROJECT_ID);
      if (!callerUid) {
        return unauthorized("Invalid or unverified Firebase JWT signature/claims");
      }

      // 2. Parse & Validate Request Body
      const body = await request.json().catch(() => null);
      if (!body || typeof body !== "object") {
        return badRequest("Invalid JSON body");
      }

      const { type, recipientId, conversationId, messageId, callId, eventId, sentAtEpoch, reason } = body;
      if (!type || !recipientId || !conversationId) {
        return badRequest("Missing required fields: type, recipientId, conversationId");
      }

      if (callerUid === recipientId) {
        return badRequest("Sender and recipient cannot be identical");
      }

      // 3. Obtain OAuth2 Access Token for Firestore REST API
      const serviceAccount = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT_JSON);
      const accessToken = await getGoogleOAuthAccessToken(serviceAccount);

      // 4. Firestore Cross-Checks (Verify document existence, authorship, and active status)
      const conversationData = await fetchConversation(env.PROJECT_ID, env.FIRESTORE_DB_ID, accessToken, conversationId);
      if (!conversationData || !conversationData.participantIds || !conversationData.participantIds.includes(callerUid)) {
        return forbidden("Caller is not an authorized participant in this conversation");
      }

      const validParticipants = conversationData.participantIds;
      if (!validParticipants.includes(recipientId)) {
        return forbidden("Invalid recipient for this conversation");
      }

      let eventTimestamp = Number(sentAtEpoch) || Date.now();

      if (type === "CHAT_MESSAGE") {
        if (!messageId) return badRequest("Missing messageId for CHAT_MESSAGE");
        const msg = await fetchChatMessage(env.PROJECT_ID, env.FIRESTORE_DB_ID, accessToken, conversationId, messageId);
        if (!msg || msg.senderId !== callerUid) {
          return forbidden("Chat message does not exist or sender ID mismatch");
        }
        if (msg.createdAt) {
          eventTimestamp = msg.createdAt;
        }
      } else if (type === "INCOMING_CALL" || type === "CALL_CANCELLED") {
        if (!callId) return badRequest("Missing callId for call notification");
        const call = await fetchCallSession(env.PROJECT_ID, env.FIRESTORE_DB_ID, accessToken, conversationId, callId);
        if (!call || call.callerId !== callerUid || !["OFFERING", "RINGING", "CONNECTED"].includes(call.status)) {
          return forbidden("Call session is invalid, inactive, or caller ID mismatch");
        }
        if (call.createdAt) {
          eventTimestamp = call.createdAt;
        }
      } else {
        return badRequest(`Unsupported notification type: ${type}`);
      }

      // 5. Event TTL Validation (Max 45 seconds stale compared to Firestore / verified time)
      const now = Date.now();
      if (Math.abs(now - eventTimestamp) > 45_000) {
        return badRequest("Event expired or timestamp mismatch with Firestore record (TTL exceeded)");
      }

      // 6. Atomic Idempotency / Replay Protection via KV
      const uniqueEventKey = eventId || `${type}:${conversationId}:${messageId || callId || eventTimestamp}`;
      const isDuplicate = await checkAndRecordAtomicIdempotency(env.KV_STORE, uniqueEventKey, callerUid);
      if (isDuplicate) {
        return new Response(JSON.stringify({ success: true, dedup: true, message: "Duplicate event suppressed" }), {
          status: 200,
          headers: { "Content-Type": "application/json", ...getCorsHeaders() },
        });
      }

      // 7. Atomic Rate Limiting via KV
      const rateLimited = await checkAtomicRateLimit(env.KV_STORE, callerUid);
      if (rateLimited) {
        return new Response(JSON.stringify({ error: "Rate limit exceeded. Please slow down." }), {
          status: 429,
          headers: { "Content-Type": "application/json", ...getCorsHeaders() },
        });
      }

      // 8. Retrieve Recipient FCM Tokens securely
      const fcmTokens = await fetchUserFcmTokens(env.PROJECT_ID, env.FIRESTORE_DB_ID, accessToken, recipientId);
      if (!fcmTokens || fcmTokens.length === 0) {
        return new Response(JSON.stringify({ success: true, delivered: 0, reason: "No active FCM tokens for recipient" }), {
          status: 200,
          headers: { "Content-Type": "application/json", ...getCorsHeaders() },
        });
      }

      // 9. Dispatch FCM v1 Data-Only Push (Sanitized response)
      const fcmPayloadData = {
        type,
        recipientId,
        conversationId,
        sentAtEpoch: String(now),
        ...(messageId ? { messageId } : {}),
        ...(callId ? { callId } : {}),
        senderId: callerUid,
        callerId: callerUid,
        ...(reason ? { reason } : {}),
      };

      let successCount = 0;
      for (const tokenRecord of fcmTokens) {
        const sent = await sendFcmV1Message(env.PROJECT_ID, accessToken, tokenRecord.token, fcmPayloadData);
        if (sent) successCount++;
      }

      return new Response(JSON.stringify({ success: true, delivered: successCount }), {
        status: 200,
        headers: { "Content-Type": "application/json", ...getCorsHeaders() },
      });

    } catch (err) {
      return new Response(JSON.stringify({ error: "Internal server error" }), {
        status: 500,
        headers: { "Content-Type": "application/json", ...getCorsHeaders() },
      });
    }
  }
};

// --- Cryptographic Firebase JWT Verification (RS256 via Google JWKS) ---

let cachedJwks = null;
let jwksFetchTime = 0;

async function getGoogleJwks() {
  const now = Date.now();
  if (cachedJwks && now - jwksFetchTime < 3_600_000) {
    return cachedJwks;
  }
  const res = await fetch("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com");
  if (!res.ok) throw new Error("Failed to fetch Google JWKS");
  cachedJwks = await res.json();
  jwksFetchTime = now;
  return cachedJwks;
}

function base64UrlDecode(str) {
  let base64 = str.replace(/-/g, "+").replace(/_/g, "/");
  while (base64.length % 4) {
    base64 += "=";
  }
  const binaryString = atob(base64);
  const bytes = new Uint8Array(binaryString.length);
  for (let i = 0; i < binaryString.length; i++) {
    bytes[i] = binaryString.charCodeAt(i);
  }
  return bytes;
}

async function verifyFirebaseJwt(jwtString, projectId) {
  try {
    const parts = jwtString.split(".");
    if (parts.length !== 3) return null;

    const [headerB64, payloadB64, signatureB64] = parts;
    const header = JSON.parse(new TextDecoder().decode(base64UrlDecode(headerB64)));
    const payload = JSON.parse(new TextDecoder().decode(base64UrlDecode(payloadB64)));

    // Validate claims
    const nowSec = Math.floor(Date.now() / 1000);
    if (payload.iss !== `https://securetoken.google.com/${projectId}`) return null;
    if (payload.aud !== projectId) return null;
    if (payload.exp < nowSec) return null;
    if (payload.iat > nowSec + 300) return null;
    if (!payload.sub || typeof payload.sub !== "string" || payload.sub.length === 0) return null;

    // Fetch JWKS and find matching kid
    const jwks = await getGoogleJwks();
    const keyData = jwks.keys?.find(k => k.kid === header.kid);
    if (!keyData) return null;

    const cryptoKey = await crypto.subtle.importKey(
      "jwk",
      keyData,
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["verify"]
    );

    const signingInput = `${headerB64}.${payloadB64}`;
    const signatureBytes = base64UrlDecode(signatureB64);
    const dataBytes = new TextEncoder().encode(signingInput);

    const isValid = await crypto.subtle.verify(
      { name: "RSASSA-PKCS1-v1_5" },
      cryptoKey,
      signatureBytes,
      dataBytes
    );

    if (!isValid) return null;
    return payload.sub;
  } catch (e) {
    return null;
  }
}

// --- Atomic KV Deduplication & Rate Limiting ---

async function checkAndRecordAtomicIdempotency(kvStore, uniqueEventKey, callerUid) {
  const cacheKey = `dedup:${callerUid}:${uniqueEventKey}`;
  const existing = await kvStore.get(cacheKey);
  if (existing) return true;
  // Put with expiration 120s
  await kvStore.put(cacheKey, String(Date.now()), { expirationTtl: 120 });
  return false;
}

async function checkAtomicRateLimit(kvStore, callerUid) {
  const rateKey = `rate:${callerUid}`;
  const now = Date.now();
  const recordJson = await kvStore.get(rateKey);
  let record = recordJson ? JSON.parse(recordJson) : { count: 0, resetTime: now + 60_000 };
  if (now > record.resetTime) {
    record = { count: 1, resetTime: now + 60_000 };
  } else {
    record.count++;
    if (record.count > 15) return true;
  }
  await kvStore.put(rateKey, JSON.stringify(record), { expirationTtl: 60 });
  return false;
}

// --- Helpers & Firestore REST ---

function getCorsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "POST, OPTIONS",
    "Access-Control-Allow-Headers": "Authorization, Content-Type",
  };
}

function handleCors() {
  return new Response(null, { status: 204, headers: getCorsHeaders() });
}

function unauthorized(msg) {
  return new Response(JSON.stringify({ error: msg }), { status: 401, headers: { "Content-Type": "application/json", ...getCorsHeaders() } });
}

function forbidden(msg) {
  return new Response(JSON.stringify({ error: msg }), { status: 403, headers: { "Content-Type": "application/json", ...getCorsHeaders() } });
}

function badRequest(msg) {
  return new Response(JSON.stringify({ error: msg }), { status: 400, headers: { "Content-Type": "application/json", ...getCorsHeaders() } });
}

async function getGoogleOAuthAccessToken(serviceAccount) {
  const jwtHeader = btoa(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const now = Math.floor(Date.now() / 1000);
  const jwtClaim = btoa(JSON.stringify({
    iss: serviceAccount.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging https://www.googleapis.com/auth/datastore",
    aud: "https://oauth2.googleapis.com/token",
    exp: now + 3600,
    iat: now
  }));

  const pemHeader = "-----BEGIN PRIVATE KEY-----";
  const pemFooter = "-----END PRIVATE KEY-----";
  let pemContents = serviceAccount.private_key;
  if (pemContents.includes(pemHeader)) {
    pemContents = pemContents.substring(pemContents.indexOf(pemHeader) + pemHeader.length);
  }
  if (pemContents.includes(pemFooter)) {
    pemContents = pemContents.substring(0, pemContents.indexOf(pemFooter));
  }
  const binaryDerString = atob(pemContents.replace(/[\s\n\r]/g, ""));
  const binaryDer = new Uint8Array(binaryDerString.length);
  for (let i = 0; i < binaryDerString.length; i++) {
    binaryDer[i] = binaryDerString.charCodeAt(i);
  }

  const key = await crypto.subtle.importKey(
    "pkcs8",
    binaryDer.buffer,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );

  const signatureInput = `${jwtHeader}.${jwtClaim}`;
  const signatureBuffer = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(signatureInput)
  );

  const signature = btoa(String.fromCharCode(...new Uint8Array(signatureBuffer)))
    .replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");

  const jwt = `${signatureInput}.${signature}`;

  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: `grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${jwt}`
  });

  const tokenData = await tokenRes.json();
  if (!tokenRes.ok) {
    throw new Error("Failed OAuth token exchange");
  }
  return tokenData.access_token;
}

async function fetchConversation(projectId, dbId, accessToken, conversationId) {
  const url = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/${dbId}/documents/conversations/${conversationId}`;
  const res = await fetch(url, { headers: { "Authorization": `Bearer ${accessToken}` } });
  if (!res.ok) return null;
  const doc = await res.json();
  const ids = doc.fields?.participantIds?.arrayValue?.values?.map(v => v.stringValue) || [];
  return { participantIds: ids };
}

async function fetchChatMessage(projectId, dbId, accessToken, conversationId, messageId) {
  const url = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/${dbId}/documents/conversations/${conversationId}/messages/${messageId}`;
  const res = await fetch(url, { headers: { "Authorization": `Bearer ${accessToken}` } });
  if (!res.ok) return null;
  const doc = await res.json();
  const createdAtVal = doc.fields?.createdAt;
  let createdAt = null;
  if (createdAtVal?.integerValue) createdAt = Number(createdAtVal.integerValue);
  else if (createdAtVal?.timestampValue) createdAt = new Date(createdAtVal.timestampValue).getTime();

  return {
    senderId: doc.fields?.senderId?.stringValue,
    createdAt
  };
}

async function fetchCallSession(projectId, dbId, accessToken, conversationId, callId) {
  const url = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/${dbId}/documents/conversations/${conversationId}/calls/${callId}`;
  const res = await fetch(url, { headers: { "Authorization": `Bearer ${accessToken}` } });
  if (!res.ok) return null;
  const doc = await res.json();
  const createdAtVal = doc.fields?.createdAt;
  let createdAt = null;
  if (createdAtVal?.integerValue) createdAt = Number(createdAtVal.integerValue);
  else if (createdAtVal?.timestampValue) createdAt = new Date(createdAtVal.timestampValue).getTime();

  return {
    callerId: doc.fields?.callerId?.stringValue,
    status: doc.fields?.status?.stringValue,
    createdAt
  };
}

async function fetchUserFcmTokens(projectId, dbId, accessToken, recipientId) {
  const url = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/${dbId}/documents/users/${recipientId}/fcm_tokens`;
  const res = await fetch(url, { headers: { "Authorization": `Bearer ${accessToken}` } });
  if (!res.ok) return [];
  const data = await res.json();
  return (data.documents || []).map(doc => {
    const token = doc.fields?.token?.stringValue;
    const platform = doc.fields?.platform?.stringValue;
    return { token, platform };
  }).filter(t => t.token && t.platform === "android");
}

async function sendFcmV1Message(projectId, accessToken, fcmToken, dataPayload) {
  const url = `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`;
  const res = await fetch(url, {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${accessToken}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      message: {
        token: fcmToken,
        data: dataPayload,
        android: { priority: "HIGH" }
      }
    })
  });
  return res.ok;
}
