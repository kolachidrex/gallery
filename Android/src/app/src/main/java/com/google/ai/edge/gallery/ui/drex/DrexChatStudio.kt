package com.google.ai.edge.gallery.ui.drex

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val DREX_TRAINER_PREFS = "drex_trainer_prefs"
private const val KEY_TRAINED_QA_JSON = "trained_qa_json"
private const val KEY_SYSTEM_PROMPT = "drex_system_prompt"

private const val DEFAULT_DREX_SYSTEM_PROMPT =
  "You are Drex, a luxury Dark Fantasy & Content Creator AI assistant fluent in Roman Urdu and English. Give bold, cinematic, concise answers for reels, hooks, stories, captions, and coding."

private data class DrexTrainingPair(
  val id: Long,
  val question: String,
  val answer: String,
)

private data class DrexChatMessage(
  val id: Long,
  val isUser: Boolean,
  val text: String,
  val sourceTag: String = "",
  val promptForFix: String = "",
)

private fun loadTrainingPairs(prefs: SharedPreferences): List<DrexTrainingPair> {
  val raw = prefs.getString(KEY_TRAINED_QA_JSON, "[]").orEmpty()
  return try {
    val array = JSONArray(raw)
    val list = mutableListOf<DrexTrainingPair>()
    for (i in 0 until array.length()) {
      val obj = array.optJSONObject(i) ?: continue
      val q = obj.optString("question").trim()
      val a = obj.optString("answer").trim()
      if (q.isNotEmpty() && a.isNotEmpty()) {
        list.add(
          DrexTrainingPair(
            id = obj.optLong("id", System.currentTimeMillis() + i),
            question = q,
            answer = a,
          )
        )
      }
    }
    list
  } catch (_: Exception) {
    emptyList()
  }
}

private fun saveTrainingPairs(prefs: SharedPreferences, pairs: List<DrexTrainingPair>) {
  val array = JSONArray()
  pairs.forEach { pair ->
    val obj = JSONObject()
    obj.put("id", pair.id)
    obj.put("question", pair.question)
    obj.put("answer", pair.answer)
    array.put(obj)
  }
  prefs.edit().putString(KEY_TRAINED_QA_JSON, array.toString()).apply()
}

private fun tokenizeForMatch(text: String): Set<String> {
  val stopWords =
    setOf(
      "a", "an", "the", "is", "are", "was", "were", "to", "of", "in", "on", "for", "and", "or",
      "me", "my", "i", "you", "your", "it", "be", "ka", "ki", "ke", "ko", "hai", "hain", "ho",
      "aur", "ya", "mein", "se", "par", "bhi", "kya", "do", "please",
    )
  return text
    .lowercase()
    .replace(Regex("[^a-z0-9\\s]"), " ")
    .split(Regex("\\s+"))
    .filter { it.length >= 2 && it !in stopWords }
    .toSet()
}

private fun findBestTrainedMatch(
  input: String,
  pairs: List<DrexTrainingPair>,
): DrexTrainingPair? {
  if (pairs.isEmpty()) return null
  val normalizedInput = input.trim().lowercase()
  val inputTokens = tokenizeForMatch(normalizedInput)

  var bestPair: DrexTrainingPair? = null
  var bestScore = 0.0

  for (pair in pairs) {
    val normQ = pair.question.trim().lowercase()
    if (normQ == normalizedInput) return pair

    var score = 0.0
    if (normQ.length >= 3 && (normalizedInput.contains(normQ) || normQ.contains(normalizedInput))) {
      score = 0.9
    }

    val qTokens = tokenizeForMatch(normQ)
    if (inputTokens.isNotEmpty() && qTokens.isNotEmpty()) {
      val overlap = inputTokens.intersect(qTokens).size
      if (overlap > 0) {
        val union = inputTokens.union(qTokens).size
        val jaccard = overlap.toDouble() / union.toDouble()
        val coverage = overlap.toDouble() / minOf(inputTokens.size, qTokens.size).toDouble()
        val tokenScore = (jaccard * 0.45) + (coverage * 0.55)
        if (tokenScore > score && (overlap >= 2 || coverage >= 0.65)) {
          score = tokenScore
        }
      }
    }

    if (score > bestScore && score >= 0.45) {
      bestScore = score
      bestPair = pair
    }
  }
  return bestPair
}

