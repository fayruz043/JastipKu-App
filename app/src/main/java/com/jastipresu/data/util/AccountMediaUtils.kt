package com.jastipresu.data.util

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.jastipresu.R
import com.jastipresu.data.preferences.AppLocaleManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

class MediaUploadException(
    message: String,
    val storageErrorCode: Int? = null,
    val httpStatusCode: Int? = null,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Pure domain/account helper utilities for IDR formatting, fee validation,
 * and image upload validation/compression.
 */
object AccountMediaUtils {

    val ALLOWED_IMAGE_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif"
    )

    const val MAX_RAW_UPLOAD_BYTES = 10L * 1024L * 1024L // 10 MB safety ceiling
    const val MAX_PROFILE_COMPRESSED_BYTES = 1536 * 1024 // 1.5 MB
    const val MAX_QRIS_COMPRESSED_BYTES = 2 * 1024 * 1024 // 2 MB
    const val MAX_CHAT_IMAGE_COMPRESSED_BYTES = 2 * 1024 * 1024 // 2 MB
    const val CHAT_IMAGE_MAX_DIMENSION_PX = 1280
    const val MAX_JASTIP_FEE_IDR = 500_000L

    const val CLOUDINARY_CLOUD_NAME = "eus77ztk"
    const val CLOUDINARY_UPLOAD_PRESET = "jastipu_demo_upload"

    fun resolveFirebaseStorage(auth: FirebaseAuth): FirebaseStorage {
        val app = runCatching { auth.app }.getOrNull()
        val bucket = app?.options?.storageBucket?.trim()?.removePrefix("gs://")
        val instance = when {
            app != null && !bucket.isNullOrBlank() -> FirebaseStorage.getInstance(app, "gs://$bucket")
            app != null -> FirebaseStorage.getInstance(app)
            else -> FirebaseStorage.getInstance()
        }
        runCatching {
            instance.maxUploadRetryTimeMillis = 30_000L
            instance.maxDownloadRetryTimeMillis = 20_000L
            instance.maxOperationRetryTimeMillis = 20_000L
        }
        return instance
    }

    fun formatRupiah(
        amount: Long,
        locale: Locale = com.jastipresu.data.preferences.AppLocaleManager.currentFormattingLocale(),
    ): String {
        return LocaleFormatUtils.formatIdr(amount = amount, locale = locale)
    }

    /**
     * Parses a Rupiah string such as "Rp 5.000", "Rp 10.000 / item", or "15000" to a non-negative Long.
     */
    fun parseRupiahAmount(raw: String?, defaultFallback: Long = 5000L): Long {
        if (raw.isNullOrBlank()) return defaultFallback
        val digitsOnly = raw.filter { it.isDigit() }
        return digitsOnly.toLongOrNull() ?: defaultFallback
    }

    private fun localizeMediaTag(tagLabel: String): String {
        return when (tagLabel.trim().lowercase(Locale.ROOT)) {
            "foto profil", "profile photo" -> AppLocaleManager.getString(R.string.media_tag_profile_photo, "foto profil")
            "kode qris", "qris", "qris code" -> AppLocaleManager.getString(R.string.media_tag_qris_code, "kode QRIS")
            "foto chat", "chat photo" -> AppLocaleManager.getString(R.string.media_tag_chat_photo, "foto chat")
            else -> tagLabel
        }
    }

    fun validateJastipFeeInput(rawInput: String): Result<Long> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.fee_err_empty, "Biaya jastip tidak boleh kosong.")
                )
            )
        }
        if (trimmed.startsWith("-")) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.fee_err_negative, "Biaya jastip tidak boleh bernilai negatif.")
                )
            )
        }
        val digits = trimmed.filter { it.isDigit() }
        val amount = digits.toLongOrNull()
            ?: return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.fee_err_invalid, "Masukkan nominal biaya jastip yang valid.")
                )
            )
        if (amount < 0L) {
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.fee_err_min, "Biaya jastip harus Rp 0 atau lebih.")
                )
            )
        }
        if (amount > MAX_JASTIP_FEE_IDR) {
            val formattedMax = formatRupiah(MAX_JASTIP_FEE_IDR)
            return Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.fee_err_max, "Biaya jastip maksimal %1\$s.", formattedMax)
                )
            )
        }
        return Result.success(amount)
    }

    fun validateImageMimeType(mimeType: String?): Boolean {
        if (mimeType.isNullOrBlank()) return false
        return mimeType.trim().lowercase(Locale.ROOT) in ALLOWED_IMAGE_MIME_TYPES
    }

    fun validateImageSize(byteCount: Long, maxBytes: Long): Boolean {
        return byteCount in 1L..maxBytes
    }

    /**
     * Verifies binary magic headers for JPEG, PNG, WEBP, or HEIC/HEIF so invalid payloads
     * cannot be uploaded with spoofed metadata.
     */
    fun validateImageMagicBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isJpeg = (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte())
        val isPng = (bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte())
        val isWebp = (bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() && bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte())
        val isFtyp = (bytes[4] == 'f'.code.toByte() && bytes[5] == 't'.code.toByte() && bytes[6] == 'y'.code.toByte() && bytes[7] == 'p'.code.toByte())
        return isJpeg || isPng || isWebp || isFtyp
    }

    fun formatStorageException(
        error: StorageException,
        targetLabel: String,
        stage: String? = null,
        bucket: String? = null,
        objectPath: String? = null
    ): MediaUploadException {
        val localizedTarget = localizeMediaTag(targetLabel)
        val code = error.errorCode
        val http = error.httpResultCode
        val codeTag = if (http > 0) "StorageException errorCode=$code, HTTP $http" else "StorageException errorCode=$code"
        val bucketDesc = bucket?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        val pathDesc = objectPath?.takeIf { it.isNotBlank() }?.let { ", path=$it" } ?: ""
        val codeWithPath = "$codeTag$pathDesc"
        val message = when (code) {
            StorageException.ERROR_NOT_AUTHORIZED ->
                AppLocaleManager.getString(
                    R.string.storage_err_not_authorized,
                    "Akses upload %1\$s ditolak (%2\$s). Pastikan login menggunakan email @student.president.ac.id dan Storage Rules sudah diterapkan.",
                    localizedTarget,
                    codeTag
                )
            StorageException.ERROR_NOT_AUTHENTICATED ->
                AppLocaleManager.getString(
                    R.string.storage_err_not_authenticated,
                    "Sesi autentikasi Firebase Storage tidak valid (%1\$s). Silakan keluar dan masuk ulang.",
                    codeTag
                )
            StorageException.ERROR_BUCKET_NOT_FOUND ->
                AppLocaleManager.getString(
                    R.string.storage_err_bucket_not_found,
                    "Bucket Firebase Storage%1\$s belum tersedia atau tidak ditemukan (%2\$s). Aktifkan Firebase Storage di Firebase Console.",
                    bucketDesc,
                    codeTag
                )
            StorageException.ERROR_OBJECT_NOT_FOUND -> when (stage) {
                "upload" ->
                    AppLocaleManager.getString(
                        R.string.storage_err_object_upload,
                        "Endpoint upload %1\$s tidak ditemukan (%2\$s). Bucket%3\$s kemungkinan belum diaktifkan di Firebase Console atau path tidak valid.",
                        localizedTarget,
                        codeWithPath,
                        bucketDesc
                    )
                "getDownloadUrl" ->
                    AppLocaleManager.getString(
                        R.string.storage_err_object_download,
                        "Objek %1\$s tidak ditemukan saat mengambil download URL (%2\$s).",
                        localizedTarget,
                        codeWithPath
                    )
                else ->
                    AppLocaleManager.getString(
                        R.string.storage_err_object_generic,
                        "Objek/bucket %1\$s di Firebase Storage tidak ditemukan (%2\$s). Pastikan Storage aktif di Firebase Console.",
                        localizedTarget,
                        codeWithPath
                    )
            }
            StorageException.ERROR_PROJECT_NOT_FOUND ->
                AppLocaleManager.getString(
                    R.string.storage_err_project_not_found,
                    "Project Firebase Storage tidak ditemukan (%1\$s).",
                    codeTag
                )
            StorageException.ERROR_QUOTA_EXCEEDED ->
                AppLocaleManager.getString(
                    R.string.storage_err_quota,
                    "Kuota penyimpanan Firebase Storage telah penuh (%1\$s).",
                    codeTag
                )
            StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                AppLocaleManager.getString(
                    R.string.storage_err_retry,
                    "Koneksi ke Firebase Storage timeout saat mengunggah %1\$s (%2\$s). Periksa koneksi internet dan konfigurasi Storage.",
                    localizedTarget,
                    codeTag
                )
            StorageException.ERROR_INVALID_CHECKSUM ->
                AppLocaleManager.getString(
                    R.string.storage_err_checksum,
                    "Checksum file %1\$s tidak cocok (%2\$s). Silakan coba unggah ulang.",
                    localizedTarget,
                    codeTag
                )
            StorageException.ERROR_CANCELED ->
                AppLocaleManager.getString(
                    R.string.storage_err_canceled,
                    "Upload %1\$s dibatalkan (%2\$s).",
                    localizedTarget,
                    codeTag
                )
            else -> {
                val unknownCause = AppLocaleManager.getString(R.string.storage_err_unknown_cause, "Kesalahan tidak diketahui")
                AppLocaleManager.getString(
                    R.string.storage_err_generic,
                    "Gagal mengunggah %1\$s (%2\$s): %3\$s",
                    localizedTarget,
                    codeTag,
                    error.localizedMessage ?: unknownCause
                )
            }
        }
        return MediaUploadException(
            message = message,
            storageErrorCode = code,
            httpStatusCode = http.takeIf { it > 0 },
            cause = error
        )
    }

    fun formatFirestoreUploadException(error: Throwable, targetLabel: String): MediaUploadException {
        val localizedTarget = localizeMediaTag(targetLabel)
        val fsCode = (error as? FirebaseFirestoreException)?.code?.name
        val detail = if (fsCode != null) "Firestore $fsCode" else (error.javaClass.simpleName)
        return MediaUploadException(
            message = AppLocaleManager.getString(
                R.string.firestore_upload_err_persist,
                "File %1\$s berhasil diunggah, tetapi gagal menyimpan URL ke Firestore (%2\$s): %3\$s",
                localizedTarget,
                detail,
                error.localizedMessage ?: "Firestore error"
            ),
            cause = error
        )
    }

    suspend fun prepareImageBytesForUpload(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int,
        maxOutputBytes: Int,
        jpegQuality: Int = 88
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext ?: context
            AppLocaleManager.initContext(appContext)
            val resolver: ContentResolver = appContext.contentResolver
            val mimeType = runCatching { resolver.getType(uri) }.getOrNull()
            if (mimeType != null && !validateImageMimeType(mimeType)) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        AppLocaleManager.getString(
                            R.string.img_prep_unsupported_mime,
                            "Format gambar (%1\$s) tidak didukung. Pilih file JPG, PNG, WEBP, atau HEIC.",
                            mimeType
                        )
                    )
                )
            }

            // Virtual/cloud Photo Picker URIs may throw on openAssetFileDescriptor; treat AFD check as best-effort.
            val knownAfdLength = runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)

            if (knownAfdLength > MAX_RAW_UPLOAD_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        AppLocaleManager.getString(R.string.img_prep_too_large_10mb, "Ukuran file gambar terlalu besar (maksimal 10 MB).")
                    )
                )
            }

            val inputStream = resolver.openInputStream(uri)
                ?: return@withContext Result.failure(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.img_prep_read_failed, "Gagal membaca gambar yang dipilih.")
                    )
                )
            val rawBytes = inputStream.use { stream ->
                readBoundedStream(stream, MAX_RAW_UPLOAD_BYTES)
            } ?: return@withContext Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(R.string.img_prep_exceeds_10mb, "Ukuran file gambar melebihi batas maksimal 10 MB.")
                )
            )
            if (rawBytes.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        AppLocaleManager.getString(R.string.img_prep_empty, "File gambar kosong atau tidak dapat dibaca.")
                    )
                )
            }
            if (!validateImageMagicBytes(rawBytes)) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        AppLocaleManager.getString(
                            R.string.img_prep_invalid_magic,
                            "File yang dipilih bukan format gambar yang valid (JPG, PNG, WEBP, atau HEIC)."
                        )
                    )
                )
            }

            // First pass: decode bounds only
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOptions)

            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        AppLocaleManager.getString(R.string.img_prep_invalid_image, "File yang dipilih bukan gambar yang valid.")
                    )
                )
            }

            var inSampleSize = 1
            while ((boundsOptions.outWidth / inSampleSize) > maxDimensionPx * 2 ||
                (boundsOptions.outHeight / inSampleSize) > maxDimensionPx * 2
            ) {
                inSampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                this.inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
                ?: return@withContext Result.failure(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.img_prep_decode_failed, "Gagal memproses gambar.")
                    )
                )

            val oriented = applyExifOrientationIfNeeded(decoded, rawBytes)
            if (oriented !== decoded) {
                decoded.recycle()
            }

            val scaled = scaleDownIfNeeded(oriented, maxDimensionPx)
            if (scaled !== oriented) {
                oriented.recycle()
            }

            var quality = jpegQuality
            var outputBytes: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                outputBytes = baos.toByteArray()
                quality -= 10
            } while (outputBytes.size > maxOutputBytes && quality >= 35)

            scaled.recycle()

            if (!validateImageSize(outputBytes.size.toLong(), maxOutputBytes.toLong())) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        AppLocaleManager.getString(
                            R.string.img_prep_exceeds_after_compress,
                            "Ukuran gambar melebihi batas maksimal setelah kompresi."
                        )
                    )
                )
            }

            Result.success(outputBytes)
        } catch (e: SecurityException) {
            Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(
                        R.string.img_prep_permission_expired,
                        "Izin akses file gambar kedaluwarsa. Silakan pilih ulang gambar dari galeri."
                    ),
                    e
                )
            )
        } catch (e: OutOfMemoryError) {
            Result.failure(
                IllegalStateException(
                    AppLocaleManager.getString(
                        R.string.img_prep_oom,
                        "Resolusi gambar terlalu besar untuk diproses. Pilih gambar dengan ukuran lebih kecil."
                    ),
                    e
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun readBoundedStream(stream: InputStream, maxBytes: Long): ByteArray? {
        val baos = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            baos.write(buffer, 0, read)
        }
        return baos.toByteArray()
    }

    private fun applyExifOrientationIfNeeded(bitmap: Bitmap, rawBytes: ByteArray): Bitmap {
        val orientation = runCatching {
            ByteArrayInputStream(rawBytes).use { bais ->
                ExifInterface(bais).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }

        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimensionPx && height <= maxDimensionPx) return bitmap

        val ratio = width.toFloat() / height.toFloat()
        val targetWidth: Int
        val targetHeight: Int
        if (width >= height) {
            targetWidth = maxDimensionPx
            targetHeight = (maxDimensionPx / ratio).toInt().coerceAtLeast(1)
        } else {
            targetHeight = maxDimensionPx
            targetWidth = (maxDimensionPx * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    /**
     * Downloads an image URL and saves it via zero-permission MediaStore (API 29+)
     * or FileProvider share sheet fallback on API 24-28.
     */
    suspend fun saveQrisImageToDevice(
        context: Context,
        imageUrl: String,
        jastiperName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            AppLocaleManager.initContext(context.applicationContext ?: context)
            val safeName = jastiperName.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Jastiper" }
            val fileName = "QRIS_${safeName}_${System.currentTimeMillis()}.jpg"

            val bytes = downloadImageBytes(imageUrl)
                ?: return@withContext Result.failure(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.qris_save_download_failed, "Gagal mengunduh gambar QRIS.")
                    )
                )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/JastiPU")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(
                        IllegalStateException(
                            AppLocaleManager.getString(R.string.qris_save_gallery_create_failed, "Gagal membuat file di Galeri.")
                        )
                    )

                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(bytes)
                } ?: return@withContext Result.failure(
                    IllegalStateException(
                        AppLocaleManager.getString(R.string.qris_save_gallery_write_failed, "Gagal menulis gambar ke Galeri.")
                    )
                )

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                Result.success(
                    AppLocaleManager.getString(
                        R.string.qris_save_gallery_success,
                        "Gambar QRIS tersimpan di Galeri (Pictures/JastiPU)."
                    )
                )
            } else {
                val cacheDir = File(context.cacheDir, "qris_exports").apply { mkdirs() }
                val file = File(cacheDir, fileName)
                file.writeBytes(bytes)
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooserTitle = AppLocaleManager.getString(R.string.qris_save_chooser_title, "Simpan atau Bagikan QRIS")
                val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                Result.success(
                    AppLocaleManager.getString(
                        R.string.qris_save_chooser_hint,
                        "Pilih aplikasi Galeri atau Berkas untuk menyimpan gambar QRIS."
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun downloadImageBytes(imageUrl: String): ByteArray? {
        val url = URL(imageUrl)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            doInput = true
        }
        return try {
            conn.connect()
            if (conn.responseCode !in 200..299) return null
            val input: InputStream = conn.inputStream
            input.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Uploads an image byte array to Cloudinary via Unsigned Upload API using multipart/form-data.
     * Guaranteed to execute on Dispatchers.IO to prevent NetworkOnMainThreadException.
     *
     * @param imageBytes The raw or compressed image bytes (must be <= 2MB).
     * @param fileName The filename parameter for multipart Content-Disposition (e.g. "chat_123.jpg").
     * @param tagLabel Diagnostic label for error messages (e.g. "foto chat", "foto profil", "QRIS").
     * @param cloudName Cloudinary cloud name.
     * @param uploadPreset Cloudinary unsigned upload preset.
     * @param onProgress Callback receiving progress from 0.0f to 1.0f.
     * @return Result containing the secure_url string on success, or an informative Exception on failure.
     */
    suspend fun uploadToCloudinary(
        imageBytes: ByteArray,
        fileName: String,
        tagLabel: String,
        cloudName: String = CLOUDINARY_CLOUD_NAME,
        uploadPreset: String = CLOUDINARY_UPLOAD_PRESET,
        onProgress: (Float) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        val localizedTag = localizeMediaTag(tagLabel)
        if (imageBytes.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.cloudinary_err_empty_bytes,
                        "Data gambar %1\$s kosong.",
                        localizedTag
                    )
                )
            )
        }
        if (!validateImageMagicBytes(imageBytes)) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    AppLocaleManager.getString(
                        R.string.cloudinary_err_invalid_format,
                        "Format data gambar %1\$s tidak valid (bukan JPG/PNG/WEBP/HEIC).",
                        localizedTag
                    )
                )
            )
        }

        val endpointUrl = "https://api.cloudinary.com/v1_1/$cloudName/image/upload"
        val boundary = "Boundary_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(8)

        onProgress(0.10f)

        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpointUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                doInput = true
                useCaches = false
                connectTimeout = 30_000
                readTimeout = 30_000
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                setRequestProperty("Connection", "Keep-Alive")
            }

            onProgress(0.20f)

            try {
                connection.outputStream.use { os ->
                    val writer = java.io.PrintWriter(java.io.OutputStreamWriter(os, "UTF-8"), true)

                    // 1. upload_preset field
                    writer.append("--$boundary\r\n")
                    writer.append("Content-Disposition: form-data; name=\"upload_preset\"\r\n\r\n")
                    writer.append("$uploadPreset\r\n")

                    // 2. file field (image binary)
                    writer.append("--$boundary\r\n")
                    writer.append("Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n")
                    writer.append("Content-Type: image/jpeg\r\n\r\n")
                    writer.flush()

                    // Stream image bytes in chunks with progress reporting
                    val totalBytes = imageBytes.size
                    var offset = 0
                    val chunkSize = 16 * 1024
                    while (offset < totalBytes) {
                        val len = (totalBytes - offset).coerceAtMost(chunkSize)
                        os.write(imageBytes, offset, len)
                        offset += len
                        val currentProgress = 0.20f + (offset.toFloat() / totalBytes.toFloat()) * 0.50f
                        onProgress(currentProgress)
                    }
                    os.flush()

                    writer.append("\r\n--$boundary--\r\n")
                    writer.flush()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val exType = e.javaClass.simpleName
                val exMsg = e.localizedMessage ?: e.message ?: "No error message"
                val causeDesc = e.cause?.let { " (caused by ${it.javaClass.simpleName}: ${it.localizedMessage ?: it.message})" }.orEmpty()
                Log.e("CloudinaryUploader", "Gagal menulis multipart data $tagLabel ($exType): $exMsg$causeDesc", e)
                return@withContext Result.failure(
                    Exception(
                        AppLocaleManager.getString(
                            R.string.cloudinary_err_multipart,
                            "Gagal mengirim data multipart %1\$s ke Cloudinary (%2\$s): %3\$s",
                            localizedTag,
                            exType,
                            "$exMsg$causeDesc"
                        ),
                        e
                    )
                )
            }

            onProgress(0.75f)

            val responseCode = try {
                connection.responseCode
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val exType = e.javaClass.simpleName
                val exMsg = e.localizedMessage ?: e.message ?: "No response from server"
                Log.e("CloudinaryUploader", "Gagal membaca response code Cloudinary $tagLabel ($exType): $exMsg", e)
                return@withContext Result.failure(
                    Exception(
                        AppLocaleManager.getString(
                            R.string.cloudinary_err_response_read,
                            "Koneksi ke Cloudinary gagal saat membaca response %1\$s (%2\$s): %3\$s",
                            localizedTag,
                            exType,
                            exMsg
                        ),
                        e
                    )
                )
            }

            val responseStream = if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseBody = responseStream?.use { stream ->
                stream.bufferedReader().use { it.readText() }
            }.orEmpty()

            if (responseCode !in 200..299) {
                val errorMsgInJson = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(responseBody)?.groupValues?.get(1)
                val cleanDetail = errorMsgInJson?.takeIf { it.isNotBlank() } ?: responseBody.take(200).ifBlank { "HTTP $responseCode" }
                Log.e("CloudinaryUploader", "Cloudinary upload $tagLabel failed (HTTP $responseCode): $cleanDetail")
                return@withContext Result.failure(
                    Exception(
                        AppLocaleManager.getString(
                            R.string.cloudinary_err_http,
                            "Cloudinary upload %1\$s gagal (HTTP %2\$d): %3\$s",
                            localizedTag,
                            responseCode,
                            cleanDetail
                        )
                    )
                )
            }

            onProgress(0.90f)

            val secureUrlMatch = Regex("\"secure_url\"\\s*:\\s*\"([^\"]+)\"").find(responseBody)
            val secureUrl = secureUrlMatch?.groupValues?.get(1)?.replace("\\/", "/")?.trim()

            if (secureUrl.isNullOrBlank()) {
                Log.e("CloudinaryUploader", "Cloudinary response $tagLabel missing secure_url: ${responseBody.take(200)}")
                return@withContext Result.failure(
                    IllegalStateException(
                        AppLocaleManager.getString(
                            R.string.cloudinary_err_missing_url,
                            "Cloudinary response %1\$s tidak menyertakan secure_url yang valid.",
                            localizedTag
                        )
                    )
                )
            }

            onProgress(1.0f)
            Result.success(secureUrl)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val exType = e.javaClass.simpleName
            val exMsg = e.localizedMessage ?: e.message ?: "Unknown error"
            val causeDesc = e.cause?.let { " (caused by ${it.javaClass.simpleName}: ${it.localizedMessage ?: it.message})" }.orEmpty()
            Log.e("CloudinaryUploader", "Exception during upload $tagLabel ($exType): $exMsg$causeDesc", e)
            Result.failure(
                Exception(
                    AppLocaleManager.getString(
                        R.string.cloudinary_err_generic,
                        "Upload %1\$s ke Cloudinary gagal (%2\$s): %3\$s",
                        localizedTag,
                        exType,
                        "$exMsg$causeDesc"
                    ),
                    e
                )
            )
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {}
        }
    }
}
