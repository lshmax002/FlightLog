package com.example.domain

import com.example.model.DurationReferenceGroup

/**
 * Natively written English debrief catalog for the Male (Pilot / Tower Control) edition.
 *
 * Crafted from scratch in idiomatic English—not translated from Chinese—covering all
 * 8 persona styles across all 8 duration tiers with zero filler and distinct voices:
 * - [DebriefStyle.TOWER]: crisp ATC radio callouts & flight-deck telemetry
 * - [DebriefStyle.POETIC]: nocturnal skywriting & starlit imagery
 * - [DebriefStyle.WARM]: grounded, unhurried, human encouragement
 * - [DebriefStyle.WITTY]: dry, playful, understated humor
 * - [DebriefStyle.ZEN]: calm, minimalist, unbothered clarity
 * - [DebriefStyle.CYBER]: late-night synthwave pirate radio
 * - [DebriefStyle.WUXIA]: mythic sky-errant & old-world wayfarer lore
 * - [DebriefStyle.SPORTS]: live booth play-by-play commentary
 */
internal object FlightDebriefCatalogEn {

    val styleLabels: Map<DebriefStyle, String> = mapOf(
        DebriefStyle.TOWER to "Tower Control",
        DebriefStyle.POETIC to "Night Sky",
        DebriefStyle.WARM to "Warm & Calm",
        DebriefStyle.WITTY to "Dry Wit",
        DebriefStyle.ZEN to "Still Air",
        DebriefStyle.CYBER to "Nightwave FM",
        DebriefStyle.WUXIA to "Sky Errant",
        DebriefStyle.SPORTS to "Live Booth"
    )

    val groupFlavors: Map<DurationReferenceGroup, GroupFlavor> = mapOf(
        DurationReferenceGroup.GLOBAL to GroupFlavor(
            shortName = "Global",
            corridor = "International Airspace",
            greeting = "Clear visibility across all sectors",
            medianPraise = "Right in the {median} global sweet spot",
            extendedNote = "Cruising well past the typical {typical} ceiling"
        ),
        DurationReferenceGroup.ASIAN to GroupFlavor(
            shortName = "Asia-Pacific",
            corridor = "Pacific Drift Corridor",
            greeting = "Pacific beacons burning steady",
            medianPraise = "Dialed right into the {median} regional median",
            extendedNote = "Holding altitude well beyond the usual {typical} window"
        ),
        DurationReferenceGroup.EUROPEAN_AMERICAN to GroupFlavor(
            shortName = "EU & Americas",
            corridor = "Transatlantic Track",
            greeting = "North Atlantic frequency loud and clear",
            medianPraise = "Locked neatly on the {median} cruise band",
            extendedNote = "Stretching smoothly past the typical {typical} leg"
        ),
        DurationReferenceGroup.AFRICAN to GroupFlavor(
            shortName = "Africa",
            corridor = "Equatorial Star Track",
            greeting = "Wide horizon, zero crosswind",
            medianPraise = "Sitting easy in the {median} natural pocket",
            extendedNote = "Notable poise even past the {typical} range"
        ),
        DurationReferenceGroup.LATIN_AMERICAN to GroupFlavor(
            shortName = "Latin America",
            corridor = "Southern Current Lane",
            greeting = "Warm tailwind on the approach",
            medianPraise = "Right on beat with the {median} groove",
            extendedNote = "Gliding effortlessly beyond the {typical} span"
        ),
        DurationReferenceGroup.MIDDLE_EAST_SOUTH_ASIA to GroupFlavor(
            shortName = "ME & South Asia",
            corridor = "Silk Route Skyway",
            greeting = "Desert stars clear above the deck",
            medianPraise = "Balanced neatly inside the {median} median zone",
            extendedNote = "Calm endurance past the typical {typical} band"
        )
    )

