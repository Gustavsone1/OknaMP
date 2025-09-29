# Тест API 1С через PowerShell
Write-Host "Тестирование API 1С..." -ForegroundColor Green

$uri = "https://vdomokna.com/logistic/c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877"
$body = @{
    name = "Authorization"
    login = "БеласикАА"
    password = "12345"
    dt = "25.09.2024"
} | ConvertTo-Json

Write-Host "Отправка запроса..." -ForegroundColor Yellow
Write-Host "URL: $uri" -ForegroundColor Cyan
Write-Host "Body: $body" -ForegroundColor Cyan

try {
    $response = Invoke-RestMethod -Uri $uri -Method POST -Body $body -ContentType "application/json" -ErrorAction Stop
    
    Write-Host "Успешный ответ!" -ForegroundColor Green
    Write-Host "Тип ответа: $($response.GetType().Name)" -ForegroundColor Cyan
    
    # Сохраняем ответ в файл
    $timestamp = Get-Date -Format "yyyy-MM-dd_HH-mm-ss"
    $filename = "api_response_$timestamp.json"
    
    $response | ConvertTo-Json -Depth 10 | Out-File -FilePath $filename -Encoding UTF8
    Write-Host "Ответ сохранен в файл: $filename" -ForegroundColor Green
    
    # Выводим структуру
    Write-Host "`n=== СТРУКТУРА ОТВЕТА ===" -ForegroundColor Magenta
    $response | ConvertTo-Json -Depth 5 | Write-Host
    
} catch {
    Write-Host "Ошибка: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "Статус: $($_.Exception.Response.StatusCode)" -ForegroundColor Red
    
    if ($_.Exception.Response) {
        $reader = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream())
        $responseBody = $reader.ReadToEnd()
        Write-Host "Тело ошибки: $responseBody" -ForegroundColor Red
        
        # Сохраняем ошибку в файл
        $timestamp = Get-Date -Format "yyyy-MM-dd_HH-mm-ss"
        $filename = "api_error_$timestamp.txt"
        $responseBody | Out-File -FilePath $filename -Encoding UTF8
        Write-Host "Ошибка сохранена в файл: $filename" -ForegroundColor Yellow
    }
}

Write-Host "`nТестирование завершено." -ForegroundColor Green
