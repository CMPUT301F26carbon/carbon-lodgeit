/**
 * Cards.kt (Aditya)
 *
 * Cards, tags, chips, tiles and the campsite and lottery cards from our Figma.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Dusk surface card: #2D2A6E, radius 24, no outline.
 *
 * @author Aditya Nair
 */
@Composable
fun DuskCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    color: Color = LodgeItColors.Surface,
    shape: RoundedCornerShape = LodgeItShapes.Large,
    borderColor: Color? = null,
    spacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(shape)
            .background(color)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/**
 * Tag tones from the Figma Tag component.
 *
 * @property bg background colour.
 * @property fg text colour.
 *
 * @author Aditya Nair
 */
enum class TagTone(val bg: Color, val fg: Color) {
    BLUE(LodgeItColors.PrimaryContainer, LodgeItColors.OnPrimaryContainer),
    GREEN(LodgeItColors.GreenContainer, LodgeItColors.Green),
    AMBER(LodgeItColors.AmberContainer, LodgeItColors.Amber),
    CORAL(LodgeItColors.CoralContainer, Color(0xFFFFC2B6)),
    RED(LodgeItColors.DangerContainer, LodgeItColors.Danger),
    GREY(LodgeItColors.SurfaceSoft, LodgeItColors.TextSecondary),
    SOLID(LodgeItColors.Primary, LodgeItColors.OnPrimary),
}

/**
 * Tag: 24dp pill, Plus Jakarta Bold 11 uppercase with 0.8 letter spacing.
 *
 * @author Aditya Nair
 */
@Composable
fun StatusTag(text: String, tone: TagTone, modifier: Modifier = Modifier) {
    Box(modifier.height(24.dp).clip(LodgeItShapes.Pill).background(tone.bg).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
        Text(text.uppercase(), style = LodgeItType.Overline, color = tone.fg, maxLines = 1)
    }
}

/**
 * Chip styles used across the Figma screens.
 *
 * @author Aditya Nair
 */
enum class ChipStyle {
    /** Frosted chip on the sky (Explore vibes, search filters). */
    GLASS,
    /** Coral chip (selected vibe / selected tag). */
    CORAL,
    /** Dusk chip on a card (Chip component, default state). */
    DUSK,
    /** Lavender chip (Chip component, selected state). */
    SELECTED,
}

/**
 * Chip: 36dp pill, 16dp icon, Plus Jakarta SemiBold 12.
 *
 * @author Aditya Nair
 */
@Composable
fun LodgeItChip(text: String, style: ChipStyle, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) {
    val (bg, fg, stroke) = when (style) {
        ChipStyle.GLASS -> Triple(LodgeItColors.Tint, LodgeItColors.Text, LodgeItColors.TintStroke)
        ChipStyle.CORAL -> Triple(LodgeItColors.Coral, LodgeItColors.OnCoral, null)
        ChipStyle.DUSK -> Triple(LodgeItColors.Surface, LodgeItColors.Text, LodgeItColors.Outline)
        ChipStyle.SELECTED -> Triple(LodgeItColors.Primary, LodgeItColors.OnPrimary, null)
    }
    Row(
        modifier
            .height(36.dp)
            .clip(LodgeItShapes.Pill)
            .background(bg)
            .then(if (stroke != null) Modifier.border(1.dp, stroke, LodgeItShapes.Pill) else Modifier)
            .clickable(onClick = onClick)
            .padding(start = if (icon != null) 14.dp else 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) LodgeItIcon(icon, tint = fg, size = 16.dp)
        Text(text, style = LodgeItType.LabelSmall, color = fg, maxLines = 1)
    }
}

/**
 * Stat tile (details): #37347F, radius 16, value SemiBold 14 with 16dp icon, label Medium 11.
 *
 * @author Aditya Nair
 */
