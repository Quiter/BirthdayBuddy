package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.about

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontWeight
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class PrivacyPolicyMarkdownTest {

    @Test
    fun parseMarkdownBlocks_parsesHeadingsBulletsDividersAndInlineFormatting() {
        val markdown = """
            # Datenschutzerklärung

            ## Allgemeines
            * **Lokal**: Daten bleiben auf dem Gerät.
            ---
            Siehe [Website](https://example.com) für **Details**.
            ***
        """.trimIndent()

        val blocks = parseMarkdownBlocks(markdown, linkColor = Color.Blue)

        assertThat(blocks).hasSize(6)
        assertThat(blocks[0]).isEqualTo(MarkdownBlock.Heading1("Datenschutzerklärung"))
        assertThat(blocks[1]).isEqualTo(MarkdownBlock.Heading2("Allgemeines"))

        val bullet = blocks[2] as MarkdownBlock.BulletItem
        assertThat(bullet.text.text).isEqualTo("Lokal: Daten bleiben auf dem Gerät.")
        assertThat(bullet.text.spanStyles.any { it.item.fontWeight == FontWeight.Bold }).isTrue()

        assertThat(blocks[3]).isEqualTo(MarkdownBlock.Divider)

        val paragraph = blocks[4] as MarkdownBlock.Paragraph
        assertThat(paragraph.text.text).isEqualTo("Siehe Website für Details.")
        val links = paragraph.text.getLinkAnnotations(0, paragraph.text.length)
        assertThat(links).hasSize(1)
        assertThat((links.first().item as LinkAnnotation.Url).url).isEqualTo("https://example.com")

        assertThat(blocks[5]).isEqualTo(MarkdownBlock.Divider)
    }

    @Test
    fun rawEnglishPrivacyPolicy_matchesRootPrivacyPolicyAndRendersCleanly() {
        val rawEnText = resolveProjectFile("app/src/main/res/raw/privacy_policy.md").readText()
        val rootPolicyText = resolveProjectFile("PrivacyPolicy").readText()

        assertThat(rawEnText).isEqualTo(rootPolicyText)
        assertValidPrivacyPolicyMarkdown(
            rawMarkdown = rawEnText,
            expectedTitle = "Privacy Policy",
        )
    }

    @Test
    fun rawGermanPrivacyPolicy_rendersCleanlyWithoutUnsupportedSyntaxOrLegacyTerms() {
        val rawDeText = resolveProjectFile("app/src/main/res/raw-de/privacy_policy.md").readText()

        assertValidPrivacyPolicyMarkdown(
            rawMarkdown = rawDeText,
            expectedTitle = "Datenschutzerklärung",
        )
    }

    private fun assertValidPrivacyPolicyMarkdown(
        rawMarkdown: String,
        expectedTitle: String,
    ) {
        // Ensure legacy Terms & Conditions boilerplate is completely gone
        assertThat(rawMarkdown).doesNotContain("Terms & Conditions")
        assertThat(rawMarkdown).doesNotContain("Allgemeine Geschäftsbedingungen")
        assertThat(rawMarkdown).doesNotContain("App Privacy Policy Generator")
        assertThat(rawMarkdown).doesNotContain("https://policies.google.com/terms")

        // Ensure no unsupported Markdown syntax is present (### headings, - bullets, `code`)
        rawMarkdown.lineSequence().map { it.trim() }.forEach { line ->
            assertThat(line.startsWith("###")).isFalse()
            assertThat(line.startsWith("- ")).isFalse()
            assertThat(line).doesNotContain("`")
            val boldDelimiterCount = Regex("\\*\\*").findAll(line).count()
            assertThat(boldDelimiterCount % 2).isEqualTo(0)
        }

        val blocks = parseMarkdownBlocks(rawMarkdown, linkColor = Color.Blue)

        assertThat(blocks.first()).isEqualTo(MarkdownBlock.Heading1(expectedTitle))
        assertThat(blocks.filterIsInstance<MarkdownBlock.Heading2>()).hasSize(8)
        assertThat(blocks.filterIsInstance<MarkdownBlock.BulletItem>()).isNotEmpty()
        assertThat(blocks.filterIsInstance<MarkdownBlock.Paragraph>()).isNotEmpty()
        assertThat(blocks).contains(MarkdownBlock.Divider)

        // Verify headings contain no raw inline Markdown markers
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading1 -> {
                    assertThat(block.text).doesNotContain("**")
                    assertThat(block.text).doesNotContain("](")
                }
                is MarkdownBlock.Heading2 -> {
                    assertThat(block.text).doesNotContain("**")
                    assertThat(block.text).doesNotContain("](")
                }
                is MarkdownBlock.BulletItem -> {
                    assertThat(block.text.text).doesNotContain("**")
                    assertThat(block.text.text).doesNotContain("](")
                }
                is MarkdownBlock.Paragraph -> {
                    assertThat(block.text.text).doesNotContain("**")
                    assertThat(block.text.text).doesNotContain("](")
                }
                MarkdownBlock.Divider -> Unit
            }
        }

        // Verify contact email link and GPLv3 license link are parsed properly
        val extractedUrls = blocks.flatMap { block ->
            val annotated = when (block) {
                is MarkdownBlock.BulletItem -> block.text
                is MarkdownBlock.Paragraph -> block.text
                else -> null
            }
            annotated?.getLinkAnnotations(0, annotated.length)
                ?.mapNotNull { (it.item as? LinkAnnotation.Url)?.url }
                .orEmpty()
        }
        assertThat(extractedUrls).contains("mailto:geburtstagsbuddy@gmail.com")
        assertThat(extractedUrls).contains("https://www.gnu.org/licenses/gpl-3.0.html")
    }

    private fun resolveProjectFile(relativeFromRoot: String): File {
        val candidates = listOf(
            File(relativeFromRoot),
            File("..", relativeFromRoot),
        )
        val file = candidates.firstOrNull { it.isFile }
        assertThat(file).isNotNull()
        return file!!
    }
}
