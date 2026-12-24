package shifa.uz.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

actual class FileSaver {
    private var context: Context? = null

    fun setContext(ctx: Context) {
        context = ctx
    }

    actual fun saveFile(
        fileName: String,
        fileBytes: ByteArray,
    ): Result<String> {
        val ctx = context ?: return Result.failure(Exception("Context not available"))

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveFileMediaStore(ctx, fileName, fileBytes)
            } else {
                saveFileLegacy(ctx, fileName, fileBytes)
            }
        } catch (e: Exception) {
            // No stack trace: on Android 7-9 the exception can hold the file's path (a receipt's name is its PAY-n).
            Result.failure(e)
        }
    }

    // Android 10+ saved a MediaStore URI; older ones a path in the app's Downloads, shared through the FileProvider.
    actual fun openFile(saved: String): Result<Unit> {
        val ctx = context ?: return Result.failure(Exception("Context not available"))
        return runCatching {
            val uri =
                if (saved.startsWith("content:")) {
                    Uri.parse(saved)
                } else {
                    FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", File(saved))
                }
            // No app for the type: ActivityNotFoundException, a failure.
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, ctx.contentResolver.getType(uri) ?: getMimeType(saved))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
        }
    }

    private fun saveFileMediaStore(
        context: Context,
        fileName: String,
        fileBytes: ByteArray,
    ): Result<String> {
        val contentValues =
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, getMimeType(fileName))
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

        val uri =
            context.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                contentValues,
            ) ?: return Result.failure(Exception("Failed to create file"))

        val written =
            runCatching {
                val stream = context.contentResolver.openOutputStream(uri) ?: error("Failed to open file")
                stream.use { it.write(fileBytes) }
                contentValues.clear()
                contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                check(context.contentResolver.update(uri, contentValues, null, null) > 0) { "Failed to publish file" }
            }
        // Not opened, not written or not published: no empty or hidden entry is left behind, and it is not "saved".
        written.exceptionOrNull()?.let {
            context.contentResolver.delete(uri, null, null)
            return Result.failure(it)
        }

        return Result.success(uri.toString())
    }

    // Android 9 and below: the app's own Downloads folder, which needs no storage permission.
    private fun saveFileLegacy(
        context: Context,
        fileName: String,
        fileBytes: ByteArray,
    ): Result<String> {
        val downloadsDir =
            context.getExternalFilesDir(
                Environment.DIRECTORY_DOWNLOADS,
            ) ?: return Result.failure(Exception("No storage"))
        val file = File(downloadsDir, fileName)

        FileOutputStream(file).use { outputStream ->
            outputStream.write(fileBytes)
        }

        return Result.success(file.absolutePath)
    }

    private fun getMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            else -> "application/octet-stream"
        }
    }
}

@Composable
actual fun rememberFileSaver(): FileSaver {
    val context = LocalContext.current
    return androidx.compose.runtime.remember {
        FileSaver().apply { setContext(context) }
    }
}
