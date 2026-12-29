package pl.streakker.app

/** A more frequent channel also carries any newer, more thoroughly tested build. */
internal enum class UpdateChannel {
    Stable, Nightly, Master;

    fun accepts(tier: UpdateChannel) = when (this) {
        Stable -> tier == Stable
        Nightly -> tier != Master
        Master -> true
    }

    companion object {
        fun saved(value: String?) = entries.firstOrNull { it.name == value } ?: Stable
    }
}

internal const val REPOSITORY = "https://github.com/s1rd0/Streakker"

/** The testing tier and the stage of a version are independent. Alpha and beta
 * releases can pass the full Stable suite even though GitHub marks them as previews. */
internal class AppRelease private constructor(
    val version: String,
    val code: Int,
    val tier: UpdateChannel,
    val stage: String?,
) {
    val number = version.substringBefore('-')
    val displayName = listOfNotNull(number, stage).joinToString(" ")
    val page = "$REPOSITORY/releases/tag/v$version"
    val asset = if (version == "1.9.3") "Streakker-1.9.3.apk" else "Streakker.apk"
    val download = "$REPOSITORY/releases/download/v$version/$asset"
    fun isUpdateFor(installedCode: Int) = code > installedCode

    companion object {
        private val pattern = Regex("""(0|[1-9]\d{0,3})\.(0|[1-9]\d{0,3})\.(0|[1-9]\d{0,4})(?:-(alpha|beta|nightly|master)\.([1-9]\d{0,9}))?""")

        fun parse(version: String, code: Int): AppRelease? {
            if (code !in 1..2_100_000_000) return null
            val match = pattern.matchEntire(version) ?: return null
            val suffix = match.groupValues[4]
            val sequence = match.groupValues[5].toIntOrNull()
            if (suffix.isNotEmpty() && sequence == null) return null
            val tier = when (suffix) {
                "nightly" -> UpdateChannel.Nightly
                "master" -> UpdateChannel.Master
                else -> UpdateChannel.Stable
            }
            if (tier != UpdateChannel.Stable && sequence != code) return null
            val stage = if (suffix.isEmpty()) null else suffix.replaceFirstChar { it.uppercaseChar() } + " " + sequence
            return AppRelease(version, code, tier, stage)
        }
    }
}