private fun buildJsonlDataset(systemPrompt: String, pairs: List<DrexTrainingPair>): String {
  return buildString {
    pairs.forEach { pair ->
      val messages = JSONArray()
      messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
      messages.put(JSONObject().put("role", "user").put("content", pair.question))
      messages.put(JSONObject().put("role", "assistant").put("content", pair.answer))
      append(JSONObject().put("messages", messages).toString())
      append('\n')
    }
  }.trimEnd()
}

private suspend fun callCloudApi(
  apiUrl: String,
  systemPrompt: String,
  trainedPairs: List<DrexTrainingPair>,
  userMessage: String,
): String? =
  withContext(Dispatchers.IO) {
    try {
      val conn = (URL(apiUrl.trim()).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10000
        readTimeout = 20000
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
      }

      val messages = JSONArray()
      messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
      trainedPairs.takeLast(8).forEach { pair ->
        messages.put(JSONObject().put("role", "user").put("content", pair.question))
        messages.put(JSONObject().put("role", "assistant").put("content", pair.answer))
      }
      messages.put(JSONObject().put("role", "user").put("content", userMessage))

      val payload =
        JSONObject()
          .put("messages", messages)
          .put("system", systemPrompt)
          .put("prompt", userMessage)

      conn.outputStream.use { out ->
        out.write(payload.toString().toByteArray(Charsets.UTF_8))
      }

      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val rawResponse =
        stream?.use { BufferedReader(InputStreamReader(it)).readText() }.orEmpty().trim()
      conn.disconnect()

      if (code !in 200..299 || rawResponse.isEmpty()) return@withContext null

      try {
        val json = JSONObject(rawResponse)
        val choices = json.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
          val msg = choices.optJSONObject(0)?.optJSONObject("message")?.optString("content")
          if (!msg.isNullOrBlank()) return@withContext msg.trim()
        }
        val direct =
          json.optString("reply").ifBlank {
            json.optString("response").ifBlank { json.optString("text") }
          }
        if (direct.isNotBlank()) direct.trim() else rawResponse
      } catch (_: Exception) {
        rawResponse
      }
    } catch (_: Exception) {
      null
    }
  }

private fun generateOfflineFallbackReply(userMessage: String): String {
  val lower = userMessage.lowercase()
  return when {
    lower.contains("salam") || lower.contains("hello") || lower.contains("hi") || lower.contains("hey") ->
      "Wa Alaikum Assalam! Main Drex hoon — aapka Dark Fantasy & Content Creator assistant. Mujhe koi bhi hook, script ya custom rule 'Teach / Fix' se sikha dein."
    lower.contains("hook") || lower.contains("reel") || lower.contains("short") ->
      "Dark Fantasy Reel Hook idea:\n\"Andhera sirf roshni ki kami nahi... yeh woh jagah hai jahan sach chhupa hota hai.\"\nAgar aap apna custom style chahte hain to neeche 'Teach / Fix' par tap karke save kar lein."
    lower.contains("caption") || lower.contains("hashtag") ->
      "Luxury Caption: \"Khamoshi mein taqat hoti hai — Royal minds noise nahi banate.\"\n#Drex #DarkLuxury #CreatorMindset #RomanUrdu\nExact tone sikhane ke liye 'Teach / Fix' use karein."
    lower.contains("story") || lower.contains("script") ->
      "Story beat: 1) Mysterious opening line (2s) 2) Rising tension visual (5s) 3) Bold twist/quote (3s) 4) Clean outro.\nApni pasand ka script format mujhe 'Teach / Fix' se sikha dein!"
    else ->
      "Mujhe is sawal ka exact trained jawab abhi nahi mila. Neeche 'Teach / Fix' par tap karein aur sahi jawab save kar dein — agli baar main foran wahi offline reply doonga."
  }
}

