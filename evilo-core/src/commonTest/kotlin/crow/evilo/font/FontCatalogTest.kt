package crow.evilo.font

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class FontCatalogTest {
    @Test
    fun releaseAttachmentsAndObservedCdnPathsAreApprovedButOtherOriginsAndPathsAreNot() {
        assertTrue(FontCatalog.approvesDownloadUrl(FontCatalog.fonts.first { !it.isSystem }.downloadUrl!!))
        assertTrue(FontCatalog.approvesDownloadUrl("https://gitee.com/natsuki486/fonts/attach_files/3796681/download/ChillRoundM.ttf"))
        assertTrue(FontCatalog.approvesDownloadUrl("https://foruda.gitee.com/attach_file/1795402133914134597/chillroundm.ttf?token=temporary"))
        assertFalse(FontCatalog.approvesDownloadUrl("https://other.example/attach_file/1/chillroundm.ttf"))
        assertFalse(FontCatalog.approvesDownloadUrl("https://gitee.com/other/fonts/attach_files/1/download/ChillRoundM.ttf"))
        assertFalse(FontCatalog.approvesDownloadUrl("https://foruda.gitee.com/attach_file/1/other.ttf"))
        assertFalse(FontCatalog.approvesDownloadUrl("https://gitee.com:444/natsuki486/fonts/releases/download/v1.0.0/ChillRoundM.ttf"))
        assertFailsWith<IllegalArgumentException> {
            FontCatalog.approvesDownloadUrl("https://user:password@gitee.com/natsuki486/fonts/releases/download/v1.0.0/ChillRoundM.ttf")
        }
        assertFailsWith<IllegalArgumentException> {
            FontCatalog.approvesDownloadUrl("http://gitee.com/natsuki486/fonts/releases/download/v1.0.0/ChillRoundM.ttf")
        }
    }
}
