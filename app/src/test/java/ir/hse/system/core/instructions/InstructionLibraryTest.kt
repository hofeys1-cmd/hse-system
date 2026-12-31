package ir.hse.system.core.instructions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstructionLibraryTest {

    @Test fun `library has twenty eight unique instructions`() {
        val items = InstructionLibrary.items
        assertEquals(28, items.size)
        assertEquals(items.size, items.map { it.code }.toSet().size)
        assertEquals(items.size, items.map { it.title }.toSet().size)
    }

    @Test fun `every instruction contains all seven sections with substantial content`() {
        InstructionLibrary.items.forEach { item ->
            assertTrue("${item.code} purpose", item.purpose.length > 80)
            assertTrue("${item.code} scope", item.scope.length > 60)
            assertTrue("${item.code} references", item.referencesText.split("\n").size >= 5)
            assertTrue("${item.code} definitions", item.definitionsText.split("\n").size >= 5)
            assertTrue("${item.code} responsibilities", item.responsibilitiesText.split("\n").size >= 5)
            val steps = item.procedureText.split("\n").filter { it.isNotBlank() }
            assertTrue("${item.code} procedure steps", steps.size >= 12)
            assertTrue("${item.code} attachments", item.attachmentsText.split("\n").size >= 3)
            assertTrue("${item.code} category", item.category.isNotBlank())
            assertTrue("${item.code} keywords", item.keywords.split("،").size >= 4)
        }
    }

    @Test fun `environment instructions cover the environmental module`() {
        val env = InstructionLibrary.items.filter { it.category == "محیط زیست" }
        assertTrue(env.size >= 6)
        assertTrue(env.any { it.code == "INS-ENV-01" })
        assertTrue(env.any { it.title.contains("پساب") })
        assertTrue(env.any { it.title.contains("آلاینده‌های هوا") })
        assertTrue(env.any { it.title.contains("پسماندهای ویژه") })
        assertTrue(env.any { it.title.contains("پایش") })
        assertTrue(env.any { it.title.contains("شرایط اضطراری") })
    }

    @Test fun `code prefixes match instruction categories`() {
        InstructionLibrary.items.forEach { item ->
            val prefix = item.code.split("-")[1]
            val expected = when (prefix) {
                "ENV" -> "محیط زیست"
                "FIR" -> "آتش‌نشانی"
                "MED" -> "بهداشت"
                "DEF" -> "پدافند غیرعامل"
                "ADM" -> "اداری"
                "HSE" -> "ایمنی"
                else -> ""
            }
            assertEquals("${item.code} category", expected, item.category)
        }
    }

    @Test fun `all instructions convert to input with defaults`() {
        val input = InstructionLibrary.items.first().toInput()
        assertEquals("INS-HSE-01", input.code)
        assertEquals("۱.۰", input.docVersion)
        assertTrue(input.referencesText.isNotBlank())
    }
}
