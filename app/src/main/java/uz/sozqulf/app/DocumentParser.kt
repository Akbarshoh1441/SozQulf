package uz.sozqulf.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.zip.ZipInputStream

object DocumentParser {

    @Volatile
    private var pdfBoxInitialized = false

    fun extractTextFromUri(context: Context, uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("Faylni ochib bo'lmadi")

        if (bytes.isEmpty()) return ""

        val fileName = getFileName(context, uri).lowercase()

        // Magic bytes tekshiruvi
        val isPdfMagic = bytes.size >= 4 &&
            bytes[0] == 0x25.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x44.toByte() && bytes[3] == 0x46.toByte()

        val isZipMagic = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()

        val isOle2Magic = bytes.size >= 8 &&
            bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte()

        val isRtfMagic = bytes.size >= 5 &&
            String(bytes, 0, 5, Charsets.US_ASCII) == "{\\rtf"

        return when {
            isPdfMagic || fileName.endsWith(".pdf") -> extractPdf(context, bytes)
            isZipMagic -> extractOfficeZip(bytes, fileName)
            isRtfMagic -> extractRtf(String(bytes, Charsets.UTF_8))
            isOle2Magic -> {
                if (fileName.endsWith(".xls")) {
                    extractLegacyXls(bytes)
                } else {
                    val oleStreams = readOle2Streams(bytes)
                    when {
                        oleStreams.containsKey("Workbook") || oleStreams.containsKey("Book") ->
                            parseBiff8Workbook(oleStreams["Workbook"] ?: oleStreams["Book"]!!)
                        oleStreams.containsKey("WordDocument") ->
                            extractLegacyDocText(oleStreams["WordDocument"]!!)
                        else -> extractReadableRuns(bytes)
                    }
                }
            }
            else -> decodePlainText(bytes)
        }
    }

