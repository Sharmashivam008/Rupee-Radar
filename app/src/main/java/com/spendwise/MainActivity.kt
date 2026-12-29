package com.spendwise

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import com.spendwise.data.AppDatabase
import com.spendwise.data.Transaction
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale

private val Ink = Color(0xFF142C45)
private val Green = Color(0xFF19B6A4)
private val GreenDark = Color(0xFF142C45)
private val Mint = Color(0xFFE2F5F2)
private val Canvas = Color(0xFFF6F8FA)
private val Muted = Color(0xFF718096)
private val OutRed = Color(0xFFB94B4B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4102)
        }
        setContent { RupeeRadarApp() }
    }
}

class SpendViewModel(private val dao: com.spendwise.data.TransactionDao) : ViewModel() {
    val transactions = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun add(t: Transaction) = viewModelScope.launch { dao.insert(t) }
    fun decide(id: Long, yes: Boolean) = viewModelScope.launch { dao.setStatus(id, if (yes) "SUCCESS" else "REJECTED") }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RupeeRadarApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("rupeeradar_ui", android.content.Context.MODE_PRIVATE) }
    val vm = remember { SpendViewModel(AppDatabase.get(context).transactionDao()) }
    val transactions by vm.transactions.collectAsState()
    var tab by remember { mutableStateOf("Combined") }
    var screen by remember { mutableStateOf("Home") }
    var showAdd by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }
    val darkMode = when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    var showAmounts by remember { mutableStateOf(prefs.getBoolean("show_amounts", true)) }
    var monthlyBudget by remember { mutableStateOf(prefs.getString("monthly_budget", "20000") ?: "20000") }
    var allowedUpiApps by remember { mutableStateOf(context.getSharedPreferences(UpiNotificationListener.PREFS, android.content.Context.MODE_PRIVATE).getStringSet(UpiNotificationListener.KEY_ALLOWED_PACKAGES, UpiNotificationListener.DEFAULT_PACKAGES)?.toSet() ?: UpiNotificationListener.DEFAULT_PACKAGES) }
    var preset by remember { mutableStateOf(prefs.getString("layout_preset", "Balanced") ?: "Balanced") }
    var accentName by remember { mutableStateOf(prefs.getString("accent_name", "Teal") ?: "Teal") }
    var cardScale by remember { mutableFloatStateOf(prefs.getFloat("card_scale", 1f)) }
    val accentColor = when (accentName) {
        "Blue" -> Color(0xFF3978C5)
        "Violet" -> Color(0xFF8064C8)
        else -> Green
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val scheme = if (darkMode) darkColorScheme(
        primary = if (accentName == "Teal") Color(0xFF43CDBA) else accentColor, onPrimary = Color(0xFF062B28), secondary = Color(0xFF8BCFC5),
        background = Color(0xFF101820), surface = Color(0xFF182431), onSurface = Color(0xFFE8F0F5),
        onSurfaceVariant = Color(0xFFB0BEC8), error = Color(0xFFFF8A80)
    ) else lightColorScheme(
        primary = accentColor, onPrimary = Color.White, secondary = Color(0xFF72A995),
        background = Canvas, surface = Color.White, onSurface = Ink,
        onSurfaceVariant = Muted, error = OutRed
    )
    val pageBackground = if (darkMode) Color(0xFF101820) else Canvas
    val titleColor = if (darkMode) Color(0xFFE8F0F5) else Ink

    MaterialTheme(colorScheme = scheme, typography = Typography()) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text("RupeeRadar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        Text("Every rupee in sight.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider()
                    NavigationDrawerItem(label = { Text("Home") }, selected = screen == "Home", icon = { Icon(Icons.Default.Home, null) }, onClick = { screen = "Home"; scope.launch { drawerState.close() } })
                    NavigationDrawerItem(label = { Text("Transactions") }, selected = screen == "Transactions", icon = { Icon(Icons.Default.ReceiptLong, null) }, onClick = { screen = "Transactions"; scope.launch { drawerState.close() } })
                    NavigationDrawerItem(label = { Text("Reports & insights") }, selected = screen == "Reports", icon = { Icon(Icons.Default.Assessment, null) }, onClick = { screen = "Reports"; scope.launch { drawerState.close() } })
                    NavigationDrawerItem(label = { Text("Budgets") }, selected = screen == "Budgets", icon = { Icon(Icons.Default.AccountBalanceWallet, null) }, onClick = { screen = "Budgets"; scope.launch { drawerState.close() } })
                    NavigationDrawerItem(label = { Text("Settings") }, selected = screen == "Settings", icon = { Icon(Icons.Default.Settings, null) }, onClick = { screen = "Settings"; scope.launch { drawerState.close() } })
                    NavigationDrawerItem(label = { Text("About RupeeRadar") }, selected = false, icon = { Icon(Icons.Default.Info, null) }, onClick = { showAbout = true; scope.launch { drawerState.close() } })
                }
            }
        ) {
            Scaffold(
                containerColor = pageBackground,
                topBar = {
                    CenterAlignedTopAppBar(
                        navigationIcon = { IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, contentDescription = "Open menu", tint = titleColor) } },
                        title = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("RupeeRadar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = titleColor)
                                Text(when (screen) { "Home" -> "EVERY RUPEE IN SIGHT"; "Transactions" -> "YOUR TRANSACTION HISTORY"; "Budgets" -> "PLAN YOUR SPENDING"; "Settings" -> "PERSONALISE YOUR APP"; else -> "YOUR SPENDING INSIGHTS" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = pageBackground)
                    )
                },
                floatingActionButton = {
                    if (screen == "Home" || screen == "Transactions") ExtendedFloatingActionButton(
                        onClick = { showAdd = true }, containerColor = accentColor, contentColor = Color.White,
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text("Add transaction", fontWeight = FontWeight.SemiBold) }
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp) {
                        listOf("Home", "Transactions", "Reports", "Budgets", "Settings").forEach { item ->
                            val icon = when (item) {
                                "Home" -> Icons.Default.Home
                                "Transactions" -> Icons.Default.ReceiptLong
                                "Reports" -> Icons.Default.Assessment
                                "Budgets" -> Icons.Default.AccountBalanceWallet
                                else -> Icons.Default.Settings
                            }
                            NavigationBarItem(selected = screen == item, onClick = { screen = item }, icon = { Icon(icon, contentDescription = item) }, label = { Text(item, maxLines = 1) })
                        }
                    }
                }
            ) { padding ->
                when (screen) {
                    "Home" -> HomeScreen(transactions, tab, { tab = it }, Modifier.padding(padding), cardScale, showAmounts, onOpenTransactions = { screen = "Transactions" })
                    "Transactions" -> HomeScreen(transactions, tab, { tab = it }, Modifier.padding(padding), cardScale, showAmounts, onOpenTransactions = { screen = "Transactions" }, transactionOnly = true, onConfirmUpi = { vm.decide(it, true); context.getSystemService(android.app.NotificationManager::class.java).cancel(it.toInt()) }, onRejectUpi = { vm.decide(it, false); context.getSystemService(android.app.NotificationManager::class.java).cancel(it.toInt()) })
                    "Reports" -> ReportsScreen(transactions, Modifier.padding(padding), showAmounts)
                    "Budgets" -> BudgetScreen(transactions, monthlyBudget, { monthlyBudget = it; prefs.edit().putString("monthly_budget", it).apply() }, Modifier.padding(padding), showAmounts)
                    else -> SettingsScreen(themeMode, { themeMode = it; prefs.edit().putString("theme_mode", it).apply() }, showAmounts, { showAmounts = it; prefs.edit().putBoolean("show_amounts", it).apply() }, Modifier.padding(padding), { showSettings = true })
                }
            }
        }
        if (showAdd) AddTransactionDialog(onDismiss = { showAdd = false }, onSave = { vm.add(it); showAdd = false })
        if (showSettings) AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Settings", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("UPI auto-capture", fontWeight = FontWeight.SemiBold)
                    Text("RupeeRadar checks notifications from supported UPI apps on this device. It does not read SMS or access your bank.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { UpiNotificationListener.openNotificationAccess(context) }, modifier = Modifier.fillMaxWidth()) { Text(if (UpiNotificationListener.isAccessEnabled(context)) "Manage notification access" else "Enable UPI notification access") }
                    Text(if (UpiNotificationListener.isAccessEnabled(context)) "Notification access is enabled. Review every detected payment before it is counted." else "Enable this special Android access to detect supported UPI notifications.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("UPI apps to monitor", fontWeight = FontWeight.SemiBold)
                    listOf(
                        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
                        "com.phonepe.app" to "PhonePe",
                        "net.one97.paytm" to "Paytm"
                    ).forEach { (pkg, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(checked = pkg in allowedUpiApps, onCheckedChange = { checked ->
                                allowedUpiApps = if (checked) allowedUpiApps + pkg else allowedUpiApps - pkg
                                context.getSharedPreferences(UpiNotificationListener.PREFS, android.content.Context.MODE_PRIVATE).edit().putStringSet(UpiNotificationListener.KEY_ALLOWED_PACKAGES, allowedUpiApps).apply()
                            })
                            Text(label)
                        }
                    }
                    Text("Only notifications from checked apps are processed locally. Other app notifications are ignored.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Appearance", fontWeight = FontWeight.SemiBold)
                    listOf("SYSTEM" to "System default", "LIGHT" to "Light & Fresh", "DARK" to "Dark Premium").forEach { (value, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { themeMode = value; prefs.edit().putString("theme_mode", value).apply() }) {
                            RadioButton(selected = themeMode == value, onClick = { themeMode = value; prefs.edit().putString("theme_mode", value).apply() })
                            Text(label)
                        }
                    }
                    Text("Layout preset", fontWeight = FontWeight.SemiBold)
                    listOf("Balanced", "Compact", "Spacious", "Customize").forEach { option ->
                        val choosePreset = {
                            preset = option
                            if (option != "Customize") cardScale = when (option) { "Compact" -> 0.88f; "Spacious" -> 1.12f; else -> 1f }
                            prefs.edit().putString("layout_preset", option).putFloat("card_scale", cardScale).apply()
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { choosePreset() }) {
                            RadioButton(selected = preset == option, onClick = { choosePreset() })
                            Text(option)
                        }
                    }
                    Text("Accent colour", fontWeight = FontWeight.SemiBold)
                    listOf("Teal", "Blue", "Violet").forEach { option ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { accentName = option; prefs.edit().putString("accent_name", option).apply() }) {
                            RadioButton(selected = accentName == option, onClick = { accentName = option; prefs.edit().putString("accent_name", option).apply() })
                            Text(option)
                        }
                    }
                    Text("Card size · ${(cardScale * 100).toInt()}%", fontWeight = FontWeight.SemiBold)
                    Slider(value = cardScale, onValueChange = { cardScale = it; preset = "Customize" }, onValueChangeFinished = { prefs.edit().putString("layout_preset", preset).putFloat("card_scale", cardScale).apply() }, valueRange = 0.85f..1.2f)
                    Text("These preferences are saved on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Done") } }
        )
        if (showAbout) AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("About RupeeRadar") },
            text = { Text("RupeeRadar is a personal, offline-first expense tracker. It can stage supported UPI app notifications for your YES/NO confirmation. It does not read SMS or connect to your bank. Notification detection is not guaranteed and must be checked against your UPI app or bank.") },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Close") } }
        )
    }
}

