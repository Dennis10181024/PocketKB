package com.pocketkb.android.data

import android.content.ContentResolver
import android.net.Uri
import com.pocketkb.android.BuildConfig
import java.security.DigestOutputStream
import java.security.MessageDigest

internal data class ExportReceipt(val uri: Uri, val snapshot: DrillSnapshot, val checksum: ByteArray) {
    fun verify(resolver: ContentResolver) {
        val digest = MessageDigest.getInstance("SHA-256")
        checkNotNull(resolver.openInputStream(uri)).use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val size = input.read(buffer)
                if (size < 0) break
                digest.update(buffer, 0, size)
            }
        }
        check(checksum.contentEquals(digest.digest()))
    }
}

internal fun exportDrills(
    resolver: ContentResolver, uri: Uri, snapshot: DrillSnapshot, performance: (List<String>) -> String,
): ExportReceipt {
    val hash = MessageDigest.getInstance("SHA-256")
    checkNotNull(resolver.openOutputStream(uri, "wt")).use {
        snapshot.writeZip(DigestOutputStream(it, hash), BuildConfig.VERSION_NAME, performance)
    }
    return ExportReceipt(uri, snapshot, hash.digest()).also { it.verify(resolver) }
}
