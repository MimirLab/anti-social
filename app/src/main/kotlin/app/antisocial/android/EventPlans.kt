/* anti social, GPL-3.0-or-later. Plan an outing without granting calendar or location access. */
package app.antisocial.android

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.antisocial.core.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** One local clock per visible deck, independent of searches and publisher refreshes. */
@Composable internal fun rememberOutingTime(enabled:Boolean):Long {
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycle,enabled) {
        if(enabled) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while(true) {
                now=System.currentTimeMillis()
                delay(60_000L-now%60_000L)
            }
        }
    }
    return now
}

@Composable internal fun OutingDay(day:LocalDate,today:LocalDate?,tonight:Boolean) {
    val date=day.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
    val label=when(day) {
        today -> if(tonight)"Tonight · From 5 pm" else "Today · $date"
        today?.plusDays(1) -> "Tomorrow · $date"
        else -> date
    }
    Row(Modifier.fillMaxWidth().padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.semantics { heading() },color=MaterialTheme.colorScheme.primary,
            style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold)
        HorizontalDivider(Modifier.weight(1f),color=MaterialTheme.colorScheme.outlineVariant)
    }
}

internal fun outingCountdown(event:LocalEvent,area:LocalArea?,now:Long):String? {
    if(LocalEventTiming.stopped(event)||event.online)return null
    val first=LocalEventTiming.instant(event.start,area)?.toEpochMilli() ?: return null
    val until=event.end?.let {LocalEventTiming.instant(it,area)}?.toEpochMilli()
    val minutes=(first-now+59_999L)/60_000L
    return when {
        first<=now && until!=null && until>now -> "Happening now"
        first<=now && until==null -> "Start time passed"
        first>now && minutes in 1..60 -> "In $minutes min"
        else -> null
    }
}

private fun placeLine(event:LocalEvent):String {
    val location=listOf(event.venue,event.address).filter(String::isNotBlank).distinct().joinToString(", ")
    return if(event.locality.isBlank()||location.contains(event.locality,ignoreCase=true))location
        else listOf(location,event.locality).filter(String::isNotBlank).joinToString(", ")
}

// Only a published, usable destination may leave the app. Never use the
// search area's centre as a stand-in for the venue or supply an origin.
internal fun eventMapIntent(event:LocalEvent):Intent? {
    if(event.online||LocalEventTiming.stopped(event))return null
    val point=event.point?.takeIf {it.valid()&&(it.latitude!=0.0||it.longitude!=0.0)}
    val query=when {
        point!=null -> "${point.latitude},${point.longitude}"
        LocalDiscoveryMerge.street(event.address)!=null -> placeLine(event)
        else -> return null
    }
    return Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q="+Uri.encode(query)))
}

internal fun eventCalendarIntent(event:LocalEvent,area:LocalArea?,source:String?):Intent? {
    val times=LocalEventTiming.calendar(event,area) ?: return null
    return Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI).apply {
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,times.start)
        times.end?.let {putExtra(CalendarContract.EXTRA_EVENT_END_TIME,it)}
        putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY,times.allDay)
        putExtra(CalendarContract.Events.TITLE,event.title)
        putExtra(CalendarContract.Events.EVENT_LOCATION,placeLine(event))
        val note=listOf(event.price,event.age,source.orEmpty()).filter(String::isNotBlank).joinToString("\n")
        if(note.isNotEmpty())putExtra(CalendarContract.Events.DESCRIPTION,note)
    }
}

internal fun eventShareText(event:LocalEvent,area:LocalArea?,source:String?):String {
    val zone=if(event.start.allDay) null else area?.zoneId ?: event.start.zoneId
    val status=event.status.takeUnless {it=="scheduled"||it.isBlank()}?.uppercase()
    return listOfNotNull(listOfNotNull(status,event.title).joinToString(" · "),
        listOfNotNull(eventTime(event,area),zone).joinToString(" · "),placeLine(event),
        listOf(event.price,event.age).filter(String::isNotBlank).joinToString(" · "),source)
        .filter(String::isNotBlank).joinToString("\n")
}

@Composable internal fun EventPlanActions(event:LocalEvent,area:LocalArea?,source:String?) {
    val context=LocalContext.current
    val now=rememberOutingTime(true)
    val ended=LocalEventTiming.ended(event,area,now)
    val map=remember(event,ended) {if(ended)null else eventMapIntent(event)}
    val calendar=remember(event,area,source,ended) {if(ended)null else eventCalendarIntent(event,area,source)}
    fun launch(intent:Intent,missing:String) {
        try {
            context.startActivity(intent)
        } catch (_:ActivityNotFoundException) {
            Toast.makeText(context,missing,Toast.LENGTH_SHORT).show()
        } catch (_:SecurityException) {
            Toast.makeText(context,"Android couldn’t open that app.",Toast.LENGTH_SHORT).show()
        }
    }
    Row(Modifier.fillMaxWidth().testTag("Outing actions"),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        if(map!=null) PlanAction("Map",Icons.Rounded.Map) {launch(map,"No map app available.")}
        if(calendar!=null) PlanAction("Calendar",Icons.Rounded.EventAvailable) {launch(calendar,"No calendar app available.")}
        PlanAction("Share",Icons.Rounded.Share) {
            val send=Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT,eventShareText(event,area,source))
            launch(Intent.createChooser(send,null),"No sharing app available.")
        }
    }
}

@Composable private fun RowScope.PlanAction(label:String,icon:ImageVector,onClick:()->Unit) {
    Surface(onClick=onClick,modifier=Modifier.weight(1f).testTag("Outing $label"),shape=RoundedCornerShape(18.dp),
        color=MaterialTheme.colorScheme.secondaryContainer,contentColor=MaterialTheme.colorScheme.onSecondaryContainer) {
        Column(Modifier.padding(vertical=11.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Icon(icon,null,Modifier.size(21.dp))
            Text(label,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold)
        }
    }
}
