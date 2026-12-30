package ir.hse.system.core.checklists

import ir.hse.system.core.data.model.Categories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistLibraryTest {

    @Test fun `titles are unique and content is valid`() {
        val templates = ChecklistLibrary.templates
        assertTrue(templates.isNotEmpty())
        assertEquals(templates.size, templates.map { it.title }.toSet().size)
        templates.forEach { tpl ->
            assertTrue(tpl.title.isNotBlank())
            assertTrue(tpl.category in Categories.checklist)
            assertTrue(tpl.items.size >= 5)
            assertTrue(tpl.items.all { it.isNotBlank() })
        }
    }

    @Test fun `library covers all checklist categories`() {
        val used = ChecklistLibrary.templates.map { it.category }.toSet()
        assertEquals(Categories.checklist.toSet(), used)
    }
}
