package com.example.oknavdom.ui.screen.routes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import kotlinx.coroutines.launch
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.oknavdom.ui.qr.QRScanActivity
import com.example.oknavdom.ui.screen.scan.OrderScanDialog
import com.example.oknavdom.domain.model.ScanItem
import com.example.oknavdom.domain.model.OrderItem
import com.example.oknavdom.ui.screen.crew.CrewSelectionDialog
import com.example.oknavdom.domain.model.CrewMember
import com.example.oknavdom.ui.screen.order.OrderItemsDialog
import com.example.oknavdom.ui.screen.order.SpecificationDialog
import com.example.oknavdom.ui.screen.routes.OrderStatistics
import com.example.oknavdom.ui.screen.routes.StopWithInfo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.oknavdom.R
import com.example.oknavdom.domain.model.Route
import com.example.oknavdom.domain.model.Stop
import com.example.oknavdom.domain.model.Order
import com.example.oknavdom.domain.model.OrderStatus
import com.example.oknavdom.ui.theme.DeliveredCardBackground
import com.example.oknavdom.ui.theme.StatusPending
import com.example.oknavdom.ui.theme.StatusInProgress
import com.example.oknavdom.ui.theme.StatusDelivered
import com.example.oknavdom.ui.theme.StatusCancelled

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("UNUSED_PARAMETER")
fun RoutesScreen(
    selectedDate: String,
    onRefresh: () -> Unit = {},
    onLogout: () -> Unit,
    onChangeDate: () -> Unit,
    viewModel: RoutesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    
    // Состояние для диалога сканирования
    var showScanDialog by remember { mutableStateOf(false) }
    var selectedOrderId by remember { mutableStateOf("") }
    var scanItems by remember { mutableStateOf<List<ScanItem>>(emptyList()) }
    
    // Состояние для диалога экипажа
    var showCrewDialog by remember { mutableStateOf(false) }
    var selectedDriver1 by remember { mutableStateOf<CrewMember?>(null) }
    var selectedDriver2 by remember { mutableStateOf<CrewMember?>(null) }
    
    // Состояние для диалога спецификации
    var showSpecificationDialog by remember { mutableStateOf(false) }
    
    // Состояние для отслеживания отсканированных заказов
    var scannedOrders by remember { mutableStateOf<Set<String>>(emptySet()) }
    
    // Mock данные для грузчиков
    val availableDrivers = remember {
        listOf(
            CrewMember("C001", "Иванов Иван", "+7-900-123-45-67"),
            CrewMember("C002", "Петров Петр", "+7-900-234-56-78"),
            CrewMember("C003", "Сидоров Сидор", "+7-900-345-67-89"),
            CrewMember("C004", "Козлов Козел", "+7-900-456-78-90"),
            CrewMember("C005", "Волков Волк", "+7-900-567-89-01")
        )
    }
    
    // Launcher для QR сканирования
    val qrScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val qrResult = result.data?.getStringExtra("qr_result")
            qrResult?.let { qrCode ->
                // Обработка результата сканирования
                scanItems = scanItems.map { item ->
                    if (item.barcode == qrCode && !item.isScanned) {
                        item.copy(isScanned = true)
                    } else {
                        item
                    }
                }
                
                // Проверяем, все ли товары отсканированы
                val allScanned = scanItems.all { it.isScanned }
                if (allScanned && selectedOrderId.isNotEmpty()) {
                    scannedOrders = scannedOrders + selectedOrderId
                }
            }
        }
    }
    
    // Функция для показа диалога сканирования
    val showScanDialogForOrder: (String, List<OrderItem>) -> Unit = { orderId, items ->
        selectedOrderId = orderId
        scanItems = items.map { item ->
            ScanItem(
                id = item.id,
                name = item.name,
                quantity = item.quantity,
                barcode = item.barcode ?: "Нет штрих-кода",
                isScanned = false
            )
        }
        showScanDialog = true
    }
    
    LaunchedEffect(selectedDate) {
        viewModel.loadRoutesForDate(selectedDate)
    }
    
    // Сохраняем позицию прокрутки во время анимации
    var savedScrollPosition by remember { mutableStateOf(0 to 0) }
    
    LaunchedEffect(uiState.preventScroll) {
        if (uiState.preventScroll) {
            // Сохраняем текущую позицию прокрутки
            savedScrollPosition = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        } else {
            // Восстанавливаем позицию после завершения анимации
            kotlinx.coroutines.delay(50)
            listState.scrollToItem(savedScrollPosition.first, savedScrollPosition.second)
        }
    }
    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerContent(
                    onLogout = {
                        coroutineScope.launch {
                            drawerState.close()
                        }
                        onLogout()
                    },
                    onChangeDate = {
                        coroutineScope.launch {
                            drawerState.close()
                        }
                        onChangeDate()
                    },
                    onSetCrew = {
                        coroutineScope.launch {
                            drawerState.close()
                        }
                        showCrewDialog = true
                    }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.orders_for_date, selectedDate)) },
                    actions = {
                        IconButton(onClick = { 
                            coroutineScope.launch {
                                drawerState.open()
                            }
                        }) {
                            Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.menu))
                        }
                    }
                )
            }
        ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                uiState.error != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.error_loading_orders),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { viewModel.loadRoutesForDate(selectedDate) }) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
                uiState.sortedOrders.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.no_orders_for_date),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.select_another_date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        userScrollEnabled = !uiState.preventScroll
                    ) {
                        // Статистика заказов
                        item {
                            OrderStatisticsCard(statistics = uiState.orderStatistics)
                        }
                        
                        // Отображаем остановки с заказами
                        items(
                            items = uiState.sortedStops,
                            key = { it.stop.id }
                        ) { stopWithInfo ->
                            StopCard(
                                stopWithInfo = stopWithInfo,
                                onMarkStopAsDelivered = { viewModel.markStopAsDelivered(it) },
                                onCancelStopStatus = { viewModel.cancelStopStatus(it) },
                                onMarkAsDelivered = { viewModel.markOrderAsDelivered(it) },
                                onCancelStatus = { viewModel.cancelOrderStatus(it) },
                                onShowDetails = { viewModel.showOrderDetailsDialog(it) },
                                onScanQr = { orderId -> 
                                    val order = uiState.sortedOrders.find { it.order.id == orderId }
                                    order?.let { orderWithInfo ->
                                        showScanDialogForOrder(orderId, orderWithInfo.order.items)
                                    }
                                },
                                onShowOrderItems = { viewModel.showOrderItemsDialog(it) },
                                animatingOrderId = uiState.animatingOrderId,
                                scannedOrders = scannedOrders
                            )
                        }
                    }
                }
            }
        }
        }
    }

    // Диалог для изменения статуса заказа
    if (uiState.showOrderDetailsDialog) {
        OrderDetailsDialog(
            onDismiss = { viewModel.hideOrderDetailsDialog() },
            onSave = { viewModel.saveOrderStatus() },
            onStatusSelected = { status -> viewModel.selectStatus(status) },
            selectedStatus = uiState.selectedStatus
        )
    }

    // Диалог для просмотра изделий заказа
    if (uiState.showOrderItemsDialog) {
        OrderItemsDialog(
            order = uiState.selectedOrderForItems,
            onDismiss = { viewModel.hideOrderItemsDialog() },
            onShowSpecification = { _ ->
                showSpecificationDialog = true
            }
        )
    }
    
    // Диалог для сканирования товаров
    if (showScanDialog) {
        OrderScanDialog(
            orderId = selectedOrderId,
            items = scanItems,
            onDismiss = { showScanDialog = false },
            onStartScanning = { _ ->
                val intent = Intent(context, QRScanActivity::class.java)
                qrScanLauncher.launch(intent)
            },
            onItemScanned = { _ ->
                val intent = Intent(context, QRScanActivity::class.java)
                qrScanLauncher.launch(intent)
            }
        )
    }
    
    // Диалог для выбора экипажа
    if (showCrewDialog) {
        CrewSelectionDialog(
            availableDrivers = availableDrivers,
            selectedDriver1 = selectedDriver1,
            selectedDriver2 = selectedDriver2,
            onDismiss = { showCrewDialog = false },
            onSave = { driver1, driver2 ->
                selectedDriver1 = driver1
                selectedDriver2 = driver2
                showCrewDialog = false
                // TODO: Сохранить выбранный экипаж
                println("Selected crew: Driver1=${driver1?.name}, Driver2=${driver2?.name}")
            },
            onDriver1Selected = { selectedDriver1 = it },
            onDriver2Selected = { selectedDriver2 = it }
        )
    }
    
    // Диалог для отображения спецификации
    if (showSpecificationDialog) {
        SpecificationDialog(
            onDismiss = { showSpecificationDialog = false }
        )
    }
}