@Composable
fun HomeScreen(
    transactions: List<Transaction>, tab: String, onTab: (String) -> Unit,
    modifier: Modifier = Modifier, cardScale: Float = 1f, showAmounts: Boolean = true,
    onOpenTransactions: () -> Unit = {}, transactionOnly: Boolean = false,
    onConfirmUpi: (Long) -> Unit = {}, onRejectUpi: (Long) -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    val successful = transactions.filter { it.status == "SUCCESS" }
    val incoming = successful.filter { it.direction == "INCOMING" }.groupBy { it.currency }.mapValues { it.value.sumOf { t -> t.amount } }
    val outgoing = successful.filter { it.direction == "OUTGOING" }.groupBy { it.currency }.mapValues { it.value.sumOf { t -> t.amount } }
    val net = (incoming.keys + outgoing.keys).associateWith { code -> (incoming[code] ?: 0.0) - (outgoing[code] ?: 0.0) }
    val visible = transactions.filter { t ->
        (tab == "Combined" || (tab == "Incoming" && t.direction == "INCOMING") || (tab == "Outgoing" && t.direction == "OUTGOING")) &&
            (query.isBlank() || t.party.contains(query, true) || t.category.contains(query, true) || t.paymentMethod.contains(query, true) || t.amount.toString().contains(query))
    }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        if (!transactionOnly) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                SummaryTile("INCOME", incoming, true, Modifier.weight(1f), showAmounts)
                SummaryTile("EXPENSES", outgoing, false, Modifier.weight(1f), showAmounts)
                SummaryTile("NET BALANCE", net, null, Modifier.weight(1f), showAmounts)
            }
            DashboardInsights(transactions, showAmounts)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Recent transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onOpenTransactions) { Text("View all") }
            }
        } else {
            Text("Transactions & UPI review", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            val pendingCount = transactions.count { it.status == "AWAITING_CONFIRMATION" }
            Text("UPI awaiting confirmation: $pendingCount", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 6.dp))
        }
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search payee, category, method or amount") }, leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(16.dp))
        Spacer(Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Combined", "Incoming", "Outgoing").forEachIndexed { index, value ->
                val label = when (value) { "Combined" -> "All"; "Incoming" -> "Income"; else -> "Expenses" }
                SegmentedButton(selected = tab == value, onClick = { onTab(value) }, shape = SegmentedButtonDefaults.itemShape(index, 3)) { Text(label, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.ReceiptLong, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(if (query.isBlank()) "No transactions yet" else "No matching transactions", fontWeight = FontWeight.Bold)
                    Text(if (query.isBlank()) "Add your first transaction to get started." else "Try a different search or filter.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(visible, key = { it.id }) { t -> TransactionRow(t, showAmounts, onConfirm = { onConfirmUpi(t.id) }, onReject = { onRejectUpi(t.id) }) }
            }
        }
    }
}

