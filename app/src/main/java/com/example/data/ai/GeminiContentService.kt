package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.DailyReportAiResult
import com.example.model.FacebookPage
import com.example.model.PostAudienceOption
import com.example.model.WeeklySchedulePlanItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Thanh Trì AI model catalog:
 * - ThanhTri Intelligent
 * - ThanhTri AI Pro
 * - ThanhTri AI Master
 * Descriptions strictly describe model capabilities without referencing external providers.
 */
enum class ThanhTriAiModel(
    val id: String,
    val displayName: String,
    val badge: String,
    val description: String,
    val primaryModelName: String,
    val fallbackModelName: String,
    val fallbackThinking: ThinkingLevel,
) {
    THANH_TRI_INTELLIGENT(
        id = "thanh_tri_intelligent",
        displayName = "ThanhTri Intelligent",
        badge = "Tự động",
        description = "Tự động điều phối tối ưu giữa tốc độ phản hồi và độ sâu phân tích nội dung, xử lý linh hoạt bài viết đa kênh và hình ảnh.",
        primaryModelName = "gemini-4-hydrogen",
        fallbackModelName = "gemini-3.5-flash-lite",
        fallbackThinking = ThinkingLevel.MINIMAL,
    ),
    THANH_TRI_AI_PRO(
        id = "thanh_tri_ai_pro",
        displayName = "ThanhTri AI Pro",
        badge = "Chuyên sâu",
        description = "Tối ưu cho bài viết bán hàng, phân tích chỉ số tương tác chuyên sâu, nhận diện hình ảnh và lập kế hoạch nội dung bài bản.",
        primaryModelName = "gemini-4-hydrogen",
        fallbackModelName = "gemini-3.5-flash-lite",
        fallbackThinking = ThinkingLevel.MINIMAL,
    ),
    THANH_TRI_AI_MASTER(
        id = "thanh_tri_ai_master",
        displayName = "ThanhTri AI Master",
        badge = "Sáng tạo",
        description = "Thế mạnh sáng tạo ngôn từ tự nhiên, bắt nhịp xu hướng nhanh, mở đầu thu hút và thúc đẩy tương tác bình luận hiệu quả.",
        primaryModelName = "gemini-3.8-flash",
        fallbackModelName = "gemini-3.5-flash-lite",
        fallbackThinking = ThinkingLevel.MINIMAL,
    );

    companion object {
        fun fromId(raw: String?): ThanhTriAiModel = when (raw) {
            "thanh_tri_4_0", "thanh_tri_ai_promax", "thanh_tri_ai_pro",
            "thanh_tri_ai_deepthink", "thanh_tri_4_pro", "thanh_tri_ai_ultra",
            "thanh_tri_ai_ultra_max" -> THANH_TRI_AI_PRO
            "tuoi_tre_4_0", "thanh_tri_3_5_lite", "thanh_tri_ai_speed",
            "thanh_tri_ai_master" -> THANH_TRI_AI_MASTER
            else -> entries.firstOrNull { it.id == raw } ?: THANH_TRI_INTELLIGENT
        }
    }
}

/**
 * User-selectable reasoning depth (Low, Medium, High) supported across all Thanh Trì AI primary models.
 */
enum class AiThinkingLevel(
    val id: String,
    val label: String,
    val description: String,
    val sdkLevel: ThinkingLevel,
) {
    LOW(
        id = "low",
        label = "Low",
        description = "Xử lý nhanh gọn, giảm độ trễ cho bài viết và cập nhật tức thì",
        sdkLevel = ThinkingLevel.LOW,
    ),
    MEDIUM(
        id = "medium",
        label = "Medium",
        description = "Cân bằng độ sâu lập luận ngữ cảnh và tốc độ phản hồi",
        sdkLevel = ThinkingLevel.MEDIUM,
    ),
    HIGH(
        id = "high",
        label = "High",
        description = "Tư duy phân tích đa tầng chuyên sâu cho chiến dịch và báo cáo phức tạp",
        sdkLevel = ThinkingLevel.HIGH,
    );

    companion object {
        fun fromId(raw: String?): AiThinkingLevel =
            entries.firstOrNull { it.id == raw } ?: LOW
    }
}

