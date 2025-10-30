package com.example.oknavdom.ui.screen.crew

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.oknavdom.R
import com.example.oknavdom.domain.model.CrewMember

@Composable
fun CrewSelectionDialog(
    availableDrivers: List<CrewMember>,
    selectedDriver1: CrewMember?,
    selectedDriver2: CrewMember?,
    onDismiss: () -> Unit,
    onSave: (CrewMember?, CrewMember?) -> Unit,
    onDriver1Selected: (CrewMember?) -> Unit,
    onDriver2Selected: (CrewMember?) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(16.dp)),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Заголовок
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.crew_selection),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрыть"
                            )
                        }
                    }
                    
                    // Выбор грузчика 1
                    Text(
                        text = stringResource(R.string.driver_1),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    
                    DriverDropdown(
                        availableDrivers = availableDrivers,
                        selectedDriver = selectedDriver1,
                        onDriverSelected = onDriver1Selected,
                        placeholder = stringResource(R.string.select_driver)
                    )
                    
                    // Выбор грузчика 2
                    Text(
                        text = stringResource(R.string.driver_2),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    
                    DriverDropdown(
                        availableDrivers = availableDrivers,
                        selectedDriver = selectedDriver2,
                        onDriverSelected = onDriver2Selected,
                        placeholder = stringResource(R.string.select_driver)
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Кнопка сохранения
                    Button(
                        onClick = { onSave(selectedDriver1, selectedDriver2) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.save_crew))
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun DriverDropdown(
    availableDrivers: List<CrewMember>,
    selectedDriver: CrewMember?,
    onDriverSelected: (CrewMember?) -> Unit,
    placeholder: String
) {
    var searchText by remember { mutableStateOf("") }
    var isExpanded by remember { mutableStateOf(false) }
    
    // Нормализуем текст для поиска: приводим к нижнему регистру, убираем пробелы
    // и приводим визуально похожие латинские буквы к кириллице, чтобы
    // ввод "A" находил имена на "А", и т.п.
    fun normalize(value: String): String {
        if (value.isEmpty()) return value
        val map = mapOf(
            // Латиница -> Кириллица (визуально похожие)
            'A' to 'А', 'a' to 'а',
            'B' to 'В', 'b' to 'в',
            'C' to 'С', 'c' to 'с',
            'E' to 'Е', 'e' to 'е',
            'H' to 'Н', 'h' to 'н',
            'K' to 'К', 'k' to 'к',
            'M' to 'М', 'm' to 'м',
            'O' to 'О', 'o' to 'о',
            'P' to 'Р', 'p' to 'р',
            'T' to 'Т', 't' to 'т',
            'X' to 'Х', 'x' to 'х',
            'Y' to 'У', 'y' to 'у'
        )
        val replaced = buildString(value.length) {
            value.forEach { ch ->
                append(map[ch] ?: ch)
            }
        }
        return replaced.lowercase().replace(" ", "")
    }
    
    // Фильтруем список по введенному тексту (поиск по ФИО)
    val filteredDrivers = remember(searchText, availableDrivers) {
        if (searchText.isBlank()) {
            availableDrivers
        } else {
            val q = normalize(searchText)
            availableDrivers.filter { driver ->
                val n = normalize(driver.name)
                n.startsWith(q) || n.contains(q)
            }
        }
    }
    
    // Когда выбираем грузчика, устанавливаем текст поиска
    LaunchedEffect(selectedDriver) {
        searchText = selectedDriver?.name ?: ""
    }
    
    ExposedDropdownMenuBox(
        expanded = isExpanded,
        onExpandedChange = { isExpanded = it }
    ) {
        OutlinedTextField(
            value = searchText,
            onValueChange = { 
                searchText = it
                isExpanded = true
                // Если текст очищен, сбрасываем выбор
                if (it.isBlank()) {
                    onDriverSelected(null)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
            placeholder = { Text(placeholder) },
            trailingIcon = {
                IconButton(onClick = {
                    if (selectedDriver != null) {
                        searchText = ""
                        onDriverSelected(null)
                    } else {
                        isExpanded = !isExpanded
                    }
                }) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = if (selectedDriver != null) "Очистить" else "Открыть список"
                    )
                }
            },
            singleLine = true,
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
        )
        
        ExposedDropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false }
        ) {
            // Опция "Не выбрано"
            DropdownMenuItem(
                text = { Text("Не выбрано") },
                onClick = {
                    searchText = ""
                    onDriverSelected(null)
                    isExpanded = false
                }
            )
            
            Divider()
            
            // Ограничиваем количество элементов для быстроты
            val toShow = if (searchText.isBlank()) filteredDrivers.take(50) else filteredDrivers.take(50)

            // Список отфильтрованных грузчиков
            if (toShow.isEmpty() && searchText.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("Ничего не найдено") },
                    onClick = {},
                    enabled = false
                )
            } else {
                toShow.forEach { driver ->
                    DropdownMenuItem(
                        text = { 
                            Column {
                                Text(
                                    text = driver.name,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                if (driver.phone.isNotBlank()) {
                                    Text(
                                        text = driver.phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        onClick = {
                            searchText = driver.name
                            onDriverSelected(driver)
                            isExpanded = false
                        }
                    )
                }
            }
        }
    }
}
