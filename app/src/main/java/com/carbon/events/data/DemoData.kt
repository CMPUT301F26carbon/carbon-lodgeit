/**
 * DemoData.kt (Rayner)
 *
 * Purpose: What a build without Firebase starts with, so anyone can try the app without an account:
 * campsites, a lottery to join, one about to be drawn, a win to book, a past stay to review, a chat,
 * and a camper and an owner to sign in as. Every person and message here is made up.
 *
 * Outstanding issues: nothing is saved; closing the app starts the demo again.
 */
package com.carbon.events

/**
 * The offline demo's people, campsites and lotteries.
 *
 * @author Rayner Dcunha
 */
object DemoData {
    /** The password both demo people sign in with; they exist only in the offline build's memory. */
    const val PASSWORD = "campfire-demo"

    /** How long after the app opens the demo's first draw runs. */
    const val DRAW_AFTER_MS = 3 * 60_000L

    private const val CAMPER = "demo-camper"
    private const val OWNER = "demo-owner"
    private const val OWNER_NAME = "Aspen Ridge Camps"
    private const val CAMPER_NAME = "Maya Chen"
    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR

    private val others = listOf(
        "Liam Okafor", "Sofia Rossi", "Noah Singh", "Ethan Moreau", "Priya Patel", "Akshat Kumar", "Jordan Lee",
        "Hana Suzuki", "Omar Farah", "Chloe Tremblay", "Lucas Berg", "Amara Diallo", "Wren Cardinal", "Mateo Cruz",
    )

    /** The email the demo's [role] signs in with. */
    fun email(role: Role): String = if (role == Role.OWNER) "owner@demo.lodgeit" else "camper@demo.lodgeit"

    /** Sign-in accounts for the demo's camper and owner, starting signed out. */
    fun auth(): InMemoryAuth = InMemoryAuth(null).apply {
        addLogin(CAMPER, email(Role.ENTRANT), PASSWORD)
        addLogin(OWNER, email(Role.OWNER), PASSWORD)
    }

    /** Everything the demo starts with at [now]. */
    fun snapshot(now: Long): LodgeItSnapshot {
        val today = dayOf(now)
        val ratings = ratings(now)
        val sites = campsites(now).map { site ->
            val stars = ratings.filter { it.campsiteId == site.id }.map { it.stars }
            if (stars.isEmpty()) site else site.copy(rating = stars.average(), ratingCount = stars.size)
        }
        fun lottery(site: String, key: String, name: String, opens: Long, closes: Long, winners: Int, from: Int, until: Int, spots: Int = 1) = Lottery(
            "$site/$key", site, sites.first { it.id == site }.name, OWNER, now + opens, now + closes, winners,
            bookingStartDay = today + from, bookingEndDay = today + until, name = name, hostId = OWNER, spots = spots,
        )
        val open = lottery("two-jack", "winter", "Winter weekends", -2 * DAY, 3 * DAY, 4, 5, 19)
        val closing = lottery("lake-louise", "new-year", "New Year on the river", -4 * DAY, DRAW_AFTER_MS, 3, 2, 16, spots = 2)
        val upcoming = lottery("moraine-lake", "spring", "First light at Moraine", 2 * DAY, 9 * DAY, 4, 12, 26)
        val won = lottery("johnston-canyon", "canyon", "Canyon getaway", -9 * DAY, -5 * HOUR, 2, 3, 17).copy(status = LotteryStatus.DRAWN, drawnAt = now - 5 * HOUR)
        val past = lottery("tunnel-mountain", "autumn", "Autumn at Tunnel Mountain", -40 * DAY, -30 * DAY, 2, -25, -5).copy(status = LotteryStatus.DRAWN, drawnAt = now - 30 * DAY)

        fun entry(lot: Lottery, id: String, name: String, hours: Int, status: EntryStatus = EntryStatus.WAITING) = WaitlistEntry(
            lot.id, id, name, lot.registrationStart + hours * HOUR, status, campsiteId = lot.campsiteId, campsiteName = lot.campsiteName,
            ownerId = OWNER, wonAt = if (status == EntryStatus.WON) lot.drawnAt else null,
        )
        fun crowd(lot: Lottery, count: Int, status: (Int) -> EntryStatus = { EntryStatus.WAITING }) =
            others.take(count).mapIndexed { i, name -> entry(lot, "demo-guest-$i", name, i + 1, status(i)) }
        fun booked(e: WaitlistEntry, from: Int, nights: Int, lot: Lottery) = e.copy(
            checkInDay = today + from, checkOutDay = today + from + nights, bookedAt = lot.drawnAt!! + HOUR, guests = 2, agreedToRules = true,
            pricePerNight = sites.first { it.id == lot.campsiteId }.pricePerNight, cancellation = CancellationPolicy.FLEXIBLE,
        )
        val entries = crowd(open, 14) + crowd(closing, 7) + entry(closing, CAMPER, CAMPER_NAME, 9) +
            entry(won, CAMPER, CAMPER_NAME, 1, EntryStatus.WON) +
            crowd(won, 5) { if (it == 0) EntryStatus.WON else EntryStatus.LOST }.map { if (it.status == EntryStatus.WON) booked(it, 4, 2, won) else it } +
            booked(entry(past, CAMPER, CAMPER_NAME, 2, EntryStatus.WON), -20, 3, past) +
            crowd(past, 3) { if (it == 1) EntryStatus.WON else EntryStatus.LOST }.map { if (it.status == EntryStatus.WON) booked(it, -15, 2, past) else it }

        val chat = Chat(
            Chat.idFor(won.campsiteId, CAMPER), won.campsiteId, won.campsiteName, OWNER, OWNER_NAME, CAMPER, CAMPER_NAME,
            lastText = "Yes, there's a woodpile by the gate.", lastAt = now - 2 * HOUR, lastSenderId = OWNER, unreadForEntrant = 1, lotteryKey = Paths.keyOf(won.id),
        )
        return LodgeItSnapshot(
            profiles = listOf(
                UserProfile(CAMPER, CAMPER_NAME, email(Role.ENTRANT), createdAt = now - 60 * DAY, authUid = CAMPER),
                UserProfile(OWNER, OWNER_NAME, email(Role.OWNER), activeRole = Role.OWNER, createdAt = now - 90 * DAY, authUid = OWNER),
            ).associateBy { it.id },
            campsites = sites.associateBy { it.id },
            lotteries = listOf(open, closing, upcoming, won, past).associate { lot -> lot.id to lot.copy(entrantCount = entries.count { it.lotteryId == lot.id }) },
            entries = entries,
            notifications = LotteryDrawer.resultNotices(won, entries.filter { it.lotteryId == won.id && it.entrantId == CAMPER }, won.drawnAt!!).map { it.copy(id = "demo-won") },
            ratings = ratings,
            chats = mapOf(chat.id to chat),
            messages = listOf(
                ChatMessage("demo-m1", chat.id, CAMPER, CAMPER_NAME, "Hi! Is firewood available on site?", now - 3 * HOUR),
                ChatMessage("demo-m2", chat.id, OWNER, OWNER_NAME, "Yes, there's a woodpile by the gate.", now - 2 * HOUR),
            ),
        )
    }

