package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.processing.AiEnhancementMode
import com.example.processing.BackgroundTone
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.math.max
import kotlin.math.roundToInt

class AiPhotoEnhancerService {

    private val imageModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )
    }

    suspend fun enhanceImage(
        inputBitmap: Bitmap,
        mode: AiEnhancementMode,
        targetBackground: BackgroundTone = BackgroundTone.PASSPORT_BLUE
    ): Result<Bitmap> {
        val prompt = when (mode) {
            AiEnhancementMode.NID_DEBLUR -> buildString {
                append("Restore and sharpen this blurry ID card or document photo into a high-resolution, ")
                append("crystal-clear studio scan. Remove motion blur, camera shake, glare, and compression noise. ")
                append("Make all printed text, numbers, micro-details, emblem, and portrait face crisp and readable. ")
                append("Strictly preserve the exact original layout, person's likeness, text characters, and numbers without inventing or altering any data.")
            }

            AiEnhancementMode.PORTRAIT_RESTORE -> buildString {
                append("Upscale and restore this low-resolution or blurry portrait photo to crisp studio quality. ")
                append("Sharpen eyes, hair strands, facial features, and clothing texture naturally without artificial smoothing. ")
                append("Balance exposure and skin tones cleanly while strictly preserving the person's exact facial identity and expression.")
            }

            AiEnhancementMode.PASSPORT_BG_CLEAN -> buildString {
                val bgDesc = when (targetBackground) {
                    BackgroundTone.STUDIO_WHITE -> "pure clean studio white (#FFFFFF)"
                    BackgroundTone.PASSPORT_BLUE -> "clean uniform studio passport blue (#1D4ED8)"
                    BackgroundTone.SOFT_GRAY -> "clean soft neutral light gray (#E5E7EB)"
                    BackgroundTone.ORIGINAL -> "clean uniform studio white (#FFFFFF)"
                }
                append("Transform this customer photo into a clean, professional passport studio portrait. ")
                append("Replace the background seamlessly with a $bgDesc backdrop with crisp, natural hair and shoulder edge separation. ")
                append("Provide soft, even front studio lighting, remove harsh background shadows, sharpen facial details, and keep the person's face, pose, and clothing 100% faithful to the original.")
            }
        }
        return runImageEdit(inputBitmap, prompt)
    }

    suspend fun applyStudioBackground(
        inputBitmap: Bitmap,
        backgroundTone: BackgroundTone
    ): Result<Bitmap> {
        if (backgroundTone == BackgroundTone.ORIGINAL) {
            return Result.success(inputBitmap)
        }
        return enhanceImage(
            inputBitmap = inputBitmap,
            mode = AiEnhancementMode.PASSPORT_BG_CLEAN,
            targetBackground = backgroundTone
        )
    }

    private suspend fun runImageEdit(
        inputBitmap: Bitmap,
        instruction: String
    ): Result<Bitmap> {
        val prepared = scaleForAi(inputBitmap, maxDimension = 1280)
        return try {
            val resultBitmap = withTimeout(60_000L) {
                val response = imageModel.generateContent(
                    content {
                        image(prepared)
                        text(instruction)
                    }
                )
                val imagePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                imagePart?.image
            }

            if (resultBitmap != null) {
                Result.success(resultBitmap)
            } else {
                Result.failure(IllegalStateException("The AI model did not return an image. Please try again."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI image enhancement timed out after 60s", e)
            Result.failure(Exception("AI enhancement timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image enhancement failed", e)
            Result.failure(Exception(e.localizedMessage ?: "AI image enhancement failed."))
        }
    }

    private fun scaleForAi(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longest = max(width, height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val newW = (width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private companion object {
        const val TAG = "AiPhotoEnhancer"
    }
}
