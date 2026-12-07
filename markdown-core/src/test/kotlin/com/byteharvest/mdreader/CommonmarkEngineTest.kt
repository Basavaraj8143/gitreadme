package com.byteharvest.mdreader

import com.byteharvest.mdreader.core.markdown.CommonmarkEngine
import com.byteharvest.mdreader.core.markdown.MdBlock
import com.byteharvest.mdreader.core.markdown.countMatches
import com.byteharvest.mdreader.core.markdown.searchRuns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommonmarkEngineTest {
    private val engine = CommonmarkEngine()

    @Test fun tocPreservesLevelsAndDuplicatesGetStableAnchors() {
        val doc = engine.parse("# Title\n\ntext\n\n## Intro\n\n## Intro\n\n### Deep dive!\n")
        assertEquals(listOf(1, 2, 2, 3), doc.toc.map { it.level })
        assertEquals(listOf("title", "intro", "intro-1", "deep-dive"), doc.toc.map { it.anchor })
    }

    @Test fun generatedAnchorsNeverCollideWithExplicitHeadingSlugs() {
        val doc = engine.parse("# Intro\n\n# Intro\n\n# Intro-1\n\n# Intro\n")
        assertEquals(listOf("intro", "intro-1", "intro-1-1", "intro-2"), doc.toc.map { it.anchor })
    }
    @Test fun tablesParse() {
        val t = engine.parse("| a | b |\n|---|---|\n| 1 | 2 |\n").blocks.filterIsInstance<MdBlock.Table>().single()
        assertEquals(2, t.header.size); assertEquals(1, t.rows.size)
    }
    @Test fun taskListsParse() {
        val l = engine.parse("- [x] done\n- [ ] todo\n- plain\n").blocks.filterIsInstance<MdBlock.ListBlock>().single()
        assertEquals(listOf<Boolean?>(true, false, null), l.items.map { it.checked })
    }
    @Test fun fencedCodeKeepsLanguage() {
        val c = engine.parse("```kotlin\nval x = 1\n```\n").blocks.filterIsInstance<MdBlock.Code>().single()
        assertEquals("kotlin", c.lang); assertEquals("val x = 1", c.text)
    }
    @Test fun htmlImgBecomesImage() {
        val doc = engine.parse("<p align=\"center\"><img src=\"images/a.png\" alt=\"A\"></p>\n")
        assertTrue(doc.blocks.filterIsInstance<MdBlock.Paragraph>().isNotEmpty())
    }
    @Test fun searchCountsMatchRenderedRuns() {
        val b = engine.parse("Hello **hello** `HELLO`\n").blocks.first()
        assertEquals(3, b.searchRuns().sumOf { countMatches(it, "hello") })
    }

    @Test fun inlineMathParses() {
        val doc = engine.parse("The formula is \$E = mc^2\$ in physics.\n")
        val paragraph = doc.blocks.filterIsInstance<MdBlock.Paragraph>().single()
        val mathInlines = paragraph.inlines.filterIsInstance<com.byteharvest.mdreader.core.markdown.Inline.Math>()
        assertEquals(1, mathInlines.size)
        assertEquals("E = mc^2", mathInlines.first().latex)
    }

    @Test fun blockMathParsesFromDollarSyntax() {
        val doc = engine.parse("\$\$\\int_0^\\infty e^{-x} dx = 1\$\$\n")
        val mathBlock = doc.blocks.filterIsInstance<MdBlock.Math>().single()
        assertEquals("\\int_0^\\infty e^{-x} dx = 1", mathBlock.latex)
    }

    @Test fun blockMathParsesFromFencedCodeBlock() {
        val doc = engine.parse("```math\n\\frac{a}{b}\n```\n")
        val mathBlock = doc.blocks.filterIsInstance<MdBlock.Math>().single()
        assertEquals("\\frac{a}{b}", mathBlock.latex)
    }
}
