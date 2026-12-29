package com.granulyx.fm.guide

import androidx.annotation.StringRes
import com.granulyx.fm.R

enum class ScreenTourTarget {
    THEME, ACCESSIBILITY, TRAY_BACKGROUND, SAVE_SETTINGS, EXPORT_TRAY, PRINT_VERIFICATION,
    DENSITY, THICKNESS, DEBUG_MASK, SAMPLE_ID, TRAY_STATUS, PLACEMENT, CONTINUE_CAMERA,
    CAMERA_ACCESS, CAMERA_PREVIEW, LIVE_GUIDANCE, CAPTURE_BUTTON
}
data class ScreenTourStep(val id: String, val target: ScreenTourTarget, @StringRes val title: Int, @StringRes val body: Int)
val screenTourSteps = mapOf(
    ScreenTourPhase.SETTINGS to listOf(
        ScreenTourStep("theme", ScreenTourTarget.THEME, R.string.st_theme_title, R.string.st_theme_body),
        ScreenTourStep("accessibility", ScreenTourTarget.ACCESSIBILITY, R.string.st_accessibility_title, R.string.st_accessibility_body),
        ScreenTourStep("tray_background", ScreenTourTarget.TRAY_BACKGROUND, R.string.st_background_title, R.string.st_background_body),
        ScreenTourStep("save_tray", ScreenTourTarget.SAVE_SETTINGS, R.string.st_save_tray_title, R.string.st_save_tray_body),
        ScreenTourStep("export_tray", ScreenTourTarget.EXPORT_TRAY, R.string.st_export_title, R.string.st_export_body),
        ScreenTourStep("verify_print", ScreenTourTarget.PRINT_VERIFICATION, R.string.st_print_title, R.string.st_print_body),
        ScreenTourStep("density", ScreenTourTarget.DENSITY, R.string.st_density_title, R.string.st_density_body),
        ScreenTourStep("thickness", ScreenTourTarget.THICKNESS, R.string.st_thickness_title, R.string.st_thickness_body),
        ScreenTourStep("debug", ScreenTourTarget.DEBUG_MASK, R.string.st_debug_title, R.string.st_debug_body),
        ScreenTourStep("save_final", ScreenTourTarget.SAVE_SETTINGS, R.string.st_save_final_title, R.string.st_save_final_body)
    ),
    ScreenTourPhase.SETUP to listOf(
        ScreenTourStep("sample_id", ScreenTourTarget.SAMPLE_ID, R.string.st_sample_title, R.string.st_sample_body),
        ScreenTourStep("tray_status", ScreenTourTarget.TRAY_STATUS, R.string.st_status_title, R.string.st_status_body),
        ScreenTourStep("placement", ScreenTourTarget.PLACEMENT, R.string.st_placement_title, R.string.st_placement_body),
        ScreenTourStep("continue", ScreenTourTarget.CONTINUE_CAMERA, R.string.st_continue_title, R.string.st_continue_body)
    ),
    ScreenTourPhase.CAMERA to listOf(
        ScreenTourStep("access", ScreenTourTarget.CAMERA_ACCESS, R.string.st_camera_access_title, R.string.st_camera_access_body),
        ScreenTourStep("frame", ScreenTourTarget.CAMERA_PREVIEW, R.string.st_frame_title, R.string.st_frame_body),
        ScreenTourStep("focus", ScreenTourTarget.CAMERA_PREVIEW, R.string.st_focus_title, R.string.st_focus_body),
        ScreenTourStep("guidance", ScreenTourTarget.LIVE_GUIDANCE, R.string.st_guidance_title, R.string.st_guidance_body),
        ScreenTourStep("capture", ScreenTourTarget.CAPTURE_BUTTON, R.string.st_capture_title, R.string.st_capture_body)
    )
)
