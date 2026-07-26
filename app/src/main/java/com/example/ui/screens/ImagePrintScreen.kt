package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Star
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImagePrintScreen(
    printerService: PrinterService,
    onBack: () -> Unit
) {
    var selectedPreset by remember { mutableStateOf(1) } // 1, 2, 3
    var monochromeBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Generate sample bitmap presets for testing
    LaunchedEffect(selectedPreset) {
        withContext(Dispatchers.Default) {
            val width = 384
            val height = 180
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            val paint = Paint().apply {
                color = Color.BLACK
                isAntiAlias = true
                style = Paint.Style.FILL
            }

            when (selectedPreset) {
                1 -> {
                    // Logo 1: Raya Thermer Banner
                    paint.textSize = 32f
                    paint.isFakeBoldText = true
                    canvas.drawText("RAYA THERMER", 60f, 70f, paint)
                    paint.textSize = 20f
                    paint.isFakeBoldText = false
                    canvas.drawText("Official Store Logo & Stamp", 50f, 110f, paint)
                    canvas.drawRect(20f, 20f, width - 20f, height - 20f, paint.apply { style = Paint.Style.STROKE; strokeWidth = 4f })
                }
                2 -> {
                    // Logo 2: Coffee & Bakery Logo
                    canvas.drawCircle(80f, 90f, 50f, paint)
                    paint.textSize = 28f
                    paint.isFakeBoldText = true
                    canvas.drawText("COFFEE & CAFE", 150f, 85f, paint)
                    paint.textSize = 18f
                    canvas.drawText("Specialty Espresso Bar", 150f, 120f, paint)
                }
                else -> {
                    // Logo 3: Verified Guarantee Seal
                    paint.textSize = 26f
                    paint.isFakeBoldText = true
                    canvas.drawText("★ 100% ORIGINAL ★", 60f, 80f, paint)
                    canvas.drawText("AUTHORIZED POS RECEIPT", 40f, 120f, paint)
                }
            }
            monochromeBitmap = EscPosBuilder.convertToMonochrome(bmp, 384)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Image & Logo Print", fontWeight = FontWeight.Bold) },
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
            Text("Select Preset Logo / Image", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedPreset == 1, onClick = { selectedPreset = 1 }, label = { Text("Raya Store") })
                FilterChip(selected = selectedPreset == 2, onClick = { selectedPreset = 2 }, label = { Text("Coffee Cafe") })
                FilterChip(selected = selectedPreset == 3, onClick = { selectedPreset = 3 }, label = { Text("Seal Stamp") })
            }

            // Monochrome Raster Preview Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_preview_card"),
                colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("MONOCHROME ESC/POS RASTER PREVIEW", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.Gray)
                    Spacer(modifier = Modifier.height(12.dp))

                    monochromeBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Monochrome Bitmap Preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val bmp = monochromeBitmap
                    if (bmp != null) {
                        scope.launch {
                            val prefs = printerService.preferences.settingsFlow.first()
                            val builder = EscPosBuilder(charsPerLine = prefs.charsPerLine)
                            builder.reset()
                                .setAlignment(EscAlignment.CENTER)
                                .printImage(bmp)
                                .printTextFormatted("RAYA THERMER LOGO PRINT", alignment = EscAlignment.CENTER, bold = true)

                            if (prefs.autoCut) builder.autoCut()

                            val res = printerService.printBytes("Logo & Image Print", builder.build(), "Preset Logo #$selectedPreset Print")
                            if (res.isSuccess) {
                                snackbarHostState.showSnackbar("Printing Success!")
                            } else {
                                val err = res.exceptionOrNull()?.localizedMessage ?: "Print Error"
                                snackbarHostState.showSnackbar("Error: $err")
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("print_image_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = androidx.compose.ui.graphics.Color.Black
                )
            ) {
                Icon(Icons.Default.Print, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("PRINT IMAGE / LOGO NOW", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}
