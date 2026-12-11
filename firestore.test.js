const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ARENA_ID = "chauhan_fitness_arena";
const OWNER_UID = "owner_anku_uid";
const OWNER_EMAIL = "kumrisantosh74@gmail.com";
const MANAGER_UID = "manager_kartik_uid";
const MANAGER_EMAIL = "kartik.sharma@example.com";
const MEMBER_UID = "member_rohit_uid";
const MEMBER_EMAIL = "rohit.verma@example.com";
const ATTACKER_UID = "attacker_bob_uid";
const ATTACKER_EMAIL = "bob.attacker@example.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerAuth() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  });
}

function spoofedUnverifiedOwnerAuth() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  });
}

function managerAuth() {
  return testEnv.authenticatedContext(MANAGER_UID, {
    email: MANAGER_EMAIL,
    email_verified: true,
  });
}

function memberAuth() {
  return testEnv.authenticatedContext(MEMBER_UID, {
    email: MEMBER_EMAIL,
    email_verified: true,
  });
}

function attackerAuth() {
  return testEnv.authenticatedContext(ATTACKER_UID, {
    email: ATTACKER_EMAIL,
    email_verified: true,
  });
}

function baseArenaPayload(now) {
  return {
    arenaName: "CHAUHAN FITNESS ARENA",
    ownerUid: OWNER_UID,
    staffUids: [OWNER_UID, MANAGER_UID],
    staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
    managerEmail: MANAGER_EMAIL,
    nextMemberNumber: 5,
    nextReceiptNumber: 6,
    canRegisterMembers: true,
    canUpdateMembers: true,
    canUploadPhotos: true,
    canRecordCashUpi: true,
    canProcessOnlinePayments: true,
    canGenerateReceipts: true,
    canManageAttendance: true,
    canDeactivateMembers: false,
    feeReminderEnabled: true,
    overdueAlertEnabled: true,
    paymentReceiptAlertEnabled: true,
    dailyCollectionSummaryEnabled: true,
    reminderDaysBeforeDue: 5,
    createdAt: now,
    updatedAt: now,
  };
}

function baseMemberPayload(now, overrides = {}) {
  return {
    memberId: "CFA001",
    fullName: "Rohit Verma",
    contactNumber: "9811223344",
    passwordHash: "salt$pbkdf2hashvalue12345",
    registrationDate: Date.now() - 100000,
    planId: "plan_3month",
    planName: "Three-Month Offer",
    planFeeInr: 2500,
    membershipStartDate: Date.now() - 100000,
    lastPaymentDate: Date.now() - 100000,
    nextFeeDueDate: Date.now() + 86400000 * 60,
    deactivated: false,
    notes: "Morning batch",
    memberUid: MEMBER_UID,
    memberEmail: MEMBER_EMAIL,
    ownerUid: OWNER_UID,
    staffUids: [OWNER_UID, MANAGER_UID],
    staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users: denied read and write across all arena collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("arenas").doc(ARENA_ID).get());
  await assertFails(unauthDb.collection("arenas").doc(ARENA_ID).collection("members").get());
  await assertFails(unauthDb.collection("arenas").doc(ARENA_ID).collection("payments").get());
  await assertFails(unauthDb.collection("arenas").doc(ARENA_ID).collection("plans").where("active", "==", true).get());
});

test("Email spoofing test: unverified owner email cannot read or write arena", async () => {
  const past = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("arenas").doc(ARENA_ID).set(baseArenaPayload(past));
  });

  const spoofDb = spoofedUnverifiedOwnerAuth().firestore();
  await assertFails(spoofDb.collection("arenas").doc(ARENA_ID).get());
  await assertFails(spoofDb.collection("arenas").doc(ARENA_ID).collection("members").get());
});

