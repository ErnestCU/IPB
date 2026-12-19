package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.android.gms.common.api.ApiException
import androidx.compose.material.icons.filled.AccountCircle
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import java.util.Locale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.filled.ContentCopy
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.CurrencyPurchasesScreen
import com.example.ui.viewmodel.SalesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(
    viewModel: SalesViewModel,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) }
    var showBackupDialog by remember { mutableStateOf(false) }

    val tabItems = listOf(
        TabItem("Ventas", Icons.Default.Receipt, "tab_ventas"),
        TabItem("Divisas", Icons.Default.AttachMoney, "tab_divisas"),
        TabItem("Catálogo", Icons.Default.Inventory, "tab_catalogo"),
        TabItem("Reportes", Icons.Default.Assessment, "tab_reportes")
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Control IPB Ventas",
                        fontWeight = FontWeight.Black
                    )
                },
                actions = {
                    IconButton(
                        onClick = { showBackupDialog = true },
                        modifier = Modifier.testTag("action_backup")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Copia de Seguridad"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.testTag("bottom_nav_bar")
            ) {
                tabItems.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag(item.testTag)
                    )
                }
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> SalesScreen(
                viewModel = viewModel,
                modifier = Modifier.padding(innerPadding)
            )
            1 -> CurrencyPurchasesScreen(
                viewModel = viewModel,
                modifier = Modifier.padding(innerPadding)
            )
            2 -> ProductsScreen(
                viewModel = viewModel,
                modifier = Modifier.padding(innerPadding)
            )
            3 -> ReportsScreen(
                viewModel = viewModel,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    if (showBackupDialog) {
        BackupDialog(
            viewModel = viewModel,
            onDismiss = { showBackupDialog = false }
        )
    }
}

