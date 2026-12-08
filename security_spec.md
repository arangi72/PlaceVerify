# PlaceVerify Firestore Security Specification

## 1. Data Invariants

1. **Zero Public Access**: Every read and write requires `request.auth != null`.
2. **User Profile & Subcollection Privacy (`users/{uid}`)**:
   - Only `request.auth.uid == uid` can read or write `/users/{uid}`, `/users/{uid}/devices/{token}`, and `/users/{uid}/saved/{opportunityId}`.
   - Users cannot inject privilege fields (`admin`, `role`, `isAdmin`) into their user document (`hasOnly` key allowlist).
   - `createdAt` is immutable on update; `createdAt` and `updatedAt` must be server timestamps (`<= request.time`).
3. **Opportunity Trust & Moderation (`opportunities/{opportunityId}`)**:
   - Read (`get` / `list`) is restricted to `resource.data.status == 'VERIFIED' || resource.data.createdBy == request.auth.uid || isAdmin()`.
   - Create requires `createdBy == request.auth.uid`, `status == 'PENDING'`, `reportCount == 0`, valid `https://` `applyLink` (if present), and `searchKeywords.size() <= 30`.
   - Non-admin owners can only update their own opportunity while `existing().status == 'PENDING'` and cannot mutate `status`, `createdBy`, `createdAt`, `reportCount`, `verifiedAt`, or `verifiedBy`.
   - Only admins (`isAdmin()`) can transition `status` to `VERIFIED`, `REJECTED`, or `UNDER_REVIEW`.
4. **Deduplicated Reporting (`reports/{reportId}`)**:
   - Create-only by authenticated users where `reporterId == request.auth.uid` and `reportId == incoming().opportunityId + '_' + request.auth.uid`.
   - Reads (`get`, `list`) are restricted to `isAdmin()`. Updates and deletes are forbidden.
5. **Write-Only AI Feedback (`aiFeedback/{feedbackId}`)**:
   - Create-only where `uid == request.auth.uid` and `rating in ['UP', 'DOWN']`. No client reads, updates, or deletes.

## 2. The "Dirty Dozen" Adversarial Payloads

1. **Unauthenticated Feed Scrape**: `unauthenticatedContext().firestore().collection("opportunities").get()` -> Must FAIL.
2. **Cross-User Profile PII Read**: Alice reading `/users/bob_456` -> Must FAIL.
3. **Role/Admin Escalation in Profile ("Shadow Update")**: Alice writing `{"displayName": "Alice", "admin": true}` to `/users/alice_123` -> Must FAIL (`hasOnly` guard).
4. **Self-Verified Opportunity Creation**: Alice creating `/opportunities/opp_1` with `status: "VERIFIED"` -> Must FAIL.
5. **Owner Self-Verification via Update**: Alice updating her `PENDING` opportunity `/opportunities/opp_1` with `status: "VERIFIED"` -> Must FAIL.
6. **Stranger Reading PENDING Opportunity**: Bob reading Alice's `PENDING` `/opportunities/opp_1` -> Must FAIL.
7. **Insecure JavaScript/HTTP Apply Link Injection**: Alice creating an opportunity with `applyLink: "javascript:alert(1)"` or `"http://phish.example.com"` -> Must FAIL.
8. **Keyword Array Denial-of-Wallet**: Alice creating an opportunity with 50 elements in `searchKeywords` -> Must FAIL (`size() <= 30`).
9. **Cross-User Saved Items Read**: Bob listing `/users/alice_123/saved` -> Must FAIL.
10. **Cross-User Device Token Read/Write**: Bob reading or writing `/users/alice_123/devices/tok_1` -> Must FAIL.
11. **Duplicate or Spoofed Report ID**: Alice creating `/reports/random_id` or setting `reporterId: "bob_456"` -> Must FAIL.
12. **Non-Admin Reading Reports or AI Feedback**: Alice reading `/reports/opp_1_bob_456` or `/aiFeedback/fb_1` -> Must FAIL.
