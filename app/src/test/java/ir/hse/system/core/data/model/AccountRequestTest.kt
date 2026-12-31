package ir.hse.system.core.data.model

import ir.hse.system.core.data.db.AccountRequestEntity
import ir.hse.system.core.data.repository.AccountRequestRepository
import ir.hse.system.core.sync.syncJson
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountRequestTest {

    @Test fun `request kind and status parse with fallback`() {
        assertEquals(RequestKind.ACCOUNT, RequestKind.from("ACCOUNT"))
        assertEquals(RequestKind.PASSWORD_RESET, RequestKind.from("PASSWORD_RESET"))
        assertEquals(RequestKind.ACCOUNT, RequestKind.from(null))
        assertEquals(RequestKind.ACCOUNT, RequestKind.from("UNKNOWN"))
        assertEquals(RequestStatus.APPROVED, RequestStatus.from("APPROVED"))
        assertEquals(RequestStatus.REJECTED, RequestStatus.from("REJECTED"))
        assertEquals(RequestStatus.PENDING, RequestStatus.from(null))
        assertEquals(RequestStatus.PENDING, RequestStatus.from("UNKNOWN"))
    }

    @Test fun `new request serializes with pending defaults and no password field`() {
        val request = AccountRequestEntity(
            id = "r1", kind = RequestKind.ACCOUNT.name, fullName = "علی رضایی",
            username = "ali.rezaei", phone = "09123456789",
            requestedRole = Role.USER.name, note = "واحد ایمنی",
            createdAt = 1000L, updatedAt = 1000L,
            createdBy = "ali.rezaei", syncState = SyncState.SYNCED.name
        )
        val json = syncJson.encodeToString(AccountRequestEntity.serializer(), request)
        val fields = syncJson.parseToJsonElement(json).jsonObject.keys
        val expected = setOf(
            "id", "kind", "fullName", "username", "phone", "requestedRole", "note",
            "status", "reviewNote", "reviewedBy", "reviewedByName", "reviewedAt",
            "linkedUserId", "createdAt", "updatedAt", "createdBy", "syncState", "version"
        )
        assertEquals(expected, fields)
        assertTrue(fields.none { it.lowercase().contains("pass") || it.lowercase().contains("secret") || it.lowercase().contains("token") })
        assertEquals("PENDING", request.status)
        assertEquals(0L, request.reviewedAt)
        assertEquals(1L, request.version)
        assertEquals(request, syncJson.decodeFromString(AccountRequestEntity.serializer(), json))
    }

    @Test fun `temporary password is always six digits without leading zero`() {
        repeat(200) {
            val temp = AccountRequestRepository.tempPassword()
            assertTrue(temp.matches(Regex("^[1-9][0-9]{5}$")))
            assertFalse(temp.startsWith("0"))
        }
    }
}
