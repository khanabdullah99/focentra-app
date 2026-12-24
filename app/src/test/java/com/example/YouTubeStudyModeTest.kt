package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.PersistedTimerState
import com.example.data.local.PreferencesRepository
import com.example.data.local.SavedStudyVideoEntity
import com.example.data.local.UserPreferences
import com.example.domain.StudyLibraryFilter
import com.example.domain.YouTubeLinkType
import com.example.domain.YouTubeStudyEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YouTubeStudyModeTest {

    @Test
    fun `parses valid YouTube video playlist and channel URLs safely`() {
        val watch = YouTubeStudyEngine.parseYouTubeUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42s")
        assertTrue(watch.isValid)
        assertEquals(YouTubeLinkType.VIDEO, watch.type)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", watch.canonicalUrl)
        assertEquals("dQw4w9WgXcQ", watch.youtubeId)

        val short = YouTubeStudyEngine.parseYouTubeUrl("youtu.be/abc123DEF_9")
        assertTrue(short.isValid)
        assertEquals(YouTubeLinkType.VIDEO, short.type)
        assertEquals("https://www.youtube.com/watch?v=abc123DEF_9", short.canonicalUrl)

        val playlist = YouTubeStudyEngine.parseYouTubeUrl("https://www.youtube.com/playlist?list=PLZHQObOWTQDPD3MizzM2xVFitgF8hE_ab")
        assertTrue(playlist.isValid)
        assertEquals(YouTubeLinkType.PLAYLIST, playlist.type)
        assertEquals("PLZHQObOWTQDPD3MizzM2xVFitgF8hE_ab", playlist.youtubeId)

        val videoInPlaylist = YouTubeStudyEngine.parseYouTubeUrl(
            "https://www.youtube.com/watch?v=abc123DEF_9&list=PLZHQObOWTQDPD3MizzM2xVFitgF8hE_ab",
            preferredType = YouTubeLinkType.PLAYLIST
        )
        assertTrue(videoInPlaylist.isValid)
        assertEquals(YouTubeLinkType.PLAYLIST, videoInPlaylist.type)
        assertEquals("https://www.youtube.com/playlist?list=PLZHQObOWTQDPD3MizzM2xVFitgF8hE_ab", videoInPlaylist.canonicalUrl)

        val handle = YouTubeStudyEngine.parseYouTubeUrl("https://youtube.com/@3blue1brown")
        assertTrue(handle.isValid)
        assertEquals(YouTubeLinkType.CHANNEL, handle.type)
        assertEquals("https://www.youtube.com/@3blue1brown", handle.canonicalUrl)

        val channelId = YouTubeStudyEngine.parseYouTubeUrl("https://www.youtube.com/channel/UCYO_jab_esuFRV4b17AJtAw")
        assertTrue(channelId.isValid)
        assertEquals(YouTubeLinkType.CHANNEL, channelId.type)

        val shorts = YouTubeStudyEngine.parseYouTubeUrl("https://www.youtube.com/shorts/abc123DEF_9")
        assertTrue(shorts.isValid)
        assertTrue(shorts.isShortsUrl)
        assertEquals("https://www.youtube.com/watch?v=abc123DEF_9", shorts.canonicalUrl)
    }

    @Test
    fun `rejects unsafe schemes non-YouTube hosts and malformed URLs`() {
        assertFalse(YouTubeStudyEngine.parseYouTubeUrl("javascript:alert(1)").isValid)
        assertFalse(YouTubeStudyEngine.parseYouTubeUrl("data:text/html,hi").isValid)
        assertFalse(YouTubeStudyEngine.parseYouTubeUrl("intent://evil.example#Intent;end").isValid)
        assertFalse(YouTubeStudyEngine.parseYouTubeUrl("https://evil.com/watch?v=dQw4w9WgXcQ").isValid)
        assertFalse(YouTubeStudyEngine.parseYouTubeUrl("https://user:pass@www.youtube.com/watch?v=dQw4w9WgXcQ").isValid)
        assertFalse(YouTubeStudyEngine.parseYouTubeUrl("https://www.youtube.com/watch?v=bad").isValid)
        assertFalse(YouTubeStudyEngine.parseYouTubeUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ foo").isValid)
    }

    @Test
    fun `includes all built-in categories and merges custom categories`() {
        val merged = YouTubeStudyEngine.mergeCategories(
            customCategoriesCsv = "Economics|Sanskrit|physics",
            roomSubjects = listOf("Robotics" to ("code" to 0xFF36D978L)),
            savedItemSubjects = listOf("Philosophy")
        )
        val names = merged.map { it.name }
        assertTrue(names.containsAll(listOf("Mathematics", "Physics", "Chemistry", "Biology", "English", "History", "Geography", "Computer Science")))
        assertTrue("Economics" in names)
        assertTrue("Sanskrit" in names)
        assertTrue("Robotics" in names)
        assertTrue("Philosophy" in names)
        assertEquals(1, names.count { it.equals("Physics", ignoreCase = true) })
    }

    @Test
    fun `computes dashboard stats collections filtering and search accurately`() {
        val items = listOf(
            SavedStudyVideoEntity(
                id = 1, title = "Eigenvalues Explained", channelName = "3Blue1Brown",
                url = "https://www.youtube.com/watch?v=PFDu9oVAE-g", subjectName = "Mathematics",
                chapterName = "Linear Algebra", contentType = "VIDEO", notes = "Review geometric intuition",
                isCompleted = true, lastOpenedAtMillis = 5000L
            ),
            SavedStudyVideoEntity(
                id = 2, title = "Full Electrostatics Series", channelName = "Physics Academy",
                url = "https://www.youtube.com/playlist?list=PL1234567890ABCDEF", subjectName = "Physics",
                chapterName = "Gauss Law", contentType = "PLAYLIST", notes = "Solve derivation examples",
                isCompleted = false, lastOpenedAtMillis = 9000L
            ),
            SavedStudyVideoEntity(
                id = 3, title = "CrashCourse Chemistry", channelName = "CrashCourse",
                url = "https://www.youtube.com/@crashcourse", subjectName = "Chemistry",
                isChannel = true, contentType = "CHANNEL", notes = "Organic reactions overview",
                isCompleted = false, lastOpenedAtMillis = 0L
            )
        )

        val stats = YouTubeStudyEngine.computeStats(items)
        assertEquals(3, stats.totalSaved)
        assertEquals(1, stats.videoCount)
        assertEquals(1, stats.playlistCount)
        assertEquals(1, stats.channelCount)
        assertEquals(2, stats.pendingCount)
        assertEquals(1, stats.completedCount)
        assertEquals(2, stats.recentlyOpenedCount)

        val recent = YouTubeStudyEngine.filterAndSort(items, StudyLibraryFilter.RECENT, null, "")
        assertEquals(listOf(2L, 1L), recent.map { it.id })

        val noteSearch = YouTubeStudyEngine.filterAndSort(items, StudyLibraryFilter.ALL, null, "derivation")
        assertEquals(listOf(2L), noteSearch.map { it.id })

        val chapterSearch = YouTubeStudyEngine.filterAndSort(items, StudyLibraryFilter.ALL, "Mathematics", "linear")
        assertEquals(listOf(1L), chapterSearch.map { it.id })

        val collections = YouTubeStudyEngine.buildCollections(YouTubeStudyEngine.builtInCategories, items)
        val math = collections.first { it.meta.name == "Mathematics" }
        assertEquals(1, math.totalCount)
        assertEquals(1, math.completedCount)
        assertEquals(0, math.pendingCount)
    }

    @Test
    fun `distinguishes Study Library access from Focus Shield YouTube blocking`() {
        val activeTimer = PersistedTimerState(isActive = true, isPaused = false, focusShieldEnabled = true)
        val ytBlockedRule = BlockedAppRuleEntity(
            packageName = YouTubeStudyEngine.YOUTUBE_PACKAGE,
            appLabel = "YouTube",
            category = "ENTERTAINMENT",
            isBlockedDuringFocus = true
        )

        val blockedStatus = YouTubeStudyEngine.evaluateYouTubeShieldStatus(
            prefs = UserPreferences(),
            timer = activeTimer,
            blockedRules = listOf(ytBlockedRule),
            schedules = emptyList<BlockingScheduleEntity>(),
            customLists = emptyList(),
            isAccessibilityBound = false
        )
        assertTrue(blockedStatus.isFocusActive)
        assertTrue(blockedStatus.isYouTubeAppBlockedNow)
        assertEquals("FOCUS_FULL_APP", blockedStatus.blockingReason)

        val scrollStopStatus = YouTubeStudyEngine.evaluateYouTubeShieldStatus(
            prefs = UserPreferences(scrollStopEnabled = true, scrollStopPlatformsCsv = "YOUTUBE_SHORTS"),
            timer = activeTimer,
            blockedRules = emptyList(),
            schedules = emptyList(),
            customLists = emptyList(),
            isAccessibilityBound = true
        )
        assertFalse(scrollStopStatus.isYouTubeAppBlockedNow)
        assertTrue(scrollStopStatus.isScrollStopYtShortsEnabled)
        assertTrue(scrollStopStatus.isScrollStopServiceActive)
        assertTrue(scrollStopStatus.summaryDetail.contains("isn't guaranteed"))
    }

    @Test
    fun `migration 5 to 6 preserves existing saved_study_videos and backfills contentType`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_5_6.db"
        context.deleteDatabase(dbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `saved_study_videos` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `channelName` TEXT NOT NULL,
                            `url` TEXT NOT NULL,
                            `subjectName` TEXT NOT NULL,
                            `isChannel` INTEGER NOT NULL,
                            `isCompleted` INTEGER NOT NULL,
                            `notes` TEXT NOT NULL,
                            `addedAtMillis` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO saved_study_videos VALUES (1, 'Newton Laws', 'Physics Hub', 'https://www.youtube.com/watch?v=dQw4w9WgXcQ', 'Physics', 0, 1, 'Exam prep', 1000)"
                    )
                    db.execSQL(
                        "INSERT INTO saved_study_videos VALUES (2, 'Khan Academy', 'Khan Academy', 'https://www.youtube.com/@khanacademy', 'Mathematics', 1, 0, 'Channel notes', 2000)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val sqlDb = FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase
        FocentraDatabase.MIGRATION_5_6.migrate(sqlDb)

        sqlDb.query("SELECT id, title, contentType, chapterName, lastOpenedAtMillis, openCount, completedAtMillis, youtubeId FROM saved_study_videos ORDER BY id ASC").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Newton Laws", c.getString(1))
            assertEquals("VIDEO", c.getString(2))
            assertEquals("", c.getString(3))
            assertEquals(0L, c.getLong(4))
            assertEquals(0, c.getInt(5))
            assertTrue(c.isNull(6))
            assertEquals("", c.getString(7))

            assertTrue(c.moveToNext())
            assertEquals("Khan Academy", c.getString(1))
            assertEquals("CHANNEL", c.getString(2))
        }
        sqlDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `persists custom study categories in DataStore`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = PreferencesRepository(context)
        repo.updatePreferences { it.copy(customStudyCategoriesCsv = "Economics|Statistics") }
        val loaded = repo.userPreferences.first()
        assertEquals(listOf("Economics", "Statistics"), YouTubeStudyEngine.parseCustomCategoriesCsv(loaded.customStudyCategoriesCsv))
    }
}
