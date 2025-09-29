# Инструкция по отладке авторизации

## 🔍 Что было добавлено

### 1. Подробное логирование в AuthViewModel
- Логирование попыток входа
- Логирование успешных и неуспешных результатов
- Логирование исключений

### 2. Логирование в LoginUseCase
- Отслеживание вызовов use case
- Логирование результатов от repository

### 3. Уже существующее логирование в AuthRepositoryImpl
- Детальное логирование HTTP запросов
- Логирование ответов сервера
- Логирование структуры данных
- Логирование ошибок

### 4. HTTP логирование через OkHttp
- Полные HTTP запросы и ответы
- Заголовки и тело запросов

## 📱 Как использовать

### Шаг 1: Установите APK
```bash
# Установите новую версию APK на устройство
adb install apk-releases/Okna-v-Dom-Courier-v1.6-enhanced-logging.apk
```

### Шаг 2: Запустите мониторинг логов
```bash
# Запустите скрипт для просмотра логов
.\view_logs.ps1
```

### Шаг 3: Тестируйте авторизацию
1. Откройте приложение на телефоне
2. Введите логин и пароль
3. Нажмите "Войти"
4. Смотрите логи в консоли

## 📋 Что искать в логах

### Теги для фильтрации:
- `AuthViewModel` - логи из ViewModel
- `LoginUseCase` - логи из Use Case
- `AuthRepository` - логи из Repository
- `OkHttp` - HTTP запросы и ответы

### Ключевые моменты:
1. **Начало авторизации**: `=== LOGIN ATTEMPT START ===`
2. **HTTP запрос**: `=== SENDING REQUEST ===`
3. **HTTP ответ**: `=== API RESPONSE DEBUG ===`
4. **Структура данных**: `=== RESPONSE STRUCTURE ===`
5. **Ошибки**: `Login failed` или `HTTP Error`

## 🐛 Типичные проблемы

### 1. Проблемы с сетью
- Ищите `UnknownHostException` или `SocketTimeoutException`
- Проверьте URL в логах

### 2. Проблемы с парсингом JSON
- Ищите `JsonSyntaxException`
- Проверьте формат ответа сервера

### 3. Проблемы с авторизацией
- Проверьте код ответа HTTP (200, 401, 403, 500)
- Проверьте содержимое ответа сервера

## 📊 Пример логов

```
D/AuthViewModel: === LOGIN ATTEMPT START ===
D/AuthViewModel: Phone/Email: test@example.com
D/AuthViewModel: Password length: 8
D/LoginUseCase: === USE CASE CALLED ===
D/AuthRepository: === SENDING REQUEST ===
D/AuthRepository: URL: https://vdomokna.com/logistic/...
D/AuthRepository: Request body: LoginRequest(name=Authorization, login=test@example.com, password=********, dt=15.12.2024)
D/AuthRepository: === API RESPONSE DEBUG ===
D/AuthRepository: Response code: 200
D/AuthRepository: Response body: LoginResponse(success=true, driver=DriverInfo(...), ...)
```

## 🛠️ Дополнительные команды

### Просмотр всех логов приложения:
```bash
adb logcat | findstr "com.example.oknavdom"
```

### Очистка логов:
```bash
adb logcat -c
```

### Сохранение логов в файл:
```bash
adb logcat > logs.txt
```