    val templatesByBucket: Map<DebriefBucket, List<DebriefTemplate>> = mapOf(
        DebriefBucket.UNSET to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Stealth Log",
                "{nick}Radar logged a quiet flight. No clock filed.",
                "Transponder off, stopwatch untouched. {corridor} accepts unscheduled VFR flights any day—fill in a duration later whenever you feel like it."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Unclocked",
                "{nick}The clouds kept the wind, not the minutes.",
                "Not every quiet hour asks for a timestamp. Some flights slip through the dusk leaving nothing behind except a lighter chest."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "No Rush",
                "{nick}Checked in, no stopwatch required.",
                "Showing up for yourself counts even without a number next to it. Take today at whatever pace feels kind."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Classified",
                "{nick}Somebody taped over the black box.",
                "Tower checked the manifest and found one word: redacted. Honestly, keeping the meter off is a solid life choice."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Open Margin",
                "{nick}No distance measured. Just clear weather.",
                "When you drop the timer, the sky widens. Add minutes only if you want the chart; otherwise let it stay unnumbered."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Ghost Signal",
                "{nick}Off-grid ping caught on channel 09.",
                "No telemetry packet attached—just a clean pulse fading into synth-blue static. Log stays encrypted right here on deck."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Nameless Gale",
                "{nick}A lone wing crossed the pass before dawn.",
                "No hourglass marked the hour, no scribe tallied the miles. A true wanderer answers to the breeze, not the sundial."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "No Clock",
                "{nick}Un-timed exhibition run in the books!",
                "The broadcast booth put the stopwatch away and let the crowd just enjoy the vibe. Clean entry, zero pressure."
            )
        ),

        DebriefBucket.SPRINT to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Touch & Go",
                "{nick}Wheels up and back on the apron in {elapsed}.",
                "Textbook short-field hop. {greeting}—check your gauges, grab some water, and taxi slow."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Bright Spark",
                "{nick}A quick flare across a quiet evening ({elapsed}).",
                "Even a shooting star needs less than a minute to brighten the sky. Short, honest, and softly gone."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Quick Reset",
                "{nick}A brief pause to breathe easy ({elapsed}).",
                "Relief doesn't have to be a production. Unclench your jaw, sip something cool, and let your shoulders drop."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Any% Speedrun",
                "{nick}Cleared the runway before the kettle boiled ({elapsed}).",
                "Commercial airlines could learn a thing or two about your turnaround time. Zero baggage fees, maximum efficiency."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "One Exhale",
                "{nick}Brief as a gust through pines ({elapsed}).",
                "What needed to pass has passed. No scorekeeping, no second-guessing—just quiet air again."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Micro Burst",
                "{nick}Packet delivered in {elapsed} flat.",
                "Zero latency, zero lag, clean disconnect. Terminal back to neon standby."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Swift Draw",
                "{nick}Blade flashed, scabbard closed — {elapsed}.",
                "A traveler of the high roads does not linger when the wind turns. Swift, decisive, and light of step."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Lightning Split",
                "{nick}Out of the blocks and across the line in {elapsed}!",
                "The pit crew barely had time to look up from the clipboard! Quickest turnaround on tonight's card."
            )
        ),

        DebriefBucket.SHORT to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Short Hop",
                "{nick}Clean regional hop logged · {elapsed}.",
                "Crisp departure, smooth touchdown. Below the {group} median ({median}), light on fuel, right on schedule."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Low Horizon",
                "{nick}Skimmed the silver edge of the clouds ({elapsed}).",
                "Not every journey climbs to thirty thousand feet. Sometimes a gentle arc through the low dusk is all the heart asks for."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Easy Pace",
                "{nick}Unforced and effortless at {elapsed}.",
                "Comfort beats any chart every single time. Pour a glass of water and enjoy the calm afterglow."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Express Lane",
                "{nick}Took the priority boarding pass ({elapsed}).",
                "Skipped the safety video, missed the turbulence, landed before the snack cart rolled out. Honestly? Smart flying."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Light Step",
                "{nick}Enough, and not a minute more ({elapsed}).",
                "Nature never drags out a breeze past its welcome. Quiet satisfaction wears no watch."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Fast Link",
                "{nick}Clean uplink closed at {elapsed}.",
                "Low-ping hop across the skyline. No packet loss, smooth return to ambient mode."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Skimming Clouds",
                "{nick}Three breaths over the ridge — {elapsed}.",
                "Light as a swallow crossing a misty valley. No wasted motion, no lingering dust."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Breezy Drive",
                "{nick}Quick, surgical move — wraps it up in {elapsed}!",
                "Didn't overthink it, didn't waste a second. Smooth execution from whistle to finish."
            )
        ),

        DebriefBucket.MEDIAN to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Dead Center",
                "{nick}Right down the centerline · {elapsed}.",
                "Textbook {corridor} profile. {greeting}—dead inside the {median} cruise sweet spot."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Golden Hour",
                "{nick}Held steady in the amber light ({elapsed}).",
                "Neither hurried like rain nor heavy like fog. A quiet arc poised cleanly between dusk and night."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Right at Home",
                "{nick}Balanced, steady, and grounded ({elapsed}).",
                "That felt natural from start to finish. Drink a little water and keep that easy calm going."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Goldilocks Run",
                "{nick}Not too fast, not too slow — {elapsed}.",
                "If pilots got frequent-flyer miles for hitting the exact average, you'd be sitting in the lounge with free pretzels."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Even Keel",
                "{nick}Steady breath, level wings ({elapsed}).",
                "The middle way rarely shouts, yet it carries the farthest. Quiet balance needs no applause."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Phase Lock",
                "{nick}Frequency synced at {elapsed} — zero drift.",
                "Signal crystal clear across the neon grid. Enjoy the soft hum while systems cool."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Measured Stride",
                "{nick}Calm hands on the reins for {elapsed}.",
                "Like tea steeped to the right amber—neither bitter nor thin. The roads ahead feel lighter."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Textbook Pace",
                "{nick}Clinical finish right in the {median} pocket ({elapsed})!",
                "Pure fundamentals! Controlled the tempo from opening whistle to final horn—clean recovery from here."
            )
        ),

        DebriefBucket.RELAXED to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Extended Cruise",
                "{nick}Scenic hold above the {median} window · {elapsed}.",
                "Smooth altitude management throughout. Still comfortably inside the {typical} band—nice steady hand on the yoke."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Slow Drift",
                "{nick}Let the tide linger a little longer ({elapsed}).",
                "Like a warm lantern floating downriver with nowhere urgent to be. Taking the long way home suits the quiet."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Unhurried",
                "{nick}Gave yourself room to breathe ({elapsed}).",
                "Nothing beats moving without a clock tapping your shoulder. Hydrate, stretch out, and stay cozy."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Scenic Detour",
                "{nick}Asked the tower for one extra lap ({elapsed}).",
                "Window seat vibes only. You skipped the direct flight and took the route with the better sunset."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Wide Horizon",
                "{nick}Slowness has its own grace ({elapsed}).",
                "Rivers meander and still reach the sea. There is no rush when you are already here."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Extended Mix",
                "{nick}Vinyl side A played all the way through ({elapsed}).",
                "Warm synth fade, zero buffer drops. Nightwave FM approves the mellow tempo."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Long Ridge",
                "{nick}Walked the mist without hurrying home ({elapsed}).",
                "The lanterns in the valley can wait. A calm spirit measures a road by peace, not haste."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Extra Time",
                "{nick}Composed deep into the relaxed zone — {elapsed}!",
                "Zero panic, silky ball control, running the clock on your own terms. Crowd loves the poise!"
            )
        ),

        DebriefBucket.LONG to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Long-Haul",
                "{nick}Cross-country clearance complete · {elapsed}.",
                "Past the typical {typical} corridor on {corridor}. Solid flight discipline—check fatigue levels and hydrate after touchdown."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Deep Evening",
                "{nick}Followed the constellations well past midnight ({elapsed}).",
                "Long voyages leave salt on the wind and quiet in the bones. Let the night settle softly around you."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Take It Easy",
                "{nick}That was a generous stretch ({elapsed}).",
                "Make sure your body feels good afterward—grab warm water, rinse off, and give yourself real rest."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Director's Cut",
                "{nick}Skipped the theatrical edit for the extended release ({elapsed}).",
                "Even the end-credits scene had an end-credits scene. Impressive stamina—now somebody get this pilot a glass of water."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Deep Stillness",
                "{nick}Sat calmly through a long tide ({elapsed}).",
                "Endurance is gentle when unforced. Set the compass down and return cleanly to rest."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Long Wave",
                "{nick}Sustained carrier lock for {elapsed}.",
                "Battery still smiling, thermals steady. Drop into low-power cooldown mode and recharge."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Thousand Miles",
                "{nick}Crossed three ridges before dusk faded ({elapsed}).",
                "Seasoned footing and quiet breath. Sheathe your cloak, pour hot tea, and let the road fade behind you."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Overtime Hero",
                "{nick}Goes deep past the typical window — {elapsed}!",
                "Big-engine performance in the late innings! Remember: even champions hit the recovery bench right after."
            )
        ),

        DebriefBucket.MARATHON to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Transoceanic",
                "{nick}Long-range sector logged · {elapsed}.",
                "Major haul above the {group} {typical} zone. Tower recommends a thorough post-flight check: water, rest, and zero pressure."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Night Crossing",
                "{nick}Sailed a wide dark sea to dawn ({elapsed}).",
                "When the horizon stretches that far, silence itself turns golden. Come back ashore gently and let your body warm."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Rest First",
                "{nick}That took real staying power ({elapsed}).",
                "Long sessions can wear you out quietly. Hydrate well, take a warm shower, and listen closely to any tiredness."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Extended Stay",
                "{nick}Did you pack a neck pillow for that flight? ({elapsed})",
                "At this point the cockpit owes you a hot meal and two in-flight movies. Respect—now go drink some water."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Patient Tide",
                "{nick}Unrushed as a season turning ({elapsed}).",
                "Great stillness doesn't prove anything; it simply listens. Let recovery be just as generous as the session."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Deep Loop",
                "{nick}Full album stream finished — {elapsed}.",
                "Long nocturnal broadcast wrapped with clean telemetry. Initiating hydration reminder and thermal cooldown."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "High Pass",
                "{nick}Held vigil across the long watch ({elapsed}).",
                "Such steadiness is rare under the wandering moon. Rest your hands, warm the hearth, and sleep easy."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Marathon Leg",
                "{nick}Engine just kept humming all the way to {elapsed}!",
                "Endurance clinic right there! Cool-down lap starts now—hydrate, stretch, and bank the win."
            )
        ),

        DebriefBucket.ULTRA to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "Red-Eye Ultra",
                "{nick}Ultra-long-haul mission complete · {elapsed}.",
                "You pushed way past standard corridors today. Ground control insists: hydrate, wash up, rest thoroughly, and check comfort first."
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "Full Moon Arc",
                "{nick}Outlasted the turning of the stars ({elapsed}).",
                "A voyage this vast deserves a slow landing. Wrap up in something soft and let the quiet hold you back together."
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "Gentle Check-In",
                "{nick}Long one today ({elapsed}) — how are you feeling?",
                "Going this long is hard work on your body. Drink plenty of water, take a break from screens, and be extra kind to yourself."
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "Frequent Flyer",
                "{nick}Just unlocked lifetime lounge access ({elapsed}).",
                "Tower briefly wondered if you'd entered low Earth orbit. Fun fact: hydration is still mandatory in zero gravity."
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "Back to Shore",
                "{nick}A vast circle finally returned ({elapsed}).",
                "Even the longest tide turns back to rest. Nothing left to chase—only quiet breathing and real sleep."
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "Orbital Run",
                "{nick}Full satellite orbit logged — {elapsed}.",
                "High-endurance broadcast complete. Please engage sleep mode, refill fluids, and pause before the next launch."
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "Grand Journey",
                "{nick}Farthest road beneath the lantern sky ({elapsed}).",
                "Even the finest steed needs cool water and a quiet stable after crossing the plains. Rest well, traveler."
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "Endurance Epic",
                "{nick}Went the full distance and then some — {elapsed}!",
                "An absolute ironman shift on the clock! Straight to the ice bath, water bottle in hand, no extra laps tonight."
            )
        )
    )

    val unsetTips = listOf(
        "Tip: Timing is always optional. Some days just checking in is plenty.",
        "Tip: Your logs stay double-encrypted on this device—private and offline.",
        "Tip: Zero pressure to fill every field. Keep only what feels useful to you."
    )

    val quickTips = listOf(
        "Tip: Comfort beats the clock. A calm breath and a sip of water reset everything cleanly.",
        "Tip: Short sessions are completely normal—no need to compare yourself to any chart.",
        "Tip: Rinse up, unclench your shoulders, and ease right back into your day.",
        "Tip: Quality sleep and low stress do far more for rhythm than watching a timer."
    )

    val balancedTips = listOf(
        "Tip: Steady breathing keeps your pacing smooth and naturally unhurried.",
        "Tip: Grab a glass of water and roll your shoulders out after wrapping up.",
        "Tip: Staying well-rested keeps your energy balanced all week long.",
        "Tip: Treat the reference band as curiosity, never as a scorecard."
    )

    val extendedTips = listOf(
        "Tip: Longer sessions can dehydrate you—have some warm water nearby afterward.",
        "Tip: Pay attention to comfort or soreness, and give yourself real recovery time.",
        "Tip: A warm shower and quiet stretch help muscles unwind smoothly.",
        "Tip: Stay gentle with yourself—there's never a prize for pushing past fatigue."
    )

    val ultraTips = listOf(
        "Tip: After an extra-long run, prioritize hydration, gentle hygiene, and uninterrupted rest.",
        "Tip: Listen to fatigue signals early—stepping away to recharge keeps things healthy.",
        "Tip: Give your body plenty of downtime before the next session."
    )
}
