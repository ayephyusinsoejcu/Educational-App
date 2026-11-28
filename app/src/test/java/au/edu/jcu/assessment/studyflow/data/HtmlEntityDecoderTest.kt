package au.edu.jcu.assessment.studyflow.data

import au.edu.jcu.assessment.studyflow.domain.logic.HtmlEntityDecoder
import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlEntityDecoderTest {
    @Test fun `decodes quotes and ampersands`() {
        assertEquals("\"Hello\" & goodbye", HtmlEntityDecoder.decode("&quot;Hello&quot; &amp; goodbye"))
    }

    @Test fun `decodes numeric and hex entities`() {
        assertEquals("It's", HtmlEntityDecoder.decode("It&#039;s"))
        assertEquals("A", HtmlEntityDecoder.decode("&#x41;"))
        assertEquals("A", HtmlEntityDecoder.decode("&#65;"))
    }

    @Test fun `decodes common named entities`() {
        assertEquals("Café", HtmlEntityDecoder.decode("Caf&eacute;"))
        assertEquals("π", HtmlEntityDecoder.decode("&pi;"))
        assertEquals("90°", HtmlEntityDecoder.decode("90&deg;"))
    }

    @Test fun `decodes only once so an escaped entity stays literal`() {
        assertEquals("&lt;", HtmlEntityDecoder.decode("&amp;lt;"))
    }

    @Test fun `leaves unknown entities and plain text untouched`() {
        assertEquals("&notarealentity;", HtmlEntityDecoder.decode("&notarealentity;"))
        assertEquals("Plain text, no codes.", HtmlEntityDecoder.decode("Plain text, no codes."))
        assertEquals("AT&T", HtmlEntityDecoder.decode("AT&T"))
    }

    @Test fun `invalid code points are left untouched`() {
        assertEquals("&#99999999;", HtmlEntityDecoder.decode("&#99999999;"))
    }

    @Test fun `empty and blank input is safe and output is trimmed`() {
        assertEquals("", HtmlEntityDecoder.decode(""))
        assertEquals("hi", HtmlEntityDecoder.decode("  hi  "))
    }
}
