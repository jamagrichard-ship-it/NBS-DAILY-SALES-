package com.example.export

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class InventoryExportRow(
    val itemCode: String,
    val itemDescription: String,
    val pastInventory: Int,
    val newInventory: Int,
    val soldPcs: Int = maxOf(0, pastInventory - newInventory),
    val supplierCategory: String = ""
)

object XlsxExporter {

    fun buildInventoryXlsxBytes(
        sheetTitle: String,
        rows: List<InventoryExportRow>
    ): ByteArray {
        val safeSheetName = sheetTitle
            .replace(Regex("[\\\\/*?:\\[\\]]"), " ")
            .trim()
            .take(31)
            .ifEmpty { "Inventory" }

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml(safeSheetName))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", worksheetXml(rows))
        }
        return out.toByteArray()
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(value: String): String {
        return buildString(value.length) {
            for (ch in value) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                        append(ch)
                    }
                }
            }
        }
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(sheetName: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="2">
            <font><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
          </fonts>
          <fills count="3">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FF181B28"/></patternFill></fill>
          </fills>
          <borders count="1">
            <border><left/><right/><top/><bottom/><diagonal/></border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="2">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
          </cellXfs>
        </styleSheet>
    """.trimIndent()

    private fun worksheetXml(rows: List<InventoryExportRow>): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.appendLine("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.appendLine("""  <cols>""")
        sb.appendLine("""    <col min="1" max="1" width="20" customWidth="1"/>""")
        sb.appendLine("""    <col min="2" max="2" width="36" customWidth="1"/>""")
        sb.appendLine("""    <col min="3" max="3" width="18" customWidth="1"/>""")
        sb.appendLine("""    <col min="4" max="4" width="16" customWidth="1"/>""")
        sb.appendLine("""    <col min="5" max="5" width="14" customWidth="1"/>""")
        sb.appendLine("""  </cols>""")
        sb.appendLine("""  <sheetData>""")

        sb.appendLine("""    <row r="1">""")
        sb.appendLine("""      <c r="A1" t="inlineStr" s="1"><is><t>ITEM CODE</t></is></c>""")
        sb.appendLine("""      <c r="B1" t="inlineStr" s="1"><is><t>ITEM DESCRIPTION</t></is></c>""")
        sb.appendLine("""      <c r="C1" t="inlineStr" s="1"><is><t>PAST QUANTITY</t></is></c>""")
        sb.appendLine("""      <c r="D1" t="inlineStr" s="1"><is><t>QTY ACTUAL</t></is></c>""")
        sb.appendLine("""      <c r="E1" t="inlineStr" s="1"><is><t>SOLD PCS</t></is></c>""")
        sb.appendLine("""    </row>""")

        rows.forEachIndexed { index, row ->
            val r = index + 2
            sb.appendLine("""    <row r="$r">""")
            sb.appendLine("""      <c r="A$r" t="inlineStr"><is><t>${escapeXml(row.itemCode)}</t></is></c>""")
            sb.appendLine("""      <c r="B$r" t="inlineStr"><is><t>${escapeXml(row.itemDescription)}</t></is></c>""")
            sb.appendLine("""      <c r="C$r" t="n"><v>${row.pastInventory}</v></c>""")
            sb.appendLine("""      <c r="D$r" t="n"><v>${row.newInventory}</v></c>""")
            sb.appendLine("""      <c r="E$r" t="n"><v>${row.soldPcs}</v></c>""")
            sb.appendLine("""    </row>""")
        }

        val footerRow = rows.size + 3
        sb.appendLine("""    <row r="$footerRow">""")
        sb.appendLine("""      <c r="A$footerRow" t="inlineStr" s="1"><is><t>PREPARED BY</t></is></c>""")
        sb.appendLine("""      <c r="B$footerRow" t="inlineStr"><is><t>${escapeXml(com.example.domain.model.Formatters.PROMODISER_DISPLAY_NAME)}</t></is></c>""")
        sb.appendLine("""    </row>""")

        sb.appendLine("""  </sheetData>""")
        sb.appendLine("""</worksheet>""")
        return sb.toString()
    }
}
