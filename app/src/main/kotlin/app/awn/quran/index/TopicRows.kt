package app.awn.quran.index

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.awn.quran.R
import app.awn.quran.core.ui.components.AwnListBand
import app.awn.quran.core.ui.components.AwnListRow
import app.awn.quran.feature.duas.R as DuasR
import app.awn.quran.feature.duas.content.LocalName
import app.awn.quran.feature.duas.state.inLanguage

/** Duas from the Quran first, then the topics under their categories. */
internal fun LazyListScope.topicRows(
    home: HomeTopics,
    onOpenDuas: () -> Unit,
    onOpenTopic: (topicKey: String) -> Unit,
) {
    item(key = "duas") {
        AwnListRow(
            title = stringResource(DuasR.string.duas_title),
            detail =
                pluralStringResource(
                    R.plurals.index_duas_detail,
                    home.duaCount,
                    home.duaCount,
                    home.duaGroupCount,
                ),
            onClick = onOpenDuas,
        )
    }
    home.topics.categories.forEach { category ->
        item(key = "category-${category.key}") { AwnListBand(localName(category.name)) }
        items(
            home.topics.topics.filter { it.categoryKey == category.key },
            key = { "topic-${it.key}" },
        ) { topic ->
            AwnListRow(
                title = localName(topic.name),
                end =
                    pluralStringResource(
                        DuasR.plurals.topics_ayah_count,
                        topic.ayahCount,
                        topic.ayahCount,
                    ),
                onClick = { onOpenTopic(topic.key) },
            )
        }
    }
}

@Composable
private fun localName(name: LocalName): String =
    name.inLanguage(LocalConfiguration.current.locales[0].language)
