package com.elyas.tamarkuz.service

/**
 * Tells from a tap on the home screen which app is about to open, so its lock
 * can appear at once instead of after the app has drawn itself.
 */
object LaunchGuess {

    /** What a launcher calls an icon: the app's name, perhaps followed by ", 2 notifications". */
    fun match(texts: List<CharSequence?>, description: CharSequence?, labels: Map<String, String>): String? {
        texts.firstNotNullOfOrNull { labels[key(it ?: return@firstNotNullOfOrNull null)] }?.let { return it }
        val spoken = key(description ?: return null)
        labels[spoken]?.let { return it }
        return labels[spoken.takeWhile { it !in ",،;\n" }.trim()]
    }

    fun key(label: CharSequence) = label.filterNot { it in invisible }.trim().toString().lowercase()

    /** Direction marks and joiners that launchers add around a name. */
    private val invisible = setOf('\u200e', '\u200f', '\u200b', '\u2060', '\u2066', '\u2067', '\u2068', '\u2069', '\ufeff')
}
