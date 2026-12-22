package com.codesun.sungrab.core.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.codesun.sungrab.core.security.UrlValidator
import java.io.File
import java.io.OutputStream
import java.util.Locale

data class StorageStats(
    val availableBytes: Long,
    val totalBytes: Long,
    val downloadsUsedBytes: Long,
    val cacheUsedBytes: Long,
    val tempUsedBytes: Long,
    val incompleteCount: Int
)

data class OutputTarget(
    val displayPath: String,
    val file: File?,
    val uri: Uri?,
    val outputStream: OutputStream
)

class StorageManager(private val context: Context) {

    fun defaultDownloadDir(): File {
        val extDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val dir = if (extDir != null) File(extDir, "SunGrab") else File(context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun tempDir(): File {
        val dir = File(context.cacheDir, "sungrab_temp")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun computeStorageStats(): StorageStats {
        val dlDir = defaultDownloadDir()
        val statFs = runCatching { StatFs(dlDir.absolutePath) }.getOrNull()
        val available = statFs?.availableBytes ?: 0L
        val total = statFs?.totalBytes ?: 0L

        val temp = tempDir()
        val partFiles = temp.listFiles()?.filter { it.name.endsWith(".part") } ?: emptyList()

        return StorageStats(
            availableBytes = available,
            totalBytes = total,
            downloadsUsedBytes = directorySize(dlDir),
            cacheUsedBytes = directorySize(context.cacheDir),
            tempUsedBytes = directorySize(temp),
            incompleteCount = partFiles.size
        )
    }

    fun clearTempFiles(): Long {
        val temp = tempDir()
        val before = directorySize(temp)
        temp.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        return before
    }

    fun clearImageCache(): Long {
        val imgCache = File(context.cacheDir, "image_cache")
        val before = directorySize(imgCache)
        if (imgCache.exists()) {
            imgCache.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        }
        return before
    }

    fun resolveFolderDisplayName(treeUriString: String?): String {
        if (treeUriString.isNullOrBlank()) return "App Downloads/SunGrab"
        return runCatching {
            val uri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val clean = docId.substringAfter(':', docId)
            if (clean.isBlank()) "Selected Folder" else clean
        }.getOrDefault("Selected Folder")
    }

    fun createOutputTarget(
        requestedFileName: String,
        mimeType: String,
        customFolderUri: String?
    ): OutputTarget {
        val safeName = sanitizeWithExt(requestedFileName)
        if (!customFolderUri.isNullOrBlank()) {
            val safTarget = runCatching {
                val treeUri = Uri.parse(customFolderUri)
                val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val createdUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentUri,
                    mimeType,
                    safeName
                ) ?: error("Unable to create document in selected folder")
                val stream = context.contentResolver.openOutputStream(createdUri, "w")
                    ?: error("Unable to open output stream for selected folder")
                OutputTarget(
                    displayPath = "${resolveFolderDisplayName(customFolderUri)}/$safeName",
                    file = null,
                    uri = createdUri,
                    outputStream = stream
                )
            }.getOrNull()
            if (safTarget != null) return safTarget
        }

        val dir = defaultDownloadDir()
        val uniqueFile = resolveNonConflictingFile(dir, safeName)
        return OutputTarget(
            displayPath = uniqueFile.absolutePath,
            file = uniqueFile,
            uri = null,
            outputStream = uniqueFile.outputStream()
        )
    }

    fun saveTextFile(
        fileName: String,
        content: String,
        mimeType: String = "text/plain",
        customFolderUri: String? = null
    ): Pair<String, Uri?> {
        val target = createOutputTarget(fileName, mimeType, customFolderUri)
        target.outputStream.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
        }
        val shareUri = target.uri ?: target.file?.let { fileToContentUri(it) }
        return target.displayPath to shareUri
    }

    fun resolveNonConflictingFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var counter = 1
        while (candidate.exists() && counter < 500) {
            candidate = File(dir, "$stem ($counter)$ext")
            counter++
        }
        return candidate
    }

    fun fileToContentUri(file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun openFile(filePath: String?, fileUriString: String?, ext: String): Boolean {
        return runCatching {
            val uri = resolveShareableUri(filePath, fileUriString) ?: return false
            val mime = mimeTypeForExt(ext)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with"))
            true
        }.getOrDefault(false)
    }

    fun shareFile(filePath: String?, fileUriString: String?, ext: String, title: String): Boolean {
        return runCatching {
            val uri = resolveShareableUri(filePath, fileUriString) ?: return false
            val mime = mimeTypeForExt(ext)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share media"))
            true
        }.getOrDefault(false)
    }

    fun openUrlExternally(url: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun deleteFileOnly(filePath: String?, fileUriString: String?): Boolean {
        if (!fileUriString.isNullOrBlank()) {
            val deleted = runCatching {
                DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(fileUriString))
            }.getOrDefault(false)
            if (deleted) return true
        }
        if (!filePath.isNullOrBlank()) {
            val file = File(filePath)
            if (file.exists()) return runCatching { file.delete() }.getOrDefault(false)
        }
        return false
    }

    fun mimeTypeForExt(ext: String): String {
        val clean = ext.lowercase(Locale.ROOT).trimStart('.')
        return when (clean) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus" -> "audio/opus"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            "ass" -> "text/plain"
            "txt" -> "text/plain"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(clean) ?: "*/*"
        }
    }

    private fun resolveShareableUri(filePath: String?, fileUriString: String?): Uri? {
        if (!fileUriString.isNullOrBlank()) {
            return Uri.parse(fileUriString)
        }
        if (!filePath.isNullOrBlank()) {
            val file = File(filePath)
            if (file.exists()) return fileToContentUri(file)
        }
        return null
    }

    private fun sanitizeWithExt(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) {
            val stem = UrlValidator.sanitizeFilename(name.substring(0, dot), 84)
            val ext = name.substring(dot + 1).lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
            if (ext.isNotEmpty()) "$stem.$ext" else stem
        } else {
            UrlValidator.sanitizeFilename(name, 90)
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
