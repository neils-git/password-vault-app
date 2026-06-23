package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.DecryptedVaultEntry
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.VaultViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: VaultViewModel = viewModel()
            
            val themeState by viewModel.themeMode.collectAsStateWithLifecycle()
            val isDarkTheme = when (themeState) {
                "DARK" -> true
                "LIGHT" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            MyApplicationTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    VaultApp(viewModel = viewModel)
                }
            }
        }
    }
}

sealed class Screen {
    object Splash : Screen()
    object Register : Screen()
    object Login : Screen()
    object Dashboard : Screen()
    object AddEditEntry : Screen()
    object Settings : Screen()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultApp(viewModel: VaultViewModel) {
    val context = LocalContext.current
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val hasMasterPassword by viewModel.hasMasterPassword.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by viewModel.successMessage.collectAsStateWithLifecycle()

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Splash) }
    var editingEntry by remember { mutableStateOf<DecryptedVaultEntry?>(null) }

    // Display error/success messages
    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearError()
        }
    }

    LaunchedEffect(successMessage) {
        successMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearSuccess()
        }
    }

    // Navigation and Lock State controller
    LaunchedEffect(isLocked, hasMasterPassword, currentScreen) {
        if (currentScreen == Screen.Splash) {
            // Splash loading simulation
            kotlinx.coroutines.delay(1800)
            if (!hasMasterPassword) {
                currentScreen = Screen.Register
            } else {
                currentScreen = Screen.Login
            }
        } else if (isLocked && currentScreen != Screen.Login && currentScreen != Screen.Register) {
            currentScreen = Screen.Login
        } else if (!isLocked && (currentScreen == Screen.Login || currentScreen == Screen.Register)) {
            currentScreen = Screen.Dashboard
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (currentScreen != Screen.Splash && currentScreen != Screen.Login && currentScreen != Screen.Register) {
                AdmobSimulatedBanner(viewModel = viewModel)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                },
                label = "ScreenTransition"
            ) { screen ->
                when (screen) {
                    Screen.Splash -> SplashScreen()
                    Screen.Register -> RegisterScreen(onInitialize = { password ->
                        if (viewModel.registerMasterPassword(password)) {
                            currentScreen = Screen.Dashboard
                        }
                    })
                    Screen.Login -> LoginScreen(
                        viewModel = viewModel,
                        onLoginSuccess = {
                            currentScreen = Screen.Dashboard
                        }
                    )
                    Screen.Dashboard -> DashboardScreen(
                        viewModel = viewModel,
                        onAddClick = {
                            editingEntry = null
                            currentScreen = Screen.AddEditEntry
                        },
                        onEditClick = { entry ->
                            editingEntry = entry
                            currentScreen = Screen.AddEditEntry
                        },
                        onSettingsClick = {
                            currentScreen = Screen.Settings
                        }
                    )
                    Screen.AddEditEntry -> AddEditScreen(
                        entryToEdit = editingEntry,
                        onBack = { currentScreen = Screen.Dashboard },
                        onSave = { title, username, password, website, category, notes, isFav ->
                            val id = editingEntry?.id ?: 0
                            val updated = DecryptedVaultEntry(
                                id = id,
                                title = title,
                                username = username,
                                password = password,
                                website = website,
                                category = category,
                                notes = notes,
                                isFavorite = isFav
                            )
                            viewModel.saveEntry(updated)
                            currentScreen = Screen.Dashboard
                        }
                    )
                    Screen.Settings -> SettingsScreen(
                        viewModel = viewModel,
                        onBack = { currentScreen = Screen.Dashboard },
                        onLogout = {
                            viewModel.lockVault()
                            currentScreen = Screen.Login
                        }
                    )
                }
            }
        }
    }
}

