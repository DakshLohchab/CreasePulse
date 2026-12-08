package com.example.domain

enum class RuleCode(val label: String) {
    ALL("All Rules"),
    MCC_LAWS("MCC Laws"),
    ICC_T20("ICC T20"),
    GULLY_TURF("Gully & Turf")
}

data class CricketRuleEntry(
    val id: String,
    val code: RuleCode,
    val lawNumber: String,
    val title: String,
    val quickVerdict: String,
    val officialSummary: String,
    val exampleScenario: String,
    val gullyDifference: String,
    val tags: List<String>
)

object CricketRuleBookRepository {

    val allRules: List<CricketRuleEntry> = listOf(
        CricketRuleEntry(
            id = "mcc_21_noball",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 21",
            title = "No-Ball & Overstepping",
            quickVerdict = "Exists in ALL formats (+1 run, does NOT count as legal ball)",
            officialSummary = "A ball is a No-Ball if the bowler's front foot lands completely beyond the popping crease without some part grounded behind the line, if the bowler throws/chucks, or bowls above waist-height full toss.",
            exampleScenario = "If the batter hits a 4 off a No-Ball, the team scores 5 runs (1 No-Ball + 4 runs to batter), and the ball must be re-bowled.",
            gullyDifference = "In short Gully matches, teams can toggle 'Re-bowl Extras OFF' so No-Balls still give +1 run but don't add extra deliveries.",
            tags = listOf("no ball", "overstep", "waist height", "beemer", "chuck", "rebowl", "free hit")
        ),
        CricketRuleEntry(
            id = "icc_free_hit",
            code = RuleCode.ICC_T20,
            lawNumber = "ICC T20 Cl. 21.19",
            title = "Free Hit After Every No-Ball",
            quickVerdict = "Exists in ICC T20 & ODI (Only Run Out allowed on Free Hit)",
            officialSummary = "Following any No-Ball (foot, waist-height, or fielding restriction), the next legal delivery is a Free Hit. On a Free Hit, the batter CANNOT be dismissed Bowled, Caught, LBW, Stumped, or Hit Wicket.",
            exampleScenario = "Even if a batter swings and gets clean bowled on a Free Hit ball, they are NOT OUT and can still run!",
            gullyDifference = "CreasePulse automatically activates Free Hit after a No-Ball and blocks Bowled/Caught dismissals during Free Hit.",
            tags = listOf("free hit", "no ball", "stumped", "caught", "bowled", "run out")
        ),
        CricketRuleEntry(
            id = "mcc_22_wide",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 22",
            title = "Wide Ball",
            quickVerdict = "Exists in ALL formats (+1 extra run & re-bowled; no wicket Bowled/LBW)",
            officialSummary = "A delivery bowled so wide of the striker that they cannot reasonably hit it with a normal cricket shot from their guard. Adds +1 wide extra (plus any byes run) and does not count as a ball bowled.",
            exampleScenario = "A wide goes past the keeper to the boundary: 1 Wide + 4 extra Wides = 5 Wides total. A batter CAN still be Stumped or Run Out off a Wide!",
            gullyDifference = "Wide runs and re-bowling can be customized per Gully/Box tournament rules.",
            tags = listOf("wide", "wd", "stumped off wide", "run out wide", "extra")
        ),
        CricketRuleEntry(
            id = "mcc_25_retire",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 25.4",
            title = "Retired Hurt vs. Retired Out",
            quickVerdict = "BOTH exist in MCC Laws (Retired Hurt = NOT OUT; Retired Out = WICKET)",
            officialSummary = "If a batter leaves due to injury or illness (Retired Hurt), it does NOT count as a wicket and they may return to bat at the fall of a future wicket. If a batter leaves for tactical/other reasons without injury (Retired Out), it counts as 1 Wicket against the team (no bowler credit).",
            exampleScenario = "A batter twists an ankle on 34* and retires hurt (team stays 45/1). Later when a wicket falls, they resume batting from 34*.",
            gullyDifference = "Use 'Retired Hurt' in CreasePulse's Wicket dialog to preserve re-entry, or 'Retired Out' for tactical retirements.",
            tags = listOf("retired hurt", "retired out", "injury", "return to bat", "wicket")
        ),
        CricketRuleEntry(
            id = "mcc_38_runout_nonstriker",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 38.3",
            title = "Run Out of Non-Striker Backing Up",
            quickVerdict = "Official MCC Law 38.3 (Fair wicket; NO dead ball warning required)",
            officialSummary = "If the non-striker leaves their popping crease before the bowler reaches the point where they would normally release the ball, the bowler may break the non-striker's stumps to effect a fair Run Out.",
            exampleScenario = "Formerly called 'Mankad', MCC moved it into standard Run Out (Law 38) — valid without a prior warning.",
            gullyDifference = "Most friendly Gully matches issue one verbal warning first before enforcing it.",
            tags = listOf("mankad", "non striker", "backing up", "run out", "law 38")
        ),
        CricketRuleEntry(
            id = "mcc_18_crossing_wicket",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 18.11 / 38",
            title = "Which Batter Faces Next After Catch or Run Out?",
            quickVerdict = "Caught = Incoming batter ALWAYS faces next (even if batters crossed!)",
            officialSummary = "Under the updated MCC Laws (effective 2022), when a batter is out Caught, the new incoming batter ALWAYS takes strike on the next ball regardless of whether the batters crossed mid-air — unless it was the final ball of the over.",
            exampleScenario = "On ball 2, batters cross while the ball is in the air, then fielder catches it: the new batter still faces ball 3.",
            gullyDifference = "On a Run Out, the surviving batter's end at the moment of wicket (and completed runs before the wicket) decides who faces next.",
            tags = listOf("crossed", "caught", "new batter", "strike", "run out", "next ball")
        ),
        CricketRuleEntry(
            id = "mcc_19_boundary_rope",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 19.5",
            title = "Fielder Touching Boundary Rope & Relay Catches",
            quickVerdict = "Touching rope while touching ball = Boundary 4/6 (NOT Out)",
            officialSummary = "If a fielder is in contact with the boundary rope when touching the ball — or first touches the ball while grounded over the boundary — it is 6 (if never bounced) or 4. Relay catches are legal as long as the fielder's last contact inside the field was airborne before catching/throwing back.",
            exampleScenario = "A fielder jumps from inside the field, palms the ball back in mid-air before landing outside, and a teammate catches it: OUT!",
            gullyDifference = "In Gully cricket near walls, touching the designated 1D/2D/3D wall determines exact runs.",
            tags = listOf("boundary", "rope", "relay catch", "six", "four", "touching")
        ),
        CricketRuleEntry(
            id = "mcc_41_penalty5",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 41 / 28",
            title = "5 Penalty Runs (+5)",
            quickVerdict = "Exists in MCC Laws (Helmet hit behind keeper, ball tampering, fake fielding)",
            officialSummary = "The umpire awards 5 Penalty Runs to the batting side if a thrown/edged ball hits a fielding helmet placed on the ground behind the wicketkeeper, if the fielding team illegally damages the ball, or attempts deceptive 'fake fielding' to distract runners.",
            exampleScenario = "Keeper leaves spare helmet behind stumps; an edge hits the helmet -> 5 Penalty runs added immediately (plus runs completed).",
            gullyDifference = "Use CreasePulse's '+5 PEN' button in Extras or the Pro Pad whenever penalty runs apply.",
            tags = listOf("penalty", "5 runs", "helmet", "fake fielding", "ball tampering", "unfair")
        ),
        CricketRuleEntry(
            id = "mcc_36_lbw",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 36",
            title = "LBW (Leg Before Wicket)",
            quickVerdict = "Official Law 36 (Cannot be LBW if pitching outside leg or hitting bat first)",
            officialSummary = "Batter is OUT LBW if the ball (not a No-Ball) hits pad/body before bat, pitches in line or outside off-stump, impacts in line (unless no shot offered outside off), and would go on to hit the stumps.",
            exampleScenario = "Ball pitches outside leg stump and hits the batter's front pad dead in front: NOT OUT (never LBW if pitching outside leg!).",
            gullyDifference = "Gully and Turf tennis-ball cricket usually plays WITHOUT LBW ('No LBW rule').",
            tags = listOf("lbw", "leg before", "pitching outside leg", "impact", "pad")
        ),
        CricketRuleEntry(
            id = "mcc_37_obstructing",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 37",
            title = "Obstructing the Field & Handled the Ball",
            quickVerdict = "Official Law 37 (Deliberate blocking of throw/fielder = OUT)",
            officialSummary = "A batter is OUT Obstructing the Field if they wilfully obstruct or distract the fielding side by word or action, or wilfully strike a ball with a hand not holding the bat (formerly 'Handled the Ball', now merged into Law 37).",
            exampleScenario = "While running, a batter sticks an arm out specifically to block a fielder's throw at the stumps: OUT Obstructing the Field.",
            gullyDifference = "Accidental deflections off body/bat during natural running are NOT OUT.",
            tags = listOf("obstructing", "handled the ball", "block throw", "hand")
        ),
        CricketRuleEntry(
            id = "mcc_34_hit_twice",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 34",
            title = "Hit the Ball Twice",
            quickVerdict = "Official Law 34 (Illegal to hit twice EXCEPT solely to guard stumps)",
            officialSummary = "If a ball strikes a batter's bat or body and stops near the stumps, the batter MAY kick or tap the ball away solely to protect their wickets — but CANNOT hit it a second time to score runs or prevent a catch.",
            exampleScenario = "Ball trickles off bat toward stumps; batter kicks it sideways to save stumps: Legal (NOT OUT, no runs allowed).",
            gullyDifference = "Same in most Sunday Turf matches.",
            tags = listOf("hit twice", "double hit", "guard wicket")
        ),
        CricketRuleEntry(
            id = "mcc_39_stumped",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 39",
            title = "Stumped vs. Run Out",
            quickVerdict = "No attempt to run + No-Ball exempt = Stumped; Attempted run = Run Out",
            officialSummary = "A batter is Out Stumped when out of their ground (not on a No-Ball) without attempting a run, and the wicketkeeper legally puts down the wicket without external fielder help. If they were attempting a run, it is a Run Out (which CAN happen even on a No-Ball!).",
            exampleScenario = "Batter dances down on a Wide and misses; keeper whips off bails -> OUT Stumped (counts as Wide + 1 Wicket for bowler).",
            gullyDifference = "Remember: Stumped off a Wide IS valid and counts toward the bowler's wickets!",
            tags = listOf("stumped", "wicketkeeper", "wide stumping", "crease")
        ),
        CricketRuleEntry(
            id = "mcc_35_hit_wicket",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 35",
            title = "Hit Wicket",
            quickVerdict = "Official Law 35 (Breaking own stumps with bat/body/helmet during shot or set-off)",
            officialSummary = "Striker is Out Hit Wicket if, after the bowler enters delivery stride and while playing the shot or immediately setting off for the first run, the striker's bat, person, or dislodged cap/helmet breaks the stumps.",
            exampleScenario = "Pulling a short ball, batter steps back and knocks off bails with rear heel -> OUT Hit Wicket (bowler gets wicket, except on No-Ball).",
            gullyDifference = "Not out on a No-Ball or Free Hit, or if hit while dodging a throw.",
            tags = listOf("hit wicket", "helmet fell", "stepped on stumps")
        ),
        CricketRuleEntry(
            id = "mcc_20_dead_ball",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 20",
            title = "Dead Ball (Including Spidercam / Obstruction)",
            quickVerdict = "Official Law 20 (Replay ball; runs & dismissals cancelled)",
            officialSummary = "The ball becomes dead when finally settled in the keeper's or bowler's hands, on a boundary, on a wicket, or immediately if it hits overhead broadcast wires/spidercam, if a sightscreen/animal distracts the batter, or if a bowler aborts before delivery.",
            exampleScenario = "Ball hits an overhead wire/drone or low tree branch over the pitch: umpire signals Dead Ball, no runs count, ball is re-bowled.",
            gullyDifference = "In Gully cricket, hitting a parked vehicle, overhead power cable, or stray dog typically triggers Dead Ball.",
            tags = listOf("dead ball", "wire", "tree", "spidercam", "abort")
        ),
        CricketRuleEntry(
            id = "mcc_31_timed_out",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 31",
            title = "Timed Out",
            quickVerdict = "Official Law 31 (Next batter must be ready within 3 min / 90s in T20)",
            officialSummary = "An incoming batter must step onto the field ready to receive the next ball within the statutory time window (3 minutes under MCC Laws; 90 seconds in ICC T20) after a wicket falls, or the fielding captain may appeal for Timed Out.",
            exampleScenario = "Famous 2023 World Cup dismissal: incoming batter arrived late with a broken helmet strap and didn't face within time -> Timed Out on appeal.",
            gullyDifference = "Rarely enforced in casual Sunday games unless a player is missing for several minutes.",
            tags = listOf("timed out", "3 minutes", "90 seconds", "late batter")
        ),
        CricketRuleEntry(
            id = "icc_super_over",
            code = RuleCode.ICC_T20,
            lawNumber = "ICC T20 Cl. 16.3",
            title = "Super Over Tie-Breaker",
            quickVerdict = "Exists in ICC T20/ODI (1 Over, Max 2 Wickets, Repeat if Tied)",
            officialSummary = "When a T20/white-ball match ends tied, teams play a 1-over Super Over (max 2 wickets; 3 nominated batters). Team batting 2nd in the main match bats FIRST in the Super Over. If the Super Over is also tied, subsequent Super Overs are played until a winner emerges.",
            exampleScenario = "Both teams finish on 154. CreasePulse offers 'Play Super Over' right on the tied result card!",
            gullyDifference = "Same 1-over / 2-wicket format works brilliantly in Gully & Sunday tournaments.",
            tags = listOf("super over", "tie", "draw", "tie breaker", "eliminator", "wickets")
        ),
        CricketRuleEntry(
            id = "icc_dls_rain",
            code = RuleCode.ICC_T20,
            lawNumber = "ICC Cl. 16.4 (DLS)",
            title = "Duckworth-Lewis-Stern (DLS) Rain Target",
            quickVerdict = "Exists in ICC Limited Overs (Min 5 overs/side in T20; 20 in ODI)",
            officialSummary = "When rain shortens the second innings, DLS uses remaining overs & wickets lost to calculate a fair Par Score and Revised Target. In T20Is, both sides must face at least 5 overs for a valid match result.",
            exampleScenario = "Team 1 makes 160 in 20 ov. Rain reduces chase to 12 overs -> Revised target calculated via wickets/overs resources.",
            gullyDifference = "Use CreasePulse's built-in 'DLS Target' calculator in the Live Scoring console to apply rain targets in 1 tap.",
            tags = listOf("dls", "duckworth lewis", "rain", "reduced overs", "target", "par score")
        ),
        CricketRuleEntry(
            id = "icc_powerplay",
            code = RuleCode.ICC_T20,
            lawNumber = "ICC T20 Cl. 28.7",
            title = "Powerplay & 30-Yard Circle Fielders",
            quickVerdict = "Exists in ICC T20 (First 6 ov: Max 2 outside; Non-PP: Max 5 outside)",
            officialSummary = "In a 20-over T20, overs 1–6 form the mandatory Powerplay with a maximum of 2 fielders outside the 30-yard circle. After the Powerplay, a maximum of 5 fielders may stand outside the circle (only 4 outside if fielding team fails slow over-rate penalty!).",
            exampleScenario = "If fielding captain puts 3 fielders on the boundary in over 4, umpire immediately calls No-Ball + Free Hit next ball!",
            gullyDifference = "Often adapted in 8–10 over box tournaments (e.g., 2-over Powerplay).",
            tags = listOf("powerplay", "fielding restriction", "circle", "30 yard", "slow over rate")
        ),
        CricketRuleEntry(
            id = "icc_bouncers",
            code = RuleCode.ICC_T20,
            lawNumber = "ICC T20 Cl. 41.6",
            title = "Short-Pitched / Bouncer Limits",
            quickVerdict = "Exists in ICC (2 bouncers per over in T20/ODI; Above head = Wide)",
            officialSummary = "Bowlers may deliver up to 2 fast short-pitched deliveries between shoulder and head height per over in T20s/ODIs. A 3rd bouncer in the same over is called No-Ball. Any ball passing clear above the striker's head standing upright is a Wide (or No-Ball if excessive).",
            exampleScenario = "Bowler bowls two shoulder-high bouncers and tries a third on ball 5 -> Umpire signals No-Ball (Free Hit follows!).",
            gullyDifference = "Underarm or strict below-shoulder speed rules apply in most box/terrace games.",
            tags = listOf("bouncer", "short ball", "above head", "wide", "no ball")
        ),
        CricketRuleEntry(
            id = "icc_overthrow",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 19.8",
            title = "Overthrow Runs & Crossing Rule",
            quickVerdict = "Runs already run + overthrow boundary count together (if crossed)",
            officialSummary = "If a fielder throws wildly and the ball crosses the boundary rope for 4 overthrows, the batters get the runs already completed PLUS the 4 boundary runs — provided they had already crossed for the run in progress when the fielder released the throw.",
            exampleScenario = "Batters complete 1 run, haven't crossed on the 2nd when fielder throws, ball goes for 4 -> total 1 + 4 = 5 runs.",
            gullyDifference = "Tap 'Overthrows / Extra' or adjust runs in CreasePulse's Extras modal.",
            tags = listOf("overthrow", "misfield", "boundary throw", "19.8")
        ),
        CricketRuleEntry(
            id = "gully_one_tip",
            code = RuleCode.GULLY_TURF,
            lawNumber = "Gully Classic",
            title = "One-Tip One-Hand Catch (Tap Out)",
            quickVerdict = "GULLY ONLY (Does NOT exist in MCC/ICC Cricket)",
            officialSummary = "In official MCC/ICC cricket, any ball touching the ground before being caught is strictly NOT OUT. However, in street/gully cricket with tight spaces, catching cleanly with ONE hand on the very first bounce is traditionally OUT.",
            exampleScenario = "Batter smashes off the wall/floor once and fielder plucks it cleanly one-handed -> Out in Gully (unless agreed 'No 1-Tip').",
            gullyDifference = "Does NOT exist in official cricket laws; agree before toss in Sunday games!",
            tags = listOf("one tip", "one hand", "1 tip 1 hand", "bounce catch", "gully", "street")
        ),
        CricketRuleEntry(
            id = "gully_wall_1d2d",
            code = RuleCode.GULLY_TURF,
            lawNumber = "Gully / Box Turf",
            title = "1D / 2D / 3D Declared Wall Runs",
            quickVerdict = "GULLY / BOX TURF (Preset runs awarded for hitting net/wall zones)",
            officialSummary = "Box & gully matches replace big boundaries with zone scoring: hitting specific walls/nets declares 1, 2, or 3 runs ('1D', '2D', '3D') without needing to sprint between wickets.",
            exampleScenario = "Ball hits side net cleanly on the bounce -> 1D (1 declared run). CreasePulse provides a quick '1D Wall' button in Gully mode.",
            gullyDifference = "Standard MCC cricket requires physical running unless the ball reaches the boundary (4 or 6).",
            tags = listOf("1d", "2d", "3d", "wall", "declared", "box cricket", "turf", "net")
        ),
        CricketRuleEntry(
            id = "gully_direct_six_out",
            code = RuleCode.GULLY_TURF,
            lawNumber = "Gully Classic",
            title = "Direct Over-Wall / Window Hit & Out",
            quickVerdict = "GULLY ONLY ('Tu hi laayega' — hitting out of compound = OUT)",
            officialSummary = "Not an MCC law, but ubiquitous in apartment/terrace/street cricket: hitting the ball on the full over a compound fence, neighbor's balcony, or breaking glass counts as OUT (and the batter fetches the ball!).",
            exampleScenario = "Swinging across the line into an adjacent house on the full -> OUT under Gully compound rule.",
            gullyDifference = "In official cricket, clearing the boundary on the full is always 6 runs!",
            tags = listOf("six out", "direct out", "compound", "window", "gully")
        ),
        CricketRuleEntry(
            id = "gully_last_man",
            code = RuleCode.GULLY_TURF,
            lawNumber = "Gully / Turf Rule",
            title = "Last Man Standing (Solo Batting)",
            quickVerdict = "GULLY / BOX TURF (Official MCC requires 2 batters unless Last Man agreed)",
            officialSummary = "Under MCC Laws, an innings ends as soon as 10 wickets fall (or playersPerSide - 1) because a batter cannot bat without a partner. In Gully & 6-a-side box cricket, 'Last Man Batting' lets the final remaining batter stay solo until bowled/caught/run out at striker's end.",
            exampleScenario = "Team is 5 down in a 6-player match; the 6th batter keeps batting solo until out or overs end.",
            gullyDifference = "CreasePulse natively supports both 'Last-Man Batting' AND 'Single-Batter Solo Mode'!",
            tags = listOf("last man", "solo", "single batter", "one batter", "all out")
        ),
        CricketRuleEntry(
            id = "gully_same_bowler",
            code = RuleCode.GULLY_TURF,
            lawNumber = "Gully / Sunday Pickup",
            title = "Consecutive Overs by Same Bowler",
            quickVerdict = "GULLY ONLY (Strictly forbidden in MCC Law 17.8)",
            officialSummary = "Under MCC Law 17.8, no bowler may bowl two overs consecutively in the same innings. However, casual Sunday & Gully games allow 'Bowl Again' so one willing bowler can bowl back-to-back overs.",
            exampleScenario = "At over-end in CreasePulse Gully Mode, tap the 'Bowl Again' quick button to keep the same bowler going.",
            gullyDifference = "Disabled automatically in official Cloud Leagues; configurable in Quick Gully setup.",
            tags = listOf("same bowler", "consecutive overs", "back to back", "unlimited overs")
        ),
        CricketRuleEntry(
            id = "gully_trial_ball",
            code = RuleCode.GULLY_TURF,
            lawNumber = "Gully Classic",
            title = "Trial Ball (First Ball Practice)",
            quickVerdict = "GULLY ONLY (Does NOT exist in official MCC/ICC Cricket)",
            officialSummary = "Street cricket often allows 1 'Trial Ball' at the start of an innings/new bowler spell where neither runs nor wickets count while testing bounce. Official cricket starts live from Ball 0.1 with zero practice deliveries.",
            exampleScenario = "Batter gets bowled on the agreed 'Trial Ball' -> Not Out, innings starts fresh from 0.1.",
            gullyDifference = "Always announce 'Trial Ball' before the bowler runs in!",
            tags = listOf("trial ball", "first ball", "practice ball", "gully")
        ),
        CricketRuleEntry(
            id = "mcc_17_8_ball_count",
            code = RuleCode.MCC_LAWS,
            lawNumber = "Law 17",
            title = "Number of Balls per Over (6 Standard / 4, 5, 8 Gully)",
            quickVerdict = "Standard MCC/ICC = 6 legal balls; Gully supports 4, 5, 6, or 8",
            officialSummary = "Modern official cricket specifies 6 fair deliveries per over (historically 8-ball overs were used in Australia/NZ until 1979). Extras (Wides and No-Balls) do not count toward the over quota.",
            exampleScenario = "Even in a 5-ball or 8-ball Gully match, 2 wides in an over require bowling 2 extra deliveries.",
            gullyDifference = "Select 4, 5, 6, or 8 balls per over directly in CreasePulse's Gully Setup Wizard.",
            tags = listOf("balls per over", "8 ball", "4 ball", "over length")
        )
    )

