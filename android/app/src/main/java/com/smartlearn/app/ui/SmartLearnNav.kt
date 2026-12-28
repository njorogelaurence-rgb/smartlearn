package com.smartlearn.app.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.smartlearn.app.*
import kotlinx.coroutines.delay

@Composable
fun SmartLearnNav() {
    val context = LocalContext.current.applicationContext
    val start = viewModel { StartViewModel(DataStoreOnboarding(context)) }
    val auth = viewModel { AuthViewModel(TokenStore(context)) }
    val next by start.nextRoute.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    fun reset(to: String) = nav.navigate(to) { popUpTo(nav.graph.id) { inclusive = true } }

    LaunchedEffect(auth.signedIn, route) {
        if (auth.signedIn && (route == "login" || route == "register")) reset("home")
        if (!auth.signedIn && route == "home") reset("login")
    }
    Surface {
        NavHost(nav, startDestination = "splash") {
            composable("splash") {
                SplashScreen()
                LaunchedEffect(next) { next?.let { delay(1500); reset(it) } }
            }
            composable("onboarding") {
                OnboardingScreen { start.finishOnboarding(); reset("login") }
            }
            composable("login") { LoginScreen(auth) { auth.error = null; nav.navigate("register") } }
            composable("register") { RegisterScreen(auth) { auth.error = null; nav.popBackStack() } }
            composable("home") { HomeScreen(auth) }
        }
    }
}
