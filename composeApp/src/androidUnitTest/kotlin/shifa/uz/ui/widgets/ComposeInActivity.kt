package shifa.uz.ui.widgets

import android.content.ComponentName
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

/**
 * Runs [content] in a real activity under Robolectric (the project has no compose ui-test), then [block]
 * with the activity. Read results inside [block]: closing the activity disposes the composition.
 */
internal fun <T> composeInActivity(
    content: @Composable () -> Unit,
    block: (ComponentActivity) -> T,
): T {
    val app = RuntimeEnvironment.getApplication()
    shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    return ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
        var result: Result<T>? = null
        scenario.onActivity { it.setContent { PreviewTheme(content) } }
        ShadowLooper.idleMainLooper()
        scenario.onActivity { result = runCatching { block(it) } }
        result!!.getOrThrow()
    }
}

/** Every merged semantics node on screen, as screen readers see them. */
internal fun ComponentActivity.semanticsNodes(): List<SemanticsNode> {
    val compose = findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ComposeView
    val root = (compose.getChildAt(0) as RootForTest).semanticsOwner.rootSemanticsNode

    fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }
    return root.all()
}

internal fun ComponentActivity.contentDescriptions() =
    semanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
