package com.google.ai.edge.gallery.ui.drex

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh; import androidx.compose.material.icons.rounded.Add; import androidx.compose.material.icons.rounded.Logout; import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.ai.edge.gallery.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Luxury Black & Gold Drex palette constants
val DrexObsidian = Color(0xFF08080A)
val DrexCardSurface = Color(0xFF141418)
val DrexActivePill = Color(0xFF1E1A0F)
val DrexRoyalGold = Color(0xFFE5C158)
val DrexMutedGold = Color(0xFFC5A059)
val DrexIvoryText = Color(0xFFF5F2EA)
val DrexCrimsonAccent = Color(0xFF8B1E24)

const val DREX_ADMIN_PREFS = "drex_admin_prefs"
const val KEY_DIRECT_CHAT_ON_LAUNCH = "direct_chat_on_launch"
const val KEY_PRO_MODE = "pro_mode"
const val KEY_MAX_TOKENS = "default_max_tokens"
const val KEY_CUSTOM_SYSTEM_PROMPT = "custom_system_prompt"
const val KEY_CLOUD_API_URL = "cloud_api_url"
const val KEY_OFFLINE_LIBRARY = "offline_library"

private const val LIBRARY_SEPARATOR = "\n---DREX_ENTRY---\n"

private fun copyToClipboard(context: Context, label: String, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
  clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
  Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}

private fun readRamSummary(context: Context): String {
  val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    ?: return "Unavailable"
  val info = ActivityManager.MemoryInfo()
  am.getMemoryInfo(info)
  val totalMb = info.totalMem / (1024L * 1024L)
  val availMb = info.availMem / (1024L * 1024L)
  val usedMb = (totalMb - availMb).coerceAtLeast(0L)
  return "$usedMb MB used / $totalMb MB total ($availMb MB free)"
}

/**
 * Full-screen obsidian black animated splash shown for ~1.6 seconds on app open
 * with R.drawable.ic_drex_launcher scaling & fading in alongside bold golden "DREX".
 */
@Composable
fun DrexSplashOverlay() {
  var visible by rememberSaveable { mutableStateOf(true) }
  val logoScale = remember { Animatable(0.72f) }
  val logoAlpha = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    launch {
      logoScale.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
      )
    }
    launch {
      logoAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
      )
    }
    delay(1600L)
    visible = false
  }

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(animationSpec = tween(250)),
    exit = fadeOut(animationSpec = tween(550, easing = FastOutSlowInEasing)),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(DrexObsidian, Color(0xFF0E0C08), DrexObsidian),
            ),
          ),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier =
          Modifier
            .scale(logoScale.value)
            .alpha(logoAlpha.value),
      ) {
        Surface(
          shape = RoundedCornerShape(28.dp),
          color = DrexCardSurface,
          border = BorderStroke(1.5.dp, DrexRoyalGold.copy(alpha = 0.65f)),
          shadowElevation = 18.dp,
        ) {
          Image(
            painter = painterResource(id = R.drawable.ic_drex_launcher),
            contentDescription = "Drex Logo",
            modifier =
              Modifier
                .size(104.dp)
                .padding(14.dp)
                .clip(RoundedCornerShape(20.dp)),
          )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
          text = "DREX",
          color = DrexRoyalGold,
          fontSize = 34.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 8.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "PRIVATE • OFFLINE • LUXURY",
          color = DrexMutedGold.copy(alpha = 0.8f),
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
          letterSpacing = 2.5.sp,
        )
      }
    }
  }
}

private enum class DrexDialogType {
  NONE,
  IDEAS,
  VIDEO,
  IMAGE,
  LIBRARY,
  RETOKENS,
  ACCOUNT,
  ADMIN, TRAIN_CHAT,
}

/**
 * Wraps the app content in a sleek Luxury Black & Gold Material 3 ModalNavigationDrawer
 * with Drex tabs, dialogs, Admin Panel, and a subtle floating menu button.
 */
