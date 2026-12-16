package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.model.DurationReferenceGroup

enum class DebriefTone {
    QUICK,
    BALANCED,
    EXTENDED
}

@Immutable
data class FlightDebrief(
    val badge: String,
    val headline: String,
    val encouragement: String,
    val healthTip: String,
    val tone: DebriefTone,
    val formattedElapsed: String
)

/**
 * Generates lighthearted, encouraging, health-conscious debrief messages after a timed flight.
 * Duration benchmarks rely strictly on general published clinical literature (typical unassisted
 * median ~4–7 min, relaxed common range ~4–15 min) with no fabricated demographic gaps.
 */
object FlightDebriefEngine {

    private data class DebriefTemplate(
        val badge: String,
        val headline: String,
        val encouragement: String,
        val healthTip: String
    )

    private val sprintTemplates = listOf(
        DebriefTemplate(
            badge = "极速起降",
            headline = "%s这次是闪电返航模式！",
            encouragement = "不到 1 分钟就利落收官，轻装解压、效率拉满。偶尔只想快速放松一下再正常不过，完全不必给自己贴标签。",
            healthTip = "着陆后喝口温水、深呼吸放慢心率，让身体舒缓切换回日常节奏。"
        ),
        DebriefTemplate(
            badge = "闪翼触地",
            headline = "%s完成了一次超短距试飞！",
            encouragement = "状态、疲惫度和心情都会左右每次时长，快速释放也是一种很好的减压方式，保持轻松心态最重要。",
            healthTip = "记得补充点水分，稍微伸展一下肩颈和腰背，别马上投入高强度用眼。"
        )
    )

    private val shortTemplates = listOf(
        DebriefTemplate(
            badge = "轻盈短途",
            headline = "%s这趟短途巡航干净利落！",
            encouragement = "不拖泥带水、精准卸下压力。单人时长本来就因人因时而异，随心舒服就是最棒的节奏。",
            healthTip = "顺手喝杯水、放松休息片刻，下次想慢一点时也可以放缓呼吸与节奏。"
        ),
        DebriefTemplate(
            badge = "敏捷航段",
            headline = "%s稳稳飞完一段高效航线！",
            encouragement = "状态够直接，放松够干脆。不必拿单次数字衡量自己，身心感到愉悦和轻松才是核心指标。",
            healthTip = "注意及时清洁并稍作休整，规律作息会让下一次状态更从容。"
        )
    )

    private val medianTemplates = listOf(
        DebriefTemplate(
            badge = "黄金航道",
            headline = "%s精准命中黄金巡航带！",
            encouragement = "稳稳落在全球常见的 4–7 分钟核心参考区间，节律自然、收放自如，这一趟飞得相当漂亮！",
            healthTip = "着陆后记得补充温水、稍作放松，保持适度频次与充足睡眠更益于健康。"
        ),
        DebriefTemplate(
            badge = "标杆巡航",
            headline = "%s这波节奏拿捏得恰到好处！",
            encouragement = "刚好卡在临床常见中位区间内，既充分享受了当下，又没有额外负担，给自己的掌控感点个赞。",
            healthTip = "起身活动一下、喝几口水，留意身体信号，继续维持这份松弛感。"
        ),
        DebriefTemplate(
            badge = "平稳着陆",
            headline = "%s一次教科书级的标准着陆！",
            encouragement = "时长均衡、体验轻快，符合绝大多数人的日常舒适区间，塔台为你送上五星好评。",
            healthTip = "休息片刻再继续忙碌，睡前起飞的话别忘了盖好被子早点入睡。"
        )
    )

    private val relaxedTemplates = listOf(
        DebriefTemplate(
            badge = "从容漫游",
            headline = "%s享受了一趟惬意的舒适巡航！",
            encouragement = "从容展开、耐心陪伴自己，稳稳处在常见的放松区间内，专注力和节奏感都很在线。",
            healthTip = "航程结束后多喝些水，避免立刻受凉，注意放松下半身与腰腹肌肉。"
        ),
        DebriefTemplate(
            badge = "云端巡航",
            headline = "%s在云端悠闲巡航了一小会儿！",
            encouragement = "不急不躁、游刃有余，能按自己喜欢的速度慢慢来，本身就是很棒的自我照顾。",
            healthTip = "记得保持动作轻柔与舒适润滑，避免摩擦不适，着陆后好好歇一歇。"
        ),
        DebriefTemplate(
            badge = "优雅降落",
            headline = "%s这趟航程质感与耐力双在线！",
            encouragement = "节奏舒展、收尾从容，处在大众常见的舒缓时长范围内，今晚的心情仪表盘一定很稳定。",
            healthTip = "顺手补水、注意卫生与局部透气，给身体留出足够的恢复间隔。"
        )
    )

