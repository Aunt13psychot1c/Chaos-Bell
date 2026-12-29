package com.musheer360.swiftslate.service

/**
 * Some chat boxes (Claude's, for one) lift a very long text out of the field and turn it into an
 * attachment. Writing to such a box is a one-way trip: every write becomes another attachment and
 * the box is empty again. The inline spinner rewrites the field five times a second, so one long
 * paste once arrived as 33 attachments.
 */
object BigPaste {
    /** Below the ~4,000 characters at which attachments were seen, with room to spare. */
    const val LIMIT = 3_000

    fun isBig(text: String): Boolean = text.length >= LIMIT

    /**
     * True when a long write was accepted and the box then came back empty: the app took the text,
     * so writing it again would only send a second copy. A field that merely ignored the write
     * still holds its old text and does not match.
     */
    fun wasTaken(written: String, nowInField: String?, showingHint: Boolean): Boolean =
        isBig(written) && (showingHint || nowInField.isNullOrBlank())
}
