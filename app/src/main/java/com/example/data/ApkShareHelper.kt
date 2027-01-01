package com.example.data

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.channels.FileChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Zero-permission helper that shares or exports the app's own installed APK binary
 * (no user records, database files, or KeyStore material are ever read or included).
 *
 * Always exports a complete, self-contained standalone `.apk` package
 * (`application/vnd.android.package-archive`) that can be directly installed on any
 * Android 9.0+ device without needing Google Play Services, external package managers,
 * or split-bundle installers.
 */
object ApkShareHelper {
    const val MIME_APK = "application/vnd.android.package-archive"
    const val MIME_ZIP = "application/zip"

    private const val SHARE_CACHE_DIR = "shared_apk"
    private const val COPY_BUFFER_BYTES = 64 * 1024

    /**
     * Application-scoped I/O scope so an export/copy continues cleanly even if PIN lock unmounts
     * the settings screen when an external picker or share sheet opens (`ON_STOP`).
     */
    val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val exportMutex = Mutex()
    private val SAFE_VERSION_REGEX = Regex("[^A-Za-z0-9._-]")

    data class PackageSnapshot(
        val files: List<File>,
        val isSplit: Boolean = false,
        val fileName: String,
        val mimeType: String = MIME_APK
    ) {
        val baseFile: File get() = files.first()
    }

    sealed interface PreparedShare {
        data class Ready(val file: File, val mimeType: String, val isSplit: Boolean = false) : PreparedShare
        data object Failed : PreparedShare
    }

    sealed interface SaveResult {
        data class Saved(val isSplit: Boolean = false) : SaveResult
        data object Failed : SaveResult
    }

    /**
     * Produces an ASCII-safe filename so OEM share sheets, Bluetooth, and older receivers never
     * corrupt non-ASCII characters.
     */
    fun buildExportFileName(versionName: String, isSplit: Boolean = false): String {
        val sanitized = versionName
            .trim()
            .replace(SAFE_VERSION_REGEX, "_")
            .trim('.', '_')
            .ifEmpty { "1.0" }
        return if (isSplit) "HangJi_v${sanitized}_bundle.zip" else "HangJi_v${sanitized}.apk"
    }

    fun inspectPackage(context: Context): PackageSnapshot? {
        val appInfo = context.applicationInfo
            ?: runCatching { context.packageManager.getApplicationInfo(context.packageName, 0) }.getOrNull()
        val pmInfo = if (appInfo?.publicSourceDir.isNullOrBlank() && appInfo?.sourceDir.isNullOrBlank()) {
            runCatching { context.packageManager.getApplicationInfo(context.packageName, 0) }.getOrNull()
        } else {
            appInfo
        }
        val basePath = pmInfo?.publicSourceDir?.takeIf { it.isNotBlank() }
            ?: pmInfo?.sourceDir?.takeIf { it.isNotBlank() }
            ?: runCatching { context.packageCodePath }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: return null
        val baseFile = File(basePath).takeIf { it.isFile && it.canRead() && it.length() > 0L } ?: return null
        // Always export the single, unified, standalone APK containing all DEX code, ABIs, and resources.
        // Never export as a .zip bundle because recipient Android devices cannot install .zip files.
        return PackageSnapshot(
            files = listOf(baseFile),
            isSplit = false,
            fileName = buildExportFileName(BuildConfig.VERSION_NAME, isSplit = false),
            mimeType = MIME_APK
        )
    }

    /**
     * Copies the installed standalone APK into `cacheDir/shared_apk/` ready for [FileProvider].
     * Previous cached exports are cleared before each new export so an ongoing transfer from a
     * prior share is refreshed cleanly.
     */
    suspend fun prepareShareFile(appContext: Context): PreparedShare = exportMutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val snapshot = inspectPackage(appContext) ?: return@withContext PreparedShare.Failed
                val expectedBytes = snapshot.baseFile.length()
                if (expectedBytes <= 0L) return@withContext PreparedShare.Failed

                val dir = File(appContext.cacheDir, SHARE_CACHE_DIR)
                if (!dir.exists() && !dir.mkdirs()) return@withContext PreparedShare.Failed

                // Account for old cached APK bytes before checking available space on nearly-full storage.
                val oldFiles = dir.listFiles().orEmpty()
                val reclaimableBytes = oldFiles.sumOf { if (it.isFile) it.length() else 0L }
                val usableBytes = runCatching { dir.usableSpace }.getOrDefault(0L)
                if (usableBytes > 0L && usableBytes + reclaimableBytes < expectedBytes) {
                    return@withContext PreparedShare.Failed
                }
                oldFiles.forEach { old -> runCatching { old.delete() } }

