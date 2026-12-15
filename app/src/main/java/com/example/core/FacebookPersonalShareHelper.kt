package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Opens the native Facebook app composer (or Android Share Sheet) pre-loaded with
 * the post image and caption copied to clipboard so users can publish immediately
 * to their Personal Facebook Profile even when Meta Graph API restricts /me/feed.
 */
object FacebookPersonalShareHelper {
    private const val FACEBOOK_PACKAGE = "com.facebook.katana"

    fun shareToPersonalFacebook(
        context: Context,
        fullCaption: String,
        imageUri: Uri? = null,
    ): String {
        val cleaned = fullCaption.trim()
        if (cleaned.isNotBlank()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Bài đăng Trang cá nhân Facebook", cleaned))
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            if (imageUri != null) {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, imageUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
            putExtra(Intent.EXTRA_TEXT, cleaned)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val pm = context.packageManager
        val fbTargeted = Intent(shareIntent).setPackage(FACEBOOK_PACKAGE)
        val hasFacebookApp = fbTargeted.resolveActivity(pm) != null

        return try {
            if (hasFacebookApp) {
                context.startActivity(fbTargeted)
                "Đã sao chép nội dung và mở ứng dụng Facebook để đăng lên Trang cá nhân!"
            } else {
                val chooser = Intent.createChooser(shareIntent, "Đăng lên Trang cá nhân Facebook")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
                "Đã sao chép nội dung và mở trình chia sẻ lên Trang cá nhân Facebook!"
            }
        } catch (_: Exception) {
            "Đã sao chép nội dung bài viết vào bộ nhớ tạm để bạn dán lên Trang cá nhân Facebook."
        }
    }

    /**
     * Launches Meta's official Android Story composer (com.facebook.stories.ADD_TO_STORY)
     * with optional background/interactive media and pre-copied caption text.
     */
    fun shareToFacebookStory(
        context: Context,
        fullCaption: String,
        imageUri: Uri? = null,
    ): String {
        val cleaned = fullCaption.trim()
        if (cleaned.isNotBlank()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Tin (Story) Facebook", cleaned))
        }

        if (imageUri != null) {
            try {
                val storyIntent = Intent("com.facebook.stories.ADD_TO_STORY").apply {
                    setDataAndType(imageUri, "image/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("source_application", context.packageName)
                    putExtra("interactive_asset_uri", imageUri)
                }
                context.grantUriPermission(
                    FACEBOOK_PACKAGE,
                    imageUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                if (storyIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(storyIntent)
                    return "Đã mở trình tạo Tin (Story) Facebook và sao chép nội dung để bạn dán!"
                }
            } catch (_: Exception) {
                // Fall through to standard share sheet
            }
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            if (imageUri != null) {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, imageUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
            putExtra(Intent.EXTRA_TEXT, cleaned)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fbTargeted = Intent(shareIntent).setPackage(FACEBOOK_PACKAGE)
        return try {
            if (fbTargeted.resolveActivity(context.packageManager) != null) {
                context.startActivity(fbTargeted)
                "Đã sao chép nội dung và mở Facebook để bạn đăng lên Tin (Story)!"
            } else {
                val chooser = Intent.createChooser(shareIntent, "Chia sẻ lên Tin (Story) Facebook")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
                "Đã sao chép nội dung để bạn đăng lên Tin (Story) Facebook!"
            }
        } catch (_: Exception) {
            "Đã sao chép nội dung vào bộ nhớ tạm để bạn chia sẻ lên Tin (Story) Facebook."
        }
    }
}
