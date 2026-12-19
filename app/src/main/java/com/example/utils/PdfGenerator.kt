package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.entity.Sale
import com.example.data.entity.CurrencyPurchase
import com.example.data.entity.Product
import com.example.data.entity.InventoryLog
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ManualEntry(
    val text: String,
    val isPositive: Boolean,
    val label: String
)

private data class ProductSummary(
    val productName: String,
    val productId: Int,
    val totalQty: Int,
    val cashRevenue: Double,
    val transferRevenue: Double,
    val fiadoRevenue: Double,
    val cashCount: Int,
    val transferCount: Int,
    val fiadoCount: Int,
    val initialStock: Int,
    val manualEntries: List<ManualEntry>,
    val remainingStock: Int
)

object PdfGenerator {

    fun generateAndShareSalesReport(
        context: Context,
        periodName: String, // e.g., "Reporte Diario", "Reporte Semanal", "Reporte Mensual"
        dateRange: String,  // e.g., "29 de Jun, 2026"
        sales: List<Sale>,
        purchases: List<CurrencyPurchase>,
        products: List<Product> = emptyList(),
        logs: List<InventoryLog> = emptyList(),
        startOfPeriod: Long = 0L
    ) {
        if (sales.isEmpty() && purchases.isEmpty() && logs.none { it.isManual && it.timestamp >= startOfPeriod }) {
            Toast.makeText(context, "No hay datos registrados en este período para generar reporte.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            // Calculations
            val totalPurchasesCost = purchases.sumOf { it.totalCost }
            val rawTotalSales = sales.sumOf { it.totalRevenue }
            val rawCashSales = sales.filter { it.isPaid && (it.paymentMethod.lowercase() == "efectivo" || it.paymentMethod.lowercase().contains("efectivo")) }.sumOf { it.totalRevenue }
            
            val totalSales = rawTotalSales - totalPurchasesCost
            val cashSales = rawCashSales - totalPurchasesCost
            val transferSales = sales.filter { it.isPaid && (it.paymentMethod.lowercase() == "transferencia" || it.paymentMethod.lowercase().contains("transfer")) }.sumOf { it.totalRevenue }
            val totalProfit = sales.sumOf { it.totalProfit }

            val isDiario = periodName.lowercase().contains("diario") || dateRange.split(" - ").size <= 1
            
            // Group sales by product name for aggregated summary list
            val groupedSalesList = if (products.isEmpty() && sales.isNotEmpty()) {
                // Fallback to grouping by sales if products list is not provided
                sales.groupBy { it.productName.trim() }
                    .map { (prodName, productSales) ->
                        val prodId = productSales.firstOrNull()?.productId ?: 0
                        val totalQty = productSales.sumOf { it.quantity }
                        
                        var cashRev = 0.0
                        var transferRev = 0.0
                        var fiadoRev = 0.0
                        var cashCnt = 0
                        var transferCnt = 0
                        var fiadoCnt = 0
                        
                        for (sale in productSales) {
                            if (!sale.isPaid) {
                                fiadoRev += sale.totalRevenue
                                fiadoCnt++
                            } else {
                                val method = sale.paymentMethod.lowercase()
                                if (method == "efectivo" || method.contains("efectivo")) {
                                    cashRev += sale.totalRevenue
                                    cashCnt++
                                } else if (method == "transferencia" || method.contains("transfer")) {
                                    transferRev += sale.totalRevenue
                                    transferCnt++
                                } else {
                                    cashRev += sale.totalRevenue
                                    cashCnt++
                                }
                            }
                        }
                        
                        ProductSummary(
                            productName = prodName,
                            productId = prodId,
                            totalQty = totalQty,
                            cashRevenue = cashRev,
                            transferRevenue = transferRev,
                            fiadoRevenue = fiadoRev,
                            cashCount = cashCnt,
                            transferCount = transferCnt,
                            fiadoCount = fiadoCnt,
                            initialStock = 0,
                            manualEntries = emptyList(),
                            remainingStock = 0
                        )
                    }
            } else {
                products.map { product ->
                    val prodName = product.name.trim()
                    val productSales = sales.filter { it.productId == product.id || it.productName.trim().equals(prodName, ignoreCase = true) }
                    val totalQty = productSales.sumOf { it.quantity }
                    
                    var cashRev = 0.0
                    var transferRev = 0.0
                    var fiadoRev = 0.0
                    var cashCnt = 0
                    var transferCnt = 0
                    var fiadoCnt = 0
                    
                    for (sale in productSales) {
                        if (!sale.isPaid) {
                            fiadoRev += sale.totalRevenue
                            fiadoCnt++
                        } else {
                            val method = sale.paymentMethod.lowercase()
                            if (method == "efectivo" || method.contains("efectivo")) {
                                cashRev += sale.totalRevenue
                                cashCnt++
                            } else if (method == "transferencia" || method.contains("transfer")) {
                                transferRev += sale.totalRevenue
                                transferCnt++
                            } else {
                                cashRev += sale.totalRevenue
                                cashCnt++
                            }
                        }
                    }

                    // Compute logs for this product during the period
                    val logsForProduct = logs.filter { 
                        it.productId == product.id || it.productName.trim().equals(prodName, ignoreCase = true)
                    }.sortedBy { it.timestamp }
                    
                    // Separate logs into before and during period
                    val beforePeriodLogs = logsForProduct.filter { it.timestamp < startOfPeriod }
                    val duringPeriodLogs = logsForProduct.filter { it.timestamp >= startOfPeriod }
                    
                    // Trace history before period to find stock at start of period
                    var currentSimulatedStock = 0
                    for (log in beforePeriodLogs) {
                        if (log.type == "ENTRADA") {
                            currentSimulatedStock += log.changeAmount
                        } else if (log.type == "SALIDA") {
                            currentSimulatedStock = (currentSimulatedStock - log.changeAmount).coerceAtLeast(0)
                        }
                    }
                    
                    // At start of period, initialStock is the accumulated stock
                    var computedInitialStock = currentSimulatedStock
                    val manualEntries = mutableListOf<ManualEntry>()
                    
                    // Trace history during period
                    for (log in duringPeriodLogs) {
                        val wasAtZero = (currentSimulatedStock == 0)
                        if (log.type == "ENTRADA") {
                            if (wasAtZero) {
                                // Baseline renewal / initial insertion within the period
                                computedInitialStock += log.changeAmount
                            } else if (log.isManual) {
                                // Manual increase during period
                                val text = "+${log.changeAmount}"
                                val label = if (isDiario) "hoy" else {
                                    SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(log.timestamp))
                                }
                                manualEntries.add(ManualEntry(text, true, label))
                            }
                            currentSimulatedStock += log.changeAmount
                        } else if (log.type == "SALIDA") {
                            if (log.isManual) {
                                // Manual reduction during period
                                val text = "-${log.changeAmount}"
                                val label = if (isDiario) "hoy" else {
                                    SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(log.timestamp))
                                }
                                manualEntries.add(ManualEntry(text, false, label))
                            }
                            currentSimulatedStock = (currentSimulatedStock - log.changeAmount).coerceAtLeast(0)
                        }
                    }

                    ProductSummary(
                        productName = prodName,
                        productId = product.id,
                        totalQty = totalQty,
                        cashRevenue = cashRev,
                        transferRevenue = transferRev,
                        fiadoRevenue = fiadoRev,
                        cashCount = cashCnt,
                        transferCount = transferCnt,
                        fiadoCount = fiadoCnt,
                        initialStock = computedInitialStock,
                        manualEntries = manualEntries,
                        remainingStock = currentSimulatedStock
                    )
                }.filter { it.totalQty > 0 }
            }

            // Create PDF Document
            val pdfDocument = PdfDocument()
            val pageWidth = 595 // A4 size width
            val pageHeight = 842 // A4 size height
            var pageNum = 1

            // Helper to start a new page
            fun createNewPage(): Pair<PdfDocument.Page, Canvas> {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum++).create()
                val page = pdfDocument.startPage(pageInfo)
                return Pair(page, page.canvas)
            }

