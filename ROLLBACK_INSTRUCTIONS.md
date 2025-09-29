# Инструкции по откату изменений

## Текущее состояние
- **Текущая ветка**: `fix-json-structure`
- **Последний коммит**: `69e1f0e` - "Implement individual order status display with stop-level management"
- **APK версия**: v1.12-individual-order-status.apk

## Как откатиться к предыдущей версии

### Вариант 1: Переключение на основную ветку (рекомендуется)
```bash
git checkout master
```
Это вернет вас к состоянию до внесения изменений.

### Вариант 2: Откат последнего коммита
```bash
git reset --hard HEAD~1
```
Это отменит последний коммит, но оставит вас в ветке `fix-json-structure`.

### Вариант 3: Создание новой ветки из master
```bash
git checkout master
git checkout -b rollback-to-original
```

## Что было изменено

### Файлы, которые были изменены:
1. `app/src/main/java/com/example/oknavdom/ui/screen/routes/RoutesViewModel.kt`
   - Добавлена модель `StopWithInfo`
   - Изменен метод `getSortedOrders()` для работы с остановками
   - Обновлены методы работы с заказами

2. `app/src/main/java/com/example/oknavdom/ui/screen/routes/RoutesScreen.kt`
   - Добавлен компонент `StopCard`
   - Изменен UI для отображения иерархической структуры
   - Добавлены импорты для новых типов данных

3. `apk-releases/Okna-v-Dom-Courier-v1.12-individual-order-status.apk`
   - Новая версия APK с отображением индивидуальных статусов заказов и управлением на уровне остановки

## Восстановление после отката

После отката вам нужно будет:
1. Пересобрать приложение: `.\gradlew assembleDebug`
2. Установить новую версию APK на устройство

## Проверка текущего состояния

Чтобы проверить, в какой ветке вы находитесь:
```bash
git branch
```

Чтобы посмотреть историю коммитов:
```bash
git log --oneline
```

## Возврат к новой версии

Если вы захотите вернуться к новой версии с иерархической структурой:
```bash
git checkout fix-json-structure
```