@Composable
fun DrexDrawerWrapper(
  onMainChatClick: () -> Unit,
  onResetOrNewChatClick: () -> Unit = onMainChatClick,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val prefs = remember { context.getSharedPreferences(DREX_ADMIN_PREFS, Context.MODE_PRIVATE) }
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val scope = rememberCoroutineScope()

  var activeTab by rememberSaveable { mutableStateOf("Main Chat") }
  var activeDialog by remember { mutableStateOf(DrexDialogType.NONE) }
  var proMode by remember { mutableStateOf(prefs.getBoolean(KEY_PRO_MODE, false)) }

  ModalNavigationDrawer(
    drawerState = drawerState,
    gesturesEnabled = true,
    scrimColor = Color.Black.copy(alpha = 0.72f),
    drawerContent = {
      ModalDrawerSheet(
        modifier = Modifier.width(304.dp),
        drawerContainerColor = DrexObsidian,
        drawerContentColor = DrexIvoryText,
        drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxSize()
              .border(
                width = 1.dp,
                color = DrexRoyalGold.copy(alpha = 0.18f),
                shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
              )
              .padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
          // Header
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.ic_drex_launcher),
              contentDescription = "Drex",
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .border(1.dp, DrexRoyalGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Drex",
                color = DrexRoyalGold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
              )
              Text(
                text = if (proMode) "Pro Mode Active" else "Luxury AI Shell",
                color = DrexMutedGold.copy(alpha = 0.85f),
                fontSize = 11.sp,
              )
            }
            if (proMode) {
              DrexGoldBadge(text = "PRO")
            }
          }

          Spacer(modifier = Modifier.height(14.dp))
          HorizontalDivider(color = DrexRoyalGold.copy(alpha = 0.16f), thickness = 1.dp)
          Spacer(modifier = Modifier.height(16.dp))

          // Scrollable Menu Sections
          Column(
            modifier =
              Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
          ) {
            DrexSectionHeader(title = "TABS"); DrexDrawerItem(label = "Drex Chat (Train)", icon = Icons.Rounded.AutoAwesome, selected = activeTab == "Drex Chat (Train)", badgeText = "AI", accentColor = DrexRoyalGold, onClick = { activeTab = "Drex Chat (Train)"; activeDialog = DrexDialogType.TRAIN_CHAT; scope.launch { drawerState.close() } })
            DrexDrawerItem(
              label = "Main Chat",
              icon = Icons.Rounded.Chat,
              selected = activeTab == "Main Chat",
              onClick = {
                activeTab = "Main Chat"
                scope.launch { drawerState.close() }
                onMainChatClick()
              },
            )
            DrexDrawerItem(
              label = "Ideas",
              icon = Icons.Rounded.Lightbulb,
              selected = activeTab == "Ideas",
              onClick = {
                activeTab = "Ideas"
                activeDialog = DrexDialogType.IDEAS
                scope.launch { drawerState.close() }
              },
            )
            DrexDrawerItem(
              label = "Video",
              icon = Icons.Rounded.Videocam,
              selected = activeTab == "Video",
              onClick = {
                activeTab = "Video"
                activeDialog = DrexDialogType.VIDEO
                scope.launch { drawerState.close() }
              },
            )
            DrexDrawerItem(
              label = "Image",
              icon = Icons.Rounded.Image,
              selected = activeTab == "Image",
              onClick = {
                activeTab = "Image"
                activeDialog = DrexDialogType.IMAGE
                scope.launch { drawerState.close() }
              },
            )
            DrexDrawerItem(
              label = "Library",
              icon = Icons.Rounded.LibraryBooks,
              selected = activeTab == "Library",
              onClick = {
                activeTab = "Library"
                activeDialog = DrexDialogType.LIBRARY
                scope.launch { drawerState.close() }
              },
            )

            Spacer(modifier = Modifier.height(14.dp)); HorizontalDivider(color = DrexRoyalGold.copy(alpha = 0.16f), thickness = 1.dp); Spacer(modifier = Modifier.height(14.dp)); DrexSectionHeader(title = "MORE"); DrexDrawerItem(label = "Drex Pro Mode", icon = Icons.Rounded.WorkspacePremium, selected = proMode, badgeText = if (proMode) "PRO" else "OFF", onClick = { proMode = !proMode; prefs.edit().putBoolean(KEY_PRO_MODE, proMode).apply(); Toast.makeText(context, if (proMode) "Drex Pro Mode Enabled" else "Drex Pro Mode Disabled", Toast.LENGTH_SHORT).show() }); DrexDrawerItem(label = "Re-Tokens", icon = Icons.Rounded.Tune, selected = false, onClick = { activeDialog = DrexDialogType.RETOKENS; scope.launch { drawerState.close() } }); DrexDrawerItem(label = "Admin", icon = Icons.Rounded.Shield, selected = false, accentColor = DrexRoyalGold, onClick = { activeDialog = DrexDialogType.ADMIN; scope.launch { drawerState.close() } }); DrexDrawerItem(label = "Account", icon = Icons.Rounded.Person, selected = false, onClick = { activeDialog = DrexDialogType.ACCOUNT; scope.launch { drawerState.close() } }); DrexDrawerItem(label = "Logout", icon = Icons.Rounded.Logout, selected = false, accentColor = DrexCrimsonAccent, onClick = { activeTab = "Main Chat"; proMode = false; prefs.edit().putBoolean(KEY_PRO_MODE, false).apply(); Toast.makeText(context, "Session reset", Toast.LENGTH_SHORT).show(); scope.launch { drawerState.close() }; onResetOrNewChatClick() }); Spacer(modifier = Modifier.height(14.dp)); HorizontalDivider(color = DrexRoyalGold.copy(alpha = 0.16f), thickness = 1.dp); Spacer(modifier = Modifier.height(14.dp)); DrexSectionHeader(title = "SIDE CHATS"); listOf("Luxury Brand Strategy", "Reel Hook Ideas", "Offline Coding Helper").forEach { title -> DrexDrawerItem(label = title, icon = Icons.Rounded.Chat, selected = activeTab == title, onClick = { activeTab = title; scope.launch { drawerState.close() }; onMainChatClick() }) }
          }

          Spacer(modifier = Modifier.height(12.dp))
          HorizontalDivider(color = DrexRoyalGold.copy(alpha = 0.16f), thickness = 1.dp)
          Spacer(modifier = Modifier.height(12.dp))

          /* Bottom bar: circular Settings gear, rounded Search pill, circular New Chat icon */ Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { DrexCircleActionButton(icon = Icons.Rounded.Settings, contentDescription = "Settings", onClick = { activeDialog = DrexDialogType.ADMIN; scope.launch { drawerState.close() } }); Surface(onClick = { Toast.makeText(context, "Search chats & tools", Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f).height(40.dp), shape = RoundedCornerShape(20.dp), color = DrexCardSurface, border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.35f))) { Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) { Icon(imageVector = Icons.Rounded.Search, contentDescription = "Search", tint = DrexMutedGold, modifier = Modifier.size(18.dp)); Spacer(modifier = Modifier.width(6.dp)); Text(text = "Search", color = DrexMutedGold, fontSize = 13.sp, maxLines = 1) } }; DrexCircleActionButton(icon = Icons.Rounded.Add, contentDescription = "New Chat", onClick = { activeTab = "Main Chat"; scope.launch { drawerState.close() }; onResetOrNewChatClick() }) }
        }
      }
    },
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      content()

      // Subtle floating obsidian & gold menu trigger at top-left
      Surface(
        onClick = { scope.launch { drawerState.open() } },
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .statusBarsPadding()
            .padding(start = 10.dp, top = 8.dp),
        shape = CircleShape,
        color = DrexObsidian.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.55f)),
        shadowElevation = 6.dp,
      ) {
        Box(
          modifier = Modifier.size(38.dp),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Menu,
            contentDescription = "Open Drex Menu",
            tint = DrexRoyalGold,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }

  when (activeDialog) {
    DrexDialogType.IDEAS -> DrexIdeasDialog(onDismiss = { activeDialog = DrexDialogType.NONE })
    DrexDialogType.VIDEO ->
      DrexVideoStudioDialog(
        prefs = prefs,
        onDismiss = { activeDialog = DrexDialogType.NONE },
      )
    DrexDialogType.IMAGE -> DrexImageStudioDialog(onDismiss = { activeDialog = DrexDialogType.NONE })
    DrexDialogType.LIBRARY ->
      DrexLibraryDialog(
        prefs = prefs,
        onDismiss = { activeDialog = DrexDialogType.NONE },
      )
    DrexDialogType.RETOKENS ->
      DrexReTokensDialog(
        prefs = prefs,
        onDismiss = { activeDialog = DrexDialogType.NONE },
      )
    DrexDialogType.ACCOUNT -> DrexAccountDialog(onDismiss = { activeDialog = DrexDialogType.NONE })
    DrexDialogType.ADMIN ->
      DrexAdminDialog(
        prefs = prefs,
        onDismiss = { activeDialog = DrexDialogType.NONE },
      )
    DrexDialogType.TRAIN_CHAT -> DrexTrainableChatDialog(onDismiss = { activeDialog = DrexDialogType.NONE })
    DrexDialogType.NONE -> Unit
  }
}

