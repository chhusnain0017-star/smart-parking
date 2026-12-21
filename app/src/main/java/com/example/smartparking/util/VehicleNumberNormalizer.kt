package com.example.smartparking.util

import java.util.Locale

object VehicleNumberNormalizer {

    /**
     * Normalizes a raw vehicle number for consistent database matching and lookup.
     * Example: "abc - 12345 " -> "ABC12345"
     */
    fun normalize(rawNumber: String): String {
        return rawNumber
            .trim()
            .uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9]"), "")
    }

    /**
     * Formats a raw vehicle number for user display.
     * Example: "abc12345" -> "ABC 12345"
     */
    fun formatDisplay(rawNumber: String): String {
        val cleaned = rawNumber.trim().uppercase(Locale.ROOT)
        // If it already has spaces and is nicely formatted, keep it neat
        if (cleaned.contains(" ")) {
            return cleaned.replace(Regex("\\s+"), " ")
        }
        // Split letters and numbers if combined without space
        val letters = cleaned.takeWhile { it.isLetter() }
        val rest = cleaned.drop(letters.length)
        return if (letters.isNotEmpty() && rest.isNotEmpty()) {
            "$letters $rest"
        } else {
            cleaned
        }
    }

    /**
     * Attempts to extract a vehicle registration number from a scanned QR code or OCR text.
     */
    fun extractVehicleNumber(scannedText: String): String {
        val trimmed = scannedText.trim()
        
        // If text contains JSON or key-value pairs (e.g. {"plate": "ABC12345"})
        val plateRegex = Regex("(?i)(?:plate|vehicle|reg|number)[\"\\s:]+([A-Z0-9\\s-]+)")
        val match = plateRegex.find(trimmed)
        if (match != null && match.groupValues.size > 1) {
            return formatDisplay(match.groupValues[1])
        }

        // Standard alphanumeric match for UAE / International plates
        val alphaNumericPattern = Regex("[A-Za-z0-9\\s-]{3,12}")
        val simpleMatch = alphaNumericPattern.find(trimmed)
        if (simpleMatch != null) {
            return formatDisplay(simpleMatch.value)
        }

        return formatDisplay(trimmed)
    }
}