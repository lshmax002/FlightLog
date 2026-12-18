package com.example.domain

import com.example.model.DurationReferenceGroup

internal enum class DebriefBucket {
    UNSET,
    SPRINT,
    SHORT,
    MEDIAN,
    RELAXED,
    LONG,
    MARATHON,
    ULTRA
}

internal data class DebriefTemplate(
    val style: DebriefStyle,
    val badge: String,
    val headline: String,
    val encouragement: String
)

internal data class GroupFlavor(
    val shortName: String,
    val corridor: String,
    val greeting: String,
    val medianPraise: String,
    val extendedNote: String
)

/**
 * Multi-style, respectful, lighthearted template catalog for [FlightDebriefEngine].
 *
 * Placeholders resolved at evaluation time:
 * - `{nick}`: optional pilot nickname with trailing comma (e.g. `"星尘，"`) or empty string
 * - `{elapsed}`: formatted duration (e.g. `"8分钟"`, `"4分32秒"`)
 * - `{group}`: concise reference group label (e.g. `"亚洲人群"`, `"全球综合"`)
 * - `{corridor}`: playful aviation corridor name for the chosen group
 * - `{median}`: group's median range (e.g. `"4–7 分钟"`)
 * - `{typical}`: group's typical range (e.g. `"4–15 分钟"`)
 */
internal object FlightDebriefCatalog {

    val groupFlavors: Map<DurationReferenceGroup, GroupFlavor> = mapOf(
        DurationReferenceGroup.GLOBAL to GroupFlavor(
            shortName = "全球综合",
            corridor = "环球标准空域",
            greeting = "国际航道信号满格",
            medianPraise = "稳稳贴合全球常见的 {median} 节律核心",
            extendedNote = "放在环球 {typical} 常规带里也相当亮眼"
        ),
        DurationReferenceGroup.ASIAN to GroupFlavor(
            shortName = "亚洲人群",
            corridor = "亚太季风航路",
            greeting = "亚太塔台灯火通明",
            medianPraise = "恰好落在亚太参考 {median} 的舒展区间",
            extendedNote = "比亚洲参考常见的 {typical} 飞得更悠长"
        ),
        DurationReferenceGroup.EUROPEAN_AMERICAN to GroupFlavor(
            shortName = "欧美人群",
            corridor = "跨洋云际航路",
            greeting = "跨大西洋频段清晰",
            medianPraise = "与欧美参考 {median} 的巡航节拍同频共振",
            extendedNote = "越过了欧美常见 {typical} 的常规航段"
        ),
        DurationReferenceGroup.AFRICAN to GroupFlavor(
            shortName = "非洲人群",
            corridor = "赤道星穹航路",
            greeting = "赤道晴空能见度极佳",
            medianPraise = "契合非洲参考 {median} 舒展大气的节奏",
            extendedNote = "即便在 {typical} 的宽广航道里也足够出众"
        ),
        DurationReferenceGroup.LATIN_AMERICAN to GroupFlavor(
            shortName = "拉美人群",
            corridor = "南美洋流航路",
            greeting = "安第斯晚风与鼓点同频",
            medianPraise = "踩准了拉美参考 {median} 自由松弛的节拍",
            extendedNote = "在 {typical} 的长距参考带外依然游刃有余"
        ),
        DurationReferenceGroup.MIDDLE_EAST_SOUTH_ASIA to GroupFlavor(
            shortName = "中东与南亚人群",
            corridor = "丝路星海航路",
            greeting = "印度洋暖风护航顺畅",
            medianPraise = "自然安放在 {median} 的静谧中位带中",
            extendedNote = "超出该组 {typical} 的常见航程，沉稳有余"
        )
    )

