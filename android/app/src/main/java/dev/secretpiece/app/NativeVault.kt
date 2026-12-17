package dev.secretpiece.app

import org.json.JSONArray
import org.json.JSONObject

/**
 * JNI bridge over the shared Rust core (`sp-ffi`).
 *
 * The vault is opened straight from the SAF file descriptor: the container is
 * never copied into app storage, so reading from an OTG USB drive stays direct.
 * A brand-new empty container is created through the same descriptor.
 */
object NativeVault {
    init {
        System.loadLibrary("sp_ffi")
    }

    external fun openFd(fd: Int, password: String): Long
    external fun createFd(fd: Int, password: String): Long
    external fun changePassword(handle: Long, oldPassword: String, newPassword: String): Int
    external fun list(handle: Long, prefix: String): String
    external fun read(handle: Long, path: String): ByteArray?
    external fun put(handle: Long, path: String, data: ByteArray): Int
    external fun mkdir(handle: Long, path: String): Int
    external fun remove(handle: Long, path: String): Int
    external fun shred(handle: Long, path: String): Int
    external fun move(handle: Long, from: String, to: String): Int
    external fun shares(handle: Long, password: String, total: Int, threshold: Int): String
    external fun ftpTest(
        host: String, port: String, user: String, password: String, path: String,
    ): String
    external fun ftpDownload(
        host: String, port: String, user: String, password: String,
        path: String, local: String,
    ): String
    external fun ftpUpload(
        host: String, port: String, user: String, password: String,
        path: String, local: String,
    ): String
    external fun ftpBytes(
        host: String, port: String, user: String, password: String, path: String,
    ): ByteArray?
    external fun ftpPutBytes(
        host: String, port: String, user: String, password: String,
        path: String, bytes: ByteArray,
    ): String
    external fun memCreate(bytes: ByteArray): Int
    external fun memRead(fd: Int): ByteArray?
    external fun memDup(fd: Int): Int
    external fun memClose(fd: Int)
    external fun info(handle: Long): String?
    external fun verify(handle: Long): Int
    external fun close(handle: Long)
    external fun version(): String
    /** SemVer of the Rust core, e.g. `1.32.0`; used by the update checker. */
    external fun versionName(): String
}

data class VaultEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val size: Long,
)

data class VaultStats(
    val bytes: Long,
    val payload: Long,
    val files: Long,
    val dirs: Long,
    val generation: Long,
)

fun parseEntries(json: String?): List<VaultEntry> = runCatching {
    val array = JSONArray(json ?: "[]")
    buildList {
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            add(
                VaultEntry(
                    name = item.optString("name"),
                    path = item.optString("path"),
                    isDir = item.optString("kind") == "dir",
                    size = item.optLong("size"),
                ),
            )
        }
    }.sortedWith(compareByDescending<VaultEntry> { it.isDir }.thenBy { it.name.lowercase() })
}.getOrDefault(emptyList())

fun parseStats(json: String?): VaultStats? = runCatching {
    val objectValue = JSONObject(json ?: return null)
    VaultStats(
        bytes = objectValue.optLong("bytes"),
        payload = objectValue.optLong("payload"),
        files = objectValue.optLong("files"),
        dirs = objectValue.optLong("dirs"),
        generation = objectValue.optLong("generation"),
    )
}.getOrNull()

fun humanBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KiB", "MiB", "GiB", "TiB")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return String.format("%.1f %s", value, units[unit])
}
