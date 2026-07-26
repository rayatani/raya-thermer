package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.printer.Alignment as EscAlignment
import com.example.printer.EscPosBuilder
import com.example.printer.PrinterService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReceiptItem(
    val name: String,
    val qty: Int,
    val price: Double
) {
    val total: Double get() = qty * price
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintReceiptScreen(
    printerService: PrinterService,
    onBack: () -> Unit
) {
    var storeName by remember { mutableStateOf("RAYA THERMER STORE") }
    var address by remember { mutableStateOf("Jl. Utama No. 88, Jakarta") }
    var phone by remember { mutableStateOf("+62 812-3456-7890") }
    var cashier by remember { mutableStateOf("Cashier #1") }
    var invoiceNumber by remember { mutableStateOf("INV-${System.currentTimeMillis() % 1000000}") }
    var thankYouNote by remember { mutableStateOf("Thank you for shopping with us!") }

    var discountPercent by remember { mutableStateOf("0") }
    var taxPercent by remember { mutableStateOf("10") }
    var paymentAmount by remember { mutableStateOf("150000") }

    var isBoldHeader by remember { mutableStateOf(true) }
    var isUnderlineHeader by remember { mutableStateOf(false) }
    var isDoubleWidthHeader by remember { mutableStateOf(false) }
    var isDoubleHeightHeader by remember { mutableStateOf(false) }
    var isInverseHeader by remember { mutableStateOf(false) }

    val items = remember {
        mutableStateListOf(
            ReceiptItem("Thermal Paper 58mm", 3, 15000.0),
            ReceiptItem("POS Terminal Mount", 1, 75000.0),
            ReceiptItem("ESC/POS Cable OTG", 2, 12000.0)
        )
    }

    var showAddItemDialog by remember { mutableStateOf(false) }
    var newItemName by remember { mutableStateOf("") }
    var newItemQty by remember { mutableStateOf("1") }
    var newItemPrice by remember { mutableStateOf("10000") }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val subtotal = items.sumOf { it.total }
    val discVal = (subtotal * (discountPercent.toDoubleOrNull() ?: 0.0) / 100.0)
    val taxVal = ((subtotal - discVal) * (taxPercent.toDoubleOrNull() ?: 0.0) / 100.0)
    val grandTotal = subtotal - discVal + taxVal
    val payVal = paymentAmount.toDoubleOrNull() ?: grandTotal
    val change = (payVal - grandTotal).coerceAtLeast(0.0)

    val activeState by printerService.activePrinterState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Print Receipt", fontWeight = FontWeight.Bold) },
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
            // Live Preview Paper Sheet
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receipt_preview_card"),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFBFBFA)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("RECEIPT PREVIEW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = storeName,
                            fontWeight = if (isBoldHeader) FontWeight.Bold else FontWeight.Normal,
                            fontSize = if (isDoubleWidthHeader || isDoubleHeightHeader) 20.sp else 16.sp,
                            color = Color.Black
                        )
                        Text(text = address, fontSize = 12.sp, color = Color.DarkGray)
                        Text(text = phone, fontSize = 12.sp, color = Color.DarkGray)
                        Text(text = "--------------------------------", fontSize = 12.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Inv: $invoiceNumber", fontSize = 11.sp, color = Color.Black, fontFamily = FontFamily.Monospace)
                            Text("Cashier: $cashier", fontSize = 11.sp, color = Color.Black, fontFamily = FontFamily.Monospace)
                        }
                        Text(text = "--------------------------------", fontSize = 12.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)

                        items.forEach { item ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.qty}x ${item.name}", fontSize = 11.sp, color = Color.Black, modifier = Modifier.weight(1f))
                                Text("Rp${String.format("%,.0f", item.total)}", fontSize = 11.sp, color = Color.Black, fontFamily = FontFamily.Monospace)
                            }
                        }

                        Text(text = "--------------------------------", fontSize = 12.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal:", fontSize = 11.sp, color = Color.Black)
                            Text("Rp${String.format("%,.0f", subtotal)}", fontSize = 11.sp, color = Color.Black, fontFamily = FontFamily.Monospace)
                        }
                        if (discVal > 0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Discount (${discountPercent}%):", fontSize = 11.sp, color = Color.DarkGray)
                                Text("-Rp${String.format("%,.0f", discVal)}", fontSize = 11.sp, color = Color.DarkGray, fontFamily = FontFamily.Monospace)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tax (${taxPercent}%):", fontSize = 11.sp, color = Color.DarkGray)
                            Text("Rp${String.format("%,.0f", taxVal)}", fontSize = 11.sp, color = Color.DarkGray, fontFamily = FontFamily.Monospace)
                        }
                        Text(text = "================================", fontSize = 12.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("GRAND TOTAL:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.Black)
                            Text("Rp${String.format("%,.0f", grandTotal)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.Black, fontFamily = FontFamily.Monospace)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Payment:", fontSize = 11.sp, color = Color.Black)
                            Text("Rp${String.format("%,.0f", payVal)}", fontSize = 11.sp, color = Color.Black, fontFamily = FontFamily.Monospace)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Change:", fontSize = 11.sp, color = Color.Black)
                            Text("Rp${String.format("%,.0f", change)}", fontSize = 11.sp, color = Color.Black, fontFamily = FontFamily.Monospace)
                        }
                        Text(text = "--------------------------------", fontSize = 12.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
                        Text(thankYouNote, fontSize = 11.sp, color = Color.DarkGray)
                    }
                }
            }

            // Print Action Trigger
            item {
                Button(
                    onClick = {
                        scope.launch {
                            val prefs = printerService.preferences.settingsFlow.first()
                            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                            val now = dateFormat.format(Date())

                            val builder = EscPosBuilder(charsPerLine = prefs.charsPerLine)
                            builder.reset()
                                .printTextFormatted(
                                    text = storeName,
                                    alignment = EscAlignment.CENTER,
                                    bold = isBoldHeader,
                                    underline = isUnderlineHeader,
                                    doubleWidth = isDoubleWidthHeader,
                                    doubleHeight = isDoubleHeightHeader,
                                    reverse = isInverseHeader
                                )
                                .setAlignment(EscAlignment.CENTER)
                                .printText(address)
                                .printText(phone)
                                .printLineDivider()
                                .printRow("Invoice:", invoiceNumber)
                                .printRow("Date:", now)
                                .printRow("Cashier:", cashier)
                                .printLineDivider()

                            items.forEach { item ->
                                builder.print3ColumnRow(
                                    col1 = item.name,
                                    col2 = "${item.qty}x",
                                    col3 = "Rp${String.format("%,.0f", item.total)}"
                                )
                            }

                            builder.printLineDivider()
                                .printRow("Subtotal:", "Rp${String.format("%,.0f", subtotal)}")
                            if (discVal > 0) {
                                builder.printRow("Discount (${discountPercent}%):", "-Rp${String.format("%,.0f", discVal)}")
                            }
                            builder.printRow("Tax (${taxPercent}%):", "Rp${String.format("%,.0f", taxVal)}")
                                .printDoubleLineDivider()
                                .printTextFormatted("GRAND TOTAL: Rp${String.format("%,.0f", grandTotal)}", bold = true)
                                .printRow("Payment:", "Rp${String.format("%,.0f", payVal)}")
                                .printRow("Change:", "Rp${String.format("%,.0f", change)}")
                                .printLineDivider()
                                .printTextFormatted(thankYouNote, alignment = EscAlignment.CENTER)

                            if (prefs.cashDrawer) builder.openCashDrawer()
                            if (prefs.autoCut) builder.autoCut()

                            val res = printerService.printBytes("Receipt #$invoiceNumber", builder.build(), "Receipt for $storeName - Grand Total: Rp${String.format("%,.0f", grandTotal)}")
                            if (res.isSuccess) {
                                snackbarHostState.showSnackbar("Printing Success!")
                            } else {
                                val err = res.exceptionOrNull()?.localizedMessage ?: "Print Failed"
                                snackbarHostState.showSnackbar("Error: $err")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("print_receipt_action_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(Icons.Default.Print, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PRINT RECEIPT NOW", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            // Styling Toggles
            item {
                Text("Text Formatting Options", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = isBoldHeader, onClick = { isBoldHeader = !isBoldHeader }, label = { Text("Bold") })
                    FilterChip(selected = isUnderlineHeader, onClick = { isUnderlineHeader = !isUnderlineHeader }, label = { Text("Underline") })
                    FilterChip(selected = isDoubleWidthHeader, onClick = { isDoubleWidthHeader = !isDoubleWidthHeader }, label = { Text("Double Width") })
                    FilterChip(selected = isInverseHeader, onClick = { isInverseHeader = !isInverseHeader }, label = { Text("Inverse") })
                }
            }

            // Receipt Details Form
            item {
                Text("Store & Receipt Details", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Store Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Store Address") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cashier, onValueChange = { cashier = it }, label = { Text("Cashier") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = invoiceNumber, onValueChange = { invoiceNumber = it }, label = { Text("Invoice No.") }, modifier = Modifier.weight(1f))
                }
            }

            // Items List
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Receipt Items (${items.size})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Button(
                        onClick = { showAddItemDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("Add Item")
                    }
                }
            }

            itemsIndexed(items) { index, item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("${item.qty} x Rp${String.format("%,.0f", item.price)} = Rp${String.format("%,.0f", item.total)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { items.removeAt(index) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Amounts / Totals Form
            item {
                Text("Totals & Payment", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discountPercent,
                        onValueChange = { discountPercent = it },
                        label = { Text("Discount %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = taxPercent,
                        onValueChange = { taxPercent = it },
                        label = { Text("Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = paymentAmount,
                    onValueChange = { paymentAmount = it },
                    label = { Text("Payment Cash Received (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showAddItemDialog) {
        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            title = { Text("Add Receipt Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = newItemName, onValueChange = { newItemName = it }, label = { Text("Item Name") })
                    OutlinedTextField(value = newItemQty, onValueChange = { newItemQty = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = newItemPrice, onValueChange = { newItemPrice = it }, label = { Text("Unit Price (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            },
            confirmButton = {
                Button(onClick = {
                    val q = newItemQty.toIntOrNull() ?: 1
                    val p = newItemPrice.toDoubleOrNull() ?: 0.0
                    if (newItemName.isNotBlank()) {
                        items.add(ReceiptItem(newItemName, q, p))
                        newItemName = ""
                        newItemQty = "1"
                        newItemPrice = "10000"
                        showAddItemDialog = false
                    }
                }) {
                    Text("ADD")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddItemDialog = false }) {
                    Text("CANCEL")
                }
            }
        )
    }
}
