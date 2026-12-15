package com.example.core

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.model.DailyReport
import com.example.model.FacebookPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ReportExportFormat(
    val displayName: String,
    val shortBadge: String,
    val extension: String,
    val mimeType: String,
) {
    EXCEL(
        displayName = "Microsoft Excel",
        shortBadge = "XLSX",
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    ),
    WORD(
        displayName = "Microsoft Word",
        shortBadge = "DOCX",
        extension = "docx",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    ),
    PDF(
        displayName = "Tài liệu PDF",
        shortBadge = "PDF",
        extension = "pdf",
        mimeType = "application/pdf",
    ),
    HTML(
        displayName = "Trang web HTML",
        shortBadge = "HTML",
        extension = "html",
        mimeType = "text/html",
    );
}

/**
 * Pure-Kotlin, zero-permission report exporter supporting real OOXML Excel (.xlsx),
 * real OOXML Word (.docx), multi-page vector PDF (.pdf), and standalone responsive HTML (.html)
 * with full Vietnamese UTF-8 support via Android Storage Access Framework (SAF).
 */
object ReportExporter {

    fun buildSuggestedFileName(
        reports: List<DailyReport>,
        format: ReportExportFormat,
    ): String {
        val stamp = if (reports.size == 1 && reports.first().dateKey.isNotBlank()) {
            reports.first().dateKey
        } else {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }
        return "ThanhTriWorkflow_BaoCao_${stamp}.${format.extension}"
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        format: ReportExportFormat,
        reports: List<DailyReport>,
        pages: List<FacebookPage>,
        accountEmail: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = when (format) {
                ReportExportFormat.EXCEL -> buildXlsxBytes(reports, pages, accountEmail)
                ReportExportFormat.WORD -> buildDocxBytes(reports, pages, accountEmail)
                ReportExportFormat.PDF -> buildPdfBytes(reports, pages, accountEmail)
                ReportExportFormat.HTML -> buildHtmlString(reports, pages, accountEmail).toByteArray(Charsets.UTF_8)
            }
            val stream: OutputStream = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Không thể mở vị trí lưu tệp đã chọn.")
            stream.use { out ->
                out.write(bytes)
                out.flush()
            }
            "Đã tải xuống báo cáo định dạng ${format.displayName} (.${format.extension}) thành công!"
        }
    }

    // ---- 1. REAL OOXML EXCEL (.xlsx) ----

    private fun buildXlsxBytes(
        reports: List<DailyReport>,
        pages: List<FacebookPage>,
        accountEmail: String,
    ): ByteArray {
        val nowStr = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale("vi", "VN")).format(Date())
        val rows = mutableListOf<List<String>>()
        rows += listOf("BÁO CÁO HIỆU SUẤT FACEBOOK - THANH TRI WORKFLOW (THANH TRÌ AI)")
        rows += listOf("Tài khoản:", accountEmail.ifBlank { "Quản trị viên" }, "Xuất lúc:", nowStr)
        rows.add(emptyList())
        rows += listOf(
            "Ngày", "Loại", "Số Trang", "Theo dõi", "Tiếp cận",
            "Tương tác", "Tỷ lệ TB (%)", "Trang dẫn đầu", "Nhận định Thanh Trì AI", "Khuyến nghị"
        )
        reports.forEach { r ->
            rows += listOf(
                r.dateKey,
                if (r.triggeredBy == "AUTO") "Tự động" else "Thủ công",
                r.totalPages.toString(),
                r.totalFollowers.toString(),
                r.totalReach.toString(),
                r.totalInteractions.toString(),
                String.format(Locale.US, "%.2f", r.avgEngagementRate),
                r.topPageName.ifBlank { "-" },
                r.aiSummary,
                r.aiRecommendations.joinToString(" | ")
            )
        }
        if (pages.isNotEmpty()) {
            rows.add(emptyList())
            rows += listOf("CHI TIẾT CÁC FANPAGE ĐANG QUẢN LÝ")
            rows += listOf("Tên Fanpage", "Danh mục", "ID", "Theo dõi", "Tiếp cận ngày", "Thích", "Bình luận", "Chia sẻ", "Tỷ lệ (%)")
            pages.forEach { p ->
                rows += listOf(
                    p.name,
                    p.category.ifBlank { "Fanpage" },
                    p.fbPageId,
                    p.followersCount.toString(),
                    p.dailyReach.toString(),
                    p.dailyLikes.toString(),
                    p.dailyComments.toString(),
                    p.dailyShares.toString(),
                    String.format(Locale.US, "%.2f", p.engagementRate),
                )
            }
        }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            append("<sheetData>")
            rows.forEachIndexed { rIdx, cols ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                cols.forEachIndexed { cIdx, cellValue ->
                    val ref = "${colLetter(cIdx)}$rowNum"
                    val isNum = cellValue.toDoubleOrNull() != null && !cellValue.startsWith("0") && cellValue.length <= 12
                    if (isNum) {
                        append("""<c r="$ref"><v>$cellValue</v></c>""")
                    } else {
                        append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(cellValue)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="ThanhTriWorkflow" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        return zipEntries(
            "[Content_Types].xml" to contentTypes,
            "_rels/.rels" to rootRels,
            "xl/workbook.xml" to workbookXml,
            "xl/_rels/workbook.xml.rels" to wbRels,
            "xl/worksheets/sheet1.xml" to sheetXml,
        )
    }

    // ---- 2. REAL OOXML WORD (.docx) ----

    private fun buildDocxBytes(
        reports: List<DailyReport>,
        pages: List<FacebookPage>,
        accountEmail: String,
    ): ByteArray {
        val nowStr = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale("vi", "VN")).format(Date())
        val body = buildString {
            append(docxParagraph("BÁO CÁO HIỆU SUẤT FACEBOOK - THANH TRI WORKFLOW", bold = true, sizeHalfPts = 32, colorHex = "0D47A1"))
            append(docxParagraph("Phân tích bởi Thanh Trì AI • Tài khoản: ${accountEmail.ifBlank { "Quản trị viên" }} • Xuất lúc: $nowStr", bold = false, sizeHalfPts = 20, colorHex = "475569"))
            append(docxParagraph("", bold = false, sizeHalfPts = 16))

            reports.forEach { r ->
                val mode = if (r.triggeredBy == "AUTO") "Tự động" else "Thủ công"
                append(docxParagraph("Báo cáo ngày ${r.dateKey} ($mode)", bold = true, sizeHalfPts = 26, colorHex = "0284C7"))
                append(
                    docxParagraph(
                        "Số trang: ${r.totalPages}  |  Theo dõi: ${r.totalFollowers}  |  Tiếp cận: ${r.totalReach}  |  Tương tác: ${r.totalInteractions}  |  Tỷ lệ TB: ${"%.2f".format(r.avgEngagementRate)}%",
                        bold = true,
                        sizeHalfPts = 21,
                        colorHex = "0F172A"
                    )
                )
                if (r.topPageName.isNotBlank()) {
                    append(docxParagraph("Trang dẫn đầu: ${r.topPageName}", bold = true, sizeHalfPts = 21, colorHex = "047857"))
                }
                append(docxParagraph("Nhận định từ Thanh Trì AI:", bold = true, sizeHalfPts = 22, colorHex = "1E293B"))
                append(docxParagraph(r.aiSummary, bold = false, sizeHalfPts = 21, colorHex = "334155"))
                if (r.aiRecommendations.isNotEmpty()) {
                    append(docxParagraph("Đề xuất tối ưu:", bold = true, sizeHalfPts = 22, colorHex = "1E293B"))
                    r.aiRecommendations.forEachIndexed { idx, rec ->
                        append(docxParagraph("${idx + 1}. $rec", bold = false, sizeHalfPts = 21, colorHex = "334155"))
                    }
                }
                append(docxParagraph("──────────────────────────────────────────────", bold = false, sizeHalfPts = 18, colorHex = "CBD5E1"))
            }

            if (pages.isNotEmpty()) {
                append(docxParagraph("DANH SÁCH FANPAGE HIỆN TẠI (${pages.size})", bold = true, sizeHalfPts = 26, colorHex = "0D47A1"))
                pages.forEachIndexed { idx, p ->
                    append(
                        docxParagraph(
                            "${idx + 1}. ${p.name} (${p.category.ifBlank { "Fanpage" }}) — Theo dõi: ${p.followersCount} • Tiếp cận: ${p.dailyReach} • Tương tác: ${p.totalInteractions} (${"%.2f".format(p.engagementRate)}%)",
                            bold = false,
                            sizeHalfPts = 21,
                            colorHex = "1E293B"
                        )
                    )
                }
            }
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>$body<w:sectPr/></w:body>
</w:document>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        return zipEntries(
            "[Content_Types].xml" to contentTypes,
            "_rels/.rels" to rootRels,
            "word/document.xml" to documentXml,
        )
    }

    private fun docxParagraph(
        text: String,
        bold: Boolean,
        sizeHalfPts: Int,
        colorHex: String = "0F172A",
    ): String {
        val boldTag = if (bold) "<w:b/>" else ""
        return """<w:p><w:r><w:rPr>$boldTag<w:color w:val="$colorHex"/><w:sz w:val="$sizeHalfPts"/><w:szCs w:val="$sizeHalfPts"/></w:rPr><w:t xml:space="preserve">${xmlEscape(text)}</w:t></w:r></w:p>"""
    }

    // ---- 3. VECTOR MULTI-PAGE PDF (.pdf) ----

    private fun buildPdfBytes(
        reports: List<DailyReport>,
        pages: List<FacebookPage>,
        accountEmail: String,
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 40f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(219, 234, 254)
            textSize = 10.5f
            typeface = Typeface.SANS_SERIF
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 74, 110)
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 10.5f
            typeface = Typeface.SANS_SERIF
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 66) }
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        var pageNumber = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = currentPage.canvas
        var y = 0f

        fun drawBanner() {
            val nowStr = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale("vi", "VN")).format(Date())
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, headerBgPaint)
            canvas.drawText("BÁO CÁO HIỆU SUẤT • THANH TRI WORKFLOW", margin, 38f, titlePaint)
            canvas.drawText(
                "Phân tích bởi Thanh Trì AI  |  ${accountEmail.ifBlank { "Quản trị viên" }}  |  $nowStr",
                margin,
                60f,
                subtitlePaint
            )
            y = 108f
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - 44f) {
                doc.finishPage(currentPage)
                pageNumber++
                currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = currentPage.canvas
                y = 46f
            }
        }

        fun drawWrappedText(text: String, paint: TextPaint, extraBottom: Float = 6f) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.15f)
                .build()
            ensureSpace(layout.height + extraBottom)
            canvas.save()
            canvas.translate(margin, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraBottom
        }

        drawBanner()

        reports.forEach { r ->
            val mode = if (r.triggeredBy == "AUTO") "Tự động" else "Thủ công"
            drawWrappedText("Báo cáo ngày ${r.dateKey} ($mode)", headingPaint, extraBottom = 6f)

            ensureSpace(44f)
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 36f), 8f, 8f, cardBgPaint)
            canvas.drawText(
                "Trang: ${r.totalPages}   •   Theo dõi: ${r.totalFollowers}   •   Tiếp cận: ${r.totalReach}   •   Tương tác: ${r.totalInteractions}   •   TB: ${"%.2f".format(r.avgEngagementRate)}%",
                margin + 12f,
                y + 22f,
                boldBodyPaint
            )
            y += 46f

            if (r.topPageName.isNotBlank()) {
                drawWrappedText("Trang dẫn đầu: ${r.topPageName}", boldBodyPaint, extraBottom = 4f)
            }
            drawWrappedText("Phân tích Thanh Trì AI:", boldBodyPaint, extraBottom = 2f)
            drawWrappedText(r.aiSummary, bodyPaint, extraBottom = 8f)

            if (r.aiRecommendations.isNotEmpty()) {
                drawWrappedText("Đề xuất tối ưu:", boldBodyPaint, extraBottom = 3f)
                r.aiRecommendations.forEachIndexed { idx, rec ->
                    drawWrappedText("${idx + 1}. $rec", bodyPaint, extraBottom = 4f)
                }
            }
            ensureSpace(14f)
            canvas.drawLine(margin, y + 4f, pageWidth - margin, y + 4f, dividerPaint)
            y += 16f
        }

        if (pages.isNotEmpty()) {
            drawWrappedText("Chi tiết các Fanpage đã kết nối (${pages.size})", headingPaint, extraBottom = 6f)
            pages.forEachIndexed { idx, p ->
                drawWrappedText(
                    "${idx + 1}. ${p.name} (${p.category.ifBlank { "Fanpage" }}) — Theo dõi: ${p.followersCount} • Tiếp cận: ${p.dailyReach} • Tương tác: ${p.totalInteractions} (${"%.2f".format(p.engagementRate)}%)",
                    bodyPaint,
                    extraBottom = 5f
                )
            }
        }

        doc.finishPage(currentPage)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    // ---- 4. STANDALONE RESPONSIVE HTML5 (.html) ----

    private fun buildHtmlString(
        reports: List<DailyReport>,
        pages: List<FacebookPage>,
        accountEmail: String,
    ): String {
        val nowStr = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale("vi", "VN")).format(Date())
        return buildString {
            append("""<!DOCTYPE html><html lang="vi"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0">""")
            append("<title>Báo cáo hiệu suất Thanh Tri Workflow - Thanh Trì AI</title>")
            append(
                """<style>
body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#070E20;color:#F1F5F9;margin:0;padding:24px;line-height:1.6}
.wrap{max-width:920px;margin:0 auto}
.hero{background:linear-gradient(135deg,#0B1A3A,#123572);border:1px solid rgba(56,189,248,.35);border-radius:20px;padding:24px;margin-bottom:20px}
.hero h1{margin:0 0 6px;font-size:24px;color:#E0F2FE}
.meta{color:#94A3B8;font-size:13px}
.card{background:rgba(15,27,54,.85);border:1px solid rgba(148,163,184,.22);border-radius:18px;padding:20px;margin-bottom:16px}
.kpi-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:10px;margin:12px 0}
.kpi{background:rgba(7,14,32,.75);border:1px solid rgba(56,189,248,.22);border-radius:12px;padding:10px 14px}
.kpi small{display:block;color:#94A3B8;font-size:12px}
.kpi strong{font-size:18px;color:#38BDF8}
.badge{display:inline-block;padding:3px 10px;border-radius:99px;background:rgba(56,189,248,.2);color:#7DD3FC;font-size:12px;font-weight:600;margin-left:8px}
table{width:100%;border-collapse:collapse;margin-top:12px;font-size:14px}
th,td{padding:10px;border-bottom:1px solid rgba(148,163,184,.18);text-align:left}
th{color:#7DD3FC;background:rgba(7,14,32,.6)}
ul{margin:8px 0 0;padding-left:20px;color:#CBD5E1}
@media print{body{background:#fff;color:#0f172a}.hero,.card,.kpi{background:#fff;border-color:#cbd5e1;color:#0f172a}.kpi strong,th{color:#0369a1}}
</style></head><body><div class="wrap">"""
            )
            append("""<div class="hero"><h1>Báo Cáo Hiệu Suất Facebook • Thanh Tri Workflow</h1>""")
            append("""<div class="meta">Phân tích bởi Thanh Trì AI • Tài khoản: ${htmlEscape(accountEmail.ifBlank { "Quản trị viên" })} • Xuất lúc: $nowStr</div></div>""")

            reports.forEach { r ->
                val mode = if (r.triggeredBy == "AUTO") "Tự động" else "Thủ công"
                append("""<div class="card"><h2>Ngày ${htmlEscape(r.dateKey)}<span class="badge">$mode</span></h2>""")
                append("""<div class="kpi-grid">""")
                append("""<div class="kpi"><small>Số Trang</small><strong>${r.totalPages}</strong></div>""")
                append("""<div class="kpi"><small>Theo dõi</small><strong>${r.totalFollowers}</strong></div>""")
                append("""<div class="kpi"><small>Tiếp cận</small><strong>${r.totalReach}</strong></div>""")
                append("""<div class="kpi"><small>Tương tác</small><strong>${r.totalInteractions}</strong></div>""")
                append("""<div class="kpi"><small>Tỷ lệ TB</small><strong>${"%.2f".format(r.avgEngagementRate)}%</strong></div>""")
                append("</div>")
                if (r.topPageName.isNotBlank()) {
                    append("<p><strong>Trang dẫn đầu:</strong> ${htmlEscape(r.topPageName)}</p>")
                }
                append("<p><strong>Phân tích từ Thanh Trì AI:</strong><br>${htmlEscape(r.aiSummary).replace("\n", "<br>")}</p>")
                if (r.aiRecommendations.isNotEmpty()) {
                    append("<p><strong>Đề xuất tối ưu:</strong></p><ul>")
                    r.aiRecommendations.forEach { rec ->
                        append("<li>${htmlEscape(rec)}</li>")
                    }
                    append("</ul>")
                }
                append("</div>")
            }

            if (pages.isNotEmpty()) {
                append("""<div class="card"><h2>Chi tiết các Fanpage (${pages.size})</h2><table><thead><tr><th>Tên Fanpage</th><th>Danh mục</th><th>Theo dõi</th><th>Tiếp cận</th><th>Tương tác</th><th>Tỷ lệ</th></tr></thead><tbody>""")
                pages.forEach { p ->
                    append("<tr><td>${htmlEscape(p.name)}</td><td>${htmlEscape(p.category.ifBlank { "Fanpage" })}</td><td>${p.followersCount}</td><td>${p.dailyReach}</td><td>${p.totalInteractions}</td><td>${"%.2f".format(p.engagementRate)}%</td></tr>")
                }
                append("</tbody></table></div>")
            }
            append("</div></body></html>")
        }
    }

    private fun zipEntries(vararg entries: Pair<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, content) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun htmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