@Composable
private fun DashboardInsights(transactions: List<Transaction>, showAmounts: Boolean) {
    val successful = transactions.filter { it.status == "SUCCESS" }
    val currencies = successful.map { it.currency }.distinct()
    val income = successful.filter { it.direction == "INCOMING" }.groupBy { it.currency }.mapValues { it.value.sumOf { t -> t.amount } }
    val expenses = successful.filter { it.direction == "OUTGOING" }.groupBy { it.currency }.mapValues { it.value.sumOf { t -> t.amount } }
    val categories = successful.filter { it.direction == "OUTGOING" }.groupBy { it.category to it.currency }.mapValues { it.value.sumOf { t -> t.amount } }
    val maxCategory = categories.values.maxOrNull() ?: 0.0
    Column(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(top = 12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("INCOME VS EXPENSES", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                currencies.forEach { code ->
                    val maxValue = maxOf(income[code] ?: 0.0, expenses[code] ?: 0.0, 1.0)
                    Text(code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("In", Modifier.width(26.dp), color = Green, style = MaterialTheme.typography.labelSmall); LinearProgressIndicator(progress = ((income[code] ?: 0.0)/maxValue).toFloat(), modifier = Modifier.weight(1f), color = Green) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Out", Modifier.width(26.dp), color = OutRed, style = MaterialTheme.typography.labelSmall); LinearProgressIndicator(progress = ((expenses[code] ?: 0.0)/maxValue).toFloat(), modifier = Modifier.weight(1f), color = OutRed) }
                }
                if (currencies.isEmpty()) Text("Your cash-flow comparison will appear after you add transactions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SPENDING BY CATEGORY", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                categories.toList().sortedByDescending { it.second }.take(4).forEach { (key, amount) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${key.first} · ${key.second}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Text(if (showAmounts) "${currencySymbol(key.second)}${money(amount)}" else "••••", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress = if (maxCategory > 0) (amount/maxCategory).toFloat() else 0f, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
                }
                if (categories.isEmpty()) Text("Your category breakdown will appear after you add expenses.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, amounts: Map<String, Double>, positive: Boolean?, modifier: Modifier, showAmounts: Boolean) {
    val tileSurface = if (label == "NET BALANCE") {
        if (MaterialTheme.colorScheme.background.luminance() < .5f) Color(0xFF1A5550).copy(alpha = .78f)
        else Color(0xFFDDF5EF).copy(alpha = .88f)
    } else MaterialTheme.colorScheme.surface
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = tileSurface)) {
        Column(Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(7.dp))
            if (!showAmounts) Text("••••", fontWeight = FontWeight.Bold, maxLines = 1)
            else if (amounts.isEmpty()) Text("₹0", fontWeight = FontWeight.Bold, maxLines = 1)
            else amounts.toSortedMap().forEach { (code, value) -> Text("${currencySymbol(code)}${money(value)}", style = MaterialTheme.typography.titleSmall, color = if (positive == false) OutRed else Green, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
    }
}

@Composable
fun SettingsScreen(themeMode: String, onTheme: (String) -> Unit, showAmounts: Boolean, onShowAmounts: (Boolean) -> Unit, modifier: Modifier = Modifier, onMoreSettings: () -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Personalise RupeeRadar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        listOf("SYSTEM" to "System default", "LIGHT" to "Light & Fresh", "DARK" to "Dark Premium").forEach { (key, label) ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Row(Modifier.fillMaxWidth().clickable { onTheme(key) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { RadioButton(themeMode == key, onClick = { onTheme(key) }); Text(label) } }
        }
        Text("Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Show financial amounts"); Text("Hide amounts on dashboard and transaction list", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }; Switch(showAmounts, onShowAmounts) } }
        Text("More settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Button(onClick = onMoreSettings, modifier = Modifier.fillMaxWidth()) { Text("UPI, layout & accent settings") }
        Text("Security lock and encrypted backup/restore are not yet implemented in this build.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun BudgetScreen(transactions: List<Transaction>, budgetText: String, onBudgetChange: (String) -> Unit, modifier: Modifier = Modifier, showAmounts: Boolean) {
    val budget = budgetText.toDoubleOrNull() ?: 0.0
    val monthStart = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    val spent = transactions.filter { it.status == "SUCCESS" && it.direction == "OUTGOING" && it.currency == "INR" && it.occurredAt >= monthStart }.sumOf { it.amount }
    val progress = if (budget > 0) (spent / budget).toFloat().coerceIn(0f, 1f) else 0f
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Monthly budget", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Overall spending limit", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(budgetText, { onBudgetChange(it.filter { c -> c.isDigit() || c == '.' }.take(12)) }, label = { Text("Monthly budget (INR)") }, leadingIcon = { Text("₹") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(if (showAmounts) "Spent: ₹${money(spent)}" else "Spent: ••••", fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(if (showAmounts) "Remaining: ₹${money((budget-spent).coerceAtLeast(0.0))}" else "Remaining: ••••", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (budget > 0 && spent > budget) Text("You have exceeded this budget.", color = MaterialTheme.colorScheme.error)
            }
        }
        Text("Budget progress uses the current calendar month and INR expenses. Category budgets and alerts are not included yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MiniSummaryCard(title: String, amounts: Map<String, Double>, positive: Boolean, modifier: Modifier = Modifier, cardScale: Float = 1f) {
    Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding((15f * cardScale).dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = if (positive) Mint else Color(0xFFFBEAEA), modifier = Modifier.size(30.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (positive) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, null,
                            tint = if (positive) Green else OutRed, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.width(7.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(9.dp))
            if (amounts.isEmpty()) Text("—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            else amounts.toSortedMap().forEach { (currency, amount) ->
                Text("${currencySymbol(currency)} ${money(amount)}", style = MaterialTheme.typography.titleMedium,
                    color = if (amount >= 0) Green else OutRed, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(currency, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun TransactionRow(t: Transaction, showAmounts: Boolean = true, onConfirm: () -> Unit = {}, onReject: () -> Unit = {}) {
    val date = remember(t.occurredAt) { SimpleDateFormat("dd MMM · hh:mm a", Locale.getDefault()).format(Date(t.occurredAt)) }
    val incoming = t.direction == "INCOMING"
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = if (incoming) Mint else Color(0xFFFBEAEA), modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(if (incoming) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, null,
                        tint = if (incoming) Green else OutRed)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.party, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${t.category}  ·  ${t.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$date  ·  ${t.status.lowercase().replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(if (showAmounts) "${if (incoming) "+" else "−"}${currencySymbol(t.currency)}${money(t.amount)}" else "••••",
                    fontWeight = FontWeight.Bold, color = if (incoming) Green else OutRed, maxLines = 1)
                if (t.status == "AWAITING_CONFIRMATION") {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = onConfirm, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) { Text("YES", color = Green) }
                        TextButton(onClick = onReject, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) { Text("NO", color = OutRed) }
                    }
                }
            }
        }
    }
}

private data class CurrencyOption(val code: String, val symbol: String, val name: String) {
    val label: String get() = "$code ($symbol) · $name"
}

private val currencyOptions = listOf(
    CurrencyOption("INR", "₹", "Indian Rupee"),
    CurrencyOption("USD", "\$", "US Dollar"),
    CurrencyOption("EUR", "€", "Euro"),
    CurrencyOption("GBP", "£", "British Pound"),
    CurrencyOption("AED", "د.إ", "UAE Dirham"),
    CurrencyOption("CAD", "C$", "Canadian Dollar"),
    CurrencyOption("AUD", "A$", "Australian Dollar"),
    CurrencyOption("SGD", "S$", "Singapore Dollar")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionDialog(onDismiss: () -> Unit, onSave: (Transaction) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("INR") }
    var direction by remember { mutableStateOf("OUTGOING") }
    var party by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Other") }
    var method by remember { mutableStateOf("UPI") }
    var status by remember { mutableStateOf("SUCCESS") }
    var note by remember { mutableStateOf("") }
    val categories = listOf("Food", "Shopping", "Travel", "Bills", "Rent", "Salary", "Transfer", "Health", "Other")
    val methods = listOf("UPI", "Debit card", "Credit card", "Net banking", "Cash", "Bank transfer", "Other")

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = {
            Column {
                Text("Add transaction", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
                Text("Enter the details below", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 490.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(14) },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Amount") }, placeholder = { Text("0.00") },
                    leadingIcon = { Text(currencySymbol(currency), color = Green, fontWeight = FontWeight.Bold) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                CurrencyDropdown(currency = currency, onSelect = { currency = it })
                Text("TRANSACTION TYPE", style = MaterialTheme.typography.labelSmall, color = Muted, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(selected = direction == "OUTGOING", onClick = { direction = "OUTGOING" },
                        label = { Text("Money spent") }, leadingIcon = { Icon(Icons.Default.ArrowUpward, null, modifier = Modifier.size(16.dp)) })
                    FilterChip(selected = direction == "INCOMING", onClick = { direction = "INCOMING" },
                        label = { Text("Money received") }, leadingIcon = { Icon(Icons.Default.ArrowDownward, null, modifier = Modifier.size(16.dp)) })
                }
                OutlinedTextField(party, { party = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Paid to / received from") },
                    placeholder = { Text("Person or merchant") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                DropdownField("Category", category, categories) { category = it }
                DropdownField("Payment method", method, methods) { method = it }
                DropdownField("Status", status, listOf("SUCCESS", "PENDING", "FAILED", "REVERSED")) { status = it }
                OutlinedTextField(note, { note = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Note (optional)") }, maxLines = 2, shape = RoundedCornerShape(14.dp))
            }
        },
        confirmButton = {
            Button(onClick = {
                val value = amount.toDoubleOrNull()
                if (value != null && value > 0 && party.isNotBlank()) {
                    onSave(Transaction(amount = value, currency = currency, direction = direction,
                        party = party.trim(), category = category, paymentMethod = method, status = status, note = note.trim()))
                }
            }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Green)) {
                Text("Save transaction")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyDropdown(currency: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = currencyOptions.firstOrNull { it.code == currency } ?: currencyOptions.first()
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selected.label, onValueChange = {}, readOnly = true,
            modifier = Modifier.menuAnchor().fillMaxWidth(), label = { Text("Currency") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(14.dp), supportingText = { Text("INR is selected by default") }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            currencyOptions.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = { onSelect(option.code); expanded = false },
                    leadingIcon = { Text(option.symbol, fontWeight = FontWeight.Bold, color = Green) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownField(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(value, {}, Modifier.menuAnchor().fillMaxWidth(), readOnly = true,
            label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(14.dp))
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

@Composable
fun ReportsScreen(transactions: List<Transaction>, modifier: Modifier = Modifier, showAmounts: Boolean = true) {
    var range by remember { mutableStateOf("Monthly") }
    val now = System.currentTimeMillis()
    val day = 24L * 60 * 60 * 1000
    val from = when (range) { "Weekly" -> now - 7 * day; "Monthly" -> now - 30 * day; else -> now - 30 * day }
    val rows = transactions.filter { it.occurredAt >= from && it.status == "SUCCESS" }
    val currencies = (rows.map { it.currency }).distinct()
    val income = rows.filter { it.direction == "INCOMING" }.groupBy { it.currency }.mapValues { it.value.sumOf { t -> t.amount } }
    val expenses = rows.filter { it.direction == "OUTGOING" }.groupBy { it.currency }.mapValues { it.value.sumOf { t -> t.amount } }
    val categories = rows.filter { it.direction == "OUTGOING" }.groupBy { it.category to it.currency }.mapValues { it.value.sumOf { t -> t.amount } }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Reports & insights", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) { listOf("Weekly", "Monthly", "Custom").forEachIndexed { i, v -> SegmentedButton(selected = range == v, onClick = { range = v }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(v) } } }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("INCOME VS EXPENSES", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                currencies.forEach { code ->
                    val max = maxOf(income[code] ?: 0.0, expenses[code] ?: 0.0, 1.0)
                    Text(code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("In", modifier = Modifier.width(28.dp), color = Green); LinearProgressIndicator(progress = { ((income[code] ?: 0.0)/max).toFloat() }, modifier = Modifier.weight(1f), color = Green) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Out", modifier = Modifier.width(28.dp), color = OutRed); LinearProgressIndicator(progress = { ((expenses[code] ?: 0.0)/max).toFloat() }, modifier = Modifier.weight(1f), color = OutRed) }
                    Text(if (showAmounts) "Income ${currencySymbol(code)}${money(income[code] ?: 0.0)} · Expenses ${currencySymbol(code)}${money(expenses[code] ?: 0.0)}" else "Amounts hidden", style = MaterialTheme.typography.bodySmall)
                }
                if (currencies.isEmpty()) Text("Add successful transactions to see your cash flow.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("SPENDING BY CATEGORY", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                val max = categories.values.maxOrNull() ?: 0.0
                categories.toList().sortedByDescending { it.second }.forEach { (key, amount) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(key.first, fontWeight = FontWeight.SemiBold); Text(key.second, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text(if (showAmounts) "${currencySymbol(key.second)}${money(amount)}" else "••••", fontWeight = FontWeight.Bold, color = OutRed)
                    }
                    LinearProgressIndicator(progress = { if (max > 0) (amount/max).toFloat() else 0f }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
                }
                if (categories.isEmpty()) Text("Your category breakdown will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("Custom date selection and previous-period comparisons are planned for a later update.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun currencySymbol(code: String): String = currencyOptions.firstOrNull { it.code == code }?.symbol ?: code
private fun money(value: Double): String = String.format(Locale.getDefault(), "%,.2f", value)
