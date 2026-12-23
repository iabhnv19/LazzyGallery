package com.lazzy.gallery.data

object SmartCategoryHelper {

    private val PETS_REGEX = Regex("""\b(dog|dogs|cat|cats|pet|pets|puppy|puppies|kitten|kittens|animal|animals)\b""", RegexOption.IGNORE_CASE)
    private val FOOD_REGEX = Regex("""\b(food|restaurant|menu|cafe|dish|dishes|meal|meals|lunch|dinner|breakfast|coffee|pizza|burger)\b""", RegexOption.IGNORE_CASE)
    private val DOCS_REGEX = Regex("""\b(receipt|receipts|invoice|invoices|bill|bills|total|document|documents|id|passport|tax|exam|test|question|answer|marks)\b""", RegexOption.IGNORE_CASE)
    private val NATURE_REGEX = Regex("""\b(nature|sunset|sunrises|mountain|mountains|beach|beaches|forest|flower|flowers|sky|tree|trees)\b""", RegexOption.IGNORE_CASE)

    /** Categorizes a media item into a simple smart category using metadata/text heuristics. */
    fun categorizeMedia(media: MediaModel): String {
        val text = ((media.ocrText ?: "") + " " + media.displayName + " " + media.albumName).lowercase()
        val album = media.albumName.lowercase()
        val name = media.displayName.lowercase()

        if (album.contains("screenshot") || name.contains("screenshot") || text.contains("screenshot")) {
            return "Screenshots"
        }

        val isDocuments = DOCS_REGEX.containsMatchIn(text) && !album.contains("camera")
        if (isDocuments) return "Documents & Receipts"

        if (PETS_REGEX.containsMatchIn(text)) return "Pets"
        if (FOOD_REGEX.containsMatchIn(text)) return "Food"
        if (NATURE_REGEX.containsMatchIn(text)) return "Nature"

        val isPortrait = !media.isVideo && media.width > 0 && media.height > 0 && media.height > (media.width * 1.3f)
        if (isPortrait) return "Selfies"

        return "Other"
    }
}
