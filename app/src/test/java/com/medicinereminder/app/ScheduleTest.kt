package com.medicinereminder.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ScheduleTest {
    private val date = LocalDate.of(2026, 9, 20)
    private val medicine = Medicine(
        "med-1", "Amoxicillin", 2.0, 28.0, "2026-09-20", "2026-10-03",
        listOf(Schedule("s1", offsetMinutes = 15)), true, "", "",
    )
    private val data = AppData(medicines = listOf(medicine))

    @Test fun mealOffsets() {
        val meals = data.mealDefaults
        assertEquals(at(date, "07:30"), doseTime(date, Schedule("b", relation = "before", offsetMinutes = 30), meals))
        assertEquals(at(date, "08:15"), doseTime(date, medicine.schedules[0], meals))
    }

    @Test fun todayOverrideMovesDose() {
        val moved = data.copy(mealOverrides = mapOf("$date" to mapOf("breakfast" to "09:00")))
        assertEquals(at(date, "09:15"), timeline(moved, date).first { it.medicine != null }.at)
    }

    @Test fun activeRange() {
        assertTrue(isActiveOn(medicine, date))
        assertFalse(isActiveOn(medicine, date.plusDays(14)))
        assertFalse(isActiveOn(medicine.copy(enabled = false), date))
        assertEquals(date.plusDays(13), endDate(date, 28.0, 2.0, 1))
    }

    @Test fun doseHasFollowUpUntilTaken() {
        val due = reminders(data, at(date, "00:00"), at(date, "23:59"))
        assertEquals(listOf(at(date, "08:15"), at(date, "08:30")), due.map { it.at })
        val id = "med-1:s1:$date"
        val taken = data.copy(doseRecords = mapOf(id to DoseRecord(id, "med-1", "s1", "$date", Instant.EPOCH.toString(), "taken")))
        assertTrue(reminders(taken, at(date, "00:00"), at(date, "23:59")).isEmpty())
    }

    @Test fun waterEveryTwoHoursFromStart() {
        val water = AppData(water = Water(enabled = true, startTime = "08:00"))
        val times = reminders(water, at(date, "09:00"), at(date, "14:00")).map { it.at }
        assertEquals(listOf("10:00", "12:00", "14:00").map { at(date, it) }, times)
        assertEquals(at(date, "10:00"), nextWake(water, at(date, "09:00")))
    }

    @Test fun backupRoundTripAndOldAlarm() {
        val full = data.copy(alarms = listOf(Alarm("a", "Visit", null, "09:00", "weekly", null, listOf(1, 3), "")))
        assertEquals(full, parseAppData(full.toJson().toString()))
        val old = """{"version":1,"alarms":[{"id":"x","title":"Old","dateTime":"2026-09-20T12:00:00.000Z"}]}"""
        assertEquals("once", parseAppData(old)!!.alarms[0].repeat)
        assertNull(parseAppData("{}"))
    }

    @Test fun aiJson() {
        val json = """```json
{"name":" A ","amountPerDose":1,"totalQuantity":30,"startDate":"2026-09-20","schedules":[{"type":"fixed","time":"21:00"}]}
```"""
        assertEquals("A", parseMedicineJson(json)!!.name)
        assertNull(parseMedicineJson("""{"name":"A"}"""))
    }
}
