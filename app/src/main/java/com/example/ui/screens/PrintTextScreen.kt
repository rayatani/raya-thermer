package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.printer.Alignment as EscAlignment
import com.example.printer.EscPosBuilder
import com.example.printer.PrinterService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintTextScreen(
    printerService: PrinterService,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val activeState by printerService.activePrinterState.collectAsState()

    var rawText by remember { mutableStateOf("") }
    var alignment by remember { mutableStateOf(EscAlignment.LEFT) }
    var isBold by remember { mutableStateOf(false) }
    var isDoubleWidth by remember { mutableStateOf(false) }
    var isDoubleHeight by remember { mutableStateOf(false) }
    var isUnderline by remember { mutableStateOf(false) }
    var isReverse by remember { mutableStateOf(false) }
    var isPrinting by remember { mutableStateOf(false) }

    // Load initial settings & saved last text
    LaunchedEffect(Unit) {
        val settings = printerService.preferences.settingsFlow.first()
        if (settings.lastRawText.isNotBlank()) {
            rawText = settings.lastRawText
        } else {
            // Default Indonesian receipt / raw text template
            rawText = """
================================
     TOKO REJEKI UTAMA POS      
   Jl. Merdeka No. 45, Jakarta  
   Telp/WA: +62 812-3456-7890   
================================
No. Nota : #INV-20260725-001
Tanggal  : 25 Juli 2026 14:30
Kasir    : Budi Santoso
Pelanggan: Yudi Pratama
--------------------------------
1x Kopi Susu Aren     Rp 18.000
2x Roti Bakar Cokelat Rp 24.000
1x Es Teh Manis Jumbo Rp  6.000
--------------------------------
Subtotal              Rp 48.000
Diskon Member (10%)  -Rp  4.800
--------------------------------
TOTAL PENJUALAN       Rp 43.200
Tunai (Cash)          Rp 50.000
Kembalian             Rp  6.800
--------------------------------
Metode Pembayaran: TUNAI (LUNAS)
NTPN: 8829103948201
================================
  Terima kasih atas kunjungan Anda! 
  Barang yang sudah dibeli tidak    
       dapat ditukar kembali.       
================================
            """.trimIndent()
        }
    }

    // Auto-save text to DataStore when rawText changes
    LaunchedEffect(rawText) {
        printerService.preferences.saveLastRawText(rawText)
    }

    // Auto wrap text function according to charsPerLine
    fun autoWrapText(text: String, maxChars: Int): String {
        if (text.isEmpty() || maxChars <= 0) return text
        val lines = text.split("\n")
        val wrappedLines = mutableListOf<String>()

        for (line in lines) {
            if (line.length <= maxChars) {
                wrappedLines.add(line)
            } else {
                var remaining = line
                while (remaining.length > maxChars) {
                    // Try to break at last space before maxChars
                    val breakIdx = remaining.substring(0, maxChars).lastIndexOf(' ')
                    if (breakIdx > 8) {
                        wrappedLines.add(remaining.substring(0, breakIdx))
                        remaining = remaining.substring(breakIdx + 1)
                    } else {
                        wrappedLines.add(remaining.substring(0, maxChars))
                        remaining = remaining.substring(maxChars)
                    }
                }
                if (remaining.isNotEmpty()) {
                    wrappedLines.add(remaining)
                }
            }
        }
        return wrappedLines.joinToString("\n")
    }

    // Calculate line counts and wrapped text preview
    val charsPerLineState = remember { mutableStateOf(32) }
    LaunchedEffect(Unit) {
        val s = printerService.preferences.settingsFlow.first()
        charsPerLineState.value = s.charsPerLine
    }

    val wrappedText = remember(rawText, charsPerLineState.value) {
        autoWrapText(rawText, charsPerLineState.value)
    }

    val totalLines = remember(wrappedText) {
        if (wrappedText.isBlank()) 0 else wrappedText.split("\n").size
    }

    val totalChars = remember(rawText) {
        rawText.length
    }

    fun handlePaste() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clipData = clipboard.primaryClip
        if (clipData != null && clipData.itemCount > 0) {
            val pasted = clipData.getItemAt(0).text?.toString() ?: ""
            if (pasted.isNotBlank()) {
                rawText = if (rawText.isBlank()) pasted else "$rawText\n$pasted"
                scope.launch {
                    snackbarHostState.showSnackbar("Text pasted from clipboard!")
                }
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("Clipboard is empty.")
                }
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Clipboard is empty.")
            }
        }
    }

    fun handleClear() {
        rawText = ""
        scope.launch {
            printerService.preferences.saveLastRawText("")
            snackbarHostState.showSnackbar("Text cleared.")
        }
    }

    fun insertSampleIndonesianReceipt() {
        rawText = """
================================
      WARUNG MAKAN NUSANTARA    
    Jl. Malioboro No. 12, Jogja 
    Telp: (0274) 555-8899       
================================
No. Pesanan: #WRG-8821
Tanggal    : ${java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}
Kasir      : Siti Rahma
--------------------------------
1x Nasi Goreng Spesial  Rp 25.000
1x Ayam Bakar Bumbu     Rp 28.000
2x Es Jeruk Peras       Rp 14.000
--------------------------------
Subtotal                Rp 67.000
Pajak PB1 (10%)         Rp  6.700
--------------------------------
TOTAL BAYAR             Rp 73.700
Pembayaran: QRIS/BCA    LUNAS
================================
  Matur Nuwun / Terima Kasih!   
  Selamat Menikmati Hidangan    
================================
        """.trimIndent()
    }

    fun doPrint() {
        if (rawText.isBlank()) {
            scope.launch {
                snackbarHostState.showSnackbar("Please type or paste text before printing.")
            }
            return
        }

        scope.launch {
            isPrinting = true
            try {
                val settings = printerService.preferences.settingsFlow.first()
                val builder = EscPosBuilder(charsPerLine = settings.charsPerLine)
                builder.reset()

                // Apply style options
                builder.setAlignment(alignment)
                builder.setStyle(
                    bold = isBold,
                    underline = isUnderline,
                    doubleWidth = isDoubleWidth,
                    doubleHeight = isDoubleHeight,
                    reverse = isReverse
                )

                // Process line by line with auto wrap
                val lines = wrappedText.split("\n")
                for (line in lines) {
                    builder.printText(line, lineFeed = true)
                }

                if (settings.cashDrawer) {
                    builder.openCashDrawer()
                }
                if (settings.autoCut) {
                    builder.autoCut()
                } else {
                    builder.feedLines(3)
                }

                val printRes = printerService.printBytes(
                    title = "Print Text",
                    bytes = builder.build(),
                    summaryText = if (rawText.length > 40) rawText.substring(0, 40) + "..." else rawText
                )

                if (printRes.isSuccess) {
                    snackbarHostState.showSnackbar("Printed raw text successfully!")
                } else {
                    val err = printRes.exceptionOrNull()?.localizedMessage ?: "Print failed"
                    snackbarHostState.showSnackbar("Print error: $err")
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar("Print error: ${e.localizedMessage}")
            } finally {
                isPrinting = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Print Text", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "Raw Text Editor & Thermal Print",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_back")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { handleClear() },
                        modifier = Modifier.testTag("btn_clear_top")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Clear Text", tint = MaterialTheme.colorScheme.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { handleClear() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_clear"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear")
                    }

                    Button(
                        onClick = { doPrint() },
                        enabled = !isPrinting && rawText.isNotBlank(),
                        modifier = Modifier
                            .weight(2f)
                            .height(50.dp)
                            .testTag("btn_print_text"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (isPrinting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("PRINT TEXT", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Printer Status Banner
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (activeState.connectionType == "BLUETOOTH") Icons.Default.Bluetooth else Icons.Default.Usb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Target Printer: ${activeState.name}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Paper Width: ${charsPerLineState.value} chars/line (Auto-Wrapped)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Toolbar (Paste, Sample, Clear, Insert Divider)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "Quick Actions",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { handlePaste() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_paste"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Paste", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                val divider = "-".repeat(charsPerLineState.value)
                                rawText = if (rawText.isBlank()) divider else "$rawText\n$divider"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_insert_divider"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.HorizontalRule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Divider", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { insertSampleIndonesianReceipt() },
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("btn_sample_indonesian"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sample Nota", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Text Editor Section
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Multiline Raw Text Editor", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "$totalChars chars | $totalLines lines",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 360.dp)
                        .testTag("input_raw_text"),
                    placeholder = {
                        Text("Type or paste raw text, invoice notes, or custom formatting here...\nSupports Indonesian characters & Rupiah (Rp).")
                    },
                    textStyle = LocalTextStyle.current.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
                )
            }

            // Formatting Controls (Alignment & Style)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Text Formatting & Alignment", fontWeight = FontWeight.Bold, fontSize = 13.sp)

                    // Alignment Selection
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = alignment == EscAlignment.LEFT,
                            onClick = { alignment = EscAlignment.LEFT },
                            label = { Text("Left") },
                            leadingIcon = { Icon(Icons.Default.FormatAlignLeft, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = alignment == EscAlignment.CENTER,
                            onClick = { alignment = EscAlignment.CENTER },
                            label = { Text("Center") },
                            leadingIcon = { Icon(Icons.Default.FormatAlignCenter, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = alignment == EscAlignment.RIGHT,
                            onClick = { alignment = EscAlignment.RIGHT },
                            label = { Text("Right") },
                            leadingIcon = { Icon(Icons.Default.FormatAlignRight, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Style Switches
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = isBold,
                            onClick = { isBold = !isBold },
                            label = { Text("Bold") },
                            leadingIcon = { Icon(Icons.Default.FormatBold, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = isDoubleWidth,
                            onClick = { isDoubleWidth = !isDoubleWidth },
                            label = { Text("2x Width") }
                        )
                        FilterChip(
                            selected = isDoubleHeight,
                            onClick = { isDoubleHeight = !isDoubleHeight },
                            label = { Text("2x Height") }
                        )
                        FilterChip(
                            selected = isUnderline,
                            onClick = { isUnderline = !isUnderline },
                            label = { Text("Underline") },
                            leadingIcon = { Icon(Icons.Default.FormatUnderlined, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }

            // Live Receipt Paper Preview Card
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Live Thermal Receipt Preview",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Badge(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                        Text("${charsPerLineState.value} Cols Auto-Wrapped", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 11.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Simulated Thermal Paper Sheet
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFAFAFA),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth()
                    ) {
                        // Paper Header Info
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "THERMAL PRINT SIMULATION",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                "AUTO WRAP ON",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2E7D32),
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        Divider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = Color.LightGray
                        )

                        // Render Wrapped Monospace Text Preview
                        if (wrappedText.isBlank()) {
                            Text(
                                "(No text entered. Type above to see preview.)",
                                color = Color.Gray,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .padding(vertical = 24.dp)
                                    .align(Alignment.CenterHorizontally)
                            )
                        } else {
                            Text(
                                text = wrappedText,
                                color = Color.Black,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                                textAlign = when (alignment) {
                                    EscAlignment.CENTER -> TextAlign.Center
                                    EscAlignment.RIGHT -> TextAlign.Right
                                    else -> TextAlign.Left
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            )
                        }

                        Divider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = Color.LightGray
                        )

                        // Paper Tear Cut Line
                        Text(
                            "- - - - - - - - CUT HERE - - - - - - - -",
                            fontSize = 10.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
