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
import androidx.compose.material.icons.filled.QrCode2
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
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintQrScreen(
    printerService: PrinterService,
    onBack: () -> Unit
) {
    var qrText by remember { mutableStateOf("https://rayathermer.pos.app/pay/88219") }
    var qrTitle by remember { mutableStateOf("SCAN TO PAY OR VERIFY") }

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Generate preview
    LaunchedEffect(qrText) {
        if (qrText.isNotBlank()) {
            try {
                val writer = QRCodeWriter()
                val bitMatrix = writer.encode(qrText, BarcodeFormat.QR_CODE, 300, 300)
                val bmp = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
                for (x in 0 until 300) {
                    for (y in 0 until 300) {
                        bmp.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                    }
                }
                qrBitmap = bmp
            } catch (_: Exception) {
                qrBitmap = null
            }
        } else {
            qrBitmap = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Print QR Code", fontWeight = FontWeight.Bold) },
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
            // Preview Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_preview_card"),
                colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (qrTitle.isNotBlank()) {
                        Text(
                            text = qrTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = androidx.compose.ui.graphics.Color.Black
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    qrBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "QR Code Preview",
                            modifier = Modifier.size(200.dp)
                        )
                    } ?: run {
                        Box(
                            modifier = Modifier
                                .size(200.dp)
                                .background(androidx.compose.ui.graphics.Color.LightGray, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Invalid QR Content", color = androidx.compose.ui.graphics.Color.DarkGray)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = qrText,
                        fontSize = 12.sp,
                        color = androidx.compose.ui.graphics.Color.DarkGray
                    )
                }
            }

            OutlinedTextField(
                value = qrTitle,
                onValueChange = { qrTitle = it },
                label = { Text("Header Label") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = qrText,
                onValueChange = { qrText = it },
                label = { Text("QR Code Content / URL") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_input_field")
            )

            Button(
                onClick = {
                    if (qrText.isNotBlank()) {
                        scope.launch {
                            val prefs = printerService.preferences.settingsFlow.first()
                            val builder = EscPosBuilder(charsPerLine = prefs.charsPerLine)
                            builder.reset()
                                .setAlignment(EscAlignment.CENTER)
                            if (qrTitle.isNotBlank()) {
                                builder.printTextFormatted(qrTitle, bold = true)
                                    .feedLines(1)
                            }
                            builder.printQrCode(qrText)
                                .feedLines(1)
                                .printTextFormatted(qrText, alignment = EscAlignment.CENTER)

                            if (prefs.autoCut) builder.autoCut()

                            val res = printerService.printBytes("QR Code Print", builder.build(), "QR: $qrText")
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
                    .testTag("print_qr_button"),
                enabled = qrBitmap != null,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = androidx.compose.ui.graphics.Color.Black
                )
            ) {
                Icon(Icons.Default.Print, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("PRINT QR CODE", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}