@Composable
fun BackupDialog(
    viewModel: SalesViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember { mutableStateOf(viewModel.getBackupUrl()) }
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var showConfirmRestore by remember { mutableStateOf(false) }
    var restoreType by remember { mutableStateOf(0) } // 0 = Server, 1 = Google Drive

    // Google Sign-In state and launchers
    val lastAccount = remember { GoogleSignIn.getLastSignedInAccount(context) }
    var googleEmail by remember { mutableStateOf(viewModel.getGoogleAccount() ?: lastAccount?.email) }

    val gso = remember {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope("https://www.googleapis.com/auth/drive.file"))
            .build()
    }
    val googleSignInClient = remember { GoogleSignIn.getClient(context, gso) }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            if (account != null && account.email != null) {
                viewModel.saveGoogleAccount(account.email)
                googleEmail = account.email
                statusMessage = "Conectado como ${account.email}"
                isError = false
            } else {
                isError = true
                statusMessage = "Fallo al iniciar sesión: No se pudo obtener la cuenta."
            }
        } catch (e: ApiException) {
            isError = true
            statusMessage = "Fallo de inicio de sesión: Código ${e.statusCode}. Asegúrate de que tu cuenta esté activa."
        }
    }

    var activeTab by remember { mutableStateOf(0) } // 0 = Google Drive, 1 = Servidor Propio

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudSync,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Copia de Seguridad",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // TABS FOR BACKUP TYPE
                TabRow(
                    selectedTabIndex = activeTab,
                    modifier = Modifier.fillMaxWidth().testTag("backup_tabs")
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = {
                            if (!isLoading) {
                                activeTab = 0
                                statusMessage = ""
                            }
                        },
                        text = { Text("Google Drive") }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = {
                            if (!isLoading) {
                                activeTab = 1
                                statusMessage = ""
                            }
                        },
                        text = { Text("Servidor Propio") }
                    )
                }

                if (activeTab == 0) {
                    // GOOGLE DRIVE BACKUP INTERFACE
                    Text(
                        text = "Guarda y restaura copias de seguridad de forma segura directamente en tu cuenta personal de Google Drive, sin configurar servidores externos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // MOVED STATUS MESSAGE HERE: SO IT SHOWS IN BOTH STATES (SIGNED IN / SIGNED OUT)
                    if (statusMessage.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isError) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().testTag("backup_status_card")
                        ) {
                            Text(
                                text = statusMessage,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                                    .fillMaxWidth()
                            )
                        }

                        if (isError && (statusMessage.contains("Fallo") || statusMessage.contains("inicio") || statusMessage.contains("sesión"))) {
                            TroubleshootingCard(context = context)
                        }
                    }

                    val email = googleEmail
                    if (email == null) {
                        // User not signed in
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Inicia sesión con tu cuenta de Google para comenzar.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                Button(
                                    onClick = {
                                        signInLauncher.launch(googleSignInClient.signInIntent)
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("google_login_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Iniciar Sesión con Google")
                                }
                            }
                        }
                    } else {
                        // User signed in
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Cuenta Conectada:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        googleSignInClient.signOut().addOnCompleteListener {
                                            viewModel.saveGoogleAccount(null)
                                            googleEmail = null
                                            statusMessage = "Sesión cerrada correctamente."
                                            isError = false
                                        }
                                    },
                                    modifier = Modifier.testTag("google_logout_button")
                                ) {
                                    Text("Desconectar")
                                }
                            }
                        }

                        if (isLoading) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Sincronizando con Google Drive...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        if (!showConfirmRestore) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // BACKUP BUTTON
                                Button(
                                    onClick = {
                                        isLoading = true
                                        statusMessage = ""
                                        viewModel.backupToGoogleDrive(
                                            context = context,
                                            email = email,
                                            onSuccess = { msg ->
                                                isLoading = false
                                                isError = false
                                                statusMessage = msg
                                            },
                                            onError = { err ->
                                                isLoading = false
                                                isError = true
                                                statusMessage = err
                                            }
                                        )
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier.fillMaxWidth().testTag("google_backup_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Guardar Copia en Google Drive")
                                }

                                // RESTORE BUTTON
                                OutlinedButton(
                                    onClick = {
                                        restoreType = 1 // Google Drive
                                        showConfirmRestore = true
                                    },
                                    enabled = !isLoading,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth().testTag("google_restore_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Restaurar desde Google Drive")
                                }
                            }
                        }
                    }
                } else {
                    // SERVER BACKUP INTERFACE (OLD OPTION B)
                    Text(
                        text = "Guarda tus productos, ventas, divisas e historial de inventario en tu propio servidor MySQL de forma segura.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("URL del Servidor (api.php)") },
                        placeholder = { Text("https://tu-dominio.com/control_ipb/") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("backup_url_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Text(
                        text = "Nota: Asegúrate de que los archivos 'api.php', 'db.php' y 'schema.sql' estén subidos en tu servidor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )

                    if (isLoading) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Procesando petición...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    if (statusMessage.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isError) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().testTag("backup_status_card")
                        ) {
                            Text(
                                text = statusMessage,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (!showConfirmRestore) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // BOTÓN COPIA DE SEGURIDAD
                            Button(
                                onClick = {
                                    viewModel.saveBackupUrl(urlInput)
                                    isLoading = true
                                    statusMessage = ""
                                    viewModel.backupDatabase(
                                        onSuccess = { msg ->
                                            isLoading = false
                                            isError = false
                                            statusMessage = msg
                                        },
                                        onError = { err ->
                                            isLoading = false
                                            isError = true
                                            statusMessage = err
                                        }
                                    )
                                },
                                enabled = !isLoading && urlInput.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().testTag("backup_upload_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Guardar Copia en Servidor")
                            }

                            // BOTÓN RESTAURAR
                            OutlinedButton(
                                onClick = {
                                    viewModel.saveBackupUrl(urlInput)
                                    restoreType = 0 // Server
                                    showConfirmRestore = true
                                },
                                enabled = !isLoading && urlInput.isNotBlank(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth().testTag("backup_download_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Restaurar desde Servidor")
                            }
                        }
                    }
                }

                if (showConfirmRestore) {
                    // PANEL CONFIRMACIÓN RESTAURACIÓN
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("confirm_restore_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "⚠️ ¿Está seguro de restaurar los datos?",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Esta acción eliminará de forma irreversible toda la información actual de este teléfono y la reemplazará con la copia de seguridad guardada.",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { showConfirmRestore = false },
                                    modifier = Modifier.testTag("cancel_restore_button")
                                ) {
                                    Text("Cancelar")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        showConfirmRestore = false
                                        isLoading = true
                                        statusMessage = ""
                                        if (restoreType == 1) {
                                            val email = googleEmail ?: ""
                                            viewModel.restoreFromGoogleDrive(
                                                context = context,
                                                email = email,
                                                onSuccess = { msg ->
                                                    isLoading = false
                                                    isError = false
                                                    statusMessage = msg
                                                },
                                                onError = { err ->
                                                    isLoading = false
                                                    isError = true
                                                    statusMessage = err
                                                }
                                            )
                                        } else {
                                            viewModel.restoreDatabase(
                                                onSuccess = { msg ->
                                                    isLoading = false
                                                    isError = false
                                                    statusMessage = msg
                                                },
                                                onError = { err ->
                                                    isLoading = false
                                                    isError = true
                                                    statusMessage = err
                                                }
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier.testTag("confirm_restore_button"),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Confirmar Restauración")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading,
                modifier = Modifier.testTag("close_backup_dialog_button")
            ) {
                Text("Cerrar")
            }
        }
    )
}

data class TabItem(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val testTag: String
)

fun getAppSha1(context: android.content.Context): String {
    return try {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNATURES
            )
        }
        
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures
        }

        if (signatures != null && signatures.isNotEmpty()) {
            val md = MessageDigest.getInstance("SHA-1")
            val publicKey = md.digest(signatures[0].toByteArray())
            val hexString = StringBuilder()
            for (i in publicKey.indices) {
                val appendString = Integer.toHexString(0xFF and publicKey[i].toInt())
                if (appendString.length == 1) hexString.append("0")
                hexString.append(appendString.uppercase(Locale.US))
                if (i < publicKey.size - 1) hexString.append(":")
            }
            hexString.toString()
        } else {
            "No se pudieron leer las firmas de la aplicación"
        }
    } catch (e: Exception) {
        e.printStackTrace()
        "Error al leer firmas: ${e.localizedMessage}"
    }
}

@Composable
fun TroubleshootingCard(context: android.content.Context) {
    val clipboardManager = LocalClipboardManager.current
    val sha1 = remember { getAppSha1(context) }
    val packageName = context.packageName

    OutlinedCard(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "💡 Guía de Configuración de Google Drive",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Para que el inicio de sesión de Google funcione, debes registrar las credenciales de esta aplicación en tu Google Cloud Console (o Firebase Console) con estos datos exactos:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Package name item
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nombre del Paquete (Package Name)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(packageName))
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copiar Nombre del Paquete",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // SHA-1 fingerprint item
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Huella Digital SHA-1 (SHA-1 Fingerprint)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = sha1,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(sha1))
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copiar SHA-1",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Pasos para registrar en Google Cloud Console:\n" +
                        "1. Ve a console.cloud.google.com.\n" +
                        "2. Selecciona tu proyecto y ve a 'API y servicios' > 'Credenciales'.\n" +
                        "3. Haz clic en 'Crear credenciales' > 'ID de cliente de OAuth'.\n" +
                        "4. Selecciona tipo de aplicación 'Android' e introduce los valores copiados arriba.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
