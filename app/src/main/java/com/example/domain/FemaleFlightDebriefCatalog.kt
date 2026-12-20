package com.example.domain

import com.example.model.DurationReferenceGroup

/**
 * Female Miner & Excavation edition debrief catalog for [FlightDebriefEngine].
 *
 * Mirrors [FlightDebriefCatalog] with 8 duration buckets x 8 distinct persona styles = 64
 * completely rewritten, respectful, playful, empowering templates blending mining / excavation /
 * starlight crystal spring imagery with warm women's self-care.
 */
internal object FemaleFlightDebriefCatalog {

    val styleLabels: Map<DebriefStyle, String> = mapOf(
        DebriefStyle.TOWER to "硬核调度",
        DebriefStyle.POETIC to "诗意星泉",
        DebriefStyle.WARM to "温暖治愈",
        DebriefStyle.WITTY to "幽默段子",
        DebriefStyle.ZEN to "哲学松弛",
        DebriefStyle.CYBER to "赛博矿站",
        DebriefStyle.WUXIA to "古风寻脉",
        DebriefStyle.SPORTS to "赛事解说"
    )

    val groupFlavors: Map<DurationReferenceGroup, GroupFlavor> = mapOf(
        DurationReferenceGroup.GLOBAL to GroupFlavor(
            shortName = "全球综合",
            corridor = "环球星辉矿带",
            greeting = "全球井下无线电满格",
            medianPraise = "稳稳踩在女性常见 {median} 的黄金矿层上",
            extendedNote = "放在环球女性 {typical} 常见跨度里也格外丰沛"
        ),
        DurationReferenceGroup.ASIAN to GroupFlavor(
            shortName = "亚洲人群",
            corridor = "亚太暖玉矿脉",
            greeting = "亚太矿灯一路长明",
            medianPraise = "恰好落在亚太参考 {median} 的温润矿层中",
            extendedNote = "比亚洲参考常见的 {typical} 挖得更从容绵长"
        ),
        DurationReferenceGroup.EUROPEAN_AMERICAN to GroupFlavor(
            shortName = "欧美人群",
            corridor = "跨洋琥珀矿区",
            greeting = "跨洋勘探频段清晰",
            medianPraise = "与欧美参考 {median} 的深掘节拍同频共振",
            extendedNote = "轻松越过了欧美女性常见 {typical} 的常规矿段"
        ),
        DurationReferenceGroup.AFRICAN to GroupFlavor(
            shortName = "非洲人群",
            corridor = "赤道星晶矿脉",
            greeting = "赤道地热能量充沛",
            medianPraise = "契合非洲参考 {median} 舒展丰厚的节律",
            extendedNote = "即便在 {typical} 的宽广矿带里也十分亮眼"
        ),
        DurationReferenceGroup.LATIN_AMERICAN to GroupFlavor(
            shortName = "拉美人群",
            corridor = "安第斯翡翠矿层",
            greeting = "山谷泉声与矿灯共鸣",
            medianPraise = "踩准了拉美参考 {median} 自由饱满的节拍",
            extendedNote = "在 {typical} 的长距矿脉外依然游刃有余"
        ),
        DurationReferenceGroup.MIDDLE_EAST_SOUTH_ASIA to GroupFlavor(
            shortName = "中东与南亚人群",
            corridor = "丝路琉璃矿道",
            greeting = "地下暗河清凉顺畅",
            medianPraise = "安然落在 {median} 的静谧中位矿层中",
            extendedNote = "超出该组 {typical} 的常见作业时长，沉稳而从容"
        )
    )