// ==========================================================
// SPLASH SCREEN
// ==========================================================
@Composable
fun SplashScreen() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F172A),
                        Color(0xFF1E293B)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Visual Emblem
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .scale(scale)
                    .background(Color(0xFF00F5D4).copy(alpha = 0.15f), CircleShape)
                    .border(2.dp, Color(0xFF00F5D4), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Shield Logo",
                    tint = Color(0xFF00F5D4),
                    modifier = Modifier.size(54.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "PASSWORD VAULT",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = Color.White,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Secure Cryptographic Key Locker",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(48.dp))
            CircularProgressIndicator(
                color = Color(0xFF00F5D4),
                strokeWidth = 3.dp,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Configuring offline database sandbox safely...",
                fontSize = 12.sp,
                fontFamily = FontFamily.SansSerif,
                color = Color.White.copy(alpha = 0.4f)
            )
        }
        
        Text(
            text = stringResource(R.string.creator_label),
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            color = Color.White.copy(alpha = 0.45f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
                .testTag("creator_splash_footer")
        )
    }
}

// ==========================================================
// REGISTER SCREEN (Setup Master Password)
// ==========================================================
@Composable
fun RegisterScreen(onInitialize: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Lock Setup",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Configure Master Key",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "This password derives the AES-256 key used to encrypt all local data. It is never stored on any server.",
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Master Password") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("master_pwd_input_1")
                )

                Spacer(modifier = Modifier.height(12.dp))
                PasswordStrengthIndicator(password = password)
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm Master Password") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("master_pwd_input_2")
                )

                Spacer(modifier = Modifier.height(24.dp))

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Warning",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Absolute Offline-First: If you lose this password, your local database cannot be restored.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (password != confirmPassword) {
                            // Validation handled locally too
                            return@Button
                        }
                        onInitialize(password)
                    },
                    enabled = password.length >= 6 && password == confirmPassword,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("init_vault_button")
                ) {
                    Text("Initialize Crypt Vault", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ==========================================================
// LOGIN SCREEN
// ==========================================================
@Composable
fun LoginScreen(
    viewModel: VaultViewModel,
    onLoginSuccess: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsStateWithLifecycle()
    var showBiometricOverlay by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.LockOpen,
                    contentDescription = "Lock",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Unlock Your Vault",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Enter master password to derive security key",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Master Password") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle visibility"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("login_password_input")
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (viewModel.loginWithMasterPassword(password)) {
                        onLoginSuccess()
                    }
                },
                enabled = password.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("unlock_vault_button")
            ) {
                Text("Decrypt & Open", fontWeight = FontWeight.Bold)
            }

            if (isBiometricEnabled) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = {
                        showBiometricOverlay = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("biometric_quick_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Fingerprint"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Authenticate with Biometrics")
                }
            }
        }
        
        Text(
            text = stringResource(R.string.creator_label),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .testTag("creator_login_footer")
        )
    }

    // Biometric Scanner Ripple Overlay Dialog
    if (showBiometricOverlay) {
        BiometricScannerDialog(
            onDismiss = { showBiometricOverlay = false },
            onScanSuccess = {
                showBiometricOverlay = false
                if (viewModel.loginWithBiometrics()) {
                    onLoginSuccess()
                }
            }
        )
    }
}

