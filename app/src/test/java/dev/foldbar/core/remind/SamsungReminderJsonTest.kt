package dev.foldbar.core.remind

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class SamsungReminderJsonTest {
    @Test fun `builds the createTask parameters`() {
        assertEquals(
            """{"createTaskParams":[{"title":["Họp team"],"dateTime":[{"date":[{"year":[2026],"month":[12],"day":[7]}],""" +
                """"timeOfDay":[{"hours":[9],"minutes":[30]}],"timeZone":["Asia/Saigon"]}]}]}""",
            SamsungReminderJson.createTask("Họp team", LocalDateTime.of(2026, 12, 7, 9, 30), "Asia/Saigon"),
        )
    }

    @Test fun `quotes and backslashes in the text stay text`() {
        val json = SamsungReminderJson.createTask("say \"hi\" \\ ok", LocalDateTime.of(2026, 1, 2, 3, 4), "UTC")
        assertEquals(true, json.contains(""""title":["say \"hi\" \\ ok"]"""))
    }
}