@Composable
private fun DrexSectionHeader(title: String) {
  Text(
    text = title,
    color = DrexMutedGold.copy(alpha = 0.72f),
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 2.sp,
    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
  )
}

@Composable
private fun DrexGoldBadge(text: String) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = DrexActivePill,
    border = BorderStroke(1.dp, DrexRoyalGold),
  ) {
    Text(
      text = text,
      color = DrexRoyalGold,
      fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = 1.sp,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun DrexCircleActionButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = DrexCardSurface,
    border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.35f)),
  ) {
    Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = DrexRoyalGold,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun DrexDrawerItem(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  badgeText: String? = null,
  accentColor: Color = DrexRoyalGold,
  onClick: () -> Unit,
) {
  val bgColor = if (selected) DrexActivePill else Color.Transparent
  val borderColor = if (selected) DrexRoyalGold.copy(alpha = 0.55f) else Color.Transparent
  val contentTint = if (selected) DrexRoyalGold else DrexIvoryText

  Surface(
    onClick = onClick,
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(vertical = 3.dp),
    shape = RoundedCornerShape(14.dp),
    color = bgColor,
    border = if (selected) BorderStroke(1.dp, borderColor) else null,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) DrexRoyalGold else accentColor.copy(alpha = 0.88f),
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = label,
        color = contentTint,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.weight(1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (badgeText != null) {
        DrexGoldBadge(text = badgeText)
      }
    }
  }
}

