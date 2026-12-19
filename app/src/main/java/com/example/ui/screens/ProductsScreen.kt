package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.graphics.Color
import com.example.data.entity.Product
import com.example.ui.theme.ColorGano
import com.example.ui.viewmodel.SalesViewModel
import com.example.ui.viewmodel.ProductSortOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    viewModel: SalesViewModel,
    modifier: Modifier = Modifier
) {
    var screenTabState by remember { mutableStateOf(0) } // 0 = Catálogo, 1 = Control Mensual

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Tab row at the very top
        TabRow(
            selectedTabIndex = screenTabState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .testTag("products_tab_row")
        ) {
            Tab(
                selected = screenTabState == 0,
                onClick = { screenTabState = 0 },
                text = { Text("Catálogo", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.List, contentDescription = null) }
            )
            Tab(
                selected = screenTabState == 1,
                onClick = { screenTabState = 1 },
                text = { Text("Control Mensual", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.Assessment, contentDescription = null) }
            )
        }

        if (screenTabState == 0) {
            CatalogTab(viewModel = viewModel)
        } else {
            MonthlyControlTab(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogTab(viewModel: SalesViewModel) {
    val allProducts by viewModel.allProducts.collectAsState()
    val sortOption by viewModel.productSortOption.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    
    // Filter locally or reactively
    val filteredProducts = remember(allProducts, searchQuery) {
        if (searchQuery.isBlank()) {
            allProducts
        } else {
            allProducts.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }
    }

    // Sort appropriately
    val sortedProducts = remember(filteredProducts, sortOption) {
        when (sortOption) {
            ProductSortOption.ALPHABETICAL -> filteredProducts.sortedBy { it.name.lowercase() }
            ProductSortOption.LATEST_ENTRY -> filteredProducts.sortedByDescending { it.lastModified }
        }
    }

    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("product_search_input"),
            placeholder = { Text("Buscar producto en catálogo...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        // Sorting Segment / Selection Options
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ordenar por:",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FilterChip(
                selected = sortOption == ProductSortOption.ALPHABETICAL,
                onClick = { viewModel.setProductSortOption(ProductSortOption.ALPHABETICAL) },
                label = { Text("Nombre (A-Z)") },
                leadingIcon = if (sortOption == ProductSortOption.ALPHABETICAL) {
                    { Icon(Icons.Default.SortByAlpha, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null
            )

            FilterChip(
                selected = sortOption == ProductSortOption.LATEST_ENTRY,
                onClick = { viewModel.setProductSortOption(ProductSortOption.LATEST_ENTRY) },
                label = { Text("Recientes / Entradas") },
                leadingIcon = if (sortOption == ProductSortOption.LATEST_ENTRY) {
                    { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null
            )
        }

        // Title and Add button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Productos Referenciados",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Button(
                onClick = {
                    editingProduct = null
                    showProductDialog = true
                },
                modifier = Modifier.testTag("add_product_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nuevo", maxLines = 1, softWrap = false)
            }
        }

        if (sortedProducts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Inventory,
                        contentDescription = "No Products",
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (searchQuery.isEmpty()) "El catálogo está vacío" else "Sin coincidencias",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (searchQuery.isEmpty()) "Agrega productos para que queden como referencia diaria." else "Intenta buscar otra palabra clave.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(sortedProducts, key = { it.id }) { product ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_item_${product.id}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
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
                                    text = product.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = String.format(Locale.getDefault(), "Precio: $%.2f", product.price),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.TrendingUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = ColorGano
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = String.format(Locale.getDefault(), "Mío (Ganancia): $%.2f", product.myProfit),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ColorGano
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Inventory,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (product.stock < 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                    if (product.stock == 0) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "¡ALERTA: AGOTADO!",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (product.stock < 5) {
                                        Surface(
                                            color = Color(0xFFFEF3C7), // Amber 100 container
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "¡ALERTA: BAJO INVENTARIO (${product.stock} uds)!",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFB45309), // Amber 700 text
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Inventario: ${product.stock} uds",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                
                                // Last modified info
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Modificado: ${dateFormatter.format(Date(product.lastModified))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        editingProduct = product
                                        showProductDialog = true
                                    },
                                    modifier = Modifier.testTag("edit_product_${product.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Editar producto",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.deleteProduct(product) },
                                    modifier = Modifier.testTag("delete_product_${product.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Eliminar producto",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add or Edit Product Dialog
    if (showProductDialog) {
        Dialog(onDismissRequest = { showProductDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("product_editor_dialog"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                var nameVal by remember { mutableStateOf(editingProduct?.name ?: "") }
                var priceVal by remember { mutableStateOf(editingProduct?.price?.toString() ?: "") }
                var stockVal by remember { mutableStateOf(editingProduct?.stock?.toString() ?: "") }
                var myProfitVal by remember { mutableStateOf(editingProduct?.myProfit?.toString() ?: "") }

                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (editingProduct == null) "Registrar Producto" else "Editar Producto",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = nameVal,
                        onValueChange = { nameVal = it },
                        label = { Text("Nombre del Producto") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_editor_name"),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = priceVal,
                        onValueChange = { priceVal = it },
                        label = { Text("Precio ($)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_editor_price"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    OutlinedTextField(
                        value = stockVal,
                        onValueChange = { stockVal = it },
                        label = { Text("Cantidad en Inventario (Stock)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_editor_stock"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    OutlinedTextField(
                        value = myProfitVal,
                        onValueChange = { myProfitVal = it },
                        label = { Text("Mío (Ganancia por unidad) ($)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_editor_my_profit"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = { showProductDialog = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancelar")
                        }

                        Button(
                            onClick = {
                                val name = nameVal.trim()
                                val price = priceVal.toDoubleOrNull() ?: 0.0
                                val stock = stockVal.toIntOrNull() ?: 0
                                val myProfit = myProfitVal.toDoubleOrNull() ?: 0.0

                                if (name.isNotBlank() && price > 0.0) {
                                    if (editingProduct == null) {
                                        viewModel.addProduct(name, price, stock, myProfit)
                                    } else {
                                        viewModel.updateProduct(
                                            editingProduct!!.copy(
                                                name = name,
                                                price = price,
                                                stock = stock,
                                                myProfit = myProfit
                                            )
                                        )
                                    }
                                    showProductDialog = false
                                }
                            },
                            modifier = Modifier
                                .weight(1.5f)
                                .testTag("save_product_confirm_button")
                        ) {
                            Text("Guardar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyControlTab(viewModel: SalesViewModel) {
    val allProducts by viewModel.allProducts.collectAsState()
    val allLogs by viewModel.allLogs.collectAsState()
    
    val currentMonthYear = remember { SimpleDateFormat("MM-yyyy", Locale.getDefault()).format(Date()) }
    
    // Extract unique months from logs nicely
    val availableMonths = remember(allLogs) {
        val uniqueMonths = allLogs.map { it.monthYear }.toSet().toMutableList()
        if (!uniqueMonths.contains(currentMonthYear)) {
            uniqueMonths.add(currentMonthYear)
        }
        
        uniqueMonths.sortedWith { m1, m2 ->
            try {
                val sdf = SimpleDateFormat("MM-yyyy", Locale.getDefault())
                val d1 = sdf.parse(m1)
                val d2 = sdf.parse(m2)
                d2?.compareTo(d1) ?: m2.compareTo(m1)
            } catch (e: Exception) {
                m2.compareTo(m1)
            }
        }
    }

    var selectedMonthYear by remember(availableMonths) {
        mutableStateOf(availableMonths.firstOrNull() ?: currentMonthYear)
    }

    // Filter logs for selected month
    val logsForMonth = remember(allLogs, selectedMonthYear) {
        allLogs.filter { it.monthYear == selectedMonthYear }
    }

    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Control e Historial de Inventario",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Seleccione un mes para auditar la cantidad de mercancía ingresada (Entradas) y vendida (Salidas).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Select Month Dropdown styled elegantly
                var expandedDropdown by remember { mutableStateOf(false) }
                Box {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedDropdown = true },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val displayMonth = try {
                                val date = SimpleDateFormat("MM-yyyy", Locale.getDefault()).parse(selectedMonthYear)
                                SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date).replaceFirstChar { it.uppercase() }
                            } catch (e: Exception) {
                                selectedMonthYear
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = displayMonth,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                    }
                    
                    DropdownMenu(
                        expanded = expandedDropdown,
                        onDismissRequest = { expandedDropdown = false },
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        availableMonths.forEach { month ->
                            val displayItem = try {
                                val date = SimpleDateFormat("MM-yyyy", Locale.getDefault()).parse(month)
                                SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date).replaceFirstChar { it.uppercase() }
                            } catch (e: Exception) {
                                month
                            }
                            DropdownMenuItem(
                                text = { Text(displayItem, fontWeight = FontWeight.SemiBold) },
                                onClick = {
                                    selectedMonthYear = month
                                    expandedDropdown = false
                                }
                            )
                        }
                    }
                }
            }
        }

        if (allProducts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Cargando mercancías...",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(allProducts, key = { it.id }) { product ->
                    // Calculate entries and exits for this product in the selected month
                    val productLogs = logsForMonth.filter { it.productId == product.id }
                    val totalEntradas = productLogs.filter { it.type == "ENTRADA" }.sumOf { it.changeAmount }
                    val totalSalidas = productLogs.filter { it.type == "SALIDA" }.sumOf { it.changeAmount }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${product.stock} disp.",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Added (Entradas) card
                                Card(
                                    modifier = Modifier.weight(1f),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (totalEntradas > 0) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowUpward,
                                            contentDescription = null,
                                            tint = if (totalEntradas > 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Entradas",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "+$totalEntradas",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (totalEntradas > 0) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Sold (Salidas) card
                                Card(
                                    modifier = Modifier.weight(1f),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (totalSalidas > 0) Color(0xFFFFF3E0) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowDownward,
                                            contentDescription = null,
                                            tint = if (totalSalidas > 0) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Salidas (Ventas)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "-$totalSalidas",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (totalSalidas > 0) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(10.dp))
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(6.dp))
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Última Modificación de Stock:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = dateFormatter.format(Date(product.lastModified)),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

