package com.musheer360.swiftslate.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkReaderTest {

    @Test
    fun finds_links_and_trims_trailing_punctuation() {
        val links = LinkReader.findLinks(
            "look at https://frognonymous.neocities.org/breakingnews/21_Bawgville_Bugle. and (https://example.com/x), https://example.com/x"
        )
        assertEquals(
            listOf("https://frognonymous.neocities.org/breakingnews/21_Bawgville_Bugle", "https://example.com/x"),
            links
        )
    }

    @Test
    fun text_without_links_comes_back_untouched() {
        assertEquals("hey frawg, no links today", LinkReader.attachPages("hey frawg, no links today"))
    }

    @Test
    fun html_is_stripped_to_readable_words() {
        val html = """<html><head><title>The Bawgville Bugle &amp; Friends</title><style>body{color:red}</style>
            <script>var x = "<p>hidden</p>";</script></head><body><h1>Issue 21</h1>
            <p>Frawg&#39;s jacket is <b>not</b> for sale.</p><img src="a.png" alt="Gretchen with crystal ball">
            <ul><li>Item one</li><li>Item two</li></ul><!-- secret --><div>Bye&nbsp;now</div></body></html>"""
        val page = LinkReader.htmlToPage(html)
        assertEquals("The Bawgville Bugle & Friends", page.title)
        assertTrue(page.text.contains("Issue 21\n"))
        assertTrue(page.text.contains("Frawg's jacket is not for sale."))
        assertTrue(page.text.contains("[picture: Gretchen with crystal ball]"))
        assertTrue(page.text.contains("• Item one"))
        assertTrue(page.text.contains("Bye now"))
        assertFalse(page.text.contains("hidden"))
        assertFalse(page.text.contains("secret"))
        assertFalse(page.text.contains("color:red"))
        assertFalse(page.cut)
    }

    @Test
    fun long_pages_are_cut_and_marked() {
        val page = LinkReader.htmlToPage("<p>" + "croak ".repeat(5_000) + "</p>")
        assertEquals(LinkReader.MAX_PAGE_CHARS, page.text.length)
        assertTrue(page.cut)
        assertTrue(LinkReader.pageBlock("https://x.org", page).contains("only the first part fit"))
    }

    @Test
    fun a_failed_page_tells_the_model_not_to_guess() {
        val block = LinkReader.failedBlock("https://x.org", "the site answered 404")
        assertTrue(block.contains("did not load (the site answered 404)"))
        assertTrue(block.contains("Do not guess"))
    }

    @Test
    fun bad_character_codes_are_left_alone() {
        assertEquals("&#99999999; &lt;", LinkReader.decodeEntities("&#99999999; &amp;lt;"))
    }
}
