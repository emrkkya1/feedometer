package app.feedometer.core.updates

data class ReleaseVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<ReleaseVersion> {
    val code: Long get() = major * 1_000_000L + minor * 1_000L + patch
    override fun compareTo(other: ReleaseVersion) = code.compareTo(other.code)
    override fun toString() = "$major.$minor.$patch"
    companion object {
        fun parse(value: String): ReleaseVersion? {
            if (!Regex("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)").matches(value)) return null
            val p = value.split('.').map { it.toIntOrNull() ?: return null }
            return ReleaseVersion(p[0], p[1], p[2]).takeIf { p[0] in 0..1999 && p[1] in 0..999 && p[2] in 0..999 && it.code > 0 }
        }
    }
}