@Composable
fun InfoTile(@DrawableRes icon: Int, value: String, label: String, modifier: Modifier = Modifier) {
    // Tight padding and SemiBold 13 so Figma's "6 guests" / "Nov 1 – 15" fit three tiles on a 360dp phone.
    Column(modifier.clip(LodgeItShapes.Medium).background(LodgeItColors.SurfaceSoft).padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LodgeItIcon(icon, tint = LodgeItColors.TextSecondary, size = 15.dp)
            Text(value, style = LodgeItType.BodySmallStrong, color = LodgeItColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(label, style = LodgeItType.Caption, color = LodgeItColors.TextSecondary, maxLines = 1)
    }
}

/**
 * Label / value row: 16dp icon, Regular 12 label, SemiBold 12 value (lottery card rows).
 *
 * @author Aditya Nair
 */
@Composable
fun DetailRow(@DrawableRes icon: Int, label: String, value: String, labelColor: Color = LodgeItColors.OnPrimaryContainer) {
    Row(Modifier.fillMaxWidth().height(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LodgeItIcon(icon, tint = labelColor, size = 16.dp)
        Text(label, style = LodgeItType.BodySmall, color = labelColor, modifier = Modifier.weight(1f), maxLines = 1)
        Text(value, style = LodgeItType.BodySmallStrong, color = LodgeItColors.Text, textAlign = TextAlign.End, maxLines = 1)
    }
}

/**
 * Icon + text meta line (location, guests, email): 16dp icon, Regular 12.
 *
 * @author Aditya Nair
 */
@Composable
fun MetaItem(@DrawableRes icon: Int, text: String, color: Color = LodgeItColors.TextSecondary, modifier: Modifier = Modifier, iconTint: Color = color) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LodgeItIcon(icon, tint = iconTint, size = 16.dp)
        Text(text, style = LodgeItType.BodySmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Section header: Fraunces SemiBold 18/26, with an optional trailing action.
 *
 * @author Aditya Nair
 */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = LodgeItType.Title, color = LodgeItColors.Text, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

/**
 * Friendly empty state with an icon tile, title and message.
 *
 * @author Aditya Nair
 */
@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, message: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(LodgeItColors.PrimaryContainer), contentAlignment = Alignment.Center) {
            LodgeItIcon(icon, size = 28.dp)
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = LodgeItType.Title, color = LodgeItColors.Text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, style = LodgeItType.BodySmall, color = LodgeItColors.TextSecondary, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

/**
 * Avatar: #4E2F5C circle with a Dusk outline and white SemiBold initials.
 *
 * @author Aditya Nair
 */
@Composable
fun Avatar(initials: String, modifier: Modifier = Modifier, size: Dp = 36.dp, bg: Color = LodgeItColors.CoralContainer, fg: Color? = null) {
    Box(
        modifier.size(size).clip(CircleShape).background(bg).border(if (size > 40.dp) 3.dp else 2.dp, LodgeItColors.Surface, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials.ifBlank { "?" }, style = if (size > 40.dp) LodgeItType.TitleSmall else LodgeItType.LabelSmall, color = fg ?: if (size > 40.dp) LodgeItColors.Coral else LodgeItColors.Text)
    }
}

/**
 * Icon tile used in settings rows: 36dp, radius 12, #3E3A8A.
 *
 * @author Aditya Nair
 */
@Composable
fun IconTile(@DrawableRes icon: Int, modifier: Modifier = Modifier, bg: Color = LodgeItColors.PrimaryContainer, tint: Color = LodgeItColors.Text) {
    Box(modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) { LodgeItIcon(icon, tint = tint, size = 20.dp) }
}

/**
 * The status tag for a lottery at time [now].
 *
 * @author Aditya Nair
 */
@Composable
fun LotteryStatusTag(lottery: Lottery?, now: Long, modifier: Modifier = Modifier, openTone: TagTone = TagTone.GREEN) {
    when {
        lottery == null -> StatusTag("No lottery", TagTone.GREY, modifier)
        lottery.status == LotteryStatus.DRAWN -> StatusTag("Winners drawn", TagTone.CORAL, modifier)
        lottery.isUpcoming(now) -> StatusTag("Opens ${formatDay(lottery.registrationStart)}", TagTone.AMBER, modifier)
        lottery.isRegistrationOpen(now) -> StatusTag(closesIn(lottery, now), openTone, modifier)
        else -> StatusTag("Drawing winners", TagTone.AMBER, modifier)
    }
}

/**
 * Rating line: star, SemiBold 12 score, Regular 12 count in tertiary.
 *
 * @author Aditya Nair
 */
@Composable
fun RatingLine(rating: Double, count: Int, countLabel: String = "($count)") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LodgeItIcon(R.drawable.ic_star, size = 16.dp, tint = LodgeItColors.Star)
        Text("%.1f".format(rating), style = LodgeItType.BodySmallStrong, color = LodgeItColors.Text)
        Text(countLabel, style = LodgeItType.BodySmall, color = LodgeItColors.TextTertiary)
    }
}

/**
 * Campsite list card (Figma search result): 104dp tall, 84dp thumbnail (radius 16),
 * name SemiBold 14, location and "Max N" with rating, chevron. Summary for US 01.01.04.
 *
 * @author Aditya Nair
 */
@Composable
fun CampsiteListCard(
    campsite: Campsite, onClick: () -> Unit, modifier: Modifier = Modifier, thumb: Dp = 84.dp, distance: String? = null,
    title: String = campsite.name, place: String = campsite.location,
    below: (@Composable () -> Unit)? = null, status: (@Composable () -> Unit)? = null,
) {
    DuskCard(
        modifier.fillMaxWidth().testTag("campsite_card_${campsite.id}"),
        onClick = onClick,
        padding = PaddingValues(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (thumb < 80.dp) 12.dp else 14.dp)) {
            Box(Modifier.size(thumb).clip(LodgeItShapes.Medium)) { CampsiteImage(campsite.id, campsite.imageBase64) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, style = LodgeItType.BodyStrong, color = LodgeItColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MetaItem(R.drawable.ic_location, place)
                if (status != null) {
                    status()
                } else {
                    // Figma E-SEARCH: "Max 6  ★ 4.8 (126)" on one row.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetaItem(R.drawable.ic_group, "Max ${campsite.maxOccupancy}")
                        if (campsite.ratingCount > 0) RatingLine(campsite.rating, campsite.ratingCount)
                        else Text("New", style = LodgeItType.Caption, color = LodgeItColors.TextTertiary)
                    }
                    if (distance != null) MetaItem(R.drawable.ic_my_location, distance, LodgeItColors.TextTertiary)
                }
            }
            LodgeItIcon(R.drawable.ic_chevron_right, tint = LodgeItColors.TextSecondary, size = 20.dp)
        }
        below?.invoke()
    }
}

