package app.feedometer

import android.Manifest
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.core.model.Feature
import app.feedometer.core.model.Packages
import app.feedometer.core.rules.*
import app.feedometer.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class StorageTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun scheduleRoundTripRetainsAllWindows() {
        val schedules = listOf(Schedule(setOf(DayOfWeek.FRIDAY), LocalTime.of(22, 0), LocalTime.of(6, 0)), Schedule(setOf(DayOfWeek.SUNDAY)))
        assertEquals(schedules, ScheduleCodec.decode(ScheduleCodec.encode(schedules)))
    }

    @Test(expected = IllegalArgumentException::class) fun unknownScheduleVersionRejected() {
        ScheduleCodec.decode("{\"version\":900,\"windows\":[]}")
    }

    @Test fun rulesSurviveDatabaseReopen() = runBlocking {
        val name = "feedometer-instrumentation-persistence.db"
        context.deleteDatabase(name)
        val rule = Rule("persistence", Scope(Packages.INSTAGRAM, Feature.REEL_VIEWER), Mode.DM_ONLY)
        val entity = RuleEntity.from(rule, "Shared Reels")
        var db = Room.databaseBuilder(context, FeedometerDatabase::class.java, name).build()
        try {
            db.dao().saveRule(entity)
            db.close()
            db = Room.databaseBuilder(context, FeedometerDatabase::class.java, name).build()
            assertEquals(rule, db.dao().observeRules().first().single().domain())
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun concurrentAccountingDoesNotLoseIncrements() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, FeedometerDatabase::class.java).build()
        try {
            val row = UsageEntity("test", "", "2026-12-19", 1)
            coroutineScope {
                repeat(40) { launch(Dispatchers.IO) {
                    db.withTransaction {
                        db.dao().ensureBucket(row)
                        db.dao().increment("test", "", row.day, 1, 1000, 1, 0, 0)
                    }
                } }
            }
            val saved = db.dao().usage(row.day, "test").single()
            assertEquals(40_000L, saved.millis)
            assertEquals(40L, saved.opens)
        } finally { db.close() }
    }

    @Test fun applicationHasNoNetworkOrBroadOverlayPermission() {
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.INTERNET))
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.SYSTEM_ALERT_WINDOW))
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS))
    }
}
