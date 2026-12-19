package app.feedometer.core.tracking

/** Counts a foreground app visit, independently of viewer/DM navigation and UI interruptions. */
class AppVisitItems {
    var packageName: String? = null
        private set
    var items: Long = 0
        private set
    var dmItems: Long = 0
        private set

    fun enter(pkg: String) {
        if (packageName != pkg) { reset(); packageName = pkg }
    }
    fun item(fromDm: Boolean) { items++; if (fromDm) dmItems++ }
    fun reset() { packageName = null; items = 0; dmItems = 0 }
}
