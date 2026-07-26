package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.printer.PrinterService
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    printerService: PrinterService,
    onBack: () -> Unit
) {
    val prefs = printerService.preferences
    val settings by prefs.settingsFlow.collectAsState(initial = com.example.data.PrinterSettings())

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var storeName by remember(settings.storeName) { mutableStateOf(settings.storeName) }
    var storeAddress by remember(settings.storeAddress) { mutableStateOf(settings.storeAddress) }
    var storePhone by remember(settings.storePhone) { mutableStateOf(settings.storePhone) }
    var defaultCashier by remember(settings.defaultCashier) { mutableStateOf(settings.defaultCashier) }
    var supportNote by remember(settings.supportNote) { mutableStateOf(settings.supportNote) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & Preferences", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Paper Size Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Paper Size", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Select receipt paper width format", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("58mm", "80mm").forEach { size ->
                                FilterChip(
                                    selected = settings.paperSize == size,
                                    onClick = {
                                        scope.launch {
                                            val defaultCols = if (size == "80mm") 48 else 32
                                            prefs.updateSettings(paperSize = size, charsPerLine = defaultCols)
                                        }
                                    },
                                    label = { Text(size, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Characters Per Line Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Characters Per Line", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Column width alignment for receipt layout", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(32, 42, 48).forEach { cols ->
                                FilterChip(
                                    selected = settings.charsPerLine == cols,
                                    onClick = {
                                        scope.launch { prefs.updateSettings(charsPerLine = cols) }
                                    },
                                    label = { Text("$cols Chars", fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Auto Cut & Cash Drawer Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Printer Hardware Controls", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Auto Cut Paper", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                Text("GS V 0 command at receipt end", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = settings.autoCut,
                                onCheckedChange = { checked ->
                                    scope.launch { prefs.updateSettings(autoCut = checked) }
                                },
                                modifier = Modifier.testTag("switch_auto_cut")
                            )
                        }

                        Divider(modifier = Modifier.padding(vertical = 8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Cash Drawer Pulse", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                Text("ESC p pin 2 pulse trigger", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = settings.cashDrawer,
                                onCheckedChange = { checked ->
                                    scope.launch { prefs.updateSettings(cashDrawer = checked) }
                                },
                                modifier = Modifier.testTag("switch_cash_drawer")
                            )
                        }
                    }
                }
            }

            // Font Style Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Default Font Style", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Normal", "Bold", "Large").forEach { font ->
                                FilterChip(
                                    selected = settings.defaultFont == font,
                                    onClick = {
                                        scope.launch { prefs.updateSettings(defaultFont = font) }
                                    },
                                    label = { Text(font, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Dark Mode Theme Info Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Mode Theme", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("High contrast POS #121212 & #FF7A00 accent", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("ALWAYS DARK", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
            }

            // Default Store Profile Form
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Store Profile", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

                        OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Store Name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = storeAddress, onValueChange = { storeAddress = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = storePhone, onValueChange = { storePhone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = defaultCashier, onValueChange = { defaultCashier = it }, label = { Text("Default Cashier") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = supportNote, onValueChange = { supportNote = it }, label = { Text("Support Note / Thank You") }, modifier = Modifier.fillMaxWidth())

                        Button(
                            onClick = {
                                scope.launch {
                                    prefs.updateSettings(
                                        storeName = storeName,
                                        storeAddress = storeAddress,
                                        storePhone = storePhone,
                                        defaultCashier = defaultCashier,
                                        supportNote = supportNote
                                    )
                                    snackbarHostState.showSnackbar("Store Profile Saved")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("SAVE STORE PROFILE", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