    private fun getFileName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    return cursor.getString(nameIndex) ?: ""
                }
            }
        } catch (_: Exception) {
        }
        return uri.lastPathSegment ?: ""
    }

    private fun decodePlainText(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFF && b1 == 0xFE) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            if (b0 == 0xFE && b1 == 0xFF) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        // Agar UTF-8 da buzilgan belgilar ko'p bo'lsa Windows-1251 sinab ko'riladi
        return if (utf8.count { it == '\uFFFD' } > 3) {
            try {
                String(bytes, Charset.forName("windows-1251"))
            } catch (_: Exception) {
                utf8
            }
        } else {
            utf8
        }
    }

    // --- PDF (.pdf) ---

    private fun extractPdf(context: Context, bytes: ByteArray): String {
        if (!pdfBoxInitialized) {
            PDFBoxResourceLoader.init(context.applicationContext)
            pdfBoxInitialized = true
        }
        return PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
            val stripper = PDFTextStripper()
            stripper.sortByPosition = true
            stripper.getText(document) ?: ""
        }
    }

    // --- DOCX & XLSX (ZIP-based Office Open XML) ---

    private fun extractOfficeZip(bytes: ByteArray, fileName: String): String {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name
                    if (name == "word/document.xml" ||
                        name == "xl/sharedStrings.xml" ||
                        (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))
                    ) {
                        entries[name] = zis.readBytes()
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        return when {
            entries.containsKey("word/document.xml") || fileName.endsWith(".docx") -> {
                val docXml = entries["word/document.xml"] ?: return ""
                parseDocxXml(docXml)
            }
            entries.keys.any { it.startsWith("xl/worksheets/sheet") } || fileName.endsWith(".xlsx") -> {
                val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseXlsxSharedStrings(it) } ?: emptyList()
                val sheetNames = entries.keys.filter { it.startsWith("xl/worksheets/sheet") }.sorted()
                val sb = StringBuilder()
                for (sheet in sheetNames) {
                    sb.append(parseXlsxSheet(entries[sheet]!!, sharedStrings))
                    sb.append("\n")
                }
                sb.toString()
            }
            else -> ""
        }
    }

    private fun parseDocxXml(xmlBytes: ByteArray): String {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val out = StringBuilder()
        var inTableRow = false
        var inTableCell = false
        val currentRowCells = mutableListOf<String>()
        val cellText = StringBuilder()
        val paraText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(":")
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "tr" -> {
                        inTableRow = true
                        currentRowCells.clear()
                    }
                    "tc" -> {
                        inTableCell = true
                        cellText.clear()
                    }
                    "p" -> paraText.clear()
                    "tab" -> {
                        if (inTableCell) cellText.append("\t") else paraText.append("\t")
                    }
                    "br" -> {
                        if (inTableCell) cellText.append(" ") else paraText.append("\n")
                    }
                    "t" -> {
                        val txt = parser.nextText()
                        if (inTableCell) cellText.append(txt) else paraText.append(txt)
                    }
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "p" -> {
                        if (inTableCell) {
                            if (cellText.isNotEmpty() && !cellText.endsWith(" ")) cellText.append(" ")
                        } else {
                            val line = paraText.toString().trim()
                            if (line.isNotEmpty()) out.appendLine(line)
                            paraText.clear()
                        }
                    }
                    "tc" -> {
                        if (inTableCell) {
                            currentRowCells.add(cellText.toString().trim())
                            inTableCell = false
                        }
                    }
                    "tr" -> {
                        if (inTableRow) {
                            val nonEmpty = currentRowCells.filter { it.isNotEmpty() }
                            if (nonEmpty.size >= 2) {
                                // Agar 1-ustun tartib raqami bo'lsa (1, 2, 3), 2- va 3-ustunni olish
                                val pair = if (nonEmpty.size >= 3 && nonEmpty[0].matches(Regex("^\\d+[.)]?$"))) {
                                    nonEmpty[1] to nonEmpty[2]
                                } else {
                                    nonEmpty[0] to nonEmpty[1]
                                }
                                out.appendLine("${pair.first}\t${pair.second}")
                            } else if (nonEmpty.size == 1) {
                                out.appendLine(nonEmpty[0])
                            }
                            inTableRow = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return out.toString()
    }

    private fun parseXlsxSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val current = StringBuilder()
        var inSi = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(":")
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "si" -> {
                        inSi = true
                        current.clear()
                    }
                    "t" -> if (inSi) current.append(parser.nextText())
                }
                XmlPullParser.END_TAG -> if (tag == "si" && inSi) {
                    list.add(current.toString().trim())
                    inSi = false
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseXlsxSheet(xmlBytes: ByteArray, sharedStrings: List<String>): String {
        val out = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val rowCells = mutableListOf<String>()
        var cellType: String? = null
        var inCell = false
        val inlineBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(":")
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "row" -> rowCells.clear()
                    "c" -> {
                        inCell = true
                        cellType = parser.getAttributeValue(null, "t")
                        inlineBuf.clear()
                    }
                    "v" -> if (inCell) {
                        val raw = parser.nextText().trim()
                        val value = if (cellType == "s") {
                            val idx = raw.toIntOrNull()
                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                        } else {
                            raw
                        }
                        if (value.isNotEmpty()) inlineBuf.append(value)
                    }
                    "t" -> if (inCell) {
                        inlineBuf.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "c" -> if (inCell) {
                        val txt = inlineBuf.toString().trim()
                        if (txt.isNotEmpty()) rowCells.add(txt)
                        inCell = false
                    }
                    "row" -> {
                        if (rowCells.size >= 2) {
                            val pair = if (rowCells.size >= 3 && rowCells[0].matches(Regex("^\\d+[.)]?$"))) {
                                rowCells[1] to rowCells[2]
                            } else {
                                rowCells[0] to rowCells[1]
                            }
                            out.appendLine("${pair.first}\t${pair.second}")
                        } else if (rowCells.size == 1) {
                            out.appendLine(rowCells[0])
                        }
                    }
                }
            }
            event = parser.next()
        }
        return out.toString()
    }

    // --- Legacy .XLS (OLE2 BIFF8) & .DOC (OLE2 Word Binary) ---

    private fun extractLegacyXls(bytes: ByteArray): String {
        val streams = readOle2Streams(bytes)
        val wb = streams["Workbook"] ?: streams["Book"]
        return if (wb != null) parseBiff8Workbook(wb) else decodePlainText(bytes)
    }

    private fun readOle2Streams(data: ByteArray): Map<String, ByteArray> {
        val result = mutableMapOf<String, ByteArray>()
        if (data.size < 512) return result
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)

        val sectorShift = buf.getShort(30).toInt() and 0xFFFF
        val sectorSize = 1 shl sectorShift
        if (sectorSize != 512 && sectorSize != 4096) return result

        val miniSectorShift = buf.getShort(32).toInt() and 0xFFFF
        val miniSectorSize = 1 shl miniSectorShift
        val firstDirSector = buf.getInt(48)
        val miniStreamCutoff = buf.getInt(56)
        val firstMiniFatSector = buf.getInt(60)
        val firstDifatSector = buf.getInt(68)
        val numDifatSectors = buf.getInt(72)

        fun sectorOffset(secId: Int): Int = 512 + secId * sectorSize

        // Build FAT
        val fatSectors = mutableListOf<Int>()
        for (i in 0 until 109) {
            val s = buf.getInt(76 + i * 4)
            if (s >= 0) fatSectors.add(s)
        }
        var difatSec = firstDifatSector
        var difatLoops = 0
        while (difatSec >= 0 && difatLoops < numDifatSectors && difatLoops < 100) {
            val off = sectorOffset(difatSec)
            if (off + sectorSize > data.size) break
            val count = (sectorSize / 4) - 1
            for (i in 0 until count) {
                val s = buf.getInt(off + i * 4)
                if (s >= 0) fatSectors.add(s)
            }
            difatSec = buf.getInt(off + count * 4)
            difatLoops++
        }

        val fat = mutableListOf<Int>()
        for (s in fatSectors) {
            val off = sectorOffset(s)
            if (off < 0 || off + sectorSize > data.size) continue
            for (i in 0 until sectorSize / 4) {
                fat.add(buf.getInt(off + i * 4))
            }
        }

        fun readChain(startSector: Int, maxSize: Int = Int.MAX_VALUE): ByteArray {
            val out = ByteArrayOutputStream()
            var sec = startSector
            var guard = 0
            while (sec >= 0 && sec < fat.size && guard < 100000) {
                val off = sectorOffset(sec)
                if (off < 0 || off + sectorSize > data.size) break
                val toWrite = minOf(sectorSize, maxSize - out.size())
                if (toWrite <= 0) break
                out.write(data, off, toWrite)
                sec = fat[sec]
                guard++
            }
            return out.toByteArray()
        }

        val dirBytes = readChain(firstDirSector)
        val miniFatBytes = if (firstMiniFatSector >= 0) readChain(firstMiniFatSector) else ByteArray(0)
        val miniFat = mutableListOf<Int>()
        if (miniFatBytes.size >= 4) {
            val mb = ByteBuffer.wrap(miniFatBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until miniFatBytes.size / 4) miniFat.add(mb.getInt(i * 4))
        }

        var miniStream = ByteArray(0)
        val dirBuf = ByteBuffer.wrap(dirBytes).order(ByteOrder.LITTLE_ENDIAN)
        val entryCount = dirBytes.size / 128

        // Root entry (index 0) holds MiniStream
        if (entryCount > 0) {
            val rootStart = dirBuf.getInt(116)
            val rootSize = dirBuf.getInt(120)
            if (rootStart >= 0 && rootSize > 0) {
                miniStream = readChain(rootStart, rootSize)
            }
        }

        fun readMiniChain(startSec: Int, size: Int): ByteArray {
            val out = ByteArrayOutputStream()
            var sec = startSec
            var guard = 0
            while (sec >= 0 && sec < miniFat.size && out.size() < size && guard < 100000) {
                val off = sec * miniSectorSize
                if (off < 0 || off + miniSectorSize > miniStream.size) break
                val toWrite = minOf(miniSectorSize, size - out.size())
                out.write(miniStream, off, toWrite)
                sec = miniFat[sec]
                guard++
            }
            return out.toByteArray()
        }

        for (i in 1 until entryCount) {
            val base = i * 128
            val objType = dirBytes[base + 66].toInt() and 0xFF
            if (objType != 2) continue // 2 = Stream
            val nameLen = (dirBuf.getShort(base + 64).toInt() and 0xFFFF).coerceIn(0, 64)
            if (nameLen < 2) continue
            val name = String(dirBytes, base, nameLen - 2, Charsets.UTF_16LE)
            val startSec = dirBuf.getInt(base + 116)
            val size = dirBuf.getInt(base + 120)
            if (size <= 0 || startSec < 0) continue

            if (name == "Workbook" || name == "Book" || name == "WordDocument") {
                result[name] = if (size < miniStreamCutoff && miniStream.isNotEmpty()) {
                    readMiniChain(startSec, size)
                } else {
                    readChain(startSec, size)
                }
            }
        }
        return result
    }

    private fun parseBiff8Workbook(wb: ByteArray): String {
        val buf = ByteBuffer.wrap(wb).order(ByteOrder.LITTLE_ENDIAN)
        val sst = mutableListOf<String>()
        val rows = sortedMapOf<Int, MutableMap<Int, String>>()

        var pos = 0
        while (pos + 4 <= wb.size) {
            val recType = buf.getShort(pos).toInt() and 0xFFFF
            val recLen = buf.getShort(pos + 2).toInt() and 0xFFFF
            val recStart = pos + 4
            if (recStart + recLen > wb.size) break

            when (recType) {
                0x00FC -> {
                    // SST + possible CONTINUE (0x003C) chunks
                    val chunks = mutableListOf<Pair<Int, Int>>()
                    chunks.add(recStart to recLen)
                    var look = recStart + recLen
                    while (look + 4 <= wb.size) {
                        val nextType = buf.getShort(look).toInt() and 0xFFFF
                        val nextLen = buf.getShort(look + 2).toInt() and 0xFFFF
                        if (nextType == 0x003C && look + 4 + nextLen <= wb.size) {
                            chunks.add((look + 4) to nextLen)
                            look += 4 + nextLen
                        } else {
                            break
                        }
                    }
                    parseBiff8Sst(wb, chunks, sst)
                    pos = look
                    continue
                }
                0x00FD -> {
                    // LABELSST
                    if (recLen >= 10) {
                        val row = buf.getShort(recStart).toInt() and 0xFFFF
                        val col = buf.getShort(recStart + 2).toInt() and 0xFFFF
                        val sstIdx = buf.getInt(recStart + 6)
                        if (sstIdx in sst.indices) {
                            rows.getOrPut(row) { sortedMapOf() }[col] = sst[sstIdx]
                        }
                    }
                }
                0x0204 -> {
                    // LABEL
                    if (recLen >= 9) {
                        val row = buf.getShort(recStart).toInt() and 0xFFFF
                        val col = buf.getShort(recStart + 2).toInt() and 0xFFFF
                        val charCount = buf.getShort(recStart + 6).toInt() and 0xFFFF
                        val flags = wb[recStart + 8].toInt() and 0xFF
                        val isUtf16 = (flags and 0x01) != 0
                        val byteLen = if (isUtf16) charCount * 2 else charCount
                        if (recStart + 9 + byteLen <= wb.size) {
                            val txt = if (isUtf16) {
                                String(wb, recStart + 9, byteLen, Charsets.UTF_16LE)
                            } else {
                                String(wb, recStart + 9, byteLen, Charsets.ISO_8859_1)
                            }
                            rows.getOrPut(row) { sortedMapOf() }[col] = txt.trim()
                        }
                    }
                }
            }
            pos = recStart + recLen
        }

        val out = StringBuilder()
        for ((_, cols) in rows) {
            val vals = cols.values.map { it.trim() }.filter { it.isNotEmpty() }
            if (vals.size >= 2) {
                val pair = if (vals.size >= 3 && vals[0].matches(Regex("^\\d+[.)]?$"))) {
                    vals[1] to vals[2]
                } else {
                    vals[0] to vals[1]
                }
                out.appendLine("${pair.first}\t${pair.second}")
            } else if (vals.size == 1) {
                out.appendLine(vals[0])
            }
        }
        return out.toString()
    }

    private fun parseBiff8Sst(wb: ByteArray, chunks: List<Pair<Int, Int>>, outList: MutableList<String>) {
        if (chunks.isEmpty()) return
        var chunkIdx = 0
        var offsetInChunk = 8 // skip totalCount(4) + uniqueCount(4)

        val firstStart = chunks[0].first
        if (chunks[0].second < 8) return
        val uniqueCount = ByteBuffer.wrap(wb, firstStart + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int

        fun ensureBytes(): Boolean {
            while (chunkIdx < chunks.size && offsetInChunk >= chunks[chunkIdx].second) {
                chunkIdx++
                offsetInChunk = 0
            }
            return chunkIdx < chunks.size
        }

        fun readByte(): Int {
            if (!ensureBytes()) return -1
            val b = wb[chunks[chunkIdx].first + offsetInChunk].toInt() and 0xFF
            offsetInChunk++
            return b
        }

        fun readU16(): Int {
            val lo = readByte()
            val hi = readByte()
            if (lo < 0 || hi < 0) return -1
            return lo or (hi shl 8)
        }

        fun readI32(): Int {
            val b0 = readByte()
            val b1 = readByte()
            val b2 = readByte()
            val b3 = readByte()
            if (b3 < 0) return 0
            return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        }

        fun skipBytes(count: Int) {
            var left = count
            while (left > 0 && ensureBytes()) {
                val avail = chunks[chunkIdx].second - offsetInChunk
                val step = minOf(left, avail)
                offsetInChunk += step
                left -= step
            }
        }

        for (s in 0 until uniqueCount.coerceAtMost(50000)) {
            val charLen = readU16()
            if (charLen < 0) break
            var flags = readByte()
            if (flags < 0) break

            var isUtf16 = (flags and 0x01) != 0
            val hasRich = (flags and 0x08) != 0
            val hasExt = (flags and 0x04) != 0

            val richRuns = if (hasRich) readU16().coerceAtLeast(0) else 0
            val extBytes = if (hasExt) readI32().coerceAtLeast(0) else 0

            val sb = StringBuilder(charLen)
            var charsLeft = charLen
            while (charsLeft > 0) {
                if (chunkIdx < chunks.size && offsetInChunk >= chunks[chunkIdx].second) {
                    chunkIdx++
                    offsetInChunk = 0
                    if (chunkIdx >= chunks.size) break
                    // CONTINUE record starts with a 1-byte compression flag for split strings
                    val contFlag = readByte()
                    if (contFlag < 0) break
                    isUtf16 = (contFlag and 0x01) != 0
                }
                if (chunkIdx >= chunks.size) break
                val availBytes = chunks[chunkIdx].second - offsetInChunk
                val charSize = if (isUtf16) 2 else 1
                val canReadChars = minOf(charsLeft, availBytes / charSize)
                if (canReadChars <= 0) break
                val startPos = chunks[chunkIdx].first + offsetInChunk
                if (isUtf16) {
                    sb.append(String(wb, startPos, canReadChars * 2, Charsets.UTF_16LE))
                    offsetInChunk += canReadChars * 2
                } else {
                    sb.append(String(wb, startPos, canReadChars, Charsets.ISO_8859_1))
                    offsetInChunk += canReadChars
                }
                charsLeft -= canReadChars
            }

            if (richRuns > 0) skipBytes(richRuns * 4)
            if (extBytes > 0) skipBytes(extBytes)

            outList.add(sb.toString().trim())
        }
    }

    private fun extractLegacyDocText(wordStream: ByteArray): String {
        val utf16Result = extractUtf16Runs(wordStream)
        val asciiResult = extractAsciiRuns(wordStream)
        return if (utf16Result.lines().size >= asciiResult.lines().size) utf16Result else asciiResult
    }

    private fun extractReadableRuns(bytes: ByteArray): String {
        return extractUtf16Runs(bytes).ifBlank { extractAsciiRuns(bytes) }
    }

    private fun extractUtf16Runs(bytes: ByteArray): String {
        val out = StringBuilder()
        val current = StringBuilder()
        var i = 0
        while (i + 1 < bytes.size) {
            val ch = ((bytes[i].toInt() and 0xFF) or ((bytes[i + 1].toInt() and 0xFF) shl 8)).toChar()
            if (isWordChar(ch)) {
                current.append(ch)
            } else if (ch == '\r' || ch == '\n' || ch == '\u0007') {
                if (current.length >= 3) out.appendLine(current.toString().trim())
                current.clear()
            } else if (ch == '\t') {
                current.append('\t')
            } else {
                if (current.length >= 4) out.appendLine(current.toString().trim())
                current.clear()
            }
            i += 2
        }
        if (current.length >= 3) out.appendLine(current.toString().trim())
        return out.toString()
    }

    private fun extractAsciiRuns(bytes: ByteArray): String {
        val out = StringBuilder()
        val current = StringBuilder()
        for (b in bytes) {
            val code = b.toInt() and 0xFF
            val ch = code.toChar()
            if (code in 32..126) {
                current.append(ch)
            } else if (code == 13 || code == 10 || code == 7) {
                if (current.length >= 3) out.appendLine(current.toString().trim())
                current.clear()
            } else if (code == 9) {
                current.append('\t')
            } else {
                if (current.length >= 4) out.appendLine(current.toString().trim())
                current.clear()
            }
        }
        if (current.length >= 3) out.appendLine(current.toString().trim())
        return out.toString()
    }

    private fun isWordChar(ch: Char): Boolean {
        return ch.isLetterOrDigit() || ch == ' ' || ch == '-' || ch == '—' || ch == '–' ||
            ch == ',' || ch == ';' || ch == '/' || ch == '\'' || ch == 'ʻ' || ch == '’' ||
            ch == '.' || ch == '(' || ch == ')' || ch == ':' || ch == '='
    }

    private fun extractRtf(rtf: String): String {
        return rtf
            .replace(Regex("\\\\par\\b"), "\n")
            .replace(Regex("\\\\tab\\b"), "\t")
            .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "")
            .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
            .replace("{", "")
            .replace("}", "")
            .trim()
    }
}