    val templatesByBucket: Map<DebriefBucket, List<DebriefTemplate>> = mapOf(
        DebriefBucket.UNSET to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "静默勘探",
                "{nick}调度室记录到一次无声下井。",
                "本次作业没有开启秒表，属于轻装静默勘探。{corridor}欢迎一切不被催促的挖掘，想补坐标时随时点击编辑。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "听泉忘时",
                "{nick}岩壁只留下了回声，没记下分秒。",
                "地下星泉从不催促任何人加快脚步。有些美好的时刻就像指尖捧起的一泓清泉，记得微凉与安宁就足够。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "偷闲矿工",
                "{nick}挖掘机把打卡钟塞进安全帽里了！",
                "调度室翻完日志只发现一行“本姑娘开心就好”。不看表才是最顶级VIP矿道体验，毕竟舒坦才是唯一KPI。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "温柔留白",
                "{nick}给自己留了一段不计时的矿洞午休。",
                "只记录“照顾过自己”本身就很有力量。不用每次都卡准秒表，愿意听见身体信号、留点空间给自己，已经很赞了。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "凿石忘机",
                "{nick}不问深浅几许，只问此刻心安。",
                "放下计时器的那一刻，矿洞反而亮堂了。想对照{group}曲线时再补时长，不想看时，就让它静静躺进档案袋吧。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "寻脉无痕",
                "{nick}轻镐点石，未留漏刻之迹。",
                "真正的高手寻脉靠的是灵犀，从不数挥了几镐。此番潇洒而归，矿井调度抱拳送上热茶一盏。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "隐身矿机",
                "{nick}检测到一段加密静默勘测脉冲。",
                "在{corridor}的深层频段里，你开启了零遥测巡检模式。主控台已归档本次作业，需要数据曲线时随时补录。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "友谊试掘",
                "{nick}优雅完成一场不计分表演挖掘！",
                "今天没有秒表没有裁判，纯粹享受挥铲的律动！看台上的荧光矿灯都在为你轻轻摇曳，自在就是满昏表现。"
            )
        ),

        DebriefBucket.SPRINT to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "闪电探矿",
                "{nick}{elapsed}火速采到表层结晶！",
                "铲斗刚落下就利落收工，堪称精准闪电勘探。{group}女性常见区间 {typical} 只是参考，偶尔的快速解压再正常不过。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "一铲见宝",
                "{nick}调度室奶茶还没吸第一口，你已经收工了！",
                "这叫“高效率直击重点”，省电又省心！压力、累了、或者今天就是兴致来得快，完全不需要给时长写检讨书。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "轻盈释压",
                "{nick}快速把紧绷卸下，也是很棒的自我呵护。",
                "一分钟内的小短掘不说明任何问题，每个人、每一天的节奏都不同。你值得在最舒服的时候自由开始、自由结束。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "碎星闪耀",
                "{nick}像一缕穿过岩缝的晨光，短暂而清透。",
                "短短{elapsed}，轻轻叩开一点疲惫的壳。矿脉从不责备晶簇不够庞大，哪怕一闪即逝的明亮，也足够温柔。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "极速开铲",
                "{nick}开局即命中矿心，干净利落的爆发！",
                "秒表指针还没站稳，矿工小姐已经拎着小桶潇洒回营！不是每次作业都要深挖地心，短距爽感同样值得欢呼。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "随心收镐",
                "{nick}意起则掘，意尽则止。",
                "长短从来是别人的标尺，舒服才是自己的罗盘。{elapsed}收放自如，起身喝口温水，让肩颈也松下来。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "脉冲采样",
                "{nick}完成一次瞬时共振取样（{elapsed}）。",
                "{corridor}情绪缓存已极速清理完毕。若想体验更绵长的泉涌节奏，下次放慢铲速、多一点温柔预热就好。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "点石成金",
                "{nick}轻敲一记，便得清泉微漾！",
                "高手探水往往只需一掌，不费多余气力。此番{elapsed}收镐回身，倒也轻快潇洒，且去小憩片刻。"
            )
        ),

        DebriefBucket.SHORT to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "轻巧浅掘",
                "{nick}{elapsed}顺利完成短距矿脉作业！",
                "相比{group}女性常见的 {median} 中位矿层略紧凑，但节奏果断利落。状态有快有慢，永远以体感舒适为第一准绳。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "恰好解压",
                "{nick}用{elapsed}把自己安抚得刚刚好。",
                "不用羡慕别人有多久，身体今天想快一点、早点歇着，听它的准没错。给自己一个肯定的抱抱吧。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "小铲飞舞",
                "{nick}挖掘机挂了二挡，嗖地挖出小惊喜！",
                "既没拖堂也没加班，完美卡在“不耽误追剧也不耽误睡觉”的黄金时长。矿井调度颁发一朵小红花！"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "微雨润石",
                "{nick}岩层浅处亦有清冽甘露。",
                "{elapsed}如山间骤雨，轻轻打湿躁动的尘土。不必每次都期待奔腾瀑布，细水清润亦是难得的好时光。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "轻掘即安",
                "{nick}不求凿穿地心，但求松开眉头。",
                "短暂而真诚的一次关照，胜过漫长却分心的消耗。放下数字对比，感受此刻呼吸的平稳吧。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "浅层扫描",
                "{nick}表层晶矿回收完毕（{elapsed}）。",
                "本次作业节奏偏敏捷，能量消耗低、情绪回升快。系统已记录坐标，{group}参考仅作趣味对照。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "快镐寻春",
                "{nick}三两下拂开浮土，便见温玉微光。",
                "不恋深洞幽暗，得其清爽便抽身而出。这份果决通透，很合寻脉门人的洒脱风范。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "敏捷冲线",
                "{nick}轻盈短程作业稳健落袋！",
                "节拍明快、毫无拖沓，选手状态相当在线！记住，开心与松弛永远比秒表上的数字更重要。"
            )
        ),

        DebriefBucket.MEDIAN to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "黄金矿层",
                "{nick}{elapsed}稳稳命中{group}核心中位带！",
                "作业节奏恰好落在 {median} 黄金区间，铲臂舒展、起落有序。调度室全灯转绿，为你点赞！"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "舒适同频",
                "{nick}刚刚好，像被温热毛巾轻轻包裹的{elapsed}。",
                "不赶时间也不勉强自己，你的节奏与{group}多数女性的自然节律格外合拍。好好享受这份踏实与松弛吧。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "五星矿工",
                "{nick}这挖掘手感，连地鼠都要鼓掌！",
                "精准停在 {median} 教科书矿层，多一分怕累、少一分可惜。调度室宣布授予你今日“黄金小铲子”称号！"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "星泉恰满",
                "{nick}清泉不多不少，正好漫过月光石。",
                "{elapsed}的酝酿与绽放如同潮汐自有章法。岩缝里的星星也跟着闪烁了一下，记下这份刚刚好的宁静。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "中道掘进",
                "{nick}不疾不徐，恰好遇见最好的节奏。",
                "世间最舒服的事往往不在极端，而在刚刚好。{elapsed}与心意相合，便是极佳的自我滋养。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "最佳共振",
                "{nick}主矿道谐振频率锁定：{elapsed}。",
                "信号稳定度 100%，恰好命中{group}参考 {median} 核心带宽。矿机已进入低噪温润保养模式。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "火候恰好",
                "{nick}七分力道三分意，正中龙脉中枢！",
                "不急躁、不贪多，恰于水到渠成处绽出清泉。如此从容火候，寻脉界当数一等一的好手。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "精准压线",
                "{nick}完美卡位{group}黄金中位区！",
                "配速极其匀称，既没有抢跑也没有掉队，全场解说齐声赞叹：这是一场教科书级别的优雅挖掘！"
            )
        ),

        DebriefBucket.RELAXED to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "从容深掘",
                "{nick}{elapsed}稳稳走完舒展矿段！",
                "略长于{group}中位上限，仍稳居常见 {typical} 区间内。懂得留时间慢慢预热与感受，是高级矿工的修养。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "温柔慢享",
                "{nick}不催促自己的{elapsed}，真的很治愈。",
                "慢慢来才有余韵。给足身心苏醒与回应的耐心，像等待春泉一滴滴汇满石潭，这份温柔完全属于你。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "精雕细琢",
                "{nick}别人在挖土，你这是在雕刻宝石吧！",
                "挖掘机开启了“慢工出细活”大师模式，全程不紧不慢把享受拉满。调度室温馨提示：记得顺手补两口温水哦。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "幽谷长风",
                "{nick}把时间拉成一条缓缓流淌的暗河。",
                "{elapsed}里，岩壁上的矿灯一点点暖起来。不急于奔向终点的人，往往能听见水脉最动人的回响。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "缓步寻幽",
                "{nick}慢下来，才能看清石头里的光。",
                "每一段{elapsed}的耐心，都是对当下的珍重。不与他人比快慢，只与自己的呼吸慢慢同行。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "舒展巡检",
                "{nick}深层矿道稳态采掘：{elapsed}。",
                "数据落在{group}参考 {typical} 舒适带后段，曲线柔和饱满。系统建议收工后开启轻度拉伸程序。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "细水长流",
                "{nick}徐徐拨开青苔，清泉自石心溢出。",
                "凡上乘玉脉皆需细心呵护，不可莽撞。此番{elapsed}从容收功，温润通透，大有大家风范。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "优雅长镜",
                "{nick}后半程发力从容，姿态极具观赏性！",
                "在常见区间 {typical} 里划出一道悠长漂亮的弧线，既稳健又有仪式感，掌声送给懂得宠爱自己的选手！"
            )
        ),

        DebriefBucket.LONG to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "富矿深掘",
                "{nick}{elapsed}完成一次深层丰收作业！",
                "作业时长超出{group}常见 {typical}，属于耐心十足的深度勘探。收工后别忘了补水、放松肩颈与腰背。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "漫长宠爱",
                "{nick}认真陪伴自己的{elapsed}，辛苦啦。",
                "有时身体需要更多时间慢慢展开，这完全自然。现在可以把手机放一边，盖好小毯子，安心喘口气。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "王牌掘进机",
                "{nick}这续航，怕不是给挖掘机装了核电池！",
                "从浅层一路挖进地下水晶宫，连调度员都看呆了。温馨提醒：丰收固然开心，也别忘了爱护腰和手腕呀。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "月落泉涌",
                "{nick}静待了很久，终于听见星泉在深处歌唱。",
                "{elapsed}如同一首慢板夜曲，越到深处越见清辉。此刻万籁俱寂，只剩轻松与暖意陪在你身旁。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "久掘自明",
                "{nick}不慌不忙，终遇属于自己的清凉地脉。",
                "慢一点从不是缺点，能安住于{elapsed}的专注，本身就是难得的定力。收工后且静坐片刻，感受余温。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "深层钻探",
                "{nick}突破{group}常规矿层，深入 {elapsed}。",
                "已抵达高浓度星光含水层！主控台自动弹出保养提示：补充温水、清洁工具、注意保暖休息。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "力透岩心",
                "{nick}久探不倦，终得地底琼浆！",
                "寻脉之途最忌浮躁，你以{elapsed}静气沉心，方获如此清润回报。收镐后宜早歇，勿令元气过劳。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "耐力佳作",
                "{nick}超越常规线，上演稳健耐力秀！",
                "长达{elapsed}的沉浸作业一气呵成，节奏丝毫不乱。赛后请一定做好拉伸与水分补给哦！"
            )
        ),

        DebriefBucket.MARATHON to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "地心远征",
                "{nick}完成{elapsed}超长深井作业！",
                "远超{group}常规 {typical}，挖掘机已顺利返回地表。务必及时饮水、注意清洁与放松，别让身体累着。"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "好好歇歇",
                "{nick}经历了{elapsed}的漫长旅程，先给自己倒杯温水。",
                "长时间保持专注其实很消耗体力。如果只是偶尔沉浸其中也没关系，若经常感到难受或疲惫，可以放慢脚步或休息一下。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "地心VIP",
                "{nick}快挖到地球另一边去喝下午茶了吧！",
                "调度室都准备给你颁“年度铁铲耐力奖”了！快把挖掘机停进车库，揉揉手腕、伸个大懒腰再刷手机。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "长夜寻泉",
                "{nick}穿过层层星岩，终于捧起整片银河水光。",
                "{elapsed}的漫长回旋里，所有情绪都慢慢沉底。现在只需卸下矿灯，安心跌进柔软的枕头与好梦里。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "功成身退",
                "{nick}久行必有歇，万籁终归宁。",
                "{elapsed}已然圆满，别再留恋深洞里的回音。洗把温水脸，让紧绷的肌理舒展，今夜宜温柔入眠。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "超距采掘",
                "{nick}完成{elapsed}地幔级勘探任务！",
                "机体热量提示升高，请立即切换至补水与静养模式。{corridor}为你点亮全线返航柔光。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "百转寻源",
                "{nick}历{elapsed}辗转深谷，终见暗河奔涌！",
                "如此定力与耐性着实惊人。只是过犹不及，寻得清泉后且早早归山歇息，以养精神。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "半马纪录",
                "{nick}刷新超长作业耐力值：{elapsed}！",
                "解说员已经准备好了温水和毛巾！拼搏精神可嘉，现在最需要的是科学休息与身体修复。"
            )
        ),

        DebriefBucket.ULTRA to listOf(
            DebriefTemplate(
                DebriefStyle.TOWER,
                "传奇脉藏",
                "{nick}{elapsed}，是不是忘记关矿井秒表了？",
                "单次记录突破一小时，调度室特意提醒：如果是误触忘记停止，记得点进编辑修正时长；若是真实作业，请优先休息补水。"
            ),
            DebriefTemplate(
                DebriefStyle.WITTY,
                "时空隧道",
                "{nick}挖掘机在地下挖出一条时间虫洞了吗！",
                "超过一小时的大工程连基建狂魔都佩服！先检查一下是不是秒表睡着了，如果是真的，现在立刻马上去喝水歇着！"
            ),
            DebriefTemplate(
                DebriefStyle.WARM,
                "温柔关照",
                "{nick}这班{elapsed}作业真的辛苦了，照顾好自己最重要。",
                "若只是计时器忘了停，轻松改回实际时长就好；若确实耗时较久，请留意身体是否酸痛或疲惫，随时停下来歇息才是对自己最好。"
            ),
            DebriefTemplate(
                DebriefStyle.POETIC,
                "深海星穹",
                "{nick}你在岩心最深处，度过了一段仿佛静止的时光。",
                "时间有时会被温柔拉长，{elapsed}像漫过整片夜空的雾霭。记得回到温暖的现实里，泡杯热饮，轻抚此刻的安宁。"
            ),
            DebriefTemplate(
                DebriefStyle.ZEN,
                "知止不殆",
                "{nick}山高水长，也当懂得适时收镐。",
                "若为误记，轻轻修正即可；若真倾注{elapsed}，便请彻底放下，安享静谧。爱惜精力，方能长久自在。"
            ),
            DebriefTemplate(
                DebriefStyle.CYBER,
                "超长脉冲",
                "{nick}检测到异常超长作业窗口：{elapsed}。",
                "主控台提示：请确认计时器状态是否需要校时。若无误，请强制进入补水、舒缓与睡眠维护序列。"
            ),
            DebriefTemplate(
                DebriefStyle.WUXIA,
                "闭关探泉",
                "{nick}此番一去{elapsed}，险些惊动护山灵龟！",
                "若系漏刻忘了停拨，随手改之无妨；若果真苦寻良久，快快收功歇息，莫让玉体受累。"
            ),
            DebriefTemplate(
                DebriefStyle.SPORTS,
                "超马预警",
                "{nick}计时牌突破一小时大关！快请队医递水！",
                "先确认是不是场边计时器忘记暂停啦！无论如何，身体健康与舒适体验永远排在一切数字之前。"
            )
        )
    )

    val unsetHealthTips: List<String> = listOf(
        "矿井小贴士：记录不必追求每次精确到秒，诚实留意当下的情绪与身体感受就足够。",
        "矿井小贴士：作业前后保持双手与用品清洁，温柔照顾自己永远是第一位。",
        "矿井小贴士：如果最近工作或学习压力大，规律作息与轻柔拉伸能帮身体更快恢复。",
        "矿井小贴士：这里的参考曲线只是趣味工具，你的舒适体验比任何统计区间都重要。"
    )

    val quickHealthTips: List<String> = listOf(
        "矿井小贴士：速度受疲惫、经期状态、心情和环境影响很大，偶尔快速结束再正常不过。",
        "矿井小贴士：放松肩颈、下巴和骨盆周围，慢呼吸 4 秒吸气、6 秒呼气，会更轻松愉悦。",
        "矿井小贴士：结束后喝两口温水、稍作歇息，让身体平缓回到日常节奏。",
        "矿井小贴士：不必拿自己和任何数字比较，只要当下舒服自在，就是很棒的一次自我关照。"
    )

    val balancedHealthTips: List<String> = listOf(
        "矿井小贴士：舒服的节奏值得珍惜，收工后记得补水并保持私处清爽干燥。",
        "矿井小贴士：经期前后或情绪波动时，感受和所需时间会自然变化，多给自己一点耐心。",
        "矿井小贴士：结束后轻轻转动手腕与腰背，再盖好小毯子，放松效果会翻倍。",
        "矿井小贴士：适度润滑与温柔力度能更好保护黏膜，让每次探索都安心又轻盈。"
    )

    val extendedHealthTips: List<String> = listOf(
        "矿井小贴士：较长时间作业后请及时补充温水，避免过度摩擦带来干涩或酸痛。",
        "矿井小贴士：如果觉得手腕发酸或肩颈紧绷，不妨马上休息一下，舒服比“完成”更重要。",
        "矿井小贴士：若最近频繁需要很长时间才放松下来，留意是否太累、缺觉或压力过大，给自己多点休息。",
        "矿井小贴士：事后建议用温水轻柔清洁并注意保暖，换上透气舒适的衣物会更安心。"
    )
}
