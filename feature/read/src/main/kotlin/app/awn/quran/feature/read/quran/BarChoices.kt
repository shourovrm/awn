package app.awn.quran.feature.read.quran

import app.awn.quran.core.data.TranslationInfo

/**
 * The installed packs the More sheet lists as translations, ordered by language and then name. The
 * transliteration pack is left out: it has its own layer, and listing it twice made it look like
 * two choices. The pack is recognised by its id, as the catalogue does.
 */
internal fun layerTranslations(installed: List<TranslationInfo>): List<TranslationInfo> =
    installed
        .filterNot { info -> info.id.id.contains(TRANSLITERATION_ID_PART, ignoreCase = true) }
        .sortedWith(compareBy<TranslationInfo> { it.language }.thenBy { it.name })

private const val TRANSLITERATION_ID_PART = "transliteration"
