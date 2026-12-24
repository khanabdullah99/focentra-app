package com.example.domain

import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.CustomBlockListEntity
import com.example.data.local.PersistedTimerState
import com.example.data.local.SavedStudyVideoEntity
import com.example.data.local.UserPreferences
import java.net.URI

enum class YouTubeLinkType(val id: String, val label: String) {
    VIDEO("VIDEO", "Video"),
    PLAYLIST("PLAYLIST", "Playlist"),
    CHANNEL("CHANNEL", "Channel");

    companion object {
        fun fromId(raw: String, fallbackIsChannel: Boolean = false): YouTubeLinkType {
            return when (raw.trim().uppercase()) {
                "VIDEO" -> VIDEO
                "PLAYLIST" -> PLAYLIST
                "CHANNEL" -> CHANNEL
                else -> if (fallbackIsChannel) CHANNEL else VIDEO
            }
        }
    }
}

data class ParsedYouTubeLink(
    val isValid: Boolean,
    val canonicalUrl: String = "",
    val type: YouTubeLinkType = YouTubeLinkType.VIDEO,
    val youtubeId: String = "",
    val secondaryPlaylistId: String = "",
    val isShortsUrl: Boolean = false,
    val errorMessage: String = ""
)

data class StudyCategoryMeta(
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isBuiltIn: Boolean
)

data class StudyLibraryCollection(
    val meta: StudyCategoryMeta,
    val totalCount: Int,
    val pendingCount: Int,
    val completedCount: Int,
    val videoCount: Int,
    val playlistCount: Int,
    val channelCount: Int
)

data class StudyLibraryStats(
    val totalSaved: Int = 0,
    val videoCount: Int = 0,
    val playlistCount: Int = 0,
    val channelCount: Int = 0,
    val pendingCount: Int = 0,
    val completedCount: Int = 0,
    val recentlyOpenedCount: Int = 0
)

enum class StudyLibraryFilter(val label: String) {
    ALL("All"),
    RECENT("Recent"),
    PENDING("Pending"),
    COMPLETED("Completed"),
    VIDEOS("Videos"),
    PLAYLISTS("Playlists"),
    CHANNELS("Channels")
}

data class YouTubeShieldStatus(
    val isFocusActive: Boolean,
    val isYouTubeAppBlockedNow: Boolean,
    val blockingReason: String, // "NONE", "FOCUS_FULL_APP", "SCHEDULE_FULL_APP", "DAILY_LIMIT"
    val matchingScheduleTitle: String = "",
    val isScrollStopYtShortsEnabled: Boolean = false,
    val isScrollStopServiceActive: Boolean = false,
    val summaryTitle: String,
    val summaryDetail: String
)

/**
 * Pure, zero-cost, offline-first engine for Focentra's YouTube Study Mode (LearnTube).
 * - Validates and canonicalizes official YouTube video, playlist, and channel HTTPS URLs.
 * - Rejects non-YouTube hosts, unsafe schemes (javascript:, data:, intent:), and embedded credentials.
 * - Never scrapes YouTube, never calls private APIs, and never downloads copyrighted media.
 */
object YouTubeStudyEngine {

