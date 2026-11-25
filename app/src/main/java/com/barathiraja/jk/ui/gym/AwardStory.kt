package com.barathiraja.jk.ui.gym

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Base64
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.barathiraja.jk.BuildConfig
import com.barathiraja.jk.R
import com.barathiraja.jk.ui.GymViewModel
import com.barathiraja.jk.ui.Strings
import com.barathiraja.jk.ui.components.PlainButton
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What goes on an award story: the gym, the award, who won it and the gift (blank for none). */
data class AwardStory(
    val gymName: String,
    val gymLogo: String?,
    val emoji: String,
    val title: String,
    val personName: String,
    val personPhoto: String?,
    val reward: String,
    val month: String,
)

/** The gym's logo: picked by the owner, kept small enough to live on the gym's record as base64 text. */
object GymLogo {
    private const val MAX_SIDE = 320
    /** Firestore rules allow 200,000 characters; this leaves room to spare. */
    private const val MAX_CHARS = 150_000

    /** Reads the picked image, scales it down and encodes it; null if it can't be read. Keeps transparency (WebP). */
    suspend fun encode(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // Reads only the size (decodeStream returns null here by design).
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@withContext null
        val scale = MAX_SIDE.toFloat() / maxOf(raw.width, raw.height)
        val bmp = if (scale < 1f) Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true) else raw
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        listOf(90, 75, 55, 35).firstNotNullOfOrNull { q ->
            val out = ByteArrayOutputStream()
            bmp.compress(format, q, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP).takeIf { it.length <= MAX_CHARS }
        }
    }

    fun decode(logo: String?): Bitmap? = logo?.let {
        runCatching { Base64.decode(it, Base64.DEFAULT).let { b -> BitmapFactory.decodeByteArray(b, 0, b.size) } }.getOrNull()
    }
}

/** "Share to Instagram story" for an award the viewer won; [story] is built when tapped, so it has the latest logo. */
@Composable
internal fun ShareStoryButton(gvm: GymViewModel, modifier: Modifier = Modifier, story: () -> AwardStory) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var making by remember { mutableStateOf(false) }
    PlainButton(stringResource(if (making) R.string.making_your_story else R.string.share_to_instagram_story), {
        if (!making) {
            making = true
            scope.launch {
                try {
                    shareAwardStory(context, story())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    gvm.showMessage(Strings.get(R.string.couldn_t_make_the_story))
                } finally {
                    making = false
                }
            }
        }
    }, modifier, Icons.Outlined.Share)
}

private const val W = 1080
private const val H = 1920
private const val INSTAGRAM = "com.instagram.android"
private const val ADD_TO_STORY = "com.instagram.share.ADD_TO_STORY"

private val INK = 0xFF0A0A0A.toInt()
private val YELLOW = 0xFFFFC629.toInt()
private val RED = 0xFFD7141E.toInt()
private val WHITE = 0xFFFFFFFF.toInt()
private val MUTED = 0xFFB5B5B0.toInt()

/**
 * Draws [story] as a 1080×1920 story image and opens Instagram's story editor with it. Instagram's direct story
 * entry needs a Facebook App ID (FACEBOOK_APP_ID in local.properties); without one, or on an Instagram that doesn't
 * take it, Instagram's own share screen opens (Story is one of its choices), and without Instagram the system's.
 */
