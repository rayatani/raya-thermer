package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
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
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

enum class ReceiptObjectType {
    HEADER, TEXT, DIVIDER, ITEMS_TABLE, QR_CODE, BARCODE, VARIABLE, FOOTER, BLANK_SPACE
}

data class ReceiptObject(
    val id: String = UUID.randomUUID().toString(),
    var type: ReceiptObjectType,
    var text: String = "",
    var alignment: EscAlignment = EscAlignment.CENTER,
    var isBold: Boolean = false,
    var isUnderline: Boolean = false,
    var isDoubleWidth: Boolean = false,
    var isDoubleHeight: Boolean = false,
    var dividerChar: String = "=",
    var qrContent: String = "https://aistudio.google.com",
    var barcodeContent: String = "123456789012",
    var blankLines: Int = 1,
    var variableKey: String = "{{STORE}}"
)

data class ReceiptTemplate(
    val id: String,
    val name: String,
    val category: String,
    val paperWidthMm: Int = 58,
    val objects: List<ReceiptObject>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDesignerScreen(
    printerService: PrinterService,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    val activeState by printerService.activePrinterState.collectAsState()

    // Canvas Settings
    var paperWidthMm by remember { mutableIntStateOf(58) } // 58mm (32 chars) or 80mm (48 chars)
    var zoomLevel by remember { mutableFloatStateOf(1.0f) }
    var showGrid by remember { mutableStateOf(false) }
    var showGuidelines by remember { mutableStateOf(true) }

    // Active Tab (0 = Visual Canvas, 1 = Template Market, 2 = Variable Manager, 3 = Export/Import JSON)
    var selectedTab by remember { mutableIntStateOf(0) }

    // Variables map
    val defaultVariables = remember {
        mutableStateMapOf(
            "{{STORE}}" to "WARUNG SERBA ADA POS",
            "{{ADDRESS}}" to "Jl. Malioboro No. 88, Jogja",
            "{{PHONE}}" to "+62 812-9988-7766",
            "{{INVOICE}}" to "#INV-${SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())}",
            "{{DATE}}" to SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date()),
            "{{CUSTOMER}}" to "Budi Santoso (Member)",
            "{{TOTAL}}" to "Rp 85.000",
            "{{PAYMENT}}" to "TUNAI (LUNAS)",
            "{{FOOTER_MSG}}" to "Terima kasih atas kunjungan Anda!"
        )
    }

    // Canvas Elements Object Tree
    val objects = remember { mutableStateListOf<ReceiptObject>() }
    var selectedObject by remember { mutableStateOf<ReceiptObject?>(null) }
    var editingObjectDialog by remember { mutableStateOf<ReceiptObject?>(null) }
    var showAddObjectBottomSheet by remember { mutableStateOf(false) }

    // History Stack for Undo/Redo
    val undoStack = remember { mutableStateListOf<List<ReceiptObject>>() }
    val redoStack = remember { mutableStateListOf<List<ReceiptObject>>() }

    fun pushUndoState() {
        val snapshot = objects.map { it.copy() }
        undoStack.add(snapshot)
        redoStack.clear()
    }

    fun handleUndo() {
        if (undoStack.isNotEmpty()) {
            val currentSnapshot = objects.map { it.copy() }
            redoStack.add(currentSnapshot)

            val previous = undoStack.removeAt(undoStack.size - 1)
            objects.clear()
            objects.addAll(previous)
            selectedObject = null
        }
    }

    fun handleRedo() {
        if (redoStack.isNotEmpty()) {
            val currentSnapshot = objects.map { it.copy() }
            undoStack.add(currentSnapshot)

            val next = redoStack.removeAt(redoStack.size - 1)
            objects.clear()
            objects.addAll(next)
            selectedObject = null
        }
    }

    // Default Pre-loaded Templates
    val sampleTemplates = remember {
        listOf(
            ReceiptTemplate(
                id = "tpl_pos",
                name = "Standard Retail POS",
                category = "Retail",
                paperWidthMm = 58,
                objects = listOf(
                    ReceiptObject(type = ReceiptObjectType.HEADER, text = "{{STORE}}", alignment = EscAlignment.CENTER, isBold = true, isDoubleHeight = true, isDoubleWidth = true),
                    ReceiptObject(type = ReceiptObjectType.TEXT, text = "{{ADDRESS}}\nTelp: {{PHONE}}", alignment = EscAlignment.CENTER),
                    ReceiptObject(type = ReceiptObjectType.DIVIDER, dividerChar = "="),
                    ReceiptObject(type = ReceiptObjectType.TEXT, text = "No. Nota : {{INVOICE}}\nTanggal  : {{DATE}}\nPelanggan: {{CUSTOMER}}", alignment = EscAlignment.LEFT),
                    ReceiptObject(type = ReceiptObjectType.DIVIDER, dividerChar = "-"),
                    ReceiptObject(type = ReceiptObjectType.ITEMS_TABLE, text = "1x Kopi Susu Aren     18.000\n2x Roti Cokelat Keju   32.000\n1x Es Teh Manis Jumbo   7.000"),
                    ReceiptObject(type = ReceiptObjectType.DIVIDER, dividerChar = "-"),
                    ReceiptObject(type = ReceiptObjectType.TEXT, text = "TOTAL BAYAR : {{TOTAL}}\nMetode      : {{PAYMENT}}", alignment = EscAlignment.RIGHT, isBold = true),
                    ReceiptObject(type = ReceiptObjectType.DIVIDER, dividerChar = "="),
                    ReceiptObject(type = ReceiptObjectType.QR_CODE, qrContent = "https://qr.lokal/pay/10293", alignment = EscAlignment.CENTER),
                    ReceiptObject(type = ReceiptObjectType.FOOTER, text = "{{FOOTER_MSG}}\nBarang yang sudah dibeli\ntidak dapat ditukar.", alignment = EscAlignment.CENTER),
                    ReceiptObject(type = ReceiptObjectType.BLANK_SPACE, blankLines = 2)
                )
            ),
            ReceiptTemplate(
                id = "tpl_cafe",
                name = "Coffee Shop Kitchen Slip",
                category = "Food & Beverage",
                paperWidthMm = 58,
                objects = listOf(
                    ReceiptObject(type = ReceiptObjectType.HEADER, text = "--- KITCHEN ORDER ---", alignment = EscAlignment.CENTER, isBold = true, isDoubleHeight = true),
                    ReceiptObject(type = ReceiptObjectType.TEXT, text = "Meja: #08 | Tipe: DINE IN", alignment = EscAlignment.CENTER, isBold = true, isDoubleWidth = true),
                    ReceiptObject(type = ReceiptObjectType.DIVIDER, dividerChar = "="),
                    ReceiptObject(type = ReceiptObjectType.TEXT, text = "2x Iced Americano (Less Sugar)\n1x Avocado Toast\n1x Waffle Chocolate Ice Cream", alignment = EscAlignment.LEFT, isBold = true),
                    ReceiptObject(type = ReceiptObjectType.DIVIDER, dividerChar = "-"),
                    ReceiptObject(type = ReceiptObjectType.TEXT, text = "Catatan: Makanan disajikan duluan", alignment = EscAlignment.LEFT),
                    ReceiptObject(type = ReceiptObjectType.BLANK_SPACE, blankLines = 2)
                )
            ),
            ReceiptTemplate(
                id = "tpl_parking",
                name = "Parking Ticket Receipt",
                category = "Services",
                paperWidthMm = 58,
                objects = listOf(
                    ReceiptObject(type = ReceiptObjectType.HEADER, text = "TIKET PARKIR RESMI", alignment = EscAlignment.CENTER, isBold = true),
                    ReceiptObject(type = ReceiptObjectType.TEXT, text = "Gedung Plaza Nusantara\nPlat: B 1234 XYZ", alignment = EscAlignment.CENTER),
                    ReceiptObject(type = ReceiptObjectType.DIVIDER, dividerChar = "="),
                    ReceiptObject(type = ReceiptObjectType.BARCODE, barcodeContent = "PKR20260725001", alignment = EscAlignment.CENTER),
                    ReceiptObject(type = ReceiptObjectType.TEXT, text = "Masuk: {{DATE}}\nTarif: Rp 5.000 / Jam", alignment = EscAlignment.CENTER),
                    ReceiptObject(type = ReceiptObjectType.FOOTER, text = "Simpan tiket ini secara aman.", alignment = EscAlignment.CENTER)
                )
            )
        )
    }

    // Load initial default template on first run
    LaunchedEffect(Unit) {
        if (objects.isEmpty()) {
            val defaultTpl = sampleTemplates[0]
            objects.addAll(defaultTpl.objects.map { it.copy() })
        }
    }

    // Calculate chars per line based on paper width
    val charsPerLine = if (paperWidthMm == 80) 48 else 32

    // Function to replace variables in text
    fun substituteVariables(input: String): String {
        var result = input
        defaultVariables.forEach { (key, value) ->
            result = result.replace(key, value)
        }
        return result
    }

    // Print logic using EscPosBuilder
    var isPrinting by remember { mutableStateOf(false) }

    fun doPrintWYSIWYG() {
        if (objects.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar("Canvas is empty. Add elements first.") }
            return
        }

        scope.launch {
            isPrinting = true
            try {
                val settings = printerService.preferences.settingsFlow.first()
                val builder = EscPosBuilder(charsPerLine = charsPerLine)
                builder.reset()

                for (obj in objects) {
                    builder.setAlignment(obj.alignment)

                    when (obj.type) {
                        ReceiptObjectType.HEADER -> {
                            builder.setStyle(bold = true, doubleWidth = true, doubleHeight = true)
                            val str = substituteVariables(obj.text)
                            builder.printText(str, lineFeed = true)
                            builder.setStyle(bold = false, doubleWidth = false, doubleHeight = false)
                        }
                        ReceiptObjectType.TEXT -> {
                            builder.setStyle(
                                bold = obj.isBold,
                                underline = obj.isUnderline,
                                doubleWidth = obj.isDoubleWidth,
                                doubleHeight = obj.isDoubleHeight
                            )
                            val str = substituteVariables(obj.text)
                            for (line in str.split("\n")) {
                                builder.printText(line, lineFeed = true)
                            }
                            builder.setStyle(bold = false, underline = false, doubleWidth = false, doubleHeight = false)
                        }
                        ReceiptObjectType.DIVIDER -> {
                            builder.printLineDivider(char = obj.dividerChar.getOrElse(0) { '=' })
                        }
                        ReceiptObjectType.ITEMS_TABLE -> {
                            val str = substituteVariables(obj.text)
                            for (line in str.split("\n")) {
                                builder.printText(line, lineFeed = true)
                            }
                        }
                        ReceiptObjectType.QR_CODE -> {
                            val qrStr = substituteVariables(obj.qrContent)
                            builder.printQrCode(qrStr)
                        }
                        ReceiptObjectType.BARCODE -> {
                            val codeStr = substituteVariables(obj.barcodeContent)
                            builder.printBarcode(codeStr)
                        }
                        ReceiptObjectType.VARIABLE -> {
                            val valStr = defaultVariables[obj.variableKey] ?: obj.variableKey
                            builder.printText(valStr, lineFeed = true)
                        }
                        ReceiptObjectType.FOOTER -> {
                            val str = substituteVariables(obj.text)
                            for (line in str.split("\n")) {
                                builder.printText(line, lineFeed = true)
                            }
                        }
                        ReceiptObjectType.BLANK_SPACE -> {
                            builder.feedLines(obj.blankLines)
                        }
                    }
                }

                if (settings.cashDrawer) builder.openCashDrawer()
                if (settings.autoCut) builder.autoCut() else builder.feedLines(3)

                val result = printerService.printBytes(
                    title = "WYSIWYG Receipt",
                    bytes = builder.build(),
                    summaryText = "Designed Receipt (${objects.size} elements)"
                )

                if (result.isSuccess) {
                    snackbarHostState.showSnackbar("Printed WYSIWYG Receipt successfully!")
                } else {
                    val err = result.exceptionOrNull()?.localizedMessage ?: "Print failed"
                    snackbarHostState.showSnackbar("Print error: $err")
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar("Error: ${e.localizedMessage}")
            } finally {
                isPrinting = false
            }
        }
    }

    // Export Objects to JSON
    fun exportToJson(): String {
        val root = JSONObject()
        root.put("paperWidthMm", paperWidthMm)
        val arr = JSONArray()
        for (obj in objects) {
            val item = JSONObject()
            item.put("type", obj.type.name)
            item.put("text", obj.text)
            item.put("alignment", obj.alignment.name)
            item.put("isBold", obj.isBold)
            item.put("isUnderline", obj.isUnderline)
            item.put("isDoubleWidth", obj.isDoubleWidth)
            item.put("isDoubleHeight", obj.isDoubleHeight)
            item.put("dividerChar", obj.dividerChar)
            item.put("qrContent", obj.qrContent)
            item.put("barcodeContent", obj.barcodeContent)
            item.put("blankLines", obj.blankLines)
            item.put("variableKey", obj.variableKey)
            arr.put(item)
        }
        root.put("objects", arr)
        return root.toString(2)
    }

    // Import JSON to Objects
    fun importFromJson(jsonStr: String): Boolean {
        return try {
            val root = JSONObject(jsonStr)
            if (root.has("paperWidthMm")) {
                paperWidthMm = root.getInt("paperWidthMm")
            }
            if (root.has("objects")) {
                val arr = root.getJSONArray("objects")
                pushUndoState()
                objects.clear()
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val type = ReceiptObjectType.valueOf(item.getString("type"))
                    val obj = ReceiptObject(
                        type = type,
                        text = item.optString("text", ""),
                        alignment = EscAlignment.valueOf(item.optString("alignment", "CENTER")),
                        isBold = item.optBoolean("isBold", false),
                        isUnderline = item.optBoolean("isUnderline", false),
                        isDoubleWidth = item.optBoolean("isDoubleWidth", false),
                        isDoubleHeight = item.optBoolean("isDoubleHeight", false),
                        dividerChar = item.optString("dividerChar", "="),
                        qrContent = item.optString("qrContent", "https://aistudio.google.com"),
                        barcodeContent = item.optString("barcodeContent", "123456789012"),
                        blankLines = item.optInt("blankLines", 1),
                        variableKey = item.optString("variableKey", "{{STORE}}")
                    )
                    objects.add(obj)
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("WYSIWYG Receipt Designer", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "${paperWidthMm}mm Paper | ${objects.size} Objects | ${activeState.name}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("btn_designer_back")) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { handleUndo() },
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.testTag("btn_undo")
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        onClick = { handleRedo() },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.testTag("btn_redo")
                    ) {
                        Icon(Icons.Default.Redo, contentDescription = "Redo")
                    }
                    IconButton(
                        onClick = {
                            pushUndoState()
                            objects.clear()
                            selectedObject = null
                            scope.launch { snackbarHostState.showSnackbar("Canvas cleared.") }
                        },
                        modifier = Modifier.testTag("btn_clear_canvas")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Canvas", tint = MaterialTheme.colorScheme.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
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
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FloatingActionButton(
                        onClick = { showAddObjectBottomSheet = true },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.testTag("btn_add_object")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Object")
                    }

                    Button(
                        onClick = { doPrintWYSIWYG() },
                        enabled = !isPrinting && objects.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("btn_print_wysiwyg"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (isPrinting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("PRINT DESIGNED RECEIPT", fontWeight = FontWeight.Bold)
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
        ) {
            // Mode Tab Row
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Canvas Editor") },
                    icon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Templates") },
                    icon = { Icon(Icons.Default.LibraryBooks, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Variables") },
                    icon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("JSON Code") },
                    icon = { Icon(Icons.Default.DataObject, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (selectedTab) {
                0 -> {
                    // TAB 0: Visual WYSIWYG Canvas Editor
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Canvas Controls (Paper Width, Zoom, Grid, Guidelines)
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Canvas Controls", fontWeight = FontWeight.Bold, fontSize = 13.sp)

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = paperWidthMm == 58,
                                            onClick = { paperWidthMm = 58 },
                                            label = { Text("58mm") }
                                        )
                                        FilterChip(
                                            selected = paperWidthMm == 80,
                                            onClick = { paperWidthMm = 80 },
                                            label = { Text("80mm") }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Zoom:", fontSize = 12.sp)
                                        listOf(0.75f, 1.0f, 1.25f).forEach { z ->
                                            FilterChip(
                                                selected = zoomLevel == z,
                                                onClick = { zoomLevel = z },
                                                label = { Text("${(z * 100).toInt()}%") }
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Switch(
                                            checked = showGrid,
                                            onCheckedChange = { showGrid = it },
                                            modifier = Modifier.scale(0.75f)
                                        )
                                    }
                                }
                            }
                        }

                        // Simulated Thermal Paper Canvas
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (paperWidthMm == 58) 16.dp else 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (showGrid) Color(0xFFF5F5F5) else Color.White,
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .fillMaxWidth(if (paperWidthMm == 58) 0.92f else 1.0f)
                                    .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .padding(16.dp)
                                        .fillMaxWidth()
                                ) {
                                    // Header Paper Bar
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("THERMAL RECEIPT PAPER", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color.Gray)
                                        Text("${paperWidthMm}mm (${charsPerLine} cols)", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color.Gray)
                                    }
                                    Divider(modifier = Modifier.padding(vertical = 8.dp), color = Color.LightGray)

                                    if (objects.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(180.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.PostAdd, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(40.dp))
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text("Canvas is empty", fontWeight = FontWeight.Bold, color = Color.Gray)
                                                Text("Tap '+' below or select a template to start designing.", fontSize = 12.sp, color = Color.Gray)
                                            }
                                        }
                                    } else {
                                        // Render Objects List with Drag/Move & Tap to Edit Controls
                                        objects.forEachIndexed { index, obj ->
                                            val isSelected = selectedObject?.id == obj.id

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 2.dp)
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                                        else Color.Transparent,
                                                        shape = RoundedCornerShape(4.dp)
                                                    )
                                                    .border(
                                                        width = if (isSelected) 1.dp else 0.dp,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                        shape = RoundedCornerShape(4.dp)
                                                    )
                                                    .clickable { selectedObject = obj }
                                                    .padding(4.dp)
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    // Object Type Badge & Control Bar on Selection
                                                    if (isSelected) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                obj.type.name,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                IconButton(
                                                                    onClick = { editingObjectDialog = obj },
                                                                    modifier = Modifier.size(24.dp)
                                                                ) {
                                                                    Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(14.dp))
                                                                }
                                                                IconButton(
                                                                    onClick = {
                                                                        if (index > 0) {
                                                                            pushUndoState()
                                                                            val item = objects.removeAt(index)
                                                                            objects.add(index - 1, item)
                                                                        }
                                                                    },
                                                                    enabled = index > 0,
                                                                    modifier = Modifier.size(24.dp)
                                                                ) {
                                                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Up", modifier = Modifier.size(16.dp))
                                                                }
                                                                IconButton(
                                                                    onClick = {
                                                                        if (index < objects.size - 1) {
                                                                            pushUndoState()
                                                                            val item = objects.removeAt(index)
                                                                            objects.add(index + 1, item)
                                                                        }
                                                                    },
                                                                    enabled = index < objects.size - 1,
                                                                    modifier = Modifier.size(24.dp)
                                                                ) {
                                                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Down", modifier = Modifier.size(16.dp))
                                                                }
                                                                IconButton(
                                                                    onClick = {
                                                                        pushUndoState()
                                                                        objects.add(index + 1, obj.copy(id = UUID.randomUUID().toString()))
                                                                    },
                                                                    modifier = Modifier.size(24.dp)
                                                                ) {
                                                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(14.dp))
                                                                }
                                                                IconButton(
                                                                    onClick = {
                                                                        pushUndoState()
                                                                        objects.removeAt(index)
                                                                        selectedObject = null
                                                                    },
                                                                    modifier = Modifier.size(24.dp)
                                                                ) {
                                                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(14.dp))
                                                                }
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                    }

                                                    // Visual Rendering of the Object
                                                    when (obj.type) {
                                                        ReceiptObjectType.HEADER -> {
                                                            Text(
                                                                text = substituteVariables(obj.text),
                                                                fontSize = (16 * zoomLevel).sp,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFamily = FontFamily.Monospace,
                                                                textAlign = when (obj.alignment) {
                                                                    EscAlignment.CENTER -> TextAlign.Center
                                                                    EscAlignment.RIGHT -> TextAlign.Right
                                                                    else -> TextAlign.Left
                                                                },
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                        }
                                                        ReceiptObjectType.TEXT, ReceiptObjectType.FOOTER, ReceiptObjectType.ITEMS_TABLE -> {
                                                            Text(
                                                                text = substituteVariables(obj.text),
                                                                fontSize = (13 * zoomLevel).sp,
                                                                fontWeight = if (obj.isBold) FontWeight.Bold else FontWeight.Normal,
                                                                fontFamily = FontFamily.Monospace,
                                                                textAlign = when (obj.alignment) {
                                                                    EscAlignment.CENTER -> TextAlign.Center
                                                                    EscAlignment.RIGHT -> TextAlign.Right
                                                                    else -> TextAlign.Left
                                                                },
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                        }
                                                        ReceiptObjectType.DIVIDER -> {
                                                            Text(
                                                                text = obj.dividerChar.repeat(charsPerLine),
                                                                fontSize = (12 * zoomLevel).sp,
                                                                fontFamily = FontFamily.Monospace,
                                                                textAlign = TextAlign.Center,
                                                                modifier = Modifier.fillMaxWidth(),
                                                                color = Color.DarkGray
                                                            )
                                                        }
                                                        ReceiptObjectType.QR_CODE -> {
                                                            Column(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalAlignment = when (obj.alignment) {
                                                                    EscAlignment.CENTER -> Alignment.CenterHorizontally
                                                                    EscAlignment.RIGHT -> Alignment.End
                                                                    else -> Alignment.Start
                                                                }
                                                            ) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(4.dp),
                                                                    color = Color.Black,
                                                                    modifier = Modifier.size((70 * zoomLevel).dp)
                                                                ) {
                                                                    Box(contentAlignment = Alignment.Center) {
                                                                        Text("QR CODE", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                                                    }
                                                                }
                                                                Text(substituteVariables(obj.qrContent), fontSize = 10.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
                                                            }
                                                        }
                                                        ReceiptObjectType.BARCODE -> {
                                                            Column(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalAlignment = when (obj.alignment) {
                                                                    EscAlignment.CENTER -> Alignment.CenterHorizontally
                                                                    EscAlignment.RIGHT -> Alignment.End
                                                                    else -> Alignment.Start
                                                                }
                                                            ) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(2.dp),
                                                                    color = Color.Black,
                                                                    modifier = Modifier
                                                                        .width((140 * zoomLevel).dp)
                                                                        .height((35 * zoomLevel).dp)
                                                                ) {
                                                                    Box(contentAlignment = Alignment.Center) {
                                                                        Text("||||||||||||||||||||||", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                                                    }
                                                                }
                                                                Text(substituteVariables(obj.barcodeContent), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                                            }
                                                        }
                                                        ReceiptObjectType.VARIABLE -> {
                                                            Text(
                                                                text = defaultVariables[obj.variableKey] ?: obj.variableKey,
                                                                fontSize = (13 * zoomLevel).sp,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFamily = FontFamily.Monospace,
                                                                color = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                        }
                                                        ReceiptObjectType.BLANK_SPACE -> {
                                                            Spacer(modifier = Modifier.height((12 * obj.blankLines * zoomLevel).dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Divider(modifier = Modifier.padding(vertical = 8.dp), color = Color.LightGray)
                                    Text("- - - - - - - - CUT HERE - - - - - - - -", fontSize = 10.sp, color = Color.Gray, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // TAB 1: Template Market & Preset Selection
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Pre-made Receipt Templates", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Choose a template to immediately load into the WYSIWYG canvas.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        sampleTemplates.forEach { tpl ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(tpl.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                            Text("Category: ${tpl.category} | ${tpl.objects.size} Elements", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Badge { Text("${tpl.paperWidthMm}mm") }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Button(
                                        onClick = {
                                            pushUndoState()
                                            paperWidthMm = tpl.paperWidthMm
                                            objects.clear()
                                            objects.addAll(tpl.objects.map { it.copy(id = UUID.randomUUID().toString()) })
                                            selectedTab = 0
                                            scope.launch { snackbarHostState.showSnackbar("Loaded '${tpl.name}' template into Canvas!") }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Input, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("LOAD TEMPLATE TO CANVAS")
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // TAB 2: Dynamic Variable Manager
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Variable Manager", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Values specified here automatically replace tags like {{STORE}}, {{DATE}}, {{TOTAL}} across all canvas elements.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        defaultVariables.keys.toList().forEach { key ->
                            var valText by remember { mutableStateOf(defaultVariables[key] ?: "") }
                            OutlinedTextField(
                                value = valText,
                                onValueChange = {
                                    valText = it
                                    defaultVariables[key] = it
                                },
                                label = { Text(key, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                3 -> {
                    // TAB 3: JSON Import / Export Code View
                    val jsonCode = remember(objects.size, paperWidthMm) { exportToJson() }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("JSON Layout Schema", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Button(onClick = {
                                clipboardManager.setText(AnnotatedString(jsonCode))
                                scope.launch { snackbarHostState.showSnackbar("JSON copied to clipboard!") }
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy JSON")
                            }
                        }

                        OutlinedTextField(
                            value = jsonCode,
                            onValueChange = { newJson ->
                                if (importFromJson(newJson)) {
                                    scope.launch { snackbarHostState.showSnackbar("JSON updated canvas successfully!") }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(350.dp),
                            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        )
                    }
                }
            }
        }
    }

    // Add Object Bottom Sheet / Dialog
    if (showAddObjectBottomSheet) {
        AlertDialog(
            onDismissRequest = { showAddObjectBottomSheet = false },
            title = { Text("Add Object to Canvas", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReceiptObjectType.values().forEach { type ->
                        Card(
                            onClick = {
                                pushUndoState()
                                val newObj = when (type) {
                                    ReceiptObjectType.HEADER -> ReceiptObject(type = type, text = "TOKO REJEKI UTAMA", isBold = true)
                                    ReceiptObjectType.TEXT -> ReceiptObject(type = type, text = "New Text Line")
                                    ReceiptObjectType.DIVIDER -> ReceiptObject(type = type, dividerChar = "=")
                                    ReceiptObjectType.ITEMS_TABLE -> ReceiptObject(type = type, text = "1x Item Name     Rp 15.000")
                                    ReceiptObjectType.QR_CODE -> ReceiptObject(type = type, qrContent = "https://qr.lokal")
                                    ReceiptObjectType.BARCODE -> ReceiptObject(type = type, barcodeContent = "123456789012")
                                    ReceiptObjectType.VARIABLE -> ReceiptObject(type = type, variableKey = "{{STORE}}")
                                    ReceiptObjectType.FOOTER -> ReceiptObject(type = type, text = "Terima Kasih!")
                                    ReceiptObjectType.BLANK_SPACE -> ReceiptObject(type = type, blankLines = 1)
                                }
                                objects.add(newObj)
                                showAddObjectBottomSheet = false
                                selectedObject = newObj
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (type) {
                                        ReceiptObjectType.HEADER -> Icons.Default.Title
                                        ReceiptObjectType.TEXT -> Icons.Default.TextFields
                                        ReceiptObjectType.DIVIDER -> Icons.Default.HorizontalRule
                                        ReceiptObjectType.ITEMS_TABLE -> Icons.Default.TableChart
                                        ReceiptObjectType.QR_CODE -> Icons.Default.QrCode
                                        ReceiptObjectType.BARCODE -> Icons.Default.BarChart
                                        ReceiptObjectType.VARIABLE -> Icons.Default.Code
                                        ReceiptObjectType.FOOTER -> Icons.Default.ShortText
                                        ReceiptObjectType.BLANK_SPACE -> Icons.Default.SpaceBar
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(type.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("Insert ${type.name.lowercase()} object", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddObjectBottomSheet = false }) { Text("Cancel") }
            }
        )
    }

    // Edit Object Dialog
    if (editingObjectDialog != null) {
        val target = editingObjectDialog!!
        var textVal by remember { mutableStateOf(target.text) }
        var alignVal by remember { mutableStateOf(target.alignment) }
        var boldVal by remember { mutableStateOf(target.isBold) }
        var divCharVal by remember { mutableStateOf(target.dividerChar) }

        AlertDialog(
            onDismissRequest = { editingObjectDialog = null },
            title = { Text("Edit ${target.type.name} Object", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (target.type == ReceiptObjectType.DIVIDER) {
                        OutlinedTextField(
                            value = divCharVal,
                            onValueChange = { divCharVal = it },
                            label = { Text("Divider Character") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (target.type == ReceiptObjectType.QR_CODE) {
                        OutlinedTextField(
                            value = target.qrContent,
                            onValueChange = { target.qrContent = it },
                            label = { Text("QR Code Data") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (target.type == ReceiptObjectType.BARCODE) {
                        OutlinedTextField(
                            value = target.barcodeContent,
                            onValueChange = { target.barcodeContent = it },
                            label = { Text("Barcode Number") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = textVal,
                            onValueChange = { textVal = it },
                            label = { Text("Text Content") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = alignVal == EscAlignment.LEFT,
                            onClick = { alignVal = EscAlignment.LEFT },
                            label = { Text("Left") }
                        )
                        FilterChip(
                            selected = alignVal == EscAlignment.CENTER,
                            onClick = { alignVal = EscAlignment.CENTER },
                            label = { Text("Center") }
                        )
                        FilterChip(
                            selected = alignVal == EscAlignment.RIGHT,
                            onClick = { alignVal = EscAlignment.RIGHT },
                            label = { Text("Right") }
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = boldVal, onCheckedChange = { boldVal = it })
                        Text("Bold Font Style")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    pushUndoState()
                    target.text = textVal
                    target.alignment = alignVal
                    target.isBold = boldVal
                    target.dividerChar = divCharVal
                    editingObjectDialog = null
                }) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingObjectDialog = null }) { Text("Cancel") }
            }
        )
    }
}
