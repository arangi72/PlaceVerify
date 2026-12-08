package `in`.cloudignite.placeverify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.OpportunityStatus
import `in`.cloudignite.placeverify.ui.components.AiDisclaimerBanner
import `in`.cloudignite.placeverify.ui.components.OpportunityCard
import `in`.cloudignite.placeverify.ui.theme.PlaceVerifyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun opportunityCard_displaysCompanyRolePackageAndVerifiedStatus() {
        val sampleOpportunity = Opportunity(
            id = "opp_stripe_1",
            companyName = "Stripe",
            companyNameLower = "stripe",
            role = "Grad Software Engineer",
            jobType = JobType.FULL_TIME,
            eligibilityText = "B.Tech CSE/IT, min 7.5 CGPA",
            minCgpa = 7.5,
            allowedBranches = listOf("CSE", "IT"),
            graduationYear = 2026,
            packageText = "28 LPA",
            packageLpa = 28.0,
            location = "Bengaluru",
            deadlineMillis = System.currentTimeMillis() + 5 * 86_400_000L,
            deadlineHasTime = false,
            applyLink = "https://stripe.com/jobs/university",
            selectionProcess = "Online Assessment, System Design",
            summary = "Campus SWE role at Stripe Bengaluru.",
            aiExtracted = true,
            aiConfidence = 0.96,
            status = OpportunityStatus.VERIFIED,
            createdBy = "u1",
            createdByName = "Alice"
        )

        composeTestRule.setContent {
            PlaceVerifyTheme {
                OpportunityCard(
                    opportunity = sampleOpportunity,
                    isSaved = false,
                    onClick = {},
                    onToggleSave = {},
                    showStatusChip = true
                )
            }
        }

        composeTestRule.onNodeWithText("Stripe").assertIsDisplayed()
        composeTestRule.onNodeWithText("Grad Software Engineer").assertIsDisplayed()
        composeTestRule.onNodeWithText("28 LPA").assertIsDisplayed()
        composeTestRule.onNodeWithText("Verified").assertIsDisplayed()
    }

    @Test
    fun aiDisclaimerBanner_rendersWarningMessage() {
        composeTestRule.setContent {
            PlaceVerifyTheme {
                AiDisclaimerBanner()
            }
        }

        composeTestRule.onNodeWithText("AI", substring = true, ignoreCase = true).assertIsDisplayed()
    }
}