@Composable
private fun OrderCard(
    orderWithInfo: OrderWithInfo,
    onMarkAsDelivered: (String) -> Unit,
    onCancelStatus: (String) -> Unit,
    onShowDetails: (String) -> Unit,
    onScanQr: (String) -> Unit,
    onShowOrderItems: (String) -> Unit,
    isAnimating: Boolean = false,
    isFullyScanned: Boolean = false
) {
    val order = orderWithInfo.order
    val address = orderWithInfo.address
    val deliveryTime = orderWithInfo.deliveryTime
    
    // Анимация масштаба - заказ становится меньше
    val scale by animateFloatAsState(
        targetValue = if (isAnimating) 0.8f else 1f,
        animationSpec = tween(400),
        label = "scale"
    )
    
    // Анимация прозрачности - заказ становится полупрозрачным
    val cardAlpha by animateFloatAsState(
        targetValue = if (isAnimating) 0.6f else 1f,
        animationSpec = tween(400),
        label = "alpha"
    )
    
    // Анимированный цвет карточки в зависимости от статуса
    val cardColor by animateFloatAsState(
        targetValue = if (orderWithInfo.status == OrderStatus.DELIVERED) 1f else 0f,
        animationSpec = tween(500),
        label = "cardColor"
    )
    
    val animatedCardColor = if (cardColor > 0.5f) {
        DeliveredCardBackground // Зеленый фон для доставленных заказов
    } else {
        Color.White // Белый фон для активных заказов
    }
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = cardAlpha
            }
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = animatedCardColor,
            shadowElevation = 4.dp
        ) {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Основной контент карточки с отступом справа для кнопок
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .padding(end = 140.dp) // Отступ справа для кнопок
            ) {
                // Заголовок карточки - только номер заказа (кликабельный)
                Text(
                    text = stringResource(R.string.order_id, order.id),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(bottom = 16.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { 
                            onShowOrderItems(order.id) 
                        }
                )
                
                // Информация о заказчике
                Text(
                    text = "Заказчик: ${order.customerName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                
                // Контактное лицо
                Text(
                    text = "Контакт: ${order.contactPerson.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                
                // Количество товаров
                Text(
                    text = "Товаров: ${order.items.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                
                // Статус заказа
                Text(
                    text = stringResource(R.string.order_status),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                
                // Анимированный текстовый индикатор статуса
                val statusText = when (orderWithInfo.status) {
                    OrderStatus.PENDING -> stringResource(R.string.status_pending)
                    OrderStatus.IN_PROGRESS -> stringResource(R.string.status_in_progress)
                    OrderStatus.DELIVERED -> stringResource(R.string.status_delivered)
                    OrderStatus.CANCELLED -> stringResource(R.string.status_cancelled)
                    OrderStatus.POSTPONED -> stringResource(R.string.status_cancelled_with_reason, stringResource(R.string.status_postponed))
                    OrderStatus.CUSTOMER_ABSENT -> stringResource(R.string.status_cancelled_with_reason, stringResource(R.string.status_customer_absent))
                    OrderStatus.WRONG_ADDRESS -> stringResource(R.string.status_cancelled_with_reason, stringResource(R.string.status_wrong_address))
                }
                
                val statusColor = when (orderWithInfo.status) {
                    OrderStatus.PENDING -> StatusPending
                    OrderStatus.IN_PROGRESS -> StatusInProgress
                    OrderStatus.DELIVERED -> StatusDelivered
                    OrderStatus.CANCELLED, OrderStatus.POSTPONED, 
                    OrderStatus.CUSTOMER_ABSENT, OrderStatus.WRONG_ADDRESS -> StatusCancelled
                }
                
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(animationSpec = tween(300)),
                    exit = fadeOut(animationSpec = tween(300))
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            
                   // Кнопки абсолютно справа, не влияют на основной контент
                   Column(
                       modifier = Modifier
                           .align(Alignment.TopEnd)
                           .padding(top = 16.dp, end = 16.dp),
                       horizontalAlignment = Alignment.End,
                       verticalArrangement = Arrangement.spacedBy(8.dp)
                   ) {
                       // Кнопки для управления заказом убраны - управление только через остановку
                
                // Кнопка "Подробнее" всегда видна
                OutlinedButton(
                    onClick = { onShowDetails(order.id) },
                    modifier = Modifier.width(120.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.details),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                
                // Кнопка сканирования QR-кода (внизу)
                IconButton(
                    onClick = { onScanQr(order.id) },
                    modifier = Modifier.size(48.dp)
                ) {
                    if (isFullyScanned) {
                        // Показываем галочку, если все товары отсканированы
                        Text(
                            text = "✅",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        // Показываем камеру, если сканирование не завершено
                        Text(
                            text = "📷",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun OrderDetailsDialog(
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onStatusSelected: (OrderStatus) -> Unit,
    selectedStatus: OrderStatus?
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
            
            // Диалог поверх затемненного фона
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                Text(
                    text = stringResource(R.string.order_details),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                // Выпадающий список для выбора статуса
                Text(
                    text = stringResource(R.string.set_status),
                    style = MaterialTheme.typography.titleMedium
                )

                // Выпадающий список статусов
                StatusDropdown(
                    selectedStatus = selectedStatus,
                    onStatusSelected = onStatusSelected
                )

                // Кнопки
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.close))
                    }
                    
                    Button(
                        onClick = onSave,
                        modifier = Modifier.weight(1f),
                        enabled = selectedStatus != null
                    ) {
                        Text("Сохранить")
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun StatusDropdown(
    selectedStatus: OrderStatus?,
    onStatusSelected: (OrderStatus) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    
    val statusOptions = listOf(
        OrderStatus.POSTPONED to stringResource(R.string.status_postponed),
        OrderStatus.CUSTOMER_ABSENT to stringResource(R.string.status_customer_absent),
        OrderStatus.WRONG_ADDRESS to stringResource(R.string.status_wrong_address)
    )
    
    val selectedText = selectedStatus?.let { status ->
        statusOptions.find { it.first == status }?.second ?: "Выберите статус"
    } ?: "Выберите статус"
    
    Box {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Причина отмены",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selectedStatus != null) 
                            MaterialTheme.colorScheme.onSurface 
                        else 
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Открыть список",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            statusOptions.forEach { (status, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onStatusSelected(status)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DrawerContent(
    onLogout: () -> Unit,
    onChangeDate: () -> Unit,
    onSetCrew: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.menu),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        // Кнопка "Сменить дату маршрута"
        Button(
            onClick = onChangeDate,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.change_date))
        }
        
        // Кнопка "Указать экипаж"
        Button(
            onClick = onSetCrew,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.set_crew))
        }
        
        // Кнопка "Выйти из аккаунта"
        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Text(stringResource(R.string.logout))
        }
    }
}

@Composable
fun OrderStatisticsCard(statistics: OrderStatistics) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Общее количество заказов
            StatisticItem(
                label = "Всего",
                value = statistics.totalOrders.toString(),
                color = MaterialTheme.colorScheme.primary
            )
            
            // Доставленные заказы
            StatisticItem(
                label = "Доставлено",
                value = statistics.deliveredOrders.toString(),
                color = MaterialTheme.colorScheme.primary
            )
            
            // Ожидающие заказы
            StatisticItem(
                label = "Ожидает",
                value = statistics.pendingOrders.toString(),
                color = MaterialTheme.colorScheme.secondary
            )
            
            // Другие статусы
            if (statistics.otherStatusOrders > 0) {
                StatisticItem(
                    label = "Другие",
                    value = statistics.otherStatusOrders.toString(),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
fun StatisticItem(
    label: String,
    value: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StopCard(
    stopWithInfo: StopWithInfo,
    onMarkStopAsDelivered: (String) -> Unit,
    onCancelStopStatus: (String) -> Unit,
    onMarkAsDelivered: (String) -> Unit,
    onCancelStatus: (String) -> Unit,
    onShowDetails: (String) -> Unit,
    onScanQr: (String) -> Unit,
    onShowOrderItems: (String) -> Unit,
    animatingOrderId: String?,
    scannedOrders: Set<String>
) {
    val stop = stopWithInfo.stop
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Заголовок остановки
            Text(
                text = "Остановка ${stopWithInfo.stopPosition + 1}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Адрес остановки
            Text(
                text = stringResource(R.string.delivery_address),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stop.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            // Временной интервал остановки
            Text(
                text = stringResource(R.string.delivery_time_interval),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stop.deliveryTime,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            
            // Количество заказов на остановке и статус
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Заказов: ${stop.orders.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                // Статус остановки
                val statusText = when (stopWithInfo.status) {
                    OrderStatus.PENDING -> stringResource(R.string.status_pending)
                    OrderStatus.IN_PROGRESS -> stringResource(R.string.status_in_progress)
                    OrderStatus.DELIVERED -> stringResource(R.string.status_delivered)
                    OrderStatus.CANCELLED -> stringResource(R.string.status_cancelled)
                    OrderStatus.POSTPONED -> stringResource(R.string.status_cancelled_with_reason, stringResource(R.string.status_postponed))
                    OrderStatus.CUSTOMER_ABSENT -> stringResource(R.string.status_cancelled_with_reason, stringResource(R.string.status_customer_absent))
                    OrderStatus.WRONG_ADDRESS -> stringResource(R.string.status_cancelled_with_reason, stringResource(R.string.status_wrong_address))
                }
                
                val statusColor = when (stopWithInfo.status) {
                    OrderStatus.PENDING -> StatusPending
                    OrderStatus.IN_PROGRESS -> StatusInProgress
                    OrderStatus.DELIVERED -> StatusDelivered
                    OrderStatus.CANCELLED, OrderStatus.POSTPONED, 
                    OrderStatus.CUSTOMER_ABSENT, OrderStatus.WRONG_ADDRESS -> StatusCancelled
                }
                
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            
            // Кнопки управления остановкой
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (stopWithInfo.status == OrderStatus.DELIVERED) {
                    // Если остановка доставлена, показываем кнопку "Отменить статус"
                    OutlinedButton(
                        onClick = { onCancelStopStatus(stop.id) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.cancel_status),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                } else if (stopWithInfo.status in listOf(OrderStatus.CANCELLED, OrderStatus.POSTPONED, 
                                                      OrderStatus.CUSTOMER_ABSENT, OrderStatus.WRONG_ADDRESS)) {
                    // Если остановка отменена, показываем кнопку "Отменить статус"
                    OutlinedButton(
                        onClick = { onCancelStopStatus(stop.id) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.cancel_status),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                } else {
                    // Если остановка активна, показываем кнопку "Доставлено" для всех заказов
                    OutlinedButton(
                        onClick = { onMarkStopAsDelivered(stop.id) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(
                            text = "Все доставлено",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }
            
            // Список заказов
            stopWithInfo.orders.forEach { orderWithInfo ->
                OrderCard(
                    orderWithInfo = orderWithInfo,
                    onMarkAsDelivered = onMarkAsDelivered,
                    onCancelStatus = onCancelStatus,
                    onShowDetails = onShowDetails,
                    onScanQr = onScanQr,
                    onShowOrderItems = onShowOrderItems,
                    isAnimating = animatingOrderId == orderWithInfo.order.id,
                    isFullyScanned = scannedOrders.contains(orderWithInfo.order.id)
                )
                
                if (orderWithInfo != stopWithInfo.orders.last()) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
