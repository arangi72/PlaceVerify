#!/usr/bin/env node
/**
 * scripts/set-admin.js
 * Grants or revokes the `{ admin: true }` custom claim on a Firebase Auth user by email.
 *
 * Usage:
 *   GOOGLE_APPLICATION_CREDENTIALS=./serviceAccountKey.json node scripts/set-admin.js admin@college.edu
 */

const admin = require("firebase-admin");

async function main() {
  const email = process.argv[2];
  const revoke = process.argv.includes("--revoke");

  if (!email) {
    console.error("Usage: node scripts/set-admin.js <email> [--revoke]");
    process.exit(1);
  }

  if (!admin.apps.length) {
    admin.initializeApp({
      credential: admin.credential.applicationDefault()
    });
  }

  const user = await admin.auth().getUserByEmail(email);
  const existingClaims = user.customClaims || {};
  const updatedClaims = {
    ...existingClaims,
    admin: !revoke
  };

  await admin.auth().setCustomUserClaims(user.uid, updatedClaims);
  console.log(
    `Successfully updated custom claims for ${email} (uid=${user.uid}): admin=${!revoke}`
  );
}

main().catch((err) => {
  console.error("Failed to set admin custom claim:", err);
  process.exit(1);
});