    const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    private val allowedHosts = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )

    private val videoIdRegex = Regex("^[A-Za-z0-9_-]{11}$")
    private val playlistIdRegex = Regex("^[A-Za-z0-9_-]{10,80}$")
    private val channelIdRegex = Regex("^UC[A-Za-z0-9_-]{18,30}$")
    private val handleRegex = Regex("^@[A-Za-z0-9._-]{3,40}$")
    private val slugRegex = Regex("^[A-Za-z0-9._-]{2,64}$")

    val builtInCategories: List<StudyCategoryMeta> = listOf(
        StudyCategoryMeta("Mathematics", "calculate", 0xFF36D978L, isBuiltIn = true),
        StudyCategoryMeta("Physics", "science", 0xFF38BDF8L, isBuiltIn = true),
        StudyCategoryMeta("Chemistry", "science", 0xFFA78BFAL, isBuiltIn = true),
        StudyCategoryMeta("Biology", "biotech", 0xFF4ADE80L, isBuiltIn = true),
        StudyCategoryMeta("English", "language", 0xFFFBBF24L, isBuiltIn = true),
        StudyCategoryMeta("History", "history", 0xFFFB923CL, isBuiltIn = true),
        StudyCategoryMeta("Geography", "public", 0xFF2DD4BFL, isBuiltIn = true),
        StudyCategoryMeta("Computer Science", "code", 0xFF60A5FAL, isBuiltIn = true)
    )

    private val customPalette = listOf(
        0xFF36D978L,
        0xFF38BDF8L,
        0xFFA78BFAL,
        0xFFF472B6L,
        0xFFFB923CL,
        0xFF2DD4BFL,
        0xFFFBBF24L,
        0xFF818CF8L
    )

    fun parseCustomCategoriesCsv(csv: String): List<String> {
        return csv.split('|', ',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }

    fun toCustomCategoriesCsv(categories: Collection<String>): String {
        return categories
            .map { it.trim().replace("|", " ").replace(",", " ") }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .joinToString("|")
    }

    fun metaForCategory(name: String, fallbackColorHex: Long? = null, fallbackIconKey: String? = null): StudyCategoryMeta {
        val clean = name.trim().ifBlank { "General" }
        val builtIn = builtInCategories.find { it.name.equals(clean, ignoreCase = true) }
        if (builtIn != null) return builtIn
        val color = fallbackColorHex ?: customPalette[kotlin.math.abs(clean.lowercase().hashCode()) % customPalette.size]
        val icon = fallbackIconKey?.takeIf { it.isNotBlank() } ?: guessIconKey(clean)
        return StudyCategoryMeta(clean, icon, color, isBuiltIn = false)
    }

    private fun guessIconKey(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.contains("math") || lower.contains("calc") || lower.contains("algebra") -> "calculate"
            lower.contains("phys") || lower.contains("chem") || lower.contains("sci") -> "science"
            lower.contains("bio") || lower.contains("med") -> "biotech"
            lower.contains("hist") || lower.contains("civics") || lower.contains("pol") -> "history"
            lower.contains("eng") || lower.contains("lang") || lower.contains("lit") || lower.contains("hindi") -> "language"
            lower.contains("geo") || lower.contains("earth") || lower.contains("econ") -> "public"
            lower.contains("code") || lower.contains("comp") || lower.contains("prog") || lower.contains("cs") -> "code"
            lower.contains("art") || lower.contains("design") -> "palette"
            lower.contains("music") -> "music"
            lower.contains("psych") -> "psychology"
            else -> "book"
        }
    }

    /**
     * Combines built-in categories, custom categories, user's Room subjects, and any subject
     * names already attached to saved videos so nothing is ever hidden.
     */
    fun mergeCategories(
        customCategoriesCsv: String,
        roomSubjects: List<Pair<String, Pair<String, Long>>> = emptyList(), // name to (iconKey, colorHex)
        savedItemSubjects: List<String> = emptyList()
    ): List<StudyCategoryMeta> {
        val map = LinkedHashMap<String, StudyCategoryMeta>()
        builtInCategories.forEach { map[it.name.lowercase()] = it }

        roomSubjects.forEach { (name, style) ->
            val key = name.trim().lowercase()
            if (key.isNotEmpty() && key !in map) {
                map[key] = metaForCategory(name, fallbackColorHex = style.second, fallbackIconKey = style.first)
            }
        }
        parseCustomCategoriesCsv(customCategoriesCsv).forEach { name ->
            val key = name.lowercase()
            if (key !in map) {
                map[key] = metaForCategory(name)
            }
        }
        savedItemSubjects.forEach { name ->
            val clean = name.trim()
            val key = clean.lowercase()
            if (clean.isNotEmpty() && key !in map) {
                map[key] = metaForCategory(clean)
            }
        }
        return map.values.toList()
    }

    /**
     * Validates and normalizes user-supplied YouTube video, playlist, or channel URLs.
     */
    fun parseYouTubeUrl(
        rawUrl: String,
        preferredType: YouTubeLinkType? = null
    ): ParsedYouTubeLink {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return ParsedYouTubeLink(isValid = false, errorMessage = "Enter a YouTube video, playlist, or channel link.")
        }
        if (trimmed.contains(" ") || trimmed.contains("\n") || trimmed.contains("\r") || trimmed.contains("\t")) {
            return ParsedYouTubeLink(isValid = false, errorMessage = "URLs cannot contain spaces or line breaks.")
        }

        // Explicitly reject dangerous schemes before prepending https://
        val schemeMatch = Regex("^([A-Za-z][A-Za-z0-9+.-]*):").find(trimmed)
        if (schemeMatch != null) {
            val scheme = schemeMatch.groupValues[1].lowercase()
            if (scheme != "http" && scheme != "https") {
                return ParsedYouTubeLink(
                    isValid = false,
                    errorMessage = "Only standard https:// YouTube links are supported."
                )
            }
        }

        val normalizedInput = if (schemeMatch != null) trimmed else "https://$trimmed"
        val uri = runCatching { URI(normalizedInput) }.getOrNull()
            ?: return ParsedYouTubeLink(isValid = false, errorMessage = "That link could not be parsed.")

        if (!uri.userInfo.isNullOrEmpty()) {
            return ParsedYouTubeLink(isValid = false, errorMessage = "Links with embedded credentials are not allowed.")
        }

        val host = uri.host?.lowercase()
            ?: return ParsedYouTubeLink(isValid = false, errorMessage = "Enter a valid YouTube web address.")

        if (host !in allowedHosts) {
            return ParsedYouTubeLink(
                isValid = false,
                errorMessage = "Please enter an official YouTube link (youtube.com or youtu.be)."
            )
        }

        val path = uri.rawPath.orEmpty().trim()
        val segments = path.split('/').filter { it.isNotEmpty() }
        val params = parseQueryParams(uri.rawQuery.orEmpty())

        // Short share link: https://youtu.be/<videoId>
        if (host == "youtu.be") {
            val candidate = segments.firstOrNull().orEmpty()
            val listId = params["list"]?.takeIf { playlistIdRegex.matches(it) }.orEmpty()
            if (!videoIdRegex.matches(candidate)) {
                return ParsedYouTubeLink(isValid = false, errorMessage = "Invalid youtu.be video ID.")
            }
            if (preferredType == YouTubeLinkType.PLAYLIST && listId.isNotEmpty()) {
                return ParsedYouTubeLink(
                    isValid = true,
                    canonicalUrl = "https://www.youtube.com/playlist?list=$listId",
                    type = YouTubeLinkType.PLAYLIST,
                    youtubeId = listId
                )
            }
            return ParsedYouTubeLink(
                isValid = true,
                canonicalUrl = "https://www.youtube.com/watch?v=$candidate",
                type = YouTubeLinkType.VIDEO,
                youtubeId = candidate,
                secondaryPlaylistId = listId
            )
        }

        // Standard watch URL: /watch?v=...
        val firstSeg = segments.firstOrNull()?.lowercase().orEmpty()
        if (firstSeg == "watch") {
            val videoId = params["v"].orEmpty()
            val listId = params["list"]?.takeIf { playlistIdRegex.matches(it) }.orEmpty()
            if (!videoIdRegex.matches(videoId)) {
                return ParsedYouTubeLink(isValid = false, errorMessage = "Missing or invalid YouTube video ID (?v=...).")
            }
            if (preferredType == YouTubeLinkType.PLAYLIST && listId.isNotEmpty()) {
                return ParsedYouTubeLink(
                    isValid = true,
                    canonicalUrl = "https://www.youtube.com/playlist?list=$listId",
                    type = YouTubeLinkType.PLAYLIST,
                    youtubeId = listId
                )
            }
            return ParsedYouTubeLink(
                isValid = true,
                canonicalUrl = "https://www.youtube.com/watch?v=$videoId",
                type = YouTubeLinkType.VIDEO,
                youtubeId = videoId,
                secondaryPlaylistId = listId
            )
        }

        // Playlist URL: /playlist?list=...
        if (firstSeg == "playlist") {
            val listId = params["list"].orEmpty()
            if (!playlistIdRegex.matches(listId)) {
                return ParsedYouTubeLink(isValid = false, errorMessage = "Missing or invalid YouTube playlist ID (?list=...).")
            }
            return ParsedYouTubeLink(
                isValid = true,
                canonicalUrl = "https://www.youtube.com/playlist?list=$listId",
                type = YouTubeLinkType.PLAYLIST,
                youtubeId = listId
            )
        }

        // Embed / live / shorts URLs
        if (firstSeg in setOf("embed", "live", "shorts") && segments.size >= 2) {
            val videoId = segments[1]
            if (!videoIdRegex.matches(videoId)) {
                return ParsedYouTubeLink(isValid = false, errorMessage = "Invalid YouTube video ID.")
            }
            val isShort = firstSeg == "shorts"
            return ParsedYouTubeLink(
                isValid = true,
                canonicalUrl = "https://www.youtube.com/watch?v=$videoId",
                type = YouTubeLinkType.VIDEO,
                youtubeId = videoId,
                isShortsUrl = isShort
            )
        }

        // Channel handle URL: /@handle
        if (segments.isNotEmpty() && segments[0].startsWith("@")) {
            val handle = segments[0]
            if (!handleRegex.matches(handle)) {
                return ParsedYouTubeLink(isValid = false, errorMessage = "Invalid YouTube channel handle.")
            }
            return ParsedYouTubeLink(
                isValid = true,
                canonicalUrl = "https://www.youtube.com/$handle",
                type = YouTubeLinkType.CHANNEL,
                youtubeId = handle
            )
        }

        // Channel ID URL: /channel/UC...
        if (firstSeg == "channel" && segments.size >= 2) {
            val chanId = segments[1]
            if (!channelIdRegex.matches(chanId)) {
                return ParsedYouTubeLink(isValid = false, errorMessage = "Invalid YouTube channel ID.")
            }
            return ParsedYouTubeLink(
                isValid = true,
                canonicalUrl = "https://www.youtube.com/channel/$chanId",
                type = YouTubeLinkType.CHANNEL,
                youtubeId = chanId
            )
        }

        // Legacy custom / user channel URLs: /c/name or /user/name
        if ((firstSeg == "c" || firstSeg == "user") && segments.size >= 2) {
            val slug = segments[1]
            if (!slugRegex.matches(slug)) {
                return ParsedYouTubeLink(isValid = false, errorMessage = "Invalid YouTube channel address.")
            }
            return ParsedYouTubeLink(
                isValid = true,
                canonicalUrl = "https://www.youtube.com/$firstSeg/$slug",
                type = YouTubeLinkType.CHANNEL,
                youtubeId = slug
            )
        }

        return ParsedYouTubeLink(
            isValid = false,
            errorMessage = "Supported links: YouTube videos, playlists (?list=), and channels (/@handle or /channel/UC...)."
        )
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        rawQuery.split('&').forEach { pair ->
            val eqIdx = pair.indexOf('=')
            if (eqIdx > 0) {
                val key = pair.substring(0, eqIdx).lowercase()
                val value = pair.substring(eqIdx + 1)
                if (key !in result) {
                    result[key] = value
                }
            }
        }
        return result
    }

    /**
     * Checks whether a stored URL is safe to open externally.
     */
    fun isSafeExternalYouTubeUrl(url: String): Boolean {
        return parseYouTubeUrl(url).isValid
    }

    fun itemType(item: SavedStudyVideoEntity): YouTubeLinkType {
        return YouTubeLinkType.fromId(item.contentType, fallbackIsChannel = item.isChannel)
    }

    fun computeStats(items: List<SavedStudyVideoEntity>): StudyLibraryStats {
        var videos = 0
        var playlists = 0
        var channels = 0
        var completed = 0
        var opened = 0
        items.forEach { item ->
            when (itemType(item)) {
                YouTubeLinkType.VIDEO -> videos++
                YouTubeLinkType.PLAYLIST -> playlists++
                YouTubeLinkType.CHANNEL -> channels++
            }
            if (item.isCompleted) completed++
            if (item.lastOpenedAtMillis > 0L) opened++
        }
        return StudyLibraryStats(
            totalSaved = items.size,
            videoCount = videos,
            playlistCount = playlists,
            channelCount = channels,
            pendingCount = items.size - completed,
            completedCount = completed,
            recentlyOpenedCount = opened
        )
    }

    fun buildCollections(
        categories: List<StudyCategoryMeta>,
        items: List<SavedStudyVideoEntity>
    ): List<StudyLibraryCollection> {
        return categories.map { meta ->
            val matching = items.filter { it.subjectName.equals(meta.name, ignoreCase = true) }
            val completed = matching.count { it.isCompleted }
            StudyLibraryCollection(
                meta = meta,
                totalCount = matching.size,
                pendingCount = matching.size - completed,
                completedCount = completed,
                videoCount = matching.count { itemType(it) == YouTubeLinkType.VIDEO },
                playlistCount = matching.count { itemType(it) == YouTubeLinkType.PLAYLIST },
                channelCount = matching.count { itemType(it) == YouTubeLinkType.CHANNEL }
            )
        }
    }

    fun filterAndSort(
        items: List<SavedStudyVideoEntity>,
        filter: StudyLibraryFilter,
        selectedCategory: String?,
        query: String
    ): List<SavedStudyVideoEntity> {
        val cleanQuery = query.trim().lowercase()
        val filtered = items.filter { item ->
            val catOk = selectedCategory.isNullOrBlank() || item.subjectName.equals(selectedCategory, ignoreCase = true)
            if (!catOk) return@filter false

            val filterOk = when (filter) {
                StudyLibraryFilter.ALL -> true
                StudyLibraryFilter.RECENT -> item.lastOpenedAtMillis > 0L
                StudyLibraryFilter.PENDING -> !item.isCompleted
                StudyLibraryFilter.COMPLETED -> item.isCompleted
                StudyLibraryFilter.VIDEOS -> itemType(item) == YouTubeLinkType.VIDEO
                StudyLibraryFilter.PLAYLISTS -> itemType(item) == YouTubeLinkType.PLAYLIST
                StudyLibraryFilter.CHANNELS -> itemType(item) == YouTubeLinkType.CHANNEL
            }
            if (!filterOk) return@filter false

            if (cleanQuery.isEmpty()) return@filter true
            item.title.lowercase().contains(cleanQuery) ||
                item.channelName.lowercase().contains(cleanQuery) ||
                item.subjectName.lowercase().contains(cleanQuery) ||
                item.chapterName.lowercase().contains(cleanQuery) ||
                item.notes.lowercase().contains(cleanQuery)
        }

        return if (filter == StudyLibraryFilter.RECENT) {
            filtered.sortedByDescending { it.lastOpenedAtMillis }
        } else {
            filtered.sortedWith(
                compareBy<SavedStudyVideoEntity> { it.isCompleted }
                    .thenByDescending { it.lastOpenedAtMillis }
                    .thenByDescending { it.addedAtMillis }
            )
        }
    }

    fun recentlyOpenedItems(items: List<SavedStudyVideoEntity>, limit: Int = 6): List<SavedStudyVideoEntity> {
        return items
            .filter { it.lastOpenedAtMillis > 0L }
            .sortedByDescending { it.lastOpenedAtMillis }
            .take(limit)
    }

    fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampMillis <= 0L) return "Not opened yet"
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val mins = diff / 60_000L
        val hours = mins / 60L
        val days = hours / 24L
        return when {
            mins < 1L -> "Just now"
            mins < 60L -> "${mins}m ago"
            hours < 24L -> "${hours}h ago"
            days == 1L -> "Yesterday"
            days < 30L -> "${days}d ago"
            else -> "Opened earlier"
        }
    }

    /**
     * Clearly distinguishes between:
     * 1) Browsing/managing your saved Study Library inside Focentra (always allowed during focus)
     * 2) Enforcing restrictions inside the official YouTube app via Focus Shield / ScrollStop.
     * Never claims full channel-level blocking inside YouTube.
     */
    fun evaluateYouTubeShieldStatus(
        prefs: UserPreferences,
        timer: PersistedTimerState,
        blockedRules: List<BlockedAppRuleEntity>,
        schedules: List<BlockingScheduleEntity>,
        customLists: List<CustomBlockListEntity>,
        isAccessibilityBound: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): YouTubeShieldStatus {
        val focusActive = timer.isActive
        val ytRule = blockedRules.find { it.packageName == YOUTUBE_PACKAGE }
        val ytBlockedByFocus = FocusShieldEngine.isFocusBlockingActive(timer, nowMillis) &&
            ytRule?.isBlockedDuringFocus == true

        val decision = FocusShieldEngine.evaluateBlockingDecision(
            packageName = YOUTUBE_PACKAGE,
            selfPackageName = "com.example",
            timer = timer,
            globalBlockedRules = blockedRules,
            schedules = schedules,
            customLists = customLists,
            scrollStopEnabled = false,
            scrollStopOnlyInFocus = true,
            isShortFeedMarker = false,
            todayUsageMinutes = 0,
            nowMillis = nowMillis
        )

        val scrollStopYtEnabled = prefs.scrollStopEnabled &&
            ScrollStopPlatform.YOUTUBE_SHORTS in ScrollStopEngine.parseEnabledPlatforms(prefs.scrollStopPlatformsCsv)

        val (reason, title, detail) = when {
            ytBlockedByFocus -> Triple(
                "FOCUS_FULL_APP",
                "YouTube app is full-blocked right now",
                "You can still browse saved links & notes here during your focus session. Opening a video launches the official YouTube app, which will trigger your Focus Shield overlay unless you allow YouTube temporarily."
            )
            decision.shouldBlock && decision.reason == "BLOCKED_APP" -> Triple(
                "SCHEDULE_FULL_APP",
                "YouTube blocked by ${decision.matchingScheduleTitle.ifBlank { "schedule" }}",
                "Your saved metadata and notes stay available here. Launching YouTube externally may be interrupted by your active blocking schedule."
            )
            scrollStopYtEnabled && isAccessibilityBound -> Triple(
                "NONE",
                "Library open • Shorts guard active (best-effort)",
                "Saved links open in the official YouTube app or browser. ScrollStop helps reduce Shorts feeds, though full channel-level blocking inside YouTube isn't guaranteed."
            )
            scrollStopYtEnabled -> Triple(
                "NONE",
                "Library open • ScrollStop needs active service",
                "Enable Focentra Accessibility in ScrollStop for best-effort Shorts protection. Ordinary lectures remain unaffected."
            )
            else -> Triple(
                "NONE",
                if (focusActive) "Focus session active • Study Library ready" else "Study Library ready (no Shorts guard)",
                "Opening a saved link launches the official YouTube app or browser with no restrictions inside YouTube. Enable ScrollStop for best-effort Shorts protection or use Focus Shield for full-app blocking."
            )
        }

        return YouTubeShieldStatus(
            isFocusActive = focusActive,
            isYouTubeAppBlockedNow = decision.shouldBlock,
            blockingReason = reason,
            matchingScheduleTitle = decision.matchingScheduleTitle,
            isScrollStopYtShortsEnabled = scrollStopYtEnabled,
            isScrollStopServiceActive = isAccessibilityBound,
            summaryTitle = title,
            summaryDetail = detail
        )
    }
}
