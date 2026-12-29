package com.granulyx.fm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import com.granulyx.fm.guide.GuideViewModel
import com.granulyx.fm.guide.ScreenTourViewModel
import com.granulyx.fm.ui.PremiumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { GranulyxApp() }
    }
}
@Composable fun GranulyxTheme(content: @Composable () -> Unit) = PremiumTheme(isSystemInDarkTheme(), content = content)
@Composable fun GranulyxApp(vm: GranulyxViewModel = viewModel(), guide: GuideViewModel = viewModel(factory = GuideViewModel.Factory), screenTour: ScreenTourViewModel = viewModel(factory = ScreenTourViewModel.Factory)) = AppNavigation(vm, guide, screenTour)
