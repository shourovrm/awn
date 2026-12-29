package app.awn.quran

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.ScriptId
import app.awn.quran.feature.read.settings.PageView

internal object Routes {
    const val PAGE_ARGUMENT = "page"
    const val SURAH_ARGUMENT = "surah"
    const val AYAH_ARGUMENT = "ayah"
    const val SCRIPT_ARGUMENT = "script"
    const val VIEW_ARGUMENT = "view"
    const val NOT_GIVEN = -1
    /** The value of [SCRIPT_ARGUMENT] when the Quran screen opens in the saved print. */
    const val NO_SCRIPT = ""
    /** The value of [VIEW_ARGUMENT] when the Quran screen opens in the saved view. */
    const val NO_VIEW = ""

    /** The Quran screen, opened above the tabs; without a page it opens the page read last. */
    const val QURAN =
        "quran?$PAGE_ARGUMENT={$PAGE_ARGUMENT}&$SURAH_ARGUMENT={$SURAH_ARGUMENT}" +
            "&$AYAH_ARGUMENT={$AYAH_ARGUMENT}&$SCRIPT_ARGUMENT={$SCRIPT_ARGUMENT}" +
            "&$VIEW_ARGUMENT={$VIEW_ARGUMENT}"
    /** The three tabs (Quran, Learn, Hifz) over the bottom bar. The app starts here. */
    const val TABS = "tabs"
    const val SEARCH = "search"
    const val DUAS = "duas?group={group}"
    const val TOPIC_ARGUMENT = "topic"
    const val TOPIC = "topics/{$TOPIC_ARGUMENT}"
    const val DUAS_GROUP_ARGUMENT = "group"

    /** The Duas screen, opened at the cards of [group] when it is given. */
    fun duas(group: String? = null): String = if (group == null) "duas" else "duas?group=$group"

    fun topic(key: String): String = "topics/$key"

    const val SETTINGS = "settings"
    const val NOTICE = "notice"
    const val CREDITS = "credits"

    /**
     * The Quran screen at [page] or [ayah], in [script] and [view] for this visit when they are
     * given.
     */
    fun quran(
        page: Int? = null,
        ayah: AyahRef? = null,
        script: ScriptId? = null,
        view: PageView? = null,
    ): String =
        "quran?$PAGE_ARGUMENT=${page ?: NOT_GIVEN}" +
            "&$SURAH_ARGUMENT=${ayah?.surah ?: NOT_GIVEN}&$AYAH_ARGUMENT=${ayah?.ayah ?: NOT_GIVEN}" +
            "&$SCRIPT_ARGUMENT=${script?.name ?: NO_SCRIPT}" +
            "&$VIEW_ARGUMENT=${view?.name ?: NO_VIEW}"
}
