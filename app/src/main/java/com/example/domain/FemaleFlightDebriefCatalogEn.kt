package com.example.domain

import com.example.model.DurationReferenceGroup

/**
 * Natively written English debrief catalog for the Female (Crystal Miner / Lantern Dispatch) edition.
 *
 * Crafted from scratch in warm, witty, idiomatic English—not translated from Chinese—covering
 * all 8 persona styles across all 8 duration buckets:
 * - [DebriefStyle.TOWER]: cozy mine-dispatch radio & cavern telemetry
 * - [DebriefStyle.POETIC]: starlight veins, quartz glow & gentle imagery
 * - [DebriefStyle.WARM]: soft, reassuring, body-kind care
 * - [DebriefStyle.WITTY]: playful sparkle & sharp understated humor
 * - [DebriefStyle.ZEN]: crystalline stillness & unhurried breath
 * - [DebriefStyle.CYBER]: underground lantern-wave pirate radio
 * - [DebriefStyle.WUXIA]: folklore cave-seeker & mythic explorer lore
 * - [DebriefStyle.SPORTS]: upbeat pit-crew live broadcast
 */
internal object FemaleFlightDebriefCatalogEn {

    val styleLabels: Map<DebriefStyle, String> = mapOf(
        DebriefStyle.TOWER to "Mine Dispatch",
        DebriefStyle.POETIC to "Starlight Vein",
        DebriefStyle.WARM to "Warm Lantern",
        DebriefStyle.WITTY to "Spark & Wit",
        DebriefStyle.ZEN to "Quiet Quartz",
        DebriefStyle.CYBER to "Lantern Wave",
        DebriefStyle.WUXIA to "Deep Seeker",
        DebriefStyle.SPORTS to "Pit Broadcast"
    )

    val groupFlavors: Map<DurationReferenceGroup, GroupFlavor> = mapOf(
        DurationReferenceGroup.GLOBAL to GroupFlavor(
            shortName = "Global",
            corridor = "Starlight Cavern",
            greeting = "Lanterns glowing across every drift",
            medianPraise = "Right inside the global {median} sweet spot",
            extendedNote = "A shimmering run past the typical {typical} span"
        ),
        DurationReferenceGroup.ASIAN to GroupFlavor(
            shortName = "Asia-Pacific",
            corridor = "Jade Vein Drift",
            greeting = "Soft echoes along the jade gallery",
            medianPraise = "Nestled calmly in the {median} regional median",
            extendedNote = "Deeper and steadier than the usual {typical} range"
        ),
        DurationReferenceGroup.EUROPEAN_AMERICAN to GroupFlavor(
            shortName = "EU & Americas",
            corridor = "Quartz Ridge Seam",
            greeting = "Warm resonance beneath the ridge",
            medianPraise = "Flowing right with the {median} calm rhythm",
            extendedNote = "Unrushed grace beyond the typical {typical} window"
        ),
        DurationReferenceGroup.AFRICAN to GroupFlavor(
            shortName = "Africa",
            corridor = "Amber Horizon Vein",
            greeting = "Amber stone lighting the path",
            medianPraise = "Aligned softly with the {median} natural pace",
            extendedNote = "Radiant patience past the {typical} corridor"
        ),
        DurationReferenceGroup.LATIN_AMERICAN to GroupFlavor(
            shortName = "Latin America",
            corridor = "Opal Spring Drift",
            greeting = "Quiet ripples answering every scoop",
            medianPraise = "Right on beat with the {median} easy groove",
            extendedNote = "Effortless serenity past the {typical} window"
        ),
        DurationReferenceGroup.MIDDLE_EAST_SOUTH_ASIA to GroupFlavor(
            shortName = "ME & South Asia",
            corridor = "Moonstone Gallery",
            greeting = "Still dusk beneath the moonstone arch",
            medianPraise = "Balanced softly inside the {median} core",
            extendedNote = "Calm curiosity beyond the {typical} span"
        )
    )

