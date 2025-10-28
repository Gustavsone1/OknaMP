# Скрипт для просмотра логов приложения с фильтрацией ошибок
# Использование: .\view_crash_logs.ps1

Write-Host "=== Логи приложения Okna-v-Dom-Courier ===" -ForegroundColor Green
Write-Host "Фильтрация по тегу RoutesScreen и ошибкам..." -ForegroundColor Yellow
Write-Host ""

# Получаем логи с фильтрацией по тегу RoutesScreen и ошибкам
adb logcat -c  # Очищаем буфер логов
Write-Host "Буфер логов очищен. Запустите приложение и воспроизведите ошибку..." -ForegroundColor Cyan
Write-Host "Нажмите Ctrl+C для остановки просмотра логов" -ForegroundColor Cyan
Write-Host ""

# Фильтруем логи по тегу RoutesScreen и ошибкам
adb logcat | Select-String -Pattern "(RoutesScreen|AndroidRuntime|FATAL|ERROR|Exception|Crash)" | ForEach-Object {
    $line = $_.Line
    if ($line -match "RoutesScreen") {
        Write-Host $line -ForegroundColor Green
    } elseif ($line -match "(FATAL|ERROR|Exception|Crash)") {
        Write-Host $line -ForegroundColor Red
    } else {
        Write-Host $line -ForegroundColor Yellow
    }
}
