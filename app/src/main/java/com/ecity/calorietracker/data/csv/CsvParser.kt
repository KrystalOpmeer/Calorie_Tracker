package com.ecity.calorietracker.data.csv

import java.io.Reader

/**
 * Minimal RFC 4180 CSV parser: quoted fields may contain commas, line breaks and
 * doubled quotes (""). Handles CRLF/LF line endings and a leading UTF-8 BOM.
 */
object CsvParser {

    /** Lazily parses all records from [reader]. Blank lines are skipped. */
    fun parse(reader: Reader): Sequence<List<String>> = sequence {
        val fields = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var atFieldStart = true
        var first = true

        fun endField() {
            fields.add(field.toString())
            field.setLength(0)
            atFieldStart = true
        }

        while (true) {
            val code = reader.read()
            if (code == -1) break
            var c = code.toChar()
            if (first) {
                first = false
                if (c == '﻿') continue
            }
            if (inQuotes) {
                if (c == '"') {
                    val next = reader.read()
                    if (next == '"'.code) {
                        field.append('"')
                    } else {
                        inQuotes = false
                        if (next == -1) break
                        c = next.toChar()
                        // fall through to handle the character after the closing quote
                        when (c) {
                            ',' -> endField()
                            '\n' -> {
                                endField()
                                yield(fields.toList()); fields.clear()
                            }
                            '\r' -> Unit
                            else -> field.append(c)
                        }
                    }
                } else {
                    field.append(c)
                }
                continue
            }
            when (c) {
                '"' -> if (atFieldStart && field.isEmpty()) {
                    inQuotes = true
                    atFieldStart = false
                } else {
                    field.append(c)
                }
                ',' -> endField()
                '\r' -> Unit
                '\n' -> {
                    endField()
                    if (!(fields.size == 1 && fields[0].isEmpty())) yield(fields.toList())
                    fields.clear()
                }
                else -> {
                    atFieldStart = false
                    field.append(c)
                }
            }
        }
        if (field.isNotEmpty() || fields.isNotEmpty()) {
            endField()
            if (!(fields.size == 1 && fields[0].isEmpty())) yield(fields.toList())
        }
    }

    fun parse(text: String): List<List<String>> = parse(text.reader()).toList()
}
