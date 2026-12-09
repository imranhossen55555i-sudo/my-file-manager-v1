package com.example

import com.example.data.local.SettingsDataStore
import com.example.domain.archive.ArchiveCompressionLevel
import com.example.domain.archive.ArchiveCreateRequest
import com.example.domain.archive.ArchiveCreationFormat
import com.example.domain.archive.ArchiveEngine
import com.example.domain.model.FileTypeFilter
import com.example.domain.model.ManagedFile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExampleUnitTest {

    @Test
    fun archiveEngine_createsListsAndExtracts_ZipAes_7z_TarGz_TarBz2_TarXz() = runTest {
        val engine = ArchiveEngine()
        val workDir = Files.createTempDirectory("matrix_arc_test").toFile()
        try {
            val srcFile = File(workDir, "classified.txt").apply { writeText("Matrix Vault Secret") }
            val outDir = File(workDir, "archives").apply { mkdirs() }

            // 1. Encrypted AES-256 ZIP
            val zipFile = engine.createArchive(
                ArchiveCreateRequest(
                    sourcePaths = listOf(srcFile.absolutePath),
                    archiveName = "vault_secret",
                    format = ArchiveCreationFormat.ZIP,
                    compressionLevel = ArchiveCompressionLevel.MAXIMUM,
                    password = "NeoPassword123",
                    destinationDir = outDir,
                    splitEnabled = false,
                    splitSizeMb = 5
                )
            ).getOrThrow()
            assertTrue(zipFile.exists())
            val zipEntries = engine.listEntries(zipFile, "NeoPassword123").getOrThrow()
            assertEquals(1, zipEntries.size)
            assertTrue(zipEntries[0].encrypted)

            val zipOut = File(workDir, "out_zip")
            assertEquals(1, engine.extractArchive(zipFile, zipOut, "NeoPassword123").getOrThrow())
            assertEquals("Matrix Vault Secret", File(zipOut, "classified.txt").readText())

            // 2. 7Z, TAR.GZ, TAR.BZ2, TAR.XZ
            for (fmt in listOf(
                ArchiveCreationFormat.SEVEN_Z,
                ArchiveCreationFormat.TAR_GZ,
                ArchiveCreationFormat.TAR_BZ2,
                ArchiveCreationFormat.TAR_XZ,
                ArchiveCreationFormat.TAR
            )) {
                val created = engine.createArchive(
                    ArchiveCreateRequest(
                        sourcePaths = listOf(srcFile.absolutePath),
                        archiveName = "bundle_${fmt.name.lowercase()}",
                        format = fmt,
                        compressionLevel = ArchiveCompressionLevel.NORMAL,
                        password = "",
                        destinationDir = outDir,
                        splitEnabled = false,
                        splitSizeMb = 5
                    )
                ).getOrThrow()
                assertTrue("Expected ${fmt.ext} to exist", created.exists())
                val listed = engine.listEntries(created).getOrThrow()
                assertTrue("Expected entries in ${fmt.ext}", listed.isNotEmpty())
                val extractDest = File(workDir, "out_${fmt.name}")
                val count = engine.extractArchive(created, extractDest).getOrThrow()
                assertTrue(count >= 1)
                assertEquals("Matrix Vault Secret", File(extractDest, "classified.txt").readText())
            }

            // 3. Zip-Slip path traversal protection
            val evilZip = File(workDir, "evil.zip")
            ZipOutputStream(evilZip.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("../../outside_escape.txt"))
                zos.write("blocked".toByteArray())
                zos.closeEntry()
            }
            val evilRes = engine.extractArchive(evilZip, File(workDir, "safe_out"))
            assertTrue(evilRes.isFailure)
        } finally {
            workDir.deleteRecursively()
        }
    }

    @Test
    fun managedFile_classifiesAllSupportedTypes() {
        val archive = ManagedFile("/v/a.7z", "a.7z", "/v", false, 100, 0, "7z", "application/x-7z-compressed")
        val apk = ManagedFile("/v/app.apk", "app.apk", "/v", false, 100, 0, "apk", "application/vnd.android.package-archive")
        val img = ManagedFile("/v/pic.png", "pic.png", "/v", false, 100, 0, "png", "image/png")
        val vid = ManagedFile("/v/clip.mp4", "clip.mp4", "/v", false, 100, 0, "mp4", "video/mp4")
        val aud = ManagedFile("/v/track.mp3", "track.mp3", "/v", false, 100, 0, "mp3", "audio/mpeg")

        assertEquals(FileTypeFilter.ARCHIVE, archive.typeCategory)
        assertEquals(FileTypeFilter.APK, apk.typeCategory)
        assertEquals(FileTypeFilter.IMAGE, img.typeCategory)
        assertEquals(FileTypeFilter.VIDEO, vid.typeCategory)
        assertEquals(FileTypeFilter.AUDIO, aud.typeCategory)
    }

    @Test
    fun settingsDataStore_normalizesServerUrls() {
        assertEquals("https://api.example.up.railway.app/", SettingsDataStore.normalizeBaseUrl("api.example.up.railway.app"))
        assertEquals("http://10.0.2.2:3000/", SettingsDataStore.normalizeBaseUrl("http://10.0.2.2:3000"))
    }
}
