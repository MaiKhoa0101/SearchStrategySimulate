package com.example.codesimulate

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max

class PdfExporter(private val context: Context) {

    // Kích thước A4: 595 x 842 points
    private val pageWidth = 595
    private val pageHeight = 842
    private val marginLeft = 20f
    private val marginTop = 40f
    private val contentWidth = pageWidth - (marginLeft * 2)

    // Cấu hình chiều rộng các cột (Tổng cộng phải xấp xỉ contentWidth = 555)
    // 1. Bước | 2. u | 3. Đỉnh kề | 4. Open List | 5. Father
    private val colWidthStep = 35f
    private val colWidthU = 35f
    private val colWidthChildren = 235f
    private val colWidthOpenList = 150f
    private val colWidthFather = 100f

    // Tọa độ X bắt đầu của từng cột
    private val xStep = marginLeft
    private val xU = xStep + colWidthStep
    private val xChildren = xU + colWidthU
    private val xOpenList = xChildren + colWidthChildren
    private val xFather = xOpenList + colWidthOpenList

    // Paint objects
    private val textPaint = TextPaint().apply {
        color = Color.BLACK
        textSize = 9f
        isAntiAlias = true
    }

    private val headerPaint = Paint().apply {
        color = Color.rgb(230, 230, 230) // Màu nền header xám nhạt
        style = Paint.Style.FILL
    }

    private val headerTextPaint = TextPaint().apply {
        color = Color.BLACK
        textSize = 10f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }

