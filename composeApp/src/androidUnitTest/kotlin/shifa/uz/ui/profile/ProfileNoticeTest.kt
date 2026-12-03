package shifa.uz.ui.profile

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.languageChanged
import shifa.uz.data.storage.AppLanguage
import shifa.uz.ui.widgets.composeInActivity
import shifa.uz.ui.widgets.semanticsNodes

// UIT B166: the language goes into each locale's sentence, not after it.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "uz")
class ProfileNoticeTest {
    @Test
    fun `the language changed notice is one Uzbek sentence`() {
        val texts =
            composeInActivity({
                ProfileContent(
                    ProfileUiState(language = AppLanguage.Uzbek, notice = Res.string.languageChanged),
                    {}, {}, {}, {}, {}, {}, {}, {}, {},
                )
            }) { activity ->
                activity.semanticsNodes().flatMap { node ->
                    node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
                }
            }
        assertThat(texts).contains("Til o'zgartirildi: O'zbek")
    }
}