    val templatesByBucket: Map<DebriefBucket, List<DebriefTemplate>> = mapOf(
        DebriefBucket.UNSET to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Silent Vein",
                "{nick}Dispatch logged a quiet dig. No timer filed.",
                "Lantern low, stopwatch tucked away. {corridor} always welcomes unclocked visits—add a duration later only if you want."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Unmarked Gem",
                "{nick}Some crystals prefer not to be weighed.",
                "You don't need a ticking clock to keep a quiet moment. Softness leaves its own sparkle behind."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Just Here",
                "{nick}Checked in softly — no minutes needed.",
                "Making space for yourself counts all on its own. Rest, sip water, and take today gently."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Secret Stash",
                "{nick}Pocketed the sparkle and left the timer off.",
                "Honestly, respecting your own mystery is elite behavior. Dispatch marked this entry: wonderfully none of anyone's business."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Soft Blank",
                "{nick}No numbers etched. Only quiet stone.",
                "When you stop counting, the cavern feels twice as airy. Let this note sit unhurried."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Ghost Lamp",
                "{nick}Soft lantern ping on channel 04.",
                "No timer metadata attached—just a calm purple blip safely sealed offline on this device."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Veiled Path",
                "{nick}Entered the hollow without counting steps.",
                "True seekers follow the warmth of the stone, never the clang of the bell. Quiet and free."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Open Session",
                "{nick}Freestyle dig in the books — clock stayed home!",
                "Zero splits, zero pressure, pure vibes down in the drift. Love the relaxed energy."
            )
        ),

        DebriefBucket.SPRINT to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Quick Scoop",
                "{nick}Surface tap and crystal secured in {elapsed}.",
                "Crisp, light, and clean. {greeting}—brush off the dust, grab a sip of water, and relax."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Dewdrop Spark",
                "{nick}A brief shimmer caught in candlelight ({elapsed}).",
                "Tiny glimmers still brighten the whole chamber. Short, sweet, and gently yours."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Light Relief",
                "{nick}A quick, kind pause ({elapsed}).",
                "No rule says comfort has to take forever. Breathe deep and let your shoulders soften."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Pocket Miracle",
                "{nick}Blink and the geode popped open ({elapsed}).",
                "Wait—did you even get dust on your boots? Efficiency queen behavior right here."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "One Bell",
                "{nick}Clear as a single chime in quartz ({elapsed}).",
                "What asked for warmth was met. Nothing lingers, nothing feels rushed."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Flash Ping",
                "{nick}Lantern flicker synced in {elapsed} flat.",
                "Instant resonance, soft fade-out. Returning the deck to cozy lavender idle."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Swift Tap",
                "{nick}One tap on the vein, one spark — {elapsed}.",
                "A steady hand knows where the gem waits without overturning the mountain."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Fast Break",
                "{nick}Blink-and-you-miss-it finish in {elapsed}!",
                "Straight in, clean find, effortless celebration. Fastest lap in tonight's cavern!"
            )
        ),

        DebriefBucket.SHORT to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Light Drift",
                "{nick}Neat shallow-vein dig · {elapsed}.",
                "Smooth and easy, just ahead of the {group} median ({median}). Hydrate gently and unwind."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Silver Thread",
                "{nick}Followed a slender glint of quartz ({elapsed}).",
                "Soft moments don't need to stretch for miles to feel warm. Enough light is already plenty."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Soft Pace",
                "{nick}Sweet, unhurried relief at {elapsed}.",
                "Your comfort always leads the way. Pour something warm or cool and settle in."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "VIP Shortcut",
                "{nick}Found the secret elevator to the crystal room ({elapsed}).",
                "No crawling through narrow tunnels today. Smart, tidy, and zero extra drama."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Just Enough",
                "{nick}Light touch, clear mind ({elapsed}).",
                "A pebble ripples the pond briefly and leaves it glassy again. Rest easy."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Quick Glow",
                "{nick}Short harmonic loop wrapped at {elapsed}.",
                "Warm pulse, smooth exit, zero noise on the underground frequency."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Shallow Spring",
                "{nick}Dipped the ladle once and smiled ({elapsed}).",
                "Some springs reward a quick visit best. Carry the lightness back above ground."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Crisp Run",
                "{nick}Tidy, confident scoop in {elapsed}!",
                "Didn't force a thing—read the vein, made the call, nailed the landing."
            )
        ),

        DebriefBucket.MEDIAN to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Golden Vein",
                "{nick}Centered right on the sweet spot · {elapsed}.",
                "Classic {corridor} cadence. {greeting}—harmonized cleanly inside the {median} pocket."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Moonlit Glow",
                "{nick}Held a steady lavender shimmer ({elapsed}).",
                "Neither hurried nor heavy—like lantern light settling softly over still water."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Just Right",
                "{nick}Balanced, cozy, and in tune ({elapsed}).",
                "You kept a gentle rhythm from start to finish. Sip some water and enjoy the calm."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Curated Vibe",
                "{nick}Hit the exact {median} playlist runtime ({elapsed}).",
                "If relaxation had a Michelin star, tonight's pacing just earned a polite nod from the inspector."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "True Balance",
                "{nick}Unhurried breath, crystal poise ({elapsed}).",
                "Harmony rarely announces itself. It simply feels easy from the inside out."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Warm Sync",
                "{nick}Frequency locked at {elapsed} — velvet clear.",
                "Ambient hum dialed to perfection. Enjoy the soft afterglow."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Steady Lantern",
                "{nick}Carried the flame evenly for {elapsed}.",
                "Warm without scorching, bright without glare. A graceful walk through the gallery."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Textbook Form",
                "{nick}Flawless rhythm inside the {median} band ({elapsed})!",
                "Pure composure from opening chime to final gleam! Smooth cool-down ahead."
            )
        ),

        DebriefBucket.RELAXED to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Deep Drift",
                "{nick}Unhurried gallery run · {elapsed}.",
                "Gliding smoothly past the {median} center while staying comfortably inside {typical}. Lovely control."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Rose Quartz",
                "{nick}Let the warm glow linger a while ({elapsed}).",
                "Slow hours polish the gentlest gems. Taking your time gives the quiet room to bloom."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Unrushed",
                "{nick}Plenty of patience and care ({elapsed}).",
                "No timer tapping your shoulder today. Hydrate, stretch gently, and keep that softness close."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Extended Spa",
                "{nick}Upgraded the cave visit to the deluxe package ({elapsed}).",
                "Pretty sure I heard soft harp music echoing off the stalactites. Zero complaints."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Lingering Mist",
                "{nick}Slow rivers carve the smoothest stone ({elapsed}).",
                "Let comfort take the length it needs. There is nowhere else to hurry."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Velvet Loop",
                "{nick}Deep ambient track played through ({elapsed}).",
                "Silky signal, zero drop-offs. Lantern Wave sends a quiet toast to your calm."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Winding Arch",
                "{nick}Strolled past the glowing pillars ({elapsed}).",
                "Not every explorer races to the exit. Beauty hides in the unhurried bends."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Silky Pace",
                "{nick}Cruising gracefully through the relaxed zone — {elapsed}!",
                "Zero hurry, effortless poise, making every minute look calm and easy."
            )
        ),

        DebriefBucket.LONG to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Deep Seam",
                "{nick}Extended deep-cavern expedition · {elapsed}.",
                "Past the typical {typical} zone in {corridor}. Dispatch suggests warm water, a rinse, and cozy rest."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Twilight Vein",
                "{nick}Followed the softest starlight deep underground ({elapsed}).",
                "Long journeys leave quiet wonder glowing in your palms. Return slowly and rest well."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Cozy Recovery",
                "{nick}That was a lovely long session ({elapsed}).",
                "Make sure you stay hydrated and comfortable afterward—warm water and soft blankets are your best friends."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Treasure Hunt",
                "{nick}At {elapsed}, you basically opened a museum wing.",
                "Not just a gem—you brought back the whole velvet display case. Now grab a glass of water, explorer."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Still Depth",
                "{nick}Deep water stays calm beneath the surface ({elapsed}).",
                "Let the silence settle softly around you as you come back up into the air."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Long Beam",
                "{nick}Sustained lantern glow for {elapsed}.",
                "Signal held velvet-steady past standard limits. Entering gentle cooldown mode."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Hidden Hall",
                "{nick}Walked far into the quiet chamber ({elapsed}).",
                "Few seekers stay patient that long. Close the satchel gently and rest by the lamp."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Deep Dive",
                "{nick}Big-hearted run past the typical mark — {elapsed}!",
                "Smooth endurance from start to finish! Time for warm tea and a victory stretch."
            )
        ),

        DebriefBucket.MARATHON to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Motherlode",
                "{nick}Major deep-vein haul logged · {elapsed}.",
                "Far beyond the {group} {typical} span. Prioritize hydration, gentle care, and a quiet cool-down."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Midnight Opal",
                "{nick}A long luminous vigil beneath the stone ({elapsed}).",
                "Hours soften into shimmer when you let yourself slow down. Come back gently to warmth and sleep."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Take Good Care",
                "{nick}Real patience today ({elapsed}).",
                "Longer sessions can leave you quietly tired. Sip plenty of water, take a warm shower, and unwind fully."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Cozy Marathon",
                "{nick}Did you bring tea and snacks down there? ({elapsed})",
                "Dispatch is officially naming this cavern after you. Hydration tax applies immediately."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Deep Quiet",
                "{nick}Unbothered by the turning clock ({elapsed}).",
                "Great gentleness asks nothing extra. Let rest be just as spacious as the journey."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Dream Cycle",
                "{nick}Full nocturnal resonance complete — {elapsed}.",
                "Long velvet broadcast wrapped safely. Initiating hydration ping and low-light rest."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Old Lantern",
                "{nick}Kept vigil by the moonstone spring ({elapsed}).",
                "Steady grace in deep places. Warm your hands, drink something soothing, and sleep soundly."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Endurance Star",
                "{nick}Just kept glowing all the way to {elapsed}!",
                "Marathon patience on full display! Straight to the cozy recovery lounge from here."
            )
        ),

        DebriefBucket.ULTRA to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Core Expedition",
                "{nick}Ultra-deep session wrapped · {elapsed}.",
                "You ventured way beyond standard drifts today. Dispatch insists: hydrate well, wash up gently, and rest deeply."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Aurora Cavern",
                "{nick}Waited until the quiet itself began to glow ({elapsed}).",
                "After a voyage that long, soft blankets and slow breathing feel like poetry."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Gentle Check-In",
                "{nick}A very long stretch ({elapsed}) — check in with your body.",
                "Drink warm water, take a slow break, and listen carefully to any fatigue or tenderness."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Mythic Explorer",
                "{nick}Nearly dug straight through to the other ocean ({elapsed}).",
                "At this rate you're owed a commemorative lantern and a very comfortable nap. Drink water first!"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Return to Dusk",
                "{nick}A wide circle folded calmly home ({elapsed}).",
                "Every long tide finds the shore again. Nothing more to seek—only soft rest."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Deep Space",
                "{nick}Full subterranean orbit logged — {elapsed}.",
                "Ultra-long broadcast complete. Switching deck to sleep mode and gentle recovery."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Starlit Vault",
                "{nick}Crossed the deepest arch before daybreak ({elapsed}).",
                "Even the brightest lantern deserves oil and quiet dawn. Rest gently, seeker."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Legendary Shift",
                "{nick}Went the full marathon and kept smiling — {elapsed}!",
                "Hall-of-fame patience right there. Water bottle, warm bath, zero more alarms tonight."
            )
        )
    )

    val unsetTips = listOf(
        "Tip: Timing is always optional—checking in for yourself is more than enough.",
        "Tip: Everything stays double-encrypted offline, visible only on this device.",
        "Tip: Leave fields blank anytime. Your log exists to serve you, never grade you."
    )

    val quickTips = listOf(
        "Tip: Short moments are completely natural—comfort always wins over any clock.",
        "Tip: Take a slow exhale, rinse up gently, and drink a little water.",
        "Tip: Unclench your jaw and shoulders; calm aftercare matters at every length.",
        "Tip: Good sleep and gentle pacing keep your energy glowing all week."
    )

    val balancedTips = listOf(
        "Tip: Steady breathing keeps every rhythm soft and unhurried.",
        "Tip: Sip some water and stretch gently to keep that relaxed feeling going.",
        "Tip: Treat the reference band as friendly trivia, never a target.",
        "Tip: Cozy comfort and quiet presence are the only real benchmarks."
    )

    val extendedTips = listOf(
        "Tip: Longer sessions are easier on your body with warm water nearby afterward.",
        "Tip: Notice any soreness or fatigue and give yourself unhurried recovery time.",
        "Tip: A warm shower and soft rest help your body unwind smoothly.",
        "Tip: Be gentle with yourself—you never need to push past comfort."
    )

    val ultraTips = listOf(
        "Tip: After an extra-long run, prioritize hydration, gentle hygiene, and real sleep.",
        "Tip: Listen closely to fatigue signals and take generous downtime afterward.",
        "Tip: Keep things soft, warm, and comfortable while recharging."
    )
}