@Composable
private fun DrexBaseDialog(
  title: String,
  icon: ImageVector,
  borderColor: Color = DrexRoyalGold.copy(alpha = 0.55f),
  onDismiss: () -> Unit,
  content: @Composable () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth(0.92f)
          .heightIn(max = 640.dp),
      shape = RoundedCornerShape(22.dp),
      color = DrexObsidian,
      border = BorderStroke(1.2.dp, borderColor),
      shadowElevation = 20.dp,
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = DrexRoyalGold,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = title,
            color = DrexRoyalGold,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close",
              tint = DrexMutedGold,
            )
          }
        }
        HorizontalDivider(
          color = DrexRoyalGold.copy(alpha = 0.18f),
          modifier = Modifier.padding(vertical = 8.dp),
        )
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          content()
        }
      }
    }
  }
}

@Composable
private fun drexTextFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedTextColor = DrexIvoryText,
    unfocusedTextColor = DrexIvoryText,
    focusedBorderColor = DrexRoyalGold,
    unfocusedBorderColor = DrexMutedGold.copy(alpha = 0.4f),
    focusedLabelColor = DrexRoyalGold,
    unfocusedLabelColor = DrexMutedGold,
    cursorColor = DrexRoyalGold,
    focusedContainerColor = DrexCardSurface,
    unfocusedContainerColor = DrexCardSurface,
  )

@Composable
private fun DrexIdeasDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val quickIdeas =
    remember {
      listOf(
        "Write a 30-second viral cinematic Reel script with a strong hook and bold ending.",
        "Generate 5 luxury brand taglines that feel minimal, timeless, and powerful.",
        "Outline a high-retention YouTube Shorts storytelling structure in 3 acts.",
        "Draft a punchy product launch caption with curiosity and clear call to action.",
      )
    }

  DrexBaseDialog(title = "Drex Ideas Studio", icon = Icons.Rounded.Lightbulb, onDismiss = onDismiss) {
    Text(
      text = "Quick content-creation prompts. Tap any card to copy.",
      color = DrexMutedGold,
      fontSize = 12.sp,
    )
    Spacer(modifier = Modifier.height(12.dp))
    quickIdeas.forEach { idea ->
      Surface(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clickable { copyToClipboard(context, "Drex Idea", idea) },
        shape = RoundedCornerShape(14.dp),
        color = DrexCardSurface,
        border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.25f)),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = idea,
            color = DrexIvoryText,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = "Copy",
            tint = DrexRoyalGold,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(10.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      TextButton(onClick = onDismiss) {
        Text("Close", color = DrexRoyalGold)
      }
    }
  }
}

