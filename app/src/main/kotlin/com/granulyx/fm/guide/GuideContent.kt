package com.granulyx.fm.guide

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import com.granulyx.fm.R

data class HelpTopic(@StringRes val title: Int, @ArrayRes val bullets: Int)
val helpTopics = listOf(
    HelpTopic(R.string.help_quick, R.array.help_quick_bullets),
    HelpTopic(R.string.help_capture, R.array.help_capture_bullets),
    HelpTopic(R.string.help_better, R.array.help_better_bullets),
    HelpTopic(R.string.help_avoid, R.array.help_avoid_bullets),
    HelpTopic(R.string.help_result, R.array.help_result_bullets),
    HelpTopic(R.string.help_save, R.array.help_save_bullets),
    HelpTopic(R.string.help_features, R.array.help_features_bullets),
    HelpTopic(R.string.help_limits, R.array.help_limits_bullets),
    HelpTopic(R.string.help_words, R.array.help_words_bullets)
)
data class TourStep(@StringRes val title: Int, @ArrayRes val bullets: Int)
val tourSteps = listOf(
    TourStep(R.string.tour_tray, R.array.tour_tray_bullets),
    TourStep(R.string.tour_stones, R.array.tour_stones_bullets),
    TourStep(R.string.tour_photo, R.array.tour_photo_bullets),
    TourStep(R.string.tour_result, R.array.tour_result_bullets),
    TourStep(R.string.tour_save, R.array.tour_save_bullets),
    TourStep(R.string.tour_compare, R.array.tour_compare_bullets),
    TourStep(R.string.tour_export, R.array.tour_export_bullets)
)

/** Illustrative coarse percentages only. These types cannot be saved as AnalysisResult. */
data class DemoSieveRow(val aperture: String, val retained: Int, val cumulative: Int, val passing: Int)
object DemoReports {
    val a = listOf(DemoSieveRow("19",20,20,80), DemoSieveRow("12.5",35,55,45), DemoSieveRow("9.5",25,80,20), DemoSieveRow("4.75",20,100,0))
    val b = listOf(DemoSieveRow("19",10,10,90), DemoSieveRow("12.5",25,35,65), DemoSieveRow("9.5",35,70,30), DemoSieveRow("4.75",30,100,0))
}
