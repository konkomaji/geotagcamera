package com.geotagcamera.geotagginglocationonphoto.ui.common

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.ImageRequest
import coil.request.Options
import kotlinx.coroutines.CancellationException

/** Memory-cache key of a photo's thumbnail, also shown while the full photo loads. */
fun thumbnailKey(uri: String): String = "thumb:$uri"

/**
 * A grid tile's image from Android's own thumbnail store. Decoding the tile
 * from the photo itself read a 12-megapixel JPEG per tile while scrolling.
 */
fun thumbnailRequest(context: Context, uri: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(Uri.parse(uri))
        .fetcherFactory(ThumbnailFetcher.Factory, Uri::class.java)
        .memoryCacheKey(thumbnailKey(uri))
        .build()

private class ThumbnailFetcher(private val uri: Uri, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult? = try {
        val bitmap = options.context.contentResolver.loadThumbnail(uri, Size(SIDE, SIDE), null)
        DrawableResult(BitmapDrawable(options.context.resources, bitmap), isSampled = true, dataSource = DataSource.DISK)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // No thumbnail (some imported files): null hands over to Coil's normal decoding.
        null
    }

    object Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (data.scheme == "content") ThumbnailFetcher(data, options) else null
    }

    private companion object { const val SIDE = 384 }
}
