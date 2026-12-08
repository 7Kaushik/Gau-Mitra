const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_farmer_1";
const BOB_UID = "bob_farmer_2";
const ALICE_FARM = "farm_alice_1";
const BOB_FARM = "farm_bob_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

async function seedAliceFarm(created) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("farms").doc(ALICE_FARM).set({
      ownerId: ALICE_UID,
      name: "Nandini Gir Dairy",
      farmerName: "Alice Devi",
      address: "Anand, Gujarat",
      mobileNumber: "+919876543210",
      reminderLeadDays: [7, 3, 1],
      vaccineSchedules: [{ name: "FMD", category: "FMD", intervalDays: 180 }],
      sampleDataLoaded: false,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("farms").doc(BOB_FARM).set({
      ownerId: BOB_UID,
      name: "Bob Dairy",
      farmerName: "Bob Kumar",
      createdAt: created,
      updatedAt: created,
    });
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);
  await assertFails(unauth.collection("cows").get());
  await assertFails(unauth.collection("farms").doc(ALICE_FARM).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      email: "a@b.com",
      createdAt: past,
    })
  );
  await assertFails(unauth.collection("milkRecords").get());
  await assertFails(unauth.collection("vaccinations").get());
  await assertFails(unauth.collection("healthRecords").get());
  await assertFails(unauth.collection("breedingRecords").get());
  await assertFails(unauth.collection("calvingRecords").get());
  await assertFails(unauth.collection("feedRecords").get());
  await assertFails(unauth.collection("expenses").get());
  await assertFails(unauth.collection("notifications").get());
});

