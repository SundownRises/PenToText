package app.pentotext

/** One recognised word, with other readings ML Kit offered for the same spot. */
data class Word(val text: String, val alternatives: List<String>)

data class RecognizedText(val lines: List<List<Word>>) {

    val isEmpty get() = lines.all { it.isEmpty() }

    fun render(keepLineBreaks: Boolean): String =
        lines.filter { it.isNotEmpty() }
            .joinToString(if (keepLineBreaks) "\n" else " ") { line -> line.joinToString(" ") { it.text } }

    fun replaceWord(line: Int, index: Int, newText: String): RecognizedText {
        val trimmed = newText.trim()
        val updated = lines.mapIndexed { li, words ->
            if (li != line) words
            else if (trimmed.isEmpty()) words.filterIndexed { wi, _ -> wi != index }
            else words.mapIndexed { wi, w -> if (wi == index) w.copy(text = trimmed) else w }
        }
        return RecognizedText(updated)
    }

    companion object {
        val EMPTY = RecognizedText(emptyList())

        /**
         * ML Kit only ranks whole-line readings. Where an alternative reading has the same number of
         * words as the best one, its differing words become per-word suggestions.
         */
        fun lineFromCandidates(candidates: List<String>): List<Word> {
            val split = candidates.map { c -> c.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
            val best = split.firstOrNull() ?: return emptyList()
            return best.mapIndexed { i, word ->
                val alts = split.drop(1)
                    .filter { it.size == best.size }
                    .map { it[i] }
                    .filter { it != word }
                    .distinct()
                    .take(5)
                Word(word, alts)
            }
        }
    }
}
