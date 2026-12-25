const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MASTER_UID = "master_admin_uid";
const MASTER_EMAIL = "adham.raida@gmail.com";
const PENDING_UID = "pending_user_uid";
const VIEWER_UID = "viewer_user_uid";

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

function pastDate(msOffset = 1000) {
  return new Date(Date.now() - msOffset);
}

test("Master Admin auto-registers as admin; strangers can only register as pending and cannot self-promote or read camp data", async () => {
  const masterDb = testEnv.authenticatedContext(MASTER_UID, {
    email: MASTER_EMAIL,
    email_verified: true,
  }).firestore();

  const now = pastDate(5000);
  await assertSucceeds(
    masterDb.collection("users").doc(MASTER_UID).set({
      uid: MASTER_UID,
      email: MASTER_EMAIL,
      displayName: "Adham",
      photoUrl: "",
      role: "admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  const pendingDb = testEnv.authenticatedContext(PENDING_UID, {
    email: "helper@example.com",
    email_verified: true,
  }).firestore();

  // Stranger trying to register as admin must FAIL
  await assertFails(
    pendingDb.collection("users").doc(PENDING_UID).set({
      uid: PENDING_UID,
      email: "helper@example.com",
      displayName: "Helper",
      photoUrl: "",
      role: "admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Stranger registering as pending SUCCEEDS
  await assertSucceeds(
    pendingDb.collection("users").doc(PENDING_UID).set({
      uid: PENDING_UID,
      email: "helper@example.com",
      displayName: "Helper",
      photoUrl: "",
      role: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Pending user cannot read families or projects or list users
  await assertFails(pendingDb.collection("families").get());
  await assertFails(pendingDb.collection("projects").get());
  await assertFails(pendingDb.collection("users").get());

  // Spoofed email (email_verified: false) cannot bypass master admin check
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: MASTER_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("families").get());
});

test("Master Admin approves viewer; viewer can read families/projects/entries but cannot write; admin can record Self/Proxy deliveries", async () => {
  const now = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(VIEWER_UID).set({
      uid: VIEWER_UID,
      email: "viewer@example.com",
      displayName: "Viewer",
      photoUrl: "",
      role: "pending",
      createdAt: now,
      updatedAt: now,
    });
  });

  const masterDb = testEnv.authenticatedContext(MASTER_UID, {
    email: MASTER_EMAIL,
    email_verified: true,
  }).firestore();

  // Admin approves viewer
  await assertSucceeds(
    masterDb.collection("users").doc(VIEWER_UID).update({
      role: "viewer",
      updatedAt: pastDate(1000),
    })
  );

  // Admin creates a family
  await assertSucceeds(
    masterDb.collection("families").doc("1").set({
      n: 1,
      name: "ناجي فتحي محمد أبو ريده",
      id: "803433101",
      dob: "1992-03-02",
      sex: "ذكر",
      status: "متزوج",
      wname: "اميرة محمود عطية أبو ريده",
      wid: "400695797",
      wdob: "1995-10-07",
      m: 2,
      f: 2,
      size: 4,
      kids: [{ name: "محمد", id: "439127580", dob: "2018-04-27", sex: "ذكر" }],
      cat: "",
      note: "",
      tel: "598996253",
      tel2: "592875142",
      updatedBy: MASTER_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates a project & entry
  await assertSucceeds(
    masterDb.collection("projects").doc("proj_1").set({
      name: "طرود غذائية - الدورة 1",
      date: "2026-11-26",
      type: "طرود غذائية",
      k: 20,
      roundNumber: 1,
      cycleName: "الدورة 1",
      note: "",
      tg: ["c:امراض مزمنة", "x:انثى"],
      mode: "prio",
      totalBeneficiaries: 1,
      deliveredCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    masterDb.collection("project_entries").doc("proj_1_1").set({
      projectId: "proj_1",
      familyDocId: "1",
      familyN: 1,
      familyName: "ناجي فتحي محمد أبو ريده",
      familyNationalId: "803433101",
      familySize: 4,
      got: false,
      gotAt: "",
      recipientType: "",
      proxyName: "",
      proxyNationalId: "",
      proxyRelation: "",
      aidItem: "طرود غذائية",
      quantity: 1,
      unit: "طرد",
      notes: "",
      addedAt: "2026-11-26",
      updatedAt: now,
    })
  );

  // Delivery with PROXY missing proxyName must FAIL
  await assertFails(
    masterDb.collection("project_entries").doc("proj_1_1").update({
      got: true,
      gotAt: "2026-11-26",
      recipientType: "PROXY",
      proxyName: "",
      deliveredTimestamp: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Valid PROXY delivery SUCCEEDS
  await assertSucceeds(
    masterDb.collection("project_entries").doc("proj_1_1").update({
      got: true,
      gotAt: "2026-11-26",
      recipientType: "PROXY",
      proxyName: "أميرة محمود أبو ريده",
      proxyNationalId: "400695797",
      proxyRelation: "زوجة",
      aidItem: "طرد غذائي",
      quantity: 1,
      unit: "طرد",
      notes: "استلمت بالإنابة",
      deliveredTimestamp: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Viewer can read families, projects, entries
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID, {
    email: "viewer@example.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(viewerDb.collection("families").get());
  await assertSucceeds(viewerDb.collection("projects").get());
  await assertSucceeds(viewerDb.collection("project_entries").get());

  // Viewer CANNOT write or delete
  await assertFails(viewerDb.collection("families").doc("1").update({ note: "hack", updatedAt: pastDate(100) }));
  await assertFails(viewerDb.collection("projects").doc("proj_1").delete());
});

test("Extensible customFields, schemaVersion, and /app_settings preserve backward compatibility and RBAC", async () => {
  const now = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(VIEWER_UID).set({
      uid: VIEWER_UID,
      email: "viewer@example.com",
      displayName: "Viewer",
      photoUrl: "",
      role: "viewer",
      createdAt: now,
      updatedAt: now,
    });
    // Pre-existing v1 family document without schemaVersion or customFields
    await db.collection("families").doc("1").set({
      n: 1,
      name: "أسرة قديمة",
      id: "803433101",
      dob: "1990-01-01",
      sex: "ذكر",
      status: "متزوج",
      wname: "",
      wid: "",
      wdob: "",
      m: 2,
      f: 2,
      size: 4,
      kids: [],
      cat: "",
      note: "",
      tel: "598996253",
      tel2: "",
      updatedBy: MASTER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
  });

  const masterDb = testEnv.authenticatedContext(MASTER_UID, {
    email: MASTER_EMAIL,
    email_verified: true,
  }).firestore();

  const viewerDb = testEnv.authenticatedContext(VIEWER_UID, {
    email: "viewer@example.com",
    email_verified: true,
  }).firestore();

  // Admin can update an existing v1 family to add extensible customFields & schemaVersion without overwriting createdAt
  await assertSucceeds(
    masterDb.collection("families").doc("1").update({
      schemaVersion: 2,
      customFields: { "رقم الخيمة": "B-14", "المنطقة": "الشمال" },
      updatedAt: pastDate(500),
    })
  );

  // Admin can configure /app_settings; viewer can read, cannot write
  await assertSucceeds(
    masterDb.collection("app_settings").doc("camp_modules").set({
      schemaVersion: 2,
      customFamilyKeys: ["رقم الخيمة", "المنطقة"],
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(viewerDb.collection("app_settings").doc("camp_modules").get());
  await assertFails(
    viewerDb.collection("app_settings").doc("camp_modules").update({
      customFamilyKeys: ["hack"],
      updatedAt: pastDate(100),
    })
  );
});

test("Distributor role: can read camp data, record deliveries with own uid, update project deliveredCount, and log audit; cannot edit families/projects or spoof uid", async () => {
  const now = pastDate(10000);
  const DISTRIBUTOR_UID = "distributor_uid_1";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(DISTRIBUTOR_UID).set({
      uid: DISTRIBUTOR_UID,
      email: "dist@example.com",
      displayName: "موزع الميدان",
      photoUrl: "",
      role: "pending",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("families").doc("1").set({
      n: 1,
      name: "أسرة 1",
      id: "803433101",
      dob: "1990-01-01",
      sex: "ذكر",
      status: "متزوج",
      wname: "",
      wid: "",
      wdob: "",
      m: 2,
      f: 2,
      size: 4,
      kids: [],
      cat: "",
      note: "",
      tel: "598996253",
      tel2: "",
      updatedBy: MASTER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("families").doc("2").set({
      n: 2,
      name: "أسرة 2",
      id: "803433102",
      dob: "1988-05-05",
      sex: "ذكر",
      status: "متزوج",
      wname: "",
      wid: "",
      wdob: "",
      m: 3,
      f: 2,
      size: 5,
      kids: [],
      cat: "",
      note: "",
      tel: "598996254",
      tel2: "",
      updatedBy: MASTER_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("projects").doc("proj_coop").set({
      name: "توزيع طرود تعاوني",
      date: "2026-11-27",
      type: "طرود غذائية",
      k: 2,
      roundNumber: 1,
      cycleName: "الدورة 1",
      note: "",
      tg: [],
      mode: "prio",
      totalBeneficiaries: 2,
      deliveredCount: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("project_entries").doc("proj_coop_1").set({
      projectId: "proj_coop",
      familyDocId: "1",
      familyN: 1,
      familyName: "أسرة 1",
      familyNationalId: "803433101",
      familySize: 4,
      got: false,
      gotAt: "",
      recipientType: "",
      proxyName: "",
      proxyNationalId: "",
      proxyRelation: "",
      aidItem: "طرود غذائية",
      quantity: 1,
      unit: "طرد",
      notes: "",
      addedAt: "2026-11-27",
      updatedAt: now,
    });
    await db.collection("project_entries").doc("proj_coop_2").set({
      projectId: "proj_coop",
      familyDocId: "2",
      familyN: 2,
      familyName: "أسرة 2",
      familyNationalId: "803433102",
      familySize: 5,
      got: false,
      gotAt: "",
      recipientType: "",
      proxyName: "",
      proxyNationalId: "",
      proxyRelation: "",
      aidItem: "طرود غذائية",
      quantity: 1,
      unit: "طرد",
      notes: "",
      addedAt: "2026-11-27",
      updatedAt: now,
    });
  });

  const masterDb = testEnv.authenticatedContext(MASTER_UID, {
    email: MASTER_EMAIL,
    email_verified: true,
  }).firestore();

  // Master Admin promotes user to distributor
  await assertSucceeds(
    masterDb.collection("users").doc(DISTRIBUTOR_UID).update({
      role: "distributor",
      updatedAt: pastDate(1000),
    })
  );

  const distDb = testEnv.authenticatedContext(DISTRIBUTOR_UID, {
    email: "dist@example.com",
    email_verified: true,
  }).firestore();

  // Distributor can read families/projects/entries
  await assertSucceeds(distDb.collection("families").get());
  await assertSucceeds(distDb.collection("projects").get());
  await assertSucceeds(distDb.collection("project_entries").get());

  // Distributor CANNOT edit family, project metadata, or delete entries
  await assertFails(
    distDb.collection("families").doc("1").update({ note: "hack", updatedAt: pastDate(500) })
  );
  await assertFails(
    distDb.collection("projects").doc("proj_coop").update({ name: "renamed", updatedAt: pastDate(500) })
  );
  await assertFails(distDb.collection("project_entries").doc("proj_coop_1").delete());

  // Distributor CANNOT spoof another user's deliveredByUid
  await assertFails(
    distDb.collection("project_entries").doc("proj_coop_2").update({
      got: true,
      gotAt: "2026-11-27",
      recipientType: "SELF",
      proxyName: "",
      proxyNationalId: "",
      proxyRelation: "",
      aidItem: "طرود غذائية",
      quantity: 1,
      unit: "طرد",
      notes: "",
      deliveredTimestamp: pastDate(500),
      deliveredByUid: MASTER_UID,
      deliveredByEmail: MASTER_EMAIL,
      deliveredByName: "Spoof",
      updatedAt: pastDate(500),
    })
  );

  // Admin delivers entry 1 & updates deliveredCount -> 1
  await assertSucceeds(
    masterDb.collection("project_entries").doc("proj_coop_1").update({
      got: true,
      gotAt: "2026-11-27",
      recipientType: "SELF",
      proxyName: "",
      proxyNationalId: "",
      proxyRelation: "",
      aidItem: "طرود غذائية",
      quantity: 1,
      unit: "طرد",
      notes: "",
      deliveredTimestamp: pastDate(500),
      deliveredByUid: MASTER_UID,
      deliveredByEmail: MASTER_EMAIL,
      deliveredByName: "أدهم",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    masterDb.collection("projects").doc("proj_coop").update({
      deliveredCount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Distributor simultaneously delivers entry 2 & updates deliveredCount -> 2 + writes audit log
  await assertSucceeds(
    distDb.collection("project_entries").doc("proj_coop_2").update({
      got: true,
      gotAt: "2026-11-27",
      recipientType: "SELF",
      proxyName: "",
      proxyNationalId: "",
      proxyRelation: "",
      aidItem: "طرود غذائية",
      quantity: 1,
      unit: "طرد",
      notes: "",
      deliveredTimestamp: pastDate(400),
      deliveredByUid: DISTRIBUTOR_UID,
      deliveredByEmail: "dist@example.com",
      deliveredByName: "موزع الميدان",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    distDb.collection("projects").doc("proj_coop").update({
      deliveredCount: 2,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    distDb.collection("audit").doc("audit_dist_1").set({
      uid: DISTRIBUTOR_UID,
      email: "dist@example.com",
      action: "تسليم للمستفيد نفسه",
      target: "أسرة 2 · توزيع طرود تعاوني",
      at: pastDate(400),
    })
  );
});

