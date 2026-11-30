package crow.evilo.feature.reader

import crow.evilo.model.MediaChapter
import crow.evilo.model.isMediaMetadataText

/** Legacy extension keys for sources that do not supply [MediaChapter.group]. */
const val CHAPTER_GROUP_ID_EXTENSION = "chapter.group.id"
const val CHAPTER_GROUP_NAME_EXTENSION = "chapter.group.name"

private const val MAX_CHAPTER_GROUPS = 64
private const val MAX_GROUP_FIELD_LENGTH = 512
private const val PORTABLE_GROUP_NAMESPACE = "chapter.group"
private const val GROUP_PATH_WORD_SUFFIX = ".group_path_word"
// Neither the portable nor a legacy extension namespace matches this host choice.
private val UNGROUPED_CHAPTERS = ChapterGroupId("<host>", "ungrouped")

/** The metadata namespace prevents unrelated extension conventions from merging identifiers. */
data class ChapterGroupId(val namespace: String, val value: String)

data class ChapterGroup(val id: ChapterGroupId, val name: String?, val chapterCount: Int)

/** [sourceIndex] always addresses the original MediaBrowserState.chapters list, not a filtered row. */
data class ChapterEntry(
    val sourceIndex: Int,
    val chapter: MediaChapter,
    val groupId: ChapterGroupId?,
    val displayTitle: String,
)

data class ChapterGroups(val entries: List<ChapterEntry>, val groups: List<ChapterGroup>) {
    /** Null means All. A removed or unknown group falls back to the complete source list. */
    fun entriesFor(selectedGroup: ChapterGroupId?): List<ChapterEntry> =
        if (selectedGroup == null || groups.none { it.id == selectedGroup }) entries
        else entries.filter { it.groupId == selectedGroup }

    fun groupFor(sourceIndex: Int): ChapterGroupId? = entries.getOrNull(sourceIndex)?.groupId
}

/**
 * Prefers [MediaChapter.group], then legacy chapter.group.* fields, then one unambiguous namespaced
 * group_path_word / group_name pair. The typed group and chapter.group.* share a namespace.
 * Titles, numbers, URLs and work-level discovery snapshots never imply chapter membership.
 * Missing/invalid/ambiguous/excess identifiers remain reachable under Ungrouped; repeated identifiers
 * combine rows without sorting or deduplicating source chapter identities.
 */
fun chapterGroups(chapters: List<MediaChapter>): ChapterGroups {
    val groups = linkedMapOf<ChapterGroupId, GroupAccumulator>()
    val entries = chapters.mapIndexed { sourceIndex, chapter ->
        val metadata = chapterGroupMetadata(chapter)
        val id = metadata?.id?.takeIf { it in groups || groups.size < MAX_CHAPTER_GROUPS }
        if (metadata != null && id != null) {
            val group = groups.getOrPut(id) { GroupAccumulator(metadata.name) }
            if (group.name == null) group.name = metadata.name
            group.chapterCount++
        }
        ChapterEntry(sourceIndex, chapter, id, if (id != null) metadata?.title ?: chapter.title else chapter.title)
    }
    if (groups.isEmpty()) return ChapterGroups(entries, emptyList())
    val ungroupedCount = entries.count { it.groupId == null }
    val choices = groups.map { (id, group) -> ChapterGroup(id, group.name ?: id.value, group.chapterCount) }
    return ChapterGroups(
        entries = if (ungroupedCount == 0) entries else entries.map { entry ->
            if (entry.groupId == null) entry.copy(groupId = UNGROUPED_CHAPTERS) else entry
        },
        groups = if (ungroupedCount == 0) choices else choices + ChapterGroup(UNGROUPED_CHAPTERS, null, ungroupedCount),
    )
}

/** Previous/next stays within the current edition and returns an original, never filtered, index. */
fun chapterAdjacentIndex(chapters: List<MediaChapter>, currentIndex: Int, delta: Int): Int? {
    require(delta == -1 || delta == 1) { "Chapter navigation requires a previous or next step." }
    if (currentIndex !in chapters.indices) return null
    val projection = chapterGroups(chapters)
    val entries = projection.entriesFor(projection.groupFor(currentIndex))
    val currentRow = entries.indexOfFirst { it.sourceIndex == currentIndex }
    return entries.getOrNull(currentRow + delta)?.sourceIndex
}

private data class ChapterGroupMetadata(val id: ChapterGroupId, val name: String?, val title: String? = null)

private fun chapterGroupMetadata(chapter: MediaChapter): ChapterGroupMetadata? {
    val group = chapter.group
    if (group != null && isMediaMetadataText(group.id)) {
        return ChapterGroupMetadata(
            ChapterGroupId(PORTABLE_GROUP_NAMESPACE, group.id.trim()),
            group.name?.takeIf { isMediaMetadataText(it) }?.trim(),
        )
    }
    val extensions = chapter.extensions
    boundedGroupField(extensions[CHAPTER_GROUP_ID_EXTENSION])?.let { id ->
        return ChapterGroupMetadata(ChapterGroupId(PORTABLE_GROUP_NAMESPACE, id),
            boundedGroupField(extensions[CHAPTER_GROUP_NAME_EXTENSION]))
    }
    var candidate: ChapterGroupMetadata? = null
    for ((key, value) in extensions) {
        if (!key.endsWith(GROUP_PATH_WORD_SUFFIX)) continue
        val namespace = key.removeSuffix(GROUP_PATH_WORD_SUFFIX)
        if (namespace.isEmpty() || namespace.length > MAX_GROUP_FIELD_LENGTH ||
            namespace.any { it !in 'a'..'z' && it !in 'A'..'Z' && it !in '0'..'9' && it !in "._-" }) continue
        val id = boundedGroupField(value) ?: continue
        // Map order must not decide which of two unrelated metadata conventions owns a chapter.
        if (candidate != null) return null
        candidate = ChapterGroupMetadata(ChapterGroupId(namespace, id),
            boundedGroupField(extensions["$namespace.group_name"]), boundedGroupField(extensions["$namespace.name"]))
    }
    return candidate
}

private class GroupAccumulator(var name: String?, var chapterCount: Int = 0)

private fun boundedGroupField(value: String?): String? = value?.takeIf {
    it.length <= MAX_GROUP_FIELD_LENGTH && it.none { character -> character < ' ' || character == '\u007f' }
}?.trim()?.takeIf { it.isNotEmpty() }
