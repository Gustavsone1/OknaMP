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
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.InputStream
import android.widget.Toast
import androidx.core.content.FileProvider
// ВРЕМЕННО ОТКЛЮЧЕНО: Сканирование ШК/QR кодов
// import com.example.oknavdom.ui.qr.QRScanActivity
// ВРЕМЕННО ОТКЛЮЧЕНО: Сканирование ШК/QR кодов
// import com.example.oknavdom.ui.screen.scan.OrderScanDialog
// import com.example.oknavdom.domain.model.ScanItem
import com.example.oknavdom.domain.model.OrderItem
import com.example.oknavdom.ui.screen.crew.CrewSelectionDialog
import com.example.oknavdom.domain.model.CrewMember
import com.example.oknavdom.ui.screen.order.OrderItemsDialog
import com.example.oknavdom.ui.screen.order.SpecificationDialog
import com.example.oknavdom.ui.screen.order.AddServiceDialog
import com.example.oknavdom.ui.component.NavigationUtils
import com.example.oknavdom.ui.screen.routes.OrderStatistics
import com.example.oknavdom.ui.screen.routes.StopWithInfo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.oknavdom.R
import com.example.oknavdom.domain.model.Route
import com.example.oknavdom.domain.model.Stop
import com.example.oknavdom.domain.model.Order
import com.example.oknavdom.domain.model.OrderStatus
import com.example.oknavdom.domain.repository.AuthRepository
import com.example.oknavdom.ui.theme.DeliveredCardBackground
import com.example.oknavdom.ui.theme.StatusPending
import com.example.oknavdom.ui.theme.StatusInProgress
import com.example.oknavdom.ui.theme.StatusDelivered
import com.example.oknavdom.ui.theme.StatusCancelled
import androidx.compose.runtime.LaunchedEffect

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
    
    // Состояние для диалога сканирования - ВРЕМЕННО ОТКЛЮЧЕНО
    /*
    var showScanDialog by remember { mutableStateOf(false) }
    var selectedOrderId by remember { mutableStateOf("") }
    var scanItems by remember { mutableStateOf<List<ScanItem>>(emptyList()) }
    */
    
    // Состояние для диалога экипажа
    var showCrewDialog by remember { mutableStateOf(false) }
    var selectedDriver1 by remember { mutableStateOf<CrewMember?>(null) }
    var selectedDriver2 by remember { mutableStateOf<CrewMember?>(null) }
    
    // Состояние для диалога времени маршрута
    var showRouteTimeDialog by remember { mutableStateOf(false) }
    var isRouteStartTime by remember { mutableStateOf(true) } // true = начало, false = конец
    var selectedHour by remember { mutableStateOf(8) }
    var selectedMinute by remember { mutableStateOf(0) }
    
    // Состояние для отслеживания отправленного времени маршрута
    val isRouteStartSent = remember(selectedDate) { viewModel.authRepository.isRouteStartTimeSent(selectedDate) }
    val isRouteEndSent = remember(selectedDate) { viewModel.authRepository.isRouteEndTimeSent(selectedDate) }
    val savedStartTime = remember(selectedDate) { viewModel.authRepository.getRouteStartTime(selectedDate) }
    val savedEndTime = remember(selectedDate) { viewModel.authRepository.getRouteEndTime(selectedDate) }
    
    // Динамическое состояние для обновления UI после отправки времени
    var routeStartSentState by remember(selectedDate) { mutableStateOf(isRouteStartSent) }
    var routeEndSentState by remember(selectedDate) { mutableStateOf(isRouteEndSent) }
    var startTimeState by remember(selectedDate) { mutableStateOf(savedStartTime) }
    var endTimeState by remember(selectedDate) { mutableStateOf(savedEndTime) }
    
    // Состояние для диалога спецификации
    var showSpecificationDialog by remember { mutableStateOf(false) }
    
    // Состояние для диалога добавления услуги
    var showAddServiceDialog by remember { mutableStateOf(false) }
    var selectedOrderForService by remember { mutableStateOf("") }
    
    // Состояние для фотографирования акта
    var showPhotoDialog by remember { mutableStateOf(false) }
    var selectedOrderForPhoto by remember { mutableStateOf("") }
    var capturedImageUri by remember { mutableStateOf<Uri?>(null) }
    var temporaryPhotoUri by remember { mutableStateOf<Uri?>(null) }
    
    // Состояние для отслеживания отсканированных заказов - ВРЕМЕННО ОТКЛЮЧЕНО
    // var scannedOrders by remember { mutableStateOf<Set<String>>(emptySet()) }
    
    // Получаем список грузчиков из репозитория
    val authRepository = viewModel.authRepository
    var availableDrivers by remember { mutableStateOf<List<CrewMember>>(authRepository.getSavedCrewMembers()) }
    var isLoadingCrew by remember { mutableStateOf(false) }
    
    // При открытии диалога экипажа: если кэша нет — принудительно грузим из 1С
    LaunchedEffect(showCrewDialog) {
        if (showCrewDialog && availableDrivers.isEmpty() && !isLoadingCrew) {
            isLoadingCrew = true
            coroutineScope.launch {
                try {
                    val result = authRepository.getUserList()
                    result.fold(
                        onSuccess = { crewMembers ->
                            availableDrivers = crewMembers
                            if (availableDrivers.isEmpty()) {
                                android.util.Log.w("RoutesScreen", "Список грузчиков пуст после загрузки")
                                Toast.makeText(context, "Список грузчиков пуст", Toast.LENGTH_SHORT).show()
                            }
                            isLoadingCrew = false
                        },
                        onFailure = { error ->
                            // Если ошибка, попробуем отдать кэш
                            availableDrivers = authRepository.getSavedCrewMembers()
                            if (availableDrivers.isEmpty()) {
                                Toast.makeText(context, "Не удалось загрузить список грузчиков", Toast.LENGTH_LONG).show()
                            }
                            isLoadingCrew = false
                            android.util.Log.e("RoutesScreen", "Ошибка загрузки грузчиков", error)
                        }
                    )
                } catch (e: Exception) {
                    availableDrivers = authRepository.getSavedCrewMembers()
                    if (availableDrivers.isEmpty()) {
                        Toast.makeText(context, "Ошибка загрузки грузчиков: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                    isLoadingCrew = false
                    android.util.Log.e("RoutesScreen", "Исключение при загрузке грузчиков", e)
                }
            }
        }
    }

    // При открытии диалога — подставляем ранее сохранённый выбор для выбранной даты
    LaunchedEffect(showCrewDialog, availableDrivers, selectedDate) {
        if (showCrewDialog && availableDrivers.isNotEmpty()) {
            val savedIds = authRepository.getCrewSelectionLocal(selectedDate)
            if (savedIds.isNotEmpty()) {
                val first = savedIds.getOrNull(0)
                val second = savedIds.getOrNull(1)
                selectedDriver1 = availableDrivers.firstOrNull { it.id == first }
                selectedDriver2 = availableDrivers.firstOrNull { it.id == second }
            }
        }
    }
    
    // Launcher для камеры для фотографирования акта
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        android.util.Log.d("RoutesScreen", "Camera result: resultCode=${result.resultCode}")
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            // Фото сохранено в temporaryPhotoUri (полноразмерное)
            if (temporaryPhotoUri != null) {
                android.util.Log.d("RoutesScreen", "Полноразмерное фото получено: $temporaryPhotoUri")
                
                // Проверяем что файл доступен и не пустой
                try {
                    val inputStream = context.contentResolver.openInputStream(temporaryPhotoUri!!)
                    if (inputStream != null) {
                        val fileSize = inputStream.available()
                        inputStream.close()
                        android.util.Log.d("RoutesScreen", "Размер файла: $fileSize байт")
                        
                        if (fileSize > 0) {
                            capturedImageUri = temporaryPhotoUri
                            showPhotoDialog = true
                        } else {
                            android.util.Log.e("RoutesScreen", "Файл пустой")
                            Toast.makeText(context, "Ошибка: файл фото пустой", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        android.util.Log.e("RoutesScreen", "Не удалось открыть файл")
                        Toast.makeText(context, "Ошибка: не удалось открыть фото", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    android.util.Log.e("RoutesScreen", "Ошибка проверки файла", e)
                    Toast.makeText(context, "Ошибка проверки фото: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            } else {
                android.util.Log.e("RoutesScreen", "temporaryPhotoUri is null")
                Toast.makeText(context, "Ошибка: URI фото не создан", Toast.LENGTH_SHORT).show()
            }
        } else {
            android.util.Log.e("RoutesScreen", "Фото не было сделано или отменено пользователем")
            temporaryPhotoUri = null
        }
    }
    
    // Функция для запуска камеры с созданием файла
    val launchCamera: () -> Unit = {
        try {
            android.util.Log.d("RoutesScreen", "Запуск камеры для заказа: $selectedOrderForPhoto")
            
            // Создаем директорию для фото актов
            val photoDir = java.io.File(context.cacheDir, "act_photos")
            if (!photoDir.exists()) {
                photoDir.mkdirs()
                android.util.Log.d("RoutesScreen", "Создана директория: ${photoDir.absolutePath}")
            }
            
            // Создаем файл для фото
            val photoFile = java.io.File(
                photoDir,
                "act_photo_${selectedOrderForPhoto}_${System.currentTimeMillis()}.jpg"
            )
            
            android.util.Log.d("RoutesScreen", "Файл для фото: ${photoFile.absolutePath}")
            
            // Получаем URI через FileProvider
            val photoUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            
            temporaryPhotoUri = photoUri
            android.util.Log.d("RoutesScreen", "URI для фото: $photoUri")
            
            // Создаем Intent для камеры с указанием где сохранить полноразмерное фото
            val cameraIntent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(android.provider.MediaStore.EXTRA_OUTPUT, photoUri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            
            // Запускаем камеру
            cameraLauncher.launch(cameraIntent)
            android.util.Log.d("RoutesScreen", "Камера запущена успешно")
        } catch (e: Exception) {
            android.util.Log.e("RoutesScreen", "Ошибка запуска камеры", e)
            Toast.makeText(context, "Ошибка запуска камеры: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
    
    // Launcher для запроса разрешения камеры
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // Разрешение получено, запускаем камеру
            android.util.Log.d("RoutesScreen", "Разрешение получено, запуск камеры для заказа: $selectedOrderForPhoto")
            launchCamera()
        } else {
            android.util.Log.e("RoutesScreen", "Разрешение камеры не предоставлено")
            Toast.makeText(context, "Необходимо разрешение камеры для фотографирования", Toast.LENGTH_LONG).show()
        }
    }
    
    // Launcher для QR сканирования - ВРЕМЕННО ОТКЛЮЧЕН
    /*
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
    */
    
    // Функция для конвертации фото в base64
    fun convertImageToBase64(uri: Uri): String? {
        return try {
            android.util.Log.d("RoutesScreen", "Начало конвертации фото в base64: $uri")
            
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            if (inputStream == null) {
                android.util.Log.e("RoutesScreen", "Не удалось открыть поток для чтения файла")
                return null
            }
            
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            
            if (bitmap == null) {
                android.util.Log.e("RoutesScreen", "Не удалось декодировать bitmap из файла")
                return null
            }
            
            android.util.Log.d("RoutesScreen", "Bitmap декодирован: ${bitmap.width}x${bitmap.height}")
            
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream) // Сжимаем до 80% качества
            val byteArray = outputStream.toByteArray()
            outputStream.close()
            
            android.util.Log.d("RoutesScreen", "Размер JPEG после сжатия: ${byteArray.size} байт")
            
            val base64String = android.util.Base64.encodeToString(byteArray, android.util.Base64.NO_WRAP)
            android.util.Log.d("RoutesScreen", "Размер base64 строки: ${base64String.length} символов")
            
            base64String
        } catch (e: Exception) {
            android.util.Log.e("RoutesScreen", "Ошибка конвертации изображения в base64", e)
            null
        }
    }
    
    // Функция для проверки разрешений и запуска камеры
    fun checkCameraPermissionAndTakePhoto(orderId: String) {
        selectedOrderForPhoto = orderId
        
        when {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                // Разрешение уже есть, запускаем камеру
                launchCamera()
            }
            else -> {
                // Запрашиваем разрешение
                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
            }
        }
    }
    
    // Функция для фотографирования акта
    val takePhotoForOrder: (String) -> Unit = { orderId ->
        checkCameraPermissionAndTakePhoto(orderId)
    }
    
    // Функция для показа диалога сканирования - ВРЕМЕННО ОТКЛЮЧЕНА
    /*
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
    */
    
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
                    },
                    onSetRouteTime = { isStart ->
                        coroutineScope.launch {
                            drawerState.close()
                        }
                        isRouteStartTime = isStart
                        // Устанавливаем текущее время как начальное значение
                        val calendar = java.util.Calendar.getInstance()
                        selectedHour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
                        selectedMinute = calendar.get(java.util.Calendar.MINUTE)
                        showRouteTimeDialog = true
                    },
                    isRouteStartSent = routeStartSentState,
                    isRouteEndSent = routeEndSentState,
                    savedStartTime = startTimeState,
                    savedEndTime = endTimeState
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
                            android.util.Log.d("RoutesScreen", "Rendering OrderStatisticsCard")
                            OrderStatisticsCard(
                                statistics = uiState.orderStatistics,
                                isOnline = uiState.isOnline,
                                pendingSyncCount = uiState.pendingSyncCount
                            )
                        }
                        
                        // Отображаем остановки с заказами
                        items(
                            items = uiState.sortedStops,
                            key = { stopWithInfo ->
                                val key = "stop_${stopWithInfo.stop.id}_${stopWithInfo.stopPosition}_${stopWithInfo.stop.address.hashCode()}"
                                android.util.Log.d("RoutesScreen", "Generated key for stop: $key")
                                key
                            }
                        ) { stopWithInfo ->
                            android.util.Log.d("RoutesScreen", "Rendering stop: ${stopWithInfo.stop.id}")
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(animationSpec = tween(300)),
                                exit = fadeOut(animationSpec = tween(300))
                            ) {
                                StopCard(
                                    stopWithInfo = stopWithInfo,
                                    onMarkStopAsDelivered = { 
                                        android.util.Log.d("RoutesScreen", "Marking stop as delivered: $it")
                                        viewModel.markStopAsDelivered(it) 
                                    },
                                    onCancelStopStatus = { 
                                        android.util.Log.d("RoutesScreen", "Canceling stop status: $it")
                                        viewModel.cancelStopStatus(it) 
                                    },
                                    onMarkAsDelivered = { 
                                        android.util.Log.d("RoutesScreen", "Marking order as delivered: $it")
                                        viewModel.markOrderAsDelivered(it) 
                                    },
                                    onCancelStatus = { 
                                        android.util.Log.d("RoutesScreen", "Canceling order status: $it")
                                        viewModel.cancelOrderStatus(it) 
                                    },
                                    onShowDetails = { 
                                        android.util.Log.d("RoutesScreen", "Showing order details: $it")
                                        viewModel.showOrderDetailsDialog(it) 
                                    },
                                    onScanQr = { orderId -> 
                                        android.util.Log.d("RoutesScreen", "Taking photo for order: $orderId")
                                        // НОВЫЙ ФУНКЦИОНАЛ: Фотографирование акта
                                        takePhotoForOrder(orderId)
                                    },
                                    onShowOrderItems = { 
                                        android.util.Log.d("RoutesScreen", "Showing order items: $it")
                                        viewModel.showOrderItemsDialog(it) 
                                    },
                                    onNavigateToAddress = { address ->
                                        android.util.Log.d("RoutesScreen", "Navigating to address: $address")
                                        NavigationUtils.openYandexMaps(context, address)
                                    },
                                    animatingStopId = uiState.animatingStopId
                                )
                            }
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
        var showDeleteConfirmDialog by remember { mutableStateOf(false) }
        var serviceToDelete by remember { mutableStateOf<Pair<String, String>?>(null) } // orderId, serviceName
        var deleteErrorMessage by remember { mutableStateOf<String?>(null) }
        
        OrderItemsDialog(
            order = uiState.selectedOrderForItems,
            onDismiss = { viewModel.hideOrderItemsDialog() },
            onShowSpecification = { _ ->
                showSpecificationDialog = true
            },
            onShowAddService = { orderId ->
                selectedOrderForService = orderId
                showAddServiceDialog = true
            },
            onDeleteService = { orderId, serviceName ->
                serviceToDelete = orderId to serviceName
                showDeleteConfirmDialog = true
            }
        )
        
        // Диалог подтверждения удаления услуги
        if (showDeleteConfirmDialog && serviceToDelete != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirmDialog = false },
                title = { Text("Удалить услугу?") },
                text = { Text("Вы уверены, что хотите удалить услугу \"${serviceToDelete?.second}\"?") },
                confirmButton = {
                    Button(
                        onClick = {
                            val (orderId, serviceName) = serviceToDelete!!
                            showDeleteConfirmDialog = false
                            
                            viewModel.deleteService(orderId, serviceName) { result ->
                                result.onFailure { exception ->
                                    deleteErrorMessage = exception.message ?: "Ошибка удаления услуги"
                                }
                            }
                        }
                    ) {
                        Text("Удалить")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirmDialog = false }) {
                        Text("Отмена")
                    }
                }
            )
        }
        
        // Диалог ошибки удаления
        deleteErrorMessage?.let { message ->
            AlertDialog(
                onDismissRequest = { deleteErrorMessage = null },
                title = { Text("Ошибка") },
                text = { Text(message) },
                confirmButton = {
                    Button(onClick = { deleteErrorMessage = null }) {
                        Text("OK")
                    }
                }
            )
        }
    }
    
    // Диалог для сканирования товаров - ВРЕМЕННО ОТКЛЮЧЕН
    /*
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
    */
    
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
                
                // Сохраняем выбранный экипаж в 1С
                val selectedCrewIds = listOfNotNull(driver1?.id, driver2?.id)
                // Сохраняем локально per date сразу, чтобы при повторном входе показать выбранных
                authRepository.saveCrewSelectionLocal(selectedDate, selectedCrewIds)
                if (selectedCrewIds.isNotEmpty()) {
                    coroutineScope.launch {
                        try {
                            val result = authRepository.saveSelectedCrew(selectedCrewIds)
                            result.fold(
                                onSuccess = {
                                    Toast.makeText(
                                        context,
                                        "Экипаж успешно сохранен",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    android.util.Log.d("RoutesScreen", "Crew saved successfully: Driver1=${driver1?.name}, Driver2=${driver2?.name}")
                                },
                                onFailure = { error ->
                                    Toast.makeText(
                                        context,
                                        "Ошибка сохранения экипажа: ${error.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    android.util.Log.e("RoutesScreen", "Ошибка сохранения экипажа", error)
                                }
                            )
                        } catch (e: Exception) {
                            Toast.makeText(
                                context,
                                "Ошибка сохранения экипажа: ${e.message}",
                                Toast.LENGTH_LONG
                            ).show()
                            android.util.Log.e("RoutesScreen", "Исключение при сохранении экипажа", e)
                        }
                    }
                } else {
                    android.util.Log.d("RoutesScreen", "Selected crew: Driver1=${driver1?.name}, Driver2=${driver2?.name}")
                }
            },
            onDriver1Selected = { selectedDriver1 = it },
            onDriver2Selected = { selectedDriver2 = it }
        )
    }
    
    // Диалог для выбора времени маршрута
    if (showRouteTimeDialog) {
        RouteTimePickerDialog(
            isStartTime = isRouteStartTime,
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            onDismiss = { showRouteTimeDialog = false },
            onTimeSelected = { hour, minute ->
                showRouteTimeDialog = false
                val timeString = String.format("%02d:%02d", hour, minute)
                
                coroutineScope.launch {
                    try {
                        val result = if (isRouteStartTime) {
                            authRepository.setRouteStartTime(timeString, selectedDate)
                        } else {
                            authRepository.setRouteEndTime(timeString, selectedDate)
                        }
                        
                        result.fold(
                            onSuccess = {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.time_sent_success),
                                    Toast.LENGTH_SHORT
                                ).show()
                                
                                // Обновляем состояние UI
                                if (isRouteStartTime) {
                                    routeStartSentState = true
                                    startTimeState = timeString
                                } else {
                                    routeEndSentState = true
                                    endTimeState = timeString
                                }
                                
                                android.util.Log.d("RoutesScreen", "Route time sent successfully: $timeString (isStart: $isRouteStartTime)")
                            },
                            onFailure = { error ->
                                Toast.makeText(
                                    context,
                                    "${context.getString(R.string.time_sent_error)}: ${error.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                                android.util.Log.e("RoutesScreen", "Ошибка отправки времени маршрута", error)
                            }
                        )
                    } catch (e: Exception) {
                        Toast.makeText(
                            context,
                            "${context.getString(R.string.time_sent_error)}: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                        android.util.Log.e("RoutesScreen", "Исключение при отправке времени маршрута", e)
                    }
                }
            }
        )
    }
    
    // Диалог для отображения спецификации
    if (showSpecificationDialog) {
        val orderName = uiState.selectedOrderForItems?.id ?: ""
        SpecificationDialog(
            orderName = orderName,
            onDismiss = { showSpecificationDialog = false }
        )
    }
    
    // Диалог для добавления услуги
    if (showAddServiceDialog) {
        AddServiceDialog(
            orderId = selectedOrderForService,
            onDismiss = { 
                showAddServiceDialog = false
                selectedOrderForService = ""
            }
        )
    }
    
    // Диалог подтверждения отправки фото акта
    if (showPhotoDialog && capturedImageUri != null) {
        AlertDialog(
            onDismissRequest = { 
                showPhotoDialog = false
                capturedImageUri = null
                temporaryPhotoUri = null
            },
            title = { Text("Отправить фото акта?") },
            text = { Text("Фотография акта будет отправлена в 1С для заказа $selectedOrderForPhoto") },
            confirmButton = {
                TextButton(
                    onClick = {
                        // Конвертируем фото в base64 и отправляем
                        try {
                            val base64Image = convertImageToBase64(capturedImageUri!!)
                            if (base64Image != null) {
                                coroutineScope.launch {
                                    try {
                                        viewModel.sendActPhoto(selectedOrderForPhoto, base64Image)
                                        Toast.makeText(
                                            context,
                                            "Фото акта успешно отправлено",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        showPhotoDialog = false
                                        capturedImageUri = null
                                        temporaryPhotoUri = null
                                    } catch (e: Exception) {
                                        android.util.Log.e("RoutesScreen", "Ошибка отправки фото", e)
                                        Toast.makeText(
                                            context,
                                            "Ошибка отправки фото: ${e.message}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        showPhotoDialog = false
                                        capturedImageUri = null
                                        temporaryPhotoUri = null
                                    }
                                }
                            } else {
                                android.util.Log.e("RoutesScreen", "Ошибка конвертации фото в base64")
                                Toast.makeText(
                                    context,
                                    "Ошибка конвертации фото",
                                    Toast.LENGTH_SHORT
                                ).show()
                                showPhotoDialog = false
                                capturedImageUri = null
                                temporaryPhotoUri = null
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("RoutesScreen", "Ошибка обработки фото", e)
                            Toast.makeText(
                                context,
                                "Ошибка обработки фото: ${e.message}",
                                Toast.LENGTH_LONG
                            ).show()
                            showPhotoDialog = false
                            capturedImageUri = null
                            temporaryPhotoUri = null
                        }
                    }
                ) {
                    Text("Отправить")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { 
                        showPhotoDialog = false
                        capturedImageUri = null
                        temporaryPhotoUri = null
                    }
                ) {
                    Text("Отмена")
                }
            }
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
    isAnimating: Boolean = false
) {
    android.util.Log.d("RoutesScreen", "OrderCard: Starting render for order ${orderWithInfo.order.id}")
    val order = orderWithInfo.order
    val address = orderWithInfo.address
    val deliveryTime = orderWithInfo.deliveryTime
    
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = Color.White, // Простой белый фон без анимации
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
                // Заголовок карточки - только номер заказа (кликабельный) с иконкой услуг
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(bottom = 16.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { 
                            onShowOrderItems(order.id) 
                        }
                ) {
                    Text(
                        text = stringResource(R.string.order_id, order.id),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    // Иконка услуг, если есть оплаченные услуги или услуги от водителя
                    if (!order.service.isNullOrEmpty() || !order.serviceother.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "🛠️",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                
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
                
                // Кнопка фотографирования акта (внизу)
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = { onScanQr(order.id) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        // Показываем иконку фотоаппарата для фотографирования акта
                        Text(
                            text = "📷",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (order.photoSent) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    
                    // Показываем зеленую галочку если фото отправлено
                    if (order.photoSent) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.TopEnd)
                                .background(
                                    color = Color(0xFF4CAF50),
                                    shape = CircleShape
                                )
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✓",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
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
    onSetCrew: () -> Unit,
    onSetRouteTime: (isStart: Boolean) -> Unit,
    isRouteStartSent: Boolean,
    isRouteEndSent: Boolean,
    savedStartTime: String?,
    savedEndTime: String?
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
        
        // Кнопка "Начало маршрута" или "Конец маршрута" в зависимости от состояния
        if (!isRouteStartSent) {
            // Если начало не отправлено - показываем кнопку "Начало маршрута"
            Button(
                onClick = { onSetRouteTime(true) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text(stringResource(R.string.route_start_time))
            }
        } else if (!isRouteEndSent) {
            // Если начало отправлено, но конец нет - показываем информацию о начале и кнопку "Конец маршрута"
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Показываем время начала
                savedStartTime?.let { startTime ->
                    Text(
                        text = stringResource(R.string.route_started_at, startTime),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                
                // Кнопка "Конец маршрута"
                Button(
                    onClick = { onSetRouteTime(false) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Text(stringResource(R.string.route_end_time))
                }
            }
        } else {
            // Если оба времени отправлены - показываем информацию
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                savedStartTime?.let { startTime ->
                    Text(
                        text = stringResource(R.string.route_started_at, startTime),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                savedEndTime?.let { endTime ->
                    Text(
                        text = stringResource(R.string.route_ended_at, endTime),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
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
fun OrderStatisticsCard(
    statistics: OrderStatistics,
    isOnline: Boolean = true,
    pendingSyncCount: Int = 0
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (!isOnline) MaterialTheme.colorScheme.errorContainer 
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column {
            // Индикатор офлайн режима
            if (!isOnline || pendingSyncCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isOnline) {
                            Text(
                                text = "Офлайн режим",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else if (pendingSyncCount > 0) {
                            Text(
                                text = "Синхронизация: $pendingSyncCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            
            // Основная статистика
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
private fun RouteTimePickerDialog(
    isStartTime: Boolean,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onTimeSelected: (hour: Int, minute: Int) -> Unit
) {
    var selectedHour by remember { mutableStateOf(initialHour) }
    var selectedMinute by remember { mutableStateOf(initialMinute) }
    
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Заголовок
                Text(
                    text = if (isStartTime) 
                        stringResource(R.string.route_start_time) 
                    else 
                        stringResource(R.string.route_end_time),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                
                Text(
                    text = stringResource(R.string.select_time),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                // Выбор времени
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Выбор часов
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            onClick = { 
                                selectedHour = if (selectedHour < 23) selectedHour + 1 else 0
                            }
                        ) {
                            Text(
                                text = "▲",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        Text(
                            text = String.format("%02d", selectedHour),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        
                        IconButton(
                            onClick = { 
                                selectedHour = if (selectedHour > 0) selectedHour - 1 else 23
                            }
                        ) {
                            Text(
                                text = "▼",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    
                    // Разделитель
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    
                    // Выбор минут
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            onClick = { 
                                selectedMinute = if (selectedMinute < 55) selectedMinute + 5 else 0
                            }
                        ) {
                            Text(
                                text = "▲",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        Text(
                            text = String.format("%02d", selectedMinute),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        
                        IconButton(
                            onClick = { 
                                selectedMinute = if (selectedMinute > 0) selectedMinute - 5 else 55
                            }
                        ) {
                            Text(
                                text = "▼",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Кнопки
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                    
                    Button(
                        onClick = { onTimeSelected(selectedHour, selectedMinute) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isStartTime) 
                                MaterialTheme.colorScheme.primary 
                            else 
                                MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Text(stringResource(R.string.send_time))
                    }
                }
            }
        }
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
    onNavigateToAddress: (String) -> Unit,
    animatingStopId: String?
) {
    android.util.Log.d("RoutesScreen", "StopCard: Starting render for stop ${stopWithInfo.stop.id}")
    val stop = stopWithInfo.stop
    val isAnimating = animatingStopId == stop.id
    
    // Анимация масштаба - остановка становится меньше
    val scale by animateFloatAsState(
        targetValue = if (isAnimating) 0.8f else 1f,
        animationSpec = tween(400),
        label = "scale"
    )
    
    // Анимация прозрачности - остановка становится полупрозрачной
    val cardAlpha by animateFloatAsState(
        targetValue = if (isAnimating) 0.6f else 1f,
        animationSpec = tween(400),
        label = "alpha"
    )
    
    // Анимированный цвет карточки в зависимости от статуса
    val cardColor by animateFloatAsState(
        targetValue = if (stopWithInfo.status == OrderStatus.DELIVERED) 1f else 0f,
        animationSpec = tween(500),
        label = "cardColor"
    )
    
    val animatedCardColor = if (cardColor > 0.5f) {
        DeliveredCardBackground // Зеленый фон для доставленных остановок
    } else {
        MaterialTheme.colorScheme.surfaceVariant // Тот же цвет, что и у статистики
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = animatedCardColor
            )
        ) {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Основной контент карточки
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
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
            
            // Адрес с кнопкой навигации
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Блок с адресом - ограничен до середины карточки
                Text(
                    text = stop.address,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth(0.5f) // Ограничиваем до половины ширины
                        .padding(bottom = 8.dp, end = 8.dp)
                )
                
                // Кнопка навигации справа от ограниченного блока
                IconButton(
                    onClick = { onNavigateToAddress(stop.address) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Text(
                        text = "🧭",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            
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
            
            // Информация о заказчике
            stop.customerName?.let { customerName ->
                Text(
                    text = "Заказчик: $customerName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            
            // Контактное лицо
            stop.contactPerson?.name?.let { contactName ->
                Text(
                    text = "Контакт: $contactName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            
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
            
            
            // Список заказов
            stopWithInfo.orders.forEach { orderWithInfo ->
                android.util.Log.d("RoutesScreen", "Rendering order: ${orderWithInfo.order.id}")
                OrderCard(
                    orderWithInfo = orderWithInfo,
                    onMarkAsDelivered = onMarkAsDelivered,
                    onCancelStatus = onCancelStatus,
                    onShowDetails = onShowDetails,
                    onScanQr = onScanQr,
                    onShowOrderItems = onShowOrderItems,
                    isAnimating = false // Убираем анимацию из заказов
                )
                
                if (orderWithInfo != stopWithInfo.orders.last()) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            }
            
            // Динамическая кнопка (Доставлено/Отменить) в правом верхнем углу
            val isDelivered = stopWithInfo.status == OrderStatus.DELIVERED
            val buttonText = if (isDelivered) "Отменить" else "Доставлено"
            val buttonColor = if (isDelivered) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            
            OutlinedButton(
                onClick = { 
                    if (isDelivered) {
                        onCancelStopStatus(stop.id)
                    } else {
                        onMarkStopAsDelivered(stop.id)
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .width(120.dp)
                    .height(40.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = buttonColor
                )
            ) {
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
        }
    }
}
