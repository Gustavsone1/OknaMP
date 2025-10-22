package com.example.oknavdom.ui.component

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log

object NavigationUtils {
    
    /**
     * Открывает Яндекс.Карты с указанным адресом
     * @param context Контекст приложения
     * @param address Адрес для навигации
     */
    fun openYandexMaps(context: Context, address: String) {
        try {
            // Кодируем адрес для URL
            val encodedAddress = Uri.encode(address)
            
            // Создаем Intent для Яндекс.Карт
            val yandexMapsIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("yandexmaps://maps.yandex.ru/?text=$encodedAddress")
                setPackage("ru.yandex.yandexmaps")
            }
            
            // Проверяем, установлено ли приложение Яндекс.Карты
            if (yandexMapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(yandexMapsIntent)
                Log.d("NavigationUtils", "Opened Yandex Maps with address: $address")
            } else {
                // Если Яндекс.Карты не установлены, открываем в браузере
                openInBrowser(context, address)
            }
        } catch (e: Exception) {
            Log.e("NavigationUtils", "Error opening Yandex Maps", e)
            // В случае ошибки открываем в браузере
            openInBrowser(context, address)
        }
    }
    
    /**
     * Открывает адрес в браузере как запасной вариант
     * @param context Контекст приложения
     * @param address Адрес для навигации
     */
    private fun openInBrowser(context: Context, address: String) {
        try {
            val encodedAddress = Uri.encode(address)
            val browserIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://yandex.ru/maps/?text=$encodedAddress")
            }
            context.startActivity(browserIntent)
            Log.d("NavigationUtils", "Opened in browser with address: $address")
        } catch (e: Exception) {
            Log.e("NavigationUtils", "Error opening in browser", e)
        }
    }
    
    /**
     * Открывает Google Maps как альтернативу
     * @param context Контекст приложения
     * @param address Адрес для навигации
     */
    fun openGoogleMaps(context: Context, address: String) {
        try {
            val encodedAddress = Uri.encode(address)
            val googleMapsIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("geo:0,0?q=$encodedAddress")
                setPackage("com.google.android.apps.maps")
            }
            
            if (googleMapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(googleMapsIntent)
                Log.d("NavigationUtils", "Opened Google Maps with address: $address")
            } else {
                openInBrowser(context, address)
            }
        } catch (e: Exception) {
            Log.e("NavigationUtils", "Error opening Google Maps", e)
            openInBrowser(context, address)
        }
    }
}
