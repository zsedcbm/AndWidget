package com.widgetbox.app.poem

/**
 * 内置筛选名单（站点标签 ID 均来自 gushici.net 的「诗词大全」页，2026-12 抓取核对）。
 *
 * 作者只内置 /shici/ 列表出现的热门诗人（筛选页秒开、零网络）；
 * 朝代 12 个全集；类型取自站点类型区，按主题/节日/学段/选集分组展示。
 */
object PoemCatalog {

    val AUTHORS: List<AuthorTag> = listOf(
        AuthorTag(86, "李白"), AuthorTag(87, "杜甫"), AuthorTag(88, "齐己"), AuthorTag(89, "苏轼"),
        AuthorTag(90, "贾岛"), AuthorTag(91, "罗隐"), AuthorTag(92, "王维"), AuthorTag(93, "柳永"),
        AuthorTag(94, "贯休"), AuthorTag(95, "杜牧"), AuthorTag(96, "曹操"), AuthorTag(97, "韦庄"),
        AuthorTag(98, "陆游"), AuthorTag(99, "李贺"), AuthorTag(100, "屈原"), AuthorTag(101, "李煜"),
        AuthorTag(102, "曹植"), AuthorTag(103, "王勃"), AuthorTag(104, "元稹"), AuthorTag(105, "张籍"),
        AuthorTag(106, "张祜"), AuthorTag(107, "孟郊"), AuthorTag(108, "韩愈"), AuthorTag(109, "王建"),
        AuthorTag(110, "晏殊"), AuthorTag(111, "岑参"), AuthorTag(112, "皎然"), AuthorTag(113, "岳飞"),
        AuthorTag(114, "许浑"), AuthorTag(115, "卢纶"), AuthorTag(116, "姚合"), AuthorTag(117, "秦观"),
        AuthorTag(118, "郑谷"), AuthorTag(119, "钱起"), AuthorTag(120, "郑燮"), AuthorTag(121, "张说"),
        AuthorTag(122, "朱熹"), AuthorTag(123, "张炎"), AuthorTag(124, "韩偓"), AuthorTag(125, "白居易"),
        AuthorTag(126, "高适"), AuthorTag(127, "辛弃疾"), AuthorTag(128, "方干"), AuthorTag(129, "李清照"),
        AuthorTag(130, "李峤"), AuthorTag(131, "刘禹锡"), AuthorTag(132, "赵嘏"), AuthorTag(133, "贺铸"),
        AuthorTag(134, "李商隐"), AuthorTag(135, "陶渊明"), AuthorTag(136, "孟浩然"), AuthorTag(137, "柳宗元"),
        AuthorTag(138, "范仲淹"), AuthorTag(139, "王安石"), AuthorTag(140, "陆龟蒙"), AuthorTag(141, "权德舆"),
        AuthorTag(142, "晏几道"), AuthorTag(143, "欧阳修"), AuthorTag(144, "黄庭坚"), AuthorTag(145, "周邦彦"),
        AuthorTag(146, "韦应物"), AuthorTag(147, "司马迁"), AuthorTag(148, "杜荀鹤"), AuthorTag(149, "皇甫冉"),
        AuthorTag(150, "温庭筠"), AuthorTag(151, "刘长卿"), AuthorTag(152, "卓文君"), AuthorTag(153, "吴文英"),
        AuthorTag(154, "文天祥"), AuthorTag(155, "王昌龄"), AuthorTag(156, "马致远"), AuthorTag(157, "刘辰翁"),
        AuthorTag(158, "杨万里"), AuthorTag(159, "皮日休"), AuthorTag(160, "左丘明"), AuthorTag(161, "诸葛亮"),
        AuthorTag(167, "周敦颐"), AuthorTag(168, "程垓"), AuthorTag(7633, "曹雪芹"), AuthorTag(7636, "唐寅"),
        AuthorTag(7637, "姜夔"),
    )

    /** 朝代名必须与站点 .source 里的文字完全一致（筛选按名字匹配）。 */
    val DYNASTIES: List<String> = listOf(
        "先秦", "两汉", "魏晋", "南北朝", "隋代", "唐代", "五代", "宋代", "金朝", "元代", "明代", "清代",
    )

