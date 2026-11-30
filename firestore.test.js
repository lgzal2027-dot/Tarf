const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_uid_456";
const BOB_EMAIL = "bob@example.com";
const ADMIN_UID = "admin_uid_999";
const ADMIN_EMAIL = "admin@example.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, email, emailVerified, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    uid,
    displayName: "أحمد العتيبي",
    email,
    emailVerified,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validHeaderPayload(adminUid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    titleText: "تعارف",
    presetId: "glass",
    fontFamily: "cairo",
    fontWeight: 800,
    fontSizeSp: 18,
    textColorHex: "#FFFFFF",
    textAlpha: 1.0,
    textShadowEnabled: false,
    textShadowColorHex: "#000000",
    textShadowBlur: 4,
    textShadowOffsetX: 0,
    textShadowOffsetY: 2,
    textStrokeEnabled: false,
    textStrokeColorHex: "#00E5FF",
    textStrokeWidth: 1.5,
    textLetterSpacing: 0,
    titleAlignment: "start",
    backgroundColorHex: "#12182D",
    useGradient: false,
    gradientStartHex: "#1B123B",
    gradientEndHex: "#0B243A",
    gradientDirection: "horizontal",
    backgroundAlpha: 0.85,
    glassEffectEnabled: true,
    cornerRadiusDp: 16,
    borderColorHex: "#3A4B7C",
    borderWidthDp: 1,
    elevationDp: 10,
    glowColorHex: "#00E5FF",
    glowIntensity: 0.45,
    minHeightDp: 60,
    paddingHorizontalDp: 14,
    paddingVerticalDp: 10,
    version: 1,
    updatedAt: now,
    updatedByUid: adminUid,
    ...overrides,
  };
}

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

test("1. Unauthenticated user: cannot read, list, create, update, or delete any user document", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, ALICE_EMAIL, true));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc("guest_1")
      .set(validProfilePayload("guest_1", "guest@example.com", false))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).delete());
});

test("2. Authenticated owner: valid create (unverified), get, update displayName, and verified sync succeed", async () => {
  const aliceUnverifiedDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: false })
    .firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceUnverifiedDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, false, {
        createdAt: created,
        updatedAt: created,
      })
    )
  );

  await assertSucceeds(aliceUnverifiedDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceUnverifiedDb.collection("users").doc(ALICE_UID).update({
      displayName: "أحمد المحدّث",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const aliceVerifiedDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    aliceVerifiedDb.collection("users").doc(ALICE_UID).update({
      email: ALICE_EMAIL,
      emailVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("3. Anti-forgery: rejects forging emailVerified=true or spoofing another email", async () => {
  const aliceUnverifiedDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: false })
    .firestore();
  const created = new Date(Date.now() - 10000);

  await assertFails(
    aliceUnverifiedDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, true, {
        createdAt: created,
        updatedAt: created,
      })
    )
  );

  await assertFails(
    aliceUnverifiedDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, "spoofed@example.com", false, {
        createdAt: created,
        updatedAt: created,
      })
    )
  );

  await assertSucceeds(
    aliceUnverifiedDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, false, {
        createdAt: created,
        updatedAt: created,
      })
    )
  );

  await assertFails(
    aliceUnverifiedDb.collection("users").doc(ALICE_UID).update({
      emailVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceUnverifiedDb.collection("users").doc(ALICE_UID).update({
      email: BOB_EMAIL,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("4. Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's profile", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .set(validProfilePayload(BOB_UID, BOB_EMAIL, true));
  });

  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true })
    .firestore();

  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .set(validProfilePayload(BOB_UID, BOB_EMAIL, true))
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
});

test("5. Privilege escalation, immutable fields, and deletion policy enforcement on users", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true })
    .firestore();

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, true, { isAdmin: true })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, true, { role: "admin" })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, true, { password: "secret" })
    )
  );

  const created = new Date(Date.now() - 10000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, true, {
        createdAt: created,
        updatedAt: created,
      })
    )
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      uid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("6. Validation bounds & default-deny on all unrelated collections", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true })
    .firestore();

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, true, { displayName: "" })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validProfilePayload(ALICE_UID, ALICE_EMAIL, true, { displayName: "أ".repeat(81) })
    )
  );
  await assertFails(aliceDb.collection("ads").doc("ad_1").set({ title: "blocked" }));
  await assertFails(aliceDb.collection("chats").doc("chat_1").get());
  await assertFails(aliceDb.collection("app_settings").doc("other").get());
});

