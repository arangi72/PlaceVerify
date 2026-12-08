package `in`.cloudignite.placeverify

import `in`.cloudignite.placeverify.core.common.DateUtils
import `in`.cloudignite.placeverify.core.common.NoticeValidator
import `in`.cloudignite.placeverify.core.common.SearchTokenizer
import `in`.cloudignite.placeverify.data.ai.NoticePrompt
import `in`.cloudignite.placeverify.data.ai.NoticeSchema
import `in`.cloudignite.placeverify.data.ai.RawNoticeExtractionDto
import `in`.cloudignite.placeverify.domain.model.EligibilityMatch
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.NoticeField
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.UserProfile
import `in`.cloudignite.placeverify.feature.auth.AuthFormValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `NoticeSchema parseJson parses valid placement notice JSON accurately`() {
        val rawJson = """
            {
              "isPlacementNotice": true,
              "confidence": 0.93,
              "companyName": "Atlassian",
              "role": "Software Engineer - Grad",
              "jobType": "FULL_TIME",
              "eligibilityText": "B.Tech CSE/IT/ECE, min 7.5 CGPA, no active backlogs",
              "minCgpa": 7.5,
              "allowedBranches": ["CSE", "IT", "ECE"],
              "graduationYear": 2026,
              "packageText": "24 LPA",
              "packageLpa": 24.0,
              "location": "Bengaluru",
              "deadlineDate": "2026-11-30",
              "deadlineTime": "18:00",
              "applyLink": "https://www.atlassian.com/company/careers",
              "selectionProcess": "Online Assessment, Technical Interview",
              "summary": "2026 Grad SWE role at Atlassian.",
              "warnings": []
            }
        """.trimIndent()

        val dto = NoticeSchema.parseJson(rawJson)
        assertTrue(dto.isPlacementNotice)
        assertEquals("Atlassian", dto.companyName)
        assertEquals("Software Engineer - Grad", dto.role)
        assertEquals("FULL_TIME", dto.jobType)
        assertEquals(24.0, dto.packageLpa ?: 0.0, 0.01)
        assertEquals(listOf("CSE", "IT", "ECE"), dto.allowedBranches)
        assertEquals(7.5, dto.minCgpa ?: 0.0, 0.01)
    }

    @Test
    fun `NoticePrompt resolveFreeModelName allows only free supported Gemini models`() {
        assertEquals("gemini-4-hydrogen", NoticePrompt.resolveFreeModelName("gemini-4-hydrogen"))
        assertEquals("gemini-3.5-flash-lite", NoticePrompt.resolveFreeModelName("gemini-3.5-flash-lite"))
        assertEquals("gemini-3.8-flash", NoticePrompt.resolveFreeModelName("gemini-3.8-flash"))
        // Invalid, deprecated, or paid Blaze-only models fall back safely to free default
        assertEquals("gemini-4-hydrogen", NoticePrompt.resolveFreeModelName("gemini-3.5-flash"))
        assertEquals("gemini-4-hydrogen", NoticePrompt.resolveFreeModelName("gemini-4-argon"))
        assertEquals("gemini-4-hydrogen", NoticePrompt.resolveFreeModelName("gemini-1.5-flash"))
        assertEquals("gemini-4-hydrogen", NoticePrompt.resolveFreeModelName(""))
        assertEquals("gemini-4-hydrogen", NoticePrompt.resolveFreeModelName(null))
    }

    @Test
    fun `NoticeValidator postValidateExtraction flags non-https URLs and out-of-bounds CGPA`() {
        val rawDto = RawNoticeExtractionDto(
            isPlacementNotice = true,
            confidence = 0.85,
            companyName = "Mystery Tech",
            role = "Intern",
            jobType = "INTERNSHIP",
            eligibilityText = "CGPA 95%",
            minCgpa = 95.0, // Out of 0..10 bounds
            packageText = "50k/month",
            packageLpa = 6.0,
            applyLink = "http://insecure.example.com/apply",
            deadlineDate = "2026-12-15",
            summary = "Internship role at Mystery Tech.",
            warnings = listOf("Percentage stated instead of CGPA")
        )

        val analysis = NoticeValidator.postValidateExtraction(rawDto, nowMillis = 1700000000000L)
        assertEquals(JobType.INTERNSHIP, analysis.jobType)
        assertNull(analysis.minCgpa)
        assertNull(analysis.applyLink)
        assertTrue(analysis.lowConfidenceFields.contains(NoticeField.APPLY_LINK))
        assertTrue(analysis.lowConfidenceFields.contains(NoticeField.MIN_CGPA))
    }

    @Test
    fun `NoticeValidator validateReviewForm catches blank required fields and invalid URLs`() {
        val errors = NoticeValidator.validateReviewForm(
            companyName = "",
            role = "SDE",
            minCgpaInput = "11.5",
            packageLpaInput = "18.0",
            graduationYearInput = "2026",
            applyLinkInput = "http://not-https.example.com",
            summary = "Campus hiring drive."
        )
        assertFalse(errors.isValid)
        assertNotNull(errors.companyNameError)
        assertNotNull(errors.minCgpaError)
        assertNotNull(errors.applyLinkError)
    }

    @Test
    fun `DateUtils parseIsoDeadline parses valid YYYY-MM-DD and rejects malformed dates`() {
        val parsed = DateUtils.parseIsoDeadline("2026-11-20", "17:30")
        assertNotNull(parsed)
        assertTrue(parsed!!.first > 0L)
        assertTrue(parsed.second)

        assertNull(DateUtils.parseIsoDeadline("20-11-2026", null))
        assertNull(DateUtils.parseIsoDeadline("invalid", null))
    }

    @Test
    fun `SearchTokenizer generates prefix tokens for fast multi-term lookup`() {
        val keywords = SearchTokenizer.generateKeywords("Google", "Software Engineer", "Bengaluru")
        assertTrue(keywords.contains("google"))
        assertTrue(keywords.contains("goo"))
        assertTrue(keywords.contains("goog"))
        assertTrue(keywords.contains("software"))

        val queryTokens = SearchTokenizer.tokenizeQuery("Google SWE")
        assertEquals(listOf("google", "swe"), queryTokens)
    }

    @Test
    fun `Opportunity evaluateEligibility matches student profile accurately`() {
        val opp = Opportunity(
            id = "opp1",
            companyName = "Stripe",
            role = "SWE",
            minCgpa = 8.0,
            allowedBranches = listOf("CSE", "IT"),
            graduationYear = 2026
        )

        val eligibleProfile = UserProfile(uid = "u1", branch = "CSE", cgpa = 8.5, graduationYear = 2026)
        assertEquals(EligibilityMatch.ELIGIBLE, opp.evaluateEligibility(eligibleProfile))

        val lowCgpaProfile = UserProfile(uid = "u2", branch = "CSE", cgpa = 7.2, graduationYear = 2026)
        assertEquals(EligibilityMatch.INELIGIBLE, opp.evaluateEligibility(lowCgpaProfile))

        val differentBranchProfile = UserProfile(uid = "u3", branch = "MECH", cgpa = 8.5, graduationYear = 2026)
        assertEquals(EligibilityMatch.CHECK_MANUALLY, opp.evaluateEligibility(differentBranchProfile))
    }

    @Test
    fun `AuthFormValidator validates login and registration constraints`() {
        val validReg = AuthFormValidator.validateRegistration(
            name = "Alice Student",
            email = "alice@college.edu",
            password = "Password123",
            confirmPassword = "Password123",
            acceptedTerms = true
        )
        assertTrue(validReg.isValid)

        val invalidReg = AuthFormValidator.validateRegistration(
            name = "A",
            email = "not-an-email",
            password = "short",
            confirmPassword = "mismatch",
            acceptedTerms = false
        )
        assertFalse(invalidReg.isValid)
        assertNotNull(invalidReg.nameError)
        assertNotNull(invalidReg.emailError)
        assertNotNull(invalidReg.passwordError)
        assertNotNull(invalidReg.confirmPasswordError)
        assertNotNull(invalidReg.termsError)
    }
}