    fun searchRules(query: String, filter: RuleCode = RuleCode.ALL): List<CricketRuleEntry> {
        val base = if (filter == RuleCode.ALL) allRules else allRules.filter { it.code == filter }
        val q = query.trim().lowercase()
        if (q.isBlank()) return base

        val tokens = q.split(Regex("\\s+")).filter { it.length >= 2 }.ifEmpty { listOf(q) }
        return base.mapNotNull { entry ->
            var score = 0
            val hayTitle = entry.title.lowercase()
            val hayLaw = entry.lawNumber.lowercase()
            val hayVerdict = entry.quickVerdict.lowercase()
            val hayBody = "${entry.officialSummary} ${entry.exampleScenario} ${entry.gullyDifference}".lowercase()
            val hayTags = entry.tags.joinToString(" ")

            if (hayTitle.contains(q) || hayLaw.contains(q)) score += 25
            if (hayTags.contains(q)) score += 20
            tokens.forEach { t ->
                if (hayTitle.contains(t)) score += 10
                if (hayLaw.contains(t)) score += 8
                if (hayTags.contains(t)) score += 8
                if (hayVerdict.contains(t)) score += 6
                if (hayBody.contains(t)) score += 3
            }
            if (score > 0) entry to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }

    fun buildGroundedPromptContext(question: String): Pair<List<CricketRuleEntry>, String> {
        val topMatches = searchRules(question, RuleCode.ALL).take(5)
        val contextText = if (topMatches.isEmpty()) {
            "No exact keyword hit in top summary cards; consult full MCC Laws of Cricket 2022+, ICC T20 Playing Conditions, and common Gully Cricket customs."
        } else {
            topMatches.joinToString("\n\n") { r ->
                """
                [${r.code.label} • ${r.lawNumber}] ${r.title}
                Verdict: ${r.quickVerdict}
                Rule: ${r.officialSummary}
                Example: ${r.exampleScenario}
                Gully Variation: ${r.gullyDifference}
                """.trimIndent()
            }
        }
        return topMatches to contextText
    }
}