@Composable
private fun drexTextFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DrexRoyalGold,
    unfocusedBorderColor = DrexMutedGold.copy(alpha = 0.45f),
    focusedTextColor = DrexIvoryText,
    unfocusedTextColor = DrexIvoryText,
    focusedLabelColor = DrexRoyalGold,
    unfocusedLabelColor = DrexMutedGold,
    cursorColor = DrexRoyalGold,
    focusedContainerColor = DrexCardSurface,
    unfocusedContainerColor = DrexCardSurface,
  )

@Composable
fun DrexTrainableChatDialog(onDismiss: () -> Unit) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val trainerPrefs = remember {
    context.getSharedPreferences(DREX_TRAINER_PREFS, Context.MODE_PRIVATE)
  }
  val adminPrefs = remember {
    context.getSharedPreferences(DREX_ADMIN_PREFS, Context.MODE_PRIVATE)
  }

  var selectedTab by remember { mutableIntStateOf(0) }
  var systemPrompt by remember {
    mutableStateOf(
      trainerPrefs
        .getString(KEY_SYSTEM_PROMPT, "")
        .orEmpty()
        .ifBlank {
          adminPrefs
            .getString(KEY_CUSTOM_SYSTEM_PROMPT, "")
            .orEmpty()
            .ifBlank { DEFAULT_DREX_SYSTEM_PROMPT }
        }
    )
  }

  val trainedPairs = remember {
    mutableStateListOf<DrexTrainingPair>().apply { addAll(loadTrainingPairs(trainerPrefs)) }
  }

  val messages = remember {
    mutableStateListOf(
      DrexChatMessage(
        id = 1L,
        isUser = false,
        text =
          "Assalam-o-Alaikum! Main Drex Chat Studio hoon. Pehle main aapke saved trained answers offline check karta hoon. Koi bhi jawab improve karne ke liye neeche 'Teach / Fix' par tap karein.",
        sourceTag = "OFFLINE BRAIN",
      )
    )
  }

  var chatInput by remember { mutableStateOf("") }
  var isReplying by remember { mutableStateOf(false) }
  var teachingMessage by remember { mutableStateOf<DrexChatMessage?>(null) }

  var trainQuestion by remember { mutableStateOf("") }
  var trainAnswer by remember { mutableStateOf("") }

  fun upsertTraining(question: String, answer: String): Boolean {
    val q = question.trim()
    val a = answer.trim()
    if (q.isEmpty() || a.isEmpty()) return false
    val existingIndex = trainedPairs.indexOfFirst { it.question.equals(q, ignoreCase = true) }
    val newPair = DrexTrainingPair(id = System.currentTimeMillis(), question = q, answer = a)
    if (existingIndex >= 0) {
      trainedPairs[existingIndex] = newPair
    } else {
      trainedPairs.add(0, newPair)
    }
    saveTrainingPairs(trainerPrefs, trainedPairs)
    return true
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      color = DrexObsidian,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(DrexObsidian, DrexActivePill.copy(alpha = 0.25f), DrexObsidian)
              )
            )
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = CircleShape,
            color = DrexActivePill,
            border = BorderStroke(1.dp, DrexRoyalGold),
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = DrexRoyalGold,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Drex Chat Studio",
              color = DrexIvoryText,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${trainedPairs.size} trained rule(s) • Offline ready",
              color = DrexMutedGold,
              fontSize = 11.sp,
              maxLines = 1,
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close",
              tint = DrexRoyalGold,
            )
          }
        }

        // Two Tabs: "Drex Chat" & "Train Drex"
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          listOf(
            "Drex Chat" to Icons.Rounded.Chat,
            "Train Drex" to Icons.Rounded.Tune,
          ).forEachIndexed { index, (label, icon) ->
            val selected = selectedTab == index
            Surface(
              onClick = { selectedTab = index },
              modifier = Modifier.weight(1f).height(42.dp),
              shape = RoundedCornerShape(12.dp),
              color = if (selected) DrexActivePill else DrexCardSurface,
              border =
                BorderStroke(
                  width = if (selected) 1.5.dp else 1.dp,
                  color = if (selected) DrexRoyalGold else DrexMutedGold.copy(alpha = 0.25f),
                ),
            ) {
              Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = label,
                  tint = if (selected) DrexRoyalGold else DrexMutedGold,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = label,
                  color = if (selected) DrexRoyalGold else DrexIvoryText.copy(alpha = 0.78f),
                  fontSize = 13.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = DrexRoyalGold.copy(alpha = 0.18f), thickness = 1.dp)

        if (selectedTab == 0) {
          // TAB 1: Drex Chat
          val listState = rememberLazyListState()
          LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) {
              listState.animateScrollToItem(messages.size - 1)
            }
          }

          LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            itemsIndexed(messages, key = { _, msg -> msg.id }) { _, msg ->
              Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start,
              ) {
                Surface(
                  shape =
                    RoundedCornerShape(
                      topStart = 16.dp,
                      topEnd = 16.dp,
                      bottomStart = if (msg.isUser) 16.dp else 4.dp,
                      bottomEnd = if (msg.isUser) 4.dp else 16.dp,
                    ),
                  color = if (msg.isUser) DrexRoyalGold else DrexCardSurface,
                  border =
                    if (msg.isUser) null
                    else BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.35f)),
                  modifier = Modifier.widthIn(max = 310.dp),
                ) {
                  Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                    if (!msg.isUser && msg.sourceTag.isNotBlank()) {
                      Text(
                        text = msg.sourceTag,
                        color = DrexRoyalGold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                      )
                      Spacer(modifier = Modifier.height(3.dp))
                    }
                    Text(
                      text = msg.text,
                      color = if (msg.isUser) DrexObsidian else DrexIvoryText,
                      fontSize = 14.sp,
                      lineHeight = 20.sp,
                    )
                  }
                }

                if (!msg.isUser) {
                  Spacer(modifier = Modifier.height(4.dp))
                  Surface(
                    onClick = { teachingMessage = msg },
                    shape = RoundedCornerShape(10.dp),
                    color = DrexActivePill,
                    border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.45f)),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Teach / Fix",
                        tint = DrexRoyalGold,
                        modifier = Modifier.size(12.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = "Teach / Fix",
                        color = DrexRoyalGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                }
              }
            }

            if (isReplying) {
              item {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                ) {
                  CircularProgressIndicator(
                    color = DrexRoyalGold,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Drex soch raha hai...",
                    color = DrexMutedGold,
                    fontSize = 12.sp,
                  )
                }
              }
            }
          }

          HorizontalDivider(color = DrexRoyalGold.copy(alpha = 0.18f), thickness = 1.dp)

          // Input Bar
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = chatInput,
              onValueChange = { chatInput = it },
              placeholder = {
                Text(
                  text = "Drex se kuch poochein...",
                  color = DrexMutedGold.copy(alpha = 0.7f),
                  fontSize = 14.sp,
                )
              },
              modifier = Modifier.weight(1f),
              maxLines = 3,
              shape = RoundedCornerShape(16.dp),
              colors = drexTextFieldColors(),
            )
            Surface(
              onClick = {
                val prompt = chatInput.trim()
                if (prompt.isEmpty() || isReplying) return@Surface
                chatInput = ""
                val userMsgId = System.currentTimeMillis()
                messages.add(
                  DrexChatMessage(id = userMsgId, isUser = true, text = prompt)
                )

                val matched = findBestTrainedMatch(prompt, trainedPairs)
                if (matched != null) {
                  messages.add(
                    DrexChatMessage(
                      id = userMsgId + 1,
                      isUser = false,
                      text = matched.answer,
                      sourceTag = "TRAINED • OFFLINE",
                      promptForFix = prompt,
                    )
                  )
                } else {
                  val apiUrl = adminPrefs.getString(KEY_CLOUD_API_URL, "").orEmpty().trim()
                  if (apiUrl.startsWith("http://") || apiUrl.startsWith("https://")) {
                    isReplying = true
                    scope.launch {
                      val cloudReply =
                        callCloudApi(
                          apiUrl = apiUrl,
                          systemPrompt = systemPrompt,
                          trainedPairs = trainedPairs.toList(),
                          userMessage = prompt,
                        )
                      isReplying = false
                      if (!cloudReply.isNullOrBlank()) {
                        messages.add(
                          DrexChatMessage(
                            id = System.currentTimeMillis(),
                            isUser = false,
                            text = cloudReply,
                            sourceTag = "CLOUD API",
                            promptForFix = prompt,
                          )
                        )
                      } else {
                        messages.add(
                          DrexChatMessage(
                            id = System.currentTimeMillis(),
                            isUser = false,
                            text = generateOfflineFallbackReply(prompt),
                            sourceTag = "OFFLINE FALLBACK",
                            promptForFix = prompt,
                          )
                        )
                      }
                    }
                  } else {
                    messages.add(
                      DrexChatMessage(
                        id = userMsgId + 1,
                        isUser = false,
                        text = generateOfflineFallbackReply(prompt),
                        sourceTag = "OFFLINE BRAIN",
                        promptForFix = prompt,
                      )
                    )
                  }
                }
              },
              shape = CircleShape,
              color = DrexRoyalGold,
              modifier = Modifier.size(48.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Send,
                  contentDescription = "Send",
                  tint = DrexObsidian,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        } else {
          // TAB 2: Train Drex
          Column(
            modifier =
              Modifier.weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Card 1: Teach Q&A / Rule
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = DrexCardSurface,
              border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = "TEACH Q&A / RULE",
                  color = DrexRoyalGold,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.5.sp,
                )
                OutlinedTextField(
                  value = trainQuestion,
                  onValueChange = { trainQuestion = it },
                  label = { Text("Input / Question") },
                  modifier = Modifier.fillMaxWidth(),
                  maxLines = 3,
                  shape = RoundedCornerShape(12.dp),
                  colors = drexTextFieldColors(),
                )
                OutlinedTextField(
                  value = trainAnswer,
                  onValueChange = { trainAnswer = it },
                  label = { Text("Drex Reply / Fact") },
                  modifier = Modifier.fillMaxWidth(),
                  minLines = 2,
                  maxLines = 5,
                  shape = RoundedCornerShape(12.dp),
                  colors = drexTextFieldColors(),
                )
                Button(
                  onClick = {
                    if (upsertTraining(trainQuestion, trainAnswer)) {
                      trainQuestion = ""
                      trainAnswer = ""
                      Toast.makeText(
                        context,
                        "Training saved! Drex ne seekh liya.",
                        Toast.LENGTH_SHORT,
                      ).show()
                    } else {
                      Toast.makeText(
                        context,
                        "Dono fields fill karein.",
                        Toast.LENGTH_SHORT,
                      ).show()
                    }
                  },
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = DrexRoyalGold,
                      contentColor = DrexObsidian,
                    ),
                ) {
                  Text(text = "Save Training", fontWeight = FontWeight.Bold)
                }
              }
            }

            // Card 2: Drex Brain / Persona Rules
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = DrexCardSurface,
              border = BorderStroke(1.dp, DrexMutedGold.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = "DREX BRAIN / PERSONA RULES",
                  color = DrexRoyalGold,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.5.sp,
                )
                OutlinedTextField(
                  value = systemPrompt,
                  onValueChange = { systemPrompt = it },
                  label = { Text("Custom System Prompt") },
                  modifier = Modifier.fillMaxWidth(),
                  minLines = 3,
                  maxLines = 6,
                  shape = RoundedCornerShape(12.dp),
                  colors = drexTextFieldColors(),
                )
                OutlinedButton(
                  onClick = {
                    val trimmed = systemPrompt.trim().ifBlank { DEFAULT_DREX_SYSTEM_PROMPT }
                    systemPrompt = trimmed
                    trainerPrefs.edit().putString(KEY_SYSTEM_PROMPT, trimmed).apply()
                    Toast.makeText(context, "Persona rule saved", Toast.LENGTH_SHORT).show()
                  },
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, DrexRoyalGold),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = DrexRoyalGold),
                ) {
                  Text(text = "Save Persona Rules", fontWeight = FontWeight.SemiBold)
                }
              }
            }

            // Copy JSONL Dataset Button
            OutlinedButton(
              onClick = {
                if (trainedPairs.isEmpty()) {
                  Toast.makeText(
                    context,
                    "Pehle kam az kam 1 Q&A rule save karein.",
                    Toast.LENGTH_SHORT,
                  ).show()
                  return@OutlinedButton
                }
                val jsonl = buildJsonlDataset(systemPrompt, trainedPairs)
                val clipboard =
                  context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("drex_training_jsonl", jsonl))
                Toast.makeText(
                  context,
                  "JSONL dataset clipboard par copy ho gaya (${trainedPairs.size} rows)",
                  Toast.LENGTH_SHORT,
                ).show()
              },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, DrexRoyalGold),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor = DrexActivePill,
                  contentColor = DrexRoyalGold,
                ),
            ) {
              Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy JSONL",
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = "Copy JSONL Dataset", fontWeight = FontWeight.Bold)
            }

            // Card 3: Saved Training List
            Text(
              text = "SAVED TRAINING (${trainedPairs.size})",
              color = DrexMutedGold,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 1.5.sp,
              modifier = Modifier.padding(top = 4.dp),
            )

            if (trainedPairs.isEmpty()) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = DrexCardSurface,
                border = BorderStroke(1.dp, DrexMutedGold.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Abhi koi Q&A pair save nahi hua. Upar 'Teach Q&A / Rule' se pehla rule add karein.",
                  color = DrexIvoryText.copy(alpha = 0.7f),
                  fontSize = 13.sp,
                  modifier = Modifier.padding(14.dp),
                )
              }
            } else {
              trainedPairs.forEach { pair ->
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = DrexCardSurface,
                  border = BorderStroke(1.dp, DrexRoyalGold.copy(alpha = 0.28f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Q: ${pair.question}",
                        color = DrexRoyalGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Spacer(modifier = Modifier.height(4.dp))
                      Text(
                        text = "A: ${pair.answer}",
                        color = DrexIvoryText,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                      )
                    }
                    IconButton(
                      onClick = {
                        trainedPairs.removeAll { it.id == pair.id }
                        saveTrainingPairs(trainerPrefs, trainedPairs)
                        Toast.makeText(context, "Rule deleted", Toast.LENGTH_SHORT).show()
                      }
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete",
                        tint = DrexCrimsonAccent,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(20.dp))
          }
        }
      }
    }
  }

  // Inline Teach / Fix Dialog
  teachingMessage?.let { targetMsg ->
    var fixQuestion by remember(targetMsg.id) { mutableStateOf(targetMsg.promptForFix) }
    var fixAnswer by remember(targetMsg.id) { mutableStateOf(targetMsg.text) }

    Dialog(onDismissRequest = { teachingMessage = null }) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = DrexObsidian,
        border = BorderStroke(1.5.dp, DrexRoyalGold),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Teach / Fix Drex Reply",
            color = DrexRoyalGold,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
          )
          OutlinedTextField(
            value = fixQuestion,
            onValueChange = { fixQuestion = it },
            label = { Text("User Question / Trigger") },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3,
            shape = RoundedCornerShape(12.dp),
            colors = drexTextFieldColors(),
          )
          OutlinedTextField(
            value = fixAnswer,
            onValueChange = { fixAnswer = it },
            label = { Text("Correct Drex Reply") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(12.dp),
            colors = drexTextFieldColors(),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
          ) {
            TextButton(onClick = { teachingMessage = null }) {
              Text("Cancel", color = DrexMutedGold)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
              onClick = {
                if (upsertTraining(fixQuestion, fixAnswer)) {
                  val idx = messages.indexOfFirst { it.id == targetMsg.id }
                  if (idx >= 0) {
                    messages[idx] =
                      messages[idx].copy(
                        text = fixAnswer.trim(),
                        sourceTag = "LEARNED • OFFLINE",
                        promptForFix = fixQuestion.trim(),
                      )
                  }
                  Toast.makeText(
                    context,
                    "Drex ne naya jawab seekh liya!",
                    Toast.LENGTH_SHORT,
                  ).show()
                  teachingMessage = null
                } else {
                  Toast.makeText(
                    context,
                    "Question aur reply dono likhein.",
                    Toast.LENGTH_SHORT,
                  ).show()
                }
              },
              shape = RoundedCornerShape(10.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = DrexRoyalGold,
                  contentColor = DrexObsidian,
                ),
            ) {
              Text("Save Fix", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}