@Composable
private fun DrexVideoStudioDialog(
  prefs: android.content.SharedPreferences,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val apiUrl = remember { prefs.getString(KEY_CLOUD_API_URL, "").orEmpty() }
  var prompt by remember { mutableStateOf("") }

  DrexBaseDialog(title = "Video Studio", icon = Icons.Rounded.Videocam, onDismiss = onDismiss) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = DrexCardSurface,
      border =
        BorderStroke(
          1.dp,
          if (apiUrl.isNotBlank()) DrexRoyalGold.copy(alpha = 0.5f) else DrexCrimsonAccent,
        ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        Text(
          text = "Cloud Video API Status",
          color = DrexMutedGold,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = if (apiUrl.isNotBlank()) "Configured: $apiUrl" else "Not configured (Set URL in Admin Panel)",
          color = if (apiUrl.isNotBlank()) DrexRoyalGold else DrexIvoryText,
          fontSize = 13.sp,
        )
      }
    }
    Spacer(modifier = Modifier.height(14.dp))
    OutlinedTextField(
      value = prompt,
      onValueChange = { prompt = it },
      label = { Text("Video Prompt Helper") },
      placeholder = { Text("Cinematic slow-motion shot in obsidian and gold lighting...") },
      minLines = 3,
      modifier = Modifier.fillMaxWidth(),
      colors = drexTextFieldColors(),
    )
    Spacer(modifier = Modifier.height(12.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = {
          val enhanced =
            "4K cinematic video, dramatic rim lighting, smooth camera push-in: ${prompt.trim()}"
          copyToClipboard(context, "Video Prompt", enhanced)
        },
        enabled = prompt.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = DrexRoyalGold, contentColor = DrexObsidian),
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Copy Enhanced")
      }
      OutlinedButton(
        onClick = onDismiss,
        border = BorderStroke(1.dp, DrexMutedGold.copy(alpha = 0.5f)),
      ) {
        Text("Close", color = DrexIvoryText)
      }
    }
  }
}

@Composable
private fun DrexImageStudioDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  var prompt by remember { mutableStateOf("") }

  DrexBaseDialog(title = "Image Studio", icon = Icons.Rounded.Image, onDismiss = onDismiss) {
    Text(
      text = "Craft detailed luxury visual prompts for your image generator.",
      color = DrexMutedGold,
      fontSize = 12.sp,
    )
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
      value = prompt,
      onValueChange = { prompt = it },
      label = { Text("Image Prompt Helper") },
      placeholder = { Text("Minimalist matte black watch on dark marble, gold reflections...") },
      minLines = 3,
      modifier = Modifier.fillMaxWidth(),
      colors = drexTextFieldColors(),
    )
    Spacer(modifier = Modifier.height(12.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = {
          val enhanced =
            "Ultra-detailed studio photography, luxury obsidian black & gold aesthetic, crisp depth of field: ${prompt.trim()}"
          copyToClipboard(context, "Image Prompt", enhanced)
        },
        enabled = prompt.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = DrexRoyalGold, contentColor = DrexObsidian),
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Copy Prompt")
      }
      OutlinedButton(
        onClick = onDismiss,
        border = BorderStroke(1.dp, DrexMutedGold.copy(alpha = 0.5f)),
      ) {
        Text("Close", color = DrexIvoryText)
      }
    }
  }
}