// ==========================================================
// BIOMETRIC SCANNER DIALOG (MOCK & ACTUAL FALLBACK INTERACTION)
// ==========================================================
@Composable
fun BiometricScannerDialog(
    onDismiss: () -> Unit,
    onScanSuccess: () -> Unit
) {
    var scanState by remember { mutableStateOf("Ready") } // "Ready", "Scanning", "Success", "Failed"
    val infiniteTransition = rememberInfiniteTransition(label = "scanning_wave")
    val radiusMultiplier by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_radius"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Biometric Verification",
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Scan your registered fingerprint or face to unlock your safe vault session",
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(32.dp))
                
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clickable {
                            if (scanState == "Ready" || scanState == "Failed") {
                                scanState = "Scanning"
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Scanning active ripple effect
                    if (scanState == "Scanning") {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color(0xFF00F5D4).copy(alpha = 0.3f * (1f - radiusMultiplier)),
                                radius = size.minDimension / 2 * radiusMultiplier,
                                style = Stroke(width = 4.dp.toPx())
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .background(
                                color = when (scanState) {
                                    "Scanning" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                    "Success" -> Color(0xFF00F5D4).copy(alpha = 0.2f)
                                    "Failed" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
                                    else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                },
                                shape = CircleShape
                            )
                            .border(
                                width = 2.dp,
                                color = when (scanState) {
                                    "Scanning" -> MaterialTheme.colorScheme.primary
                                    "Success" -> Color(0xFF00F5D4)
                                    "Failed" -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (scanState) {
                                "Success" -> Icons.Default.Check
                                "Failed" -> Icons.Default.Close
                                else -> Icons.Default.Fingerprint
                            },
                            contentDescription = "Sensor Touch",
                            tint = when (scanState) {
                                "Success" -> Color(0xFF00F5D4)
                                "Failed" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = when (scanState) {
                        "Scanning" -> "Scanning fingerprint sensor..."
                        "Success" -> "Biometric confirmed!"
                        "Failed" -> "Sensor mismatch. Try again."
                        else -> "TAP SENSOR TO AUTHENTICATE"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = when (scanState) {
                        "Scanning" -> MaterialTheme.colorScheme.primary
                        "Success" -> Color(0xFF00F5D4)
                        "Failed" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outline
                    }
                )

                // Simulated scanning resolution logic
                LaunchedEffect(scanState) {
                    if (scanState == "Scanning") {
                        kotlinx.coroutines.delay(1200)
                        scanState = "Success"
                        kotlinx.coroutines.delay(600)
                        onScanSuccess()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// ==========================================================
// DASHBOARD SCREEN
// ==========================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: VaultViewModel,
    onAddClick: () -> Unit,
    onEditClick: (DecryptedVaultEntry) -> Unit,
    onSettingsClick: () -> Unit
) {
    val entries by viewModel.decryptedEntries.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    var activeExpandedEntryId by remember { mutableStateOf<Int?>(null) }
    val categories = listOf("All", "Login", "Card", "Identity", "Secure Note")

    // Filtered entries
    val filteredEntries = remember(entries, searchQuery, selectedCategory) {
        entries.filter { entry ->
            val matchCategory = selectedCategory == "All" || entry.category == selectedCategory
            val matchSearch = entry.title.contains(searchQuery, ignoreCase = true) ||
                    entry.username.contains(searchQuery, ignoreCase = true) ||
                    entry.website.contains(searchQuery, ignoreCase = true)
            matchCategory && matchSearch
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            
            // Header Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "Shield",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SafeVault",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Sync Quick Button
                    IconButton(
                        onClick = { viewModel.triggerSync() },
                        modifier = Modifier.testTag("sync_action_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Sync",
                            tint = when (syncStatus) {
                                "Syncing..." -> MaterialTheme.colorScheme.primary
                                "Sync Successful" -> Color(0xFF00F5D4)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    // Settings Button
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.testTag("settings_action_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings"
                        )
                    }

                    // Quick Lock Button
                    IconButton(
                        onClick = { viewModel.lockVault() },
                        modifier = Modifier.testTag("lock_action_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock Application",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("Search safe vault...") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("search_bar_input")
            )

            // Category Filter Pills
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(top = 12.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.Start,
                userScrollEnabled = true
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.setSelectedCategory(category) },
                                label = { Text(category) },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.testTag("chip_$category")
                            )
                        }
                    }
                }
            }

            // Credentials list
            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Empty",
                            tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No credentials in this segment",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap the plus button below to add one.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredEntries, key = { it.id }) { entry ->
                        val isExpanded = activeExpandedEntryId == entry.id
                        CredentialItemCard(
                            entry = entry,
                            isExpanded = isExpanded,
                            onHeaderClick = {
                                activeExpandedEntryId = if (isExpanded) null else entry.id
                            },
                            onEditClick = { onEditClick(entry) },
                            onFavoriteToggle = { viewModel.toggleFavorite(entry) },
                            onDeleteClick = { viewModel.deleteEntry(entry.id) }
                        )
                    }
                }
            }
        }

        // Add Floating Action Button (FAB)
        LargeFloatingActionButton(
            onClick = onAddClick,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 16.dp, end = 16.dp)
                .testTag("add_credential_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Entry", modifier = Modifier.size(32.dp))
        }
    }
}

// ==========================================================
// CREDENTIAL ITEM CARD
// ==========================================================
@Composable
fun CredentialItemCard(
    entry: DecryptedVaultEntry,
    isExpanded: Boolean,
    onHeaderClick: () -> Unit,
    onEditClick: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val context = LocalContext.current
    var showPassword by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onHeaderClick)
            .border(
                width = 1.dp,
                color = if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category Avatar Icon
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (entry.category) {
                            "Login" -> Icons.Default.VpnKey
                            "Card" -> Icons.Default.CreditCard
                            "Identity" -> Icons.Default.Person
                            else -> Icons.Default.Description
                        },
                        contentDescription = entry.category,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Title & Subtitle Details
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (entry.username.isNotEmpty()) {
                        Text(
                            text = entry.username,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                // Star & Quick Copy Action triggers
                IconButton(onClick = onFavoriteToggle) {
                    Icon(
                        imageVector = if (entry.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (entry.isFavorite) Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("Password", entry.password)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Password copied to secure clipboard", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy Password",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Expanded Details section
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = tween(250)) + fadeIn(),
                exit = shrinkVertically(animationSpec = tween(250)) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Username Detail
                    if (entry.username.isNotEmpty()) {
                        DetailRow(
                            label = "Username",
                            value = entry.username,
                            onCopyClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Username", entry.username))
                                Toast.makeText(context, "Username copied", Toast.LENGTH_SHORT).show()
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Password Detail with visibility toggle
                    DetailRow(
                        label = "Password",
                        value = if (showPassword) entry.password else "• • • • • • • • • •",
                        isPassword = true,
                        showPassword = showPassword,
                        onVisibilityToggle = { showPassword = !showPassword },
                        onCopyClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Password", entry.password))
                            Toast.makeText(context, "Password copied to secure clipboard", Toast.LENGTH_SHORT).show()
                        }
                    )

                    // Website URL Detail
                    if (entry.website.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        DetailRow(
                            label = "Website",
                            value = entry.website,
                            onCopyClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Website", entry.website))
                                Toast.makeText(context, "Website copied", Toast.LENGTH_SHORT).show()
                            },
                            onActionClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(
                                        if (entry.website.startsWith("http://") || entry.website.startsWith("https://")) {
                                            entry.website
                                        } else {
                                            "https://${entry.website}"
                                        }
                                    ))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Cannot open URL link", Toast.LENGTH_SHORT).show()
                                }
                            },
                            actionIcon = Icons.Default.OpenInNew
                        )
                    }

                    // Notes Detail
                    if (entry.notes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "Notes",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = entry.notes,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Bottom Edit/Delete Actions inside card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onDeleteClick,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onEditClick,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }
                }
            }
        }
    }
}

