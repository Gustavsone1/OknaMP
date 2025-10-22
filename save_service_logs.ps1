# Скрипт для сохранения логов услуг в файл
# Использование: .\save_service_logs.ps1

$timestamp = Get-Date -Format "dd_MM_yyyy_HH_mm_ss"
$logFile = "service_logs_$timestamp.txt"

Write-Host "=== Сохранение логов услуг в файл ===" -ForegroundColor Cyan
Write-Host "Файл: $logFile" -ForegroundColor Yellow
Write-Host ""

# Проверяем, подключено ли устройство
$devices = adb devices
if ($devices -match "device$") {
    Write-Host "Устройство подключено!" -ForegroundColor Green
    Write-Host "Извлекаем логи..." -ForegroundColor Gray
    
    # Получаем все логи по тегу AuthRepository и сохраняем в файл
    adb logcat -d -s "AuthRepository:D" "*:E" > $logFile
    
    $fileSize = (Get-Item $logFile).Length
    
    if ($fileSize -gt 0) {
        Write-Host ""
        Write-Host "Логи успешно сохранены в файл: $logFile" -ForegroundColor Green
        Write-Host "Размер файла: $fileSize байт" -ForegroundColor Gray
        Write-Host ""
        Write-Host "Показываю последние 50 строк:" -ForegroundColor Yellow
        Write-Host ""
        Get-Content $logFile -Tail 50
    } else {
        Write-Host ""
        Write-Host "Логи пусты. Возможно приложение еще не запускалось или логи были очищены." -ForegroundColor Yellow
    }
} else {
    Write-Host "Ошибка: Устройство не подключено!" -ForegroundColor Red
    Write-Host "Подключите устройство через USB или WiFi и включите отладку по USB" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "Доступные устройства:" -ForegroundColor Gray
    adb devices
}

