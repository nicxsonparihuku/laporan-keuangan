const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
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

test("Unauthenticated user: denied across workspace and all subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceRef = unauthDb.collection("users").doc(ALICE_UID);

  await assertFails(aliceRef.get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    aliceRef.set({
      userId: ALICE_UID,
      namaUsaha: "Toko Uji",
      saldoAwal: 0,
      catatanUmum: "",
      operatorName: "Pemilik",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertFails(aliceRef.collection("transactions").get());
  await assertFails(aliceRef.collection("debts").get());
  await assertFails(aliceRef.collection("debt_payments").get());
  await assertFails(aliceRef.collection("categories").get());
  await assertFails(aliceRef.collection("period_notes").get());
  await assertFails(aliceRef.collection("activity_logs").get());
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's workspace", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const aliceRef = db.collection("users").doc(ALICE_UID);
    const ts = pastDate(10000);
    await aliceRef.set({
      userId: ALICE_UID,
      namaUsaha: "Toko Alice",
      saldoAwal: 1000000,
      catatanUmum: "Catatan rahasia",
      operatorName: "Alice",
      createdAt: ts,
      updatedAt: ts,
    });
    await aliceRef.collection("transactions").doc("tx_alice").set({
      userId: ALICE_UID,
      tanggal: "2026-03-10",
      jenis: "Masuk",
      kategori: "Penjualan Produk",
      keterangan: "Penjualan harian",
      metode: "Tunai",
      nominal: 500000,
      oleh: "Alice",
      clientTs: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    });
    await aliceRef.collection("debts").doc("debt_alice").set({
      userId: ALICE_UID,
      tipe: "Piutang",
      pihak: "Toko Melati",
      tanggal: "2026-03-10",
      tempo: "2026-04-10",
      nominal: 1500000,
      keterangan: "Nota #01",
      oleh: "Alice",
      createdAt: ts,
      updatedAt: ts,
    });
    await aliceRef.collection("categories").doc("cat_alice").set({
      userId: ALICE_UID,
      nama: "Penjualan Produk",
      jenis: "Masuk",
      kelompok: "Pendapatan Usaha",
      sortOrder: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = bobDb.collection("users").doc(ALICE_UID);

  await assertFails(aliceRef.get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(aliceRef.update({ namaUsaha: "Dibajak" }));
  await assertFails(aliceRef.delete());
  await assertFails(aliceRef.collection("transactions").get());
  await assertFails(aliceRef.collection("transactions").doc("tx_alice").get());
  await assertFails(aliceRef.collection("transactions").doc("tx_alice").delete());
  await assertFails(aliceRef.collection("debts").get());
  await assertFails(aliceRef.collection("categories").get());
  await assertFails(aliceRef.collection("period_notes").get());
  await assertFails(aliceRef.collection("activity_logs").get());
  await assertFails(
    aliceRef.collection("transactions").doc("tx_bob_inject").set({
      userId: ALICE_UID,
      tanggal: "2026-03-11",
      jenis: "Masuk",
      kategori: "Penjualan Produk",
      keterangan: "Inject",
      metode: "Tunai",
      nominal: 10000,
      oleh: "Bob",
      clientTs: 1700000000000,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User workspace settings & categories: initial seeding, partial update, immutable checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastDate(10000);

  // Batch mirroring FinancialRepository.ensureInitialWorkspace
  const initBatch = aliceDb.batch();
  initBatch.set(userRef, {
    userId: ALICE_UID,
    namaUsaha: "",
    saldoAwal: 0,
    catatanUmum: "",
    operatorName: "Alice",
    createdAt: created,
    updatedAt: created,
  });
  const catRef = userRef.collection("categories").doc("cat_1");
  initBatch.set(catRef, {
    userId: ALICE_UID,
    nama: "Penjualan Produk",
    jenis: "Masuk",
    kelompok: "Pendapatan Usaha",
    sortOrder: 0,
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(initBatch.commit());

  // Mirror repository query: orderBy("sortOrder", "asc")
  await assertSucceeds(
    userRef.collection("categories").orderBy("sortOrder", "asc").get()
  );

  // Mirror FinancialRepository.updateSettings
  await assertSucceeds(
    userRef.update({
      namaUsaha: "Warung Berkah",
      saldoAwal: 2500000,
      catatanUmum: "Fokus efisiensi biaya",
      operatorName: "Alice Pemilik",
      updatedAt: pastDate(1000),
    })
  );

  // Mirror FinancialRepository.updateCategoryGroup
  await assertSucceeds(
    catRef.update({
      kelompok: "Pendapatan Lain",
      updatedAt: pastDate(1000),
    })
  );

  // Reject changing immutable jenis on category update
  await assertFails(
    catRef.update({
      jenis: "Keluar",
      kelompok: "Biaya Operasional",
      updatedAt: pastDate(500),
    })
  );

  // Reject mismatched jenis/kelompok pair on category create
  await assertFails(
    userRef.collection("categories").doc("cat_bad").set({
      userId: ALICE_UID,
      nama: "Salah Kelompok",
      jenis: "Masuk",
      kelompok: "Biaya Operasional",
      sortOrder: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp & listing /users collection
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    userRef.update({
      namaUsaha: "Future",
      updatedAt: futureDate(),
    })
  );
});

test("Cashbook transactions: create, partial update, delete, validation & ghost id rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const txRef = userRef.collection("transactions").doc("tx_1");
  const created = pastDate(10000);

  // Create transaction + activity log (mirrors FinancialRepository.addTransaction)
  const batch = aliceDb.batch();
  batch.set(txRef, {
    userId: ALICE_UID,
    tanggal: "2026-03-15",
    jenis: "Masuk",
    kategori: "Penjualan Produk",
    keterangan: "Penjualan tunai",
    metode: "Tunai",
    nominal: 1250000,
    oleh: "Alice",
    clientTs: 1710000000000,
    createdAt: created,
    updatedAt: created,
  });
  batch.set(userRef.collection("activity_logs").doc("log_1"), {
    userId: ALICE_UID,
    actor: "Alice",
    aksi: "Menambah masuk Rp 1.250.000 — Penjualan tunai",
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(batch.commit());

  // Mirror queries
  await assertSucceeds(userRef.collection("transactions").get());
  await assertSucceeds(
    userRef.collection("activity_logs").orderBy("createdAt", "desc").limit(100).get()
  );

  // Partial update (mirrors FinancialRepository.updateTransaction)
  await assertSucceeds(
    txRef.update({
      tanggal: "2026-03-16",
      jenis: "Masuk",
      kategori: "Penjualan Jasa",
      keterangan: "Penjualan jasa desain",
      metode: "Transfer Bank",
      nominal: 1500000,
      updatedAt: pastDate(1000),
    })
  );

  // Reject @DocumentId ghost 'id' field on create
  await assertFails(
    userRef.collection("transactions").doc("tx_ghost_id").set({
      id: "tx_ghost_id",
      userId: ALICE_UID,
      tanggal: "2026-03-16",
      jenis: "Keluar",
      kategori: "Bahan Baku",
      keterangan: "Tes ghost id",
      metode: "Tunai",
      nominal: 50000,
      oleh: "Alice",
      clientTs: 1710000000001,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject zero nominal & invalid date format
  await assertFails(
    userRef.collection("transactions").doc("tx_zero").set({
      userId: ALICE_UID,
      tanggal: "2026-03-16",
      jenis: "Keluar",
      kategori: "Bahan Baku",
      keterangan: "Nol",
      metode: "Tunai",
      nominal: 0,
      oleh: "Alice",
      clientTs: 1710000000002,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    userRef.collection("transactions").doc("tx_bad_date").set({
      userId: ALICE_UID,
      tanggal: "16-03-2026",
      jenis: "Keluar",
      kategori: "Bahan Baku",
      keterangan: "Tanggal salah",
      metode: "Tunai",
      nominal: 10000,
      oleh: "Alice",
      clientTs: 1710000000003,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject activity_logs mutation (append-only)
  await assertFails(
    userRef.collection("activity_logs").doc("log_1").update({
      aksi: "Diubah",
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(txRef.delete());
});

test("Debts & payments: batch creation, atomic linked cashbook entry, existsAfter guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastDate(10000);

  // Reject orphan debt payment without parent debt doc
  await assertFails(
    userRef.collection("debt_payments").doc("pay_orphan").set({
      userId: ALICE_UID,
      debtId: "missing_debt",
      tanggal: "2026-03-20",
      nominal: 100000,
      catatan: "Orphan",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Sample-data style batch creating debt + initial payment together (existsAfter passes)
  const debtRef = userRef.collection("debts").doc("debt_1");
  const payBatch = aliceDb.batch();
  payBatch.set(debtRef, {
    userId: ALICE_UID,
    tipe: "Piutang",
    pihak: "Toko Melati",
    tanggal: "2026-03-10",
    tempo: "2026-04-10",
    nominal: 3500000,
    keterangan: "Penjualan grosir",
    oleh: "Alice",
    createdAt: created,
    updatedAt: created,
  });
  payBatch.set(userRef.collection("debt_payments").doc("pay_1"), {
    userId: ALICE_UID,
    debtId: "debt_1",
    tanggal: "2026-03-15",
    nominal: 1500000,
    catatan: "DP 1",
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(payBatch.commit());

  // Atomic payment + linked cashbook transaction (mirrors addDebtPayment with recordInCashBook = true)
  const pay2Ref = userRef.collection("debt_payments").doc("pay_2");
  const linkedTxRef = userRef.collection("transactions").doc("tx_linked_2");
  const atomicBatch = aliceDb.batch();
  atomicBatch.set(linkedTxRef, {
    userId: ALICE_UID,
    tanggal: "2026-03-20",
    jenis: "Masuk",
    kategori: "Pelunasan Piutang",
    keterangan: "Pelunasan piutang Toko Melati — Cicilan 2 [otomatis]",
    metode: "Tunai",
    nominal: 1000000,
    oleh: "Alice",
    clientTs: 1710000000500,
    hpId: "debt_1",
    bayarId: "pay_2",
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  });
  atomicBatch.set(pay2Ref, {
    userId: ALICE_UID,
    debtId: "debt_1",
    tanggal: "2026-03-20",
    nominal: 1000000,
    catatan: "Cicilan 2",
    linkedTxId: "tx_linked_2",
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  });
  await assertSucceeds(atomicBatch.commit());

  // Mirror updateDebt clearing optional tempo to empty string ""
  await assertSucceeds(
    debtRef.update({
      tipe: "Piutang",
      pihak: "Toko Melati Jaya",
      tanggal: "2026-03-10",
      tempo: "",
      nominal: 3500000,
      keterangan: "Penjualan grosir update",
      updatedAt: pastDate(1000),
    })
  );

  // Mirror addDebt omitting optional tempo field
  await assertSucceeds(
    userRef.collection("debts").doc("debt_no_tempo").set({
      userId: ALICE_UID,
      tipe: "Hutang",
      pihak: "Supplier Kain",
      tanggal: "2026-03-18",
      nominal: 800000,
      keterangan: "Tanpa jatuh tempo",
      oleh: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject updating immutable debt_payments
  await assertFails(
    pay2Ref.update({
      nominal: 500000,
      updatedAt: pastDate(500),
    })
  );

  // Delete payment + linked tx
  const delBatch = aliceDb.batch();
  delBatch.delete(pay2Ref);
  delBatch.delete(linkedTxRef);
  await assertSucceeds(delBatch.commit());
});

test("Period notes: create, update, list, delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const noteRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("period_notes")
    .doc("bulanan_2026-03");
  const created = pastDate(8000);

  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      content: "Penjualan bulan ini meningkat",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    noteRef.update({
      content: "Penjualan bulan ini meningkat 15%",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("period_notes").get()
  );
  await assertSucceeds(noteRef.delete());
});
