package com.snitrix.snitify.utils

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object ProfileManager {
    private const val PREFS_NAME = "snitify_profile_prefs"
    private const val KEY_DISPLAY_NAME = "profile_display_name"
    private const val KEY_BIO = "profile_bio"
    private const val KEY_AVATAR_PATH = "profile_avatar_path"
    private const val KEY_AVATAR_BASE64 = "profile_avatar_base64"
    private const val AVATAR_FILE_NAME = "profile_avatar.jpg"
    private const val MAX_AVATAR_BYTES = 50 * 1024
    private const val MAX_AVATAR_DIM = 256

    private var prefs: SharedPreferences? = null

    private val _displayName = MutableStateFlow("User")
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _bio = MutableStateFlow("Listening on Snitify")
    val bio: StateFlow<String> = _bio.asStateFlow()

    private val _avatarPath = MutableStateFlow<String?>(null)
    val avatarPath: StateFlow<String?> = _avatarPath.asStateFlow()

    private val _avatarBase64 = MutableStateFlow<String?>(null)
    val avatarBase64: StateFlow<String?> = _avatarBase64.asStateFlow()

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            val name = prefs?.getString(KEY_DISPLAY_NAME, "User") ?: "User"
            _displayName.value = name

            val savedBio = prefs?.getString(KEY_BIO, "Listening on Snitify") ?: "Listening on Snitify"
            _bio.value = savedBio

            val path = prefs?.getString(KEY_AVATAR_PATH, null)
            if (path != null && File(path).exists()) {
                _avatarPath.value = path
            } else {
                _avatarPath.value = null
            }

            _avatarBase64.value = prefs?.getString(KEY_AVATAR_BASE64, null)?.takeIf { it.isNotBlank() }
        }
    }

    const val MAX_DISPLAY_NAME_LEN = 80
    const val MAX_BIO_LEN = 200
    private val CONTROL_AND_BIDI_REGEX = Regex("[\\x00-\\x1F\\x7F\\u202A-\\u202E\\u2066-\\u2069]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    /** Strips invisible control/bidi characters, collapses whitespace, trims, and caps length. */
    fun sanitizeText(value: String, maxLen: Int): String {
        return value
            .replace(CONTROL_AND_BIDI_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .take(maxLen)
    }

    fun setDisplayName(name: String, syncToCloud: Boolean = true) {
        val trimmed = sanitizeText(name, MAX_DISPLAY_NAME_LEN).ifEmpty { "User" }
        _displayName.value = trimmed
        prefs?.edit()?.putString(KEY_DISPLAY_NAME, trimmed)?.apply()
        if (syncToCloud) {
            com.snitrix.snitify.data.db.DatabaseManager.enqueueProfileSync()
        }
    }

    fun setBio(newBio: String, syncToCloud: Boolean = true) {
        val trimmed = sanitizeText(newBio, MAX_BIO_LEN)
        _bio.value = trimmed
        prefs?.edit()?.putString(KEY_BIO, trimmed)?.apply()
        if (syncToCloud) {
            com.snitrix.snitify.data.db.DatabaseManager.enqueueProfileSync()
        }
    }

    fun hasCustomDisplayName(): Boolean {
        val current = _displayName.value.trim()
        return current.isNotEmpty() && !current.equals("User", ignoreCase = true)
    }

    fun saveAvatar(context: Context, uri: Uri): Boolean {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
            val original = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return false

            // Scale down to max 256px on longest edge for crisp circular avatars at tiny size
            val ratio = minOf(
                MAX_AVATAR_DIM.toFloat() / original.width.coerceAtLeast(1),
                MAX_AVATAR_DIM.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val scaledW = (original.width * ratio).toInt().coerceAtLeast(1)
            val scaledH = (original.height * ratio).toInt().coerceAtLeast(1)
            val bitmap = if (scaledW != original.width || scaledH != original.height) {
                Bitmap.createScaledBitmap(original, scaledW, scaledH, true).also {
                    if (it !== original) original.recycle()
                }
            } else {
                original
            }

            // Progressively lower JPEG quality until <= 50 KB
            val out = ByteArrayOutputStream()
            var quality = 85
            do {
                out.reset()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                quality -= 10
            } while (out.size() > MAX_AVATAR_BYTES && quality >= 25)
            bitmap.recycle()

            val compressedBytes = out.toByteArray()
            val destinationFile = File(context.filesDir, AVATAR_FILE_NAME)
            FileOutputStream(destinationFile).use { it.write(compressedBytes) }

            val dataUri = "data:image/jpeg;base64," +
                Base64.encodeToString(compressedBytes, Base64.NO_WRAP)

            if (destinationFile.exists() && destinationFile.length() > 0) {
                _avatarPath.value = destinationFile.absolutePath
                _avatarBase64.value = dataUri
                prefs?.edit()
                    ?.putString(KEY_AVATAR_PATH, destinationFile.absolutePath)
                    ?.putString(KEY_AVATAR_BASE64, dataUri)
                    ?.apply()
                com.snitrix.snitify.data.db.DatabaseManager.enqueueProfileSync()
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** Applies a Base64 avatar pulled from Supabase without re-triggering an upload loop. */
    fun setRemoteAvatarBase64(context: Context, dataUri: String) {
        if (!dataUri.startsWith("data:image/") || !dataUri.contains("base64,")) return
        runCatching {
            val base64Part = dataUri.substringAfter("base64,")
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            if (bytes.isEmpty() || bytes.size > 65 * 1024) return
            val destinationFile = File(context.filesDir, AVATAR_FILE_NAME)
            FileOutputStream(destinationFile).use { it.write(bytes) }
            _avatarPath.value = destinationFile.absolutePath
            _avatarBase64.value = dataUri
            prefs?.edit()
                ?.putString(KEY_AVATAR_PATH, destinationFile.absolutePath)
                ?.putString(KEY_AVATAR_BASE64, dataUri)
                ?.apply()
        }
    }

    fun resetForSignOut(context: Context) {
        runCatching {
            val avatarFile = File(context.filesDir, AVATAR_FILE_NAME)
            if (avatarFile.exists()) avatarFile.delete()
        }
        _displayName.value = "User"
        _bio.value = "Listening on Snitify"
        _avatarPath.value = null
        _avatarBase64.value = null
        prefs?.edit()?.clear()?.apply()
    }

    fun removeAvatar(context: Context) {
        try {
            val avatarFile = File(context.filesDir, AVATAR_FILE_NAME)
            if (avatarFile.exists()) {
                avatarFile.delete()
            }
            _avatarPath.value = null
            _avatarBase64.value = null
            prefs?.edit()
                ?.remove(KEY_AVATAR_PATH)
                ?.remove(KEY_AVATAR_BASE64)
                ?.apply()
            com.snitrix.snitify.data.db.DatabaseManager.enqueueProfileSync()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
