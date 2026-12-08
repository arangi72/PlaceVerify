import * as admin from "firebase-admin";
import { onDocumentUpdated, onDocumentCreated } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";

admin.initializeApp();

const db = admin.firestore();
const messaging = admin.messaging();

/**
 * 1. onOpportunityVerified
 * Triggered when an opportunity document transitions to status === "VERIFIED".
 * Sends FCM notification to "verified_opportunities" topic and branch-specific topics.
 */
export const onOpportunityVerified = onDocumentUpdated(
  "opportunities/{oppId}",
  async (event) => {
    const beforeData = event.data?.before.data();
    const afterData = event.data?.after.data();
    const oppId = event.params.oppId;

    if (!beforeData || !afterData) {
      return;
    }

    if (beforeData.status === "VERIFIED" || afterData.status !== "VERIFIED") {
      return;
    }

    const company = String(afterData.company || "New Company");
    const role = String(afterData.role || "Campus Opportunity");
    const ctcDisplay = String(afterData.ctcDisplay || "Competitive");
    const branches: string[] = Array.isArray(afterData.eligibleBranches)
      ? afterData.eligibleBranches
      : [];

    logger.info(`Opportunity ${oppId} verified: ${company} - ${role}`);

    const basePayload = {
      notification: {
        title: `Verified: ${company} hiring ${role}`,
        body: `Package: ${ctcDisplay}. Tap to check eligibility & apply before the deadline.`
      },
      data: {
        opportunityId: oppId,
        type: "OPPORTUNITY_VERIFIED",
        company,
        role
      }
    };

    try {
      await messaging.send({
        topic: "verified_opportunities",
        ...basePayload
      });

      for (const branch of branches) {
        const sanitizedBranch = branch.replace(/[^a-zA-Z0-9_-]/g, "_").toUpperCase();
        if (sanitizedBranch) {
          await messaging.send({
            topic: `branch_${sanitizedBranch}`,
            ...basePayload
          });
        }
      }
    } catch (err) {
      logger.error("Failed to send verified opportunity FCM notifications", err);
    }
  }
);

/**
 * 2. sendDeadlineReminders
 * Runs every 6 hours to check saved opportunities approaching 72h or 24h deadlines
 * and sends targeted FCM notifications to users with registered fcmTokens.
 */
export const sendDeadlineReminders = onSchedule("every 6 hours", async () => {
  const now = Date.now();
  const in24Hours = now + 24 * 60 * 60 * 1000;
  const in72Hours = now + 72 * 60 * 60 * 1000;

  const upcomingSnap = await db
    .collection("opportunities")
    .where("status", "==", "VERIFIED")
    .where("deadlineEpochMillis", ">", now)
    .where("deadlineEpochMillis", "<=", in72Hours)
    .get();

  if (upcomingSnap.empty) {
    logger.info("No upcoming deadlines within 72 hours.");
    return;
  }

  for (const oppDoc of upcomingSnap.docs) {
    const opp = oppDoc.data();
    const oppId = oppDoc.id;
    const deadlineMillis = Number(opp.deadlineEpochMillis || 0);
    const isUrgent24h = deadlineMillis <= in24Hours;
    const windowTag = isUrgent24h ? "24h" : "72h";

    const savedGroupSnap = await db
      .collectionGroup("saved")
      .where("opportunityId", "==", oppId)
      .get();

    for (const savedDoc of savedGroupSnap.docs) {
      const savedData = savedDoc.data();
      if (isUrgent24h && savedData.remind24h === false) continue;
      if (!isUrgent24h && savedData.remind72h === false) continue;

      const uid = savedData.uid as string | undefined;
      if (!uid) continue;

      const userDoc = await db.collection("users").doc(uid).get();
      const userData = userDoc.data();
      if (!userData || userData.notificationsEnabled === false) continue;

      const tokens: string[] = Array.isArray(userData.fcmTokens) ? userData.fcmTokens : [];
      if (tokens.length === 0) continue;

      for (const token of tokens) {
        try {
          await messaging.send({
            token,
            notification: {
              title: `Deadline in <${windowTag}: ${opp.company}`,
              body: `Don't forget to complete your application for ${opp.role}!`
            },
            data: {
              opportunityId: oppId,
              type: "DEADLINE_REMINDER",
              window: windowTag
            }
          });
        } catch (err) {
          logger.warn(`Failed sending reminder to uid=${uid}`, err);
        }
      }
    }
  }
});

/**
 * 3. onReportCreated
 * Triggered when a user reports an opportunity. Increments reportCount and auto-flags
 * opportunities that reach 5+ open reports for urgent moderator review.
 */
export const onReportCreated = onDocumentCreated(
  "reports/{reportId}",
  async (event) => {
    const reportData = event.data?.data();
    if (!reportData) return;

    const opportunityId = reportData.opportunityId as string | undefined;
    if (!opportunityId) return;

    const oppRef = db.collection("opportunities").doc(opportunityId);

    await db.runTransaction(async (tx) => {
      const oppSnap = await tx.get(oppRef);
      if (!oppSnap.exists) return;

      const currentCount = Number(oppSnap.data()?.reportCount || 0) + 1;
      const updates: Record<string, unknown> = {
        reportCount: currentCount,
        updatedAt: admin.firestore.FieldValue.serverTimestamp()
      };

      if (currentCount >= 5 && oppSnap.data()?.status === "VERIFIED") {
        updates.status = "PENDING";
        updates.rejectionReason = "Auto-queued for re-verification after 5 community reports.";
      }

      tx.update(oppRef, updates);
    });
  }
);

/**
 * 4. deleteAccount
 * Callable function that deletes a user's Firestore profile, saved subcollection,
 * uploaded Storage notice files, and Firebase Authentication account.
 */
export const deleteAccount = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "You must be signed in to delete your account.");
  }

  logger.info(`Deleting account and associated data for uid=${uid}`);

  const savedRef = db.collection("users").doc(uid).collection("saved");
  const savedSnap = await savedRef.get();
  const batch = db.batch();
  for (const doc of savedSnap.docs) {
    batch.delete(doc.ref);
  }
  batch.delete(db.collection("users").doc(uid));
  await batch.commit();

  try {
    const bucket = admin.storage().bucket();
    await bucket.deleteFiles({ prefix: `notices/${uid}/` });
  } catch (err) {
    logger.warn(`Storage cleanup warning for uid=${uid}`, err);
  }

  await admin.auth().deleteUser(uid);
  return { success: true, deletedUid: uid };
});