    private val borderPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 0.5f
    }

    fun exportToPdf(
        bfsSteps: List<SearchNode>,
        dfsSteps: List<SearchNode>,
        startState: Array<IntArray>,
        goalState: Array<IntArray>
    ): File? {
        val pdfDocument = PdfDocument()

        try {
            // Trang 1: BFS
            createAlgorithmTablePages(pdfDocument, bfsSteps, "BFS Results")

            // Trang tiếp theo: DFS
            createAlgorithmTablePages(pdfDocument, dfsSteps, "DFS Results")

            return savePdfToFile(pdfDocument)
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        } finally {
            pdfDocument.close()
        }
    }

    private fun createAlgorithmTablePages(
        pdfDocument: PdfDocument,
        steps: List<SearchNode>,
        title: String
    ) {
        var pageNumber = pdfDocument.pages.size + 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas
        var currentY = marginTop

        // Vẽ Tiêu đề trang đầu tiên của thuật toán
        val titlePaint = Paint().apply {
            color = Color.BLUE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(title, pageWidth / 2f, currentY, titlePaint)
        currentY += 30f

        // Vẽ Header bảng
        drawTableHeader(canvas, currentY)
        currentY += 20f // Chiều cao header

        // Duyệt qua từng bước để vẽ hàng
        for (node in steps) {
            // Tính toán chiều cao cần thiết cho hàng này
            val rowHeight = calculateRowHeight(node)

            // Kiểm tra nếu hết trang thì tạo trang mới
            if (currentY + rowHeight > pageHeight - marginTop) {
                pdfDocument.finishPage(page)

                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                currentY = marginTop

                // Vẽ lại header ở trang mới
                drawTableHeader(canvas, currentY)
                currentY += 20f
            }

            // Vẽ nội dung hàng
            drawTableRow(canvas, node, currentY, rowHeight)

            // Vẽ đường kẻ ngang dưới cùng của hàng
            canvas.drawLine(marginLeft, currentY + rowHeight, pageWidth - marginLeft, currentY + rowHeight, borderPaint)

            currentY += rowHeight
        }

        pdfDocument.finishPage(page)
    }

    private fun drawTableHeader(canvas: Canvas, y: Float) {
        val height = 20f
        // Vẽ nền header
        canvas.drawRect(marginLeft, y, pageWidth - marginLeft, y + height, headerPaint)
        // Vẽ khung header
        canvas.drawRect(marginLeft, y, pageWidth - marginLeft, y + height, borderPaint)

        // Vẽ text header
        drawCenteredText(canvas, "Bước", xStep, colWidthStep, y + 14, headerTextPaint)
        drawCenteredText(canvas, "u", xU, colWidthU, y + 14, headerTextPaint)
        drawCenteredText(canvas, "Đỉnh kề (Children)", xChildren, colWidthChildren, y + 14, headerTextPaint)
        drawCenteredText(canvas, "Open List", xOpenList, colWidthOpenList, y + 14, headerTextPaint)
        drawCenteredText(canvas, "Father", xFather, colWidthFather, y + 14, headerTextPaint)

        // Vẽ các đường kẻ dọc ngăn cách cột
        drawVerticalLines(canvas, y, height)
    }

    private fun drawTableRow(canvas: Canvas, node: SearchNode, y: Float, height: Float) {
        val padding = 4f

        // 1. Cột Bước
        drawCenteredText(canvas, node.step.toString(), xStep, colWidthStep, y + 15, textPaint)

        // 2. Cột u (Label)
        val uLabel = if (node.label.isNotEmpty()) node.label else "Start"
        drawCenteredText(canvas, uLabel, xU, colWidthU, y + 15, textPaint)

        // 3. Cột Children (Phức tạp nhất: Vẽ các Grid nhỏ)
        var childX = xChildren + padding
        var childY = y + padding
        val gridSize = 24f // Kích thước mỗi grid 3x3 (nhỏ hơn trên màn hình)
        val gap = 10f // Khoảng cách giữa các grid

        if (node.children.isNotEmpty()) {
            for (child in node.children) {
                // Nếu vẽ grid này bị tràn cột -> xuống dòng
                if (childX + gridSize + 15 > xChildren + colWidthChildren) {
                    childX = xChildren + padding
                    childY += gridSize + 15 // Xuống dòng
                }

                // Vẽ Grid
                drawMiniGrid(canvas, child.state, childX, childY + 2, gridSize)

                // Vẽ Label nhỏ cho child (ví dụ: R, L, U, D)
                canvas.drawText(child.label, childX + gridSize/2 - 3, childY+gridSize+15, textPaint)
                childX += gridSize + gap
            }
        } else {
            val text = if(node.step == 0) "Trạng thái đầu" else "-"
            drawMultiLineText(canvas, text, xChildren + padding, y + padding, colWidthChildren - 2*padding)
        }

        // 4. Cột Open List (Text wrap)
        val openListStr = node.openList.joinToString(", ")
        drawMultiLineText(canvas, openListStr, xOpenList + padding, y + padding, colWidthOpenList - 2*padding)

        // 5. Cột Father (Text wrap)
        val fatherStr = node.fatherInfo.replace("\n", ", ")
        drawMultiLineText(canvas, fatherStr, xFather + padding, y + padding, colWidthFather - 2*padding)

        // Vẽ các đường kẻ dọc cho hàng này
        drawVerticalLines(canvas, y, height)
    }

    private fun drawVerticalLines(canvas: Canvas, y: Float, height: Float) {
        canvas.drawLine(xStep, y, xStep, y + height, borderPaint) // Left most
        canvas.drawLine(xU, y, xU, y + height, borderPaint)
        canvas.drawLine(xChildren, y, xChildren, y + height, borderPaint)
        canvas.drawLine(xOpenList, y, xOpenList, y + height, borderPaint)
        canvas.drawLine(xFather, y, xFather, y + height, borderPaint)
        canvas.drawLine(pageWidth - marginLeft, y, pageWidth - marginLeft, y + height, borderPaint) // Right most
    }

    private fun calculateRowHeight(node: SearchNode): Float {
        val padding = 8f
        val minHeight = 30f

        // Chiều cao cho Open List (Text wrap)
        val openListHeight = calculateTextHeight(node.openList.joinToString(", "), colWidthOpenList - 8)

        // Chiều cao cho Father (Text wrap)
        val fatherHeight = calculateTextHeight(node.fatherInfo.replace("\n", ", "), colWidthFather - 8)

        // Chiều cao cho Children (Grid drawings)
        var childrenHeight = 20f
        if (node.children.isNotEmpty()) {
            val gridSize = 24f // Phải khớp với trong drawTableRow
            val labelHeight = 15f
            val itemWidth = gridSize + 10f // grid + gap
            val itemsPerRow = ((colWidthChildren - 8) / itemWidth).toInt()
            val rows = Math.ceil(node.children.size.toDouble() / itemsPerRow).toInt()
            childrenHeight = rows * (gridSize + labelHeight) + 10f
        }

        return max(minHeight, max(childrenHeight, max(openListHeight, fatherHeight))) + padding
    }

    // Hàm hỗ trợ tính chiều cao văn bản (để wrap)
    private fun calculateTextHeight(text: String, width: Float): Float {
        if (text.isEmpty()) return 0f
        val staticLayout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, textPaint, width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1f)
                .setIncludePad(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, textPaint, width.toInt(), Layout.Alignment.ALIGN_NORMAL, 1f, 0f, true)
        }
        return staticLayout.height.toFloat()
    }

    // Hàm vẽ text đa dòng (Word Wrap)
    private fun drawMultiLineText(canvas: Canvas, text: String, x: Float, y: Float, width: Float) {
        if (text.isEmpty()) return
        canvas.save()
        canvas.translate(x, y)
        val staticLayout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, textPaint, width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1f)
                .setIncludePad(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, textPaint, width.toInt(), Layout.Alignment.ALIGN_NORMAL, 1f, 0f, true)
        }
        staticLayout.draw(canvas)
        canvas.restore()
    }

    private fun drawCenteredText(canvas: Canvas, text: String, x: Float, width: Float, y: Float, paint: Paint) {
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(text, x + width / 2, y, paint)
        paint.textAlign = Paint.Align.LEFT // Reset
    }

    // Vẽ lưới 3x3 siêu nhỏ
    private fun drawMiniGrid(canvas: Canvas, state: Array<IntArray>, x: Float, y: Float, size: Float) {
        val cellSize = size / 3
        val miniGridPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.5f
        }
        val miniTextPaint = Paint().apply {
            color = Color.BLACK
            textSize = cellSize * 0.7f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val bgPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        for (i in 0..2) {
            for (j in 0..2) {
                val cellX = x + j * cellSize
                val cellY = y + i * cellSize

                // Vẽ nền trắng
                canvas.drawRect(cellX, cellY, cellX + cellSize, cellY + cellSize, bgPaint)
                // Vẽ khung
                canvas.drawRect(cellX, cellY, cellX + cellSize, cellY + cellSize, miniGridPaint)

                // Vẽ số
                if (state[i][j] != 0) {
                    canvas.drawText(
                        state[i][j].toString(),
                        cellX + cellSize/2,
                        cellY + cellSize - 2,
                        miniTextPaint
                    )
                }
            }
        }
    }

    private fun savePdfToFile(pdfDocument: PdfDocument): File {
        val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        val fileName = "8_Puzzle_Table_${dateFormat.format(Date())}.pdf"

        // Lưu vào thư mục Downloads hoặc thư mục file của app tùy bạn chọn ở bước trước
        // Ở đây tôi dùng cache để đảm bảo FileProvider hoạt động dễ dàng,
        // hoặc dùnggetExternalStoragePublicDirectory nếu bạn đã xin quyền.

        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val file = File(dir, fileName)

        FileOutputStream(file).use { pdfDocument.writeTo(it) }
        return file
    }
}