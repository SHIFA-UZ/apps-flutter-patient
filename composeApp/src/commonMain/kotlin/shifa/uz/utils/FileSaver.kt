package shifa.uz.utils

import androidx.compose.runtime.Composable

expect class FileSaver() {
    /** The saved file: a content URI or a path on Android, a path on iOS. */
    fun saveFile(
        fileName: String,
        fileBytes: ByteArray,
    ): Result<String>

    /** Opens what [saveFile] returned: an app that views it (Android), the share sheet (iOS). A failure: none can. */
    fun openFile(saved: String): Result<Unit>
}

@Composable
expect fun rememberFileSaver(): FileSaver

/** A file name any file system takes. */
fun safeFileName(name: String) = name.replace(Regex("[\\\\/:*?\"<>|\r\n]"), "_").trim().ifEmpty { "document" }