    val TYPES: List<TypeTag> = listOf(
        // 题材
        TypeTag(1, "写景", "题材"), TypeTag(2, "咏物", "题材"), TypeTag(3, "春天", "题材"),
        TypeTag(4, "菊花", "题材"), TypeTag(5, "夏天", "题材"), TypeTag(6, "柳树", "题材"),
        TypeTag(7, "写马", "题材"), TypeTag(8, "秋天", "题材"), TypeTag(9, "月亮", "题材"),
        TypeTag(10, "田园", "题材"), TypeTag(11, "冬天", "题材"), TypeTag(12, "山水", "题材"),
        TypeTag(13, "边塞", "题材"), TypeTag(14, "写雨", "题材"), TypeTag(15, "写山", "题材"),
        TypeTag(16, "地名", "题材"), TypeTag(17, "写雪", "题材"), TypeTag(18, "写水", "题材"),
        TypeTag(19, "抒情", "题材"), TypeTag(20, "写风", "题材"), TypeTag(21, "长江", "题材"),
        TypeTag(22, "爱国", "题材"), TypeTag(23, "写花", "题材"), TypeTag(24, "黄河", "题材"),
        TypeTag(25, "离别", "题材"), TypeTag(26, "梅花", "题材"), TypeTag(27, "儿童", "题材"),
        TypeTag(28, "送别", "题材"), TypeTag(29, "荷花", "题材"), TypeTag(30, "写鸟", "题材"),
        TypeTag(31, "思乡", "题材"), TypeTag(32, "读书", "题材"), TypeTag(33, "爱情", "题材"),
        TypeTag(34, "思念", "题材"), TypeTag(35, "励志", "题材"), TypeTag(36, "惜时", "题材"),
        TypeTag(37, "哲理", "题材"), TypeTag(38, "婉约", "题材"), TypeTag(39, "豪放", "题材"),
        TypeTag(40, "闺怨", "题材"), TypeTag(41, "悼亡", "题材"), TypeTag(44, "写人", "题材"),
        TypeTag(51, "战争", "题材"), TypeTag(50, "友情", "题材"), TypeTag(48, "母亲", "题材"),
        TypeTag(46, "老师", "题材"), TypeTag(66, "忧国忧民", "题材"), TypeTag(69, "咏史怀古", "题材"),
        TypeTag(82, "怀古", "题材"), TypeTag(84, "忧民", "题材"),
        // 节日
        TypeTag(45, "节日", "节日"), TypeTag(47, "春节", "节日"), TypeTag(49, "元宵节", "节日"),
        TypeTag(52, "寒食节", "节日"), TypeTag(53, "清明节", "节日"), TypeTag(54, "端午节", "节日"),
        TypeTag(56, "七夕节", "节日"), TypeTag(59, "中秋节", "节日"), TypeTag(62, "重阳节", "节日"),
        // 学段
        TypeTag(75, "小学古诗", "学段"), TypeTag(55, "高中古诗", "学段"), TypeTag(78, "初中古诗", "学段"),
        TypeTag(57, "小学文言文", "学段"), TypeTag(58, "小学文言", "学段"), TypeTag(60, "初中文言文", "学段"),
        TypeTag(61, "初中文言", "学段"), TypeTag(63, "高中文言文", "学段"), TypeTag(64, "高中文言", "学段"),
        // 选集
        TypeTag(68, "唐诗三百首", "选集"), TypeTag(76, "宋词三百首", "选集"), TypeTag(72, "古诗三百首", "选集"),
        TypeTag(73, "宋词精选", "选集"), TypeTag(42, "诗经", "选集"), TypeTag(43, "民谣", "选集"),
        TypeTag(65, "古诗十九首", "选集"), TypeTag(77, "楚辞", "选集"), TypeTag(80, "乐府", "选集"),
        TypeTag(85, "古文观止", "选集"),
    )

    private val authorById: Map<Int, AuthorTag> = AUTHORS.associateBy { it.id }
    private val typeById: Map<Int, TypeTag> = TYPES.associateBy { it.id }

    fun authorName(id: Int): String? = authorById[id]?.name

    fun typeName(id: Int): String? = typeById[id]?.name

    /** 类型分组顺序固定为 题材 → 节日 → 学段 → 选集 */
    fun typesByGroup(): List<Pair<String, List<TypeTag>>> =
        TYPES.groupBy { it.group }.toList().sortedBy { (g, _) ->
            listOf("题材", "节日", "学段", "选集").indexOf(g).let { if (it < 0) 99 else it }
        }
}
