# Google Play Store Listing — PlaceVerify

## App Identity
- **App Title (<= 30 chars):** PlaceVerify: Campus Jobs
- **Package Name:** `com.aistudio.placeverify.pvxmpz`
- **Category:** Education / Productivity
- **Content Rating:** Everyone

---

## Short Description (<= 80 chars)
Verify campus placement notices with AI, track deadlines & check eligibility.

---

## Full Description (<= 4000 chars)
Stop missing campus placement deadlines buried in noisy chat groups and forwarded PDFs. **PlaceVerify** turns messy placement circulars, screenshots, PDFs, and text forwards into clean, structured, moderator-verified opportunities tailored to your academic profile.

### Key Features

- **AI-Powered Notice Extraction:** Snap a photo, pick a gallery screenshot, upload a PDF/DOCX circular, or paste a forwarded placement message. PlaceVerify extracts the company name, role, CTC package, eligible branches, minimum CGPA, selection stages, and application link in seconds.
- **Confidence-Guided Review:** Fields with lower extraction confidence or suspicious domains are automatically highlighted in amber so you can verify every detail before submitting.
- **Instant Eligibility Matching:** Set your engineering branch, graduation year, and CGPA once. Every opportunity displays a real-time **Eligible** or **Check Criteria** badge so you know immediately where you stand.
- **Human Moderator Verification:** Submissions enter a `PENDING` queue and are reviewed by verified placement coordinators before going live with the **Verified Notice** badge.
- **Smart Deadline Reminders:** Save opportunities to your personal tracker with customizable 72-hour and 24-hour deadline alerts.
- **Offline-First Access:** Browse previously loaded verified drives and your saved bookmarks seamlessly even on spotty campus Wi-Fi.

### Privacy & Trust
PlaceVerify uses Google Sign-In for secure authentication and never sells student data. You can export or permanently delete your account and all associated data anytime inside the app (**Profile -> Delete Account & Data**) or via our web portal.

---

## Data Safety Section Declarations

| Data Type | Collected | Shared | Purpose |User Deletable |
| :--- | :--- | :--- | :--- | :--- |
| Name & Email Address | Yes | No | Account authentication via Google Sign-In | Yes (In-app & Web) |
| Academic Profile (Branch, Year, CGPA) | Yes (Optional) | No | In-app eligibility calculation | Yes |
| Uploaded Placement Notices (Images/PDF/Text) | Yes | No | AI structured extraction & community moderation | Yes |
| Device Push Token (FCM) | Yes (Opt-in) | No | 72h & 24h application deadline reminders | Yes |

- **Encryption in transit:** Yes (All Firebase & HTTPS traffic uses TLS).
- **Account deletion URL:** `https://<project-id>.web.app/delete-account`
- **Privacy Policy URL:** `https://<project-id>.web.app/privacy-policy`
