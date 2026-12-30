package app.awn.quran.feature.learn.ui

import app.awn.quran.feature.learn.course.TrackUnit

/** A rule of the list; [afterSet] is the number of word sets met before it comes. */
internal data class GrammarRuleEntry(val unit: TrackUnit, val afterSet: Int?)
