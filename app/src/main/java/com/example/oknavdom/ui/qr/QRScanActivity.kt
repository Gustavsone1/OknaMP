// ВРЕМЕННО ОТКЛЮЧЕНО: Сканирование ШК/QR кодов
/*
package com.example.oknavdom.ui.qr

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class QRScanActivity : ComponentActivity() {
    
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            startQRScan()
        } else {
            // Permission denied, show error
        }
    }
    
    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            // QR code scanned successfully
            setResult(RESULT_OK, intent.putExtra("qr_result", result.contents))
            finish()
        } else {
            // Scan cancelled or failed
            finish()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Сразу запускаем сканирование без промежуточного экрана
        checkCameraPermission()
    }
    
    private fun checkCameraPermission() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                startQRScan()
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }
    
    private fun startQRScan() {
        val options = ScanOptions().apply {
            // Поддерживаем EAN-13 и другие форматы штрих-кодов
            setDesiredBarcodeFormats(
                ScanOptions.EAN_13,
                ScanOptions.EAN_8,
                ScanOptions.UPC_A,
                ScanOptions.UPC_E,
                ScanOptions.CODE_128,
                ScanOptions.CODE_39,
                ScanOptions.CODE_93,
                ScanOptions.ITF,
                ScanOptions.RSS_14,
                ScanOptions.RSS_EXPANDED,
                ScanOptions.QR_CODE,
                ScanOptions.DATA_MATRIX,
                ScanOptions.PDF_417
            )
            setPrompt("Наведите камеру на штрих-код EAN-13")
            setCameraId(0)
            setBeepEnabled(true) // Включаем звук при успешном сканировании
            setBarcodeImageEnabled(true)
            setOrientationLocked(false)
            setTimeout(30000) // 30 секунд на сканирование
        }
        qrScanLauncher.launch(options)
    }
}
*/

