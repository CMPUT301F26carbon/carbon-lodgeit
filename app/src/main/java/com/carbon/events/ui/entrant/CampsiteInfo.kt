/**
 * CampsiteInfo.kt (Ansh)
 *
 * The parts of a campsite's details page under its name: what it offers and who hosts it, when
 * guests can stay, its rules and cancellation policy, "Notify me", and the
 * link to report it.
 *
 * Stories in this file:
 *   Ansh - US 01.01.05 campsite details (rules, cancellation policy, availability, owner)
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * The description, then amenities, vibe tags and the host, each shown when the owner filled it in.
 *
 * @author Ansh Rajput
 */
@Composable
fun CampsiteAbout(site: Campsite) {
    Column(Modifier.fillMaxWidth().testTag("details_about"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (site.description.isNotBlank()) Text(site.description, style = LodgeItType.BodySmall, color = LodgeItColors.TextSecondary)
        if (site.amenities.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("details_amenities")) {
            Text("Amenities", style = LodgeItType.BodySmallStrong, color = LodgeItColors.Text)
            Text(site.amenities, style = LodgeItType.BodySmall, color = LodgeItColors.TextSecondary)
        }
        if (site.tags.isNotEmpty()) FlowRow(
            Modifier.testTag("details_tags"), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) { site.tags.forEach { StatusTag(it, TagTone.BLUE) } }
        if (site.ownerName.isNotBlank()) MetaItem(R.drawable.ic_person, "Hosted by ${site.ownerName}", modifier = Modifier.testTag("details_host"))
    }
}

/**
 * When guests can stay: the lottery's booking period, the nights a winner may book, check-in and
 * check-out times and the price. Shown to everyone, before joining or winning.
 *
 * @author Ansh Rajput
 */
@Composable
fun StayInfoCard(site: Campsite, lottery: Lottery?) {
    DuskCard(Modifier.fillMaxWidth().testTag("details_stay"), color = LodgeItColors.SurfaceSoft, spacing = 8.dp) {
        Text("Availability", style = LodgeItType.BodyStrong, color = LodgeItColors.Text)
        DetailRow(
            R.drawable.ic_calendar, "Stays",
            lottery?.takeIf { it.hasBookingPeriod }?.let { formatStay(it.bookingStartDay!!, it.bookingEndDay!!).substringBefore(" ·") } ?: "Set with the next lottery",
            labelColor = LodgeItColors.TextSecondary,
        )
        DetailRow(R.drawable.ic_clock, "Nights per stay", if (site.minNights == site.maxNights) "${site.minNights}" else "${site.minNights} – ${site.maxNights}", labelColor = LodgeItColors.TextSecondary)
        DetailRow(R.drawable.ic_event_check, "Check-in · out", "${site.checkInTime} · ${site.checkOutTime}", labelColor = LodgeItColors.TextSecondary)
        DetailRow(R.drawable.ic_money, "Price", "$${site.pricePerNight} per night", labelColor = LodgeItColors.TextSecondary)
    }
}

/**
 * The campsite's rules and cancellation policy, as on the rules sheet before booking (Figma E-RULES).
 *
 * @author Ansh Rajput
 */
@Composable
fun RulesAndPolicy(site: Campsite) {
    DuskCard(Modifier.fillMaxWidth().testTag("details_rules"), color = LodgeItColors.SurfaceSoft, spacing = 8.dp) {
        Text("Rules", style = LodgeItType.BodyStrong, color = LodgeItColors.Text)
        rulesList(site.rules.ifBlank { DEFAULT_RULES }, site).forEach { rule ->
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(LodgeItColors.GreenContainer), contentAlignment = Alignment.Center) {
                    LodgeItIcon(R.drawable.ic_check, size = 12.dp, tint = LodgeItColors.Green)
                }
                Text(rule, style = LodgeItType.BodySmall, color = LodgeItColors.Text)
            }
        }
    }
    DuskCard(Modifier.fillMaxWidth().testTag("details_policy"), color = LodgeItColors.SurfaceSoft, spacing = 6.dp) {
        Text("Cancellation · ${site.cancellation.label}", style = LodgeItType.BodyStrong, color = LodgeItColors.Text)
        Text("${site.cancellation.summary} $CANCELLATION_POLICY", style = LodgeItType.BodySmall, color = LodgeItColors.TextSecondary)
    }
}

/**
 * "Report this campsite" (Figma E-REPORT), at the foot of the details page.
 *
 * @author Ansh Rajput
 */
@Composable
fun ReportLink(onReport: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        LodgeItIcon(R.drawable.ic_warning, tint = LodgeItColors.TextSecondary, size = 16.dp)
        TextLinkButton("Report this campsite", onReport, Modifier.testTag("details_report"), color = LodgeItColors.TextSecondary)
    }
}

/** "Nov 1 – 15", or "Oct 28 – Nov 3" across months (Figma tile). */
internal fun shortRange(from: Long, until: Long): String {
    val a = java.time.LocalDate.ofEpochDay(from); val b = java.time.LocalDate.ofEpochDay(until)
    val m = java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.CANADA)
    // Across months only the first night fits the tile ("Oct 21").
    return if (a.month == b.month) "${a.format(m)} ${a.dayOfMonth} – ${b.dayOfMonth}" else "${a.format(m)} ${a.dayOfMonth}"
}

/**
 * Figma E-NO-LOTTERY-NOTIFY: "Notify me" when this campsite opens a lottery.
 *
 * @author Ansh Rajput
 */
@Composable
fun NotifyMeCard(on: Boolean, onToggle: () -> Unit) {
    DuskCard(Modifier.fillMaxWidth().testTag("details_follow"), padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), color = LodgeItColors.PrimaryContainer, shape = RoundedCornerShape(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(R.drawable.ic_bell)
            Column(Modifier.weight(1f)) {
                Text("Notify me", style = LodgeItType.BodyStrong, color = LodgeItColors.Text)
                Text(if (on) "We'll tell you when a lottery opens here." else "Get a notification when a lottery opens.", style = LodgeItType.BodySmall, color = LodgeItColors.OnPrimaryContainer)
            }
            androidx.compose.material3.Switch(
                on, { onToggle() }, Modifier.testTag("details_follow_switch"),
                colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = LodgeItColors.OnPrimary, checkedTrackColor = LodgeItColors.Primary),
            )
        }
    }
}