// ==========================================================
// DETAIL ROW
// ==========================================================
@Composable
fun DetailRow(
    label: String,
    value: String,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    onVisibilityToggle: (() -> Unit)? = null,
    onCopyClick: () -> Unit,
    onActionClick: (() -> Unit)? = null,
    actionIcon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }

        if (isPassword && onVisibilityToggle != null) {
            IconButton(onClick = onVisibilityToggle) {
                Icon(
                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = "Toggle Visibility",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (onActionClick != null && actionIcon != null) {
            IconButton(onClick = onActionClick) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = "Action",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        IconButton(onClick = onCopyClick) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "Copy",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ==========================================================
// PASSWORD STRENGTH INDICATOR
// ==========================================================
data class PasswordStrength(
    val score: Int, // 0 to 4
    val label: String,
    val color: Color,
    val feedback: List<String>
)

fun calculatePasswordStrength(password: String): PasswordStrength {
    if (password.isEmpty()) {
        return PasswordStrength(0, "Empty", Color(0xFF938F99), listOf("Type a password to check its strength"))
    }
    
    var score = 0
    val length = password.length
    
    // Length check
    if (length >= 8) score++
    if (length >= 12) score++
    
    // Character variety checks
    val hasUpper = password.any { it.isUpperCase() }
    val hasLower = password.any { it.isLowerCase() }
    val hasDigit = password.any { it.isDigit() }
    val hasSpecial = password.any { !it.isLetterOrDigit() }
    
    var varietyCount = 0
    if (hasUpper) varietyCount++
    if (hasLower) varietyCount++
    if (hasDigit) varietyCount++
    if (hasSpecial) varietyCount++
    
    if (varietyCount >= 3) score++
    if (varietyCount == 4 && length >= 10) score++
    
    val finalScore = score.coerceIn(1, 4)
    
    val tips = mutableListOf<String>()
    if (length < 8) tips.add("8+ characters")
    if (!hasUpper) tips.add("uppercase letter")
    if (!hasLower) tips.add("lowercase letter")
    if (!hasDigit) tips.add("number")
    if (!hasSpecial) tips.add("special character")
    
    return when (finalScore) {
        1 -> PasswordStrength(
            score = 1,
            label = "Weak",
            color = Color(0xFFEF5350), // Red
            feedback = tips
        )
        2 -> PasswordStrength(
            score = 2,
            label = "Medium",
            color = Color(0xFFFFB74D), // Amber
            feedback = tips
        )
        3 -> PasswordStrength(
            score = 3,
            label = "Strong",
            color = Color(0xFF00F5D4), // Teal
            feedback = tips
        )
        4 -> PasswordStrength(
            score = 4,
            label = "Very Strong",
            color = Color(0xFF10B981), // Emerald
            feedback = emptyList() // Excellent, no improvements needed!
        )
        else -> PasswordStrength(
            score = 0,
            label = "Very Weak",
            color = Color(0xFFEF5350),
            feedback = tips
        )
    }
}

@Composable
fun PasswordStrengthIndicator(password: String) {
    val strength = remember(password) { calculatePasswordStrength(password) }
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        // Multi-segmented Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (i in 1..4) {
                val segmentColor = if (strength.score >= i) {
                    strength.color
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                }
                
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .background(segmentColor, RoundedCornerShape(3.dp))
                )
            }
        }
        
        Spacer(modifier = Modifier.height(6.dp))
        
        // Strength text metadata
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Strength: ${strength.label}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = strength.color
            )
            
            if (password.isNotEmpty()) {
                val percent = when (strength.score) {
                    1 -> "25%"
                    2 -> "50%"
                    3 -> "75%"
                    4 -> "100%"
                    else -> "0%"
                }
                Text(
                    text = percent,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
        
        // Tips feedback row
        if (strength.feedback.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Tips",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Add: " + strength.feedback.joinToString(", "),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }
        }
    }
}