test("Owner bootstrap, plans, staff accounts, and Manager RBAC queries succeed", async () => {
  const past = new Date(Date.now() - 2000);
  const ownerDb = ownerAuth().firestore();

  await assertSucceeds(ownerDb.collection("arenas").doc(ARENA_ID).set(baseArenaPayload(past)));

  await assertSucceeds(
    ownerDb.collection("arenas").doc(ARENA_ID).collection("plans").doc("plan_monthly").set({
      name: "Monthly Membership",
      durationMonths: 1,
      feeInr: 900,
      description: "Full gym access",
      active: true,
      featured: false,
      ownerUid: OWNER_UID,
      staffUids: [OWNER_UID, MANAGER_UID],
      staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    ownerDb.collection("arenas").doc(ARENA_ID).collection("staff_accounts").doc("MANAGER").set({
      staffKey: "MANAGER",
      fullName: "Kartik Sharma",
      username: "kartik.sharma",
      pinHash: "salt$hashvalue8001",
      defaultPin: true,
      ownerUid: OWNER_UID,
      staffUids: [OWNER_UID, MANAGER_UID],
      staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    ownerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").set(baseMemberPayload(past))
  );

  // Manager can query staff-scoped members and plans, and increment counters, but CANNOT edit permissions or plans
  const managerDb = managerAuth().firestore();
  await assertSucceeds(
    managerDb.collection("arenas").doc(ARENA_ID).collection("members")
      .where("staffEmails", "array-contains", MANAGER_EMAIL).get()
  );
  await assertSucceeds(
    managerDb.collection("arenas").doc(ARENA_ID).update({
      nextMemberNumber: 6,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    managerDb.collection("arenas").doc(ARENA_ID).update({
      canDeactivateMembers: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    managerDb.collection("arenas").doc(ARENA_ID).collection("plans").doc("plan_monthly").update({
      feeInr: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Manager cannot read audit logs
  await assertFails(
    managerDb.collection("arenas").doc(ARENA_ID).collection("audit_logs").get()
  );
});

test("Member PII isolation & field-level restrictions: member edits own name/phone/photo only and cannot alter payments or plan/due dates", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("arenas").doc(ARENA_ID).set(baseArenaPayload(past));
    await db.collection("arenas").doc(ARENA_ID).collection("plans").doc("plan_monthly").set({
      name: "Monthly Membership",
      durationMonths: 1,
      feeInr: 900,
      description: "Full gym access",
      active: true,
      featured: false,
      ownerUid: OWNER_UID,
      staffUids: [OWNER_UID, MANAGER_UID],
      staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").set(baseMemberPayload(past));
    await db.collection("arenas").doc(ARENA_ID).collection("payments").doc("CFA-RCP-202612-0001").set({
      receiptNumber: "CFA-RCP-202612-0001",
      memberId: "CFA001",
      memberName: "Rohit Verma",
      planId: "plan_3month",
      planName: "Three-Month Offer",
      amountInr: 2500,
      paymentMethod: "UPI",
      paymentStatus: "PAID",
      transactionRef: "UPI-112233",
      paymentDate: Date.now() - 50000,
      periodStartDate: Date.now() - 50000,
      periodEndDate: Date.now() + 86400000 * 60,
      recordedByRole: "OWNER",
      recordedByName: "Mr. Anku Chauhan",
      notes: "Paid",
      memberUid: MEMBER_UID,
      memberEmail: MEMBER_EMAIL,
      ownerUid: OWNER_UID,
      staffUids: [OWNER_UID, MANAGER_UID],
      staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
      createdAt: past,
    });
  });

  const memberDb = memberAuth().firestore();

  // Member can query own profile, own payments, and active plans
  await assertSucceeds(
    memberDb.collection("arenas").doc(ARENA_ID).collection("members")
      .where("memberUid", "==", MEMBER_UID).get()
  );
  await assertSucceeds(
    memberDb.collection("arenas").doc(ARENA_ID).collection("payments")
      .where("memberUid", "==", MEMBER_UID).get()
  );
  await assertSucceeds(
    memberDb.collection("arenas").doc(ARENA_ID).collection("plans")
      .where("active", "==", true).get()
  );

  // Member CANNOT run unfiltered list queries or read staff accounts
  await assertFails(memberDb.collection("arenas").doc(ARENA_ID).collection("members").get());
  await assertFails(memberDb.collection("arenas").doc(ARENA_ID).collection("payments").get());
  await assertFails(memberDb.collection("arenas").doc(ARENA_ID).collection("staff_accounts").get());

  // Member CAN update personal fullName and contactNumber
  await assertSucceeds(
    memberDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").update({
      fullName: "Rohit Kumar Verma",
      contactNumber: "9811223355",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Member CANNOT modify plan, fee, nextFeeDueDate, or deactivated flag
  await assertFails(
    memberDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").update({
      nextFeeDueDate: Date.now() + 86400000 * 365,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    memberDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").update({
      deactivated: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Member CANNOT modify or delete immutable payment receipts
  await assertFails(
    memberDb.collection("arenas").doc(ARENA_ID).collection("payments").doc("CFA-RCP-202612-0001").update({
      amountInr: 1,
    })
  );

  // Attacker CANNOT read or write another member's PII or receipts
  const attackerDb = attackerAuth().firestore();
  await assertFails(attackerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").get());
  await assertFails(attackerDb.collection("arenas").doc(ARENA_ID).collection("payments").doc("CFA-RCP-202612-0001").get());
  await assertFails(
    attackerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").update({
      fullName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Red team: shadow ghost fields, future timestamps, and self-registration atomic batch", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("arenas").doc(ARENA_ID).set(baseArenaPayload(past));
  });

  const ownerDb = ownerAuth().firestore();

  // Ghost field rejected
  await assertFails(
    ownerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA002").set({
      ...baseMemberPayload(past, { memberId: "CFA002", memberUid: "", memberEmail: "" }),
      ghostAdminFlag: true,
    })
  );

  // Future timestamp rejected
  await assertFails(
    ownerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA002").set(
      baseMemberPayload(new Date(Date.now() + 60000), { memberId: "CFA002", memberUid: "", memberEmail: "" })
    )
  );

  // Member self-registration in batch (member + initial payment) succeeds
  const attackerDb = attackerAuth().firestore();
  const batch = attackerDb.batch();
  const memberRef = attackerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA005");
  const paymentRef = attackerDb.collection("arenas").doc(ARENA_ID).collection("payments").doc("CFA-RCP-202612-0006");
  batch.set(
    memberRef,
    baseMemberPayload(past, {
      memberId: "CFA005",
      fullName: "Bob Singh",
      contactNumber: "9899887766",
      memberUid: ATTACKER_UID,
      memberEmail: ATTACKER_EMAIL,
    })
  );
  batch.set(paymentRef, {
    receiptNumber: "CFA-RCP-202612-0006",
    memberId: "CFA005",
    memberName: "Bob Singh",
    planId: "plan_monthly",
    planName: "Monthly Membership",
    amountInr: 900,
    paymentMethod: "UPI",
    paymentStatus: "PAID",
    transactionRef: "UPI-555666",
    paymentDate: Date.now() - 1000,
    periodStartDate: Date.now() - 1000,
    periodEndDate: Date.now() + 86400000 * 30,
    recordedByRole: "MEMBER",
    recordedByName: "Bob Singh",
    notes: "Self registration",
    memberUid: ATTACKER_UID,
    memberEmail: ATTACKER_EMAIL,
    ownerUid: OWNER_UID,
    staffUids: [OWNER_UID, MANAGER_UID],
    staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
    createdAt: past,
  });
  await assertSucceeds(batch.commit());
});

test("Multi-device batch payment renewal, direct expiry update, Owner-only deletion, and payment ACL sync", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("arenas").doc(ARENA_ID).set(baseArenaPayload(past));
    await db.collection("arenas").doc(ARENA_ID).collection("plans").doc("plan_monthly").set({
      name: "Monthly Membership",
      durationMonths: 1,
      feeInr: 900,
      description: "Full gym access",
      active: true,
      featured: false,
      ownerUid: OWNER_UID,
      staffUids: [OWNER_UID, MANAGER_UID],
      staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").set(baseMemberPayload(past));
    await db.collection("arenas").doc(ARENA_ID).collection("attendance").doc("CFA001_2026-12-10").set({
      memberId: "CFA001",
      memberName: "Rohit Verma",
      dateKey: "2026-12-10",
      checkInTime: Date.now() - 3600000,
      markedByName: "Kartik Sharma",
      memberUid: MEMBER_UID,
      memberEmail: MEMBER_EMAIL,
      ownerUid: OWNER_UID,
      staffUids: [OWNER_UID, MANAGER_UID],
      staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
      createdAt: past,
      updatedAt: past,
    });
  });

  const ownerDb = ownerAuth().firestore();
  const managerDb = managerAuth().firestore();
  const memberDb = memberAuth().firestore();

  // Manager records payment + extends member nextFeeDueDate atomically via batch (Mobile B)
  const renewalBatch = managerDb.batch();
  const newDue = Date.now() + 86400000 * 90;
  renewalBatch.set(
    managerDb.collection("arenas").doc(ARENA_ID).collection("payments").doc("CFA-RCP-202612-0010"),
    {
      receiptNumber: "CFA-RCP-202612-0010",
      memberId: "CFA001",
      memberName: "Rohit Verma",
      planId: "plan_monthly",
      planName: "Monthly Membership",
      amountInr: 900,
      paymentMethod: "CASH",
      paymentStatus: "PAID",
      transactionRef: "CASH-10",
      paymentDate: Date.now() - 1000,
      periodStartDate: Date.now() - 1000,
      periodEndDate: newDue,
      recordedByRole: "MANAGER",
      recordedByName: "Kartik Sharma",
      notes: "Renewed",
      memberUid: MEMBER_UID,
      memberEmail: MEMBER_EMAIL,
      ownerUid: OWNER_UID,
      staffUids: [OWNER_UID, MANAGER_UID],
      staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
      createdAt: past,
    }
  );
  renewalBatch.update(
    managerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001"),
    {
      nextFeeDueDate: newDue,
      lastPaymentDate: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 400),
    }
  );
  await assertSucceeds(renewalBatch.commit());

  // Owner can sync staffEmails ACL on payment without modifying financial fields
  await assertSucceeds(
    ownerDb.collection("arenas").doc(ARENA_ID).collection("payments").doc("CFA-RCP-202612-0010").update({
      staffEmails: [OWNER_EMAIL, MANAGER_EMAIL],
      ownerUid: OWNER_UID,
      staffUids: [OWNER_UID, MANAGER_UID],
    })
  );
  // Owner CANNOT alter financial amountInr on payment
  await assertFails(
    ownerDb.collection("arenas").doc(ARENA_ID).collection("payments").doc("CFA-RCP-202612-0010").update({
      amountInr: 100,
    })
  );

  // Manager & Member CANNOT delete members, plans, attendance, or payments
  await assertFails(managerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").delete());
  await assertFails(memberDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").delete());
  await assertFails(managerDb.collection("arenas").doc(ARENA_ID).collection("plans").doc("plan_monthly").delete());
  await assertFails(managerDb.collection("arenas").doc(ARENA_ID).collection("attendance").doc("CFA001_2026-12-10").delete());
  await assertFails(ownerDb.collection("arenas").doc(ARENA_ID).collection("payments").doc("CFA-RCP-202612-0010").delete());

  // Owner CAN delete attendance, plan, and member (synced to other devices via REMOVED snapshot)
  await assertSucceeds(ownerDb.collection("arenas").doc(ARENA_ID).collection("attendance").doc("CFA001_2026-12-10").delete());
  await assertSucceeds(ownerDb.collection("arenas").doc(ARENA_ID).collection("plans").doc("plan_monthly").delete());
  await assertSucceeds(ownerDb.collection("arenas").doc(ARENA_ID).collection("members").doc("CFA001").delete());
});