@Composable
private fun DrexLibraryDialog(
  prefs: android.content.SharedPreferences,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var scriptDraft by remember { mutableStateOf("") }
  var scripts by remember {
    mutableStateOf(
      prefs
        .getString(KEY_OFFLINE_LIBRARY, "")
        .orEmpty()
        .split(LIBRARY_SEPARATOR)
        .filter { it.isNotBlank() },
    )
  }

  fun persist(updated: List<String>) {
    scripts = updated
    prefs.edit().putString(KEY_OFFLINE_LIBRARY, updated.joinToString(LIBRARY_SEPARATOR)).apply()
  }

  DrexBaseDialog(title = "Offline Library", icon = Icons.Rounded.LibraryBooks, onDismiss = onDismiss) {
    OutlinedTextField(
      value = scriptDraft,
      onValueChange = { scriptDraft = it },
      label = { Text("Save New Script / Note") },
      placeholder = { Text("Write a script or prompt to store offline...") },
      minLines = 2,
      modifier = Modifier.fillMaxWidth(),
      colors = drexTextFieldColors(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Button(
      onClick = {
        val text = scriptDraft.trim()
        if (text.isNotEmpty()) {
          persist(listOf(text) + scripts)
          scriptDraft = ""
          Toast.makeText(context, "Saved offline", Toast.LENGTH_SHORT).show()
        }
      },
      colors = ButtonDefaults.buttonColors(containerColor = DrexRoyalGold, contentColor = DrexObsidian),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text("Save to Library")
    }
    Spacer(modifier = Modifier.height(14.dp))
    if (scripts.isEmpty()) {
      Text(
        text = "No offline scripts saved yet.",
        color = DrexMutedGold.copy(alpha = 0.75f),
        fontSize = 13.sp,
      )
    } else {
      scripts.forEachIndexed { index, entry ->
        Surface(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
          shape = RoundedCornerShape(12.dp),
          color = DrexCardSurface,
          border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.22f)),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = entry,
              color = DrexIvoryText,
              fontSize = 13.sp,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { copyToClipboard(context, "Drex Script", entry) }) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = DrexRoyalGold, modifier = Modifier.size(18.dp))
            }
            IconButton(
              onClick = {
                persist(scripts.filterIndexed { i, _ -> i != index })
              },
            ) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = DrexCrimsonAccent, modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DrexReTokensDialog(
  prefs: android.content.SharedPreferences,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var sliderValue by remember {
    mutableFloatStateOf(prefs.getInt(KEY_MAX_TOKENS, 1024).coerceIn(256, 2048).toFloat())
  }

  DrexBaseDialog(title = "Re-Tokens & Context", icon = Icons.Rounded.Tune, onDismiss = onDismiss) {
    Text(
      text = "Default Max Tokens: ${sliderValue.roundToInt()}",
      color = DrexRoyalGold,
      fontSize = 16.sp,
      fontWeight = FontWeight.SemiBold,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Adjust output context length between 256 and 2048 tokens.",
      color = DrexMutedGold,
      fontSize = 12.sp,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Slider(
      value = sliderValue,
      onValueChange = { sliderValue = it },
      valueRange = 256f..2048f,
      colors =
        SliderDefaults.colors(
          thumbColor = DrexRoyalGold,
          activeTrackColor = DrexRoyalGold,
          inactiveTrackColor = DrexCardSurface,
        ),
    )
    Spacer(modifier = Modifier.height(12.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = DrexMutedGold)
      }
      Spacer(modifier = Modifier.width(8.dp))
      Button(
        onClick = {
          prefs.edit().putInt(KEY_MAX_TOKENS, sliderValue.roundToInt()).apply()
          Toast.makeText(context, "Max tokens saved: ${sliderValue.roundToInt()}", Toast.LENGTH_SHORT).show()
          onDismiss()
        },
        colors = ButtonDefaults.buttonColors(containerColor = DrexRoyalGold, contentColor = DrexObsidian),
      ) {
        Text("Save")
      }
    }
  }
}

@Composable
private fun DrexAccountDialog(onDismiss: () -> Unit) {
  DrexBaseDialog(title = "Drex Account", icon = Icons.Rounded.Person, onDismiss = onDismiss) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = DrexCardSurface,
      border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Offline Drex Profile", color = DrexRoyalGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("Device Model: ${Build.MODEL}", color = DrexIvoryText, fontSize = 13.sp)
        Text("Status: Private Offline", color = DrexMutedGold, fontSize = 13.sp)
        Text(
          "Your chats, prompts, and preferences remain strictly on this device.",
          color = DrexIvoryText.copy(alpha = 0.78f),
          fontSize = 12.sp,
        )
      }
    }
    Spacer(modifier = Modifier.height(10.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      TextButton(onClick = onDismiss) {
        Text("Close", color = DrexRoyalGold)
      }
    }
  }
}

