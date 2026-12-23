package com.lazzy.gallery.data

object SmartCategoryHelper {

    private val PETS_REGEX = Regex("""\b(dog|dogs|cat|cats|pet|pets|puppy|puppies|kitten|kittens|animal|animals)\b""", RegexOption.IGNORE_CASE)
    private val FOOD_REGEX = Regex("""\b(food|restaurant|menu|cafe|dish|dishes|meal|meals|lunch|dinner|breakfast|coffee|pizza|burger)\b""", RegexOption.IGNORE_CASE)
    private val DOCS_REGEX = Regex("""\b(receipt|receipts|invoice|invoices|bill|bills|total|document|documents|id|passport|tax|exam|test|question|answer|marks)\b""", RegexOption.IGNORE_CASE)
    private val NATURE_REGEX = Regex("""\b(nature|sunset|sunrises|mountain|mountains|beach|beaches|forest|flower|flowers|sky|tree|trees)\b""", RegexOption.IGNORE_CASE)

    /** Categorizes a media item into a simple smart category using metadata/text heuristics. */
    fun categorizeMedia(media: MediaModel): String {
        val text = (media.ocrText ?: "") + " " + media.displayName + " " + media.albumName
        val album = media.albumName.lowercase()
        val name = media.displayName.lowercase()

        return when {
            album.contains("screenshot") || name.contains("screenshot") -> "Screenshots"
            DOCS_REGEX.containsMatchIn(text) && !album.contains("camera") -> "Documents & Receipts"
            PETS_REGEX.containsMatchIn(text) -> "Pets"
            FOOD_REGEX.containsMatchIn(text) -> "Food"
            NATURE_REGEX.containsMatchIn(text) -> "Nature"
            media.width > 0 && media.height > 0 && media.height > (media.width * 1.3f) -> "Selfies"
            else -> "Other"
        }
    }
}
