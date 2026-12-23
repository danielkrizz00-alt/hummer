package com.example.myapplication.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import kotlin.math.max

/**
 * Pure-Kotlin binary FLAC metadata parser.
 *
 * Parses:
 * - Optional prepended ID3v2 header (including footer flag handling)
 * - Block Type 0 (STREAMINFO): exact sample rate, bit depth, channels, and duration
 * - Block Type 4 (VORBIS_COMMENT): embedded LYRICS / SYNCEDLYRICS / UNSYNCEDLYRICS,
 *   plus TITLE / ARTIST / ALBUM tags with multi-encoding decoding (UTF-8, UTF-16 LE/BE,
 *   Windows-1252 / ISO-8859-1 / Shift-JIS / GB18030) and metadata-leak sanitization.
 * - Block Type 6 (PICTURE): embedded front cover artwork (downsampled safely)
 */
object FlacMetadataParser {

    private const val BLOCK_TYPE_STREAMINFO = 0
    private const val BLOCK_TYPE_VORBIS_COMMENT = 4
    private const val BLOCK_TYPE_PICTURE = 6
    private const val MAX_VORBIS_BLOCK_BYTES = 8 * 1024 * 1024
    private const val MAX_PICTURE_BLOCK_BYTES = 16 * 1024 * 1024

