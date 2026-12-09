package com.example.domain.archive

import com.github.junrar.Archive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.Locale

enum class ArchiveCreationFormat(val ext: String, val label: String) {
    ZIP("zip", "ZIP (AES-256 & Split)"),
    SEVEN_Z("7z", "7Z (LZMA2)"),
    TAR("tar", "TAR"),
    TAR_GZ("tar.gz", "TAR.GZIP"),
    TAR_BZ2("tar.bz2", "TAR.BZIP2"),
    TAR_XZ("tar.xz", "TAR.XZ")
}

enum class ArchiveCompressionLevel(val label: String) {
    FASTEST("Fastest"),
    NORMAL("Normal"),
    MAXIMUM("Maximum")
}

data class ArchiveEntryInfo(
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val encrypted: Boolean = false
)

data class ArchiveCreateRequest(
    val sourcePaths: List<String>,
    val archiveName: String,
    val format: ArchiveCreationFormat,
    val compressionLevel: ArchiveCompressionLevel,
    val password: String,
    val destinationDir: File,
    val splitEnabled: Boolean,
    val splitSizeMb: Int
)

class ArchiveEngine {

    suspend fun listEntries(archiveFile: File, password: String? = null): Result<List<ArchiveEntryInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(archiveFile.exists()) { "Archive file does not exist." }
                val lower = archiveFile.name.lowercase(Locale.US)
                when {
                    lower.endsWith(".zip") -> listZip(archiveFile, password)
                    lower.endsWith(".7z") -> list7z(archiveFile, password)
                    lower.endsWith(".rar") -> listRar(archiveFile, password)
                    lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ->
                        listTarStream(GzipCompressorInputStream(BufferedInputStream(archiveFile.inputStream())))
                    lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ->
                        listTarStream(BZip2CompressorInputStream(BufferedInputStream(archiveFile.inputStream())))
                    lower.endsWith(".tar.xz") || lower.endsWith(".txz") ->
                        listTarStream(XZCompressorInputStream(BufferedInputStream(archiveFile.inputStream())))
                    lower.endsWith(".tar") ->
                        listTarStream(BufferedInputStream(archiveFile.inputStream()))
                    lower.endsWith(".gz") -> listOf(
                        ArchiveEntryInfo(archiveFile.name.removeSuffix(".gz"), archiveFile.length(), false)
                    )
                    lower.endsWith(".bz2") -> listOf(
                        ArchiveEntryInfo(archiveFile.name.removeSuffix(".bz2"), archiveFile.length(), false)
                    )
                    lower.endsWith(".xz") -> listOf(
                        ArchiveEntryInfo(archiveFile.name.removeSuffix(".xz"), archiveFile.length(), false)
                    )
                    lower.endsWith(".iso") -> listIso9660(archiveFile)
                    else -> throw IllegalArgumentException("Unsupported archive format: ${archiveFile.extension}")
                }
            }
        }

    suspend fun extractArchive(
        archiveFile: File,
        destinationDir: File,
        password: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(archiveFile.exists()) { "Archive file does not exist." }
            destinationDir.mkdirs()
            val lower = archiveFile.name.lowercase(Locale.US)
            when {
                lower.endsWith(".zip") -> extractZip(archiveFile, destinationDir, password)
                lower.endsWith(".7z") -> extract7z(archiveFile, destinationDir, password)
                lower.endsWith(".rar") -> extractRar(archiveFile, destinationDir, password)
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ->
                    extractTarStream(GzipCompressorInputStream(BufferedInputStream(archiveFile.inputStream())), destinationDir)
                lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ->
                    extractTarStream(BZip2CompressorInputStream(BufferedInputStream(archiveFile.inputStream())), destinationDir)
                lower.endsWith(".tar.xz") || lower.endsWith(".txz") ->
                    extractTarStream(XZCompressorInputStream(BufferedInputStream(archiveFile.inputStream())), destinationDir)
                lower.endsWith(".tar") ->
                    extractTarStream(BufferedInputStream(archiveFile.inputStream()), destinationDir)
                lower.endsWith(".gz") -> extractSingleStream(
                    GzipCompressorInputStream(BufferedInputStream(archiveFile.inputStream())),
                    safeOutputFile(destinationDir, archiveFile.name.removeSuffix(".gz"))
                )
                lower.endsWith(".bz2") -> extractSingleStream(
                    BZip2CompressorInputStream(BufferedInputStream(archiveFile.inputStream())),
                    safeOutputFile(destinationDir, archiveFile.name.removeSuffix(".bz2"))
                )
                lower.endsWith(".xz") -> extractSingleStream(
                    XZCompressorInputStream(BufferedInputStream(archiveFile.inputStream())),
                    safeOutputFile(destinationDir, archiveFile.name.removeSuffix(".xz"))
                )
                lower.endsWith(".iso") -> extractIso9660(archiveFile, destinationDir)
                else -> throw IllegalArgumentException("Unsupported archive format: ${archiveFile.extension}")
            }
        }
    }

    suspend fun createArchive(request: ArchiveCreateRequest): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sources = request.sourcePaths.map { File(it) }.filter { it.exists() }
                require(sources.isNotEmpty()) { "Select at least one existing file or folder." }
                request.destinationDir.mkdirs()

                val cleanName = request.archiveName.trim().ifBlank { "vault_archive_${System.currentTimeMillis()}" }
                    .replace(Regex("[/\\\\:*?\"<>|]"), "_")
                val fullFileName = if (cleanName.lowercase(Locale.US).endsWith(".${request.format.ext}")) {
                    cleanName
                } else {
                    "$cleanName.${request.format.ext}"
                }
                val outFile = File(request.destinationDir, fullFileName)
                if (outFile.exists()) outFile.delete()

                when (request.format) {
                    ArchiveCreationFormat.ZIP -> createZip(sources, outFile, request)
                    ArchiveCreationFormat.SEVEN_Z -> create7z(sources, outFile)
                    ArchiveCreationFormat.TAR -> createTar(sources, outFile, TarCompression.NONE)
                    ArchiveCreationFormat.TAR_GZ -> createTar(sources, outFile, TarCompression.GZIP)
                    ArchiveCreationFormat.TAR_BZ2 -> createTar(sources, outFile, TarCompression.BZIP2)
                    ArchiveCreationFormat.TAR_XZ -> createTar(sources, outFile, TarCompression.XZ)
                }
                outFile
            }
        }

    private fun listZip(file: File, password: String?): List<ArchiveEntryInfo> {
        val zip = if (!password.isNullOrEmpty()) ZipFile(file, password.toCharArray()) else ZipFile(file)
        return zip.fileHeaders.map { h ->
            ArchiveEntryInfo(
                name = h.fileName,
                sizeBytes = h.uncompressedSize,
                isDirectory = h.isDirectory,
                encrypted = h.isEncrypted
            )
        }
    }

    private fun extractZip(file: File, destDir: File, password: String?): Int {
        val zip = if (!password.isNullOrEmpty()) ZipFile(file, password.toCharArray()) else ZipFile(file)
        if (zip.isEncrypted && password.isNullOrEmpty()) {
            throw IllegalStateException("Archive is password-protected. Enter password to extract.")
        }
        val headers = zip.fileHeaders
        headers.forEach { header ->
            safeOutputFile(destDir, header.fileName)
        }
        zip.extractAll(destDir.absolutePath)
        return headers.size
    }

    private fun createZip(sources: List<File>, outFile: File, req: ArchiveCreateRequest) {
        val params = ZipParameters().apply {
            compressionLevel = when (req.compressionLevel) {
                ArchiveCompressionLevel.FASTEST -> CompressionLevel.FASTEST
                ArchiveCompressionLevel.NORMAL -> CompressionLevel.NORMAL
                ArchiveCompressionLevel.MAXIMUM -> CompressionLevel.ULTRA
            }
            if (req.password.isNotEmpty()) {
                isEncryptFiles = true
                encryptionMethod = EncryptionMethod.AES
                aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
            }
        }
        val zip = if (req.password.isNotEmpty()) {
            ZipFile(outFile, req.password.toCharArray())
        } else {
            ZipFile(outFile)
        }
        if (req.splitEnabled && req.splitSizeMb > 0) {
            val splitBytes = (req.splitSizeMb.coerceAtLeast(1).toLong()) * 1024L * 1024L
            val flatFiles = sources.flatMap { src ->
                if (src.isDirectory) src.walkTopDown().filter { it.isFile }.toList() else listOf(src)
            }
            require(flatFiles.isNotEmpty()) { "Split ZIP requires at least one file." }
            zip.createSplitZipFile(flatFiles, params, true, splitBytes)
        } else {
            sources.forEach { src ->
                if (src.isDirectory) zip.addFolder(src, params) else zip.addFile(src, params)
            }
        }
    }

    private fun list7z(file: File, password: String?): List<ArchiveEntryInfo> {
        val builder = SevenZFile.builder().setFile(file)
        if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
        builder.get().use { sz ->
            val list = mutableListOf<ArchiveEntryInfo>()
            var entry: SevenZArchiveEntry?
            while (sz.nextEntry.also { entry = it } != null) {
                val e = entry!!
                list.add(ArchiveEntryInfo(e.name, e.size, e.isDirectory))
            }
            return list
        }
    }

    private fun extract7z(file: File, destDir: File, password: String?): Int {
        val builder = SevenZFile.builder().setFile(file)
        if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
        var count = 0
        builder.get().use { sz ->
            var entry: SevenZArchiveEntry?
            val buffer = ByteArray(8192)
            while (sz.nextEntry.also { entry = it } != null) {
                val e = entry!!
                val target = safeOutputFile(destDir, e.name)
                if (e.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { out ->
                        var read: Int
                        while (sz.read(buffer).also { read = it } > 0) {
                            out.write(buffer, 0, read)
                        }
                    }
                    count++
                }
            }
        }
        return count
    }

    private fun create7z(sources: List<File>, outFile: File) {
        SevenZOutputFile(outFile).use { szOut ->
            sources.forEach { src ->
                val base = src.parentFile ?: src
                src.walkTopDown().forEach { item ->
                    val rel = item.relativeTo(base).path.replace('\\', '/')
                    val entry = szOut.createArchiveEntry(item, rel)
                    szOut.putArchiveEntry(entry)
                    if (item.isFile) {
                        item.inputStream().use { input ->
                            val buf = ByteArray(8192)
                            var len: Int
                            while (input.read(buf).also { len = it } > 0) {
                                szOut.write(buf, 0, len)
                            }
                        }
                    }
                    szOut.closeArchiveEntry()
                }
            }
        }
    }

    private fun listRar(file: File, password: String?): List<ArchiveEntryInfo> {
        val archive = if (!password.isNullOrEmpty()) Archive(file, password) else Archive(file)
        archive.use { rar ->
            return rar.fileHeaders.map { fh ->
                ArchiveEntryInfo(
                    name = fh.fileName,
                    sizeBytes = fh.fullUnpackSize,
                    isDirectory = fh.isDirectory,
                    encrypted = fh.isEncrypted
                )
            }
        }
    }

    private fun extractRar(file: File, destDir: File, password: String?): Int {
        val archive = if (!password.isNullOrEmpty()) Archive(file, password) else Archive(file)
        var count = 0
        archive.use { rar ->
            for (fh in rar.fileHeaders) {
                val target = safeOutputFile(destDir, fh.fileName)
                if (fh.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { out ->
                        rar.extractFile(fh, out)
                    }
                    count++
                }
            }
        }
        return count
    }

    private fun listTarStream(rawIn: InputStream): List<ArchiveEntryInfo> {
        TarArchiveInputStream(rawIn).use { tarIn ->
            val list = mutableListOf<ArchiveEntryInfo>()
            var entry: TarArchiveEntry?
            while (tarIn.nextEntry.also { entry = it } != null) {
                val e = entry!!
                list.add(ArchiveEntryInfo(e.name, e.size, e.isDirectory))
            }
            return list
        }
    }

    private fun extractTarStream(rawIn: InputStream, destDir: File): Int {
        var count = 0
        TarArchiveInputStream(rawIn).use { tarIn ->
            var entry: TarArchiveEntry?
            while (tarIn.nextEntry.also { entry = it } != null) {
                val e = entry!!
                val target = safeOutputFile(destDir, e.name)
                if (e.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { out -> tarIn.copyTo(out) }
                    count++
                }
            }
        }
        return count
    }

    private enum class TarCompression { NONE, GZIP, BZIP2, XZ }

    private fun createTar(sources: List<File>, outFile: File, comp: TarCompression) {
        val baseOut = BufferedOutputStream(outFile.outputStream())
        val wrapped = when (comp) {
            TarCompression.NONE -> baseOut
            TarCompression.GZIP -> GzipCompressorOutputStream(baseOut)
            TarCompression.BZIP2 -> BZip2CompressorOutputStream(baseOut)
            TarCompression.XZ -> XZCompressorOutputStream(baseOut)
        }
        TarArchiveOutputStream(wrapped).use { tarOut ->
            tarOut.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
            sources.forEach { src ->
                val base = src.parentFile ?: src
                src.walkTopDown().forEach { item ->
                    val rel = item.relativeTo(base).path.replace('\\', '/')
                    val entry = tarOut.createArchiveEntry(item, rel)
                    tarOut.putArchiveEntry(entry)
                    if (item.isFile) {
                        item.inputStream().use { it.copyTo(tarOut) }
                    }
                    tarOut.closeArchiveEntry()
                }
            }
        }
    }

    private fun extractSingleStream(input: InputStream, outputFile: File): Int {
        outputFile.parentFile?.mkdirs()
        input.use { ins ->
            outputFile.outputStream().use { out ->
                ins.copyTo(out)
            }
        }
        return 1
    }

    // Pure-Kotlin ISO-9660 reader for browsing & extracting .iso images without native libraries
    private fun listIso9660(file: File): List<ArchiveEntryInfo> {
        return readIso9660Records(file).map { rec ->
            ArchiveEntryInfo(rec.path, rec.dataLength.toLong(), rec.isDirectory)
        }
    }

    private fun extractIso9660(file: File, destDir: File): Int {
        val records = readIso9660Records(file)
        var count = 0
        RandomAccessFile(file, "r").use { raf ->
            records.forEach { rec ->
                val target = safeOutputFile(destDir, rec.path)
                if (rec.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    raf.seek(rec.extentLba.toLong() * 2048L)
                    val data = ByteArray(rec.dataLength)
                    raf.readFully(data)
                    target.writeBytes(data)
                    count++
                }
            }
        }
        return count
    }

    private data class IsoRecord(
        val path: String,
        val extentLba: Int,
        val dataLength: Int,
        val isDirectory: Boolean
    )

    private fun readIso9660Records(file: File): List<IsoRecord> {
        val results = mutableListOf<IsoRecord>()
        RandomAccessFile(file, "r").use { raf ->
            val sector = ByteArray(2048)
            var foundPvd = false
            for (lba in 16..32) {
                if (lba.toLong() * 2048L + 2048L > raf.length()) break
                raf.seek(lba.toLong() * 2048L)
                raf.readFully(sector)
                val type = sector[0].toInt() and 0xFF
                val id = String(sector, 1, 5, Charsets.US_ASCII)
                if (type == 1 && id == "CD001") {
                    foundPvd = true
                    break
                }
                if (type == 255) break
            }
            if (!foundPvd) throw IllegalArgumentException("Invalid or unsupported ISO 9660 image.")
            val rootExtent = leInt(sector, 156 + 2)
            val rootLength = leInt(sector, 156 + 10)
            walkIsoDirectory(raf, rootExtent, rootLength, "", results, depth = 0)
        }
        return results
    }

    private fun walkIsoDirectory(
        raf: RandomAccessFile,
        extentLba: Int,
        length: Int,
        prefix: String,
        out: MutableList<IsoRecord>,
        depth: Int
    ) {
        if (depth > 16 || length <= 0 || length > 8 * 1024 * 1024) return
        val buf = ByteArray(length)
        raf.seek(extentLba.toLong() * 2048L)
        raf.readFully(buf)
        var offset = 0
        while (offset < buf.size) {
            val recLen = buf[offset].toInt() and 0xFF
            if (recLen == 0) {
                val nextSector = ((offset / 2048) + 1) * 2048
                if (nextSector <= offset || nextSector >= buf.size) break
                offset = nextSector
                continue
            }
            if (offset + recLen > buf.size) break
            val childLba = leInt(buf, offset + 2)
            val childLen = leInt(buf, offset + 10)
            val flags = buf[offset + 25].toInt() and 0xFF
            val isDir = (flags and 0x02) != 0
            val nameLen = buf[offset + 32].toInt() and 0xFF
            if (nameLen > 0 && offset + 33 + nameLen <= buf.size) {
                val rawName = String(buf, offset + 33, nameLen, Charsets.UTF_8)
                val isSpecial = rawName == "\u0000" || rawName == "\u0001"
                if (!isSpecial) {
                    val cleanName = rawName.substringBefore(';').trimEnd('.')
                    if (cleanName.isNotBlank()) {
                        val fullPath = if (prefix.isEmpty()) cleanName else "$prefix/$cleanName"
                        out.add(IsoRecord(fullPath, childLba, childLen, isDir))
                        if (isDir) {
                            walkIsoDirectory(raf, childLba, childLen, fullPath, out, depth + 1)
                        }
                    }
                }
            }
            offset += recLen
        }
    }

    private fun leInt(buf: ByteArray, off: Int): Int {
        return (buf[off].toInt() and 0xFF) or
            ((buf[off + 1].toInt() and 0xFF) shl 8) or
            ((buf[off + 2].toInt() and 0xFF) shl 16) or
            ((buf[off + 3].toInt() and 0xFF) shl 24)
    }

    /**
     * Prevents Zip-Slip / Path Traversal by verifying every extracted entry stays strictly inside destDir.
     */
    private fun safeOutputFile(destDir: File, entryName: String): File {
        val sanitized = entryName.replace('\\', '/').trimStart('/')
        val outFile = File(destDir, sanitized)
        val destCanonical = destDir.canonicalPath
        val outCanonical = outFile.canonicalPath
        if (outCanonical != destCanonical && !outCanonical.startsWith("$destCanonical${File.separator}")) {
            throw SecurityException("Blocked unsafe archive entry path: $entryName")
        }
        return outFile
    }
}
