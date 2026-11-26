package crow.evilo.font

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FontCatalogTest {
    @Test
    fun manifestAndLockReplaceTheCatalogAndResolveLocalizedText() {
        val catalog = FontCatalog.parseManifest(manifest(), lock())!!
        val font = catalog.fonts.first { it.id == "test-font" }
        assertEquals("Test", font.text(listOf("en")).name)
        assertEquals("測試", font.text(listOf("zh-Hant")).name)
        assertEquals("測試", font.text(listOf("zh-HK")).name)
        assertEquals(listOf("https://gitee.com/natsuki486/fonts/releases/download/v2.0.0/Test.ttf"), font.downloadUrls)
        assertEquals(64L, font.size)
        assertEquals("0".repeat(64), font.sha256)
        assertEquals(400, font.weight)
        assertEquals("https://gitee.com/natsuki486/fonts/releases/tag/v2.0.0", catalog.releaseUrl)
        // Parsing does not mutate another environment's bundled snapshot.
        assertFalse(FontCatalog.fonts.any { it.id == "test-font" })
    }

    @Test
    fun invalidConfigurationOrLockKeepsThePreviousCatalog() {
        val before = FontCatalog.fonts
        assertNull(FontCatalog.parseManifest(manifest(schemaVersion = 1), lock()))
        assertNull(FontCatalog.parseManifest(manifest(fileName = "../Test.ttf"), lock()))
        assertNull(FontCatalog.parseManifest(manifest(tag = "../v2"), lock()))
        assertNull(FontCatalog.parseManifest(manifest(mirrors = """["http://gitee.com/natsuki486/fonts/releases/download/{tag}/{file}"]"""), lock()))
        assertNull(FontCatalog.parseManifest(manifest(mirrors = """["https://other.example/releases/{tag}/{file}"]"""), lock()))
        assertNull(FontCatalog.parseManifest(manifest(), lock(key = "other/Test.ttf")))
        assertNull(FontCatalog.parseManifest(manifest(), lock(size = 0L)))
        assertNull(FontCatalog.parseManifest(manifest(), lock(sha256 = "0".repeat(63))))
        assertNull(FontCatalog.parseManifest(manifest(), lock(weight = 0)))
        assertEquals(before, FontCatalog.fonts)
    }

    @Test
    fun manifestAndLockUrlsAcceptGiteeAndItsSignedRawCdnOnly() {
        for (url in listOf(FontCatalog.MANIFEST_URL, FontCatalog.LOCK_URL, FontCatalog.MANIFEST_SIGNATURE_URL, FontCatalog.LOCK_SIGNATURE_URL)) {
            assertTrue(FontCatalog.approvesManifestUrl(url))
            assertTrue(FontCatalog.approvesManifestUrl(url.replace(
                "https://gitee.com", "https://raw.giteeusercontent.com") + "?signature=temporary"))
            assertFalse(FontCatalog.approvesManifestUrl(url.replace(
                "https://gitee.com", "https://raw.giteeusercontent.com") + "?other=temporary"))
        }
        assertFalse(FontCatalog.approvesManifestUrl("https://gitee.com/natsuki486/fonts/raw/main/other.json"))
        assertFalse(FontCatalog.approvesManifestUrl("https://evil.example/natsuki486/fonts/raw/main/fonts.json"))
    }

    @Test
    fun repositorySignaturesRequireExactBytesAndFileDomain() {
        // Exact public signed fixtures from the supplied read-only repository.
        val manifest = """{
  "schemaVersion": 2,
  "releaseUrl": "https://gitee.com/natsuki486/fonts/releases/tag/v1.0.0",
  "mirrors": [
    "https://gitee.com/natsuki486/fonts/releases/download/{tag}/{file}"
  ],
  "fonts": [
    {
      "id": "hanchan-half-round",
      "files": [
        {
          "fileName": "ChillRoundM.ttf",
          "tag": "v1.0.0"
        }
      ],
      "i18n": {
        "zh-Hans": {
          "name": "寒蝉半圆体",
          "author": "寒蝉字库",
          "desc": "笔画收圆、字面偏窄，适合正文。"
        },
        "zh-Hant": {
          "name": "寒蟬半圓體",
          "author": "寒蟬字庫",
          "desc": "筆畫收圓、字面偏窄，適合正文。"
        },
        "en": {
          "name": "Chill Round M · Half Round",
          "author": "Hanchan Fonts",
          "desc": "Rounded stroke ends with a narrow face for body text."
        }
      }
    },
    {
      "id": "hanchan-full-round",
      "files": [
        {
          "fileName": "ChillRoundF.ttf",
          "tag": "v1.0.0"
        }
      ],
      "i18n": {
        "zh-Hans": {
          "name": "寒蝉全圆体",
          "author": "寒蝉字库",
          "desc": "笔画与转折全部收圆，圆润度更高。"
        },
        "zh-Hant": {
          "name": "寒蟬全圓體",
          "author": "寒蟬字庫",
          "desc": "筆畫與轉折全部收圓，圓潤度更高。"
        },
        "en": {
          "name": "Chill Round F · Full Round",
          "author": "Hanchan Fonts",
          "desc": "Fully rounded strokes and corners for a softer texture."
        }
      }
    },
    {
      "id": "lxgw-wenkai",
      "files": [
        {
          "fileName": "LXGWWenKaiLite-Medium.ttf",
          "tag": "v1.0.0"
        }
      ],
      "i18n": {
        "zh-Hans": {
          "name": "霞鹜文楷",
          "author": "LXGW",
          "desc": "楷体风格，笔画带书写感。"
        },
        "zh-Hant": {
          "name": "霞鶩文楷",
          "author": "LXGW",
          "desc": "楷體風格，筆畫帶書寫感。"
        },
        "en": {
          "name": "LXGW WenKai Lite",
          "author": "LXGW",
          "desc": "Handwritten regular-script letterforms."
        }
      }
    },
    {
      "id": "canger-jin-kai-01-w04",
      "files": [
        {
          "fileName": "CangerJinKai01-W04.ttf",
          "tag": "v1.0.0"
        }
      ],
      "i18n": {
        "zh-Hans": {
          "name": "仓耳今楷 01 W04",
          "author": "仓耳字库",
          "desc": "现代楷体，字面清秀，适合正文。"
        },
        "zh-Hant": {
          "name": "倉耳今楷 01 W04",
          "author": "倉耳字庫",
          "desc": "現代楷體，字面清秀，適合正文。"
        },
        "en": {
          "name": "Tsanger JinKai 01 W04",
          "author": "Tsanger Fonts",
          "desc": "Contemporary regular script with a clean, readable face."
        }
      }
    }
  ]
}
"""
        val lock = """{
  "schemaVersion": 2,
  "files": {
    "hanchan-half-round/ChillRoundM.ttf": {
      "size": 6515060,
      "sha256": "a7d2fb200b7336cbf7171c2205b7e4d75fdcf11f936da8a8e645cb061e7f0024",
      "weight": 400
    },
    "hanchan-full-round/ChillRoundF.ttf": {
      "size": 9611828,
      "sha256": "ebeb471ae9778a26012a18136f8a9ae99450832cd8bb259265684720d60839f0",
      "weight": 400
    },
    "lxgw-wenkai/LXGWWenKaiLite-Medium.ttf": {
      "size": 13801408,
      "sha256": "9282063131640c9558a102560cf6d6f8ecc4bb441e74f2bcff032ce4786238d0",
      "weight": 500
    },
    "canger-jin-kai-01-w04/CangerJinKai01-W04.ttf": {
      "size": 18830960,
      "sha256": "40f10ed5310d69207b008eb3688fe2a5ae7483584998c637ee3207948aaa7836",
      "weight": 400
    }
  }
}
"""
        val manifestSignature = "2e815d60dc0fe4d3a8324422203b58775510677ecd9da3e3812e9f24308398ae463cd257ad6e481c71963f2306edfc533e1beeab10ef0d4f98fdff64cc44ca0d"
        val lockSignature = "083234abe97ce707dbf21446400f2c16f6ce3e1777a4df4343756ccfcf538e3b5580446e11b2570b5c121e364a03ec0c1d6b649d3b67181053cc9268448d2209"
        assertTrue(FontCatalog.verifySignature("fonts.json", manifest.encodeToByteArray(), manifestSignature))
        assertTrue(FontCatalog.verifySignature("fonts.lock.json", lock.encodeToByteArray(), lockSignature))
        assertFalse(FontCatalog.verifySignature("fonts.lock.json", manifest.encodeToByteArray(), manifestSignature))
        assertFalse(FontCatalog.verifySignature("fonts.json", (manifest + " ").encodeToByteArray(), manifestSignature))
        assertFalse(FontCatalog.verifySignature("fonts.json", manifest.encodeToByteArray(), "0".repeat(128)))
        assertFalse(FontCatalog.verifySignature("fonts.json", manifest.encodeToByteArray(), "missing"))
    }

    private fun manifest(
        fileName: String = "Test.ttf",
        tag: String = "v2.0.0",
        mirrors: String = """["https://gitee.com/natsuki486/fonts/releases/download/{tag}/{file}"]""",
        schemaVersion: Int = 2,
    ) = """
        {
          "schemaVersion": $schemaVersion,
          "releaseUrl": "https://gitee.com/natsuki486/fonts/releases/tag/v2.0.0",
          "mirrors": $mirrors,
          "fonts": [
            {
              "id": "test-font",
              "files": [
                { "fileName": "$fileName", "tag": "$tag" }
              ],
              "i18n": {
                "zh-Hant": { "name": "測試", "author": "作者", "desc": "測試字體" },
                "en": { "name": "Test", "author": "Author", "desc": "Fixture font" }
              }
            }
          ]
        }
    """.trimIndent()

    private fun lock(
        key: String = "test-font/Test.ttf",
        size: Long = 64L,
        sha256: String = "0".repeat(64),
        weight: Int = 400,
        schemaVersion: Int = 2,
    ) = """
        {
          "schemaVersion": $schemaVersion,
          "files": { "$key": { "size": $size, "sha256": "$sha256", "weight": $weight } }
        }
    """.trimIndent()
}
