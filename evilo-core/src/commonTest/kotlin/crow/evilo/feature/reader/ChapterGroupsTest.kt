package crow.evilo.feature.reader

import crow.evilo.model.MediaChapter
import crow.evilo.model.MediaChapterGroup
import crow.evilo.model.MediaId
import crow.evilo.model.MediaKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChapterGroupsTest {
    private val itemId = MediaId("example", MediaKind.MANGA, "work")

    @Test
    fun flatLegacyArraysKeepSourceOrderTitlesAndIdentityWithoutASelector() {
        val chapters = listOf(chapter("late", number = 100.0), chapter("early", number = 1.0))
        val projection = chapterGroups(chapters)
        assertTrue(projection.groups.isEmpty())
        assertEquals(listOf(0, 1), projection.entriesFor(null).map { it.sourceIndex })
        assertEquals(chapters.map { it.title }, projection.entries.map { it.displayTitle })
        projection.entries.forEachIndexed { index, entry -> assertSame(chapters[index], entry.chapter) }
        assertNull(projection.groupFor(0))
        assertNull(projection.groupFor(-1))
        assertNull(projection.groupFor(2))
        assertTrue(chapterGroups(emptyList()).entries.isEmpty())
    }

    @Test
    fun copyMangaCollectionsUseActualExtensionsAndGlobalIndexesNotChapterNumbers() {
        val chapters = listOf(
            copyChapter("main-2", "default", "Main", "Chapter two", number = 2.0),
            copyChapter("color-1", "color", "Full color", "Chapter one", number = 1.0),
            copyChapter("main-1", "default", "Main", "Chapter one", number = 1.0),
            copyChapter("other", "extra", "Other", "Extra"),
            copyChapter("translation", "translation-a", "Translation A", "Chapter one"),
        )
        val projection = chapterGroups(chapters)
        assertEquals(listOf("default", "color", "extra", "translation-a"), projection.groups.map { it.id.value })
        assertEquals(listOf("Main", "Full color", "Other", "Translation A"), projection.groups.map { it.name })
        assertEquals(listOf(0, 2), projection.entriesFor(projection.groups[0].id).map { it.sourceIndex })
        val colorEntry = projection.entriesFor(projection.groups[1].id).single()
        assertEquals(1, colorEntry.sourceIndex)
        assertEquals("Chapter one", colorEntry.displayTitle)
        assertEquals("Full color: Chapter one", colorEntry.chapter.title)
        assertSame(chapters[1], colorEntry.chapter)
        assertEquals(chapters, projection.entriesFor(null).map { it.chapter })
    }

    @Test
    fun futureSourcesCanOptIntoPortableFieldsWithoutCopyMangaOrTitleHeuristics() {
        val chapters = listOf(
            chapter("one", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to "edition", CHAPTER_GROUP_NAME_EXTENSION to "Edition")),
            chapter("two", title = "Full color: Not metadata"),
        )
        val projection = chapterGroups(chapters)
        assertEquals(ChapterGroupId("chapter.group", "edition"), projection.groups.first().id)
        assertEquals("Edition", projection.groups.first().name)
        assertEquals(listOf(0), projection.entriesFor(projection.groups.first().id).map { it.sourceIndex })
        assertEquals("Full color: Not metadata", projection.entries.last().displayTitle)
        assertEquals(listOf(1), projection.entriesFor(projection.groups.last().id).map { it.sourceIndex })
    }

    @Test
    fun typedGroupsTakePrecedenceAndShareIdsWithLegacyPortableFields() {
        val typed = chapter("typed", title = "Ignored label: Raw title", extensions = mapOf(
            CHAPTER_GROUP_ID_EXTENSION to "also-ignored", CHAPTER_GROUP_NAME_EXTENSION to "Ignored portable label",
            "copymanga.group_path_word" to "ignore", "copymanga.group_name" to "Ignored label", "copymanga.name" to "Raw title",
        )).copy(group = MediaChapterGroup("edition", "Typed edition"))
        val chapters = listOf(typed, copyChapter("namespaced", "edition", "Separate", "Namespaced title"),
            chapter("portable", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to "edition")))
        val projection = chapterGroups(chapters)
        assertEquals(listOf(ChapterGroupId("chapter.group", "edition"), ChapterGroupId("copymanga", "edition")),
            projection.groups.map { it.id })
        assertEquals("Typed edition", projection.groups.first().name)
        assertEquals(listOf(0, 2), projection.entriesFor(projection.groups.first().id).map { it.sourceIndex })
        assertEquals(2, chapterAdjacentIndex(chapters, 0, 1))
        assertEquals(typed.title, projection.entries.first().displayTitle)
        assertSame(typed, projection.entries.first().chapter)
    }

    @Test
    fun unusableTypedIdFallsBackButAnAbsentNameDoesNotBorrowAnExtensionLabel() {
        val chapters = listOf(
            copyChapter("legacy-fallback", "legacy", "Legacy edition", "Original").copy(group = MediaChapterGroup(" ")),
            chapter("id-as-name", extensions = mapOf(CHAPTER_GROUP_NAME_EXTENSION to "Ignored label"))
                .copy(group = MediaChapterGroup("new-edition")),
        )
        val projection = chapterGroups(chapters)
        assertEquals(listOf("Legacy edition", "new-edition"), projection.groups.map { it.name })
        assertEquals(listOf("Original", "id-as-name"), projection.entries.map { it.displayTitle })
    }

    @Test
    fun missingIdentifiersRemainReachableInLocalizedUngroupedChoice() {
        val chapters = listOf(
            chapter("before", extensions = mapOf("copymanga.group_name" to "Orphan name")),
            copyChapter("grouped", "default", "Main", "Grouped"),
            chapter("after", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to " ", CHAPTER_GROUP_NAME_EXTENSION to "Name only")),
        )
        val projection = chapterGroups(chapters)
        val ungrouped = projection.groups.last()
        assertNull(ungrouped.name)
        assertEquals(2, ungrouped.chapterCount)
        assertEquals(listOf(0, 2), projection.entriesFor(ungrouped.id).map { it.sourceIndex })
        assertEquals(ungrouped.id, projection.groupFor(0))
        assertEquals(listOf(0, 1, 2), projection.entriesFor(null).map { it.sourceIndex })
    }

    @Test
    fun repeatedGroupIdentifiersKeepEveryChapterAndTheFirstNonblankLabel() {
        val chapters = listOf(
            chapter("same", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to "duplicate")),
            chapter("same", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to "duplicate", CHAPTER_GROUP_NAME_EXTENSION to "First label")),
            chapter("last", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to "duplicate", CHAPTER_GROUP_NAME_EXTENSION to "Conflicting label")),
        )
        val projection = chapterGroups(chapters)
        val group = projection.groups.single()
        assertEquals("First label", group.name)
        assertEquals(3, group.chapterCount)
        assertEquals(listOf(0, 1, 2), projection.entriesFor(group.id).map { it.sourceIndex })
        assertEquals(listOf("same", "same", "last"), projection.entries.map { it.chapter.id })
        projection.entries.forEachIndexed { index, entry -> assertSame(chapters[index], entry.chapter) }
    }

    @Test
    fun identifiersAreNamespacedAndPortableFieldsTakePrecedenceAsAPair() {
        val projection = chapterGroups(listOf(
            chapter("portable", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to "default",
                "copymanga.group_path_word" to "ignored", "copymanga.group_name" to "Must not be borrowed", "copymanga.name" to "Not a portable title")),
            copyChapter("copy", "default", "Main", "Actual title"),
        ))
        assertEquals(listOf("chapter.group", "copymanga"), projection.groups.map { it.id.namespace })
        assertEquals("default", projection.groups.first().name)
        assertEquals("portable", projection.entries.first().displayTitle)
        assertEquals(1, projection.entriesFor(projection.groups.first().id).size)
        assertEquals(1, projection.entriesFor(projection.groups.last().id).size)
    }

    @Test
    fun invalidOrOversizedMetadataFallsBackWithoutRejectingTheChapterArray() {
        val projection = chapterGroups(listOf(
            chapter("oversized", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to "x".repeat(513))),
            chapter("control", extensions = mapOf("copymanga.group_path_word" to "line\nbreak")),
            copyChapter("valid", " valid ", "\tinvalid label", "x".repeat(513)),
        ))
        assertEquals("valid", projection.groups.first().id.value)
        assertEquals("valid", projection.groups.first().name)
        assertEquals(projection.entries.last().chapter.title, projection.entries.last().displayTitle)
        assertEquals(listOf(0, 1), projection.entriesFor(projection.groups.last().id).map { it.sourceIndex })
        assertEquals(listOf(0, 1, 2), projection.entriesFor(ChapterGroupId("unknown", "removed")).map { it.sourceIndex })
    }

    @Test
    fun groupCountIsBoundedAndOverflowChaptersRemainInSourceOrder() {
        val chapters = List(66) { index -> chapter("chapter-$index", extensions = mapOf(CHAPTER_GROUP_ID_EXTENSION to "group-$index")) }
        val projection = chapterGroups(chapters)
        assertEquals(64, projection.groups.count { it.name != null })
        assertEquals(listOf(64, 65), projection.entriesFor(projection.groups.last().id).map { it.sourceIndex })
        assertEquals(chapters, projection.entriesFor(null).map { it.chapter })
    }

    @Test
    fun arbitrarySourceNamespacesUseOnlyTheirOwnGroupFieldsAndRawTitle() {
        val chapters = listOf(
            chapter("edition-one", "Color: One", extensions = mapOf(
                "fictional-source.group_path_word" to "color", "fictional-source.group_name" to "Color",
                "fictional-source.name" to "One", "unrelated.group_name" to "Wrong label")),
            chapter("edition-two", extensions = mapOf("another.group_path_word" to "color",
                "another.group_name" to "Different edition")),
        )
        val projection = chapterGroups(chapters)
        assertEquals(listOf("fictional-source", "another"), projection.groups.map { it.id.namespace })
        assertEquals(listOf("Color", "Different edition"), projection.groups.map { it.name })
        assertEquals("One", projection.entries.first().displayTitle)
        assertEquals(listOf(0), projection.entriesFor(projection.groups.first().id).map { it.sourceIndex })
        projection.entries.forEachIndexed { index, entry -> assertSame(chapters[index], entry.chapter) }
    }

    @Test
    fun ambiguousNamespacesNeverDependOnExtensionMapOrder() {
        val fields = linkedMapOf("one.group_path_word" to "a", "two.group_path_word" to "b",
            "one.group_name" to "One", "two.group_name" to "Two")
        val projection = chapterGroups(listOf(chapter("one", extensions = fields),
            chapter("two", extensions = fields.entries.reversed().associate { it.toPair() })))
        assertTrue(projection.groups.isEmpty())
        assertTrue(projection.entries.all { it.groupId == null })
        val portable = chapterGroups(listOf(chapter("portable", extensions = fields + mapOf(
            CHAPTER_GROUP_ID_EXTENSION to "explicit", CHAPTER_GROUP_NAME_EXTENSION to "Explicit"))))
        assertEquals(ChapterGroupId("chapter.group", "explicit"), portable.groups.single().id)
    }

    @Test
    fun sourceMetadataCannotCollideWithHostUngroupedChoice() {
        val projection = chapterGroups(listOf(chapter("source", extensions = mapOf(
            "host.group_path_word" to "ungrouped", "host.group_name" to "Source edition")), chapter("missing")))
        assertEquals(2, projection.groups.size)
        assertEquals(listOf(0), projection.entriesFor(projection.groups.first().id).map { it.sourceIndex })
        assertEquals(listOf(1), projection.entriesFor(projection.groups.last().id).map { it.sourceIndex })
    }

    @Test
    fun adjacentChapterIndexesStayWithinEditionInOriginalSourceOrder() {
        val chapters = listOf(copyChapter("main-two", "default", "Main", "Two", number = 2.0),
            copyChapter("color", "color", "Full color", "One"),
            copyChapter("main-one", "default", "Main", "One", number = 1.0),
            chapter("ungrouped-one"), copyChapter("translation", "translation", "Translation", "One"),
            chapter("ungrouped-two"))
        assertEquals(2, chapterAdjacentIndex(chapters, 0, 1))
        assertEquals(0, chapterAdjacentIndex(chapters, 2, -1))
        assertNull(chapterAdjacentIndex(chapters, 2, 1))
        assertNull(chapterAdjacentIndex(chapters, 0, -1))
        assertNull(chapterAdjacentIndex(chapters, 1, -1))
        assertNull(chapterAdjacentIndex(chapters, 1, 1))
        assertEquals(5, chapterAdjacentIndex(chapters, 3, 1))
        assertEquals(3, chapterAdjacentIndex(chapters, 5, -1))
        assertNull(chapterAdjacentIndex(chapters, 4, 1))
    }

    @Test
    fun adjacentLegacyChaptersKeepFlatOrderAndInvalidIndexesHaveNoTarget() {
        val chapters = listOf(chapter("later", number = 100.0), chapter("earlier", number = 1.0))
        assertEquals(1, chapterAdjacentIndex(chapters, 0, 1))
        assertEquals(0, chapterAdjacentIndex(chapters, 1, -1))
        assertNull(chapterAdjacentIndex(chapters, 0, -1))
        assertNull(chapterAdjacentIndex(chapters, 1, 1))
        assertNull(chapterAdjacentIndex(chapters, -1, 1))
        assertNull(chapterAdjacentIndex(chapters, 2, -1))
        assertNull(chapterAdjacentIndex(emptyList(), 0, 1))
    }

    @Test
    fun aMissingRawCopyMangaTitleDoesNotStripOrGuessPrefixes() {
        val original = chapter("chapter", title = "Full color: unchanged", extensions = mapOf(
            "copymanga.group_path_word" to "color", "copymanga.group_name" to "Full color"))
        val entry = chapterGroups(listOf(original)).entries.single()
        assertEquals(original.title, entry.displayTitle)
        assertSame(original, entry.chapter)
    }

    private fun chapter(id: String, title: String = id, number: Double? = null, extensions: Map<String, String> = emptyMap()) =
        MediaChapter(itemId, id, title, "https://media.example/$id", number, extensions)

    private fun copyChapter(id: String, group: String, name: String, rawTitle: String, number: Double? = null) =
        chapter(id, "$name: $rawTitle", number, mapOf(
            "copymanga.group_path_word" to group, "copymanga.group_name" to name, "copymanga.name" to rawTitle))
}