test("7. Header settings: verified admin (custom claim admin=true) can save draft and publish header", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
      admin: true,
    })
    .firestore();

  // Save draft separately
  await assertSucceeds(
    adminDb
      .collection("app_settings")
      .doc("header_draft")
      .set(validHeaderPayload(ADMIN_UID, { titleText: "تعارف مسودة", presetId: "gradient", useGradient: true }))
  );
  await assertSucceeds(adminDb.collection("app_settings").doc("header_draft").get());

  // Publish header v1
  await assertSucceeds(
    adminDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ADMIN_UID, { titleText: "تعارف بلس", version: 1 }))
  );

  // Update published header v2
  await assertSucceeds(
    adminDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ADMIN_UID, { titleText: "تعارف VIP", version: 2, fontFamily: "tajawal" }))
  );

  // Reject version downgrade on published header
  await assertFails(
    adminDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ADMIN_UID, { titleText: "تعارف قديم", version: 1 }))
  );

  // Reject deleting published header (must reset via versioned publish)
  await assertFails(adminDb.collection("app_settings").doc("header").delete());

  // Admin can delete draft if discarding
  await assertSucceeds(adminDb.collection("app_settings").doc("header_draft").delete());
});

test("8. Header settings: authenticated regular user can read published header, CANNOT read draft or write anything", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ADMIN_UID, { titleText: "تعارف المنشور" }));
    await ctx
      .firestore()
      .collection("app_settings")
      .doc("header_draft")
      .set(validHeaderPayload(ADMIN_UID, { titleText: "مسودة سرية" }));
  });

  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true })
    .firestore();

  // Regular authenticated user CAN read published header
  await assertSucceeds(aliceDb.collection("app_settings").doc("header").get());

  // Regular user CANNOT list app_settings, read draft, or write/modify/delete header or draft
  await assertFails(aliceDb.collection("app_settings").get());
  await assertFails(aliceDb.collection("app_settings").doc("header_draft").get());
  await assertFails(
    aliceDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ALICE_UID, { titleText: "اختراق", version: 2 }))
  );
  await assertFails(
    aliceDb
      .collection("app_settings")
      .doc("header_draft")
      .set(validHeaderPayload(ALICE_UID, { titleText: "مسودة مزورة" }))
  );
  await assertFails(aliceDb.collection("app_settings").doc("header").delete());

  // Unauthenticated user CANNOT read or write app_settings
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("app_settings").doc("header").get());
  await assertFails(unauthDb.collection("app_settings").doc("header_draft").get());
  await assertFails(
    unauthDb.collection("app_settings").doc("header").set(validHeaderPayload(ADMIN_UID))
  );
});

test("9. Header settings: strict schema validation blocks invalid colors, fonts, bounds, and extra fields even for admin", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
      admin: true,
    })
    .firestore();

  // Invalid hex color
  await assertFails(
    adminDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ADMIN_UID, { textColorHex: "not-a-color" }))
  );

  // Invalid font family
  await assertFails(
    adminDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ADMIN_UID, { fontFamily: "comic_sans" }))
  );

  // Title too long (>40 chars)
  await assertFails(
    adminDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ADMIN_UID, { titleText: "أ".repeat(41) }))
  );

  // Extra injected field
  await assertFails(
    adminDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ADMIN_UID, { rawImageUrl: "https://evil.example/img.png" }))
  );

  // Spoofed updatedByUid
  await assertFails(
    adminDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(ALICE_UID))
  );
});

test("10. Bootstrap admin email lgzal2027@gmail.com: allowed when email_verified=true, denied when unverified", async () => {
  const OWNER_UID = "owner_uid_lgzal";
  const OWNER_EMAIL = "lgzal2027@gmail.com";

  // Verified lgzal2027@gmail.com CAN save draft and publish header
  const verifiedOwnerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    verifiedOwnerDb
      .collection("app_settings")
      .doc("header_draft")
      .set(validHeaderPayload(OWNER_UID, { titleText: "مسودة الأدمن" }))
  );
  await assertSucceeds(
    verifiedOwnerDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload(OWNER_UID, { titleText: "تعارف الرسمي", version: 1 }))
  );

  // Unverified lgzal2027@gmail.com MUST BE DENIED (anti-spoofing protection)
  const unverifiedOwnerDb = testEnv
    .authenticatedContext("unverified_owner_uid", { email: OWNER_EMAIL, email_verified: false })
    .firestore();

  await assertFails(unverifiedOwnerDb.collection("app_settings").doc("header_draft").get());
  await assertFails(
    unverifiedOwnerDb
      .collection("app_settings")
      .doc("header")
      .set(validHeaderPayload("unverified_owner_uid", { titleText: "تزوير", version: 2 }))
  );
});

