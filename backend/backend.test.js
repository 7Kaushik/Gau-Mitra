const { test } = require("node:test");
const assert = require("node:assert/strict");
const { verifyDeviceToken, validateReadingPayload } = require("./validation");
const { processDeviceReading } = require("./readingsHandler");

function createMockFirestore(initialCows = []) {
  const cows = new Map(initialCows.map((c) => [c.id, { ...c.data }]));
  const subcollections = new Map();
  let autoId = 1;

  const makeCowRef = (id) => ({
    id,
    collection: (subName) => ({
      doc: (subId) => {
        const docId = subId || `reading_${autoId++}`;
        return {
          id: docId,
          _subKey: `${id}/${subName}/${docId}`,
        };
      },
    }),
  });

  const wrapCowSnap = (id, data) => ({
    id,
    exists: Boolean(data),
    data: () => data,
    ref: makeCowRef(id),
  });

  return {
    _cows: cows,
    _subcollections: subcollections,
    collection: (name) => {
      if (name !== "cows") throw new Error(`Unexpected collection ${name}`);
      return {
        where: (field, _op, value) => ({
          limit: () => ({
            get: async () => {
              const docs = [];
              for (const [id, data] of cows.entries()) {
                if (data[field] === value) {
                  docs.push(wrapCowSnap(id, data));
                  break;
                }
              }
              return { empty: docs.length === 0, docs };
            },
          }),
          get: async () => {
            const docs = [];
            for (const [id, data] of cows.entries()) {
              if (data[field] === value) {
                docs.push(wrapCowSnap(id, data));
              }
            }
            return { empty: docs.length === 0, docs };
          },
        }),
        doc: (id) => ({
          id,
          get: async () => wrapCowSnap(id, cows.get(id)),
          collection: (subName) => ({
            doc: (subId) => {
              const docId = subId || `reading_${autoId++}`;
              return {
                id: docId,
                _subKey: `${id}/${subName}/${docId}`,
              };
            },
          }),
        }),
      };
    },
    batch: () => {
      const ops = [];
      return {
        set: (ref, payload) => ops.push(() => subcollections.set(ref._subKey, payload)),
        update: (ref, payload) =>
          ops.push(() => {
            const existing = cows.get(ref.id) || {};
            cows.set(ref.id, { ...existing, ...payload });
          }),
        commit: async () => {
          ops.forEach((fn) => fn());
        },
      };
    },
  };
}

const VALID_PAYLOAD = {
  deviceId: "GM-ESP32-001",
  cowId: "GM001",
  temperature: 28.5,
  humidity: 65,
  x: 2048,
  y: 2010,
  z: 2200,
  activityScore: 32,
  activityStatus: "NORMAL",
};

test("verifyDeviceToken enforces missing secret, missing header, mismatch, and valid token", () => {
  assert.equal(verifyDeviceToken("abc", "").status, 500);
  assert.equal(verifyDeviceToken(undefined, "secret-123").status, 401);
  assert.equal(verifyDeviceToken("wrong-token", "secret-123").status, 403);
  assert.equal(verifyDeviceToken("secret-123", "secret-123").ok, true);
});

test("validateReadingPayload rejects out-of-range and malformed values", () => {
  assert.equal(validateReadingPayload(null).status, 400);
  assert.equal(
    validateReadingPayload({ ...VALID_PAYLOAD, temperature: 120 }).status,
    400
  );
  assert.equal(
    validateReadingPayload({ ...VALID_PAYLOAD, humidity: -5 }).status,
    400
  );
  assert.equal(
    validateReadingPayload({ ...VALID_PAYLOAD, cowId: "" }).status,
    400
  );
  const valid = validateReadingPayload(VALID_PAYLOAD);
  assert.equal(valid.ok, true);
  assert.equal(valid.data.cowId, "GM001");
});

test("processDeviceReading stores sensorReadings subcollection and updates cow latestSensorReading & lastSeen", async () => {
  const db = createMockFirestore([
    {
      id: "doc_gm001",
      data: {
        userId: "farmer_uid_1",
        farmId: "farm_1",
        cowCode: "GM001",
        name: "Lakshmi",
      },
    },
  ]);

  const fixedTs = { _ts: "2026-11-17T14:25:00Z" };
  const result = await processDeviceReading({
    providedToken: "super-secret-token",
    expectedToken: "super-secret-token",
    body: VALID_PAYLOAD,
    db,
    serverTimestamp: () => fixedTs,
  });

  assert.equal(result.status, 200);
  assert.equal(result.body.ok, true);
  assert.equal(result.body.cowDocId, "doc_gm001");
  assert.equal(result.body.cowCode, "GM001");
  assert.equal(result.body.deviceId, "GM-ESP32-001");

  const storedReading = db._subcollections.get(
    `doc_gm001/sensorReadings/${result.body.readingId}`
  );
  assert.equal(storedReading.temperature, 28.5);
  assert.equal(storedReading.humidity, 65);
  assert.equal(storedReading.activityScore, 32);
  assert.equal(storedReading.activityStatus, "NORMAL");
  assert.equal(storedReading.userId, "farmer_uid_1");
  assert.equal(storedReading.recordedAt, fixedTs);

  const updatedCow = db._cows.get("doc_gm001");
  assert.equal(updatedCow.assignedDeviceId, "GM-ESP32-001");
  assert.equal(updatedCow.lastSeen, fixedTs);
  assert.equal(updatedCow.latestSensorReading.temperature, 28.5);
});

test("processDeviceReading returns 404 when cow does not exist", async () => {
  const db = createMockFirestore([]);
  const result = await processDeviceReading({
    providedToken: "super-secret-token",
    expectedToken: "super-secret-token",
    body: { ...VALID_PAYLOAD, cowId: "GM999" },
    db,
    serverTimestamp: () => new Date(),
  });

  assert.equal(result.status, 404);
  assert.equal(result.body.ok, false);
});