    val templatesByBucket: Map<DebriefBucket, List<DebriefTemplate>> = mapOf(
        DebriefBucket.UNSET to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "隐身巡航",
                "{nick}雷达记录到一次静默起降。",
                "本次航程未开启秒表，属于无线电静默飞行。{corridor}欢迎一切不设限的放松，随时也可以点击编辑补全时长坐标。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "无痕掠影",
                "{nick}云层只记下了风，没记下钟表。",
                "有些时刻本来就不需要被分秒框住。就像一颗悄然划过夜空的流星，留下轻盈与安宁，便已足够完整。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "神秘航班",
                "{nick}这班飞机把黑匣子静音了！",
                "塔台翻遍了仪表盘只看到一行“机密”。不想被数字打扰完全没毛病，毕竟快乐才是这趟航班唯一的头等舱。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "随心留白",
                "{nick}给自己留了一段不被计时的空白。",
                "只记录“来过”本身就很有意义。不必每次都精确到分钟，愿意诚实照料自己的当下状态，已经很棒了。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "忘机一刻",
                "{nick}不问几何，只问此刻安然。",
                "放下刻度的瞬间，时间反而变宽了。想对比{group}参考曲线时再补录，不想看时，就让它安静停泊吧。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "踏雪无痕",
                "{nick}来去如风，未留漏刻之迹。",
                "高手过招从不拘泥招式几合，但求念头通达、身轻如燕。此番洒脱而归，塔台抱拳致意。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "幽灵信号",
                "{nick}检测到一段加密零时戳脉冲。",
                "在{corridor}的高维频段里，你选择了隐身模式。主控台已归档本次跃迁，需要遥测曲线时随时补充时长。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "表演赛段",
                "{nick}精彩完成一场不计分友谊赛！",
                "今天没有计时器也没有记分牌，纯粹享受节奏本身！观众席一片松弛的掌声，状态舒服就是最佳表现。"
            )
        ),

        DebriefBucket.SPRINT to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "极速起降",
                "{nick}{elapsed}完成闪电返航！",
                "起落架刚收起便利落触地，短距通场干脆果断。{group}的 {typical} 只是统计区间，偶发的快速解压在塔台天天可见。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "闪翼触地",
                "{nick}塔台咖啡还没凉，你已经落地了！",
                "这波叫“极简主义高效释放”，绝不浪费一秒宝贵电量。疲惫、兴奋度或环境都会左右时长，笑一笑，完全别往心里去。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "轻装解压",
                "{nick}快速卸下压力，也是温柔的自我照顾。",
                "不到一分钟的短途航程并不代表任何问题。你今天也许只是累了、或者就想迅速放松一下，舒服和自在永远排在第一位。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "惊鸿一瞥",
                "{nick}像一滴夏雨，轻落即散。",
                "短短{elapsed}，风拂过跑道便归于平静。夜空从不苛责流星不够漫长，片刻的明亮同样让人心头一松。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "百米冲刺",
                "{nick}起跑即冲线，教科书级爆发力！",
                "裁判还没按稳秒表，选手已经潇洒撞线！不是每场比赛都要跑马拉松，短跑也有短跑的爽快与利落。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "当机立断",
                "{nick}起念而行，尽兴而止。",
                "长短本是外界的尺，顺心才是内在的度。{elapsed}收放之间毫不拖泥带水，心绪回稳便是圆满。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "瞬时跃迁",
                "{nick}触发超短距量子折跃（{elapsed}）。",
                "{corridor}能量峰值一闪而过，压力缓存已极速清空。想体验慢速巡航时，下次调低推进功率、放缓呼吸即可。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "电光石火",
                "{nick}一剑出鞘，瞬息归匣！",
                "天下武功唯快不破，但求痛快利落、不恋红尘。此番{elapsed}收剑回气，倒也洒脱自在，且去喝盏热茶。"
            )
        ),

        DebriefBucket.SHORT to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "敏捷航段",
                "{nick}{elapsed}轻盈飞完短途支线！",
                "相比{group}常见的 {median} 中位带略微紧凑，但航姿利落、滑行干脆。状态起伏再正常不过，完全无需给自己加压。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "温柔小憩",
                "{nick}这趟短途飞行轻松又自在。",
                "单人时长本来就深受心情、作息与专注度影响。{elapsed}刚刚好帮你把紧绷的神经松开，这就是一次合格的照顾自己。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "高铁直达",
                "{nick}别人还在检票，你已丝滑出站！",
                "不绕弯、不晚点、精准抵达舒适区。与其盯着 {median} 较劲，不如夸夸自己今天的时间管理堪称模范。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "微风过境",
                "{nick}短短{elapsed}，恰好听完半支小夜曲。",
                "略低于{corridor}的中位高度，却多了几分贴近云朵的轻快。留一点余韵给夜晚，也留一份从容给下一次。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "浅尝辄止",
                "{nick}点到为止，反而清爽通透。",
                "不必为了迎合某条参考线而刻意拉长。{elapsed}里若是心无旁骛、身心松快，便胜过无数漫不经心的久留。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "快充完成",
                "{nick}情绪模块快速刷新（耗时 {elapsed}）。",
                "多巴胺链路短时脉冲已回落至安全基线。对比{group}参考曲线偏左，属于高效的“闪充型”飞行档案。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "快攻得分",
                "{nick}一记漂亮的防守反击，干脆落袋！",
                "节奏明快、毫不拖沓，{elapsed}精准终结回合！如果下次想打阵地战，可以放慢呼吸节奏、把前奏拉舒展一点。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "轻舟短渡",
                "{nick}一叶轻舟，片刻已渡寒江。",
                "虽未及 {median} 之远，然顺水推舟、意兴颇佳。江湖路长，何须计较一时快慢，安然泊岸便是好戏。"
            )
        ),

        DebriefBucket.MEDIAN to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "黄金航道",
                "{nick}{elapsed}精准锁定核心巡航带！",
                "航迹笔直命中{group}的 {median} 中位中心线，高度、速度与着陆姿态全项绿灯，塔台给出教科书级通航评级！"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "恰逢其时",
                "{nick}晚风正好，星轨也落在最稳的弧度。",
                "{elapsed}如一首舒缓完整的乐章，既未匆忙落幕，也未冗长疲惫。在{corridor}里，这是最从容动人的节拍。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "稳稳幸福",
                "{nick}这一趟节奏拿捏得太舒服了！",
                "稳稳落在{group}参考的 {median} 区间内，既充分享受了当下，又没有额外消耗。给自己的掌控感和好状态点个大大的赞。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "天选标准",
                "{nick}你是不是偷看了{group}的参考答案？",
                "{elapsed}卡在 {median} 里简直像用游标卡尺量过一样！不多不少刚刚好，堪称“全自动巡航天花板”。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "中庸之道",
                "{nick}不疾不徐，恰好在平衡点着陆。",
                "过犹不及，适度最美。{elapsed}刚刚好照见身体的真实节律，既不催促也不勉强，松弛感浑然天成。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "最优解锁",
                "{nick}遥测曲线与黄金基线高度重合！",
                "在{corridor}的 {median} 共振窗内稳定巡航，耗时{elapsed}，身心损耗比接近理论最优值，系统推荐一键收藏本航次。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "十环命中",
                "{nick}正中靶心！漂亮的满分降落！",
                "所有裁判齐刷刷亮出高分！{elapsed}完美踩在 {median} 核心节奏点上，体能分配均匀，收官干净利落。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "收放自如",
                "{nick}进退有度，颇具宗师风范。",
                "{elapsed}暗合 {median} 之中正节律，动静皆宜、气定神闲。这般举重若轻的功夫，着实令塔台佩服。"
            ),
            DebriefTemplate(
                DebriefStyle.TOWER,
                "平稳着陆",
                "{nick}一次丝滑无颠簸的标准降落。",
                "{greeting}。本次{elapsed}与{group}主流节律高度一致，体验轻快、恢复迅速，欢迎随时再次申请起飞许可。"
            )
        ),

        DebriefBucket.RELAXED to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "从容漫游",
                "{nick}{elapsed}，一趟优雅的云端巡航！",
                "略高于{group}的 {median} 中位线，仍稳稳停留在 {typical} 的舒适空域内。质感与耐力双在线，机长表现相当稳健。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "漫步星河",
                "{nick}放慢了机翼，多看了两眼晚霞。",
                "在{elapsed}的温柔延展里，你不慌不忙地陪伴自己走过{corridor}。能按喜欢的速度慢慢来，本身就是一件浪漫的事。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "沉浸舒展",
                "{nick}给自己了一场很踏实的放松时光。",
                "处在 {typical} 的舒缓区间上段，说明你今晚格外专注、也足够放松。享受完这份松弛，就安心窝回舒服的日常里吧。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "头等舱位",
                "{nick}这是直接升舱享受慢生活了！",
                "{elapsed}既轻松跑赢 {median} 中位线，又懂得分寸绝不加班。塔台表示：这种稳重又优雅的乘客请多来几打。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "悠然见山",
                "{nick}慢半拍，世界反而更清晰。",
                "不赶时间的航程最见风度。{elapsed}里把呼吸和感受都铺展开来，在 {typical} 的余裕之中从容收尾。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "深潜同步",
                "{nick}进入沉浸式宽频巡航（{elapsed}）。",
                "信号平稳漂浮于{group}常见 {typical} 区间上沿，氛围渲染拉满，情绪仪表盘显示“极度平和”。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "稳健控场",
                "{nick}掌控全场节奏，大师级控球！",
                "{elapsed}打得有板有眼，越过 {median} 依然从容不迫。体能储备扎实，该提速时果断，该收尾时利落。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "闲庭信步",
                "{nick}云淡风轻，游刃于青冥之间。",
                "{elapsed}舒展自如，略胜 {median} 常度而不显疲态。正如泛舟湖上听风赏月，尽兴而归，好不惬意。"
            )
        ),

        DebriefBucket.LONG to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "长途续航",
                "{nick}{elapsed}！续航指标直接拉满！",
                "已飞越{group}常见的 {typical} 常规航道，正式进入高空远航区。耐力和沉浸感都很亮眼，降落后记得多留意休整。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "双倍油箱",
                "{nick}你的油箱是不是偷偷扩容了？",
                "{elapsed}直接把 {typical} 的常规航线甩在身后！不过塔台温馨提示：咱是享受风景的客机，可不是硬扛的耐力测试机哦。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "高空远航",
                "{nick}穿过层层云海，飞向更深的夜色。",
                "{elapsed}的漫长巡航里，专注如星光般安静绵长。偶尔远行一次很迷人，也别忘了在合适的时候轻盈落回地面。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "耐心陪伴",
                "{nick}这一趟飞得真久，辛苦啦。",
                "超出 {typical} 区间意味着你投入了不少精力与耐心。享受过程固然好，也要温柔倾听身体的疲惫信号，现在先好好歇歇吧。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "久行知止",
                "{nick}远航虽美，亦知何时收帆。",
                "{elapsed}足以看尽沿途云卷云舒。延长并非唯一的标准，能够觉察身体的余力与满足感，才是更深的自在。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "超频航行",
                "{nick}推进器持续输出 {elapsed}，突破常规阈值！",
                "在{corridor}飞出 {typical} 之外的深空轨迹。当前散热需求上升，建议立即切换至低功耗休眠与补水模式。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "加时鏖战",
                "{nick}耐力惊人！精彩拿下加时赛！",
                "越过 {typical} 常规时间依然保持高专注度，这份体能确实让人点赞。赛后拉伸、补水和休息同样是冠军必修课！"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "内力深厚",
                "{nick}气沉丹田，连行{elapsed}不乱章法！",
                "远超 {typical} 寻常脚程，足见功底绵长。只是武林亦讲张弛有度，久战易耗心神，收功后宜静养调息。"
            )
        ),

        DebriefBucket.MARATHON to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "洲际远航",
                "{nick}{elapsed}，飞出一条洲际级航线！",
                "远超{group}常规 {typical} 的超长航程，毅力确实令人惊叹。但飞行不是耐久竞赛，舒服与健康永远比数字更重要。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "跨洋纪录",
                "{nick}差点把塔台雷达值班员熬到下班！",
                "{elapsed}的超长待机，连自动巡航系统都想给你递毛巾！给自己点个赞，然后赶紧关机躺平，别跟自己较劲啦。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "辛苦返航",
                "{nick}飞了这么久，现在彻底放松下来吧。",
                "半小时以上的航程会消耗不少体力与精力。偶尔沉浸没关系，下次如果觉得累了或分心了，随时可以温柔按下停止键。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "星夜长征",
                "{nick}从一颗星飞到另一颗星，足足{elapsed}。",
                "漫长的航迹在{corridor}上划出金色长弧。再美的长途旅行，最终都归于一盏暖灯和一场安稳的深睡。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "铁人完赛",
                "{nick}全马级耐力，顺利冲过终点拱门！",
                "{elapsed}的高强度持久战画上句号！教练组已拉响“赛后恢复”一级提醒：立刻补水、放松肌肉，拒绝连续作战。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "适可而安",
                "{nick}行至水穷处，宜早坐看云起。",
                "{elapsed}已然足够漫长。真正的掌控并非越久越好，而是懂得在最惬意、尚未透支的节点微笑着收回翅膀。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "深空跃迁",
                "{nick}完成 {elapsed} 跨星系长距航行。",
                "引擎长时间高负载运转，超出 {typical} 常规区间数倍。主控台建议开启强制冷却周期，优先补充水分与睡眠。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "千里独行",
                "{nick}长途奔袭{elapsed}，堪称奇人！",
                "虽显惊人耐力，然真气不宜过耗。江湖规矩，大战之后必闭关数日以复元气，还望少侠善自珍重。"
            )
        ),

        DebriefBucket.ULTRA to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "传奇航程",
                "{nick}{elapsed}……全塔台起立迎接返航！",
                "一小时以上的超长记录罕见非常（顺便确认一下是不是忘了关计时器哦）。无论如何，现在立刻停止消耗、好好休息吧！"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "忘记关表？",
                "{nick}{elapsed}，你确定不是顺便睡了一觉？",
                "如果真是全程清醒飞行，塔台先献上膝盖，再迅速递上一杯温水和床单！如果是忘了点停止，记得点下方编辑改一下时长哦。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "快去歇息",
                "{nick}这么长的航程，身体一定需要温柔恢复。",
                "{elapsed}远远超出常规 {typical} 范围。请一定爱护自己，避免刻意久拖或熬夜，也记得核对一下计时是否准确。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "光年日志",
                "{nick}航行时钟突破 60 分钟大关（{elapsed}）。",
                "遥测模块提示：可能是史诗级续航，也可能存在计时器挂机。建议立即补水休整，并按需修正本次航程时长。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "归帆入港",
                "{nick}万水千山走遍，此刻最宜安眠。",
                "过长时间的停留容易让人精力透支。把多余的执念留在云端，喝口温水，安心回到平静踏实的休息里吧。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "闭关出山",
                "{nick}此番竟历时{elapsed}，恍如隔世！",
                "纵是绝世高手亦不可久战损神。若系漏刻忘停，不妨手动校准；若系真切苦修，快去好生歇息数日！"
            )
        )
    )

    val unsetHealthTips = listOf(
        "补充时长能解锁更精准的人群节律曲线；不填也没关系，轻松记录就好。",
        "日常保持规律作息与适度节奏，身心状态会比任何数字都更有说服力。",
        "着陆后记得顺手补水、注意清洁，并给自己留出安静放空的几分钟。",
        "睡前记录完后放下手机、盖好被子，让夜晚以一场好眠收尾。"
    )

    val quickHealthTips = listOf(
        "着陆后喝口温水、做三次缓慢深呼吸，让心率平稳切换回日常节奏。",
        "稍微活动一下肩颈与腰背，别立刻长时间紧盯屏幕或投入高强度工作。",
        "单次快慢受疲惫、压力和情绪影响很大，规律作息会让状态更从容。",
        "注意及时清洁与局部干爽透气，保持轻松心态就是最好的保养。",
        "下次想多享受一会儿时，可以提前放慢呼吸与环境节奏，无需刻意催促。",
        "偶尔只想快速解压完全正常，记得补充水分，给自己几分钟静静发呆。"
    )

    val balancedHealthTips = listOf(
        "着陆后喝几口温水、稍作放松，保持适度频次与充足睡眠更益于健康。",
        "起身走动片刻或伸个懒腰，留意身体发出的信号，维持这份舒适的松弛感。",
        "若是睡前起飞，别忘了注意保暖、放下手机，带着轻盈的心情早点入睡。",
        "记得保持动作轻柔与舒适润滑，避免摩擦不适，着陆后好好歇一歇。",
        "顺手补水、注意个人卫生与局部透气，给身体留出足够的自然恢复间隔。",
        "均衡的节律配合适度有氧运动和规律睡眠，会让整体精力长期在线。"
    )

    val extendedHealthTips = listOf(
        "健康提醒：航程较长会消耗更多精力，过程中注意放轻力度、避免过度摩擦，着陆后多喝水好好休息。",
        "健康提醒：长时间持续容易引起局部疲惫或充血不适，注意循序渐进，别刻意久拖，现在安心补水休息吧。",
        "健康提醒：单次持续过久可能带来酸胀或精力透支，近期适当多留几天恢复间隔，避免熬夜叠加疲劳。",
        "健康提醒：飞行不是耐久竞赛，觉得疲惫或分心时随时适时降落，赶紧喝杯温水伸个懒腰放松一下。",
        "健康提醒：延长时长记得更注重舒适润滑与及时清洁，若出现不适感请务必暂停并充分休养。",
        "健康提醒：久坐或久躺后可以温和活动一下腰腹和下肢，促进循环，让身体尽快回到轻盈状态。"
    )
}
