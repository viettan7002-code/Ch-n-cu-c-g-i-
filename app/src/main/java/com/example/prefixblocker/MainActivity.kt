package com.example.prefixblocker

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PrefixBlockerApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrefixBlockerApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var prefixes by remember { mutableStateOf(StorageHelper.getPrefixes(context)) }
    var logs by remember { mutableStateOf(StorageHelper.getBlockedLogs(context)) }
    var totalBlocked by remember { mutableIntStateOf(StorageHelper.getTotalBlockedCount(context)) }
    var inputPrefix by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }

    var isDefaultCallerApp by remember { mutableStateOf(checkCallScreeningRole(context)) }
    var isIgnoringBatteryOpt by remember { mutableStateOf(checkBatteryOptimization(context)) }

    // Tự động cập nhật dữ liệu mỗi khi mở lại app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefaultCallerApp = checkCallScreeningRole(context)
                isIgnoringBatteryOpt = checkBatteryOptimization(context)
                prefixes = StorageHelper.getPrefixes(context)
                logs = StorageHelper.getBlockedLogs(context)
                totalBlocked = StorageHelper.getTotalBlockedCount(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isDefaultCallerApp = (result.resultCode == Activity.RESULT_OK) || checkCallScreeningRole(context)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Chặn Đầu Số (Android 14)", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Shield, contentDescription = null) },
                    label = { Text("Đầu số chặn") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        logs = StorageHelper.getBlockedLogs(context)
                        totalBlocked = StorageHelper.getTotalBlockedCount(context)
                        selectedTab = 1
                    },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text("Lịch sử ($totalBlocked)") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        isIgnoringBatteryOpt = checkBatteryOptimization(context)
                        selectedTab = 2
                    },
                    icon = { Icon(Icons.Default.BatteryChargingFull, contentDescription = null) },
                    label = { Text("Pin & Hệ thống") }
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // Cảnh báo cấp quyền sàng lọc cuộc gọi nếu chưa bật
            if (!isDefaultCallerApp) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Chưa cấp quyền chặn cuộc gọi!",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC62828)
                        )
                        Text(
                            "Bạn cần đặt ứng dụng này làm ID người gọi & chống spam mặc định trên Android 14.",
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = {
                            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
                            val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                            roleLauncher.launch(intent)
                        }) {
                            Text("Cấp quyền ngay")
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    // TAB 1: THÊM VÀ QUẢN LÝ ĐẦU SỐ
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputPrefix,
                            onValueChange = { inputPrefix = it },
                            label = { Text("Nhập đầu số (VD: 024, 0288, +8459)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (inputPrefix.isNotBlank()) {
                                    StorageHelper.addPrefix(context, inputPrefix)
                                    prefixes = StorageHelper.getPrefixes(context)
                                    inputPrefix = ""
                                }
                            },
                            modifier = Modifier.height(56.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Thêm")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Danh sách đầu số đang chặn (${prefixes.size}):",
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (prefixes.isEmpty()) {
                        Text("Chưa có đầu số nào. Hãy thêm đầu số ở ô phía trên.", color = Color.Gray)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(prefixes) { prefix ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Block, contentDescription = null, tint = Color.Red)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("$prefix...", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                        }
                                        IconButton(onClick = {
StorageHelper.removePrefix(context, prefix)
prefixes = StorageHelper.getPrefixes(context)
}) {
Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = Color.Gray)
}
}
}
}
}
}
}
1 -> {
// TAB 2: THỐNG KÊ & LỊCH SỬ THỜI GIAN ĐÃ CHẶN
Card(
colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
modifier = Modifier.fillMaxWidth()
) {
Row(
modifier = Modifier
.fillMaxWidth()
.padding(16.dp),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Column {
Text("Tổng số cuộc gọi đã chặn", fontSize = 14.sp)
Text(
"$totalBlocked cuộc gọi",
fontSize = 26.sp,
fontWeight = FontWeight.Bold
)
}
if (logs.isNotEmpty()) {
OutlinedButton(onClick = {
StorageHelper.clearLogs(context)
logs = emptyList()
totalBlocked = 0
}) {
Text("Xóa lịch sử")
}
}
}
}
Spacer(modifier = Modifier.height(16.dp))
Text("Chi tiết thời gian chặn gần đây:", fontWeight = FontWeight.SemiBold)
Spacer(modifier = Modifier.height(8.dp))
if (logs.isEmpty()) {
Text("Chưa có cuộc gọi nào bị chặn.", color = Color.Gray)
} else {
LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {Uri.parse("package:${context.packageName}")
}
context.startActivity(intent)
},
modifier = Modifier.fillMaxWidth()
) {
Text("Xem thống kê % Pin thực tế trong Cài đặt máy")
}
}
}
}
}
}
}
}
fun checkCallScreeningRole(context: Context): Boolean {
val roleManager = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
return roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
}
fun checkBatteryOptimization(context: Context): Boolean {
val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
return pm.isIgnoringBatteryOptimizations(context.packageName)
}
