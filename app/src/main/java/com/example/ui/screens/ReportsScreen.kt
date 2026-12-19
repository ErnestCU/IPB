package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.entity.Sale
import com.example.ui.theme.ColorEfectivo
import com.example.ui.theme.ColorGano
import com.example.ui.theme.ColorTransferencia
import com.example.ui.theme.ColorFiado
import com.example.ui.viewmodel.SalesViewModel
import com.example.utils.PdfGenerator
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: SalesViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    // Period selection
    var selectedTab by remember { mutableStateOf(0) } // 0 = Diario, 1 = Semanal, 2 = Mensual, 3 = Por Mes
    val tabs = listOf("Diario", "Semanal", "Mensual", "Por Mes")
    var showPurchasesBreakdownDialog by remember { mutableStateOf(false) }
    var showProductsBreakdownDialog by remember { mutableStateOf(false) }

    // Collect flows
    val todaySales by viewModel.todaySales.collectAsState()
    val weeklySales by viewModel.weeklySales.collectAsState()
    val monthlySales by viewModel.monthlySales.collectAsState()
    val allSales by viewModel.allSales.collectAsState()
    val allPurchases by viewModel.allPurchases.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()
    val allLogs by viewModel.allLogs.collectAsState()

    // Available months list (e.g. Pair of (Year, MonthIndex) to "Mes Año")
    val availableMonths = remember(allSales) {
        val sdf = SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
        val calendar = Calendar.getInstance()
        
        val monthsMap = mutableMapOf<String, Pair<Int, Int>>() // "junio 2026" -> (2026, 5)
        
        // Always include the current month
        val currentYear = calendar.get(Calendar.YEAR)
        val currentMonth = calendar.get(Calendar.MONTH)
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        val currentLabel = sdf.format(calendar.time).replaceFirstChar { it.uppercase() }
        monthsMap[currentLabel] = Pair(currentYear, currentMonth)
        
        // Add other months that have sales
        allSales.forEach { sale ->
            calendar.timeInMillis = sale.timestamp
            val yr = calendar.get(Calendar.YEAR)
            val mn = calendar.get(Calendar.MONTH)
            calendar.set(Calendar.DAY_OF_MONTH, 1)
            val label = sdf.format(calendar.time).replaceFirstChar { it.uppercase() }
            monthsMap[label] = Pair(yr, mn)
        }
        
        // Sort months descending (most recent first)
        monthsMap.toList().sortedWith { a, b ->
            val valA = a.second.first * 12 + a.second.second
            val valB = b.second.first * 12 + b.second.second
            valB.compareTo(valA)
        }
    }

    var selectedMonthIndex by remember { mutableStateOf(0) }
    val safeMonthIndex = if (selectedMonthIndex in availableMonths.indices) selectedMonthIndex else 0

    val monthlySelectedSales = remember(allSales, safeMonthIndex, availableMonths) {
        if (availableMonths.isEmpty() || safeMonthIndex >= availableMonths.size) {
            emptyList()
        } else {
            val (year, month) = availableMonths[safeMonthIndex].second
            val cal = Calendar.getInstance()
            allSales.filter { sale ->
                cal.timeInMillis = sale.timestamp
                cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month
            }
        }
    }

    val currentSales = when (selectedTab) {
        0 -> todaySales
        1 -> weeklySales
        2 -> monthlySales
        else -> monthlySelectedSales
    }

    val periodTitle = when (selectedTab) {
        0 -> "Reporte Diario"
        1 -> "Reporte Semanal (7 Días)"
        2 -> "Reporte Mensual (30 Días)"
        else -> {
            val monthLabel = if (availableMonths.isNotEmpty() && safeMonthIndex in availableMonths.indices) {
                availableMonths[safeMonthIndex].first
            } else {
                "Mes Seleccionado"
            }
            "Reporte Mensual ($monthLabel)"
        }
    }

    val periodRangeText = remember(selectedTab, currentSales, safeMonthIndex, availableMonths) {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        when (selectedTab) {
            0 -> sdf.format(Date())
            1 -> {
                val end = Date()
                val startCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }
                "${sdf.format(startCal.time)} - ${sdf.format(end)}"
            }
            2 -> {
                val end = Date()
                val startCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -30) }
                "${sdf.format(startCal.time)} - ${sdf.format(end)}"
            }
            else -> {
                if (availableMonths.isNotEmpty() && safeMonthIndex in availableMonths.indices) {
                    availableMonths[safeMonthIndex].first
                } else {
                    "Mes Seleccionado"
                }
            }
        }
    }

    // Time helper functions for local report filtering
    fun localGetStartOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun localGetStartOfDaysAgo(days: Int): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // Filter purchases for the current selected timeframe
    val currentPurchases = remember(selectedTab, allPurchases, safeMonthIndex, availableMonths) {
        val startOfToday = localGetStartOfToday()
        val startOfWeek = localGetStartOfDaysAgo(7)
        val startOfMonth = localGetStartOfDaysAgo(30)
        
        when (selectedTab) {
            0 -> allPurchases.filter { it.timestamp >= startOfToday }
            1 -> allPurchases.filter { it.timestamp >= startOfWeek }
            2 -> allPurchases.filter { it.timestamp >= startOfMonth }
            else -> {
                if (availableMonths.isNotEmpty() && safeMonthIndex in availableMonths.indices) {
                    val (year, month) = availableMonths[safeMonthIndex].second
                    allPurchases.filter { purchase ->
                        val cal = Calendar.getInstance().apply { timeInMillis = purchase.timestamp }
                        cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month
                    }
                } else {
                    emptyList()
                }
            }
        }
    }

    val startOfPeriod = remember(selectedTab, safeMonthIndex, availableMonths) {
        when (selectedTab) {
            0 -> localGetStartOfToday()
            1 -> localGetStartOfDaysAgo(7)
            2 -> localGetStartOfDaysAgo(30)
            else -> {
                if (availableMonths.isNotEmpty() && safeMonthIndex in availableMonths.indices) {
                    val (year, month) = availableMonths[safeMonthIndex].second
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.YEAR, year)
                    cal.set(Calendar.MONTH, month)
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    cal.timeInMillis
                } else {
                    localGetStartOfDaysAgo(30)
                }
            }
        }
    }

    val totalPurchasesCost = currentPurchases.sumOf { it.totalCost }
    val totalUsdBought = currentPurchases.sumOf { it.usdAmount }
    val averageRate = if (totalUsdBought > 0.0) totalPurchasesCost / totalUsdBought else 0.0

    // Calculations
    val rawTotalRevenue = currentSales.sumOf { it.totalRevenue }
    val rawCashRevenue = currentSales.filter { it.isPaid && (it.paymentMethod.lowercase() == "efectivo" || it.paymentMethod.lowercase().contains("efectivo")) }.sumOf { it.totalRevenue }

    val totalRevenue = rawTotalRevenue - totalPurchasesCost
    val cashRevenue = rawCashRevenue - totalPurchasesCost
    val transferRevenue = currentSales.filter { it.isPaid && (it.paymentMethod.lowercase() == "transferencia" || it.paymentMethod.lowercase().contains("transfer")) }.sumOf { it.totalRevenue }
    val fiadoRevenue = currentSales.filter { !it.isPaid }.sumOf { it.totalRevenue }
    val totalProfit = currentSales.sumOf { it.totalProfit }

    // Units sold per product card calculation (outside of LazyColumn)
    val productQuantities = remember(currentSales) {
        currentSales.groupBy { it.productName }
            .mapValues { it.value.sumOf { s -> s.quantity } }
            .toList()
            .sortedByDescending { it.second }
    }
    val totalUnitsSold = remember(productQuantities) { productQuantities.sumOf { it.second } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tab row selector (horizontal scrollable pills for a beautiful, non-wrapping header)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, label ->
                    val isSelected = selectedTab == index
                    val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                    
                    Surface(
                        onClick = { selectedTab = index },
                        shape = RoundedCornerShape(20.dp),
                        color = containerColor,
                        contentColor = contentColor,
                        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
                        modifier = Modifier
                            .testTag("report_tab_$index")
                            .minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // If "Por Mes" tab is selected, show month selector
        if (selectedTab == 3 && availableMonths.isNotEmpty()) {
            item {
                var expanded by remember { mutableStateOf(false) }
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    OutlinedCard(
                        onClick = { expanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("month_selector_card"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Seleccionar Mes",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Revisar Historial Mensual",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = availableMonths[safeMonthIndex].first,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Desplegar meses",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        availableMonths.forEachIndexed { idx, (label, _) ->
                            DropdownMenuItem(
                                text = { 
                                    Text(
                                        text = label, 
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (idx == safeMonthIndex) FontWeight.Bold else FontWeight.Normal
                                    ) 
                                },
                                onClick = {
                                    selectedMonthIndex = idx
                                    expanded = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        tint = if (idx == safeMonthIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                modifier = Modifier.testTag("month_item_$idx")
                            )
                        }
                    }
                }
            }
        }

        // Action header (Generate Report)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = periodTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Período: $periodRangeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        PdfGenerator.generateAndShareSalesReport(
                            context = context,
                            periodName = periodTitle,
                            dateRange = periodRangeText,
                            sales = currentSales,
                            purchases = currentPurchases,
                            products = allProducts,
                            logs = allLogs,
                            startOfPeriod = startOfPeriod
                        )
                    },
                    modifier = Modifier.testTag("generate_pdf_report_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share, 
                        contentDescription = "Compartir Reporte",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Enviar PDF", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Grid of KPI cards
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KpiCard(
                        title = "Total Vendido",
                        value = totalRevenue,
                        icon = Icons.Default.TrendingUp,
                        colorAccent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )

                    KpiCard(
                        title = "Ganancia Real",
                        value = totalProfit,
                        icon = Icons.Default.Star,
                        colorAccent = ColorGano,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KpiCard(
                        title = "Venta Efectivo",
                        value = cashRevenue,
                        icon = Icons.Default.Payments,
                        colorAccent = ColorEfectivo,
                        modifier = Modifier.weight(1f)
                    )

                    KpiCard(
                        title = "Venta Transfer.",
                        value = transferRevenue,
                        icon = Icons.Default.AccountBalance,
                        colorAccent = ColorTransferencia,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (totalPurchasesCost > 0.0) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPurchasesBreakdownDialog = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f)),
                    border = ButtonDefaults.outlinedButtonBorder
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Compra de Divisas",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = String.format(Locale.getDefault(), "Dólares Comprados: $%.2f USD", totalUsdBought),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Ver desglose de compras",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Icon(
                                imageVector = Icons.Default.CurrencyExchange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = String.format(Locale.getDefault(), "-$%.2f", totalPurchasesCost),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (fiadoRevenue > 0.0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = ColorFiado.copy(alpha = 0.12f)),
                    border = ButtonDefaults.outlinedButtonBorder
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.HourglassEmpty,
                                contentDescription = null,
                                tint = ColorFiado,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Total por Cobrar",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = ColorFiado,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = String.format(Locale.getDefault(), "$%.2f", fiadoRevenue),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Black,
                            color = ColorFiado,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (productQuantities.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showProductsBreakdownDialog = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)),
                    border = ButtonDefaults.outlinedButtonBorder
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Unidades Vendidas por Producto",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = "${productQuantities.size} productos distintos",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Ver desglose de unidades",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$totalUnitsSold ud(s)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Transactions list section header
        item {
            Text(
                text = "Transacciones del Período (${currentSales.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            )
        }

        if (currentSales.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = "No Sales",
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "No hay transacciones registradas",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        } else {
            items(currentSales, key = { it.id }) { sale ->
                val saleDate = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(sale.timestamp))
                
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = ButtonDefaults.outlinedButtonBorder
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sale.productName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val displayMethod = if (!sale.isPaid) "Fiado a: ${sale.debtorName ?: "S/D"}" else sale.paymentMethod
                            Text(
                                text = "${sale.quantity} unidades x " + String.format(Locale.getDefault(), "$%.2f", sale.priceAtSale) + " ($displayMethod)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = saleDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        
                        Text(
                            text = String.format(Locale.getDefault(), "$%.2f", sale.totalRevenue),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showPurchasesBreakdownDialog) {
        AlertDialog(
            onDismissRequest = { showPurchasesBreakdownDialog = false },
            title = {
                Text(
                    text = "Desglose de Compra de Divisas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Lista de compras de dólares para el período seleccionado:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    if (currentPurchases.isEmpty()) {
                        Text(
                            text = "No se registraron compras de divisas en este período.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 280.dp)
                        ) {
                            items(currentPurchases) { purchase ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(purchase.timestamp)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = String.format(Locale.getDefault(), "Dólares: $%.2f USD", purchase.usdAmount),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = String.format(Locale.getDefault(), "Tasa de cambio: $%.2f", purchase.rate),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = String.format(Locale.getDefault(), "-$%.2f", purchase.totalCost),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPurchasesBreakdownDialog = false }
                ) {
                    Text("Cerrar")
                }
            }
        )
    }

    if (showProductsBreakdownDialog) {
        val productQuantities = remember(currentSales) {
            currentSales.groupBy { it.productName }
                .mapValues { it.value.sumOf { s -> s.quantity } }
                .toList()
                .sortedByDescending { it.second }
        }

        AlertDialog(
            onDismissRequest = { showProductsBreakdownDialog = false },
            title = {
                Text(
                    text = "Unidades Vendidas por Producto",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Lista de productos vendidos para el período seleccionado:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    if (productQuantities.isEmpty()) {
                        Text(
                            text = "No se registraron ventas de productos en este período.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 280.dp)
                        ) {
                            items(productQuantities) { (name, qty) ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "$qty ud(s)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showProductsBreakdownDialog = false }
                ) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
fun KpiCard(
    title: String,
    value: Double,
    icon: ImageVector,
    colorAccent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colorAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = String.format(Locale.getDefault(), "$%.2f", value),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = colorAccent,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
