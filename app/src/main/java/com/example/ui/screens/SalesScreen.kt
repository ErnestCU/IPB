package com.example.ui.screens

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.entity.Product
import com.example.data.entity.Sale
import com.example.ui.theme.ColorEfectivo
import com.example.ui.theme.ColorTransferencia
import com.example.ui.theme.ColorFiado
import com.example.ui.viewmodel.SalesViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    viewModel: SalesViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todaySales by viewModel.todaySales.collectAsState()
    val allSales by viewModel.allSales.collectAsState()
    val todayPurchases by viewModel.todayPurchases.collectAsState()
    val productResults by viewModel.productSearchResults.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()

    var salesTabState by remember { mutableStateOf(0) } // 0 = Ventas de Hoy, 1 = Cuentas por Cobrar
    var showAddSaleDialog by remember { mutableStateOf(false) }
    var showCollectionDialog by remember { mutableStateOf<Sale?>(null) }

    // Today's stats calculations
    val totalPurchasesCost = todayPurchases.sumOf { it.totalCost }
    val totalUsdBought = todayPurchases.sumOf { it.usdAmount }
    val averageRate = if (totalUsdBought > 0.0) totalPurchasesCost / totalUsdBought else 0.0
    val rawTotalRevenue = todaySales.sumOf { it.totalRevenue }
    val rawCashRevenue = todaySales.filter { it.isPaid && (it.paymentMethod.lowercase() == "efectivo" || it.paymentMethod.lowercase().contains("efectivo")) }.sumOf { it.totalRevenue }
    
    val totalRevenue = rawTotalRevenue - totalPurchasesCost
    val cashRevenue = rawCashRevenue - totalPurchasesCost
    val transferRevenue = todaySales.filter { it.isPaid && (it.paymentMethod.lowercase() == "transferencia" || it.paymentMethod.lowercase().contains("transfer")) }.sumOf { it.totalRevenue }
    val fiadoRevenue = todaySales.filter { !it.isPaid }.sumOf { it.totalRevenue }
    val totalProfit = todaySales.sumOf { it.totalProfit }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Top Section Tab Row to split Today's Sales and Pending Accounts
        TabRow(
            selectedTabIndex = salesTabState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("sales_top_tab_row")
        ) {
            Tab(
                selected = salesTabState == 0,
                onClick = { salesTabState = 0 },
                text = { Text("Ventas de Hoy", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.Today, contentDescription = null) }
            )
            Tab(
                selected = salesTabState == 1,
                onClick = { salesTabState = 1 },
                text = { 
                    val pendingCount = allSales.count { !it.isPaid }
                    Text(
                        text = if (pendingCount > 0) "Por Cobrar ($pendingCount)" else "Por Cobrar",
                        fontWeight = FontWeight.Bold
                    )
                },
                icon = { Icon(Icons.Default.HourglassEmpty, contentDescription = null) }
            )
        }

        if (salesTabState == 0) {
            // ================= TAB 0: TODAY'S SALES =================

            // Today Summary Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Resumen de Hoy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = "Stats",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Total Registrado",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "$%.2f", totalRevenue),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Ganancia de Hoy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "$%.2f", totalProfit),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    if (totalPurchasesCost > 0.0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(Locale.getDefault(), "Compra Divisas (%.1f USD):", totalUsdBought),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = String.format(Locale.getDefault(), "-$%.2f", totalPurchasesCost),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Divider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Three-Way Breakdown: Efectivo and Transfer on first line, Fiado on second line
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(8.dp),
                                    shape = RoundedCornerShape(4.dp),
                                    color = ColorEfectivo
                                ) {}
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = String.format(Locale.getDefault(), "Efectivo: $%.2f", cashRevenue),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(8.dp),
                                    shape = RoundedCornerShape(4.dp),
                                    color = ColorTransferencia
                                ) {}
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = String.format(Locale.getDefault(), "Transfer: $%.2f", transferRevenue),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(8.dp),
                                shape = RoundedCornerShape(4.dp),
                                color = ColorFiado
                            ) {}
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = String.format(Locale.getDefault(), "Fiado: $%.2f", fiadoRevenue),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = ColorFiado,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Section Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ventas Registradas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false)
                )
                
                Button(
                    onClick = { showAddSaleDialog = true },
                    modifier = Modifier.testTag("sales_screen_add_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Añadir Venta")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Vender", maxLines = 1, softWrap = false)
                }
            }

            if (todaySales.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = "No Sales",
                            modifier = Modifier.size(72.dp),
                            tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No hay ventas hoy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Presione el botón 'Vender' para registrar una venta.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(todaySales, key = { it.id }) { sale ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sale_item_${sale.id}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = sale.productName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f, fill = false),
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        
                                        // Visual Badge for payment method
                                        val pmColor = when {
                                            sale.paymentMethod.lowercase() == "efectivo" || sale.paymentMethod.lowercase().contains("efectivo") -> ColorEfectivo
                                            sale.paymentMethod.lowercase() == "transferencia" || sale.paymentMethod.lowercase().contains("transfer") -> ColorTransferencia
                                            else -> ColorFiado
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = pmColor.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = if (!sale.isPaid) "Fiado a: ${sale.debtorName ?: "S/D"}" else sale.paymentMethod,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = pmColor,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${sale.quantity} unidad(es) x " + String.format(Locale.getDefault(), "$%.2f", sale.priceAtSale),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Hora: " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(sale.timestamp)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                                
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = String.format(Locale.getDefault(), "$%.2f", sale.totalRevenue),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteSaleById(sale.id) },
                                        modifier = Modifier.testTag("delete_sale_${sale.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Eliminar venta",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

        } else {
            // ================= TAB 1: ACCOUNTS RECEIVABLE (PENDIENTES POR COBRAR) =================

            var pendingSearchQuery by remember { mutableStateOf("") }
            val pendingSales = allSales.filter { !it.isPaid }.filter { sale ->
                pendingSearchQuery.isBlank() || 
                sale.productName.lowercase().contains(pendingSearchQuery.lowercase()) ||
                (sale.debtorName ?: "").lowercase().contains(pendingSearchQuery.lowercase())
            }
            val totalPendingAmount = allSales.filter { !it.isPaid }.sumOf { it.totalRevenue }

            // Credit Summary Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                colors = CardDefaults.cardColors(containerColor = ColorFiado.copy(alpha = 0.12f)),
                border = ButtonDefaults.outlinedButtonBorder
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Por Cobrar de Vendedores",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ColorFiado,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Productos vendidos pero no liquidados",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = String.format(Locale.getDefault(), "$%.2f", totalPendingAmount),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = ColorFiado,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Search debtor field
            OutlinedTextField(
                value = pendingSearchQuery,
                onValueChange = { pendingSearchQuery = it },
                label = { Text("Buscar por Vendedor o Producto") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("search_pending_input"),
                singleLine = true
            )

            if (pendingSales.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "No Pending Debts",
                            modifier = Modifier.size(64.dp),
                            tint = ColorEfectivo.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No hay cuentas pendientes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ColorEfectivo
                        )
                        Text(
                            text = "Todos los fiados están completamente liquidados.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(pendingSales, key = { it.id }) { sale ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pending_sale_card_${sale.id}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = ColorFiado.copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = "Fiao a: ${sale.debtorName ?: "Vendedor"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = ColorFiado,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = sale.productName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${sale.quantity} ud(s) x " + String.format(Locale.getDefault(), "$%.2f", sale.priceAtSale),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Fecha: " + SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(sale.timestamp)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = String.format(Locale.getDefault(), "$%.2f", sale.totalRevenue),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Black,
                                        color = ColorFiado
                                    )
                                    
                                    Button(
                                        onClick = { showCollectionDialog = sale },
                                        modifier = Modifier.testTag("collect_button_${sale.id}"),
                                        colors = ButtonDefaults.buttonColors(containerColor = ColorEfectivo)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Cobrar")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal to Record Sale
    if (showAddSaleDialog) {
        Dialog(onDismissRequest = { showAddSaleDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("add_sale_dialog"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                var nameInput by remember { mutableStateOf("") }
                var priceInput by remember { mutableStateOf("") }
                var qtyInputText by remember { mutableStateOf("1") }
                val qtyInput = qtyInputText.toIntOrNull() ?: 1
                var methodInput by remember { mutableStateOf("Efectivo") } // Efectivo, Transferencia, Fiado
                var debtorNameInput by remember { mutableStateOf("") }
                var transferPercentInput by remember { mutableStateOf("") }
                var customDate by remember { mutableStateOf<Calendar?>(null) }

                var isAutocompleteOpen by remember { mutableStateOf(false) }
                var selectedProduct by remember { mutableStateOf<Product?>(null) }

                LaunchedEffect(nameInput) {
                    viewModel.updateSearchQuery(nameInput)
                    isAutocompleteOpen = nameInput.isNotBlank() && selectedProduct?.name != nameInput
                }

                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Registrar Nueva Venta",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Product Name field with fast autocomplete
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it
                                selectedProduct = null 
                            },
                            label = { Text("Nombre del Producto") },
                            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sale_product_name_input"),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                        )
                    }

                    // Autocomplete list
                    AnimatedVisibility(visible = isAutocompleteOpen && productResults.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 120.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = ButtonDefaults.outlinedButtonBorder
                        ) {
                            LazyColumn(contentPadding = PaddingValues(4.dp)) {
                                items(productResults) { prod ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedProduct = prod
                                                nameInput = prod.name
                                                priceInput = prod.price.toString()
                                                isAutocompleteOpen = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(text = prod.name, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "Stock: ${prod.stock} uds",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (prod.stock < 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = String.format(Locale.getDefault(), "$%.2f", prod.price),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Price field
                    OutlinedTextField(
                        value = priceInput,
                        onValueChange = { priceInput = it },
                        label = { Text("Precio ($)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sale_price_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    // Quantity selector
                    OutlinedTextField(
                        value = qtyInputText,
                        onValueChange = { qtyInputText = it.filter { char -> char.isDigit() } },
                        label = { Text("Cantidad") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sale_qty_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    // Stock warning alert inside dialog
                    if (selectedProduct != null) {
                        val availableStock = selectedProduct!!.stock
                        if (qtyInput > availableStock) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "⚠️ ¡Atención! Stock insuficiente (Disponible: $availableStock uds)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    // Payment Method selector (Efectivo vs Transferencia vs Fiado)
                    Text(
                        text = "Método de Pago:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = { methodInput = "Efectivo" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pay_cash_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (methodInput == "Efectivo") ColorEfectivo else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (methodInput == "Efectivo") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Efectivo", style = MaterialTheme.typography.labelMedium)
                        }

                        Button(
                            onClick = { methodInput = "Transferencia" },
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("pay_transfer_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (methodInput == "Transferencia") ColorTransferencia else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (methodInput == "Transferencia") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Transfer", style = MaterialTheme.typography.labelMedium)
                        }

                        Button(
                            onClick = { methodInput = "Fiado" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pay_fiado_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (methodInput == "Fiado") ColorFiado else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (methodInput == "Fiado") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.HourglassEmpty, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Fiado", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Conditional Debtor/Vendedor Name Input if "Fiado" is selected
                    AnimatedVisibility(
                        visible = methodInput == "Fiado",
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        OutlinedTextField(
                            value = debtorNameInput,
                            onValueChange = { debtorNameInput = it },
                            label = { Text("¿A qué Vendedor se le fía?") },
                            placeholder = { Text("Escriba el nombre del deudor") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("debtor_name_input"),
                            singleLine = true
                        )
                    }

                    // Conditional percentage input if "Transferencia" is selected
                    AnimatedVisibility(
                        visible = methodInput == "Transferencia",
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedTextField(
                                value = transferPercentInput,
                                onValueChange = { transferPercentInput = it },
                                label = { Text("Porcentaje de Transferencia (%)") },
                                placeholder = { Text("Ej: 30") },
                                leadingIcon = { Box(modifier = Modifier.padding(start = 12.dp)) { Text("%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("transfer_percent_input"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            val basePrice = priceInput.toDoubleOrNull() ?: 0.0
                            val pct = transferPercentInput.toDoubleOrNull() ?: 0.0
                            if (basePrice > 0.0) {
                                val calculatedPrice = basePrice * (1 + pct / 100.0)
                                Text(
                                    text = String.format(Locale.getDefault(), "Precio Final con incremento (%.1f%%): $%.2f", pct, calculatedPrice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }

                    // Optional Custom Date picker
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Fecha de Venta:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = {
                                val currentCal = Calendar.getInstance()
                                DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        val selectedCal = Calendar.getInstance()
                                        selectedCal.set(year, month, dayOfMonth)
                                        customDate = selectedCal
                                    },
                                    currentCal.get(Calendar.YEAR),
                                    currentCal.get(Calendar.MONTH),
                                    currentCal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                        ) {
                            val displayText = if (customDate == null) "Hoy (Ahora)" else {
                                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(customDate!!.time)
                            }
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(displayText)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Dialog Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = { showAddSaleDialog = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancelar")
                        }

                        Button(
                            onClick = {
                                val name = nameInput.trim()
                                val price = priceInput.toDoubleOrNull() ?: 0.0

                                if (name.isBlank() || price <= 0.0) {
                                    Toast.makeText(context, "Por favor ingrese nombre y precio válido.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }

                                if (qtyInput <= 0) {
                                    Toast.makeText(context, "Por favor ingrese una cantidad mayor que cero.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }

                                if (methodInput == "Fiado" && debtorNameInput.trim().isBlank()) {
                                    Toast.makeText(context, "Por favor indique el nombre de la persona a quién se le fía.", Toast.LENGTH_LONG).show()
                                    return@Button
                                }

                                val saleTime = customDate?.timeInMillis ?: System.currentTimeMillis()
                                val matchedDebtor = if (methodInput == "Fiado") debtorNameInput else null

                                // If payment method is Transfer, apply the percent factor
                                val finalPrice = if (methodInput == "Transferencia") {
                                    val pct = transferPercentInput.toDoubleOrNull() ?: 0.0
                                    price * (1 + pct / 100.0)
                                } else {
                                    price
                                }

                                if (selectedProduct == null) {
                                    val existingProduct = allProducts.firstOrNull { it.name.trim().equals(name, ignoreCase = true) }
                                    if (existingProduct != null) {
                                        // Use the existing product instead of creating a duplicate
                                        if (existingProduct.price != price) {
                                            viewModel.updateProduct(existingProduct.copy(price = price))
                                        }
                                        viewModel.recordSale(existingProduct.copy(price = finalPrice), qtyInput, methodInput, saleTime, matchedDebtor)
                                    } else {
                                        // Record on-the-fly with 0 stock, will decrement to negative
                                        viewModel.addProduct(name, finalPrice, 0) { newId ->
                                            val tempProduct = Product(id = newId.toInt(), name = name, price = finalPrice, stock = 0)
                                            viewModel.recordSale(tempProduct, qtyInput, methodInput, saleTime, matchedDebtor)
                                        }
                                    }
                                } else {
                                    val matchedProduct = selectedProduct!!
                                    if (matchedProduct.price != price) {
                                        viewModel.updateProduct(matchedProduct.copy(price = price))
                                    }
                                    viewModel.recordSale(matchedProduct.copy(price = finalPrice), qtyInput, methodInput, saleTime, matchedDebtor)
                                }

                                showAddSaleDialog = false
                            },
                            modifier = Modifier
                                .weight(1.5f)
                                .testTag("confirm_sale_button")
                        ) {
                            Text("Registrar")
                        }
                    }
                }
            }
        }
    }

    // Modal to Settle a Debt (Marcar como Cobrado / Pagado)
    showCollectionDialog?.let { pendingSale ->
        Dialog(onDismissRequest = { showCollectionDialog = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("collection_dialog"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                var paymentMethodChosen by remember { mutableStateOf("Efectivo") }

                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Liquidar Cuenta Pendiente",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ColorEfectivo
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Deudor / Vendedor: ",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = pendingSale.debtorName ?: "Vendedor",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Detalle: ",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${pendingSale.quantity} ud(s) de ${pendingSale.productName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Monto Total a Cobrar: ",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.getDefault(), "$%.2f", pendingSale.totalRevenue),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = ColorFiado
                        )
                    }

                    Text(
                        text = "Recibido por:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { paymentMethodChosen = "Efectivo" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("collect_dialog_cash_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (paymentMethodChosen == "Efectivo") ColorEfectivo else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (paymentMethodChosen == "Efectivo") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Efectivo")
                        }

                        Button(
                            onClick = { paymentMethodChosen = "Transferencia" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("collect_dialog_transfer_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (paymentMethodChosen == "Transferencia") ColorTransferencia else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (paymentMethodChosen == "Transferencia") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Transfer")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = { showCollectionDialog = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancelar")
                        }

                        Button(
                            onClick = {
                                viewModel.markSaleAsPaid(pendingSale.id, paymentMethodChosen)
                                showCollectionDialog = null
                                Toast.makeText(context, "¡Venta pagada y registrada en caja!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ColorEfectivo),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("collect_dialog_confirm_btn")
                        ) {
                            Text("Confirmar Pago")
                        }
                    }
                }
            }
        }
    }
}
