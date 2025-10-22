# Скрипт для просмотра логов услуг в реальном времени
# Использование: .\view_service_logs.ps1

Write-Host "=== Просмотр логов услуг (addservice/servicedelete) ===" -ForegroundColor Cyan
Write-Host "Фильтр: AuthRepository" -ForegroundColor Yellow
Write-Host "Для остановки нажмите Ctrl+C" -ForegroundColor Gray
Write-Host ""

# Проверяем, подключено ли устройство
$devices = adb devices
if ($devices -match "device$") {
    Write-Host "Устройство подключено!" -ForegroundColor Green
    Write-Host ""
    
    # Очищаем старые логи
    adb logcat -c
    
    # Показываем логи с фильтром по AuthRepository
    adb logcat -s "AuthRepository:D" "*:E"
} else {
    Write-Host "Ошибка: Устройство не подключено!" -ForegroundColor Red
    Write-Host "Подключите устройство через USB или WiFi и включите отладку по USB" -ForegroundColor Yellow
    Write-Host ""
    Write-Host "Доступные устройства:" -ForegroundColor Gray
    adb devices
}

