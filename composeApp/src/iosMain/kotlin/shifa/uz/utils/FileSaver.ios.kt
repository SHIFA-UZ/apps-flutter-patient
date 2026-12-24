package shifa.uz.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.popoverPresentationController

actual class FileSaver {
    @OptIn(ExperimentalForeignApi::class)
    actual fun saveFile(
        fileName: String,
        fileBytes: ByteArray,
    ): Result<String> {
        return try {
            val documentsPath =
                NSSearchPathForDirectoriesInDomains(
                    NSDocumentDirectory,
                    NSUserDomainMask,
                    true,
                ).firstOrNull() as? String ?: return Result.failure(Exception("Documents directory not found"))

            val filePath = "$documentsPath/$fileName"

            val nsData =
                fileBytes.usePinned { pinned ->
                    NSData.create(
                        bytes = pinned.addressOf(0),
                        length = fileBytes.size.toULong(),
                    )
                }

            val success = nsData.writeToFile(filePath, atomically = true)

            if (success) {
                Result.success(filePath)
            } else {
                Result.failure(Exception("Failed to write file"))
            }
        } catch (e: Exception) {
            // No stack trace: the exception can hold the file's path (a receipt's name is its PAY-n).
            Result.failure(e)
        }
    }

    // The share sheet: it previews the file and offers Files, Print and the apps that open it.
    actual fun openFile(saved: String): Result<Unit> {
        val root = UIApplication.sharedApplication.keyWindow?.rootViewController
        if (root == null || !NSFileManager.defaultManager.fileExistsAtPath(saved)) {
            return Result.failure(Exception("Cannot open the file"))
        }
        val sheet = UIActivityViewController(listOf(NSURL.fileURLWithPath(saved)), applicationActivities = null)
        sheet.popoverPresentationController?.sourceView = root.view // an iPad shows it as a popover, which needs one
        root.presentViewController(sheet, animated = true, completion = null)
        return Result.success(Unit)
    }
}

@Composable
actual fun rememberFileSaver(): FileSaver {
    return remember { FileSaver() }
}
