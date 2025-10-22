package com.example.oknavdom.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Менеджер для безопасного хранения учетных данных водителя.
 * Использует EncryptedSharedPreferences для шифрования данных на устройстве.
 */
@Singleton
class CredentialsManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val PREFS_FILENAME = "encrypted_credentials"
        private const val KEY_LOGIN = "saved_login"
        private const val KEY_PASSWORD = "saved_password"
        private const val KEY_REMEMBER_ME = "remember_me"
    }

    private val encryptedPrefs: SharedPreferences by lazy {
        try {
            // Создаем MasterKey для шифрования
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            // Создаем EncryptedSharedPreferences
            EncryptedSharedPreferences.create(
                context,
                PREFS_FILENAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            android.util.Log.e("CredentialsManager", "Ошибка создания EncryptedSharedPreferences", e)
            // В случае ошибки используем обычные SharedPreferences (резервный вариант)
            context.getSharedPreferences(PREFS_FILENAME, Context.MODE_PRIVATE)
        }
    }

    /**
     * Сохранить учетные данные водителя
     */
    fun saveCredentials(login: String, password: String) {
        try {
            encryptedPrefs.edit()
                .putString(KEY_LOGIN, login)
                .putString(KEY_PASSWORD, password)
                .putBoolean(KEY_REMEMBER_ME, true)
                .apply()
            android.util.Log.d("CredentialsManager", "Учетные данные успешно сохранены")
        } catch (e: Exception) {
            android.util.Log.e("CredentialsManager", "Ошибка сохранения учетных данных", e)
        }
    }

    /**
     * Получить сохраненный логин
     */
    fun getSavedLogin(): String? {
        return try {
            if (isRememberMeEnabled()) {
                encryptedPrefs.getString(KEY_LOGIN, null)
            } else {
                null
            }
        } catch (e: Exception) {
            android.util.Log.e("CredentialsManager", "Ошибка получения логина", e)
            null
        }
    }

    /**
     * Получить сохраненный пароль
     */
    fun getSavedPassword(): String? {
        return try {
            if (isRememberMeEnabled()) {
                encryptedPrefs.getString(KEY_PASSWORD, null)
            } else {
                null
            }
        } catch (e: Exception) {
            android.util.Log.e("CredentialsManager", "Ошибка получения пароля", e)
            null
        }
    }

    /**
     * Проверить, включено ли запоминание учетных данных
     */
    fun isRememberMeEnabled(): Boolean {
        return try {
            encryptedPrefs.getBoolean(KEY_REMEMBER_ME, false)
        } catch (e: Exception) {
            android.util.Log.e("CredentialsManager", "Ошибка проверки remember_me", e)
            false
        }
    }

    /**
     * Проверить наличие сохраненных учетных данных
     */
    fun hasSavedCredentials(): Boolean {
        return !getSavedLogin().isNullOrBlank() && !getSavedPassword().isNullOrBlank()
    }

    /**
     * Очистить сохраненные учетные данные
     */
    fun clearCredentials() {
        try {
            encryptedPrefs.edit()
                .remove(KEY_LOGIN)
                .remove(KEY_PASSWORD)
                .putBoolean(KEY_REMEMBER_ME, false)
                .apply()
            android.util.Log.d("CredentialsManager", "Учетные данные успешно удалены")
        } catch (e: Exception) {
            android.util.Log.e("CredentialsManager", "Ошибка удаления учетных данных", e)
        }
    }
}

