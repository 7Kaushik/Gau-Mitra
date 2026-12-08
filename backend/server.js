const express = require("express");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { processDeviceReading } = require("./readingsHandler");

const FIREBASE_PROJECT_ID =
  process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0861688319";
const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-gaumitra-aaab03a0-3c03-4b1e-9b37-4a486817dfa3";

function getAdminFirestore() {
  const app = getApps().length
    ? getApps()[0]
    : initializeApp({ projectId: FIREBASE_PROJECT_ID });
  return getFirestore(app, FIRESTORE_DATABASE_ID);
}

function createApp(deps = {}) {
  const app = express();
  app.use(express.json({ limit: "32kb" }));

  const getDb = deps.getDb || getAdminFirestore;
  const serverTimestamp = deps.serverTimestamp || (() => FieldValue.serverTimestamp());
  const getExpectedToken = deps.getExpectedToken || (() => process.env.ESP32_DEVICE_TOKEN);

  app.get("/healthz", (_req, res) => {
    res.status(200).json({
      ok: true,
      service: "gau-mitra-esp32-backend",
      projectId: FIREBASE_PROJECT_ID,
      databaseId: FIRESTORE_DATABASE_ID,
    });
  });

  app.post("/api/device/readings", async (req, res) => {
    try {
      const result = await processDeviceReading({
        providedToken: req.header("x-device-token"),
        expectedToken: getExpectedToken(),
        body: req.body,
        db: getDb(),
        serverTimestamp,
      });
      return res.status(result.status).json(result.body);
    } catch (error) {
      console.error("[ESP32 API] Failed to store sensor reading:", error);
      return res.status(500).json({
        ok: false,
        error: "Internal server error storing sensor reading",
      });
    }
  });

  app.use((err, _req, res, _next) => {
    if (err instanceof SyntaxError && err.status === 400 && "body" in err) {
      return res.status(400).json({ ok: false, error: "Malformed JSON body" });
    }
    return res.status(500).json({ ok: false, error: "Unexpected server error" });
  });

  return app;
}

if (require.main === module) {
  const port = Number(process.env.PORT || 8080);
  const app = createApp();
  app.listen(port, () => {
    console.log(
      `Gau Mitra ESP32 backend listening on port ${port} (database=${FIRESTORE_DATABASE_ID})`
    );
  });
}

module.exports = { createApp };
