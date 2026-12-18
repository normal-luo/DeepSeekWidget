package com.overwater.deepseekwidget.ui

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overwater.deepseekwidget.core.MascotMood

@Composable
fun OnboardingScreen(
    onConnect: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(10.dp))
        Image(
            painter = painterResource(mascotRes(MascotMood.HAPPY)),
            contentDescription = "鲸鱼娘",
            modifier = Modifier.fillMaxWidth().height(190.dp),
            contentScale = ContentScale.Fit,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "DeepSeek 余额",
            style = MaterialTheme.typography.headlineMedium,
            color = AppColors.Ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "把余额和 Token 用量，放在桌面上",
            style = MaterialTheme.typography.bodyLarge,
            color = AppColors.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        SectionCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            OnboardingFeature("余额、今日与本月用量和消费，一眼就能看到")
            Spacer(Modifier.height(12.dp))
            OnboardingFeature("2×2 桌面小组件，可自选背景图、颜色和不透明度")
            Spacer(Modifier.height(12.dp))
            OnboardingFeature("凭证只保存在本机 Keystore 加密存储，不经过任何第三方")
        }
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onConnect,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text("连接 DeepSeek", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = onSkip) {
            Text("先看看应用", color = AppColors.Muted)
        }
        Text(
            text = "平台端使用网页登录凭证访问官方页面同源接口，接口可能随官方调整而变化；本应用不提供账号密码，也不会把你的凭证上传到任何自建服务器。",
            style = MaterialTheme.typography.labelSmall,
            color = AppColors.Muted,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun OnboardingFeature(text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = AppColors.DeepBlue,
            modifier = Modifier.padding(top = 1.dp).size(20.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.Ink,
            lineHeight = 21.sp,
        )
    }
}
