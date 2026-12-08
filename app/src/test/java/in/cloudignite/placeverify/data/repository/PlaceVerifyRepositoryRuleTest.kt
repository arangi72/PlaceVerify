package `in`.cloudignite.placeverify.data.repository

import `in`.cloudignite.placeverify.base.FirestoreEmulatorTestBase
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.Opportunity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class PlaceVerifyRepositoryRuleTest : FirestoreEmulatorTestBase() {

    private fun buildSampleOpportunity(uid: String): Opportunity {
        return Opportunity(
            id = "opp_${UUID.randomUUID()}",
            companyName = "Microsoft",
            companyNameLower = "microsoft",
            role = "Software Engineer",
            jobType = JobType.FULL_TIME,
            eligibilityText = "B.Tech CS/IT, min 7.0 CGPA",
            minCgpa = 7.0,
            allowedBranches = listOf("CSE", "IT"),
            graduationYear = 2027,
            packageText = "22 LPA",
            packageLpa = 22.0,
            location = "Hyderabad",
            deadlineMillis = System.currentTimeMillis() + 86_400_000L,
            deadlineHasTime = false,
            applyLink = "https://careers.microsoft.com/us/en",
            selectionProcess = "Online Coding, 3 Technical Rounds",
            summary = "Microsoft is hiring 2027 batch Software Engineers for Hyderabad at 22 LPA.",
            aiExtracted = true,
            aiConfidence = 0.95,
            createdBy = uid,
            createdByName = "Alice"
        )
    }

    @Test
    fun submitOpportunity_validPendingPayload_succeedsAndCreatorCanRead() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repo = OpportunityRepository(firestore)
        val sample = buildSampleOpportunity(aliceUid)

        val submitRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.submitOpportunity(sample)
        }
        assertTrue(submitRes.isSuccess)
        val createdId = submitRes.getOrThrow()

        val fetchedRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.getOpportunityById(createdId)
        }
        assertTrue(fetchedRes.isSuccess)
        assertEquals("Microsoft", fetchedRes.getOrThrow().companyName)
    }

    @Test
    fun getOpportunityById_strangerReadingPendingOpportunity_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repo = OpportunityRepository(firestore)
        val sample = buildSampleOpportunity(aliceUid)
        val createdId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.submitOpportunity(sample).getOrThrow()
        }

        // Sign in as Bob (a different user) and try to read Alice's PENDING opportunity
        signInTestUser(BOB_EMAIL)
        val bobFetchRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.getOpportunityById(createdId)
        }
        assertTrue(bobFetchRes.isFailure)
        val firestoreEx = bobFetchRes.exceptionOrNull()?.unwrapFirestoreException()
        assertNotNull(firestoreEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx?.code)
    }

    @Test
    fun saveAndObserveSavedOpportunities_ownerSucceeds_crossUserFails() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val savedRepo = SavedRepository(firestore)
        val sample = buildSampleOpportunity(aliceUid)

        val saveRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            savedRepo.saveOpportunity(sample)
        }
        assertTrue(saveRes.isSuccess)

        val emitted = withTimeout(FLOW_TIMEOUT_MS) {
            savedRepo.observeSavedOpportunities(aliceUid).first { list ->
                list.any { it.opportunityId == sample.id }
            }
        }
        assertTrue(emitted.any { it.companyName == "Microsoft" })

        // Bob cannot observe Alice's saved opportunities
        signInTestUser(BOB_EMAIL)
        var caughtEx: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                savedRepo.observeSavedOpportunities(aliceUid).first()
            }
        } catch (e: Exception) {
            caughtEx = e
        }
        assertNotNull(caughtEx)
        val firestoreEx = caughtEx?.unwrapFirestoreException()
        assertNotNull(firestoreEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx?.code)
    }

    @Test
    fun observeVerifiedOpportunities_unauthenticatedCaller_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = OpportunityRepository(firestore)

        var caughtEx: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeVerifiedOpportunities().first()
            }
        } catch (e: Exception) {
            caughtEx = e
        }
        assertNotNull(caughtEx)
        val firestoreEx = caughtEx?.unwrapFirestoreException()
        assertNotNull(firestoreEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx?.code)
    }

    private companion object {
        const val ALICE_EMAIL = "alice_rules@test.com"
        const val BOB_EMAIL = "bob_rules@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}
