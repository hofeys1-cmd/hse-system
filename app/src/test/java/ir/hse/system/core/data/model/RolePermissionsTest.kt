package ir.hse.system.core.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RolePermissionsTest {

    @Test fun `super admin has every permission`() {
        assertEquals(Permission.entries.toSet(), RolePermissions.of(Role.SUPER_ADMIN))
    }

    @Test fun `medical records are confidential to medical manager`() {
        val medical = RolePermissions.of(Role.MEDICAL_MANAGER)
        assertTrue(Permission.VIEW_MEDICAL in medical)
        assertTrue(Permission.EDIT_MEDICAL in medical)
        assertFalse(Permission.VIEW_HSE in medical)
        assertFalse(Permission.VIEW_FIRE in medical)
        assertFalse(Permission.VIEW_DEFENSE in medical)
        assertEquals(setOf(Role.SUPER_ADMIN, Role.MEDICAL_MANAGER), RolePermissions.rolesWith(Permission.EDIT_MEDICAL).toSet())
    }

    @Test fun `regular user can view dashboard and report hse only`() {
        val user = RolePermissions.of(Role.USER)
        assertTrue(Permission.VIEW_DASHBOARD in user)
        assertTrue(Permission.VIEW_DOCS in user)
        assertTrue(Permission.FILL_CHECKLISTS in user)
        assertTrue(Permission.VIEW_HSE in user)
        assertTrue(Permission.EDIT_HSE in user)
        assertFalse(Permission.EDIT_FIRE in user)
        assertFalse(Permission.EDIT_MEDICAL in user)
        assertFalse(Permission.EDIT_DEFENSE in user)
        assertFalse(Permission.MANAGE_USERS in user)
        assertFalse(Permission.MANAGE_CHECKLISTS in user)
        assertFalse(Permission.MANAGE_INSTRUCTIONS in user)
        assertFalse(Permission.VIEW_LOGS in user)
        assertFalse(Permission.MANAGE_SYNC in user)
        assertFalse(Permission.VIEW_REPORTS in user)
    }

    @Test fun `inspector is read only across hse fire defense`() {
        val inspector = RolePermissions.of(Role.INSPECTOR)
        assertTrue(Permission.VIEW_HSE in inspector)
        assertTrue(Permission.VIEW_FIRE in inspector)
        assertTrue(Permission.VIEW_DEFENSE in inspector)
        assertTrue(Permission.VIEW_REPORTS in inspector)
        assertTrue(Permission.EXPORT_REPORTS in inspector)
        assertFalse(Permission.EDIT_HSE in inspector)
        assertFalse(Permission.EDIT_FIRE in inspector)
        assertFalse(Permission.EDIT_DEFENSE in inspector)
        assertFalse(Permission.EDIT_MEDICAL in inspector)
    }

    @Test fun `hse manager oversees checklists instructions logs and sync`() {
        val hse = RolePermissions.of(Role.HSE_MANAGER)
        assertTrue(Permission.MANAGE_CHECKLISTS in hse)
        assertTrue(Permission.MANAGE_INSTRUCTIONS in hse)
        assertTrue(Permission.VIEW_LOGS in hse)
        assertTrue(Permission.MANAGE_SYNC in hse)
        assertTrue(Permission.VIEW_FIRE in hse)
        assertTrue(Permission.VIEW_DEFENSE in hse)
        assertFalse(Permission.EDIT_FIRE in hse)
        assertFalse(Permission.EDIT_MEDICAL in hse)
        assertFalse(Permission.MANAGE_USERS in hse)
        assertFalse(Permission.MANAGE_DOCS in hse)
    }

    @Test fun `roles with permission are complete`() {
        assertEquals(setOf(Role.SUPER_ADMIN), RolePermissions.rolesWith(Permission.MANAGE_USERS).toSet())
        assertEquals(
            setOf(Role.SUPER_ADMIN, Role.HSE_MANAGER, Role.DOC_CONTROL),
            RolePermissions.rolesWith(Permission.VIEW_LOGS).toSet()
        )
        assertEquals(
            setOf(Role.SUPER_ADMIN, Role.FIRE_MANAGER),
            RolePermissions.rolesWith(Permission.EDIT_FIRE).toSet()
        )
        assertEquals(
            setOf(
                Role.SUPER_ADMIN, Role.HSE_MANAGER, Role.FIRE_MANAGER,
                Role.MEDICAL_MANAGER, Role.DEFENSE_MANAGER, Role.ENV_MANAGER
            ),
            RolePermissions.rolesWith(Permission.MANAGE_SYNC).toSet()
        )
    }

    @Test fun `environment manager owns environment module and hse manager supervises it`() {
        val env = RolePermissions.of(Role.ENV_MANAGER)
        assertTrue(Permission.VIEW_ENV in env)
        assertTrue(Permission.EDIT_ENV in env)
        assertTrue(Permission.MANAGE_SYNC in env)
        assertFalse(Permission.EDIT_HSE in env)
        assertFalse(Permission.EDIT_FIRE in env)
        assertFalse(Permission.VIEW_MEDICAL in env)
        assertEquals(
            setOf(Role.SUPER_ADMIN, Role.HSE_MANAGER, Role.ENV_MANAGER),
            RolePermissions.rolesWith(Permission.EDIT_ENV).toSet()
        )
        assertTrue(Permission.VIEW_ENV in RolePermissions.of(Role.HSE_MANAGER))
        assertTrue(Permission.EDIT_ENV in RolePermissions.of(Role.HSE_MANAGER))
        assertTrue(Permission.VIEW_ENV in RolePermissions.of(Role.INSPECTOR))
        assertFalse(Permission.EDIT_ENV in RolePermissions.of(Role.INSPECTOR))
        assertFalse(Permission.VIEW_ENV in RolePermissions.of(Role.USER))
    }

    @Test fun `fmea is viewable by all roles and editable by hse env admin`() {
        for (role in Role.entries) {
            assertTrue("$role should view FMEA", Permission.VIEW_FMEA in RolePermissions.of(role))
        }
        assertEquals(
            setOf(Role.SUPER_ADMIN, Role.HSE_MANAGER, Role.ENV_MANAGER),
            RolePermissions.rolesWith(Permission.EDIT_FMEA).toSet()
        )
        val user = RolePermissions.of(Role.USER)
        assertTrue(Permission.VIEW_FMEA in user)
        assertFalse(Permission.EDIT_FMEA in user)
        val inspector = RolePermissions.of(Role.INSPECTOR)
        assertTrue(Permission.VIEW_FMEA in inspector)
        assertFalse(Permission.EDIT_FMEA in inspector)
        val medical = RolePermissions.of(Role.MEDICAL_MANAGER)
        assertTrue(Permission.VIEW_FMEA in medical)
        assertFalse(Permission.EDIT_FMEA in medical)
        val env = RolePermissions.of(Role.ENV_MANAGER)
        assertTrue(Permission.EDIT_FMEA in env)
    }

    @Test fun `role parsing falls back to user`() {
        assertEquals(Role.HSE_MANAGER, Role.from("HSE_MANAGER"))
        assertEquals(Role.USER, Role.from(null))
        assertEquals(Role.USER, Role.from("UNKNOWN"))
    }
}
