package app.feedometer.updates

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    private fun metadata(version: String = "0.0.2"): JSONObject {
        val name = "feedometer-v$version.apk"
        val base = UpdateClient.REPOSITORY + "v$version/"
        return JSONObject().put("tag_name", "v$version").put("draft", false).put("prerelease", false).put("assets", JSONArray()
            .put(JSONObject().put("name", name).put("size", 2000000).put("browser_download_url", base + name))
            .put(JSONObject().put("name", "$name.sha256").put("size", 88).put("browser_download_url", base + name + ".sha256")))
    }
    @Test fun selectsOnlyNewerOfficialRelease() {
        assertNotNull(UpdateClient.parse(metadata().toString(), "0.0.1"))
        assertNull(UpdateClient.parse(metadata().toString(), "0.0.2"))
        assertNull(UpdateClient.parse(metadata().toString(), "0.0.3"))
    }
    @Test fun rejectsDraftPrereleaseMissingChecksumAndForeignUrl() {
        assertNull(UpdateClient.parse(metadata().put("draft", true).toString(), "0.0.1"))
        assertNull(UpdateClient.parse(metadata().put("prerelease", true).toString(), "0.0.1"))
        val missing = metadata(); missing.getJSONArray("assets").remove(1)
        assertNull(UpdateClient.parse(missing.toString(), "0.0.1"))
        val foreign = metadata(); foreign.getJSONArray("assets").getJSONObject(0).put("browser_download_url", "https://evil.example/update.apk")
        assertNull(UpdateClient.parse(foreign.toString(), "0.0.1"))
    }
    @Test fun rejectsOversizedAndDuplicateAssets() {
        val large = metadata(); large.getJSONArray("assets").getJSONObject(0).put("size", 100000001)
        assertNull(UpdateClient.parse(large.toString(), "0.0.1"))
        val duplicate = metadata(); duplicate.getJSONArray("assets").put(duplicate.getJSONArray("assets").getJSONObject(0))
        assertNull(UpdateClient.parse(duplicate.toString(), "0.0.1"))
    }
}
