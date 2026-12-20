package com.lsy223622.NOtifyIcon

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import android.app.Application
import android.content.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.*

class App : Application(), XposedServiceHelper.OnServiceListener {
    var preferences by mutableStateOf<SharedPreferences?>(null)
    override fun onCreate() {
        super.onCreate()
        XposedServiceHelper.registerListener(this)
    }
    override fun onServiceBind(service: XposedService) {
        preferences = service.getRemotePreferences("rules")
    }
    override fun onServiceDied(service: XposedService) { preferences = null }
}

class Main : ComponentActivity() {
    private data class Item(val name: String, val channel: String)
    private var active by mutableStateOf<Map<String, Item>?>(null)
    private val icons = mutableStateMapOf<String, Bitmap>()
    private var connected by mutableStateOf<Boolean?>(null)
    private val response = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            connected = resultCode == RESULT_OK
            val response = getResultExtras(false)
            val data = response?.getBundle("rows")
            val packages = data?.keySet()?.map { Rule.decode(it).pkg }?.toSet().orEmpty()
            icons.keys.retainAll(packages)
            response?.getBundle("icons")?.let { images ->
                for (pkg in images.keySet()) {
                    images.getParcelable(pkg, Bitmap::class.java)?.let { icons[pkg] = it }
                }
            }
            active = data?.keySet()?.associateWith { key ->
                val values = data.getStringArray(key)
                Item(values?.getOrNull(0).orEmpty(), values?.getOrNull(1).orEmpty())
             }.orEmpty()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (isActive) {
                    sendOrderedBroadcast(Intent(Rule.ACTION).setPackage("com.android.systemui").putExtra("cached", icons.keys.toTypedArray()),
                        null, response, null, RESULT_CANCELED, null, null)
                    delay(5000)
                }
            }
        }
        setContent {
            MiuixTheme(controller = remember { ThemeController() }) {
                Screen((application as App).preferences)
            }
        }
    }

    @Composable private fun Screen(prefs: SharedPreferences?) {
        val colors = MiuixTheme.colorScheme
        var selected by remember(prefs) { mutableStateOf(prefs?.getStringSet("items", emptySet()).orEmpty().toSet()) }
        val rows = active.orEmpty()
        val ready = connected == true && prefs != null
        var failed by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().background(colors.surface).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(32.dp))
            var about by rememberSaveable { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("常驻图标", Modifier.weight(1f), fontSize = 34.sp,
                    fontWeight = FontWeight.Medium, color = colors.onSurface)
                Text("关于", Modifier.clip(CircleShape).background(colors.surfaceContainer)
                    .clickable(role = Role.Button) { about = true }
                    .padding(horizontal = 18.dp, vertical = 13.dp), color = colors.primary)
            }
            if (about) About { about = false }
            Spacer(Modifier.height(24.dp))
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (ready) colors.primary else colors.onSurfaceVariantSummary))
                    Spacer(Modifier.width(12.dp))
                    Text(when {
                        failed -> "保存失败，请重新打开应用"
                        connected == null -> "正在连接"
                        !ready -> "请检查 LSPosed 作用域与系统界面"
                        else -> "已连接系统界面"
                    }, modifier = Modifier.weight(1f), fontSize = 16.sp)
                    if (ready) Text("规则 " + selected.size, color = colors.primary)
                }
            }
            if (ready) {
                val inactive = selected - rows.keys
                for ((heading, keys) in listOf("隐藏状态栏图标" to rows.keys, "暂未运行" to inactive)) {
                    if (keys.isEmpty()) continue
                    Text(heading, Modifier.padding(start = 16.dp, top = 24.dp, bottom = 10.dp),
                        color = colors.onSurfaceVariantSummary, fontSize = 14.sp)
                    Card(Modifier.fillMaxWidth()) {
                        Column {
                            for (key in keys.sortedBy { rows[it]?.name ?: it }) key(key) {
                                val rule = remember(key) { Rule.decode(key) }
                                val checked = key in selected
                                val toggle = {
                                    val next = if (checked) selected - key else selected + key
                                    if (runCatching { prefs.edit().putStringSet("items", next).commit() }.getOrDefault(false)) {
                                        selected = next
                                    } else failed = true
                                }
                                val icon = icons[rule.pkg]?.asImageBitmap()
                                BasicComponent(title = rows[key]?.name ?: rule.pkg,
                                    summary = (rows[key]?.channel ?: rule.channel) +
                                        if (rows.values.count { it == rows[key] } > 1 || key !in rows) " · " + rule.id else "",
                                    startAction = { if (icon != null) Image(icon, null, Modifier.size(40.dp)) },
                                    endActions = { Switch(checked, { toggle() }) }, onClick = toggle)
                            }
                        }
                    }
                }
                if (rows.isEmpty()) Text("暂无常驻通知", Modifier.padding(20.dp))
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    @Composable
    private fun About(onDismiss: () -> Unit) {
        val colors = MiuixTheme.colorScheme
        val author = "lsy223622"
        val repo = "$author/NOtifyIcon"
        Dialog(onDismissRequest = onDismiss) {
            Card(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painterResource(R.drawable.icon_mark), null,
                        Modifier.size(72.dp).clip(RoundedCornerShape(20.dp))
                            .background(colorResource(R.color.icon_background))
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("NOtifyIcon", fontWeight = FontWeight.Medium, fontSize = 22.sp)
                    Text(BuildConfig.VERSION_NAME, color = colors.onSurfaceVariantSummary)
                    Spacer(Modifier.height(16.dp))
                    LinkRow("作者", author, "https://github.com/$author")
                    LinkRow("GitHub", repo, "https://github.com/$repo")
                    Spacer(Modifier.height(12.dp))
                    TextButton(text = "关闭", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    @Composable
    private fun LinkRow(label: String, value: String, url: String) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, "没有可打开此链接的应用", Toast.LENGTH_SHORT).show()
                }
            }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.width(12.dp))
            Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.End,
                color = MiuixTheme.colorScheme.primary)
        }
    }
}
