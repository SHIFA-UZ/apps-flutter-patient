package shifa.uz.ui.widgets

import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w402dp-h1600dp-xhdpi")
class ShifaChatScreenshotTest {
    @Test
    fun `chat bar`() {
        captureRoboImage("screenshots/ShifaChat_chat_bar.png") { ChatBarPreview() }
    }

    @Test
    fun `chat bubble`() {
        captureRoboImage("screenshots/ShifaChat_chat_bubble.png") { ChatBubblePreview() }
    }

    @Test
    fun `attachment bubble`() {
        captureRoboImage("screenshots/ShifaChat_attachment_bubble.png") { ChatAttachmentBubblePreview() }
    }
}
