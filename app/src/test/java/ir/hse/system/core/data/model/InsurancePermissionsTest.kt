package ir.hse.system.core.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InsurancePermissionsTest {

    @Test fun `all roles can view insurance policies`() {
        Role.entries.forEach { role ->
            assertTrue("VIEW_INSURANCE missing for $role", Permission.VIEW_INSURANCE in RolePermissions.of(role))
        }
    }

    @Test fun `only super admin and hse manager can edit insurance policies`() {
        assertEquals(
            setOf(Role.SUPER_ADMIN, Role.HSE_MANAGER),
            RolePermissions.rolesWith(Permission.EDIT_INSURANCE).toSet()
        )
        Role.entries.forEach { role ->
            val expected = role == Role.SUPER_ADMIN || role == Role.HSE_MANAGER
            assertEquals("EDIT_INSURANCE for $role", expected, Permission.EDIT_INSURANCE in RolePermissions.of(role))
        }
        assertFalse(Permission.EDIT_INSURANCE in RolePermissions.of(Role.USER))
        assertFalse(Permission.EDIT_INSURANCE in RolePermissions.of(Role.INSPECTOR))
    }

    @Test fun `insurance enums parse safely from stored names`() {
        assertEquals(InsuranceOwnerType.COMPLEX, InsuranceOwnerType.from("COMPLEX"))
        assertEquals(InsuranceOwnerType.CONTRACTOR, InsuranceOwnerType.from("UNKNOWN"))
        assertEquals(InsuranceOwnerType.CONTRACTOR, InsuranceOwnerType.from(null))
        assertEquals(InsurancePolicyType.FIRE, InsurancePolicyType.from("FIRE"))
        assertEquals(InsurancePolicyType.OTHER, InsurancePolicyType.from("SOMETHING"))
        assertEquals(InsurancePolicyType.OTHER, InsurancePolicyType.from(null))
    }
}