class GeminiContentService {

    private val textModelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val weeklyModelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val reportModelCache = ConcurrentHashMap<String, GenerativeModel>()

    private fun thinkingLevelKey(level: ThinkingLevel): String = when (level) {
        ThinkingLevel.MINIMAL -> "MINIMAL"
        ThinkingLevel.LOW -> "LOW"
        ThinkingLevel.MEDIUM -> "MEDIUM"
        ThinkingLevel.HIGH -> "HIGH"
        else -> level.toString()
    }

    private fun getOrCreateTextModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val key = "$modelName:${thinkingLevelKey(level)}"
        return textModelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                systemInstruction = content {
                    text(
                        "Bạn là Thanh Trì AI — chuyên gia Social Media Marketing tiếng Việt quản trị hệ thống Fanpage và Trang cá nhân Facebook. " +
                            "Hãy viết bài tự nhiên, cuốn hút, mở đầu bằng câu hook ấn tượng, bố cục thoáng rõ ràng bằng emoji tinh tế, " +
                            "và kết thúc bằng 3-5 hashtag phù hợp. Không giải thích thừa, trả về trực tiếp nội dung bài đăng."
                    )
                },
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = level
                    }
                }
            )
        }
    }

    private val weeklyScheduleSchema = Schema.obj(
        properties = mapOf(
            "posts" to Schema.array(
                description = "Danh sách bài đăng Facebook được lên lịch cho tuần tới",
                items = Schema.obj(
                    properties = mapOf(
                        "dayIndex" to Schema.integer(description = "Số thứ tự ngày từ 0 (ngày mai) đến 6"),
                        "dayLabel" to Schema.string(description = "Nhãn thứ trong tuần bằng tiếng Việt, ví dụ: Thứ 2, Thứ 3, ..., Chủ Nhật"),
                        "timeHour" to Schema.integer(description = "Giờ đăng vàng từ 7 đến 22"),
                        "timeMinute" to Schema.integer(description = "Phút đăng: 0, 15, 30 hoặc 45"),
                        "title" to Schema.string(description = "Tiêu đề ngắn gọn chủ đề bài viết (tối đa 120 ký tự)"),
                        "content" to Schema.string(description = "Nội dung bài đăng Facebook hoàn chỉnh bằng tiếng Việt"),
                        "hashtags" to Schema.string(description = "Chuỗi 3-5 hashtag cách nhau bằng dấu cách"),
                        "bestReason" to Schema.string(description = "Lý do ngắn gọn chọn khung giờ và góc tiếp cận này")
                    )
                )
            )
        )
    )

    private fun getOrCreateWeeklyModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val key = "$modelName:${thinkingLevelKey(level)}"
        return weeklyModelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = weeklyScheduleSchema
                    maxOutputTokens = 8192
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = level
                    }
                }
            )
        }
    }

    private val dailyReportSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Bản tóm tắt phân tích hiệu suất tương tác hàng ngày bằng tiếng Việt súc tích, chuyên sâu (3-5 câu)"),
            "recommendations" to Schema.array(
                description = "3 đến 5 đề xuất hành động cụ thể bằng tiếng Việt để tăng tương tác ngày mai",
                items = Schema.string()
            )
        )
    )

    private fun getOrCreateReportModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        val key = "$modelName:${thinkingLevelKey(level)}"
        return reportModelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = dailyReportSchema
                    maxOutputTokens = 4096
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = level
                    }
                }
            )
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        selectedModel: ThanhTriAiModel,
        thinkingLevel: AiThinkingLevel,
        modelProvider: (String, ThinkingLevel) -> GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        val primary = modelProvider(selectedModel.primaryModelName, thinkingLevel.sdkLevel)
        val fallback = modelProvider(selectedModel.fallbackModelName, selectedModel.fallbackThinking)

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Thanh Trì AI model (${selectedModel.displayName}/${thinkingLevel.label}) timed out; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Thanh Trì AI model (${selectedModel.displayName}/${thinkingLevel.label}) hit transient error; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Streams a freshly crafted Vietnamese Facebook post (supports optional multimodal image input).
     */
    suspend fun generatePostStream(
        topicPrompt: String,
        targetPageNames: List<String>,
        audience: PostAudienceOption = PostAudienceOption.PUBLIC,
        selectedModel: ThanhTriAiModel = ThanhTriAiModel.THANH_TRI_INTELLIGENT,
        thinkingLevel: AiThinkingLevel = AiThinkingLevel.LOW,
        attachedBitmap: Bitmap? = null,
        onChunk: (String) -> Unit,
    ): String {
        val pagesHint = if (targetPageNames.isNotEmpty()) {
            "Đăng đồng loạt trên các kênh: ${targetPageNames.joinToString(", ")}."
        } else {
            "Đăng trên Fanpage hoặc Trang cá nhân Facebook."
        }

        val instruction = buildString {
            appendLine("Hãy viết 1 bài đăng Facebook hoàn chỉnh bằng tiếng Việt theo yêu cầu sau:")
            appendLine("- Yêu cầu chủ đề: $topicPrompt")
            appendLine("- Ngữ cảnh kênh đăng: $pagesHint")
            appendLine("- Đối tượng xem bài viết: ${audience.label} (${audience.description})")
            if (attachedBitmap != null) {
                appendLine("- Có ảnh đính kèm: hãy quan sát chi tiết hình ảnh và kết nối tự nhiên vào nội dung bài đăng.")
            }
            appendLine("Tự chọn văn phong tự nhiên phù hợp nhất với chủ đề và kết thúc bằng 3-5 hashtag liên quan trên dòng cuối cùng.")
        }

        val inputContent = content {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(instruction)
        }

        return runWithFallback(selectedModel, thinkingLevel, ::getOrCreateTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    /**
     * Generates a complete 7-day structured Facebook content schedule with optimal Vietnam golden hours.
     */
    suspend fun generateWeeklySchedule(
        campaignGoal: String,
        brandNiche: String,
        postsCount: Int,
        pageNames: List<String>,
        upcomingDayLabels: List<String>,
        selectedModel: ThanhTriAiModel = ThanhTriAiModel.THANH_TRI_INTELLIGENT,
        thinkingLevel: AiThinkingLevel = AiThinkingLevel.LOW,
    ): List<WeeklySchedulePlanItem> {
        val count = postsCount.coerceIn(3, 7)
        val pagesText = if (pageNames.isNotEmpty()) pageNames.joinToString(", ") else "Hệ thống Fanpage & Trang cá nhân"
        val dayMapping = upcomingDayLabels.mapIndexed { idx, label -> "dayIndex=$idx -> $label" }.joinToString("; ")

        val prompt = buildString {
            appendLine("Hãy lập kế hoạch và tự viết nội dung cho đúng $count bài đăng Facebook rải đều trong 7 ngày tới.")
            appendLine("- Mục tiêu chiến dịch tuần: $campaignGoal")
            appendLine("- Ngành hàng / Chủ đề trang: $brandNiche")
            appendLine("- Các trang đích: $pagesText")
            appendLine("- Ánh xạ ngày tới (bắt buộc dùng đúng dayIndex và dayLabel tương ứng): $dayMapping")
            appendLine("- Chọn khung giờ vàng tương tác tại Việt Nam (ví dụ 08:30, 11:45, 19:30, 20:15).")
            appendLine("- Mỗi bài có góc tiếp cận tự nhiên khác nhau (chia sẻ giá trị, câu chuyện, hỏi đáp tương tác, ưu đãi/bán hàng, hậu trường, tổng kết).")
            appendLine("Trả về JSON đúng schema yêu cầu.")
        }

        val jsonString = runWithFallback(selectedModel, thinkingLevel, ::getOrCreateWeeklyModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Thanh Trì AI trả về dữ liệu lịch đăng rỗng.")
        }

        val root = JSONObject(jsonString)
        val postsArray = root.getJSONArray("posts")
        val items = mutableListOf<WeeklySchedulePlanItem>()
        for (i in 0 until postsArray.length()) {
            val obj = postsArray.getJSONObject(i)
            val dayIdx = obj.optInt("dayIndex", i % 7).coerceIn(0, 6)
            items.add(
                WeeklySchedulePlanItem(
                    dayIndex = dayIdx,
                    dayLabel = obj.optString("dayLabel", upcomingDayLabels.getOrElse(dayIdx) { "Ngày ${dayIdx + 1}" }).take(40),
                    timeHour = obj.optInt("timeHour", 20).coerceIn(7, 22),
                    timeMinute = obj.optInt("timeMinute", 0).coerceIn(0, 59),
                    title = obj.optString("title", "Bài đăng ngày ${dayIdx + 1}").ifBlank { "Bài đăng ngày ${dayIdx + 1}" }.take(160),
                    content = obj.optString("content", "").trim().take(9000),
                    hashtags = obj.optString("hashtags", "").trim().take(500),
                    bestReason = obj.optString("bestReason", "Khung giờ tương tác cao").take(200),
                )
            )
        }
        return items.filter { it.content.isNotBlank() }
    }

    /**
     * Synthesizes real engagement data across all connected Facebook pages into a daily executive AI report.
     */
    suspend fun generateDailyReportAnalysis(
        dateKey: String,
        pages: List<FacebookPage>,
        selectedModel: ThanhTriAiModel = ThanhTriAiModel.THANH_TRI_INTELLIGENT,
        thinkingLevel: AiThinkingLevel = AiThinkingLevel.LOW,
    ): DailyReportAiResult {
        val totalFollowers = pages.sumOf { it.followersCount }
        val totalReach = pages.sumOf { it.dailyReach }
        val totalInteractions = pages.sumOf { it.totalInteractions }
        val avgRate = if (pages.isNotEmpty()) pages.map { it.engagementRate }.average() else 0.0

        val pageBreakdown = if (pages.isEmpty()) {
            "Chưa có trang Facebook nào được kết nối."
        } else {
            pages.joinToString("\n") { p ->
                "- ${p.name} (${p.category.ifBlank { "Fanpage" }}): ${p.followersCount} người theo dõi, " +
                    "tiếp cận ${p.dailyReach}, tương tác ${p.totalInteractions} " +
                    "(Thích ${p.dailyLikes}, Bình luận ${p.dailyComments}, Chia sẻ ${p.dailyShares}), " +
                    "tỷ lệ tương tác ${"%.2f".format(p.engagementRate)}%"
            }
        }

        val prompt = buildString {
            appendLine("Hãy lập báo cáo phân tích hiệu suất tương tác Facebook ngày $dateKey bằng tiếng Việt:")
            appendLine("Tổng số trang: ${pages.size}")
            appendLine("Tổng người theo dõi: $totalFollowers")
            appendLine("Tổng lượt tiếp cận ước tính: $totalReach")
            appendLine("Tổng tương tác (Thích + Bình luận + Chia sẻ): $totalInteractions")
            appendLine("Tỷ lệ tương tác trung bình: ${"%.2f".format(avgRate)}%")
            appendLine("Chi tiết từng trang:")
            appendLine(pageBreakdown)
            appendLine("Hãy đánh giá trang hoạt động tốt nhất, điểm cần cải thiện, và đưa ra 3-4 khuyến nghị cụ thể cho ngày mai.")
        }

        val jsonString = runWithFallback(selectedModel, thinkingLevel, ::getOrCreateReportModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Thanh Trì AI trả về báo cáo rỗng.")
        }

        val root = JSONObject(jsonString)
        val summary = root.optString("summary", "").trim()
        val recsArray = root.optJSONArray("recommendations")
        val recs = mutableListOf<String>()
        if (recsArray != null) {
            for (i in 0 until minOf(recsArray.length(), 10)) {
                val item = recsArray.optString(i, "").trim()
                if (item.isNotBlank()) recs.add(item)
            }
        }
        return DailyReportAiResult(
            summary = summary.ifBlank { "Đã tổng hợp dữ liệu hiệu suất ngày $dateKey cho ${pages.size} trang Facebook." }.take(6000),
            recommendations = recs.ifEmpty { listOf("Duy trì lịch đăng đều đặn vào khung giờ vàng 19:30 - 21:00.") }
        )
    }

    private companion object {
        const val TAG = "ThanhTriAiService"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
        )
    }
}
