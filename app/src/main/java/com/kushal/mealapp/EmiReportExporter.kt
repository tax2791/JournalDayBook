package com.kushal.mealapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object EmiReportExporter {
    private const val TAG = "EmiReportExporter"

    private fun outputDir(context: Context): File =
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun displayDateTime(): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

    private fun money(value: Double): String =
        String.format(Locale.US, "%.2f", value)

    /** Exports the EMI calculation summary and full amortization schedule to Excel (.csv). */
    fun exportToExcelCsv(
        context: Context,
        annualRatePercent: Double,
        tenureMonths: Int,
        data: EMIResultData
    ): File? {
        return try {
            val file = File(outputDir(context), "EMI_Calculation_${timestamp()}.csv")
            val csv = StringBuilder()
            csv.append("Journal DayBook - EMI Calculation Report\n")
            csv.append("Generated On,\"${displayDateTime()}\"\n\n")
            csv.append("Loan Summary\n")
            csv.append("Principal Amount (INR),${money(data.totalPrincipal)}\n")
            csv.append("Annual Interest Rate (%),${money(annualRatePercent)}\n")
            csv.append("Loan Tenure (Months),$tenureMonths\n")
            csv.append("Monthly EMI (INR),${money(data.emi)}\n")
            csv.append("Total Interest (INR),${money(data.totalInterest)}\n")
            csv.append("Total Repayment (INR),${money(data.totalPayment)}\n\n")
            csv.append("Amortization Schedule\n")
            csv.append("Month,Principal (INR),Interest (INR),Remaining Balance (INR)\n")
            data.breakdown.forEach { row ->
                csv.append("${row.month},${money(row.principal)},${money(row.interest)},${money(row.balance)}\n")
            }
            file.writeText(csv.toString(), Charsets.UTF_8)
            file
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export EMI CSV", e)
            null
        }
    }

    /** Exports the EMI calculation summary and multi-page amortization schedule to PDF. */
    fun exportToPdf(
        context: Context,
        annualRatePercent: Double,
        tenureMonths: Int,
        data: EMIResultData
    ): File? {
        val pdf = PdfDocument()
        return try {
            val pageWidth = 595
            val pageHeight = 842
            val marginX = 36f
            val contentWidth = pageWidth - marginX * 2
            val footerLimit = pageHeight - 44f

            val bgPaint = Paint().apply { isAntiAlias = true }
            val textPaint = Paint().apply { isAntiAlias = true }
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 0.8f
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas
            var y = 36f

            fun drawFooter() {
                textPaint.color = Color.parseColor("#64748B")
                textPaint.textSize = 9f
                textPaint.isFakeBoldText = false
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(
                    "Journal DayBook • EMI Report • Page $pageNumber",
                    pageWidth / 2f,
                    pageHeight - 20f,
                    textPaint
                )
                textPaint.textAlign = Paint.Align.LEFT
            }

            fun drawTableHeader() {
                bgPaint.color = Color.parseColor("#1976D2")
                canvas.drawRect(marginX, y, pageWidth - marginX, y + 24f, bgPaint)
                textPaint.color = Color.WHITE
                textPaint.textSize = 10f
                textPaint.isFakeBoldText = true
                val colW = contentWidth / 4f
                val baseline = y + 16f
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("Month", marginX + 10f, baseline, textPaint)
                textPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("Principal (Rs.)", marginX + colW * 2 - 10f, baseline, textPaint)
                canvas.drawText("Interest (Rs.)", marginX + colW * 3 - 10f, baseline, textPaint)
                canvas.drawText("Balance (Rs.)", marginX + colW * 4 - 10f, baseline, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                y += 24f
            }

            fun newPage() {
                drawFooter()
                pdf.finishPage(page)
                pageNumber += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 36f
                drawTableHeader()
            }

            // Header Banner
            bgPaint.color = Color.parseColor("#0D47A1")
            canvas.drawRoundRect(RectF(marginX, y, pageWidth - marginX, y + 58f), 10f, 10f, bgPaint)
            textPaint.color = Color.WHITE
            textPaint.textSize = 18f
            textPaint.isFakeBoldText = true
            canvas.drawText("EMI Calculation Report", marginX + 16f, y + 27f, textPaint)
            textPaint.textSize = 10f
            textPaint.isFakeBoldText = false
            textPaint.color = Color.parseColor("#BBDEFB")
            canvas.drawText("Journal DayBook • Generated on ${displayDateTime()}", marginX + 16f, y + 45f, textPaint)
            y += 72f

            // Summary Box
            bgPaint.color = Color.parseColor("#F1F8FE")
            canvas.drawRoundRect(RectF(marginX, y, pageWidth - marginX, y + 106f), 8f, 8f, bgPaint)
            val summaryBorder = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = Color.parseColor("#90CAF9")
            }
            canvas.drawRoundRect(RectF(marginX, y, pageWidth - marginX, y + 106f), 8f, 8f, summaryBorder)

            val leftItems = listOf(
                "Principal Amount" to "Rs. ${money(data.totalPrincipal)}",
                "Annual Interest Rate" to "${money(annualRatePercent)}%",
                "Loan Tenure" to "$tenureMonths months"
            )
            val rightItems = listOf(
                "Monthly EMI" to "Rs. ${money(data.emi)}",
                "Total Interest" to "Rs. ${money(data.totalInterest)}",
                "Total Repayment" to "Rs. ${money(data.totalPayment)}"
            )

            val colMid = marginX + contentWidth / 2f + 12f
            var sy = y + 26f
            for (i in leftItems.indices) {
                textPaint.textSize = 10.5f
                textPaint.color = Color.parseColor("#475569")
                textPaint.isFakeBoldText = false
                canvas.drawText("${leftItems[i].first}:", marginX + 14f, sy, textPaint)
                textPaint.color = Color.parseColor("#0F172A")
                textPaint.isFakeBoldText = true
                canvas.drawText(leftItems[i].second, marginX + 130f, sy, textPaint)

                textPaint.color = Color.parseColor("#475569")
                textPaint.isFakeBoldText = false
                canvas.drawText("${rightItems[i].first}:", colMid, sy, textPaint)
                textPaint.color = if (i == 0) Color.parseColor("#0D47A1") else Color.parseColor("#0F172A")
                textPaint.isFakeBoldText = true
                canvas.drawText(rightItems[i].second, colMid + 108f, sy, textPaint)
                sy += 28f
            }
            y += 124f

            // Amortization Schedule Title
            textPaint.color = Color.parseColor("#0D47A1")
            textPaint.textSize = 12f
            textPaint.isFakeBoldText = true
            canvas.drawText("Month-by-Month Amortization Schedule", marginX, y, textPaint)
            y += 10f

            drawTableHeader()

            val colW = contentWidth / 4f
            data.breakdown.forEachIndexed { idx, row ->
                if (y + 20f > footerLimit) {
                    newPage()
                }
                if (idx % 2 == 0) {
                    bgPaint.color = Color.parseColor("#F8FAFC")
                    canvas.drawRect(marginX, y, pageWidth - marginX, y + 20f, bgPaint)
                }
                textPaint.color = Color.parseColor("#1E293B")
                textPaint.textSize = 9.5f
                textPaint.isFakeBoldText = false
                val baseline = y + 14f
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("${row.month}", marginX + 10f, baseline, textPaint)
                textPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(money(row.principal), marginX + colW * 2 - 10f, baseline, textPaint)
                canvas.drawText(money(row.interest), marginX + colW * 3 - 10f, baseline, textPaint)
                canvas.drawText(money(row.balance), marginX + colW * 4 - 10f, baseline, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawLine(marginX, y + 20f, pageWidth - marginX, y + 20f, linePaint)
                y += 20f
            }

            drawFooter()
            pdf.finishPage(page)

            val file = File(outputDir(context), "EMI_Calculation_${timestamp()}.pdf")
            FileOutputStream(file).use { pdf.writeTo(it) }
            file
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export EMI PDF", e)
            null
        } finally {
            pdf.close()
        }
    }
}
