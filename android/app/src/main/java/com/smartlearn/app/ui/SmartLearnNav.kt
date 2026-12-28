package com.smartlearn.app.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.smartlearn.app.DataStoreOnboarding
import com.smartlearn.app.StartViewModel
import kotlinx.coroutines.delay

@Composable
fun SmartLearnNav() {
    val context = LocalContext.current.applicationContext
    val vm = viewModel { StartViewModel(DataStoreOnboarding(context)) }
    val next by vm.nextRoute.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    fun replace(from: String, to: String) =
        nav.navigate(to) { popUpTo(from) { inclusive = true } }

    Surface {
        NavHost(nav, startDestination = "splash") {
            composable("splash") {
                SplashScreen()
                LaunchedEffect(next) {
                    next?.let { delay(1500); replace("splash", it) }
                }
            }
            composable("onboarding") {
                OnboardingScreen {
                    vm.finishOnboarding()
                    replace("onboarding", "login")
                }
            }
            composable("login") { LoginPlaceholder() }
        }
    }
}
