package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.remote.MusafirRepository
import com.example.model.Club
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class MusafirRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun unauthenticatedCaller_observeActiveClubs_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repository = MusafirRepository(firestore, auth)

        var caught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) { repository.observeActiveClubs().first() }
        } catch (t: Throwable) {
            caught = t
        }
        val firestoreException = checkNotNull(caught?.unwrapFirestoreException()) {
            "Expected nested FirebaseFirestoreException, got $caught"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException.code)
    }

    @Test
    fun authenticatedVisitor_ensureUserAccount_createsVisitorProfile() = runBlocking {
        val uniqueEmail = "visitor_${UUID.randomUUID().toString().take(6)}@test.com"
        val uid = signInTestUser(uniqueEmail)
        val user = checkNotNull(auth.currentUser)
        val repository = MusafirRepository(firestore, auth)

        val result = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.ensureUserAccount(user, "bn")
        }
        assertTrue(result.isSuccess)
        val account = result.getOrThrow()
        assertEquals(uid, account.uid)
        assertEquals("public_visitor", account.role)
        assertEquals("none", account.membershipStatus)
    }

    @Test
    fun memberRegistration_piiIsolation_crossUserPrivateDetailsDenied() = runBlocking {
        val aliceEmail = "alice_${UUID.randomUUID().toString().take(6)}@test.com"
        val bobEmail = "bob_${UUID.randomUUID().toString().take(6)}@test.com"
        val adminUid = "admin_${UUID.randomUUID().toString().take(6)}"
        val clubId = "club_${UUID.randomUUID().toString().take(8)}"

        seedClubBypassingRules(clubId, adminUid)

        val aliceUid = signInTestUser(aliceEmail)
        val aliceRepo = MusafirRepository(firestore, auth)
        val club = Club(
            id = clubId,
            name = "Mymensingh Musafir Bikers",
            nameBn = "ময়মনসিংহ মুসাফির বাইকার্স",
            city = "Mymensingh",
            adminUid = adminUid
        )

        val regResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.submitMemberRegistration(
                club = club,
                fullName = "Alice Rider",
                profilePhotoUrl = "",
                dateOfBirth = "1997-04-12",
                gender = "Female",
                bloodGroup = "B+",
                presentAddress = "Mymensingh Town",
                permanentAddress = "Mymensingh",
                occupation = "Architect",
                mobileNumber = "01711223344",
                whatsappNumber = "01711223344",
                email = aliceEmail,
                facebookProfileLink = "",
                emergencyContactName = "Guardian",
                emergencyContactRelationship = "Parent",
                emergencyContactPhone = "01711998877",
                bikeBrandModel = "Honda CB150R",
                bikeCc = "150cc",
                registrationNumber = "MYM-LA-11-2233",
                bikePhotoUrl = "",
                privacyShowBloodGroup = false,
                privacyShowBikeReg = false,
                privacyShowContactToClub = false
            )
        }
        assertTrue("Registration failed: ${regResult.exceptionOrNull()}", regResult.isSuccess)
        val membershipId = regResult.getOrThrow()
        assertEquals("${clubId}_${aliceUid}", membershipId)

        // Alice can read her own private details
        val aliceOwnPrivate = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.getMembershipPrivateDetails(membershipId)
        }
        assertTrue(aliceOwnPrivate.isSuccess)
        assertEquals("01711223344", aliceOwnPrivate.getOrThrow()?.mobileNumber)

        // Bob cannot read Alice's private PII details
        signInTestUser(bobEmail)
        val bobRepo = MusafirRepository(firestore, auth)
        val bobAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.getMembershipPrivateDetails(membershipId)
        }
        assertTrue(bobAttempt.isFailure)
        val ex = bobAttempt.exceptionOrNull()?.unwrapFirestoreException()
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, ex?.code)
    }

    @Test
    fun crossUserRead_usersCollection_failsWithPermissionDenied() = runBlocking {
        val aliceEmail = "alice2_${UUID.randomUUID().toString().take(6)}@test.com"
        val bobEmail = "bob2_${UUID.randomUUID().toString().take(6)}@test.com"

        val aliceUid = signInTestUser(aliceEmail)
        val aliceRepo = MusafirRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.ensureUserAccount(checkNotNull(auth.currentUser), "bn").getOrThrow()
        }

        signInTestUser(bobEmail)
        var denied = false
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(aliceUid).get().await()
            }
        } catch (e: FirebaseFirestoreException) {
            denied = e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        }
        assertTrue("Cross-user read on users/{aliceUid} should be denied", denied)
    }

    private suspend fun seedClubBypassingRules(clubId: String, adminUid: String) = withContext(Dispatchers.IO) {
        val endpoint = "http://127.0.0.1:8085/v1/projects/demo-no-project/databases/$databaseId/documents/clubs?documentId=$clubId"
        val url = URL(endpoint)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Authorization", "Bearer owner")
            setRequestProperty("Content-Type", "application/json")
            doOutput = true
        }
        val nowIso = "2026-11-14T00:00:00Z"
        val body = """
            {
              "fields": {
                "name": {"stringValue": "Mymensingh Musafir Bikers"},
                "nameBn": {"stringValue": "ময়মনসিংহ মুসাফির বাইকার্স"},
                "city": {"stringValue": "Mymensingh"},
                "description": {"stringValue": "Flagship club"},
                "descriptionBn": {"stringValue": "মূল ক্লাব"},
                "adminUid": {"stringValue": "$adminUid"},
                "adminName": {"stringValue": "Club Admin"},
                "adminEmail": {"stringValue": "admin@test.com"},
                "memberCount": {"integerValue": "0"},
                "isActive": {"booleanValue": true},
                "createdBy": {"stringValue": "$adminUid"},
                "createdAt": {"timestampValue": "$nowIso"},
                "updatedAt": {"timestampValue": "$nowIso"}
              }
            }
        """.trimIndent()
        conn.outputStream.use { it.write(body.toByteArray()) }
        val code = conn.responseCode
        check(code in 200..299) { "Failed to seed club via emulator REST API: HTTP $code" }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 8000L
        const val FLOW_TIMEOUT_MS = 8000L
    }
}