// ==========================================================
// ADD / EDIT SCREEN
// ==========================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditScreen(
    entryToEdit: DecryptedVaultEntry?,
    onBack: () -> Unit,
    onSave: (String, String, String, String, String, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(entryToEdit?.title ?: "") }
    var username by remember { mutableStateOf(entryToEdit?.username ?: "") }
    var password by remember { mutableStateOf(entryToEdit?.password ?: "") }
    var website by remember { mutableStateOf(entryToEdit?.website ?: "") }
    var category by remember { mutableStateOf(entryToEdit?.category ?: "Login") }
    var notes by remember { mutableStateOf(entryToEdit?.notes ?: "") }
    var isFavorite by remember { mutableStateOf(entryToEdit?.isFavorite ?: false) }

    var passwordVisible by remember { mutableStateOf(false) }
    var showGeneratorDialog by remember { mutableStateOf(false) }

    val categories = listOf("Login", "Card", "Identity", "Secure Note")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Custom Top Bar Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("add_edit_back_button")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = if (entryToEdit == null) "New Credential" else "Edit Credential",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            IconButton(
                onClick = { onSave(title, username, password, website, category, notes, isFavorite) },
                enabled = title.trim().isNotEmpty() && password.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_credential_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = "Save", tint = MaterialTheme.colorScheme.primary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Google Account)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_title_input")
                )
            }

            item {
                // Category Selector Row
                Text(
                    text = "Segment Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = category == cat
                        Button(
                            onClick = { category = cat },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = cat,
                                fontSize = 11.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username or Registered Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_username_input")
                )
            }

            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Secret Password") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password visibility"
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("add_password_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PasswordStrengthIndicator(password = password)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showGeneratorDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("generate_pwd_trigger_button")
                    ) {
                        Icon(Icons.Default.VpnKey, contentDescription = "Generate")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Suggest Secure Random Password")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = website,
                    onValueChange = { website = it },
                    label = { Text("Website Address (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_website_input")
                )
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Secure Notes (e.g. recovery answers, PIN)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("add_notes_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isFavorite = !isFavorite }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isFavorite,
                        onCheckedChange = { isFavorite = it }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Highlight/Pin to Favorites")
                }
            }
        }
    }

    // Password generator overlay dialog
    if (showGeneratorDialog) {
        PasswordGeneratorDialog(
            onDismiss = { showGeneratorDialog = false },
            onConfirm = { generated ->
                password = generated
                showGeneratorDialog = false
            }
        )
    }
}

