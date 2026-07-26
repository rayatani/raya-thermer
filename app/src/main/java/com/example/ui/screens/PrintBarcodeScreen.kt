package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.printer.Alignment as EscAlignment
import com.example.printer.EscPosBuilder
import com.example.printer.PrinterService
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintBarcodeScreen(
    printerService: PrinterService,
    onBack: () -> Unit
) {
    var selectedType by remember { mutableStateOf("CODE128") } // "CODE128", "EAN13", "UPC"
    var barcodeText by remember { mutableStateOf("8992775210148") }
    var barcodeTitle by remember { mutableStateOf("ITEM BARCODE SKU") }

    var barcodeBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(barcodeText, selectedType) {
        if (barcodeText.isNotBlank()) {
            try {
                val format = when (selectedType) {
                    "EAN13" -> BarcodeFormat.EAN_13
                    "UPC" -> BarcodeFormat.UPC_A
                    else -> BarcodeFormat.CODE_128
                }
                val writer = MultiFormatWriter()
                val width = 360
                val height = 120
                val bitMatrix = writer.encode(barcodeText, format, width, height)
                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                for (x in 0 until width) {
                    for (y in 0 until height) {
                        bmp.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                    }
                }
                barcodeBitmap = bmp
                errorMessage = null
            } catch (e: Exception) {
                barcodeBitmap = null
                errorMessage = e.localizedMessage ?: "Invalid Barcode Input for $selectedType"
            }
        } else {
            barcodeBitmap = null
            errorMessage = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Print Barcode", fontWeight = FontWeight.Bold) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Format Selector Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("CODE128", "EAN13", "UPC").forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            if (type == "EAN13" && barcodeText.length != 13) {
                                barcodeText = "8992775210148"
                            } else if (type == "UPC" && barcodeText.length != 12) {
                                barcodeText = "012345678905"
                            }
                        },
                        label = { Text(type, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Preview Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("barcode_preview_card"),
                colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (barcodeTitle.isNotBlank()) {
                        Text(
                            text = barcodeTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = androidx.compose.ui.graphics.Color.Black
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    barcodeBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Barcode Preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(90.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = barcodeText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = androidx.compose.ui.graphics.Color.Black
                        )
                    } ?: run {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(90.dp)
                                .background(
                                    androidx.compose.ui.graphics.Color.LightGray,
                                    RoundedCornerShape(8.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = errorMessage ?: "Invalid Barcode Text",
                                color = androidx.compose.ui.graphics.Color.Red,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = barcodeTitle,
                onValueChange = { barcodeTitle = it },
                label = { Text("Header Label") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = barcodeText,
                onValueChange = { barcodeText = it },
                label = { Text("Barcode Value ($selectedType)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("barcode_input_field"),
                singleLine = true
            )

            Button(
                onClick = {
                    if (barcodeBitmap != null) {
                        scope.launch {
                            val prefs = printerService.preferences.settingsFlow.first()
                            val builder = EscPosBuilder(charsPerLine = prefs.charsPerLine)
                            builder.reset()
                                .setAlignment(EscAlignment.CENTER)
                            if (barcodeTitle.isNotBlank()) {
                                builder.printTextFormatted(barcodeTitle, bold = true)
                            }
                            builder.printBarcode(barcodeText, type = selectedType)

                            if (prefs.autoCut) builder.autoCut()

                            val res = printerService.printBytes("Barcode Print", builder.build(), "$selectedType: $barcodeText")
                            if (res.isSuccess) {
                                snackbarHostState.showSnackbar("Printing Success!")
                            } else {
                                val err = res.exceptionOrNull()?.localizedMessage ?: "Print Failed"
                                snackbarHostState.showSnackbar("Error: $err")
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("print_barcode_button"),
                enabled = barcodeBitmap != null,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = androidx.compose.ui.graphics.Color.Black
                )
            ) {
                Icon(Icons.Default.Print, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("PRINT BARCODE", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}