            var (currentPage, canvas) = createNewPage()

            // Paints
            val titlePaint = Paint().apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 20f
                color = Color.rgb(26, 54, 93) // Navy
            }

            val subtitlePaint = Paint().apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textSize = 11f
                color = Color.rgb(100, 116, 139) // Slate Gray
            }

            val headerPaint = Paint().apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 10f
                color = Color.WHITE
            }

            val textPaint = Paint().apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textSize = 9f
                color = Color.rgb(30, 41, 59) // Dark Charcoal
            }

            val textBoldPaint = Paint().apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 9f
                color = Color.rgb(30, 41, 59)
            }

            val accentPaint = Paint().apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 12f
                color = Color.rgb(217, 119, 6) // Amber for Commission
            }

            val rectPaint = Paint().apply {
                style = Paint.Style.FILL
            }

            val borderPaint = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = Color.rgb(226, 232, 240) // Light border
            }

            val gridPaint = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = Color.rgb(148, 163, 184) // Crisp table borders
            }

            // Header Section
            canvas.drawText("CONTROL DE VENTAS IPB", 40f, 60f, titlePaint)
            canvas.drawText("$periodName | Período: $dateRange", 40f, 80f, subtitlePaint)
            canvas.drawText("Generado el: ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())}", 40f, 95f, subtitlePaint)

            // Divider Line
            canvas.drawLine(40f, 110f, (pageWidth - 40).toFloat(), 110f, borderPaint)

            // Summary Section (Rounded Dashboard Tiles)
            val tileWidth = 125f
            val tileHeight = 55f
            val startX = 40f
            val gap = 5f
            val startY = 125f

            val labels = listOf("Total Registrado", "Caja Efectivo", "Caja Transfer", "Ganancia Real")
            val values = listOf(totalSales, cashSales, transferSales, totalProfit)
            val tileColors = listOf(
                Color.rgb(219, 234, 254), // Soft Blue
                Color.rgb(209, 250, 229), // Soft Green
                Color.rgb(224, 242, 254), // Soft Indigo
                Color.rgb(254, 243, 199)  // Soft Amber
            )
            val tileTextColors = listOf(
                Color.rgb(30, 64, 175),
                Color.rgb(6, 95, 70),
                Color.rgb(7, 89, 133),
                Color.rgb(146, 64, 14)
            )

            for (i in 0 until 4) {
                val x = startX + i * (tileWidth + gap)
                rectPaint.color = tileColors[i]
                
                // Draw tile background
                val rect = RectF(x, startY, x + tileWidth, startY + tileHeight)
                canvas.drawRoundRect(rect, 8f, 8f, rectPaint)
                canvas.drawRoundRect(rect, 8f, 8f, borderPaint)

                // Draw labels and values
                val labelPaint = Paint().apply {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    textSize = 8f
                    color = Color.rgb(100, 116, 139)
                }
                val valuePaint = Paint().apply {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 9.5f
                    color = tileTextColors[i]
                }

                // Shorten some labels if needed
                val displayLabel = if (labels[i].length > 18) labels[i].substring(0, 15) + "..." else labels[i]
                canvas.drawText(displayLabel, x + 8f, startY + 20f, labelPaint)
                canvas.drawText(String.format(Locale.getDefault(), "$%.2f", values[i]), x + 8f, startY + 40f, valuePaint)
            }

            var currentY = startY + tileHeight + 25f

            if (purchases.isNotEmpty()) {
                canvas.drawText("Detalle de Compra de Divisas (Dólares):", 40f, currentY, textBoldPaint)
                currentY += 10f
                
                // Draw Table Headers for purchases
                val pColX = floatArrayOf(40f, 150f, 290f, 430f)
                val pHeaders = listOf("Fecha / Hora", "Dólares Comprados", "Tasa de Cambio", "Total Descontado")
                
                rectPaint.color = Color.rgb(185, 28, 28) // Deep red for purchases / exchange
                canvas.drawRect(40f, currentY, (pageWidth - 40).toFloat(), currentY + 18f, rectPaint)
                
                for (col in pHeaders.indices) {
                    canvas.drawText(pHeaders[col], pColX[col] + 5f, currentY + 12f, headerPaint)
                }
                currentY += 18f
                
                val pDateFormat = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                for (index in purchases.indices) {
                    val purchase = purchases[index]
                    
                    // Check if we need a new page
                    if (currentY + 20f > pageHeight - 50f) {
                        pdfDocument.finishPage(currentPage)
                        val newPagePair = createNewPage()
                        currentPage = newPagePair.first
                        canvas = newPagePair.second
                        
                        canvas.drawText("CONTROL DE VENTAS IPB - Continuación", 40f, 40f, titlePaint)
                        canvas.drawLine(40f, 50f, (pageWidth - 40).toFloat(), 50f, borderPaint)
                        
                        currentY = 70f
                        rectPaint.color = Color.rgb(185, 28, 28)
                        canvas.drawRect(40f, currentY, (pageWidth - 40).toFloat(), currentY + 18f, rectPaint)
                        for (col in pHeaders.indices) {
                            canvas.drawText(pHeaders[col], pColX[col] + 5f, currentY + 12f, headerPaint)
                        }
                        currentY += 18f
                    }
                    
                    // Alternating background
                    if (index % 2 == 1) {
                        rectPaint.color = Color.rgb(254, 242, 242) // Light rose tint
                        canvas.drawRect(40f, currentY, (pageWidth - 40).toFloat(), currentY + 18f, rectPaint)
                    }
                    canvas.drawRect(40f, currentY, (pageWidth - 40).toFloat(), currentY + 18f, borderPaint)
                    
                    val dateStr = pDateFormat.format(Date(purchase.timestamp))
                    canvas.drawText(dateStr, pColX[0] + 5f, currentY + 12f, textPaint)
                    canvas.drawText(String.format(Locale.getDefault(), "$%.2f USD", purchase.usdAmount), pColX[1] + 5f, currentY + 12f, textBoldPaint)
                    canvas.drawText(String.format(Locale.getDefault(), "$%.2f", purchase.rate), pColX[2] + 5f, currentY + 12f, textPaint)
                    canvas.drawText(String.format(Locale.getDefault(), "$%.2f", purchase.totalCost), pColX[3] + 5f, currentY + 12f, textBoldPaint)
                    
                    currentY += 18f
                }
                
                currentY += 25f
            }
            
            // Paints for subtext and legend
            val subtextPaint = Paint(textPaint).apply {
                textSize = 8f
                color = Color.rgb(100, 116, 139) // Slate gray
            }
            val legendPaint = Paint().apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textSize = 8f
                color = Color.rgb(100, 116, 139) // Slate gray
            }

            // Sales list table header with increased spacing (moved lower)
            currentY += 15f
            canvas.drawText("Resumen de Ventas por Producto:", 40f, currentY, textBoldPaint)
            currentY += 15f

            val hasAnyManualEntries = groupedSalesList.any { it.manualEntries.isNotEmpty() }
            if (hasAnyManualEntries) {
                var legendX = 40f
                val labelText = "Leyenda Entrada: "
                canvas.drawText(labelText, legendX, currentY, legendPaint)
                legendX += legendPaint.measureText(labelText)
                
                val circlePaint = Paint().apply {
                    style = Paint.Style.FILL
                    isAntiAlias = true
                }
                
                // Green Circle for positive entries
                circlePaint.color = Color.rgb(21, 128, 61)
                canvas.drawCircle(legendX + 5f, currentY - 3f, 3.5f, circlePaint)
                legendX += 13f
                
                val greenText = "Aumento manual de inventario"
                canvas.drawText(greenText, legendX, currentY, legendPaint)
                legendX += legendPaint.measureText(greenText) + 12f
                
                val separator = " | "
                canvas.drawText(separator, legendX, currentY, legendPaint)
                legendX += legendPaint.measureText(separator) + 4f
                
                // Red Circle for negative entries
                circlePaint.color = Color.rgb(220, 38, 38)
                canvas.drawCircle(legendX + 5f, currentY - 3f, 3.5f, circlePaint)
                legendX += 13f
                
                val redText = "Disminución manual / Pérdida"
                canvas.drawText(redText, legendX, currentY, legendPaint)
                
                currentY += 15f
            }

            // Draw Table Headers
            val colX = if (hasAnyManualEntries) {
                floatArrayOf(40f, 120f, 165f, 210f, 260f, 315f, 395f, 495f)
            } else {
                floatArrayOf(40f, 130f, 180f, 235f, 295f, 380f, 490f)
            }
            val rightLimit = 555f // (pageWidth - 40)

            val colProducto = colX[0]
            val colAlmacen = colX[1]
            val colEntrada = if (hasAnyManualEntries) colX[2] else 0f
            val colVendido = if (hasAnyManualEntries) colX[3] else colX[2]
            val colEfectivo = if (hasAnyManualEntries) colX[4] else colX[3]
            val colTransferencia = if (hasAnyManualEntries) colX[5] else colX[4]
            val colMetodoPago = if (hasAnyManualEntries) colX[6] else colX[5]
            val colQueda = if (hasAnyManualEntries) colX[7] else colX[6]
            
            rectPaint.color = Color.rgb(26, 54, 93) // Navy header
            canvas.drawRect(40f, currentY, rightLimit, currentY + 20f, rectPaint)

            val headers = if (hasAnyManualEntries) {
                listOf("Producto", "Almacén", "Entrada", "Vendido", "Efectivo", "Transferencia", "Método Pago", "Queda")
            } else {
                listOf("Producto", "Almacén", "Vendido", "Efectivo", "Transferencia", "Método Pago", "Queda")
            }
            for (col in headers.indices) {
                canvas.drawText(headers[col], colX[col] + 5f, currentY + 14f, headerPaint)
            }
            
            // Header vertical lines
            canvas.drawLine(40f, currentY, 40f, currentY + 20f, gridPaint)
            for (col in 1 until colX.size) {
                canvas.drawLine(colX[col], currentY, colX[col], currentY + 20f, gridPaint)
            }
            canvas.drawLine(rightLimit, currentY, rightLimit, currentY + 20f, gridPaint)

            currentY += 20f

            // Draw Table Rows
            for (index in groupedSalesList.indices) {
                val summary = groupedSalesList[index]
                val hasFiado = summary.fiadoCount > 0
                val hasManual = summary.manualEntries.isNotEmpty()
                val rowHeight = if (hasFiado) 48f else if (hasManual && hasAnyManualEntries) 38f else 32f

                // Check if we need a new page
                if (currentY + rowHeight > pageHeight - 50f) {
                    pdfDocument.finishPage(currentPage)
                    val newPagePair = createNewPage()
                    currentPage = newPagePair.first
                    canvas = newPagePair.second

                    // Re-draw simple page header on next pages
                    canvas.drawText("CONTROL DE VENTAS IPB - Continuación", 40f, 40f, titlePaint)
                    canvas.drawLine(40f, 50f, (pageWidth - 40).toFloat(), 50f, borderPaint)
                    
                    // Draw Table Headers again
                    currentY = 70f
                    rectPaint.color = Color.rgb(26, 54, 93)
                    canvas.drawRect(40f, currentY, rightLimit, currentY + 20f, rectPaint)
                    for (col in headers.indices) {
                        canvas.drawText(headers[col], colX[col] + 5f, currentY + 14f, headerPaint)
                    }
                    
                    // Header vertical lines on next page
                    canvas.drawLine(40f, currentY, 40f, currentY + 20f, gridPaint)
                    for (col in 1 until colX.size) {
                        canvas.drawLine(colX[col], currentY, colX[col], currentY + 20f, gridPaint)
                    }
                    canvas.drawLine(rightLimit, currentY, rightLimit, currentY + 20f, gridPaint)
                    
                    currentY += 20f
                }

                // Alternating row background
                if (index % 2 == 1) {
                    rectPaint.color = Color.rgb(248, 250, 252) // Alternating slate background
                    canvas.drawRect(40f, currentY, rightLimit, currentY + rowHeight, rectPaint)
                }

                // Draw cell borders (grid lines) for this row
                canvas.drawRect(40f, currentY, rightLimit, currentY + rowHeight, gridPaint)
                for (col in 1 until colX.size) {
                    canvas.drawLine(colX[col], currentY, colX[col], currentY + rowHeight, gridPaint)
                }

                // Fill columns
                val textCenterY = currentY + (rowHeight / 2f) + 4f
                
                // 1. Producto name
                val truncatedName = if (summary.productName.length > 15) summary.productName.substring(0, 13) + "..." else summary.productName
                canvas.drawText(truncatedName, colProducto + 5f, textCenterY, textPaint)

                // 2. Almacén stock at the beginning of period
                canvas.drawText(summary.initialStock.toString(), colAlmacen + 10f, textCenterY, textPaint)

                // 3. Entrada (manual catalog entries)
                if (hasAnyManualEntries) {
                    if (summary.manualEntries.isEmpty()) {
                        canvas.drawText("-", colEntrada + 15f, textCenterY, textPaint)
                    } else {
                        var entryY = currentY + 12f
                        for (entry in summary.manualEntries.take(2)) { // max 2
                            val entryPaint = Paint(textPaint).apply {
                                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                color = if (entry.isPositive) Color.rgb(21, 128, 61) else Color.rgb(220, 38, 38)
                            }
                            canvas.drawText(entry.text, colEntrada + 8f, entryY, entryPaint)
                            canvas.drawText(entry.label, colEntrada + 8f, entryY + 10f, subtextPaint)
                            entryY += 21f
                        }
                    }
                }

                // 4. Vendido sold
                canvas.drawText(summary.totalQty.toString(), colVendido + 10f, textCenterY, textPaint)

                // 5. Efectivo total
                canvas.drawText(String.format(Locale.getDefault(), "$%.2f", summary.cashRevenue), colEfectivo + 5f, textCenterY, textPaint)

                // 6. Transferencia total
                canvas.drawText(String.format(Locale.getDefault(), "$%.2f", summary.transferRevenue), colTransferencia + 5f, textCenterY, textPaint)

                // 7. Método Pago multi-line detail
                val pmEfectivoPaint = Paint(textPaint).apply {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    color = Color.rgb(13, 148, 136)
                }
                val pmTransferenciaPaint = Paint(textPaint).apply {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    color = Color.rgb(79, 70, 229)
                }
                val pmFiadoPaint = Paint(textPaint).apply {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    color = Color.rgb(217, 119, 6)
                }

                val lineOffsetY = if (hasFiado) 12f else 16f
                canvas.drawText("Efectivo (${summary.cashCount})", colMetodoPago + 5f, currentY + lineOffsetY, pmEfectivoPaint)
                canvas.drawText("Transferencia (${summary.transferCount})", colMetodoPago + 5f, currentY + lineOffsetY + 12f, pmTransferenciaPaint)
                if (hasFiado) {
                    canvas.drawText("Fiado (${summary.fiadoCount})", colMetodoPago + 5f, currentY + lineOffsetY + 24f, pmFiadoPaint)
                }

                // 8. Queda (Remaining Stock after sales)
                val remainingStock = summary.remainingStock

                if (remainingStock <= 0) {
                    val agotadoPaint = Paint(textPaint).apply {
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        color = Color.RED
                    }
                    canvas.drawText("Agotado", colQueda + 5f, textCenterY, agotadoPaint)
                } else {
                    canvas.drawText("$remainingStock uds", colQueda + 5f, textCenterY, textPaint)
                }

                currentY += rowHeight
            }

            // Complete current page
            pdfDocument.finishPage(currentPage)

            // Save document to Cache directory
            val reportsDir = File(context.cacheDir, "reports")
            if (!reportsDir.exists()) {
                reportsDir.mkdirs()
            }

            val sanitizedPeriodName = periodName.replace(" ", "_")
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val file = File(reportsDir, "${sanitizedPeriodName}_$timestamp.pdf")

            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            pdfDocument.close()
            outputStream.flush()
            outputStream.close()

            // Share PDF
            val fileUri: Uri = FileProvider.getUriForFile(
                context,
                "com.aistudio.controlipb.vntxsr.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                putExtra(Intent.EXTRA_SUBJECT, "$periodName - IPB Ventas")
                putExtra(Intent.EXTRA_TEXT, "Hola, adjunto el reporte de ventas y ganancias del período ($dateRange).")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Enviar reporte PDF a la dueña")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error al generar PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
