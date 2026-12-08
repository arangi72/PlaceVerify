# PlaceVerify — AI-Powered Campus Placement Notice Verification

**PlaceVerify** is a production-grade Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, and the **Firebase Free/Spark & AI Logic ecosystem**. It helps college students and Training & Placement (T&P) coordinators extract structured placement drive details from unstructured screenshots, PDFs, DOCX files, and forwarded messages using **Gemini via Firebase AI Logic**, match eligibility against student academic profiles, and verify authentic opportunities.

---

## Architecture & Tech Stack

- **UI Layer**: 100% Jetpack Compose (Material 3), adaptive light/dark theme (`#1E40AF` Trust Indigo, `#0D9488` Verification Teal, `#16A34A` Verified Emerald), Edge-to-Edge insets, and custom Canvas illustrations.
- **Presentation Layer**: MVVM with `StateFlow`, `collectAsStateWithLifecycle`, and explicit state machines (`UploadUiState`: `Idle -> PickSource -> Preview -> Analyzing -> Review -> Submitting -> Success` + `Error` / `NotANotice`).
- **AI Layer**: Firebase AI Logic (`com.google.firebase:firebase-ai`) using `Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(...)` with strict JSON Schema output (`NoticeSchema`) and deterministic post-validation (`NoticeValidator`).
- **Data & Firebase Layer**:
  - **Authentication**: Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` with automatic fallback to `GetGoogleIdOption`).
  - **Cloud Firestore**: Offline-persistent real-time streams for `opportunities`, `users/{uid}`, `users/{uid}/saved`, `reports`, and `feedback`.
  - **Firebase Storage**: Private per-user notice attachments under `notices/{uid}/{fileName}` with 10 MB size and MIME-type enforcement.
  - **Firebase App Check**: Debug provider in debug builds (supports CI `FIREBASE_APPCHECK_DEBUG_TOKEN`) and Play Integrity / reCAPTCHA Enterprise support.
  - **Firebase Remote Config**: Dynamic feature flags (`ai_model_name`, `max_upload_mb`, `confidence_highlight_threshold`, `maintenance_mode`).
  - **Cloud Functions (2nd Gen, TypeScript)**: `onOpportunityVerified`, `sendDeadlineReminders`, `onReportCreated`, and `deleteAccount`.

---

## Project Structure

```text
├── app/
│   ├── src/main/java/com/example/
│   │   ├── core/common/          # AppResult, DateUtils, NoticeValidator, SearchTokenizer, AppCheckHelper
│   │   ├── core/network/         # ConnectivityObserver (real-time offline banner)
│   │   ├── domain/model/         # Immutable Kotlin domain models & UploadUiState machine
│   │   ├── data/ai/              # NoticePrompt, NoticeSchema, FileTextExtractor, GeminiNoticeAnalyzer
│   │   ├── data/model/           # Firestore DTOs & mappers
│   │   ├── data/repository/      # UserRepository, OpportunityRepository, SavedRepository, etc.
│   │   ├── data/messaging/       # FCM service & local deadline NotificationHelper
│   │   ├── feature/              # Auth, Home, Search, Detail, Upload, Saved, Profile & Admin screens
│   │   └── ui/                   # Material 3 Theme, Typography, Colors & SharedComponents
│   └── src/test/java/com/example/# Unit tests, Compose Robolectric UI tests, & Emulator Rules tests
├── functions/                    # 2nd-Gen Firebase Cloud Functions (TypeScript)
├── hosting/                      # Privacy Policy & Account Deletion web pages
├── rules-tests/                  # Node.js @firebase/rules-unit-testing test suite
├── scripts/                      # Admin claim management (set-admin.js) & Firestore seeder (seed.js)
├── firestore.rules               # Zero-trust Firestore security rules
├── storage.rules                 # Zero-trust Cloud Storage security rules
├── firestore.indexes.json        # Composite indexes for filtered queries & collectionGroup reminders
└── remoteconfig.template.json    # Default Remote Config template
```

---

## Local Setup & Commands

### 1. Android Build & Unit Tests
```bash
# Run unit & Robolectric tests
gradle :app:testDebugUnitTest

# Run Firestore Emulator-backed Kotlin Repository Rule tests
gradle :app:testDebugUnitTest --tests '*Rule*'
```

### 2. Firestore Security Rules Tests (Node.js)
```bash
firebase emulators:exec --only firestore,auth --project demo-no-project "node --test firestore.test.js"
```

### 3. Granting Moderator / Admin Access
Moderators are identified via the `{ admin: true }` custom claim on their Firebase Auth account:
```bash
GOOGLE_APPLICATION_CREDENTIALS=./serviceAccountKey.json node scripts/set-admin.js tpo@college.edu
```

### 4. Seeding Initial Verified Opportunities
```bash
GOOGLE_APPLICATION_CREDENTIALS=./serviceAccountKey.json node scripts/seed.js
```

### 5. Deploying Firebase Backend
```bash
firebase deploy --only firestore:rules,firestore:indexes,storage,functions,hosting,remoteconfig
```