                val canonicalDir = dir.canonicalFile
                val outFile = File(canonicalDir, snapshot.fileName).canonicalFile
                if (outFile.parentFile != canonicalDir) return@withContext PreparedShare.Failed

                val tempFile = File(canonicalDir, "${snapshot.fileName}.tmp").canonicalFile
                if (tempFile.parentFile != canonicalDir) return@withContext PreparedShare.Failed
                try {
                    val copiedBytes = copyFileFast(snapshot.baseFile, tempFile)
                    if (copiedBytes != expectedBytes) {
                        runCatching { tempFile.delete() }
                        return@withContext PreparedShare.Failed
                    }
                    if (!tempFile.renameTo(outFile)) {
                        outFile.delete()
                        if (!tempFile.renameTo(outFile)) {
                            runCatching { tempFile.delete() }
                            return@withContext PreparedShare.Failed
                        }
                    }
                    if (outFile.length() != expectedBytes) {
                        runCatching { outFile.delete() }
                        return@withContext PreparedShare.Failed
                    }
                } catch (e: Exception) {
                    runCatching { tempFile.delete() }
                    runCatching { outFile.delete() }
                    throw e
                }
                PreparedShare.Ready(outFile, MIME_APK, isSplit = false)
            }.getOrDefault(PreparedShare.Failed)
        }
    }

    /**
     * Launches the system share sheet using [FileProvider] with `ClipData` and read-URI grant flags
     * attached to both the target intent and the chooser (required by Xiaomi, vivo, and HarmonyOS
     * share sheets to preserve temporary read access).
     */
    fun launchShareIntent(
        context: Context,
        file: File,
        mimeType: String = MIME_APK,
        chooserTitle: String
    ): Boolean = runCatching {
        if (!file.isFile || file.length() <= 0L) return@runCatching false
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, file.name)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    /**
     * Streams the installed standalone APK directly into a user-selected SAF URI,
     * falling back across open modes for OEM file managers and cleaning up empty files on failure.
     */
    suspend fun writePackageToUri(appContext: Context, targetUri: Uri): SaveResult = exportMutex.withLock {
        withContext(Dispatchers.IO) {
            val resolver = appContext.contentResolver
            var wroteComplete = false
            try {
                val snapshot = inspectPackage(appContext) ?: return@withContext SaveResult.Failed
                val expectedBytes = snapshot.baseFile.length()
                if (expectedBytes <= 0L) return@withContext SaveResult.Failed

                val out = runCatching { resolver.openOutputStream(targetUri, "wt") }.getOrNull()
                    ?: runCatching { resolver.openOutputStream(targetUri, "w") }.getOrNull()
                    ?: runCatching { resolver.openOutputStream(targetUri) }.getOrNull()
                    ?: return@withContext SaveResult.Failed

                val writtenBytes = out.use { stream ->
                    BufferedOutputStream(stream, COPY_BUFFER_BYTES).use { buffered ->
                        FileInputStream(snapshot.baseFile).use { input ->
                            copyStream(input, buffered, ByteArray(COPY_BUFFER_BYTES))
                        }.also { buffered.flush() }
                    }
                }
                if (writtenBytes != expectedBytes) {
                    return@withContext SaveResult.Failed
                }
                wroteComplete = true
                SaveResult.Saved(isSplit = false)
            } catch (_: Exception) {
                SaveResult.Failed
            } finally {
                if (!wroteComplete) {
                    runCatching { DocumentsContract.deleteDocument(resolver, targetUri) }
                }
            }
        }
    }

    private fun copyFileFast(source: File, destination: File): Long {
        val total = source.length()
        val channelCopied = runCatching {
            FileInputStream(source).use { input ->
                FileOutputStream(destination).use { output ->
                    val src: FileChannel = input.channel
                    val dst: FileChannel = output.channel
                    var position = 0L
                    while (position < total) {
                        val transferred = src.transferTo(position, total - position, dst)
                        if (transferred <= 0L) break
                        position += transferred
                    }
                    dst.force(false)
                    position
                }
            }
        }.getOrNull()
        if (channelCopied != null && channelCopied == total) {
            return channelCopied
        }
        return FileOutputStream(destination).use { fos ->
            BufferedOutputStream(fos, COPY_BUFFER_BYTES).use { buffered ->
                FileInputStream(source).use { input ->
                    copyStream(input, buffered, ByteArray(COPY_BUFFER_BYTES))
                }.also { buffered.flush() }
            }
        }
    }

    private fun copyStream(input: FileInputStream, output: OutputStream, buffer: ByteArray): Long {
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            total += read
        }
        return total
    }
}
