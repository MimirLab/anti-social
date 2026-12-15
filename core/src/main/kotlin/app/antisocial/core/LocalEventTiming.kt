/* anti social, GPL-3.0-or-later. Use the selected area's calendar, even on a trip. */
package app.antisocial.core

import java.time.*

object LocalEventTiming {
    // Floating publisher times need a known zone for a handoff to another app.
    // Do not invent an instant for a skipped or ambiguous local clock reading.
    fun instant(time:LocalEventTime,area:LocalArea?):Instant? {
        if(time.allDay)return null
        return runCatching {
            val parsed=java.time.format.DateTimeFormatter.ISO_DATE_TIME.parse(time.value)
            if(parsed.isSupported(java.time.temporal.ChronoField.INSTANT_SECONDS))Instant.from(parsed)
            else {
                val local=LocalDateTime.from(parsed)
                val zone=ZoneId.of(time.zoneId ?: area?.zoneId ?: return null)
                local.toInstant(zone.rules.getValidOffsets(local).singleOrNull() ?: return null)
            }
        }.getOrNull()
    }

    fun date(time:LocalEventTime,area:LocalArea?):LocalDate? {
        val zone=area?.zoneId ?: time.zoneId
        return if(time.allDay||zone==null)time.date()
            else instant(time,area)?.atZone(ZoneId.of(zone))?.toLocalDate() ?: time.date()
    }

    fun stopped(event:LocalEvent)=event.status.lowercase() in setOf("cancelled","canceled","postponed")
    fun ended(event:LocalEvent,area:LocalArea?,now:Long):Boolean {
        if(event.start.allDay) {
            val day=(event.end?.takeIf {it.allDay} ?: event.start).date() ?: return false
            return day<(area?.today(now) ?: Instant.ofEpochMilli(now).atZone(event.start.zoneId?.let(ZoneId::of) ?: ZoneId.systemDefault()).toLocalDate())
        }
        val until=instant(event.end ?: return false,area) ?: return false
        return until.toEpochMilli()<=now && until>(instant(event.start,area) ?: return false)
    }

    /** The evening is 5 pm through local midnight. Include an earlier start
     * only when the publisher actually states an overlapping end. */
    fun tonight(event:LocalEvent,area:LocalArea,now:Long):Boolean {
        val zone=(area.zoneId ?: event.start.zoneId)?.let(ZoneId::of)
        val today=area.today(now)
        if(zone==null) {
            // A floating local time can still be filtered by clock face.
            val start=runCatching {LocalDateTime.parse(event.start.value)}.getOrNull() ?: return false
            val end=runCatching {LocalDateTime.parse(event.end?.value ?: "")}.getOrNull()
            return start<today.plusDays(1).atStartOfDay() &&
                (start>=today.atTime(17,0)||end!=null&&end>today.atTime(17,0))
        }
        val evening=today.atTime(17,0).atZone(zone).toInstant()
        val start=instant(event.start,area) ?: return false
        if(start>=today.plusDays(1).atStartOfDay(zone).toInstant())return false
        return start>=evening || (event.end?.let {instant(it,area)} ?: return false)>evening
    }

    data class CalendarTimes(val start:Long,val end:Long?,val allDay:Boolean)
    fun calendar(event:LocalEvent,area:LocalArea?):CalendarTimes? {
        if(stopped(event)||event.online)return null
        if(event.start.allDay) {
            // LocalEvent uses inclusive dates. Android's calendar uses the
            // first excluded midnight and UTC dates for all-day entries.
            val first=event.start.date() ?: return null
            val last=event.end?.takeIf {it.allDay}?.date() ?: first
            if(last<first)return null
            return CalendarTimes(first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                last.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),true)
        }
        val first=instant(event.start,area)?.toEpochMilli() ?: return null
        val end=event.end?.let {instant(it,area)?.toEpochMilli()}?.takeIf {it>first}
        return CalendarTimes(first,end,false)
    }
}