suspend fun shareAwardStory(context: Context, story: AwardStory) {
    val photo = story.personPhoto?.let { loadBitmap(context, it) }
    val uri = withContext(Dispatchers.IO) {
        val bmp = drawStory(context, story, photo)
        // A new name each time: Instagram caches by address, so reusing one name would post the previous story.
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "award_story_${System.currentTimeMillis()}.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
    openInstagram(context, uri)
}

private fun openInstagram(context: Context, uri: Uri) {
    val appId = BuildConfig.FACEBOOK_APP_ID
    if (appId.isNotBlank()) {
        context.grantUriPermission(INSTAGRAM, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val story = Intent(ADD_TO_STORY).setDataAndType(uri, "image/png")
            .putExtra("source_application", appId)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(story) }.isSuccess) return
    }
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(Intent(send).setPackage(INSTAGRAM))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private suspend fun loadBitmap(context: Context, url: String): Bitmap? = runCatching {
    val request = ImageRequest.Builder(context).data(url).allowHardware(false).build()
    (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
}.getOrNull()

private fun font(context: Context, weight: Int): Typeface {
    val base = ResourcesCompat.getFont(context, R.font.plex_sans) ?: Typeface.SANS_SERIF
    return if (Build.VERSION.SDK_INT >= 28) Typeface.create(base, weight, false)
    else Typeface.create(base, if (weight >= 600) Typeface.BOLD else Typeface.NORMAL)
}

/**
 * The story as a bold poster: the gym across the top, the month and the award title huge on the left with a yellow
 * rule, the winner's photo large on a red slash, their name, and a full-width yellow strip with the reward.
 * Everything below the title is laid out in the space that's left, so a long title never pushes the strip off.
 */
private fun drawStory(context: Context, s: AwardStory, photo: Bitmap?): Bitmap {
    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val semi = font(context, 600)
    val bold = font(context, 700)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val left = 80f

    c.drawColor(INK)

    // The gym: logo in a white disc, then its name.
    val logo = GymLogo.decode(s.gymLogo)
    val logoR = 48f
    val logoCx = left + logoR
    val logoCy = 150f
    fill.color = WHITE
    c.drawCircle(logoCx, logoCy, logoR, fill)
    if (logo != null) drawFitted(c, logo, logoCx, logoCy, logoR - 4f)
    else c.drawText(s.gymName.trim().take(1).uppercase().ifBlank { "J" }, logoCx, logoCy + 18f,
        text(bold, 52f, INK).apply { textAlign = Paint.Align.CENTER })
    val gymP = text(bold, 34f, WHITE).apply { letterSpacing = 0.12f }
    val gymName = TextUtils.ellipsize(s.gymName.uppercase(), gymP, W - left * 2 - logoR * 2 - 28f, TextUtils.TruncateAt.END).toString()
    c.drawText(gymName, left + logoR * 2 + 28f, logoCy - (gymP.ascent() + gymP.descent()) / 2, gymP)

    // The month in yellow, then the award title as big as fits in three lines.
    var y = 300f
    val monthP = text(semi, 40f, YELLOW).apply { letterSpacing = 0.2f }
    c.drawText(s.month.uppercase(), left, y + 40f, monthP)
    y += 76f
    val title = s.title.uppercase()
    var size = 150f
    var titleLayout = leftLayout(title, text(bold, size, WHITE), (W - left * 2).toInt(), 3)
    while (size > 84f && (titleLayout.lineCount > 3 || (0 until titleLayout.lineCount).any { titleLayout.getEllipsisCount(it) > 0 })) {
        size -= 8f
        titleLayout = leftLayout(title, text(bold, size, WHITE), (W - left * 2).toInt(), 3)
    }
    c.save(); c.translate(left, y); titleLayout.draw(c); c.restore()
    y += titleLayout.height + 28f
    fill.color = YELLOW
    c.drawRect(left, y, left + 180f, y + 14f, fill)
    y += 14f

    // The reward strip's height first, so the photo and name can sit in what's left between.
    val hasReward = s.reward.isNotBlank()
    val labelP = text(bold, 32f, INK).apply { letterSpacing = 0.18f }
    val gift = leftLayout(if (hasReward) s.reward else Strings.get(R.string.story_well_earned), text(bold, 60f, INK), (W - left * 2).toInt(), 2)
    val stripH = 64f + 40f + 20f + gift.height + 64f
    val stripTop = H - 150f - stripH

    // Photo and name, centred in the gap: a red slash behind, a yellow ring, the photo (or initial) inside.
    val nameP = text(bold, 68f, WHITE)
    val gapTop = y + 40f
    val gapBottom = stripTop - 40f
    val nameH = 68f * 1.3f
    val r = ((gapBottom - gapTop - nameH - 40f) / 2f).coerceIn(120f, 230f)
    val cy = gapTop + (gapBottom - gapTop - nameH - 40f) / 2f
    val cx = W / 2f
    fill.color = RED
    c.save(); c.rotate(-12f, cx, cy)
    c.drawRect(-200f, cy - r * 0.55f, W + 200f, cy + r * 0.55f, fill)
    c.restore()
    fill.color = YELLOW
    c.drawCircle(cx, cy, r + 14f, fill)
    if (photo != null) drawFitted(c, photo, cx, cy, r, crop = true)
    else {
        fill.color = INK
        c.drawCircle(cx, cy, r, fill)
        c.drawText(s.personName.trim().take(1).uppercase(), cx, cy + r * 0.32f, text(bold, r * 0.9f, YELLOW).apply { textAlign = Paint.Align.CENTER })
    }
    val name = TextUtils.ellipsize(s.personName, nameP, W - left * 2, TextUtils.TruncateAt.END).toString()
    c.drawText(name, cx, cy + r + 40f + 68f, nameP.apply { textAlign = Paint.Align.CENTER })

    // The reward: a full-width yellow strip, label and gift left-aligned.
    fill.color = YELLOW
    c.drawRect(0f, stripTop, W.toFloat(), stripTop + stripH, fill)
    c.drawText(Strings.get(if (hasReward) R.string.story_reward else R.string.story_congrats).uppercase(), left, stripTop + 64f + 32f, labelP)
    c.save(); c.translate(left, stripTop + 64f + 40f + 20f); gift.draw(c); c.restore()

    // The gym as a hashtag at the foot, ready to tag on Instagram.
    val tag = "#" + s.gymName.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) }
    if (tag.length > 1) c.drawText(tag, W / 2f, H - 70f, text(semi, 32f, MUTED).apply { textAlign = Paint.Align.CENTER })
    return bmp
}

private fun leftLayout(s: String, p: TextPaint, width: Int, maxLines: Int): StaticLayout =
    StaticLayout.Builder.obtain(s, 0, s.length, p, width).setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, 0.95f).setIncludePad(false).setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).build()

private fun text(tf: Typeface, size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = tf; textSize = size; this.color = color
    // IBM Plex is one variable font: its weight has to be set on the paint, or bold draws as regular.
    if (Build.VERSION.SDK_INT >= 28) fontVariationSettings = "'wght' ${tf.weight}"
}

/** Draws [b] in a circle of radius [r] at ([x], [y]): cropped to fill it, or fitted inside it (logos keep their edges). */
private fun drawFitted(c: Canvas, b: Bitmap, x: Float, y: Float, r: Float, crop: Boolean = false) {
    val side = r * 2
    val scale = if (crop) side / minOf(b.width, b.height) else side * 0.82f / maxOf(b.width, b.height)
    val w = b.width * scale
    val h = b.height * scale
    if (crop) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        p.shader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(android.graphics.Matrix().apply { setScale(scale, scale); postTranslate(x - w / 2, y - h / 2) })
        }
        c.drawCircle(x, y, r, p)
    } else {
        c.drawBitmap(b, null, RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2), Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
