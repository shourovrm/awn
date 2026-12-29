package app.awn.quran.index

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import app.awn.quran.feature.duas.DuasDependencies
import app.awn.quran.feature.duas.content.TopicCatalogue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the Topics tab lists: the size of the Duas collection and every topic. */
class HomeTopics(val duaCount: Int, val duaGroupCount: Int, val topics: TopicCatalogue)

/** The bundled collections, or null until they have been read. */
@Composable
internal fun rememberHomeTopics(dependencies: DuasDependencies): HomeTopics? {
    val topics by
        produceState<HomeTopics?>(initialValue = null, dependencies) {
            value =
                withContext(Dispatchers.Default) {
                    val duas = dependencies.loadCatalogue()
                    HomeTopics(duas.duas.size, duas.groups.size, dependencies.loadTopics())
                }
        }
    return topics
}
