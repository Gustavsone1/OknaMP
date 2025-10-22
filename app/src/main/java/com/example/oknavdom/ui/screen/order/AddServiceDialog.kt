package com.example.oknavdom.ui.screen.order

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.oknavdom.ui.screen.routes.RoutesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddServiceDialog(
    orderId: String,
    onDismiss: () -> Unit,
    viewModel: RoutesViewModel = hiltViewModel()
) {
    var selectedService by remember { mutableStateOf<String?>(null) }
    var floors by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    var performers by remember { mutableStateOf("Силами грузчиков") }
    var isLoading by remember { mutableStateOf(true) }
    var serviceList by remember { mutableStateOf<List<String>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isExpanded by remember { mutableStateOf(false) }
    var isPerformersExpanded by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    
    // Варианты выбора исполнителей
    val performersOptions = listOf(
        "Общими силами",
        "Силами водителя",
        "Силами грузчиков"
    )

    // Загружаем список услуг при открытии диалога
    LaunchedEffect(Unit) {
        viewModel.loadServiceList { result ->
            result.fold(
                onSuccess = { services ->
                    serviceList = services
                    isLoading = false
                },
                onFailure = { exception ->
                    errorMessage = exception.message ?: "Ошибка загрузки списка услуг"
                    isLoading = false
                }
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = MaterialTheme.shapes.large,
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Заголовок
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Указать услугу",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Text(
                            text = "✕",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isLoading) {
                    // Индикатор загрузки
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (errorMessage != null) {
                    // Сообщение об ошибке
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Закрыть")
                    }
                } else {
                    // Форма добавления услуги
                    
                    // 1. Номер заказа (только для чтения)
                    OutlinedTextField(
                        value = orderId,
                        onValueChange = {},
                        label = { Text("Номер заказа") },
                        enabled = false,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 2. Наименование услуги (выпадающий список)
                    ExposedDropdownMenuBox(
                        expanded = isExpanded,
                        onExpandedChange = { isExpanded = !isExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedService ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Наименование услуги") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        
                        ExposedDropdownMenu(
                            expanded = isExpanded,
                            onDismissRequest = { isExpanded = false }
                        ) {
                            serviceList.forEach { service ->
                                DropdownMenuItem(
                                    text = { Text(service) },
                                    onClick = {
                                        selectedService = service
                                        isExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 3. На какой этаж (или метров разноса)
                    OutlinedTextField(
                        value = floors,
                        onValueChange = { if (it.isEmpty() || it.all { char -> char.isDigit() }) floors = it },
                        label = { Text("На какой этаж (или метров разноса)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("Например: 5 (пятый этаж) или 20 (метров)") }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 4. Количество изделий из заказа
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { if (it.isEmpty() || it.all { char -> char.isDigit() }) quantity = it },
                        label = { Text("Количество изделий из заказа") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("Сколько изделий подняли/разнесли") }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 5. Комментарий
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Комментарий") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 6. Выпадающий список для выбора исполнителей
                    ExposedDropdownMenuBox(
                        expanded = isPerformersExpanded,
                        onExpandedChange = { isPerformersExpanded = !isPerformersExpanded }
                    ) {
                        OutlinedTextField(
                            value = performers,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Выполнение работ") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isPerformersExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        
                        ExposedDropdownMenu(
                            expanded = isPerformersExpanded,
                            onDismissRequest = { isPerformersExpanded = false }
                        ) {
                            performersOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        performers = option
                                        isPerformersExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 7. Кнопка "Записать"
                    Button(
                        onClick = {
                            if (selectedService != null && floors.isNotEmpty() && quantity.isNotEmpty()) {
                                isSaving = true
                                viewModel.addService(
                                    orderName = orderId,
                                    serviceName = selectedService!!,
                                    floors = floors.toIntOrNull() ?: 0,
                                    quantity = quantity.toIntOrNull() ?: 0,
                                    comment = comment,
                                    performers = performers
                                ) { result ->
                                    isSaving = false
                                    result.fold(
                                        onSuccess = {
                                            // Услуга успешно записана, закрываем диалог
                                            onDismiss()
                                        },
                                        onFailure = { exception ->
                                            // Показываем ошибку от сервера
                                            errorMessage = exception.message ?: "Ошибка сохранения услуги"
                                        }
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selectedService != null && floors.isNotEmpty() && quantity.isNotEmpty() && !isSaving
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Записать")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Кнопка "Отмена"
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Отмена")
                    }
                }
            }
        }
    }
}