    private val longTemplates = listOf(
        DebriefTemplate(
            badge = "长途续航",
            headline = "%s的续航能力直接拉满！",
            encouragement = "超出了常见 4–15 分钟的常规参考带，耐力和沉浸感确实亮眼，妥妥的长航程机长。",
            healthTip = "健康提醒：航程较长会消耗更多精力，建议过程中放轻力度、避免过度摩擦，着陆后多喝水好好休息。"
        ),
        DebriefTemplate(
            badge = "高空远航",
            headline = "%s完成了一次高耐力巡航！",
            encouragement = "偶尔想多停留一会儿享受过程完全可以，你的专注度很厉害，但也别忘了倾听身体的真实感受。",
            healthTip = "健康提醒：长时间持续容易引起局部疲惫或充血不适，注意循序渐进，别刻意久拖，现在安心补水休息吧。"
        )
    )

    private val marathonTemplates = listOf(
        DebriefTemplate(
            badge = "洲际远航",
            headline = "%s飞出了一条洲际级航线！",
            encouragement = "半小时以上的超长续航，毅力和体能真的有点东西！不过飞行不是耐久竞赛，舒服永远比数字更重要。",
            healthTip = "健康提醒：单次持续过久可能带来局部疲劳、酸胀或精力透支，以后记得量力而行、适时降落，赶紧喝杯温水伸个懒腰休息！"
        ),
        DebriefTemplate(
            badge = "跨洋纪录",
            headline = "%s差点把塔台雷达熬到下班！",
            encouragement = "体能储备相当惊人，但真正优秀的机长也懂得适时返航。给自己一点掌声，然后彻底放松下来吧。",
            healthTip = "健康提醒：避免长时间过度刺激与熬夜，近期适当多留几天恢复间隔，注意清洁与水分补充。"
        )
    )

    fun evaluate(
        elapsedSeconds: Int,
        group: DurationReferenceGroup,
        nickname: String,
        seed: Int = 0
    ): FlightDebrief {
        val safeSeconds = elapsedSeconds.coerceAtLeast(0)
        val prefix = nickname.trim().takeIf { it.isNotEmpty() }?.let { "${it}，" } ?: ""
        val minLowSec = group.typicalMinMinutes * 60
        val medianHighSec = (group.medianMaxMinutes + 1) * 60
        val typicalHighSec = (group.typicalMaxMinutes + 1) * 60

        val (pool, tone) = when {
            safeSeconds < 60 -> sprintTemplates to DebriefTone.QUICK
            safeSeconds < minLowSec - 60 -> shortTemplates to DebriefTone.QUICK
            safeSeconds < medianHighSec -> medianTemplates to DebriefTone.BALANCED
            safeSeconds < typicalHighSec -> relaxedTemplates to DebriefTone.BALANCED
            safeSeconds < 30 * 60 -> longTemplates to DebriefTone.EXTENDED
            else -> marathonTemplates to DebriefTone.EXTENDED
        }
        val idx = ((safeSeconds + seed.coerceAtLeast(0)) % pool.size + pool.size) % pool.size
        val chosen = pool[idx]
        val formatted = formatElapsedReadable(safeSeconds)
        return FlightDebrief(
            badge = chosen.badge,
            headline = String.format(chosen.headline, prefix),
            encouragement = chosen.encouragement,
            healthTip = chosen.healthTip,
            tone = tone,
            formattedElapsed = formatted
        )
    }

    fun formatElapsedReadable(elapsedSeconds: Int): String {
        val safe = elapsedSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return when {
            hours > 0 -> "${hours}小时${mins}分${secs}秒"
            mins > 0 && secs > 0 -> "${mins}分${secs}秒"
            mins > 0 -> "${mins}分钟"
            else -> "${secs}秒"
        }
    }
}
