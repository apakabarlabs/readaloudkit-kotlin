package fm.apakabar.readaloudkit

/**
 * A served document that is not UTF-8 text, with or without a byte order mark.
 *
 * Every port refuses such a document with this error, before reading any JSON.
 */
class NotUTF8 : Exception("the document is not UTF-8") {
    override fun equals(other: Any?): Boolean = other is NotUTF8

    override fun hashCode(): Int = NotUTF8::class.hashCode()
}
