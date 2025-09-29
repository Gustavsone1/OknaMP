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
private fun DriverDropdown(
    availableDrivers: List<CrewMember>,
    selectedDriver: CrewMember?,
    onDriverSelected: (CrewMember?) -> Unit,
    placeholder: String
) {
    var expanded by remember { mutableStateOf(false) }
    
    val selectedText = selectedDriver?.name ?: placeholder
    
    Box {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (selectedDriver != null)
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
        
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            // Опция "Не выбрано"
            DropdownMenuItem(
                text = { Text("Не выбрано") },
                onClick = {
                    onDriverSelected(null)
                    expanded = false
                }
            )
            
            // Список грузчиков
            availableDrivers.forEach { driver ->
                DropdownMenuItem(
                    text = { 
                        Column {
                            Text(
                                text = driver.name,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = driver.phone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        onDriverSelected(driver)
                        expanded = false
                    }
                )
            }
        }
    }
}