/**
 * Featured lottery card from the Explore carousel: 290x282, radius 24, scene art, info panel.
 *
 * @author Aditya Nair
 */
@Composable
fun FeaturedLotteryCard(campsite: Campsite, lottery: Lottery, now: Long, onClick: () -> Unit, modifier: Modifier = Modifier, distance: String? = null) {
    Box(modifier.size(width = 290.dp, height = 282.dp).clip(LodgeItShapes.Large).background(LodgeItColors.Surface).clickable(role = Role.Button, onClick = onClick).testTag("featured_${campsite.id}")) {
        CampsiteImage(campsite.id, lottery.imageBase64 ?: campsite.imageBase64, Modifier.fillMaxSize())
        LotteryStatusTag(lottery, now, Modifier.align(Alignment.TopEnd).padding(top = 16.dp, end = 14.dp), openTone = TagTone.SOLID)
        if (distance != null) Row(
            Modifier.align(Alignment.TopStart).padding(top = 16.dp, start = 14.dp).height(24.dp).clip(LodgeItShapes.Pill)
                .background(LodgeItColors.SkyTop.copy(alpha = 0.7f)).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LodgeItIcon(R.drawable.ic_my_location, tint = LodgeItColors.Text, size = 14.dp)
            Text(distance, style = LodgeItType.Caption, color = LodgeItColors.Text)
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .fillMaxWidth()
                .clip(LodgeItShapes.Medium)
                .background(LodgeItColors.Bar)
                .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(lottery.title, style = LodgeItType.TitleSmall, color = LodgeItColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("featured_title_${campsite.id}"))
                // Figma: coral meta icons; the guest count never truncates, the location gives way.
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetaItem(R.drawable.ic_location, if (lottery.name.isBlank()) campsite.location else "${campsite.name} · ${campsite.location}", LodgeItColors.TextSoft, Modifier.weight(1f, fill = false), iconTint = LodgeItColors.Coral)
                    MetaItem(R.drawable.ic_group, "Up to ${campsite.maxOccupancy}", LodgeItColors.TextSoft, iconTint = LodgeItColors.Coral)
                }
            }
            PrimaryButton("View", onClick, Modifier.testTag("featured_view_${campsite.id}"), size = ButtonSize.SMALL)
        }
    }
}

/**
 * Carousel dots: active 18x6, inactive 6x6 at 35% white, 6dp apart.
 *
 * @author Aditya Nair
 */
@Composable
fun CarouselDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            Box(Modifier.size(width = if (i == current) 18.dp else 6.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == current) Color.White else Color(0x59FFFFFF)))
        }
    }
}

/**
 * Thin divider (#4A4790) used inside cards.
 *
 * @author Aditya Nair
 */
@Composable
fun CardDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(LodgeItColors.Outline))
}
