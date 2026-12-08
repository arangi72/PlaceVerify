#!/usr/bin/env node
/**
 * scripts/seed.js
 * Seeds verified campus placement opportunities into Firestore.
 */

const { initializeTestEnvironment } = require("@firebase/rules-unit-testing");

const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const port = parseInt(portStr, 10);
const projectId = process.env.GCP_PROJECT || "demo-no-project";

function generateKeywords(companyName, role, location) {
  const combined = [companyName, role, location].filter(Boolean).join(" ");
  const words = combined
    .toLowerCase()
    .split(/[^a-z0-9+#.]+/)
    .map((w) => w.trim().replace(/^\.+|\.+$/g, ""))
    .filter((w) => w.length >= 2);

  const result = new Set();
  const companyLower = companyName.trim().toLowerCase();
  if (companyLower.length >= 2) result.add(companyLower);
  for (const word of words) {
    if (result.size >= 30) break;
    result.add(word);
    if (word.length >= 4 && result.size < 30) result.add(word.substring(0, 3));
    if (word.length >= 5 && result.size < 30) result.add(word.substring(0, 4));
  }
  return Array.from(result).slice(0, 30);
}

async function seed() {
  const testEnv = await initializeTestEnvironment({
    projectId,
    firestore: { host, port }
  });

  const now = Date.now();
  const dayMs = 24 * 60 * 60 * 1000;

  const samples = [
    {
      id: "seed_atlassian_sde_2027",
      companyName: "Atlassian",
      companyNameLower: "atlassian",
      role: "Software Engineer (Campus 2027)",
      jobType: "FULL_TIME",
      eligibilityText: "B.Tech / M.Tech in CSE, IT, ECE with minimum 7.5 CGPA and no active backlogs.",
      minCgpa: 7.5,
      allowedBranches: ["CSE", "IT", "ECE"],
      graduationYear: 2027,
      packageText: "26.5 LPA CTC",
      packageLpa: 26.5,
      location: "Bengaluru (Hybrid)",
      deadline: new Date(now + 2 * dayMs),
      deadlineHasTime: true,
      applyLink: "https://www.atlassian.com/company/careers/graduates",
      selectionProcess: "Online Coding Assessment (HackerRank), Technical Design Round, Values Interview",
      summary: "Atlassian is hiring 2027 batch Software Engineers for its Bengaluru engineering center at 26.5 LPA CTC. Open to CSE, IT, and ECE students with 7.5+ CGPA.",
      aiExtracted: true,
      aiConfidence: 0.96,
      status: "VERIFIED",
      createdBy: "system_placement_cell",
      createdByName: "Placement Coordinator",
      verifiedBy: "system_placement_cell",
      verifiedAt: new Date(),
      createdAt: new Date(),
      updatedAt: new Date(),
      reportCount: 0
    },
    {
      id: "seed_stripe_intern_2027",
      companyName: "Stripe",
      companyNameLower: "stripe",
      role: "Software Engineering Intern",
      jobType: "INTERNSHIP_PLUS_PPO",
      eligibilityText: "Pre-final year B.Tech students in CS, IT, or Mathematics & Computing with 8.0+ CGPA.",
      minCgpa: 8.0,
      allowedBranches: ["CSE", "IT", "MnC"],
      graduationYear: 2027,
      packageText: "Rs 1,20,000/month stipend + 32 LPA PPO",
      packageLpa: 32.0,
      location: "Bengaluru",
      deadline: new Date(now + 5 * dayMs),
      deadlineHasTime: false,
      applyLink: "https://stripe.com/jobs/university",
      selectionProcess: "Online Assessment, Bug Squash Coding Round, Integration Interview, Hiring Manager Round",
      summary: "Stripe is offering a 6-month Software Engineering Internship with PPO conversion (32 LPA) for 2027 batch students in CSE, IT, and MnC with 8.0+ CGPA.",
      aiExtracted: true,
      aiConfidence: 0.94,
      status: "VERIFIED",
      createdBy: "system_placement_cell",
      createdByName: "Placement Coordinator",
      verifiedBy: "system_placement_cell",
      verifiedAt: new Date(),
      createdAt: new Date(),
      updatedAt: new Date(),
      reportCount: 0
    },
    {
      id: "seed_qualcomm_embedded_2027",
      companyName: "Qualcomm",
      companyNameLower: "qualcomm",
      role: "Associate Engineer — Embedded & Wireless Systems",
      jobType: "FULL_TIME",
      eligibilityText: "B.Tech / M.Tech in ECE, EEE, or CSE with min 7.0 CGPA in graduation.",
      minCgpa: 7.0,
      allowedBranches: ["ECE", "EEE", "CSE"],
      graduationYear: 2027,
      packageText: "18.5 LPA",
      packageLpa: 18.5,
      location: "Hyderabad / Bengaluru",
      deadline: new Date(now + 1 * dayMs),
      deadlineHasTime: true,
      applyLink: "https://www.qualcomm.com/company/careers",
      selectionProcess: "Aptitude & C/OS Test, 2 Technical Interviews, HR Discussion",
      summary: "Qualcomm is recruiting Associate Engineers in Embedded and Wireless Systems across Hyderabad and Bengaluru with an 18.5 LPA package for ECE, EEE, and CSE students.",
      aiExtracted: true,
      aiConfidence: 0.91,
      status: "VERIFIED",
      createdBy: "system_placement_cell",
      createdByName: "Placement Coordinator",
      verifiedBy: "system_placement_cell",
      verifiedAt: new Date(),
      createdAt: new Date(),
      updatedAt: new Date(),
      reportCount: 0
    },
    {
      id: "seed_razorpay_sde1_2027",
      companyName: "Razorpay",
      companyNameLower: "razorpay",
      role: "Product Engineering Intern / SDE-1",
      jobType: "INTERNSHIP_PLUS_PPO",
      eligibilityText: "All B.Tech circuit branches (CSE, IT, ECE, EEE) from 2027 batch with 6.5+ CGPA.",
      minCgpa: 6.5,
      allowedBranches: ["CSE", "IT", "ECE", "EEE"],
      graduationYear: 2027,
      packageText: "21 LPA (PPO) + Rs 60,000/month stipend",
      packageLpa: 21.0,
      location: "Bengaluru",
      deadline: new Date(now + 7 * dayMs),
      deadlineHasTime: false,
      applyLink: "https://razorpay.com/jobs/",
      selectionProcess: "Machine Coding Round, Low-Level Design & DSA, Hiring Manager",
      summary: "Razorpay is hiring Product Engineering Interns with full-time SDE-1 conversion at 21 LPA in Bengaluru. Open to circuit branches with 6.5+ CGPA.",
      aiExtracted: true,
      aiConfidence: 0.93,
      status: "VERIFIED",
      createdBy: "system_placement_cell",
      createdByName: "Placement Coordinator",
      verifiedBy: "system_placement_cell",
      verifiedAt: new Date(),
      createdAt: new Date(),
      updatedAt: new Date(),
      reportCount: 0
    },
    {
      id: "seed_microsoft_sde_2027",
      companyName: "Microsoft",
      companyNameLower: "microsoft",
      role: "Software Development Engineer (Full-Time)",
      jobType: "FULL_TIME",
      eligibilityText: "B.Tech / M.Tech in CS, IT, AI & Data Science, or ECE with min 7.0 CGPA.",
      minCgpa: 7.0,
      allowedBranches: ["CSE", "IT", "AI&DS", "ECE"],
      graduationYear: 2027,
      packageText: "24.5 LPA CTC (15 LPA Base + Sign-on + Stocks)",
      packageLpa: 24.5,
      location: "Hyderabad / Noida",
      deadline: new Date(now + 10 * dayMs),
      deadlineHasTime: false,
      applyLink: "https://careers.microsoft.com/us/en",
      selectionProcess: "Online Coding Assessment (3 Problems), 3 Technical Problem Solving & Design Rounds, AA (As-Appropriate) Interview",
      summary: "Microsoft is hiring 2027 graduate Software Development Engineers for Cloud + AI and Security teams in Hyderabad and Noida with a 24.5 LPA compensation package.",
      aiExtracted: true,
      aiConfidence: 0.95,
      status: "VERIFIED",
      createdBy: "system_placement_cell",
      createdByName: "Placement Coordinator",
      verifiedBy: "system_placement_cell",
      verifiedAt: new Date(),
      createdAt: new Date(),
      updatedAt: new Date(),
      reportCount: 0
    },
    {
      id: "seed_google_app_eng_2027",
      companyName: "Google",
      companyNameLower: "google",
      role: "Application Engineering Specialist",
      jobType: "FULL_TIME",
      eligibilityText: "Graduating seniors in Computer Science or related STEM disciplines with 8.5+ CGPA.",
      minCgpa: 8.5,
      allowedBranches: ["CSE", "IT", "ECE"],
      graduationYear: 2027,
      packageText: "35 LPA CTC (Base + GSU Stocks + Bonus)",
      packageLpa: 35.0,
      location: "Bengaluru / Hyderabad",
      deadline: new Date(now + 14 * dayMs),
      deadlineHasTime: false,
      applyLink: "https://www.google.com/about/careers/applications/",
      selectionProcess: "Google Online Challenge (GOC), 2 Phone Screenings, 3 Onsite Virtual Technical Rounds, Committee Review",
      summary: "Google is hiring Application Engineering Specialists in Bengaluru and Hyderabad to build scalable global enterprise infrastructure. 35 LPA package for 8.5+ CGPA.",
      aiExtracted: true,
      aiConfidence: 0.97,
      status: "VERIFIED",
      createdBy: "system_placement_cell",
      createdByName: "Placement Coordinator",
      verifiedBy: "system_placement_cell",
      verifiedAt: new Date(),
      createdAt: new Date(),
      updatedAt: new Date(),
      reportCount: 0
    }
  ];

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const sample of samples) {
      const searchKeywords = generateKeywords(sample.companyName, sample.role, sample.location);
      const docData = { ...sample, searchKeywords };
      await db.collection("opportunities").doc(sample.id).set(docData);
      console.log(`Seeded verified opportunity: ${sample.id} (${sample.companyName})`);
    }
  });

  console.log(`Successfully seeded ${samples.length} verified placement opportunities.`);
}

seed()
  .then(() => process.exit(0))
  .catch((err) => {
    console.error("Seeding failed:", err);
    process.exit(1);
  });
