const crypto = require("node:crypto");

function sha256Buffer(value) {
  return crypto.createHash("sha256").update(String(value), "utf8").digest();
}

/**
 * Authenticates ESP32 requests by timing-safe comparison of x-device-token
 * against the server-side ESP32_DEVICE_TOKEN environment secret.
 */
function verifyDeviceToken(providedToken, expectedToken) {
  if (typeof expectedToken !== "string" || expectedToken.trim().length === 0) {
    return {
      ok: false,
      status: 500,
      error: "Server ESP32_DEVICE_TOKEN secret is not configured",
    };
  }
  if (typeof providedToken !== "string" || providedToken.trim().length === 0) {
    return {
      ok: false,
      status: 401,
      error: "Missing x-device-token header",
    };
  }

  const a = sha256Buffer(providedToken.trim());
  const b = sha256Buffer(expectedToken.trim());
  if (!crypto.timingSafeEqual(a, b)) {
    return {
      ok: false,
      status: 403,
      error: "Invalid x-device-token",
    };
  }

  return { ok: true };
}

function isFiniteNumberInRange(val, min, max) {
  return typeof val === "number" && Number.isFinite(val) && val >= min && val <= max;
}

/**
 * Validates incoming ESP32 sensor reading JSON payload.
 * Expected JSON:
 * {
 *   "deviceId": "GM-ESP32-001",
 *   "cowId": "GM001",
 *   "temperature": 28.5,
 *   "humidity": 65,
 *   "x": 2048,
 *   "y": 2010,
 *   "z": 2200,
 *   "activityScore": 32,
 *   "activityStatus": "NORMAL"
 * }
 */
function validateReadingPayload(body) {
  if (!body || typeof body !== "object" || Array.isArray(body)) {
    return { ok: false, status: 400, error: "Request body must be a JSON object" };
  }

  const errors = [];

  const deviceId = typeof body.deviceId === "string" ? body.deviceId.trim() : "";
  if (!deviceId || deviceId.length > 64 || !/^[a-zA-Z0-9_\-]+$/.test(deviceId)) {
    errors.push("deviceId must be a 1-64 character alphanumeric/dash/underscore string");
  }

  const cowId = typeof body.cowId === "string" ? body.cowId.trim() : "";
  if (!cowId || cowId.length > 64) {
    errors.push("cowId must be a non-empty string (e.g. GM001)");
  }

  if (!isFiniteNumberInRange(body.temperature, -20, 80)) {
    errors.push("temperature must be a finite number between -20 and 80 °C");
  }

  if (!isFiniteNumberInRange(body.humidity, 0, 100)) {
    errors.push("humidity must be a finite number between 0 and 100 %");
  }

  if (!isFiniteNumberInRange(body.x, -100000, 100000)) {
    errors.push("x accelerometer axis must be a finite number");
  }
  if (!isFiniteNumberInRange(body.y, -100000, 100000)) {
    errors.push("y accelerometer axis must be a finite number");
  }
  if (!isFiniteNumberInRange(body.z, -100000, 100000)) {
    errors.push("z accelerometer axis must be a finite number");
  }

  if (!isFiniteNumberInRange(body.activityScore, 0, 10000)) {
    errors.push("activityScore must be a finite non-negative number (0-10000)");
  }

  const activityStatus =
    typeof body.activityStatus === "string" ? body.activityStatus.trim().toUpperCase() : "";
  if (!activityStatus || activityStatus.length > 40 || !/^[A-Z0-9_\- ]+$/.test(activityStatus)) {
    errors.push("activityStatus must be a non-empty status string (e.g. NORMAL, RESTING, HIGH)");
  }

  if (errors.length > 0) {
    return {
      ok: false,
      status: 400,
      error: "Invalid sensor reading payload",
      details: errors,
    };
  }

  return {
    ok: true,
    data: {
      deviceId,
      cowId,
      temperature: Number(body.temperature),
      humidity: Number(body.humidity),
      x: Number(body.x),
      y: Number(body.y),
      z: Number(body.z),
      activityScore: Number(body.activityScore),
      activityStatus,
    },
  };
}

module.exports = {
  verifyDeviceToken,
  validateReadingPayload,
};
