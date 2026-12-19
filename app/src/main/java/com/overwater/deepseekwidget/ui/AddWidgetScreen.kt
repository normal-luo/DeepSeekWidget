package com.overwater.deepseekwidget.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.core.MascotMood
import com.overwater.deepseekwidget.widget.DeepSeekWidgetProvider

@Composable
fun AddWidgetScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var hint by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.fillMaxSize()) {
        BackHeader(title = "添加桌面小组件", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(mascotRes(MascotMood.HAPPY)),
                        contentDescription = null,
                        modifier = Modifier.size(96.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                        Text("把 DeepSeek 余额放到桌面", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "2×2 固定卡片，余额优先；可在外观页切换“仅余额 / 月热力图 / 周热力图 / 周柱状图”，并调整字体颜色、文本框和每段文字的位置。",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.Muted,
                            lineHeight = 19.sp,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        hint = try {
                            val manager = AppWidgetManager.getInstance(context)
                            if (!manager.isRequestPinAppWidgetSupported) {
                                "当前桌面不支持一键添加，请按下面的步骤手动添加。"
                            } else {
                                val requested = manager.requestPinAppWidget(
                                    ComponentName(context, DeepSeekWidgetProvider::class.java),
                                    null,
                                    null,
                                )
                                if (requested) {
                                    "已向桌面发送添加请求，请按系统提示把小组件放到桌面。"
                                } else {
                                    "系统没有接受这次添加请求，请按下面的步骤手动添加。"
                                }
                            }
                        } catch (_: Throwable) {
                            "无法自动添加，请按下面的步骤手动添加。"
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("一键添加到桌面", fontWeight = FontWeight.SemiBold)
                }
                hint?.let { text ->
                    Spacer(Modifier.height(8.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, color = AppColors.Muted, lineHeight = 18.sp)
                }
            }

            SectionCard {
                Text("手动添加步骤", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
                Spacer(Modifier.height(10.dp))
                StepRow(1, "回到手机桌面，在空白处长按（或双指捏合）进入桌面编辑状态。")
                StepRow(2, "点“小组件”或“窗口小工具”，在列表里找到“DeepSeek 余额”。")
                StepRow(3, "长按小组件并拖到桌面，放在 2×2 的位置（若桌面提示确认，点添加/完成即可）。")
                StepRow(4, "要改背景颜色、透明度、图片、文字和图表内容，请打开应用里的“设置 → 小组件外观”，所有小组件共用同一套外观；小组件固定为 2×2。")
            }

            SectionCard {
                Text("刷新与外观说明", style = MaterialTheme.typography.titleMedium, color = AppColors.Ink)
                Spacer(Modifier.height(8.dp))
                Text(
                    "· 小组件由系统调度刷新，默认最短每 15 分钟一次，可在“设置”中改为 30 或 60 分钟；HarmonyOS / EMUI 的省电策略可能让刷新延后。\n" +
                        "· 点小组件底部的 ↻ 可以立即刷新；点卡片其他位置会打开应用。\n" +
                        "· 外观是全局设置，所有 DeepSeek 小组件共用同一套颜色、透明度和背景图。\n" +
                        "· 如果桌面显示“需重新登录”或“数据过期”，旧数据会保留并标出状态，不会用 0 冒充。",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.Muted,
                    lineHeight = 20.sp,
                )
            }
        }
    }
}

@Composable
private fun StepRow(number: Int, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(AppColors.SoftBlue),
            contentAlignment = Alignment.Center,
        ) {
            Text(number.toString(), color = AppColors.Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AppColors.Ink, lineHeight = 21.sp, modifier = Modifier.weight(1f))
    }
}
