const { verifyDeviceToken, validateReadingPayload } = require("./validation");

/**
 * Resolves the target cow document in Firestore's existing `cows` collection.
 * Supports matching by cowCode (e.g. "GM001", preferring matching assignedDeviceId),
 * fallback by assignedDeviceId ("GM-ESP32-001"), or direct Firestore cow document ID.
 */
async function findTargetCow(db, cowIdOrCode, deviceId) {
  const cowsCol = db.collection("cows");

  // 1. Primary lookup: cowCode (case-normalized exact match e.g. GM001)
  const codeSnap = await cowsCol.where("cowCode", "==", cowIdOrCode).get();
  if (!codeSnap.empty) {
    const exactDeviceMatch = codeSnap.docs.find(
      (doc) => doc.data()?.assignedDeviceId === deviceId
    );
    return exactDeviceMatch || codeSnap.docs[0];
  }

  // 2. Fallback lookup by assignedDeviceId
  const deviceSnap = await cowsCol.where("assignedDeviceId", "==", deviceId).limit(1).get();
  if (!deviceSnap.empty) {
    return deviceSnap.docs[0];
  }

  // 3. Fallback lookup by Firestore document ID
  if (/^[a-zA-Z0-9_\-]+$/.test(cowIdOrCode)) {
    const directDoc = await cowsCol.doc(cowIdOrCode).get();
    if (directDoc.exists) {
      return directDoc;
    }
  }

  return null;
}

/**
 * Core HTTP-agnostic handler for POST /api/device/readings.
 */
async function processDeviceReading({
  providedToken,
  expectedToken,
  body,
  db,
  serverTimestamp,
}) {
  const authResult = verifyDeviceToken(providedToken, expectedToken);
  if (!authResult.ok) {
    return {
      status: authResult.status,
      body: { ok: false, error: authResult.error },
    };
  }

  const validation = validateReadingPayload(body);
  if (!validation.ok) {
    return {
      status: validation.status,
      body: {
        ok: false,
        error: validation.error,
        details: validation.details,
      },
    };
  }

  const reading = validation.data;
  const cowDoc = await findTargetCow(db, reading.cowId, reading.deviceId);
  if (!cowDoc) {
    return {
      status: 404,
      body: {
        ok: false,
        error: `Cow '${reading.cowId}' not found in Firestore`,
        cowId: reading.cowId,
        deviceId: reading.deviceId,
      },
    };
  }

  const cowData = cowDoc.data() || {};
  const timestampValue = serverTimestamp();

  const readingRef = db
    .collection("cows")
    .doc(cowDoc.id)
    .collection("sensorReadings")
    .doc();

  const readingDocument = {
    userId: cowData.userId,
    farmId: cowData.farmId,
    cowDocId: cowDoc.id,
    cowCode: cowData.cowCode || reading.cowId,
    deviceId: reading.deviceId,
    temperature: reading.temperature,
    humidity: reading.humidity,
    x: reading.x,
    y: reading.y,
    z: reading.z,
    activityScore: reading.activityScore,
    activityStatus: reading.activityStatus,
    recordedAt: timestampValue,
  };

  const latestSensorReading = {
    deviceId: reading.deviceId,
    temperature: reading.temperature,
    humidity: reading.humidity,
    x: reading.x,
    y: reading.y,
    z: reading.z,
    activityScore: reading.activityScore,
    activityStatus: reading.activityStatus,
    recordedAt: timestampValue,
  };

  const batch = db.batch();
  batch.set(readingRef, readingDocument);
  batch.update(cowDoc.ref, {
    assignedDeviceId: reading.deviceId,
    latestSensorReading,
    lastSeen: timestampValue,
  });
  await batch.commit();

  return {
    status: 200,
    body: {
      ok: true,
      message: "Sensor reading saved",
      readingId: readingRef.id,
      cowDocId: cowDoc.id,
      cowCode: cowData.cowCode || reading.cowId,
      deviceId: reading.deviceId,
    },
  };
}

module.exports = {
  findTargetCow,
  processDeviceReading,
};
