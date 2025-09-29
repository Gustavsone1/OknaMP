# Скрипт для просмотра логов приложения в консоли
# Использование: .\view_logs.ps1

Write-Host "=== ПРОСМОТР ЛОГОВ ПРИЛОЖЕНИЯ ОКНА В ДОМ ===" -ForegroundColor Green
Write-Host ""

# Проверяем, подключено ли устройство
$devices = adb devices
if ($devices -match "device$") {
    Write-Host "✓ Устройство подключено" -ForegroundColor Green
    
    # Очищаем предыдущие логи
    Write-Host "Очистка предыдущих логов..." -ForegroundColor Yellow
    adb logcat -c
    
    Write-Host ""
    Write-Host "=== НАЧИНАЕМ МОНИТОРИНГ ЛОГОВ ===" -ForegroundColor Cyan
    Write-Host "Теперь запустите приложение и попробуйте авторизоваться" -ForegroundColor Yellow
    Write-Host "Для остановки нажмите Ctrl+C" -ForegroundColor Yellow
    Write-Host ""
    
    # Фильтруем логи по тегам нашего приложения
    adb logcat | Select-String -Pattern "(AuthViewModel|LoginUseCase|AuthRepository|OkHttp)"
} else {
    Write-Host "✗ Устройство не подключено или не найдено" -ForegroundColor Red
    Write-Host "Убедитесь, что:"
    Write-Host "1. USB отладка включена на устройстве"
    Write-Host "2. Устройство подключено к компьютеру"
    Write-Host "3. Установлены драйверы ADB"
    Write-Host ""
    Write-Host "Для установки ADB:"
    Write-Host "1. Скачайте Android SDK Platform Tools"
    Write-Host "2. Добавьте путь к adb.exe в переменную PATH"
}
