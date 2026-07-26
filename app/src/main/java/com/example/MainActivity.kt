package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.PrinterPreferences
import com.example.firebase.FirebaseAuthService
import com.example.firebase.FirestoreService
import com.example.printer.BluetoothPrinterManager
import com.example.printer.PrinterService
import com.example.printer.UsbPrinterManager
import com.example.ui.screens.*
import com.example.ui.theme.RayaThermerTheme

class MainActivity : ComponentActivity() {

    private lateinit var bluetoothManager: BluetoothPrinterManager
    private lateinit var usbManager: UsbPrinterManager
    private lateinit var preferences: PrinterPreferences
    private lateinit var authService: FirebaseAuthService
    private lateinit var firestoreService: FirestoreService
    private lateinit var printerService: PrinterService

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        bluetoothManager = BluetoothPrinterManager(applicationContext)
        usbManager = UsbPrinterManager(applicationContext)
        preferences = PrinterPreferences(applicationContext)
        authService = FirebaseAuthService()
        firestoreService = FirestoreService()

        printerService = PrinterService(
            context = applicationContext,
            bluetoothManager = bluetoothManager,
            usbManager = usbManager,
            preferences = preferences,
            authService = authService,
            firestoreService = firestoreService
        )

        checkAndRequestPermissions()

        setContent {
            RayaThermerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()

                    NavHost(
                        navController = navController,
                        startDestination = "dashboard"
                    ) {
                        composable("login") {
                            LoginScreen(
                                authService = authService,
                                onLoginSuccess = {
                                    navController.navigate("dashboard") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable("dashboard") {
                            DashboardScreen(
                                printerService = printerService,
                                authService = authService,
                                onNavigate = { route ->
                                    navController.navigate(route)
                                }
                            )
                        }

                        composable("bluetooth") {
                            BluetoothScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("usb") {
                            UsbScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("receipt") {
                            PrintReceiptScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("receipt_designer") {
                            ReceiptDesignerScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("print_text") {
                            PrintTextScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("qr") {
                            PrintQrScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("barcode") {
                            PrintBarcodeScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("image_logo") {
                            ImagePrintScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("history") {
                            HistoryScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                printerService = printerService,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

        if (permissionsToRequest.isNotEmpty()) {
            requestPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        bluetoothManager.cleanup()
        usbManager.cleanup()
    }
}
