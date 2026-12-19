package app.feedometer

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.feedometer.data.*
import app.feedometer.core.rules.*
import app.feedometer.core.model.Packages
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** All writes are confined to a uniquely named test database, never feedometer.db. */
@RunWith(AndroidJUnit4::class)
class GroupedMigrationTest {
    @Test fun migrationPreservesRulesPausesSchedulesAndUsage() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "group-migration-${UUID.randomUUID()}.db"
        var room: FeedometerDatabase? = null
        try {
            val schedule = ScheduleCodec.encode(listOf(Schedule()))
            val old = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null)
            old.execSQL("CREATE TABLE rules (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, packageName TEXT NOT NULL, feature TEXT, mode TEXT NOT NULL, `limit` INTEGER NOT NULL, enabled INTEGER NOT NULL, schedules TEXT NOT NULL, pauseBoot TEXT NOT NULL, pauseUntil INTEGER NOT NULL)")
            old.execSQL("CREATE TABLE usage (packageName TEXT NOT NULL, feature TEXT NOT NULL, day TEXT NOT NULL, hourStart INTEGER NOT NULL, millis INTEGER NOT NULL, opens INTEGER NOT NULL, items INTEGER NOT NULL, blocked INTEGER NOT NULL, PRIMARY KEY(packageName, feature, day, hourStart))")
            old.execSQL("INSERT INTO rules VALUES ('one','Preserved',?,NULL,'DAILY_TIME',60000,0,?,'same-boot',999999)", arrayOf(Packages.INSTAGRAM, schedule))
            old.execSQL("INSERT INTO usage VALUES (?,'','2026-12-19',0,12345,2,3,4)", arrayOf(Packages.INSTAGRAM))
            old.version = 1; old.close()
            room = Room.databaseBuilder(context, FeedometerDatabase::class.java, name).addMigrations(MIGRATION_1_2).build()
            val groups = room.dao().observeGroups().first()
            assertEquals(1, groups.size)
            val migrated = groups.single()
            assertEquals("one", migrated.group.id); assertEquals("Preserved", migrated.group.title)
            assertFalse(migrated.group.enabled); assertEquals("same-boot", migrated.group.pauseBoot)
            assertEquals(999999L, migrated.group.pauseUntil); assertEquals(schedule, migrated.group.schedules)
            assertEquals("one", migrated.limits.single().groupId); assertEquals("one", migrated.limits.single().entryId)
            assertEquals(60000L, migrated.limits.single().limit)
            val usage = room.dao().allUsage("2026-12-19").single()
            assertEquals(12345L, usage.millis); assertEquals(2L, usage.opens); assertEquals(3L, usage.items); assertEquals(4L, usage.blocked); assertEquals(0L, usage.dmItems)
            room.dao().setGroupEnabled("one", true)
            assertTrue(room.dao().observeGroups().first().single().limits.single().enabled)
            room.dao().pauseGroup("one", "boot2", 42)
            assertEquals(42L, room.dao().observeGroups().first().single().limits.single().pauseUntil)
            room.dao().deleteGroup("one")
            assertTrue(room.dao().observeGroups().first().isEmpty())
            assertEquals(12345L, room.dao().allUsage("2026-12-19").single().millis)
        } finally { room?.close(); context.deleteDatabase(name) }
    }
}
