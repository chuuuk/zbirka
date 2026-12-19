package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.remote.GitHubReleaseParser
import ua.zbirka.app.data.remote.GitHubReleaseUpdateChecker
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.ThemeModePreference
import ua.zbirka.app.domain.policy.SemanticVersionComparator
import java.io.File

class Release100FinalPolishTest {

    @Test
    fun defaultThemeIsLightAndOnboardingStartsUndismissed() {
        val defaults = AppSettings()
        assertEquals(ThemeModePreference.LIGHT, defaults.themeMode)
        assertFalse(defaults.aiOnboardingDismissed)
    }

    @Test
    fun semanticVersionComparatorDetectsNewerVersionsAccurately() {
        assertTrue(SemanticVersionComparator.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(SemanticVersionComparator.isNewerVersion("1.1.0", "1.0.9"))
        assertTrue(SemanticVersionComparator.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(SemanticVersionComparator.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(SemanticVersionComparator.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(SemanticVersionComparator.isNewerVersion("v0.9.9", "1.0.0"))
        assertEquals("1.2.3", SemanticVersionComparator.normalizeVersionName(" v1.2.3 "))
    }

    @Test
    fun gitHubReleaseParserExtractsVersionNotesAndApkAssetUrl() {
        val payload = """
            {
              "tag_name": "v1.1.0",
              "html_url": "https://github.com/chuuuk/zbirka/releases/tag/v1.1.0",
              "body": "Smooth animations and faster search.",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://github.com/chuuuk/zbirka/releases/download/v1.1.0/checksums.txt"
                },
                {
                  "name": "zbirka-1.1.0-release.apk",
                  "browser_download_url": "https://github.com/chuuuk/zbirka/releases/download/v1.1.0/zbirka-1.1.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubReleaseParser.parseLatestRelease(payload)
        assertNotNull(parsed)
        assertEquals("1.1.0", parsed!!.versionName)
        assertEquals("v1.1.0", parsed.tagName)
        assertEquals("Smooth animations and faster search.", parsed.releaseNotes)
        assertEquals("https://github.com/chuuuk/zbirka/releases/tag/v1.1.0", parsed.htmlUrl)
        assertEquals(
            "https://github.com/chuuuk/zbirka/releases/download/v1.1.0/zbirka-1.1.0-release.apk",
            parsed.downloadUrl,
        )
        assertNull(GitHubReleaseParser.parseLatestRelease("not-json"))
        assertEquals("https://github.com/chuuuk/zbirka", GitHubReleaseUpdateChecker.REPOSITORY_URL)
    }

    @Test
    fun release100VersionAboutCopyDomainPurityAndTokenDisciplineHold() {
        val gradleKts = if (File("app/build.gradle.kts").exists()) {
            File("app/build.gradle.kts").readText()
        } else {
            File("build.gradle.kts").readText()
        }
        assertTrue(gradleKts.contains("""val appVersionName = "1.4.3.1""""))
        assertTrue(gradleKts.contains("val appVersionCode = 35"))

        val ukXml = File("src/main/res/values-uk/strings.xml").readText()
        val enXml = File("src/main/res/values/strings.xml").readText()
        assertTrue(
            ukXml.contains("Збірка — це затишний простір для домашньої кулінарії"),
        )
        assertTrue(
            ukXml.contains("залишаючи тобі найприємніше — сам процес і тепло на кухні."),
        )
        assertTrue(enXml.contains("name=\"update_dialog_title\""))
        assertTrue(ukXml.contains("name=\"update_dialog_title\""))
        assertTrue(enXml.contains("name=\"about_link_linkedin\""))
        assertTrue(enXml.contains("name=\"about_link_github\""))
        assertTrue(enXml.contains("name=\"home_gemini_onboarding_title\""))
        assertTrue(ukXml.contains("name=\"home_gemini_onboarding_title\""))
        assertTrue(enXml.contains("name=\"home_gemini_onboarding_action\""))
        assertTrue(ukXml.contains("name=\"home_gemini_onboarding_action\""))

        // Pure Kotlin domain files must have zero Android/Compose/network imports
        listOf(
            "src/main/java/ua/zbirka/app/domain/model/AppUpdateModels.kt",
            "src/main/java/ua/zbirka/app/domain/policy/SemanticVersionComparator.kt",
            "src/main/java/ua/zbirka/app/domain/repository/AppUpdateRepository.kt",
            "src/main/java/ua/zbirka/app/domain/usecase/CheckForAppUpdateUseCase.kt",
        ).forEach { path ->
            val source = File(path).readText()
            assertFalse("No android.* import allowed in $path", source.contains("import android."))
            assertFalse("No androidx.* import allowed in $path", source.contains("import androidx."))
        }

        // Token discipline: no raw .dp or Color(0x...) in updated UI components
        listOf(
            "src/main/java/ua/zbirka/app/ui/components/AppUpdateDialog.kt",
            "src/main/java/ua/zbirka/app/ui/components/HomeSegmentSwitcher.kt",
            "src/main/java/ua/zbirka/app/ui/screens/SettingsScreen.kt",
            "src/main/java/ua/zbirka/app/ui/screens/RecipesHomeScreen.kt",
        ).forEach { path ->
            val source = File(path).readText()
            assertFalse("No raw Color(0x...) allowed in $path", source.contains("Color(0x"))
            assertFalse("No raw .dp literals allowed in $path", Regex("\\b\\d+\\.dp\\b").containsMatchIn(source))
        }

        // Bilingual README files exist with zero conflict markers
        val readmeEn = File("../README.md").readText()
        val readmeUk = File("../README.uk.md").readText()
        assertTrue(readmeEn.contains("refs/zbirka-icon.png"))
        assertTrue(readmeUk.contains("refs/zbirka-icon.png"))
        assertTrue(readmeEn.contains("Gemini API"))
        assertTrue(readmeUk.contains("Gemini API"))
        assertTrue(readmeEn.contains("https://www.linkedin.com/in/overchuk/"))
        assertTrue(readmeEn.contains("https://github.com/chuuuk/"))
        assertFalse(readmeEn.contains("<<<<<<<"))
        assertFalse(readmeUk.contains("<<<<<<<"))
    }
}