function validAppDesignPayload(settingKey, adminUid, isPublished, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    settingKey,
    isPublished,
    configJson: JSON.stringify({ titleText: "تعارف", version: 1 }),
    version: 1,
    updatedByUid: adminUid,
    updatedAt: now,
    ...overrides,
  };
}

test("11. app_design_settings: unauthenticated blocked, regular user can only get published keys (no list/drafts/writes)", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("app_design_settings")
      .doc("header")
      .set(validAppDesignPayload("header", ADMIN_UID, true));
    await db
      .collection("app_design_settings")
      .doc("ticker")
      .set(validAppDesignPayload("ticker", ADMIN_UID, true));
    await db
      .collection("app_design_settings")
      .doc("card_policy")
      .set(validAppDesignPayload("card_policy", ADMIN_UID, true));
    await db
      .collection("app_design_settings")
      .doc("header_draft")
      .set(validAppDesignPayload("header_draft", ADMIN_UID, false));
  });

  // Unauthenticated denied everything
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("app_design_settings").doc("header").get());
  await assertFails(unauthDb.collection("app_design_settings").get());

  // Regular authenticated user can get published keys, cannot get drafts/previous, cannot list, cannot write
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(aliceDb.collection("app_design_settings").doc("header").get());
  await assertSucceeds(aliceDb.collection("app_design_settings").doc("ticker").get());
  await assertSucceeds(aliceDb.collection("app_design_settings").doc("card_policy").get());
  await assertFails(aliceDb.collection("app_design_settings").doc("header_draft").get());
  await assertFails(aliceDb.collection("app_design_settings").doc("header_previous").get());
  await assertFails(aliceDb.collection("app_design_settings").get());
  await assertFails(
    aliceDb
      .collection("app_design_settings")
      .doc("header")
      .set(validAppDesignPayload("header", ALICE_UID, true))
  );
});

test("12. app_design_settings: verified admin (claim or lgzal2027@gmail.com) can read/write valid settings; invalid payloads and unknown keys denied", async () => {
  const OWNER_UID = "owner_uid_lgzal";
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, {
      email: "lgzal2027@gmail.com",
      email_verified: true,
    })
    .firestore();

  // Admin can write & read all 7 allowlisted keys
  await assertSucceeds(
    ownerDb
      .collection("app_design_settings")
      .doc("header_draft")
      .set(validAppDesignPayload("header_draft", OWNER_UID, false))
  );
  await assertSucceeds(
    ownerDb
      .collection("app_design_settings")
      .doc("header_previous")
      .set(validAppDesignPayload("header_previous", OWNER_UID, false))
  );
  await assertSucceeds(
    ownerDb
      .collection("app_design_settings")
      .doc("header")
      .set(validAppDesignPayload("header", OWNER_UID, true, { version: 2 }))
  );
  await assertSucceeds(
    ownerDb
      .collection("app_design_settings")
      .doc("ticker_draft")
      .set(validAppDesignPayload("ticker_draft", OWNER_UID, false))
  );
  await assertSucceeds(
    ownerDb
      .collection("app_design_settings")
      .doc("ticker")
      .set(validAppDesignPayload("ticker", OWNER_UID, true))
  );
  await assertSucceeds(
    ownerDb
      .collection("app_design_settings")
      .doc("card_policy")
      .set(validAppDesignPayload("card_policy", OWNER_UID, true))
  );
  await assertSucceeds(ownerDb.collection("app_design_settings").doc("header_draft").get());
  await assertSucceeds(ownerDb.collection("app_design_settings").doc("header_draft").delete());

  // Cannot delete published keys
  await assertFails(ownerDb.collection("app_design_settings").doc("header").delete());

  // Unknown key denied
  await assertFails(
    ownerDb
      .collection("app_design_settings")
      .doc("arbitrary_key")
      .set(validAppDesignPayload("arbitrary_key", OWNER_UID, true))
  );

  // Mismatched isPublished denied
  await assertFails(
    ownerDb
      .collection("app_design_settings")
      .doc("header")
      .set(validAppDesignPayload("header", OWNER_UID, false))
  );

  // Spoofed updatedByUid denied
  await assertFails(
    ownerDb
      .collection("app_design_settings")
      .doc("header")
      .set(validAppDesignPayload("header", ALICE_UID, true))
  );

  // Future timestamp denied
  await assertFails(
    ownerDb
      .collection("app_design_settings")
      .doc("header")
      .set(validAppDesignPayload("header", OWNER_UID, true, { updatedAt: new Date(Date.now() + 60000) }))
  );

  // Extra injected field denied
  await assertFails(
    ownerDb
      .collection("app_design_settings")
      .doc("header")
      .set(validAppDesignPayload("header", OWNER_UID, true, { extraField: "evil" }))
  );
});
