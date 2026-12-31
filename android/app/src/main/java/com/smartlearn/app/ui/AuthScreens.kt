package com.smartlearn.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.smartlearn.app.AuthViewModel
import com.smartlearn.app.RegisterBody

@Composable
private fun Page(title: String, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
    Arrangement.spacedBy(12.dp)
) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(com.smartlearn.app.R.drawable.ic_logo), "SmartLearn logo",
        Modifier.size(96.dp).align(Alignment.CenterHorizontally)
    )
    Text(title, style = MaterialTheme.typography.headlineMedium)
    content()
}

@Composable
private fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret && !show) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (secret) ({ TextButton({ show = !show }) { Text(if (show) "Hide" else "Show") } }) else null
    )
}

@Composable
private fun Submit(label: String, vm: AuthViewModel, onClick: () -> Unit) {
    vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(onClick, Modifier.fillMaxWidth().height(52.dp), enabled = !vm.busy) {
        Text(if (vm.busy) "Please wait..." else label)
    }
}

@Composable
fun LoginScreen(vm: AuthViewModel, onCreate: () -> Unit) = Page("Sign in to SmartLearn") {
    var id by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var remember by rememberSaveable { mutableStateOf(true) }
    var forgot by remember { mutableStateOf(false) }
    Text("I am signing in as")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("student" to "🎓 Student", "trainer" to "👨‍🏫 Trainer", "admin" to "🛡️ Admin").forEach { (key, label) ->
            FilterChip(vm.role == key, { vm.role = key }, { Text(label) })
        }
    }
    Field("Email or admission number", id) { id = it }
    Field("Password", password, true) { password = it }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(remember, { remember = it })
        Text("Remember me")
    }
    Submit("Login", vm) { vm.login(id, password, remember) }
    TextButton({ forgot = true }) { Text("Forgot password?") }
    if (forgot) Text("Ask your college administrator to reset your password.")
    TextButton(onCreate) { Text("Create account") }
}

@Composable
fun RegisterScreen(vm: AuthViewModel, onBack: () -> Unit) = Page("Create your account") {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var reg by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Field("Full name", name) { name = it }
    Field("Email address", email) { email = it }
    Field("Phone number", phone) { phone = it }
    Field("Registration number (optional)", reg) { reg = it }
    Field("Password", password, true) { password = it }
    Field("Confirm password", confirm, true) { confirm = it }
    Submit("Register", vm) { vm.register(RegisterBody(name, email, phone, reg, password), confirm) }
    TextButton(onBack) { Text("I already have an account") }
}

@Composable
fun HomeScreen(vm: AuthViewModel) = Page("Welcome") {
    LaunchedEffect(Unit) { if (vm.name.isEmpty()) vm.loadProfile() }
    Text(vm.name)
    vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    OutlinedButton({ vm.logout() }) { Text("Logout") }
}