@Composable
private fun DrexAdminDialog(
  prefs: android.content.SharedPreferences,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var ramSummary by remember { mutableStateOf(readRamSummary(context)) }
  var directChatOnLaunch by remember {
    mutableStateOf(prefs.getBoolean(KEY_DIRECT_CHAT_ON_LAUNCH, true))
  }
  var customPrompt by remember {
    mutableStateOf(prefs.getString(KEY_CUSTOM_SYSTEM_PROMPT, "").orEmpty())
  }
  var cloudApiUrl by remember {
    mutableStateOf(prefs.getString(KEY_CLOUD_API_URL, "").orEmpty())
  }

  DrexBaseDialog(
    title = "Dark Admin Panel",
    icon = Icons.Rounded.Shield,
    borderColor = DrexCrimsonAccent,
    onDismiss = onDismiss,
  ) {
    // Live RAM Monitor
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = DrexCardSurface,
      border = BorderStroke(1.dp, DrexCrimsonAccent.copy(alpha = 0.75f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Memory,
          contentDescription = "RAM",
          tint = DrexRoyalGold,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Live RAM Monitor", color = DrexMutedGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          Text(ramSummary, color = DrexIvoryText, fontSize = 12.sp)
        }
        IconButton(onClick = { ramSummary = readRamSummary(context) }) {
          Icon(Icons.Rounded.Refresh, contentDescription = "Refresh RAM", tint = DrexRoyalGold)
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Direct Chat on Launch Switch
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = DrexCardSurface,
      border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.28f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Direct Chat on Launch", color = DrexIvoryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
          Text("Open AI Chat directly after DREX splash", color = DrexMutedGold, fontSize = 11.sp)
        }
        Switch(
          checked = directChatOnLaunch,
          onCheckedChange = { checked ->
            directChatOnLaunch = checked
            prefs.edit().putBoolean(KEY_DIRECT_CHAT_ON_LAUNCH, checked).apply()
          },
          colors =
            SwitchDefaults.colors(
              checkedThumbColor = DrexObsidian,
              checkedTrackColor = DrexRoyalGold,
              uncheckedThumbColor = DrexMutedGold,
              uncheckedTrackColor = DrexObsidian,
            ),
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Custom Drex System Prompt
    OutlinedTextField(
      value = customPrompt,
      onValueChange = { customPrompt = it },
      label = { Text("Custom Drex System Prompt") },
      placeholder = { Text("You are Drex, a concise luxury offline AI assistant...") },
      minLines = 3,
      modifier = Modifier.fillMaxWidth(),
      colors = drexTextFieldColors(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
      Button(
        onClick = {
          prefs.edit().putString(KEY_CUSTOM_SYSTEM_PROMPT, customPrompt.trim()).apply()
          Toast.makeText(context, "System prompt saved", Toast.LENGTH_SHORT).show()
        },
        colors = ButtonDefaults.buttonColors(containerColor = DrexRoyalGold, contentColor = DrexObsidian),
        modifier = Modifier.weight(1f),
      ) {
        Text("Save Prompt")
      }
      OutlinedButton(
        onClick = {
          customPrompt = ""
          prefs.edit().remove(KEY_CUSTOM_SYSTEM_PROMPT).apply()
          Toast.makeText(context, "System prompt reset", Toast.LENGTH_SHORT).show()
        },
        border = BorderStroke(1.dp, DrexCrimsonAccent),
      ) {
        Text("Reset", color = DrexIvoryText)
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Cloud API URL
    OutlinedTextField(
      value = cloudApiUrl,
      onValueChange = { cloudApiUrl = it },
      label = { Text("Cloud API URL") },
      placeholder = { Text("https://api.example.com/v1/video") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
      colors = drexTextFieldColors(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Button(
      onClick = {
        prefs.edit().putString(KEY_CLOUD_API_URL, cloudApiUrl.trim()).apply()
        Toast.makeText(context, "Cloud API URL saved", Toast.LENGTH_SHORT).show()
      },
      colors = ButtonDefaults.buttonColors(containerColor = DrexRoyalGold, contentColor = DrexObsidian),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text("Save Cloud API URL")
    }
  }
}
