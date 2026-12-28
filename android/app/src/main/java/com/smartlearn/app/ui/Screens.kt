package com.smartlearn.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smartlearn.app.R
import com.smartlearn.app.ui.theme.Accent
import com.smartlearn.app.ui.theme.Navy
import kotlinx.coroutines.launch

@Composable
private fun Logo(size: Int) =
    Image(painterResource(R.drawable.ic_logo), "SmartLearn logo", Modifier.size(size.dp))

@Composable
fun SplashScreen() = Column(
    Modifier.fillMaxSize().background(Navy),
    Arrangement.Center, Alignment.CenterHorizontally
) {
    Logo(132)
    Text("SmartLearn", color = Color.White, style = MaterialTheme.typography.displaySmall)
    Text("Learn Smart. Grow Further.", color = Color.White)
    Spacer(Modifier.height(32.dp))
    CircularProgressIndicator(color = Accent)
}

private val pages = listOf(
    "Learn Anywhere" to "Study on your phone, at home, on campus or on the way.",
    "Access Quality Learning Materials" to "Notes, videos and audio for your courses in one place.",
    "Test Your Knowledge" to "Take timed exams and follow your progress."
)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
        TextButton(onDone, Modifier.align(Alignment.End)) { Text("Skip") }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                Arrangement.Center
            ) {
                Logo(96)
                Spacer(Modifier.height(32.dp))
                Text(pages[i].first, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(12.dp))
                Text(pages[i].second, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Text(
            "${pager.currentPage + 1} of ${pages.size}",
            Modifier.fillMaxWidth().padding(12.dp), textAlign = TextAlign.Center
        )
        Button({
            if (last) onDone()
            else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
        }, Modifier.fillMaxWidth().height(52.dp)) { Text(if (last) "Get Started" else "Next") }
    }
}

@Composable
fun LoginPlaceholder() = Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
    Text("Sign in arrives in Phase 2.", color = MaterialTheme.colorScheme.onBackground)
}
