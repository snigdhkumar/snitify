package com.snitrix.snitify.utils

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream

object ProfileManager {
    private const val PREFS_NAME = "snitify_profile_prefs"
    private const val KEY_DISPLAY_NAME = "profile_display_name"
    private const val KEY_BIO = "profile_bio"
    private const val KEY_AVATAR_PATH = "profile_avatar_path"
    private const val AVATAR_FILE_NAME = "profile_avatar.jpg"

    private var prefs: SharedPreferences? = null

    private val _displayName = MutableStateFlow("User")
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _bio = MutableStateFlow("Listening on Snitify")
    val bio: StateFlow<String> = _bio.asStateFlow()

    private val _avatarPath = MutableStateFlow<String?>(null)
    val avatarPath: StateFlow<String?> = _avatarPath.asStateFlow()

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
        }
    }

    fun setDisplayName(name: String) {
        val trimmed = name.trim().ifEmpty { "User" }
        _displayName.value = trimmed
        prefs?.edit()?.putString(KEY_DISPLAY_NAME, trimmed)?.apply()
    }

    fun setBio(newBio: String) {
        val trimmed = newBio.trim()
        _bio.value = trimmed
        prefs?.edit()?.putString(KEY_BIO, trimmed)?.apply()
    }

    fun saveAvatar(context: Context, uri: Uri): Boolean {
        return try {
            val destinationFile = File(context.filesDir, AVATAR_FILE_NAME)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destinationFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (destinationFile.exists() && destinationFile.length() > 0) {
                _avatarPath.value = destinationFile.absolutePath
                prefs?.edit()?.putString(KEY_AVATAR_PATH, destinationFile.absolutePath)?.apply()
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun removeAvatar(context: Context) {
        try {
            val avatarFile = File(context.filesDir, AVATAR_FILE_NAME)
            if (avatarFile.exists()) {
                avatarFile.delete()
            }
            _avatarPath.value = null
            prefs?.edit()?.remove(KEY_AVATAR_PATH)?.apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
