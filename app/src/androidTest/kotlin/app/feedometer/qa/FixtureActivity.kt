package app.feedometer.qa

import android.app.Activity
import android.os.Bundle
import android.widget.*

/** Separate test APK, never packaged in debug or release application binaries. */
class FixtureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 48)
            addView(TextView(this@FixtureActivity).apply { text = "Public test content"; textSize = 26f })
            addView(EditText(this@FixtureActivity).apply { hint = "Keyboard test input" })
            addView(Button(this@FixtureActivity).apply { text = "Test interaction" })
        })
    }
}
