package com.widgetbox.app.poem

/**
 * 诗词功能页维护的专属背景样式（与首页公共背景的 WidgetStyle 相互独立）。
 * 半透明 / 无色都跟随壁纸明暗取色，见 PoemPalette。
 */
enum class PoemStyle(val key: String, val label: String, val hint: String) {
    BLACK("black", "黑色", "深色卡片，白字"),
    WHITE("white", "白色", "浅色卡片，深字"),
    AUTO("auto", "跟随系统", "系统深色用黑、浅色用白"),
    SEMI("semi", "半透明", "按壁纸明暗取黑/白半透明卡片"),
    NONE("none", "无色", "无底色，文字随壁纸明暗取色"),
    ;

    /** 把「跟随系统」解析成具体黑/白，其余样式原样返回（与 WidgetStyle.resolve 同语义）。 */
    fun resolve(systemNight: Boolean): PoemStyle = when (this) {
        AUTO -> if (systemNight) BLACK else WHITE
        else -> this
    }

    companion object {
        fun fromKey(key: String?): PoemStyle = entries.firstOrNull { it.key == key } ?: BLACK
    }
}

/**
 * 部件文字颜色。AUTO 沿用按背景/壁纸自适应的默认配色；CUSTOM 用色盘自选色；
 * 其余为固定色。固定色下主文字用原色、次要文字与图标用同色降透明度（见 PoemPalette）。
 */
enum class PoemTextColor(val key: String, val label: String, val argb: Long?) {
    AUTO("auto", "跟随背景", null),
    WHITE("white", "纯白", 0xFFFFFFFF),
    INK("ink", "墨黑", 0xFF1F1F1F),
    IVORY("ivory", "米白", 0xFFF3EEE2),
    GOLD("gold", "鎏金", 0xFFD9B96C),
    CELADON("celadon", "竹青", 0xFF7FA98E),
    VERMILION("vermilion", "绛红", 0xFFB5533C),
    CUSTOM("custom", "自定义", null),
    ;

    companion object {
        fun fromKey(key: String?): PoemTextColor = entries.firstOrNull { it.key == key } ?: AUTO
    }
}