test("User profile and Farm CRUD enforce ownership and immutable fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Farmer",
      email: "alice@example.com",
      mobileNumber: "+919876543210",
      activeFarmId: ALICE_FARM,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject user creating profile for another UID
  await assertFails(
    bob.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Spoof",
      email: "bob@example.com",
      createdAt: past,
    })
  );

  // Farm creation & update
  await assertSucceeds(
    alice.collection("farms").doc(ALICE_FARM).set({
      ownerId: ALICE_UID,
      name: "Nandini Gir Dairy",
      farmerName: "Alice",
      address: "Anand",
      reminderLeadDays: [7, 3, 1],
      vaccineSchedules: [{ name: "FMD", category: "FMD", intervalDays: 180 }],
      sampleDataLoaded: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("farms").doc(ALICE_FARM).update({
      name: "Nandini Organic Gir Dairy",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user farm access
  await assertFails(bob.collection("farms").doc(ALICE_FARM).get());
  await assertFails(bob.collection("farms").where("ownerId", "==", ALICE_UID).get());
  await assertSucceeds(bob.collection("farms").where("ownerId", "==", BOB_UID).get());
});

test("Cow profiles: create, update, @DocumentId rejection, and cross-user isolation", async () => {
  const past = new Date(Date.now() - 10000);
  await seedAliceFarm(past);
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("cows").doc("cow_gm001").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowCode: "GM001",
      name: "Lakshmi",
      breed: "Gir",
      ageOrDob: "4 years",
      gender: "Female",
      weightKg: 420.0,
      colorMarks: "Reddish brown with white patch",
      lactationNumber: 2,
      pregnancyStatus: "Not Pregnant",
      healthStatus: "Healthy",
      purchasePrice: 65000.0,
      sampleData: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    alice.collection("cows").doc("cow_gm001").update({
      healthStatus: "Attention Needed",
      notes: "Mild fever checked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    alice.collection("cows").doc("cow_gm002").set({
      id: "cow_gm002",
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowCode: "GM002",
      name: "Gauri",
      breed: "Gir",
      gender: "Female",
      weightKg: 380.0,
      purchasePrice: 50000.0,
      lactationNumber: 1,
      pregnancyStatus: "Not Pregnant",
      healthStatus: "Healthy",
      sampleData: false,
      createdAt: past,
    })
  );

  // Reject creating cow in Bob's farm by Alice
  await assertFails(
    alice.collection("cows").doc("cow_spoof").set({
      userId: ALICE_UID,
      farmId: BOB_FARM,
      cowCode: "GM999",
      name: "Spoof",
      breed: "Gir",
      gender: "Female",
      weightKg: 350.0,
      purchasePrice: 40000.0,
      lactationNumber: 1,
      pregnancyStatus: "Not Pregnant",
      healthStatus: "Healthy",
      sampleData: false,
      createdAt: past,
    })
  );

  // Filtered query succeeds, unfiltered query fails
  await assertSucceeds(alice.collection("cows").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("cows").get());
  await assertFails(bob.collection("cows").doc("cow_gm001").get());
  await assertFails(bob.collection("cows").where("userId", "==", ALICE_UID).get());
});

test("Farm module collections: milk, vaccinations, health, breeding, calving, feed, expenses, notifications", async () => {
  const past = new Date(Date.now() - 10000);
  await seedAliceFarm(past);
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Milk record
  await assertSucceeds(
    alice.collection("milkRecords").doc("milk_1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowId: "cow_gm001",
      cowCode: "GM001",
      cowName: "Lakshmi",
      recordDate: "2026-11-17",
      morningLitres: 7.5,
      eveningLitres: 6.5,
      totalLitres: 14.0,
      notes: "Good yield",
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(alice.collection("milkRecords").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("milkRecords").get());

  // Vaccination
  await assertSucceeds(
    alice.collection("vaccinations").doc("vac_1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowId: "cow_gm001",
      cowCode: "GM001",
      cowName: "Lakshmi",
      vaccineName: "FMD Booster",
      category: "FMD",
      dateAdministered: "2026-05-20",
      nextDueDate: "2026-11-20",
      veterinarian: "Dr. Patel",
      completed: false,
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    alice.collection("vaccinations").doc("vac_1").update({
      completed: true,
      completedDate: "2026-11-17",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Health record
  await assertSucceeds(
    alice.collection("healthRecords").doc("health_1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowId: "cow_gm001",
      cowCode: "GM001",
      cowName: "Lakshmi",
      recordDate: "2026-11-15",
      symptoms: "Reduced appetite",
      healthProblem: "Mild indigestion",
      recoveryStatus: "Recovering",
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Breeding record
  await assertSucceeds(
    alice.collection("breedingRecords").doc("breed_1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowId: "cow_gm001",
      cowCode: "GM001",
      cowName: "Lakshmi",
      heatDetectionDate: "2026-08-01",
      inseminationDate: "2026-08-02",
      inseminationMethod: "AI",
      bullOrSemenId: "GIR-BULL-42",
      pregnancyExamDate: "2026-10-15",
      pregnancyResult: "Positive",
      expectedCalvingDate: "2027-05-12",
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Calving record
  await assertSucceeds(
    alice.collection("calvingRecords").doc("calv_1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      motherCowId: "cow_gm001",
      motherCowCode: "GM001",
      motherCowName: "Lakshmi",
      calvingDate: "2026-11-10",
      calfName: "Nandi",
      calfGender: "Female",
      calfCode: "GM002",
      birthWeightKg: 24.5,
      birthCondition: "Healthy",
      calfProfileCreated: true,
      calfCowDocId: "cow_gm002",
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Feed record
  await assertSucceeds(
    alice.collection("feedRecords").doc("feed_1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      feedName: "Green Napier Grass",
      category: "Green Fodder",
      quantity: 120.0,
      unit: "kg",
      costInr: 480.0,
      feedingDate: "2026-11-17",
      targetGroup: "All Herd",
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Expense record
  await assertSucceeds(
    alice.collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      expenseDate: "2026-11-17",
      category: "Feed",
      description: "Mineral mixture 25kg bag",
      amountInr: 1650.0,
      paymentMethod: "UPI",
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Notification
  await assertSucceeds(
    alice.collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      title: "Check mineral stock",
      message: "Order mineral mix before next week",
      category: "Reminder",
      dueDate: "2026-11-22",
      readStatus: false,
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user isolation checks
  await assertFails(bob.collection("milkRecords").doc("milk_1").get());
  await assertFails(bob.collection("expenses").doc("exp_1").delete());
  await assertFails(bob.collection("vaccinations").where("userId", "==", ALICE_UID).get());
  await assertFails(
    alice.collection("expenses").doc("exp_future").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      expenseDate: "2026-11-17",
      category: "Feed",
      description: "Tampered future timestamp",
      amountInr: 100.0,
      paymentMethod: "Cash",
      sampleData: false,
      createdAt: new Date(Date.now() + 60000),
    })
  );
});

test("ESP32 sensorReadings: client writes denied, owner reads allowed, server-updated cow stays editable", async () => {
  const past = new Date(Date.now() - 10000);
  await seedAliceFarm(past);
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  // Alice creates GM001 with assignedDeviceId
  await assertSucceeds(
    alice.collection("cows").doc("cow_gm001").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowCode: "GM001",
      name: "Lakshmi",
      breed: "Gir",
      gender: "Female",
      weightKg: 425.0,
      purchasePrice: 68000.0,
      lactationNumber: 2,
      pregnancyStatus: "Not Pregnant",
      healthStatus: "Healthy",
      assignedDeviceId: "GM-ESP32-001",
      sampleData: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Clients must NOT be able to write latestSensorReading or lastSeen directly on /cows
  await assertFails(
    alice.collection("cows").doc("cow_gm001").update({
      lastSeen: past,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Clients (even owner) and unauthenticated callers must NOT write to sensorReadings subcollection
  await assertFails(
    alice.collection("cows").doc("cow_gm001").collection("sensorReadings").doc("r1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowDocId: "cow_gm001",
      cowCode: "GM001",
      deviceId: "GM-ESP32-001",
      temperature: 28.5,
      humidity: 65,
      x: 2048,
      y: 2010,
      z: 2200,
      activityScore: 32,
      activityStatus: "NORMAL",
      recordedAt: past,
    })
  );
  await assertFails(
    unauth.collection("cows").doc("cow_gm001").collection("sensorReadings").doc("r1").set({
      deviceId: "GM-ESP32-001",
      temperature: 28.5,
    })
  );

  // Simulate server-side Firebase Admin SDK write to sensorReadings + cow latestSensorReading/lastSeen
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("cows").doc("cow_gm001").collection("sensorReadings").doc("r1").set({
      userId: ALICE_UID,
      farmId: ALICE_FARM,
      cowDocId: "cow_gm001",
      cowCode: "GM001",
      deviceId: "GM-ESP32-001",
      temperature: 28.5,
      humidity: 65,
      x: 2048,
      y: 2010,
      z: 2200,
      activityScore: 32,
      activityStatus: "NORMAL",
      recordedAt: past,
    });
    await adminDb.collection("cows").doc("cow_gm001").update({
      assignedDeviceId: "GM-ESP32-001",
      lastSeen: past,
      latestSensorReading: {
        deviceId: "GM-ESP32-001",
        temperature: 28.5,
        humidity: 65,
        x: 2048,
        y: 2010,
        z: 2200,
        activityScore: 32,
        activityStatus: "NORMAL",
        recordedAt: past,
      },
    });
  });

  // Owner Alice can read her cow's sensorReadings (both filtered and ordered); Bob and unauthenticated users cannot
  await assertSucceeds(
    alice.collection("cows").doc("cow_gm001").collection("sensorReadings").where("userId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    alice.collection("cows").doc("cow_gm001").collection("sensorReadings").orderBy("recordedAt", "desc").limit(48).get()
  );
  await assertFails(
    bob.collection("cows").doc("cow_gm001").collection("sensorReadings").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(
    bob.collection("cows").doc("cow_gm001").collection("sensorReadings").orderBy("recordedAt", "desc").limit(48).get()
  );
  await assertFails(
    unauth.collection("cows").doc("cow_gm001").collection("sensorReadings").get()
  );

  // Owner Alice cannot delete or update server-written sensor readings
  await assertFails(
    alice.collection("cows").doc("cow_gm001").collection("sensorReadings").doc("r1").delete()
  );

  // Subsequent farmer edit on cow_gm001 still succeeds even with server-managed latestSensorReading/lastSeen present
  await assertSucceeds(
    alice.collection("cows").doc("cow_gm001").update({
      notes: "Checked collar strap",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