    private val LRC_TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]""")
    private val ENHANCED_LRC_WORD_TAG_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val LRC_OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*\]""", RegexOption.IGNORE_CASE)
    private val LRC_META_TAG_REGEX = Regex("""^\s*\[([a-zA-Z#_][a-zA-Z0-9_#-]{0,24})\s*:[^\]]*\]\s*$""")
    private val USLT_PIPE_PREFIX_REGEX = Regex("""^[a-zA-Z]{2,3}\|\|""")
    private val USLT_BRACKET_LANG_REGEX = Regex("""^\[[a-zA-Z]{2,3}\]\s*""")
    private val VOICE_PREFIX_REGEX = Regex(
        """^(?:\[(?:v\d+|bg|x-bg|agent\d*|voice\d*|duet|male|female|chorus|vocal\d*)\s*:?\]|(?:v\d+|bg|x-bg|agent\d*|voice\d*|vocal\d*|ttm:agent)\s*:)\s*""",
        RegexOption.IGNORE_CASE
    )
    private val INLINE_VOICE_WRAPPER_REGEX = Regex(
        """\[(?:bg|x-bg|v\d+|agent\d*|voice\d*)\s*:\s*([^\]]*)\]""",
        RegexOption.IGNORE_CASE
    )
    private val PAREN_VOICE_PREFIX_REGEX = Regex(
        """\(\s*(?:bg|x-bg|v\d+|agent\d*|voice\d*)\s*:\s*""",
        RegexOption.IGNORE_CASE
    )
    private val ASS_STYLE_TAG_REGEX = Regex("""\{\\[^}]+\}""")
    private val HTML_XML_TAG_REGEX = Regex("""</?[a-zA-Z][^>]*>""")
    private val CONTROL_CHARS_REGEX = Regex("""[\u0000-\u001F\u007F]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")
    private val TTML_PARAGRAPH_REGEX = Regex(
        """<p\b([^>]*)>(.*?)</p>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val TTML_SPAN_REGEX = Regex(
        """<span\b([^>]*)>(.*?)</span>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val XML_BEGIN_ATTR_REGEX = Regex("""\bbegin\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val XML_END_ATTR_REGEX = Regex("""\bend\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val LEAKED_VORBIS_META_LINE_REGEX = Regex(
        """^\s*(?:REPLAYGAIN_[A-Z0-9_]+|METADATA_BLOCK_PICTURE|MUSICBRAINZ_[A-Z0-9_]+|ACOUSTID_[A-Z0-9_]+|ENCODER(?:_OPTIONS|_SETTINGS)?|ALBUMARTIST(?:SORT)?|ARTISTSORT|TITLESORT|ALBUMSORT|TRACKNUMBER|TRACKTOTAL|TOTALTRACKS|DISCNUMBER|DISCTOTAL|TOTALDISCS|COMPILATION|ISRC|BARCODE|CATALOGNUMBER|LABEL|PUBLISHER|COPYRIGHT|RELEASECOUNTRY|RELEASETYPE|MEDIA|SCRIPT|LANGUAGE|VENDOR|DATE|ORIGINALDATE|YEAR|GENRE|BPM|COMMENT|DESCRIPTION|PICTURE|COVERART(?:MIME)?|CUESHEET|MD5|TOOL|PERFORMER|COMPOSER|CONDUCTOR|LYRICIST|SYNCEDLYRICS|UNSYNCEDLYRICS|LYRICS|ITUNES[A-Z0-9_-]*|APPLE[A-Z0-9_-]*|SPOTIFY[A-Z0-9_-]*|TIDAL[A-Z0-9_-]*|QOBUZ[A-Z0-9_-]*|QQMUSIC[A-Z0-9_-]*|NETEASE[A-Z0-9_-]*|X-[A-Z0-9_-]+|OFFSET|LENGTH|SAMPLERATE|BITRATE|SOURCE|AUTHOR|TRANSLATOR|ROMANIZATION|TTM:[A-Z0-9_-]+)\s*[:=].*$""",
        RegexOption.IGNORE_CASE
    )
    private val BASE64_BLOB_REGEX = Regex("""^[A-Za-z0-9+/=]{80,}$""")
    private val SRT_INDEX_LINE_REGEX = Regex("""^\d{1,5}$""")
    private val SRT_TIMECODE_REGEX = Regex(
        """^(\d{2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*\d{2}:\d{2}:\d{2}[,.]\d{3}.*$"""
    )

    private val LYRICS_TAG_PRIORITY = listOf(
        "SYNCEDLYRICS",
        "LYRICS",
        "UNSYNCEDLYRICS",
        "UNSYNCED LYRICS",
        "LYRIC",
        "SYLT",
        "USLT"
    )

    fun parse(
        contentResolver: ContentResolver,
        uri: Uri,
        maxArtworkPx: Int = 720,
        includeArtwork: Boolean = true,
        knownFileSizeBytes: Long? = null
    ): FlacMetadataResult {
        return try {
            val fileSizeBytes = knownFileSizeBytes?.takeIf { it > 0L } ?: queryFileSizeBytes(contentResolver, uri)
            contentResolver.openInputStream(uri)?.use { raw ->
                parseStream(
                    input = BufferedInputStream(raw, 16 * 1024),
                    maxArtworkPx = maxArtworkPx,
                    includeArtwork = includeArtwork,
                    totalFileBytes = fileSizeBytes
                )
            } ?: FlacMetadataResult()
        } catch (_: Exception) {
            FlacMetadataResult()
        }
    }

    /**
     * Ultra-fast artwork-only FLAC extractor for Library thumbnails.
     * Skips ContentResolver file-size queries, STREAMINFO, and VORBIS_COMMENT blocks (including lyrics)
     * and returns immediately once the embedded Front Cover PICTURE block is decoded in RGB_565.
     */
    fun extractArtworkOnly(
        contentResolver: ContentResolver,
        uri: Uri,
        maxArtworkPx: Int = 180
    ): Bitmap? {
        return try {
            contentResolver.openInputStream(uri)?.use { raw ->
                extractArtworkFromStream(
                    input = BufferedInputStream(raw, 16 * 1024),
                    maxArtworkPx = maxArtworkPx
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractArtworkFromStream(input: InputStream, maxArtworkPx: Int): Bitmap? {
        val header = ByteArray(4)
        if (!readFully(input, header)) return null

        // Skip optional ID3v2 tag prepended before fLaC marker
        if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) {
            val restOfId3Header = ByteArray(6)
            if (!readFully(input, restOfId3Header)) return null
            val flags = restOfId3Header[1].toInt() and 0xFF
            val hasFooter = (flags and 0x10) != 0
            val synchSafeSize =
                ((restOfId3Header[2].toInt() and 0x7F) shl 21) or
                    ((restOfId3Header[3].toInt() and 0x7F) shl 14) or
                    ((restOfId3Header[4].toInt() and 0x7F) shl 7) or
                    (restOfId3Header[5].toInt() and 0x7F)
            val totalSkip = synchSafeSize.toLong() + if (hasFooter) 10L else 0L
            if (!skipFully(input, totalSkip)) return null
            if (!readFully(input, header)) return null
        }

        if (header[0] != 'f'.code.toByte() ||
            header[1] != 'L'.code.toByte() ||
            header[2] != 'a'.code.toByte() ||
            header[3] != 'C'.code.toByte()
        ) {
            return null
        }

        var fallbackArtworkBytes: ByteArray? = null
        val blockHeader = ByteArray(4)
        while (true) {
            if (!readFully(input, blockHeader)) break
            val isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val blockLength =
                ((blockHeader[1].toInt() and 0xFF) shl 16) or
                    ((blockHeader[2].toInt() and 0xFF) shl 8) or
                    (blockHeader[3].toInt() and 0xFF)

            if (blockType == 127) break

            if (blockType == BLOCK_TYPE_PICTURE && blockLength in 32..MAX_PICTURE_BLOCK_BYTES) {
                val data = ByteArray(blockLength)
                if (readFully(input, data)) {
                    val parsedPic = parsePictureBlock(data)
                    if (parsedPic != null) {
                        if (parsedPic.first == 3) {
                            // Front Cover found — stop reading stream immediately!
                            return decodeSampledBitmap(parsedPic.second, maxArtworkPx, preferRgb565 = true)
                        } else if (fallbackArtworkBytes == null) {
                            fallbackArtworkBytes = parsedPic.second
                        }
                    }
                }
            } else {
                if (!skipFully(input, blockLength.toLong())) break
            }

            if (isLast) break
        }

        return fallbackArtworkBytes?.let { decodeSampledBitmap(it, maxArtworkPx, preferRgb565 = true) }
    }

    private fun queryFileSizeBytes(contentResolver: ContentResolver, uri: Uri): Long? {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !c.isNull(idx)) {
                        val size = c.getLong(idx)
                        if (size > 0L) return size
                    }
                }
            }
        } catch (_: Exception) {
        }
        return try {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length.takeIf { it > 0L }
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseStream(
        input: InputStream,
        maxArtworkPx: Int = 720,
        includeArtwork: Boolean = true,
        totalFileBytes: Long? = null
    ): FlacMetadataResult {
        var bytesBeforeAudio = 0L
        val header = ByteArray(4)
        if (!readFully(input, header)) return FlacMetadataResult()
        bytesBeforeAudio += 4L

        // Skip optional ID3v2 tag prepended before fLaC marker
        if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) {
            val restOfId3Header = ByteArray(6)
            if (!readFully(input, restOfId3Header)) return FlacMetadataResult()
            bytesBeforeAudio += 6L
            val flags = restOfId3Header[1].toInt() and 0xFF
            val hasFooter = (flags and 0x10) != 0
            val synchSafeSize =
                ((restOfId3Header[2].toInt() and 0x7F) shl 21) or
                    ((restOfId3Header[3].toInt() and 0x7F) shl 14) or
                    ((restOfId3Header[4].toInt() and 0x7F) shl 7) or
                    (restOfId3Header[5].toInt() and 0x7F)
            val totalSkip = synchSafeSize.toLong() + if (hasFooter) 10L else 0L
            if (!skipFully(input, totalSkip)) return FlacMetadataResult()
            bytesBeforeAudio += totalSkip
            if (!readFully(input, header)) return FlacMetadataResult()
            bytesBeforeAudio += 4L
        }

        // Verify "fLaC" magic signature
        if (header[0] != 'f'.code.toByte() ||
            header[1] != 'L'.code.toByte() ||
            header[2] != 'a'.code.toByte() ||
            header[3] != 'C'.code.toByte()
        ) {
            return FlacMetadataResult(isFlacStream = false)
        }

        var technicalInfo: FlacTechnicalInfo? = null
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var trackNumber: Int? = null
        var discNumber: Int? = null
        val lyricsCandidates = linkedMapOf<String, String>()
        var bestArtworkBytes: ByteArray? = null
        var hasFrontCover = false

        val blockHeader = ByteArray(4)
        while (true) {
            if (!readFully(input, blockHeader)) break
            bytesBeforeAudio += 4L
            val isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val blockLength =
                ((blockHeader[1].toInt() and 0xFF) shl 16) or
                    ((blockHeader[2].toInt() and 0xFF) shl 8) or
                    (blockHeader[3].toInt() and 0xFF)

            if (blockType == 127) break
            bytesBeforeAudio += blockLength.toLong()

            when (blockType) {
                BLOCK_TYPE_STREAMINFO -> {
                    if (blockLength >= 34) {
                        val data = ByteArray(blockLength)
                        if (readFully(input, data)) {
                            technicalInfo = parseStreamInfo(data)
                        }
                    } else {
                        skipFully(input, blockLength.toLong())
                    }
                }

                BLOCK_TYPE_VORBIS_COMMENT -> {
                    if (blockLength in 8..MAX_VORBIS_BLOCK_BYTES) {
                        val data = ByteArray(blockLength)
                        if (readFully(input, data)) {
                            val comments = parseVorbisComments(data)
                            for ((rawKey, value) in comments) {
                                val normalizedKey = normalizeLyricsTagKey(rawKey)
                                when {
                                    rawKey == "TITLE" -> if (title.isNullOrBlank()) title = sanitizeSingleLineMeta(value)
                                    rawKey == "ARTIST" -> if (artist.isNullOrBlank()) artist = sanitizeSingleLineMeta(value)
                                    rawKey == "ALBUM" -> if (album.isNullOrBlank()) album = sanitizeSingleLineMeta(value)
                                    rawKey == "TRACKNUMBER" || rawKey == "TRACK" -> {
                                        if (trackNumber == null) trackNumber = TrackSorting.parseTrackOrDiscTag(value)
                                    }
                                    rawKey == "DISCNUMBER" || rawKey == "DISC" || rawKey == "TPOS" -> {
                                        if (discNumber == null) discNumber = TrackSorting.parseTrackOrDiscTag(value)
                                    }
                                    normalizedKey != null -> {
                                        if (value.isNotBlank() && !lyricsCandidates.containsKey(normalizedKey)) {
                                            lyricsCandidates[normalizedKey] = value
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        skipFully(input, blockLength.toLong())
                    }
                }

                BLOCK_TYPE_PICTURE -> {
                    if (includeArtwork && !hasFrontCover && blockLength in 32..MAX_PICTURE_BLOCK_BYTES) {
                        val data = ByteArray(blockLength)
                        if (readFully(input, data)) {
                            val parsedPic = parsePictureBlock(data)
                            if (parsedPic != null) {
                                if (parsedPic.first == 3) {
                                    bestArtworkBytes = parsedPic.second
                                    hasFrontCover = true
                                } else if (bestArtworkBytes == null) {
                                    bestArtworkBytes = parsedPic.second
                                }
                            }
                        }
                    } else {
                        skipFully(input, blockLength.toLong())
                    }
                }

                else -> {
                    if (!skipFully(input, blockLength.toLong())) break
                }
            }

            if (isLast) break
        }

        val resolvedLyrics = selectBestLyrics(lyricsCandidates)
        val bitmap = bestArtworkBytes?.let { decodeSampledBitmap(it, maxArtworkPx) }
        val durationMs = technicalInfo?.durationMs ?: 0L
        val computedBitrateKbps = if (totalFileBytes != null && totalFileBytes > 0L && durationMs > 0L) {
            val payloadBytes = (totalFileBytes - bytesBeforeAudio).takeIf { it > 0L } ?: totalFileBytes
            ((payloadBytes * 8L) / durationMs).toInt().takeIf { it > 0 }
        } else {
            null
        }
        val enrichedTech = technicalInfo?.copy(bitrateKbps = computedBitrateKbps)

        return FlacMetadataResult(
            isFlacStream = true,
            title = title,
            artist = artist,
            album = album,
            trackNumber = trackNumber,
            discNumber = discNumber,
            technicalInfo = enrichedTech,
            lyrics = resolvedLyrics,
            artworkBitmap = bitmap,
            bitrateKbps = computedBitrateKbps
        )
    }

    private fun normalizeLyricsTagKey(rawKey: String): String? {
        if (rawKey in LYRICS_TAG_PRIORITY) return rawKey
        // Support language-suffixed keys written by some taggers (e.g. LYRICS:ENG, UNSYNCEDLYRICS-ENG)
        val base = rawKey.substringBefore(':').substringBefore('-').trim()
        return if (base in LYRICS_TAG_PRIORITY) base else null
    }

    private fun parseStreamInfo(data: ByteArray): FlacTechnicalInfo {
        val b10 = data[10].toInt() and 0xFF
        val b11 = data[11].toInt() and 0xFF
        val b12 = data[12].toInt() and 0xFF
        val b13 = data[13].toInt() and 0xFF
        val b14 = data[14].toLong() and 0xFF
        val b15 = data[15].toLong() and 0xFF
        val b16 = data[16].toLong() and 0xFF
        val b17 = data[17].toLong() and 0xFF

        val sampleRateHz = (b10 shl 12) or (b11 shl 4) or ((b12 and 0xF0) ushr 4)
        val channels = ((b12 and 0x0E) ushr 1) + 1
        val bitDepth = (((b12 and 0x01) shl 4) or ((b13 and 0xF0) ushr 4)) + 1
        val totalSamples =
            ((b13.toLong() and 0x0F) shl 32) or
                (b14 shl 24) or
                (b15 shl 16) or
                (b16 shl 8) or
                b17

        val durationMs = if (sampleRateHz > 0) (totalSamples * 1000L) / sampleRateHz else 0L
        return FlacTechnicalInfo(
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            channels = channels,
            durationMs = durationMs
        )
    }

    private fun parseVorbisComments(data: ByteArray): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        var offset = 0
        if (offset + 4 > data.size) return result

        val vendorLength = readUInt32LE(data, offset)
        offset += 4
        if (vendorLength < 0 || offset + vendorLength > data.size) return result
        offset += vendorLength

        if (offset + 4 > data.size) return result
        val commentCount = readUInt32LE(data, offset)
        offset += 4
        if (commentCount <= 0) return result

        var idx = 0
        while (idx < commentCount) {
            idx++
            if (offset + 4 > data.size) break
            val commentLen = readUInt32LE(data, offset)
            offset += 4
            if (commentLen <= 0 || offset + commentLen > data.size) break

            val entryEnd = offset + commentLen
            // Find '=' (0x3D) in raw bytes first so non-UTF-8 value payloads never break key splitting
            var eqByteIdx = -1
            for (p in offset until entryEnd) {
                if (data[p] == '='.code.toByte()) {
                    eqByteIdx = p
                    break
                }
            }

            if (eqByteIdx > offset) {
                val keyBytes = data.copyOfRange(offset, eqByteIdx)
                val valueBytes = data.copyOfRange(eqByteIdx + 1, entryEnd)
                val key = String(keyBytes, StandardCharsets.US_ASCII)
                    .replace("\uFEFF", "")
                    .replace("\u0000", "")
                    .trim()
                    .uppercase()
                if (key.isNotEmpty() && key.all { it.code in 0x20..0x7E }) {
                    val value = decodeTextSmart(valueBytes)
                    result.add(key to value)
                }
            }
            offset = entryEnd
        }
        return result
    }

    /**
     * Decodes Vorbis comment byte payloads across UTF-8, UTF-16 LE/BE (with or without BOM),
     * and common legacy single-byte / CJK encodings so non-standard FLAC taggers never leak
     * garbled bytes, null padding, or replacement characters into lyrics.
     */
    internal fun decodeTextSmart(rawBytes: ByteArray): String {
        if (rawBytes.isEmpty()) return ""

        // Strip leading/trailing binary padding bytes when USLT encoding prefix byte (0..3) is leaked
        val bytes = stripLeakedId3UsltHeader(rawBytes)
        if (bytes.isEmpty()) return ""

        // 1. Check explicit BOMs
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }

        // 2. Detect BOM-less UTF-16 by checking alternating NUL byte distribution
        if (bytes.size >= 4 && bytes.size % 2 == 0) {
            var evenNulls = 0
            var oddNulls = 0
            val pairs = minOf(bytes.size / 2, 128)
            for (i in 0 until pairs) {
                if (bytes[i * 2] == 0.toByte()) evenNulls++
                if (bytes[i * 2 + 1] == 0.toByte()) oddNulls++
            }
            if (oddNulls > pairs * 0.45 && evenNulls < pairs * 0.15) {
                return String(bytes, StandardCharsets.UTF_16LE)
            }
            if (evenNulls > pairs * 0.45 && oddNulls < pairs * 0.15) {
                return String(bytes, StandardCharsets.UTF_16BE)
            }
        }

        // 3. Try strict UTF-8 (standard Vorbis encoding)
        tryDecodeStrict(bytes, StandardCharsets.UTF_8)?.let { return it }

        // 4. Fallback encodings frequently produced by Windows / legacy / CJK taggers
        val fallbackCharsets = listOf(
            "windows-1252",
            "GB18030",
            "Shift_JIS",
            "windows-1251",
            "ISO-8859-1"
        )
        for (name in fallbackCharsets) {
            val charset = try {
                Charset.forName(name)
            } catch (_: Exception) {
                null
            } ?: continue
            val decoded = tryDecodeStrict(bytes, charset)
            if (decoded != null && !decoded.contains('\uFFFD')) {
                return decoded
            }
        }

        return String(bytes, StandardCharsets.ISO_8859_1)
    }

    /**
     * Some taggers copy raw ID3v2 USLT frames directly into FLAC UNSYNCEDLYRICS:
     * `[encodingByte (0x00..0x03)][3-byte lang e.g. 'eng'][desc\0][lyrics...]`
     * or `[3-byte lang]['||'][lyrics...]`.
     */
    private fun stripLeakedId3UsltHeader(bytes: ByteArray): ByteArray {
        if (bytes.size < 6) return bytes
        val first = bytes[0].toInt() and 0xFF
        val isEncodingByte = first in 0..3
        val looksLikeLang =
            (bytes[1].toInt() in 'a'.code..'z'.code || bytes[1].toInt() in 'A'.code..'Z'.code) &&
                (bytes[2].toInt() in 'a'.code..'z'.code || bytes[2].toInt() in 'A'.code..'Z'.code) &&
                (bytes[3].toInt() in 'a'.code..'z'.code || bytes[3].toInt() in 'A'.code..'Z'.code)

        if (!isEncodingByte || !looksLikeLang) return bytes

        // UTF-16 encodings (1 = UTF-16 with BOM, 2 = UTF-16BE) use double-null terminator for description
        if (first == 1 || first == 2) {
            var i = 4
            while (i + 1 < bytes.size) {
                if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) {
                    val start = i + 2
                    if (start < bytes.size) {
                        val payload = bytes.copyOfRange(start, bytes.size)
                        return if (first == 2 && (payload.size < 2 || payload[0] != 0xFE.toByte())) {
                            byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + payload
                        } else {
                            payload
                        }
                    }
                    break
                }
                i += 2
            }
        } else {
            // Single-null description terminator (0 = ISO-8859-1, 3 = UTF-8)
            var i = 4
            while (i < bytes.size) {
                if (bytes[i] == 0.toByte()) {
                    val start = i + 1
                    if (start < bytes.size) {
                        return bytes.copyOfRange(start, bytes.size)
                    }
                    break
                }
                i++
            }
        }
        return bytes
    }

    private fun tryDecodeStrict(bytes: ByteArray, charset: Charset): String? {
        return try {
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun sanitizeSingleLineMeta(value: String): String {
        return value
            .replace("\uFEFF", "")
            .replace("\u0000", "")
            .replace(CONTROL_CHARS_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    /**
     * Returns Pair(pictureType, imageBytes)
     */
    private fun parsePictureBlock(data: ByteArray): Pair<Int, ByteArray>? {
        var offset = 0
        if (offset + 4 > data.size) return null
        val pictureType = readUInt32BE(data, offset)
        offset += 4

        if (offset + 4 > data.size) return null
        val mimeLen = readUInt32BE(data, offset)
        offset += 4
        if (mimeLen < 0 || offset + mimeLen > data.size) return null
        offset += mimeLen

        if (offset + 4 > data.size) return null
        val descLen = readUInt32BE(data, offset)
        offset += 4
        if (descLen < 0 || offset + descLen > data.size) return null
        offset += descLen

        // width (4) + height (4) + depth (4) + indexed colors (4)
        offset += 16
        if (offset + 4 > data.size) return null
        val picLen = readUInt32BE(data, offset)
        offset += 4
        if (picLen <= 0 || offset + picLen > data.size) return null

        val imageBytes = data.copyOfRange(offset, offset + picLen)
        return pictureType to imageBytes
    }

    private fun selectBestLyrics(candidates: Map<String, String>): TrackLyrics? {
        if (candidates.isEmpty()) return null

        // Prefer any tag that actually contains synced timestamps first
        for (tag in LYRICS_TAG_PRIORITY) {
            val raw = candidates[tag] ?: continue
            val parsed = parseLyricsText(raw, tag)
            if (parsed.isSynced && parsed.lines.isNotEmpty()) {
                return parsed
            }
        }
        // Fallback to plain unsynced lyrics in tag priority order
        for (tag in LYRICS_TAG_PRIORITY) {
            val raw = candidates[tag] ?: continue
            val parsed = parseLyricsText(raw, tag)
            if (parsed.lines.isNotEmpty()) {
                return parsed
            }
        }
        return null
    }

    fun parseLyricsText(raw: String, sourceTag: String? = null): TrackLyrics {
        val cleanedRaw = preCleanRawLyrics(raw)
        if (cleanedRaw.isEmpty()) {
            return TrackLyrics(emptyList(), isSynced = false, sourceTag = sourceTag)
        }

        // Handle TTML / XML timed lyrics embedded by some streaming FLAC rippers
        if (cleanedRaw.contains("<p", ignoreCase = true) && cleanedRaw.contains("begin=", ignoreCase = true)) {
            val ttmlLines = parseTtmlLyrics(cleanedRaw)
            if (ttmlLines.isNotEmpty()) {
                return TrackLyrics(
                    lines = ttmlLines.sortedBy { it.timestampMs },
                    isSynced = true,
                    sourceTag = sourceTag
                )
            }
        }

        // Handle SRT / WebVTT subtitle-style lyrics occasionally embedded in FLAC tags
        if (cleanedRaw.contains("-->")) {
            val srtLines = parseSrtLyrics(cleanedRaw)
            if (srtLines.isNotEmpty()) {
                return TrackLyrics(
                    lines = srtLines.sortedBy { it.timestampMs },
                    isSynced = true,
                    sourceTag = sourceTag
                )
            }
        }

        val offsetMs = LRC_OFFSET_REGEX.find(cleanedRaw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val syncedEntries = mutableListOf<Pair<Long, LyricLine?>>() // null LyricLine = explicit pause/end timestamp

        for (line in cleanedRaw.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (LRC_META_TAG_REGEX.matches(trimmed)) continue

            val matches = LRC_TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val rawBody = LRC_TIMESTAMP_REGEX.replace(trimmed, "").trim()
                val lyricText = cleanLyricLine(rawBody)

                if (lyricText.isEmpty()) {
                    // Explicit empty timestamp marker (e.g., "[00:34.00]") marks the end of the preceding line / start of a pause
                    for (match in matches) {
                        val markerMs = parseLrcMatchMs(match, offsetMs)
                        syncedEntries.add(markerMs to null)
                    }
                    continue
                }
                if (isLeakedMetadataLine(lyricText)) continue

                val isSingleTimestampLine = matches.size == 1
                for (match in matches) {
                    val lineStartMs = parseLrcMatchMs(match, offsetMs)
                    val (parsedWords, trailingEndMs) = if (isSingleTimestampLine) {
                        parseEnhancedLrcWords(rawBody, lineStartMs, offsetMs)
                    } else {
                        emptyList<LyricWord>() to null
                    }
                    syncedEntries.add(
                        lineStartMs to LyricLine(
                            timestampMs = lineStartMs,
                            text = lyricText,
                            endTimestampMs = trailingEndMs,
                            words = parsedWords
                        )
                    )
                }
            }
        }

        if (syncedEntries.any { it.second != null }) {
            val sortedEntries = syncedEntries.sortedBy { it.first }
            val resolvedLines = mutableListOf<LyricLine>()
            for ((ts, lineOrNull) in sortedEntries) {
                if (lineOrNull == null) {
                    // Attach pause/end marker to previous line if it has no explicit end yet
                    if (resolvedLines.isNotEmpty()) {
                        val last = resolvedLines.last()
                        val lastStart = last.timestampMs ?: 0L
                        if (last.endTimestampMs == null && ts > lastStart) {
                            resolvedLines[resolvedLines.lastIndex] = last.copy(endTimestampMs = ts)
                        }
                    }
                } else {
                    resolvedLines.add(lineOrNull)
                }
            }
            return TrackLyrics(
                lines = resolvedLines,
                isSynced = true,
                sourceTag = sourceTag
            )
        }

        // Plain unsynced lyrics with strict metadata-leak filtering and blank-line collapsing
        val plainLines = mutableListOf<LyricLine>()
        var previousWasBlank = true
        for (rawLine in cleanedRaw.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (!previousWasBlank) {
                    plainLines.add(LyricLine(timestampMs = null, text = ""))
                    previousWasBlank = true
                }
                continue
            }
            if (LRC_META_TAG_REGEX.matches(trimmed)) continue
            if (isLeakedMetadataLine(trimmed)) continue

            val cleaned = cleanLyricLine(trimmed)
            if (cleaned.isEmpty() || isLeakedMetadataLine(cleaned)) continue
            plainLines.add(LyricLine(timestampMs = null, text = cleaned))
            previousWasBlank = false
        }

        while (plainLines.isNotEmpty() && plainLines.last().text.isEmpty()) {
            plainLines.removeAt(plainLines.lastIndex)
        }

        return TrackLyrics(
            lines = plainLines,
            isSynced = false,
            sourceTag = sourceTag
        )
    }

    private fun preCleanRawLyrics(raw: String): String {
        var text = raw
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        // Remove control bytes & NUL padding while preserving newlines and tabs
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when {
                ch == '\n' || ch == '\t' -> sb.append(ch)
                ch == '\u0000' -> Unit
                ch.code < 0x20 || ch.code == 0x7F -> Unit
                ch == '\uFFFD' -> Unit
                else -> sb.append(ch)
            }
        }
        text = sb.toString().trim()

        // Strip common USLT prefixes like "eng||" or "[eng] "
        text = USLT_PIPE_PREFIX_REGEX.replaceFirst(text, "")
        text = USLT_BRACKET_LANG_REGEX.replaceFirst(text, "")

        // Strip literal escaped newlines from JSON/tagger dumps if no real newlines exist
        if (!text.contains('\n') && text.contains("\\n")) {
            text = text.replace("\\r\\n", "\n").replace("\\n", "\n")
        }

        return text.trim()
    }

    private fun cleanLyricLine(line: String): String {
        var cleaned = line
            .let { ENHANCED_LRC_WORD_TAG_REGEX.replace(it, "") }
            .let { ASS_STYLE_TAG_REGEX.replace(it, "") }
            .let { HTML_XML_TAG_REGEX.replace(it, "") }
            .let { INLINE_VOICE_WRAPPER_REGEX.replace(it, "$1") }
            .let { PAREN_VOICE_PREFIX_REGEX.replace(it, "(") }
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()

        // Strip stacked Apple Music / Enhanced LRC speaker/voice prefixes such as "v1:", "v2:", "bg:", "[v1]"
        var guard = 0
        while (guard < 4) {
            val next = VOICE_PREFIX_REGEX.replaceFirst(cleaned, "").trimStart()
            if (next == cleaned) break
            cleaned = next
            guard++
        }

        // Remove any leftover empty brackets/parens after stripping tags (e.g. "()" or "[]")
        if (cleaned == "()" || cleaned == "[]") return ""

        return cleaned
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    private fun isLeakedMetadataLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false
        if (LEAKED_VORBIS_META_LINE_REGEX.matches(trimmed)) return true
        // Long spaceless base64 / hex payload (e.g. leaked METADATA_BLOCK_PICTURE or binary blob)
        if (!trimmed.contains(' ') && BASE64_BLOB_REGEX.matches(trimmed)) return true
        // Pure XML / header prologues
        if (trimmed.startsWith("<?xml", ignoreCase = true) ||
            trimmed.startsWith("WEBVTT", ignoreCase = true) ||
            trimmed.startsWith("fLaC")
        ) {
            return true
        }
        // Excessively corrupted non-letter binary noise
        if (trimmed.length >= 24) {
            val symbolRatio = trimmed.count { !it.isLetterOrDigit() && !it.isWhitespace() && it !in ".,!?;:'\"-()[]&/" }
                .toFloat() / trimmed.length.toFloat()
            if (symbolRatio > 0.45f) return true
        }
        return false
    }

    private fun parseLrcMatchMs(match: MatchResult, offsetMs: Long): Long {
        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
        val fracRaw = match.groupValues[3]
        val millis = when (fracRaw.length) {
            0 -> 0L
            1 -> fracRaw.toLong() * 100L
            2 -> fracRaw.toLong() * 10L
            else -> fracRaw.take(3).toLong()
        }
        return max(0L, minutes * 60_000L + seconds * 1000L + millis - offsetMs)
    }

    /**
     * Extracts word-level timing from Enhanced LRC tags like:
     * `<00:12.00>Hello <00:12.45>world <00:13.20>`
     */
    private fun parseEnhancedLrcWords(
        rawBody: String,
        lineStartMs: Long,
        offsetMs: Long
    ): Pair<List<LyricWord>, Long?> {
        val tagMatches = ENHANCED_LRC_WORD_TAG_REGEX.findAll(rawBody).toList()
        if (tagMatches.isEmpty()) return emptyList<LyricWord>() to null

        val rawWords = mutableListOf<Pair<Long, String>>()
        var trailingEndMs: Long? = null

        // Text appearing before the first inline <mm:ss.xx> tag belongs to lineStartMs
        val leadingChunk = cleanLyricLine(rawBody.substring(0, tagMatches.first().range.first))
        if (leadingChunk.isNotEmpty()) {
            rawWords.add(lineStartMs to leadingChunk)
        }

        for (i in tagMatches.indices) {
            val tag = tagMatches[i]
            val tagMs = parseLrcMatchMs(tag, offsetMs)
            val contentStart = tag.range.last + 1
            val contentEnd = if (i + 1 < tagMatches.size) tagMatches[i + 1].range.first else rawBody.length
            val chunk = cleanLyricLine(rawBody.substring(contentStart, contentEnd))
            if (chunk.isNotEmpty()) {
                rawWords.add(tagMs to chunk)
            } else if (i == tagMatches.lastIndex && tagMs > lineStartMs) {
                trailingEndMs = tagMs
            }
        }

        if (rawWords.isEmpty()) return emptyList<LyricWord>() to trailingEndMs

        val words = buildList(rawWords.size) {
            for (i in rawWords.indices) {
                val (start, text) = rawWords[i]
                val nextStart = rawWords.getOrNull(i + 1)?.first ?: trailingEndMs
                add(
                    LyricWord(
                        startMs = start,
                        endMs = nextStart?.takeIf { it > start },
                        text = text
                    )
                )
            }
        }
        return words to trailingEndMs
    }

    private fun parseTtmlLyrics(raw: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        for (match in TTML_PARAGRAPH_REGEX.findAll(raw)) {
            val attrs = match.groupValues[1]
            val body = match.groupValues[2]
            val beginStr = XML_BEGIN_ATTR_REGEX.find(attrs)?.groupValues?.get(1) ?: continue
            val ts = parseClockTimestampMs(beginStr) ?: continue
            val endTs = XML_END_ATTR_REGEX.find(attrs)?.groupValues?.get(1)?.let { parseClockTimestampMs(it) }

            val words = mutableListOf<LyricWord>()
            for (span in TTML_SPAN_REGEX.findAll(body)) {
                val spanAttrs = span.groupValues[1]
                val spanBegin = XML_BEGIN_ATTR_REGEX.find(spanAttrs)?.groupValues?.get(1)
                    ?.let { parseClockTimestampMs(it) } ?: continue
                val spanEnd = XML_END_ATTR_REGEX.find(spanAttrs)?.groupValues?.get(1)
                    ?.let { parseClockTimestampMs(it) }
                val spanText = cleanLyricLine(span.groupValues[2].replace("\n", " "))
                if (spanText.isNotEmpty() && !isLeakedMetadataLine(spanText)) {
                    words.add(LyricWord(startMs = spanBegin, endMs = spanEnd, text = spanText))
                }
            }

            val text = if (words.isNotEmpty()) {
                words.joinToString(" ") { it.text }
            } else {
                cleanLyricLine(body.replace("\n", " "))
            }
            if (text.isNotEmpty() && !isLeakedMetadataLine(text)) {
                out.add(
                    LyricLine(
                        timestampMs = ts,
                        text = text,
                        endTimestampMs = endTs?.takeIf { it > ts },
                        words = words
                    )
                )
            }
        }
        return out
    }

    private fun parseClockTimestampMs(clock: String): Long? {
        val cleaned = clock.trim().removeSuffix("s")
        if (clock.trim().endsWith("s") && !clock.contains(':')) {
            return cleaned.toDoubleOrNull()?.let { (it * 1000.0).toLong().coerceAtLeast(0L) }
        }
        val parts = cleaned.split(':')
        return when (parts.size) {
            2 -> {
                val mins = parts[0].toLongOrNull() ?: return null
                val secs = parts[1].toDoubleOrNull() ?: return null
                ((mins * 60.0 + secs) * 1000.0).toLong().coerceAtLeast(0L)
            }
            3 -> {
                val hrs = parts[0].toLongOrNull() ?: return null
                val mins = parts[1].toLongOrNull() ?: return null
                val secs = parts[2].toDoubleOrNull() ?: return null
                (((hrs * 3600.0) + (mins * 60.0) + secs) * 1000.0).toLong().coerceAtLeast(0L)
            }
            else -> null
        }
    }

    private fun parseSrtLyrics(raw: String): List<LyricLine> {
        val lines = raw.lines()
        val result = mutableListOf<LyricLine>()
        var i = 0
        while (i < lines.size) {
            val trimmed = lines[i].trim()
            val match = SRT_TIMECODE_REGEX.matchEntire(trimmed)
            if (match != null) {
                val hrs = match.groupValues[1].toLongOrNull() ?: 0L
                val mins = match.groupValues[2].toLongOrNull() ?: 0L
                val secs = match.groupValues[3].toLongOrNull() ?: 0L
                val ms = match.groupValues[4].toLongOrNull() ?: 0L
                val startMs = ((hrs * 3600L + mins * 60L + secs) * 1000L) + ms
                i++
                val textParts = mutableListOf<String>()
                while (i < lines.size) {
                    val contentLine = lines[i].trim()
                    if (contentLine.isEmpty()) break
                    if (SRT_INDEX_LINE_REGEX.matches(contentLine) &&
                        i + 1 < lines.size &&
                        SRT_TIMECODE_REGEX.matches(lines[i + 1].trim())
                    ) {
                        break
                    }
                    val cleaned = cleanLyricLine(contentLine)
                    if (cleaned.isNotEmpty() && !isLeakedMetadataLine(cleaned)) {
                        textParts.add(cleaned)
                    }
                    i++
                }
                if (textParts.isNotEmpty()) {
                    result.add(LyricLine(timestampMs = startMs, text = textParts.joinToString(" ")))
                }
            } else {
                i++
            }
        }
        return result
    }

    private fun decodeSampledBitmap(
        bytes: ByteArray,
        maxDimPx: Int,
        preferRgb565: Boolean = false
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return null
            while (longest / (sampleSize * 2) >= maxDimPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                if (preferRgb565) {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun readUInt32LE(data: ByteArray, offset: Int): Int {
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readUInt32BE(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read == -1) return false
            total += read
        }
        return true
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long): Boolean {
        var remaining = bytesToSkip
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                if (input.read() == -1) return false
                remaining--
            }
        }
        return true
    }
}
