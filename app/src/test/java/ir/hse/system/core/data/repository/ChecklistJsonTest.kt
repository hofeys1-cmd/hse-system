package ir.hse.system.core.data.repository

import ir.hse.system.core.data.db.ChecklistAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistJsonTest {

    @Test fun `items round trip preserves persian text`() {
        val items = listOf("مسیر تردد باز است", "علائم ایمنی خوانا هستند", "کپسول شارژ دارد")
        val encoded = ChecklistJson.encodeItems(items)
        assertEquals(items, ChecklistJson.decodeItems(encoded))
        assertEquals(items, ChecklistJson.decodeStrings(encoded))
    }

    @Test fun `answers round trip preserves tri state and notes`() {
        val answers = listOf(
            ChecklistAnswer("مورد اول", true, "توضیح"),
            ChecklistAnswer("مورد دوم", false),
            ChecklistAnswer("مورد سوم", null, "نیاز به بررسی")
        )
        val encoded = ChecklistJson.encodeAnswers(answers)
        assertEquals(answers, ChecklistJson.decodeAnswers(encoded))
    }

    @Test fun `invalid json decodes to empty list`() {
        assertTrue(ChecklistJson.decodeItems("not-json").isEmpty())
        assertTrue(ChecklistJson.decodeAnswers("{bad}").isEmpty())
        assertEquals(emptyList<String>(), ChecklistJson.decodeStrings("[]"))
    }
}
