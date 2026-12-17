package com.example.data

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Zero-permission helper that shares or exports only the app's own installed APK binary
 * (no user records, database files, or KeyStore material are ever read or included).
 *
 * Reads `applicationInfo.publicSourceDir` directly, which every Android app can access without
 * storage or package-query permissions. If the device holds a legacy split-APK install, all
 * split APKs are bundled into a single uncompressed ZIP so a broken half-APK is never shared.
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

    data class PackageSnapshot(
        val files: List<File>,
        val isSplit: Boolean,
        val fileName: String,
        val mimeType: String
    )

    sealed interface PreparedShare {
        data class Ready(val file: File, val mimeType: String, val isSplit: Boolean) : PreparedShare
        data object Failed : PreparedShare
    }

    sealed interface SaveResult {
        data class Saved(val isSplit: Boolean) : SaveResult
        data object Failed : SaveResult
    }

    /**
     * Produces an ASCII-safe filename so OEM share sheets, Bluetooth, and older receivers never
     * corrupt non-ASCII characters.
     */
    internal fun buildExportFileName(versionName: String, isSplit: Boolean): String {
        val sanitized = versionName
            .trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.', '_')
            .ifEmpty { "1.0" }
        return if (isSplit) "HangJi_v${sanitized}_bundle.zip" else "HangJi_v${sanitized}.apk"
    }

    fun inspectPackage(context: Context): PackageSnapshot? {
        val appInfo = context.applicationInfo ?: return null
        val basePath = appInfo.publicSourceDir?.takeIf { it.isNotBlank() }
            ?: appInfo.sourceDir?.takeIf { it.isNotBlank() }
            ?: return null
        val baseFile = File(basePath).takeIf { it.isFile && it.canRead() } ?: return null
        val splitFiles = appInfo.splitPublicSourceDirs
            .orEmpty()
            .mapNotNull { path -> path?.takeIf { it.isNotBlank() }?.let(::File) }
            .filter { it.isFile && it.canRead() }
        val isSplit = splitFiles.isNotEmpty()
        val files = buildList(1 + splitFiles.size) {
            add(baseFile)
            addAll(splitFiles)
        }
        return PackageSnapshot(
            files = files,
            isSplit = isSplit,
            fileName = buildExportFileName(BuildConfig.VERSION_NAME, isSplit),
            mimeType = if (isSplit) MIME_ZIP else MIME_APK
        )
    }

    /**
     * Copies the installed APK (or bundles split APKs into a ZIP) into `cacheDir/shared_apk/`
     * ready for [FileProvider]. Previous cached exports are cleared before each new export so
     * an ongoing Bluetooth/Nearby/互传 transfer from a prior share is not deleted early.
     */
    suspend fun prepareShareFile(appContext: Context): PreparedShare = exportMutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val snapshot = inspectPackage(appContext) ?: return@withContext PreparedShare.Failed
                val dir = File(appContext.cacheDir, SHARE_CACHE_DIR)
                if (!dir.exists() && !dir.mkdirs()) return@withContext PreparedShare.Failed
                dir.listFiles()?.forEach { old -> runCatching { old.delete() } }

                val outFile = File(dir, snapshot.fileName)
                FileOutputStream(outFile).use { fos ->
                    writeSnapshot(snapshot, fos)
                }
                PreparedShare.Ready(outFile, snapshot.mimeType, snapshot.isSplit)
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
        mimeType: String,
        chooserTitle: String
    ): Boolean = runCatching {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, file.name)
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
     * Streams the installed APK (or split-APK ZIP bundle) directly into a user-selected SAF URI.
     */
    suspend fun writePackageToUri(appContext: Context, targetUri: Uri): SaveResult = exportMutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val snapshot = inspectPackage(appContext) ?: return@withContext SaveResult.Failed
                val resolver = appContext.contentResolver
                val out = runCatching { resolver.openOutputStream(targetUri, "wt") }.getOrNull()
                    ?: resolver.openOutputStream(targetUri)
                    ?: return@withContext SaveResult.Failed
                out.use { stream ->
                    writeSnapshot(snapshot, stream)
                }
                SaveResult.Saved(snapshot.isSplit)
            }.getOrDefault(SaveResult.Failed)
        }
    }

    private fun writeSnapshot(snapshot: PackageSnapshot, output: OutputStream) {
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        if (!snapshot.isSplit) {
            BufferedOutputStream(output, COPY_BUFFER_BYTES).use { buffered ->
                FileInputStream(snapshot.files.first()).use { input ->
                    copyStream(input, buffered, buffer)
                }
                buffered.flush()
            }
        } else {
            ZipOutputStream(BufferedOutputStream(output, COPY_BUFFER_BYTES)).use { zip ->
                // APKs are already compressed; level 0 streams in a single pass without pre-hashing CRC32.
                zip.setLevel(Deflater.NO_COMPRESSION)
                val usedNames = HashSet<String>()
                snapshot.files.forEachIndexed { index, file ->
                    val rawName = if (index == 0) "base.apk" else file.name.ifBlank { "split_$index.apk" }
                    val entryName = if (usedNames.add(rawName)) rawName else "${index}_$rawName"
                    zip.putNextEntry(ZipEntry(entryName))
                    FileInputStream(file).use { input ->
                        copyStream(input, zip, buffer)
                    }
                    zip.closeEntry()
                }
                zip.finish()
            }
        }
    }

    private fun copyStream(input: FileInputStream, output: OutputStream, buffer: ByteArray) {
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
        }
    }
}
