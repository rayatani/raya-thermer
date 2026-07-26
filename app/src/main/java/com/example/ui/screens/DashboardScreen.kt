package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.firebase.FirebaseAuthService
import com.example.printer.PrinterConnectionStatus
import com.example.printer.PrinterService
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnecting
import com.example.ui.theme.StatusDisconnected
import kotlinx.coroutines.launch

data class DashboardCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    printerService: PrinterService,
    authService: FirebaseAuthService,
    onNavigate: (String) -> Unit
) {
    val activeState by printerService.activePrinterState.collectAsState()
    val authState by authService.authState.collectAsState()
    val scope = rememberCoroutineScope()

    var snackbarHostState = remember { SnackbarHostState() }

    val cards = remember {
        listOf(
            DashboardCardItem(
                id = "bluetooth",
                title = "Bluetooth Printer",
                subtitle = "Scan & Connect BT Classic",
                icon = Icons.Default.Bluetooth,
                tag = "card_bluetooth"
            ),
            DashboardCardItem(
                id = "usb",
                title = "USB Printer",
                subtitle = "Android USB Host POS",
                icon = Icons.Default.Usb,
                tag = "card_usb"
            ),
            DashboardCardItem(
                id = "print_test",
                title = "Print Test",
                subtitle = "Instant Diagnostic Sheet",
                icon = Icons.Default.BugReport,
                tag = "card_test"
            ),
            DashboardCardItem(
                id = "receipt_designer",
                title = "Receipt Designer",
                subtitle = "WYSIWYG Visual Canvas Editor",
                icon = Icons.Default.DesignServices,
                tag = "card_designer"
            ),
            DashboardCardItem(
                id = "receipt",
                title = "Print Receipt",
                subtitle = "Professional POS Bill",
                icon = Icons.Default.ReceiptLong,
                tag = "card_receipt"
            ),
            DashboardCardItem(
                id = "print_text",
                title = "Print Text",
                subtitle = "Raw Multiline Text & Nota",
                icon = Icons.Default.TextFields,
                tag = "card_print_text"
            ),
            DashboardCardItem(
                id = "qr",
                title = "Print QR",
                subtitle = "Generate QR Code matrix",
                icon = Icons.Default.QrCode2,
                tag = "card_qr"
            ),
            DashboardCardItem(
                id = "barcode",
                title = "Print Barcode",
                subtitle = "Code128, EAN13, UPC",
                icon = Icons.Default.QrCode,
                tag = "card_barcode"
            ),
            DashboardCardItem(
                id = "image_logo",
                title = "Image & Logo",
                subtitle = "Convert Bitmap & Store Logo",
                icon = Icons.Default.Image,
                tag = "card_image_logo"
            ),
            DashboardCardItem(
                id = "history",
                title = "History",
                subtitle = "Past prints & Reprint",
                icon = Icons.Default.History,
                tag = "card_history"
            ),
            DashboardCardItem(
                id = "settings",
                title = "Settings",
                subtitle = "Paper 58/80mm, Cut, Profiles",
                icon = Icons.Default.Settings,
                tag = "card_settings"
            )
        )
    }

    val (statusColor, statusText) = when (activeState.status) {
        PrinterConnectionStatus.CONNECTED -> StatusConnected to "CONNECTED"
        PrinterConnectionStatus.CONNECTING -> StatusConnecting to "CONNECTING..."
        PrinterConnectionStatus.DISCONNECTED -> StatusDisconnected to "DISCONNECTED"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.primary, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "Raya Thermer",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (authState.user != null) authState.user?.email ?: "User Logged In" else "Offline Guest Mode",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { onNavigate("settings") }) {
                        Icon(Icons.Default.Tune, contentDescription = "Quick Settings")
                    }
                    IconButton(onClick = { authService.signOut(); onNavigate("login") }) {
                        Icon(Icons.Default.Logout, contentDescription = "Log Out")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // Printer Status Indicator Banner
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("printer_status_banner"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(statusColor, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = activeState.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = activeState.connectionType,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (activeState.identifier.isNotBlank()) activeState.identifier else "No active printer selected",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (activeState.connectionType == "USB") {
                                onNavigate("usb")
                            } else {
                                onNavigate("bluetooth")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (activeState.status == PrinterConnectionStatus.CONNECTED) "MANAGE" else "CONNECT",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Cards Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(cards) { card ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .testTag(card.tag)
                            .clickable {
                                if (card.id == "print_test") {
                                    scope.launch {
                                        val res = printerService.printTest()
                                        if (res.isSuccess) {
                                            snackbarHostState.showSnackbar("Printing Success!")
                                        } else {
                                            val err = res.exceptionOrNull()?.localizedMessage ?: "Print Failed"
                                            snackbarHostState.showSnackbar("Error: $err")
                                        }
                                    }
                                } else {
                                    onNavigate(card.id)
                                }
                            },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = card.icon,
                                    contentDescription = card.title,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Column {
                                Text(
                                    text = card.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = card.subtitle,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