    private fun campsites(now: Long): List<Campsite> {
        fun site(
            id: String, name: String, place: String, lat: Double, lng: Double, size: Int, price: Int, amenities: String, about: String, vararg tags: String,
        ) = Campsite(
            id, OWNER, OWNER_NAME, name, place, lat, lng, size, amenities, about, tags.toList(), price,
            createdAt = now - 60 * DAY, rules = "Quiet hours are 10 pm to 7 am. Keep food in the bear lockers.",
        )
        return listOf(
            site("two-jack", "Two Jack Lakeside", "Banff, AB", 51.2316, -115.4983, 6, 65, "Fire pits, potable water, bear lockers, parking",
                "Lakeside sites under Mount Rundle, two minutes from a canoe launch.", "Lakeside", "Fire pits", "Pet friendly"),
            site("tunnel-mountain", "Tunnel Mountain Village", "Banff, AB", 51.1891, -115.5376, 8, 42, "Showers, power hookups, Wi-Fi, parking",
                "Forested sites five minutes from downtown Banff.", "Mountain", "Wi-Fi", "Family friendly"),
            site("lake-louise", "Lake Louise Tent Sites", "Lake Louise, AB", 51.4194, -116.1795, 4, 38, "Food lockers, flush toilets, potable water",
                "Tent-only sites along the Bow River.", "Riverside", "Quiet hours"),
            site("johnston-canyon", "Johnston Canyon", "Banff, AB", 51.2453, -115.8389, 6, 36, "Fire pits, firewood, potable water",
                "Steps from the canyon trail and its waterfalls.", "Forest", "Fire pits"),
            site("moraine-lake", "Moraine Lake Sites", "Lake Louise, AB", 51.3217, -116.1860, 4, 48, "Vault toilets, bear lockers",
                "Small walk-in sites near the Valley of the Ten Peaks.", "Lakeside", "Mountain"),
            site("waterfowl-lakes", "Waterfowl Lakes", "Icefields Pkwy, AB", 51.8380, -116.6170, 6, 30, "Kitchen shelter, potable water, parking",
                "Glacier-fed lakes along the Icefields Parkway.", "Lakeside", "Quiet hours"),
        )
    }

    private fun ratings(now: Long): List<Rating> {
        fun said(site: String, guest: Int, stars: Int, text: String, days: Int) =
            Rating(site, "demo-guest-$guest", others[guest], stars, text, "$site/last-season", now - days * DAY)
        return listOf(
            said("two-jack", 0, 5, "Woke up to the lake every morning. Bring a canoe.", 40),
            said("two-jack", 4, 4, "Beautiful spot, a little windy at night.", 52),
            said("tunnel-mountain", 1, 5, "Hot showers and an easy walk into town.", 12),
            said("lake-louise", 2, 5, "So quiet. You fall asleep to the river.", 33),
            said("johnston-canyon", 3, 4, "Get to the falls before the tour buses do.", 21),
        )
    }
}
