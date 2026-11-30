package com.campusconnect.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/** Résultat de l'analyse d'une date (jj/mm/aaaa) et d'une heure (hh:mm) saisies. */
data class ParsedStart(val millis: Long?, val dateError: String?, val timeError: String?)

/** Analyse stricte : « 31/02/2026 » ou « 25:00 » sont refusés. Partagé par les formulaires d'événements et de covoiturage. */
object DateTimeInput {
    private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

    fun parse(date: String, time: String, zone: ZoneId): ParsedStart {
        var dateError: String? = null
        var timeError: String? = null
        val day: LocalDate? = try {
            LocalDate.parse(date.trim(), DATE_FORMAT)
        } catch (e: DateTimeParseException) {
            dateError = "Date invalide (format jj/mm/aaaa)."
            null
        }
        val hour: LocalTime? = try {
            LocalTime.parse(time.trim(), TIME_FORMAT)
        } catch (e: DateTimeParseException) {
            timeError = "Heure invalide (format hh:mm)."
            null
        }
        val millis = if (day != null && hour != null) {
            LocalDateTime.of(day, hour).atZone(zone).toInstant().toEpochMilli()
        } else null
        return ParsedStart(millis, dateError, timeError)
    }
}