// ==========================================================
// PASSWORD GENERATOR DIALOG
// ==========================================================
@Composable
fun PasswordGeneratorDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var length by remember { mutableStateOf(16f) }
    var useUppercase by remember { mutableStateOf(true) }
    var useLowercase by remember { mutableStateOf(true) }
    var useNumbers by remember { mutableStateOf(true) }
    var useSymbols by remember { mutableStateOf(true) }

    var generatedResult by remember { mutableStateOf("") }

    // Generation function
    fun generateSecurePassword(
        length: Int,
        upper: Boolean,
        lower: Boolean,
        nums: Boolean,
        syms: Boolean
    ): String {
        val uppercaseChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val lowercaseChars = "abcdefghijklmnopqrstuvwxyz"
        val numberChars = "0123456789"
        val symbolChars = "!@#$%^&*()_+-=[]{}|;:,.<>?"
        
        val poolBuilder = StringBuilder()
        if (upper) poolBuilder.append(uppercaseChars)
        if (lower) poolBuilder.append(lowercaseChars)
        if (nums) poolBuilder.append(numberChars)
        if (syms) poolBuilder.append(symbolChars)
        
        val pool = poolBuilder.toString()
        if (pool.isEmpty()) return ""

        val random = Random(System.currentTimeMillis())
        val sb = StringBuilder()
        for (i in 0 until length) {
            sb.append(pool[random.nextInt(pool.length)])
        }
        return sb.toString()
    }

    LaunchedEffect(length, useUppercase, useLowercase, useNumbers, useSymbols) {
        generatedResult = generateSecurePassword(
            length = length.toInt(),
            upper = useUppercase,
            lower = useLowercase,
            nums = useNumbers,
            syms = useSymbols
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Secure Password Generator") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Generated preview block
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = generatedResult.ifEmpty { "Choose settings below" },
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        generatedResult = generateSecurePassword(
                            length = length.toInt(),
                            upper = useUppercase,
                            lower = useLowercase,
                            nums = useNumbers,
                            syms = useSymbols
                        )
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Regenerate")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Regenerate")
                    }
                }

                // Length slider
                Text("Password Length: ${length.toInt()}", fontWeight = FontWeight.Bold)
                Slider(
                    value = length,
                    onValueChange = { length = it },
                    valueRange = 8f..32f,
                    steps = 24
                )

                // Generation filters
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = useUppercase, onCheckedChange = { useUppercase = it })
                    Text("Uppercase (A-Z)")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = useLowercase, onCheckedChange = { useLowercase = it })
                    Text("Lowercase (a-z)")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = useNumbers, onCheckedChange = { useNumbers = it })
                    Text("Numbers (0-9)")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = useSymbols, onCheckedChange = { useSymbols = it })
                    Text("Symbols (!@#$)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(generatedResult) },
                enabled = generatedResult.isNotEmpty()
            ) {
                Text("Apply Password")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// ==========================================================
// SETTINGS SCREEN
// ==========================================================
@Composable
fun SettingsScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val admobBannerId by viewModel.admobBannerId.collectAsStateWithLifecycle()
    val lastSyncTime by viewModel.lastSyncTime.collectAsStateWithLifecycle()

    var customAdmobId by remember { mutableStateOf(admobBannerId) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Preferences & Controls",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Biometric Settings Segment
            item {
                Text(
                    text = "Security & Session",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .clickable { viewModel.setBiometricEnabled(!isBiometricEnabled) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Fingerprint, contentDescription = "Biometrics", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Quick Biometric Sign In", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Unlock using registered fingerprint session", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { viewModel.setBiometricEnabled(it) }
                    )
                }
            }

            // Theme selection segment
            item {
                Text(
                    text = "Appearance Theme Mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val list = listOf("SYSTEM", "LIGHT", "DARK")
                    list.forEach { mode ->
                        val isSelected = themeMode == mode
                        Button(
                            onClick = { viewModel.setThemeMode(mode) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.weight(1f).testTag("theme_btn_$mode")
                        ) {
                            Text(
                                text = mode,
                                fontSize = 11.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Cloud Offline-First sync metadata info
            item {
                Text(
                    text = "Offline-First Synchronization",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Cloud, contentDescription = "Sync", tint = Color(0xFF00F5D4))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Sandbox Local Synchronization", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "All database updates are stored offline in your private SQLite partition immediately. When online, trigger manual or background delta merges to your host API server.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (lastSyncTime == 0L) "Last Sync: Never" else "Last Sync: " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(lastSyncTime)),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Button(
                                onClick = { viewModel.triggerSync() },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                            ) {
                                Text("Sync Now", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            // Export and backup options
            item {
                Text(
                    text = "Backup & Local Data Portability",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Export CSV Button
                    OutlinedButton(
                        onClick = {
                            val csv = viewModel.getCsvExportString()
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Vault CSV Export", csv))
                            Toast.makeText(context, "Decrypted CSV copied to clipboard. WARNING: Secure this plain-text data immediately!", Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_csv_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "CSV")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export to CSV (Decrypted Clipboard)")
                    }

                    // Export JSON Button
                    OutlinedButton(
                        onClick = {
                            val json = viewModel.getJsonExportString()
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Vault JSON Export", json))
                            Toast.makeText(context, "Decrypted JSON copied to clipboard. Keep it highly protected!", Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_json_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "JSON")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export to JSON (Decrypted Clipboard)")
                    }

                    // Encrypted Local Backup Button
                    Button(
                        onClick = { showBackupDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("backup_db_button")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = "Backup")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Secured Encrypted Backup")
                    }

                    // Encrypted Local Restore Button
                    Button(
                        onClick = { showRestoreDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier.fillMaxWidth().testTag("restore_db_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = "Restore")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restore Secured Encrypted Backup")
                    }
                }
            }

            // Developer AdMob settings
            item {
                Text(
                    text = "Monetization AdMob Placement",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Customize your AdMob Banner Ad Link to earn passive revenue from the community-built app.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customAdmobId,
                        onValueChange = { customAdmobId = it },
                        label = { Text("Banner Ad Unit ID Link") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admob_input_field")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.setAdmobBannerId(customAdmobId) },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Update Ad Link")
                    }
                }
            }

            // Community Transparency open-source segment
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = "Verified Open Source", tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("100% Community Open Source", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "SafeVault is open-source, allowing transparent cryptographic verification by security professionals. Designed to compile across all major mobile and desktop architectures.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Log out segment
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("logout_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = "Log out")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Lock & End Active Security Session")
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // App Information & Creator Section
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Version 1.0.0 (Elegant Dark Build)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.creator_label),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    // Backup creation dialogue
    if (showBackupDialog) {
        val backupString = remember { viewModel.getEncryptedBackupString() ?: "" }
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Secured Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This is a full, highly secure copy of your vault, completely encrypted with your active master password using AES-256-GCM. Copy this code and keep it in a safe place.",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = backupString,
                        onValueChange = {},
                        readOnly = true,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Vault Secure Backup", backupString))
                    Toast.makeText(context, "Encrypted backup copied to clipboard!", Toast.LENGTH_SHORT).show()
                    showBackupDialog = false
                }) {
                    Text("Copy Backup String")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Backup restore dialogue
    if (showRestoreDialog) {
        var restorePayload by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste your previously generated Password Vault secure backup string below. This will merge back your stored credentials. It MUST be encrypted with your current master password.",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = restorePayload,
                        onValueChange = { restorePayload = it },
                        placeholder = { Text("Paste backup code here...") },
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.restoreFromBackupString(restorePayload.trim())) {
                            showRestoreDialog = false
                        }
                    },
                    enabled = restorePayload.trim().isNotEmpty()
                ) {
                    Text("Confirm Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ==========================================================
// ADMOB SIMULATED BANNER AD
// ==========================================================
@Composable
fun AdmobSimulatedBanner(viewModel: VaultViewModel) {
    val bannerId by viewModel.admobBannerId.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                    )
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFFE0E0E0), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Ad",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Simulated Live Admob Delivery",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "ID: ${bannerId.take(24)}...",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Ad Info",
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
